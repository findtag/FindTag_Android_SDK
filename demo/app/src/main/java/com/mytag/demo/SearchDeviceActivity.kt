package com.mytag.demo

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import com.mytag.demo.databinding.ActivitySearchDeviceBinding
import com.mytag.sdk.FindDeviceResult
import com.mytag.sdk.TagSdk
import com.mytag.sdk.TagBindingInfo
import com.mytag.sdk.TagBluetoothState
import com.mytag.sdk.TagCallback
import com.mytag.sdk.TagDevice
import com.mytag.sdk.TagError
import com.mytag.sdk.TagErrorCode
import com.mytag.sdk.TagScanFinishReason
import com.mytag.sdk.TagScanListener
import com.mytag.sdk.TagScanOptions
import com.mytag.sdk.TagSubscription

class SearchDeviceActivity : DemoActivity() {
    private lateinit var binding: ActivitySearchDeviceBinding
    private lateinit var deviceAdapter: SearchDeviceAdapter
    private val handler = Handler(Looper.getMainLooper())
    private var scanSubscription: TagSubscription? = null
    private var stateSubscription: TagSubscription? = null
    private var scanEndsAt = 0L
    private var operationRunning = false

    private val countdown = object : Runnable {
        override fun run() {
            if (scanEndsAt <= 0L) return
            val seconds = ((scanEndsAt - System.currentTimeMillis()).coerceAtLeast(0L) + 999L) / 1000L
            binding.scanButton.text = if (seconds > 0L) "Scanning (${seconds}s)" else "Start 15-second scan"
            if (seconds > 0L) handler.postDelayed(this, 250L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (DemoSdkController.mode == null) {
            finish()
            return
        }
        binding = ActivitySearchDeviceBinding.inflate(layoutInflater)
        bindScreen(binding.root, "Search and bind")
        binding.subtitleText.text =
            "Only ${BuildConfig.CHANNEL_DISPLAY_NAME} advertisements containing ${BuildConfig.ADVERTISEMENT_MARKER} are listed. Tap a card to connect and bind."
        binding.scanButton.setOnClickListener { requestOrStartScan() }
        binding.stopButton.setOnClickListener { TagSdk.stopScan() }
        deviceAdapter = SearchDeviceAdapter(
            onBind = ::connectAndBind,
            onFind = ::findDevice
        )
        binding.deviceList.layoutManager = LinearLayoutManager(this)
        binding.deviceList.adapter = deviceAdapter
        (binding.deviceList.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false

        stateSubscription = TagSdk.observeBluetoothState { state: TagBluetoothState ->
            binding.statusText.text = "Bluetooth: ${state.wireValue}"
        }
        requestOrStartScan()
    }

    override fun onDestroy() {
        scanSubscription?.cancel()
        stateSubscription?.cancel()
        handler.removeCallbacks(countdown)
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_BLUETOOTH) return
        if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            startScan()
        } else {
            binding.statusText.text = "Bluetooth scan permission was not granted"
        }
    }

    private fun requestOrStartScan() {
        val missing = requiredPermissions().filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) startScan() else requestPermissions(missing.toTypedArray(), REQUEST_BLUETOOTH)
    }

    private fun requiredPermissions(): List<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        listOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    private fun startScan() {
        if (operationRunning) return
        deviceAdapter.clear()
        binding.scanButton.isEnabled = false
        scanEndsAt = System.currentTimeMillis() + SCAN_TIMEOUT_MS
        handler.removeCallbacks(countdown)
        handler.post(countdown)
        binding.statusText.text = "Scanning…"
        scanSubscription = TagSdk.startScan(TagScanOptions(SCAN_TIMEOUT_MS), object : TagScanListener {
            override fun onDeviceFound(device: TagDevice) {
                deviceAdapter.upsert(device)
                binding.statusText.text = "Found ${deviceAdapter.itemCountValue} device(s)"
            }

            override fun onScanFinished(reason: TagScanFinishReason) {
                finishScanUi("Scan finished: ${reason.wireValue}; ${deviceAdapter.itemCountValue} device(s)")
            }

            override fun onScanFailed(error: TagError) {
                finishScanUi(renderError(error))
            }
        })
    }

    private fun connectAndBind(device: TagDevice) {
        setOperationRunning(true)
        binding.statusText.text = "Connecting and binding ${device.name ?: BuildConfig.CHANNEL_DISPLAY_NAME}…"
        TagSdk.connectAndBindDevice(device, object : TagCallback<TagBindingInfo> {
            override fun onSuccess(data: TagBindingInfo) {
                DemoSdkController.selectDeviceKey(data.primaryDeviceKey)
                setOperationRunning(false)
                binding.statusText.text = "Binding succeeded"
            }

            override fun onFailure(error: TagError) {
                setOperationRunning(false)
                binding.statusText.text = if (error.code == TagErrorCode.ALREADY_BOUND) {
                    "Device is already bound"
                } else {
                    renderError(error)
                }
            }
        })
    }

    private fun findDevice(device: TagDevice) {
        setOperationRunning(true)
        binding.statusText.text = "Connecting and triggering Find…"
        TagSdk.findDevice(device, object : TagCallback<FindDeviceResult> {
            override fun onSuccess(data: FindDeviceResult) {
                setOperationRunning(false)
                binding.statusText.text = "Find triggered=${data.triggered} · battery=${data.battery?.serverLevel ?: "n/a"}"
            }

            override fun onFailure(error: TagError) {
                setOperationRunning(false)
                binding.statusText.text = renderError(error)
            }
        })
    }

    private fun setOperationRunning(running: Boolean) {
        operationRunning = running
        binding.scanButton.isEnabled = !running
        deviceAdapter.setInteractionEnabled(!running)
        if (running) {
            scanEndsAt = 0L
            handler.removeCallbacks(countdown)
        }
    }

    private fun finishScanUi(message: String) {
        scanEndsAt = 0L
        handler.removeCallbacks(countdown)
        binding.scanButton.text = "Start 15-second scan"
        binding.scanButton.isEnabled = !operationRunning
        binding.statusText.text = message
    }

    companion object {
        private const val REQUEST_BLUETOOTH = 1001
        private const val SCAN_TIMEOUT_MS = 15_000L
    }
}
