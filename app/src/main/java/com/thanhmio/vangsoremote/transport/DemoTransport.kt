package com.thanhmio.vangsoremote.transport

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class DemoTransport : DspTransport {
    private val _status = MutableStateFlow<ConnectionStatus>(ConnectionStatus.Disconnected)
    override val status: StateFlow<ConnectionStatus> = _status

    private val _incoming = MutableSharedFlow<ByteArray>(extraBufferCapacity = 32)
    override val incomingFrames: Flow<ByteArray> = _incoming

    override suspend fun connect(): Boolean {
        _status.value = ConnectionStatus.Connected(ConnectionMode.DEMO, "Chế độ Demo (Offline)")
        return true
    }

    override suspend fun send(bytes: ByteArray) {}

    override suspend fun disconnect() {
        _status.value = ConnectionStatus.Disconnected
    }
}
