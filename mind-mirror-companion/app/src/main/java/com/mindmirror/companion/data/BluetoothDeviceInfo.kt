package com.mindmirror.companion.data

/**
 * Metadata container for paired Bluetooth devices.
 */
data class BluetoothDeviceInfo(
    val name: String,
    val address: String,
    val isPaired: Boolean = true
)
