package com.mindmirror.companion.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.mindmirror.companion.data.BluetoothDeviceInfo
import com.mindmirror.companion.databinding.ItemBluetoothDeviceBinding

/**
 * RecyclerView Adapter for paired Bluetooth device picker dialog.
 */
class DevicePickerAdapter(
    private val onDeviceSelected: (BluetoothDeviceInfo) -> Unit
) : RecyclerView.Adapter<DevicePickerAdapter.DeviceViewHolder>() {

    private val devices = mutableListOf<BluetoothDeviceInfo>()

    fun submitList(newList: List<BluetoothDeviceInfo>) {
        devices.clear()
        devices.addAll(newList)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
        val binding = ItemBluetoothDeviceBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return DeviceViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DeviceViewHolder, position: Int) {
        holder.bind(devices[position])
    }

    override fun getItemCount(): Int = devices.size

    inner class DeviceViewHolder(
        private val binding: ItemBluetoothDeviceBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(device: BluetoothDeviceInfo) {
            binding.tvDeviceItemName.text = device.name
            binding.tvDeviceItemAddress.text = device.address
            binding.root.setOnClickListener {
                onDeviceSelected(device)
            }
        }
    }
}
