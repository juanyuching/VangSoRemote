package com.thanhmio.vangsoremote.transport

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

enum class ConnectionMode { DEMO, USB_OTG, WIFI }

sealed class ConnectionStatus {
    data object Disconnected : ConnectionStatus()
    data class Connecting(val detail: String) : ConnectionStatus()
    data class Connected(val mode: ConnectionMode, val detail: String) : ConnectionStatus()
    data class Error(val message: String) : ConnectionStatus()
}

interface DspTransport {
    val status: StateFlow<ConnectionStatus>
    val incomingFrames: Flow<ByteArray>
    suspend fun connect(): Boolean
    suspend fun send(bytes: ByteArray)
    suspend fun disconnect()
}
