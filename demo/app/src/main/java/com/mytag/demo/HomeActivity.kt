package com.mytag.demo

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.core.content.FileProvider
import com.mytag.demo.databinding.ActivityHomeBinding
import com.mytag.sdk.TagDeviceInfo
import com.mytag.sdk.TagSdk
import com.mytag.sdk.TagBluetoothState
import com.mytag.sdk.TagCallback
import com.mytag.sdk.TagDeviceData
import com.mytag.sdk.TagDeviceDataPreset
import com.mytag.sdk.TagDeviceDataQuery
import com.mytag.sdk.TagDeviceKey
import com.mytag.sdk.TagError
import com.mytag.sdk.TagLogArchive
import com.mytag.sdk.TagSubscription
import java.io.File

class HomeActivity : DemoActivity() {
    private lateinit var binding: ActivityHomeBinding
    private var bluetoothSubscription: TagSubscription? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (DemoSdkController.mode == null) {
            returnToLogin()
            return
        }
        binding = ActivityHomeBinding.inflate(layoutInflater)
        bindScreen(binding.root, "Home", showBack = false)
        binding.loadDataButton.setOnClickListener { loadLatestData() }
        binding.deviceListButton.setOnClickListener {
            startActivity(Intent(this, DeviceListActivity::class.java))
        }
        binding.searchButton.setOnClickListener {
            startActivity(Intent(this, SearchDeviceActivity::class.java))
        }
        binding.logoutButton.setOnClickListener {
            DemoSdkController.reset()
            returnToLogin()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.home, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_share_logs) {
            exportLogs()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onStart() {
        super.onStart()
        if (DemoSdkController.mode == null) return
        bluetoothSubscription = TagSdk.observeBluetoothState { state: TagBluetoothState ->
            binding.statusText.text = "Bluetooth: ${state.wireValue}"
        }
    }

    override fun onResume() {
        super.onResume()
        if (DemoSdkController.mode != null) refreshSessionSummary()
    }

    override fun onStop() {
        bluetoothSubscription?.cancel()
        bluetoothSubscription = null
        super.onStop()
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        DemoSdkController.reset()
        returnToLogin()
    }

    private fun refreshSessionSummary() {
        val brand = BuildConfig.CHANNEL_DISPLAY_NAME
        val account = TagSdk.getCurrentAccount()
        binding.sessionLabel.text =
            "Brand: $brand · Account: ${account?.username ?: "not logged in"}"
        val selected = DemoSdkController.selectedDeviceKey
        binding.selectedLabel.text = if (selected == null) {
            "Selected device: none"
        } else {
            "Selected device key is ready"
        }
    }

    private fun loadLatestData() {
        val selected = DemoSdkController.selectedDeviceKey
        if (selected != null) requestLatestData(selected) else selectFirstDevice()
    }

    private fun selectFirstDevice() {
        binding.statusText.text = "Loading device list…"
        TagSdk.getDeviceList(object : TagCallback<List<TagDeviceInfo>> {
            override fun onSuccess(data: List<TagDeviceInfo>) {
                val first = data.firstOrNull()
                if (first == null) {
                    binding.statusText.text = "No bound device. Open Search, connect and bind first."
                    return
                }
                DemoSdkController.selectDeviceKey(first.primaryDeviceKey)
                refreshSessionSummary()
                requestLatestData(first.primaryDeviceKey)
            }

            override fun onFailure(error: TagError) {
                binding.statusText.text = renderError(error)
            }
        })
    }

    private fun requestLatestData(deviceKey: TagDeviceKey) {
        binding.statusText.text = "Loading latest device data…"
        TagSdk.getDeviceData(
            TagDeviceDataQuery(deviceKey, TagDeviceDataPreset.LATEST),
            object : TagCallback<List<TagDeviceData>> {
                override fun onSuccess(data: List<TagDeviceData>) {
                    val latest = data.firstOrNull()
                    binding.dataResult.text = if (latest == null) {
                        "No location data"
                    } else {
                        "Time: ${latest.collectionTimeMs}\n" +
                            "Coordinate: ${latest.latitude}, ${latest.longitude}\n" +
                            "Battery: ${latest.batteryLevel ?: "n/a"} · Accuracy: ${latest.accuracyLevel ?: "n/a"}"
                    }
                    binding.statusText.text = "Loaded ${data.size} record(s)"
                }

                override fun onFailure(error: TagError) {
                    binding.dataResult.text = "Load failed"
                    binding.statusText.text = renderError(error)
                }
            }
        )
    }

    private fun exportLogs() {
        binding.statusText.text = "Preparing SDK logs…"
        TagSdk.exportLogs(object : TagCallback<TagLogArchive> {
            override fun onSuccess(data: TagLogArchive) {
                runCatching {
                    val file = File(data.filePath)
                    val uri = FileProvider.getUriForFile(
                        this@HomeActivity,
                        "${BuildConfig.APPLICATION_ID}.fileprovider",
                        file
                    )
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(share, "分享 Tag SDK 日志"))
                }.onFailure {
                    binding.statusText.text = "Unable to open the system share sheet"
                }
            }

            override fun onFailure(error: TagError) {
                binding.statusText.text = renderError(error)
            }
        })
    }

    private fun returnToLogin() {
        startActivity(
            Intent(this, LoginActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }
}
