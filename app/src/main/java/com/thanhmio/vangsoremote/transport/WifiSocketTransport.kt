package com.thanhmio.vangsoremote.transport

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

class WifiSocketTransport(
    private val context: Context,
    private val host: String = "192.168.4.1",
    private val port: Int = 5000
) : DspTransport {

    private val _status = MutableStateFlow<ConnectionStatus>(ConnectionStatus.Disconnected)
    override val status: StateFlow<ConnectionStatus> = _status

    private val _incoming = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
    override val incomingFrames: Flow<ByteArray> = _incoming

    private var socket: Socket? = null
    private var readJob: Job? = null

    override suspend fun connect(): Boolean = withContext(Dispatchers.IO) {
        try {
            _status.value = ConnectionStatus.Connecting("Đang nối Wi-Fi $host:$port...")
            bindToWifiNetworkIfAvailable()

            val s = Socket()
            s.connect(InetSocketAddress(host, port), 3500)
            s.tcpNoDelay = true
            socket = s
            _status.value = ConnectionStatus.Connected(ConnectionMode.WIFI, "Wi-Fi $host:$port")

            startReadLoop(s)
            true
        } catch (e: Exception) {
            _status.value = ConnectionStatus.Error("Không nối được Wi-Fi ($host:$port): ${e.message}")
            false
        }
    }

    private fun bindToWifiNetworkIfAvailable() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        @Suppress("DEPRECATION")
        val wifiNetwork = cm.allNetworks.firstOrNull { net ->
            cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }
        if (wifiNetwork != null) cm.bindProcessToNetwork(wifiNetwork)
    }

    private fun startReadLoop(s: Socket) {
        readJob?.cancel()
        readJob = CoroutineScope(Dispatchers.IO).launch {
            val buf = ByteArray(1024)
            val input = s.getInputStream()
            while (isActive && !s.isClosed) {
                try {
                    val count = input.read(buf)
                    if (count > 0) _incoming.tryEmit(buf.copyOf(count))
                    else if (count < 0) break
                } catch (_: Exception) {
                    break
                }
            }
        }
    }

    override suspend fun send(bytes: ByteArray) {
        withContext(Dispatchers.IO) {
            try {
                socket?.getOutputStream()?.apply {
                    write(bytes)
                    flush()
                }
            } catch (e: Exception) {
                _status.value = ConnectionStatus.Error("Mất kết nối Wi-Fi: ${e.message}")
            }
        }
    }

    override suspend fun disconnect() {
        withContext(Dispatchers.IO) {
            readJob?.cancel()
            try { socket?.close() } catch (_: Exception) {}
            socket = null
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            cm?.bindProcessToNetwork(null)
            _status.value = ConnectionStatus.Disconnected
        }
    }
}
