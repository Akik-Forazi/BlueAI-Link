package com.example.bluetooth

data class ScannedBluetoothDevice(
    val name: String?,
    val address: String,
    val isPaired: Boolean
)

sealed interface BluetoothConnectionState {
    object Disconnected : BluetoothConnectionState
    object Scanning : BluetoothConnectionState
    object Connecting : BluetoothConnectionState
    data class Connected(val deviceName: String, val deviceAddress: String) : BluetoothConnectionState
    data class Error(val message: String) : BluetoothConnectionState
}
