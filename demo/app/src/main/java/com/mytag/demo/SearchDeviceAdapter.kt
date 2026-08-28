package com.mytag.demo

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.mytag.demo.databinding.ItemSearchDeviceBinding
import com.mytag.sdk.TagDevice

class SearchDeviceAdapter(
    private val onBind: (TagDevice) -> Unit,
    private val onFind: (TagDevice) -> Unit
) : RecyclerView.Adapter<SearchDeviceAdapter.DeviceViewHolder>() {
    private val items = mutableListOf<TagDevice>()
    private var interactionEnabled = true

    val itemCountValue: Int
        get() = items.size

    fun clear() {
        val oldSize = items.size
        items.clear()
        if (oldSize > 0) notifyItemRangeRemoved(0, oldSize)
    }

    fun upsert(device: TagDevice) {
        val index = items.indexOfFirst { it.id == device.id }
        if (index < 0) {
            items += device
            notifyItemInserted(items.lastIndex)
        } else {
            items[index] = device
            notifyItemChanged(index)
        }
    }

    fun setInteractionEnabled(enabled: Boolean) {
        if (interactionEnabled == enabled) return
        interactionEnabled = enabled
        notifyItemRangeChanged(0, items.size)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
        return DeviceViewHolder(
            ItemSearchDeviceBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
    }

    override fun onBindViewHolder(holder: DeviceViewHolder, position: Int) {
        val device = items[position]
        holder.binding.titleText.text = device.name ?: "FindTag"
        holder.binding.detailsText.text = buildString {
            append("RSSI ${device.rssi}")
            append("  ·  Bluetooth MAC: ${device.platformAddress ?: "Unavailable"}")
            append("\nAdvertised MAC: ${device.advertisedMac ?: "Unavailable"}")
        }
        holder.itemView.background = cardBackground(holder.itemView)
        holder.itemView.isEnabled = interactionEnabled
        holder.binding.bindButton.isEnabled = interactionEnabled
        holder.binding.findButton.isEnabled = interactionEnabled
        holder.itemView.setOnClickListener { if (interactionEnabled) onBind(device) }
        holder.binding.bindButton.setOnClickListener { if (interactionEnabled) onBind(device) }
        holder.binding.findButton.setOnClickListener { if (interactionEnabled) onFind(device) }
    }

    override fun getItemCount(): Int = items.size

    class DeviceViewHolder(val binding: ItemSearchDeviceBinding) : RecyclerView.ViewHolder(binding.root)

    private fun cardBackground(view: android.view.View): GradientDrawable = GradientDrawable().apply {
        val density = view.resources.displayMetrics.density
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 12f * density
        setColor(Color.rgb(246, 249, 253))
        setStroke((1f * density).toInt(), Color.rgb(213, 224, 237))
    }
}
