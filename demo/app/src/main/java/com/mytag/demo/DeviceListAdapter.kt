package com.mytag.demo

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.mytag.demo.databinding.ItemDeviceBinding
import com.mytag.sdk.TagDeviceKey

class DeviceListAdapter(
    private val onSelect: (Item) -> Unit,
    private val onEdit: (Item) -> Unit,
    private val onSecondaryAction: (Item) -> Unit
) : RecyclerView.Adapter<DeviceListAdapter.DeviceViewHolder>() {
    data class Item(
        val id: String,
        val title: String,
        val details: String,
        val deviceKey: TagDeviceKey,
        val deviceType: String,
        val secondaryAction: String
    )

    private val items = mutableListOf<Item>()
    private var selectedKey: String? = null

    fun submit(newItems: List<Item>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun remove(deviceKey: TagDeviceKey) {
        val index = items.indexOfFirst { it.deviceKey.deviceKey == deviceKey.deviceKey }
        if (index >= 0) {
            items.removeAt(index)
            notifyItemRemoved(index)
        }
    }

    fun setSelected(deviceKey: TagDeviceKey?) {
        selectedKey = deviceKey?.deviceKey
        notifyItemRangeChanged(0, items.size)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
        return DeviceViewHolder(
            ItemDeviceBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
    }

    override fun onBindViewHolder(holder: DeviceViewHolder, position: Int) {
        val item = items[position]
        val selected = item.deviceKey.deviceKey == selectedKey
        holder.binding.titleText.text = if (selected) "✓ ${item.title}" else item.title
        holder.binding.detailsText.text = item.details
        holder.binding.secondaryButton.text = item.secondaryAction
        holder.itemView.background = cardBackground(holder.itemView, selected)
        holder.itemView.setOnClickListener { onSelect(item) }
        holder.binding.selectButton.setOnClickListener { onSelect(item) }
        holder.binding.editButton.setOnClickListener { onEdit(item) }
        holder.binding.secondaryButton.setOnClickListener { onSecondaryAction(item) }
    }

    override fun getItemCount(): Int = items.size

    class DeviceViewHolder(val binding: ItemDeviceBinding) : RecyclerView.ViewHolder(binding.root)

    private fun cardBackground(view: android.view.View, selected: Boolean): GradientDrawable {
        val density = view.resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 12f * density
            setColor(if (selected) Color.rgb(232, 242, 255) else Color.rgb(246, 249, 253))
            setStroke((1f * density).toInt(), if (selected) Color.rgb(21, 101, 192) else Color.rgb(213, 224, 237))
        }
    }
}
