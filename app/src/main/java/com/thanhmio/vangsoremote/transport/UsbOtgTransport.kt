package com.thanhmio.vangsoremote.transport

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbManager
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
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

class UsbOtgTransport(
    private val context: Context,
    private val baudRate: Int = 115200
) : DspTransport {

    companion object {
        const val ACTION_USB_PERMISSION = "com.thanhmio.vangsoremote.USB_PERMISSION"
    }

    private val _status = MutableStateFlow<ConnectionStatus>(ConnectionStatus.Disconnected)
    override val status: StateFlow<ConnectionStatus> = _status

    private val _incoming = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
    override val incomingFrames: Flow<ByteArray> = _incoming

    private var serialPort: UsbSerialPort? = null
    private var readJob: Job? = null

    override suspend fun connect(): Boolean = withContext(Dispatchers.IO) {
        try {
            _status.value = ConnectionStatus.Connecting("Đang tìm cáp USB-OTG...")
            val manager = context.getSystemService(Context.USB_SERVICE) as UsbManager
            val drivers = UsbSerialProber.getDefaultProber().findAllDrivers(manager)
            if (drivers.isEmpty()) {
                _status.value = ConnectionStatus.Error("Chưa cắm cáp USB-Serial (CH340/CP2102/FTDI)")
                return@withContext false
            }

            val driver = drivers.first()
            if (!manager.hasPermission(driver.device)) {
                val intent = PendingIntent.getBroadcast(
                    context, 0, Intent(ACTION_USB_PERMISSION), PendingIntent.FLAG_IMMUTABLE
                )
                manager.requestPermission(driver.device, intent)
                _status.value = ConnectionStatus.Error("Vui lòng bấm Đồng ý cấp quyền USB rồi bấm Kết nối lại")
                return@withContext false
            }

            val connection = manager.openDevice(driver.device)
                ?: run {
                    _status.value = ConnectionStatus.Error("Không mở được cổng USB")
                    return@withContext false
                }

            val port = driver.ports.first()
            port.open(connection)
            port.setParameters(baudRate, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
            serialPort = port

            val deviceLabel = driver.device.productName ?: "USB-Serial ($baudRate)"
            _status.value = ConnectionStatus.Connected(ConnectionMode.USB_OTG, deviceLabel)

            startReadLoop(port)
            true
        } catch (e: Exception) {
            _status.value = ConnectionStatus.Error("Lỗi USB: ${e.message}")
            false
        }
    }

    private fun startReadLoop(port: UsbSerialPort) {
        readJob?.cancel()
        readJob = CoroutineScope(Dispatchers.IO).launch {
            val buffer = ByteArray(1024)
            while (isActive) {
                try {
                    val len = port.read(buffer, 200)
                    if (len > 0) _incoming.tryEmit(buffer.copyOf(len))
                } catch (_: Exception) {
                    break
                }
            }
        }
    }

    override suspend fun send(bytes: ByteArray) {
        withContext(Dispatchers.IO) {
            try {
                serialPort?.write(bytes, 300)
            } catch (e: Exception) {
                _status.value = ConnectionStatus.Error("Lỗi gửi USB: ${e.message}")
            }
        }
    }

    override suspend fun disconnect() {
        withContext(Dispatchers.IO) {
            readJob?.cancel()
            try { serialPort?.close() } catch (_: Exception) {}
            serialPort = null
            _status.value = ConnectionStatus.Disconnected
        }
    }
}
