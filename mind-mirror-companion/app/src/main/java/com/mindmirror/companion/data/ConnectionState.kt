package com.mindmirror.companion.data

import com.mindmirror.companion.R

/**
 * Connection states for Bluetooth Classic SPP lifecycle.
 */
sealed class ConnectionState(
    val statusTextResId: Int,
    val colorResId: Int
) {
    object Disconnected : ConnectionState(
        statusTextResId = R.string.status_disconnected,
        colorResId = R.color.status_disconnected
    )

    data class Connecting(val deviceName: String) : ConnectionState(
        statusTextResId = R.string.status_connecting,
        colorResId = R.color.status_connecting
    )

    data class Connected(val deviceName: String, val address: String) : ConnectionState(
        statusTextResId = R.string.status_connected,
        colorResId = R.color.status_connected
    )

    data class Reconnecting(val attempt: Int, val maxAttempts: Int) : ConnectionState(
        statusTextResId = R.string.status_reconnecting,
        colorResId = R.color.status_reconnecting
    )
}
