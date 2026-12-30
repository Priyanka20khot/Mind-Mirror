package com.mindmirror.companion.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.util.Log
import com.mindmirror.companion.data.ConnectionState
import com.mindmirror.companion.data.EmgState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * Manages Bluetooth Classic SPP connection lifecycle and background read loop.
 * Protocol UUID: 00001101-0000-1000-8000-00805F9B34FB
 */
class BluetoothSppManager(
    private val scope: CoroutineScope
) {
    companion object {
        private const val TAG = "BluetoothSppManager"
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private const val MAX_RECONNECT_ATTEMPTS = 5
        private const val BASE_RECONNECT_DELAY_MS = 2000L
    }

    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _emgStateFlow = MutableStateFlow(EmgState.IDLE)
    val emgStateFlow: StateFlow<EmgState> = _emgStateFlow.asStateFlow()

    // Shared flow to signal valid incoming packet timestamps
    private val _packetReceivedEvent = MutableSharedFlow<Long>(replay = 0)
    val packetReceivedEvent: SharedFlow<Long> = _packetReceivedEvent.asSharedFlow()

    private var currentSocket: BluetoothSocket? = null
    private var connectionJob: Job? = null
    private var activeDevice: BluetoothDevice? = null
    private var isUserDisconnectRequested = false

    val isBluetoothSupported: Boolean
        get() = bluetoothAdapter != null

    val isBluetoothEnabled: Boolean
        get() = bluetoothAdapter?.isEnabled == true

    /**
     * Retrieves the list of bonded (paired) Bluetooth devices.
     */
    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDevice> {
        if (!isBluetoothEnabled) return emptyList()
        return try {
            bluetoothAdapter?.bondedDevices?.toList() ?: emptyList()
        } catch (e: SecurityException) {
            Log.e(TAG, "Permission missing when fetching paired devices", e)
            emptyList()
        }
    }

    /**
     * Initiates connection to the target ESP32 Bluetooth device.
     */
    fun connectToDevice(device: BluetoothDevice) {
        isUserDisconnectRequested = false
        activeDevice = device
        cancelConnection()

        connectionJob = scope.launch(Dispatchers.IO) {
            executeConnectionLoop(device)
        }
    }

    /**
     * Executes the connection attempt and auto-reconnect backoff loop.
     */
    @SuppressLint("MissingPermission")
    private suspend fun executeConnectionLoop(device: BluetoothDevice) {
        val deviceName = try { device.name ?: device.address } catch (e: SecurityException) { device.address }
        var attemptCount = 0

        while (scope.isActive && !isUserDisconnectRequested) {
            if (attemptCount == 0) {
                _connectionState.value = ConnectionState.Connecting(deviceName)
            } else {
                _connectionState.value = ConnectionState.Reconnecting(attemptCount, MAX_RECONNECT_ATTEMPTS)
                val backoffDelay = (BASE_RECONNECT_DELAY_MS * (1 shl (attemptCount - 1).coerceAtMost(3))).coerceAtMost(15000L)
                Log.d(TAG, "Reconnecting in ${backoffDelay}ms (Attempt $attemptCount)")
                delay(backoffDelay)
            }

            try {
                // Cancel discovery prior to connecting as it slows down connection
                try {
                    bluetoothAdapter?.cancelDiscovery()
                } catch (se: SecurityException) {
                    Log.w(TAG, "cancelDiscovery security exception ignored", se)
                }

                Log.d(TAG, "Creating RFCOMM SPP socket to ${device.address}...")
                val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                currentSocket = socket
                
                // Connect blocking call on Dispatchers.IO
                socket.connect()
                Log.i(TAG, "Successfully connected to SPP device: $deviceName (${device.address})")

                _connectionState.value = ConnectionState.Connected(deviceName, device.address)
                attemptCount = 0 // Reset attempt counter on success

                // Enter background read loop
                readInputStreamLoop(socket)

            } catch (e: Exception) {
                Log.e(TAG, "Connection failed or stream severed for $deviceName", e)
                closeSocket()
                
                if (isUserDisconnectRequested) {
                    _connectionState.value = ConnectionState.Disconnected
                    break
                }

                attemptCount++
                if (attemptCount > MAX_RECONNECT_ATTEMPTS) {
                    Log.w(TAG, "Max reconnect attempts reached. Marking as Disconnected.")
                    _connectionState.value = ConnectionState.Disconnected
                    break
                }
            }
        }
    }

    /**
     * Background read loop running on Dispatchers.IO.
     * Reads newline-delimited ASCII strings from ESP32 BluetoothSerial.
     */
    private suspend fun readInputStreamLoop(socket: BluetoothSocket) = withContext(Dispatchers.IO) {
        val inputStream = socket.inputStream ?: throw IOException("Input stream is null")
        val reader = BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8))

        Log.d(TAG, "Started background SPP read loop.")

        while (scope.isActive && socket.isConnected) {
            try {
                val rawLine = reader.readLine() ?: break // Null indicates end of stream/disconnection
                val trimmed = rawLine.trim()

                if (trimmed.isEmpty()) continue

                // Parse line against 5 valid protocol words (IDLE, YES, NO, WATER, HELP)
                val emgState = EmgState.parseOrNull(trimmed)

                if (emgState != null) {
                    Log.d(TAG, "Valid EMG State received: ${emgState.name}")
                    _emgStateFlow.value = emgState
                    _packetReceivedEvent.emit(System.currentTimeMillis())
                } else {
                    // Protocol requirement: treat unrecognized input as noise, log without crashing
                    Log.d(TAG, "Ignored noise packet: '$trimmed'")
                }
            } catch (e: IOException) {
                Log.w(TAG, "IOException during stream read. Socket likely closed.", e)
                throw e
            }
        }
    }

    /**
     * Disconnects active connection manually.
     */
    fun disconnect() {
        isUserDisconnectRequested = true
        cancelConnection()
        _connectionState.value = ConnectionState.Disconnected
    }

    /**
     * Reconnects to the last active device if available.
     */
    fun retryConnection() {
        activeDevice?.let { connectToDevice(it) }
    }

    private fun cancelConnection() {
        connectionJob?.cancel()
        connectionJob = null
        closeSocket()
    }

    private fun closeSocket() {
        try {
            currentSocket?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing socket", e)
        } finally {
            currentSocket = null
        }
    }
}
