package com.mytag.demo

import android.app.AlertDialog
import android.os.Bundle
import androidx.recyclerview.widget.LinearLayoutManager
import com.mytag.demo.databinding.ActivityDeviceListBinding
import com.mytag.demo.databinding.DialogUpdateDeviceBinding
import com.mytag.sdk.TagDeviceInfo
import com.mytag.sdk.TagSdk
import com.mytag.sdk.TagCallback
import com.mytag.sdk.TagDeviceKey
import com.mytag.sdk.TagDeviceUpdateRequest
import com.mytag.sdk.TagError

class DeviceListActivity : DemoActivity() {
    private lateinit var binding: ActivityDeviceListBinding
    private lateinit var deviceAdapter: DeviceListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (DemoSdkController.mode == null) {
            finish()
            return
        }
        binding = ActivityDeviceListBinding.inflate(layoutInflater)
        bindScreen(binding.root, "Device list")
        binding.refreshButton.setOnClickListener { loadDevices() }
        deviceAdapter = DeviceListAdapter(
            onSelect = { item -> selectDevice(item.deviceKey) },
            onEdit = { item -> showUpdateDeviceDialog(item) },
            onSecondaryAction = { item -> handleSecondaryAction(item) }
        ).apply { setSelected(DemoSdkController.selectedDeviceKey) }
        binding.deviceList.layoutManager = LinearLayoutManager(this)
        binding.deviceList.adapter = deviceAdapter
        loadDevices()
    }

    private fun loadDevices() {
        deviceAdapter.submit(emptyList())
        binding.statusText.text = "Loading device list…"
        TagSdk.getDeviceList(object : TagCallback<List<TagDeviceInfo>> {
            override fun onSuccess(data: List<TagDeviceInfo>) {
                deviceAdapter.submit(data.map { device ->
                    DeviceListAdapter.Item(
                        id = device.serverRecordId,
                        title = device.deviceName,
                        details = "tagDeviceId: ${device.tagDeviceId ?: "n/a"}\n" +
                            "MAC: ${device.macAddresses.ifEmpty { listOf("n/a") }.joinToString(", ")}\n" +
                            "Battery: ${device.batteryLevel ?: "n/a"} · Type: ${device.deviceType}",
                        deviceKey = device.primaryDeviceKey,
                        deviceType = device.deviceType,
                        secondaryAction = "Unbind"
                    )
                })
                deviceAdapter.setSelected(DemoSdkController.selectedDeviceKey)
                binding.statusText.text = if (data.isEmpty()) "No bound devices" else "Loaded ${data.size} device(s)"
            }

            override fun onFailure(error: TagError) {
                binding.statusText.text = renderError(error)
            }
        })
    }

    private fun selectDevice(deviceKey: TagDeviceKey) {
        DemoSdkController.selectDeviceKey(deviceKey)
        deviceAdapter.setSelected(deviceKey)
        binding.statusText.text = "Device selected for Home data loading"
    }

    private fun handleSecondaryAction(item: DeviceListAdapter.Item) {
        unbindDevice(item.deviceKey)
    }

    private fun showUpdateDeviceDialog(item: DeviceListAdapter.Item) {
        val dialogBinding = DialogUpdateDeviceBinding.inflate(layoutInflater)
        dialogBinding.deviceNameInput.setText(item.title)
        dialogBinding.deviceTypeInput.setText(item.deviceType)
        val dialog = AlertDialog.Builder(this)
            .setTitle("Update device")
            .setView(dialogBinding.root)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val deviceName = dialogBinding.deviceNameInput.text.toString().trim()
                val deviceType = dialogBinding.deviceTypeInput.text.toString().trim()
                if (deviceName.isEmpty() || deviceType.isEmpty()) {
                    binding.statusText.text = "Device name and type are required"
                    return@setOnClickListener
                }
                dialog.dismiss()
                updateDeviceInfo(item.deviceKey, deviceName, deviceType)
            }
        }
        dialog.show()
    }

    private fun updateDeviceInfo(deviceKey: TagDeviceKey, deviceName: String, deviceType: String) {
        binding.statusText.text = "Updating device…"
        TagSdk.updateDeviceInfo(
            TagDeviceUpdateRequest(deviceKey, deviceName, deviceType),
            object : TagCallback<Unit> {
                override fun onSuccess(data: Unit) {
                    binding.statusText.text = "Device updated"
                    loadDevices()
                }

                override fun onFailure(error: TagError) {
                    binding.statusText.text = renderError(error)
                }
            }
        )
    }

    private fun unbindDevice(deviceKey: TagDeviceKey) {
        binding.statusText.text = "Unbinding…"
        TagSdk.unbindDevice(deviceKey, object : TagCallback<Unit> {
            override fun onSuccess(data: Unit) {
                if (DemoSdkController.selectedDeviceKey?.deviceKey == deviceKey.deviceKey) {
                    DemoSdkController.selectDeviceKey(null)
                }
                deviceAdapter.remove(deviceKey)
                deviceAdapter.setSelected(DemoSdkController.selectedDeviceKey)
                binding.statusText.text = "Unbound"
            }

            override fun onFailure(error: TagError) {
                binding.statusText.text = renderError(error)
            }
        })
    }
}
