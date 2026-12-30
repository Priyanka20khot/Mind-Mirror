package com.mindmirror.companion.ui

import android.bluetooth.BluetoothDevice
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindmirror.companion.bluetooth.BluetoothSppManager
import com.mindmirror.companion.data.BluetoothDeviceInfo
import com.mindmirror.companion.data.ConnectionState
import com.mindmirror.companion.data.EmgState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel managing Bluetooth SPP state, EMG protocol parsing, and UI state flows.
 */
class MainViewModel : ViewModel() {

    val bluetoothSppManager: BluetoothSppManager = BluetoothSppManager(viewModelScope)

    val connectionState: StateFlow<ConnectionState> = bluetoothSppManager.connectionState
    val emgState: StateFlow<EmgState> = bluetoothSppManager.emgStateFlow
    val packetReceivedEvent: SharedFlow<Long> = bluetoothSppManager.packetReceivedEvent

    private val _isAudioEnabled = MutableStateFlow(true)
    val isAudioEnabled: StateFlow<Boolean> = _isAudioEnabled.asStateFlow()

    private val _selectedDevice = MutableStateFlow<BluetoothDeviceInfo?>(null)
    val selectedDevice: StateFlow<BluetoothDeviceInfo?> = _selectedDevice.asStateFlow()

    val isBluetoothSupported: Boolean
        get() = bluetoothSppManager.isBluetoothSupported

    val isBluetoothEnabled: Boolean
        get() = bluetoothSppManager.isBluetoothEnabled

    /**
     * Fetches paired Bluetooth devices transformed into display models.
     */
    fun fetchPairedDevices(): List<BluetoothDeviceInfo> {
        val rawDevices = bluetoothSppManager.getPairedDevices()
        return rawDevices.map { device ->
            val name = try {
                device.name ?: device.address
            } catch (e: SecurityException) {
                device.address
            }
            BluetoothDeviceInfo(name = name, address = device.address)
        }
    }

    /**
     * Initiates connection to selected Bluetooth device.
     */
    fun connectToDevice(deviceInfo: BluetoothDeviceInfo) {
        _selectedDevice.value = deviceInfo
        val rawDevices = bluetoothSppManager.getPairedDevices()
        val targetDevice = rawDevices.find { it.address == deviceInfo.address }
        if (targetDevice != null) {
            bluetoothSppManager.connectToDevice(targetDevice)
        }
    }

    fun retryConnection() {
        bluetoothSppManager.retryConnection()
    }

    fun disconnect() {
        bluetoothSppManager.disconnect()
    }

    fun toggleAudio() {
        _isAudioEnabled.value = !_isAudioEnabled.value
    }
}
