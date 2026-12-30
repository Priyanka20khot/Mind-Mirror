package com.mindmirror.companion.ui

import android.Manifest
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.mindmirror.companion.R
import com.mindmirror.companion.data.BluetoothDeviceInfo
import com.mindmirror.companion.data.ConnectionState
import com.mindmirror.companion.data.EmgState
import com.mindmirror.companion.databinding.ActivityMainBinding
import com.mindmirror.companion.databinding.DialogDevicePickerBinding
import com.mindmirror.companion.util.SoundManager
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Main Activity providing high-contrast assistive UI, Bluetooth Classic runtime permissions,
 * paired device selection, and live StateFlow observers for EMG signals.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by lazy {
        androidx.lifecycle.ViewModelProvider(this)[MainViewModel::class.java]
    }
    private lateinit var soundManager: SoundManager

    private var activeDeviceDialog: AlertDialog? = null
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    // Activity Result Launcher for Bluetooth Enable Request
    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            Toast.makeText(this, R.string.dialog_title_select_device, Toast.LENGTH_SHORT).show()
            showDevicePickerDialog()
        } else {
            Snackbar.make(binding.root, R.string.prompt_enable_bluetooth, Snackbar.LENGTH_LONG)
                .setAction(R.string.btn_open_settings) {
                    startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }.show()
        }
    }

    // Activity Result Launcher for Runtime Permissions
    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            checkBluetoothAndPromptDevicePicker()
        } else {
            Snackbar.make(binding.root, R.string.permission_required_desc, Snackbar.LENGTH_INDEFINITE)
                .setAction(R.string.btn_grant_permissions) {
                    requestRequiredPermissions()
                }.show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        soundManager = SoundManager(this)

        setupClickListeners()
        observeViewModelState()

        // Check permissions on startup
        if (hasRequiredPermissions()) {
            checkBluetoothAndPromptDevicePicker()
        } else {
            requestRequiredPermissions()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        soundManager.shutdown()
        activeDeviceDialog?.dismiss()
    }

    private fun setupClickListeners() {
        binding.btnBluetooth.setOnClickListener {
            if (hasRequiredPermissions()) {
                checkBluetoothAndPromptDevicePicker()
            } else {
                requestRequiredPermissions()
            }
        }

        binding.btnAudio.setOnClickListener {
            viewModel.toggleAudio()
        }

        binding.btnReconnect.setOnClickListener {
            viewModel.retryConnection()
        }
    }

    /**
     * Checks if all required runtime permissions are granted based on Android version.
     */
    private fun hasRequiredPermissions(): Boolean {
        val requiredPermissions = getRequiredPermissions()
        return requiredPermissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun getRequiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    private fun requestRequiredPermissions() {
        requestPermissionsLauncher.launch(getRequiredPermissions())
    }

    private fun checkBluetoothAndPromptDevicePicker() {
        if (!viewModel.isBluetoothSupported) {
            Toast.makeText(this, "Bluetooth is not supported on this device", Toast.LENGTH_LONG).show()
            return
        }

        if (!viewModel.isBluetoothEnabled) {
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            enableBluetoothLauncher.launch(enableBtIntent)
        } else {
            showDevicePickerDialog()
        }
    }

    /**
     * Shows a custom dialog listing paired Bluetooth devices for easy connection.
     */
    @SuppressLint("MissingPermission")
    private fun showDevicePickerDialog() {
        val dialogBinding = DialogDevicePickerBinding.inflate(LayoutInflater.from(this))
        val pairedDevices = viewModel.fetchPairedDevices()

        val adapter = DevicePickerAdapter { selectedDevice ->
            viewModel.connectToDevice(selectedDevice)
            activeDeviceDialog?.dismiss()
        }

        dialogBinding.rvDevices.layoutManager = LinearLayoutManager(this)
        dialogBinding.rvDevices.adapter = adapter

        if (pairedDevices.isEmpty()) {
            dialogBinding.tvNoDevices.visibility = View.VISIBLE
            dialogBinding.rvDevices.visibility = View.GONE
        } else {
            dialogBinding.tvNoDevices.visibility = View.GONE
            dialogBinding.rvDevices.visibility = View.VISIBLE
            adapter.submitList(pairedDevices)
        }

        dialogBinding.btnCancelDialog.setOnClickListener {
            activeDeviceDialog?.dismiss()
        }

        dialogBinding.btnOpenBtSettings.setOnClickListener {
            activeDeviceDialog?.dismiss()
            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }

        activeDeviceDialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .setCancelable(true)
            .create()

        activeDeviceDialog?.window?.setBackgroundDrawableResource(android.R.color.transparent)
        activeDeviceDialog?.show()
    }

    /**
     * Collects StateFlow emissions from ViewModel for real-time UI updates.
     */
    private fun observeViewModelState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.connectionState.collectLatest { state ->
                        updateConnectionUi(state)
                    }
                }

                launch {
                    viewModel.emgState.collectLatest { state ->
                        updateEmgStateUi(state)
                    }
                }

                launch {
                    viewModel.packetReceivedEvent.collectLatest { timestamp ->
                        val timeStr = timeFormat.format(Date(timestamp))
                        binding.tvLastUpdate.text = getString(R.string.last_update, timeStr)
                        pulseCardAnimation()
                    }
                }

                launch {
                    viewModel.isAudioEnabled.collectLatest { isEnabled ->
                        soundManager.isEnabled = isEnabled
                        binding.btnAudio.setIconResource(
                            if (isEnabled) R.drawable.ic_volume_up else R.drawable.ic_volume_off
                        )
                        binding.btnAudio.contentDescription = getString(
                            if (isEnabled) R.string.tts_enabled else R.string.tts_disabled
                        )
                    }
                }

                launch {
                    viewModel.selectedDevice.collectLatest { deviceInfo ->
                        binding.tvDeviceName.text = deviceInfo?.let { "${it.name} (${it.address})" }
                            ?: getString(R.string.no_device_selected)
                    }
                }
            }
        }
    }

    /**
     * Updates the top header status chip and device status.
     */
    private fun updateConnectionUi(state: ConnectionState) {
        val statusText = getString(state.statusTextResId)

        binding.tvStatusText.text = statusText
        binding.viewStatusDot.backgroundTintList = ContextCompat.getColorStateList(this, state.colorResId)

        when (state) {
            is ConnectionState.Disconnected -> {
                binding.btnReconnect.visibility = if (viewModel.selectedDevice.value != null) View.VISIBLE else View.GONE
            }
            is ConnectionState.Connecting -> {
                binding.btnReconnect.visibility = View.GONE
            }
            is ConnectionState.Connected -> {
                binding.btnReconnect.visibility = View.GONE
                binding.tvDeviceName.text = "${state.deviceName} (${state.address})"
            }
            is ConnectionState.Reconnecting -> {
                binding.btnReconnect.visibility = View.GONE
                binding.tvStatusText.text = "$statusText (${state.attempt}/${state.maxAttempts})"
            }
        }
    }

    /**
     * Updates the main state display card with dynamic colors, icon, text, and speech synthesis.
     */
    private fun updateEmgStateUi(state: EmgState) {
        val targetCardBgColor = ContextCompat.getColor(this, state.cardBgColorResId)
        val targetStrokeColor = ContextCompat.getColor(this, state.cardStrokeColorResId)
        val iconColor = ContextCompat.getColor(this, state.cardStrokeColorResId)

        // Smooth background color transition animation
        val currentCardBg = binding.stateDisplayCard.cardBackgroundColor.defaultColor
        val colorAnimation = ValueAnimator.ofObject(ArgbEvaluator(), currentCardBg, targetCardBgColor)
        colorAnimation.duration = 300L
        colorAnimation.addUpdateListener { animator ->
            binding.stateDisplayCard.setCardBackgroundColor(animator.animatedValue as Int)
        }
        colorAnimation.start()

        // Update stroke & content
        binding.stateDisplayCard.strokeColor = targetStrokeColor
        binding.ivStateIcon.setImageResource(state.iconResId)
        binding.ivStateIcon.setColorFilter(iconColor)
        binding.tvStateWord.text = getString(state.displayNameResId)
        binding.tvStateDescription.text = getString(state.descriptionResId)

        // Text to Speech audio output
        soundManager.speakState(state)
    }

    /**
     * Subtle pulse animation on incoming valid packet to enhance visual feedback.
     */
    private fun pulseCardAnimation() {
        binding.stateDisplayCard.animate()
            .scaleX(1.03f)
            .scaleY(1.03f)
            .setDuration(120L)
            .withEndAction {
                binding.stateDisplayCard.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(120L)
                    .start()
            }.start()
    }
}
