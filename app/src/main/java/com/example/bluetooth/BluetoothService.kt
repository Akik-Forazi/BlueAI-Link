package com.example.bluetooth

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class BluetoothService(private val context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _connectionState = MutableStateFlow<BluetoothConnectionState>(BluetoothConnectionState.Disconnected)
    val connectionState: StateFlow<BluetoothConnectionState> = _connectionState.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<ScannedBluetoothDevice>>(emptyList())
    val scannedDevices: StateFlow<List<ScannedBluetoothDevice>> = _scannedDevices.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<String>()
    val incomingMessages: SharedFlow<String> = _incomingMessages.asSharedFlow()

    private var activeSocket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null
    private var connectionJob: Job? = null
    private var discoveryReceiver: BroadcastReceiver? = null

    // Default Serial Port Profile (SPP) UUID
    var serviceUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun isBluetoothSupported(): Boolean = bluetoothAdapter != null

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun hasPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun getPairedDevices(): List<ScannedBluetoothDevice> {
        if (!hasPermissions() || bluetoothAdapter == null) return emptyList()
        return try {
            bluetoothAdapter.bondedDevices.map { device ->
                ScannedBluetoothDevice(
                    name = device.name ?: "Unknown Device",
                    address = device.address,
                    isPaired = true
                )
            }
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    fun startDiscovery() {
        if (!hasPermissions() || bluetoothAdapter == null) {
            _connectionState.value = BluetoothConnectionState.Error("Permissions missing or Bluetooth not available")
            return
        }

        try {
            if (bluetoothAdapter.isDiscovering) {
                bluetoothAdapter.cancelDiscovery()
            }

            // Reset scanned devices but keep paired ones initially
            _scannedDevices.value = getPairedDevices()
            _connectionState.value = BluetoothConnectionState.Scanning

            discoveryReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    when (intent?.action) {
                        BluetoothDevice.ACTION_FOUND -> {
                            val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                            } else {
                                @Suppress("DEPRECATION")
                                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                            }
                            device?.let {
                                val name = try { it.name } catch (e: SecurityException) { "Unknown Device" }
                                val address = it.address
                                val isPaired = it.bondState == BluetoothDevice.BOND_BONDED
                                val scannedDevice = ScannedBluetoothDevice(name, address, isPaired)

                                _scannedDevices.update { list ->
                                    if (list.none { d -> d.address == address }) {
                                        list + scannedDevice
                                    } else {
                                        list
                                    }
                                }
                            }
                        }
                        BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                            if (_connectionState.value == BluetoothConnectionState.Scanning) {
                                _connectionState.value = BluetoothConnectionState.Disconnected
                            }
                            cleanupReceiver()
                        }
                    }
                }
            }

            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            }
            context.registerReceiver(discoveryReceiver, filter)
            bluetoothAdapter.startDiscovery()

        } catch (e: SecurityException) {
            _connectionState.value = BluetoothConnectionState.Error("Security exception starting discovery: ${e.localizedMessage}")
        } catch (e: Exception) {
            _connectionState.value = BluetoothConnectionState.Error("Error starting discovery: ${e.localizedMessage}")
        }
    }

    fun stopDiscovery() {
        if (bluetoothAdapter?.isDiscovering == true) {
            try {
                bluetoothAdapter.cancelDiscovery()
            } catch (e: SecurityException) {
                // Ignore
            }
        }
        cleanupReceiver()
    }

    private fun cleanupReceiver() {
        discoveryReceiver?.let {
            try {
                context.unregisterReceiver(it)
            } catch (e: Exception) {
                // Ignore
            }
            discoveryReceiver = null
        }
    }

    fun connectToDevice(deviceAddress: String, scope: CoroutineScope) {
        if (!hasPermissions() || bluetoothAdapter == null) {
            _connectionState.value = BluetoothConnectionState.Error("Permissions missing or Bluetooth not available")
            return
        }

        disconnect()
        _connectionState.value = BluetoothConnectionState.Connecting

        connectionJob = scope.launch(Dispatchers.IO) {
            var socket: BluetoothSocket? = null
            try {
                val device = bluetoothAdapter.getRemoteDevice(deviceAddress)
                val deviceName = try { device.name ?: "Unnamed Device" } catch (e: SecurityException) { "Unknown Device" }

                // Connect RFCOMM SPP socket
                socket = device.createRfcommSocketToServiceRecord(serviceUuid)
                activeSocket = socket

                try {
                    bluetoothAdapter.cancelDiscovery()
                } catch (se: SecurityException) {
                    // Ignore
                }

                socket.connect()

                outputStream = socket.outputStream
                val inputStream = socket.inputStream

                _connectionState.value = BluetoothConnectionState.Connected(deviceName, deviceAddress)

                // Blocking read loop
                readFromStream(inputStream)

            } catch (e: SecurityException) {
                _connectionState.value = BluetoothConnectionState.Error("Security permission missing during connect.")
                closeQuietly(socket)
            } catch (e: IOException) {
                _connectionState.value = BluetoothConnectionState.Error("Connection failed: Check if server is running on laptop.")
                closeQuietly(socket)
            } catch (e: Exception) {
                _connectionState.value = BluetoothConnectionState.Error("Error: ${e.localizedMessage}")
                closeQuietly(socket)
            }
        }
    }

    suspend fun sendMessage(text: String): Boolean = withContext(Dispatchers.IO) {
        val out = outputStream ?: return@withContext false
        try {
            val textToSend = if (text.endsWith("\n")) text else "$text\n"
            out.write(textToSend.toByteArray(Charsets.UTF_8))
            out.flush()
            true
        } catch (e: IOException) {
            _connectionState.value = BluetoothConnectionState.Error("Failed to send message: Connection lost.")
            disconnect()
            false
        }
    }

    private suspend fun readFromStream(inputStream: InputStream) {
        val buffer = ByteArray(4096)
        var bytes: Int

        while (true) {
            try {
                bytes = inputStream.read(buffer)
                if (bytes == -1) {
                    _connectionState.value = BluetoothConnectionState.Error("Connection closed by server.")
                    disconnect()
                    break
                }

                val receivedChunk = String(buffer, 0, bytes, Charsets.UTF_8)
                _incomingMessages.emit(receivedChunk)

            } catch (e: IOException) {
                _connectionState.value = BluetoothConnectionState.Error("Connection lost.")
                disconnect()
                break
            }
        }
    }

    fun disconnect() {
        stopDiscovery()
        connectionJob?.cancel()
        connectionJob = null

        closeQuietly(activeSocket)
        activeSocket = null
        outputStream = null

        _connectionState.value = BluetoothConnectionState.Disconnected
    }

    private fun closeQuietly(socket: BluetoothSocket?) {
        try {
            socket?.close()
        } catch (e: IOException) {
            // Ignore
        }
    }
}
