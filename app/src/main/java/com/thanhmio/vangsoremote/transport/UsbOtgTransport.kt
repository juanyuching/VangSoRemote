package com.thanhmio.vangsoremote.transport

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import com.hoho.android.usbserial.driver.CdcAcmSerialDriver
import com.hoho.android.usbserial.driver.Ch34xSerialDriver
import com.hoho.android.usbserial.driver.Cp21xxSerialDriver
import com.hoho.android.usbserial.driver.FtdiSerialDriver
import com.hoho.android.usbserial.driver.ProbeTable
import com.hoho.android.usbserial.driver.ProlificSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialDriver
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

    private fun buildExtendedProber(): UsbSerialProber {
        val table = ProbeTable()
        table.addProduct(0x1A86, 0x7523, Ch34xSerialDriver::class.java)
        table.addProduct(0x1A86, 0x5523, Ch34xSerialDriver::class.java)
        table.addProduct(0x1A86, 0x55D4, CdcAcmSerialDriver::class.java)
        table.addProduct(0x1A86, 0x7522, Ch34xSerialDriver::class.java)
        table.addProduct(0x10C4, 0xEA60, Cp21xxSerialDriver::class.java)
        table.addProduct(0x10C4, 0xEA70, Cp21xxSerialDriver::class.java)
        table.addProduct(0x067B, 0x2303, ProlificSerialDriver::class.java)
        table.addProduct(0x067B, 0x23A3, ProlificSerialDriver::class.java)
        table.addProduct(0x067B, 0x23C3, ProlificSerialDriver::class.java)
        table.addProduct(0x0403, 0x6001, FtdiSerialDriver::class.java)
        table.addProduct(0x0403, 0x6010, FtdiSerialDriver::class.java)
        table.addProduct(0x0403, 0x6015, FtdiSerialDriver::class.java)
        return UsbSerialProber(table)
    }

    private fun findDrivers(manager: UsbManager): List<UsbSerialDriver> {
        val defaultList = UsbSerialProber.getDefaultProber().findAllDrivers(manager)
        if (defaultList.isNotEmpty()) return defaultList
        return buildExtendedProber().findAllDrivers(manager)
    }

    private fun describeRawDevices(devices: Collection<UsbDevice>): String {
        if (devices.isEmpty()) return "Không thấy thiết bị USB nào (kiểm tra bật OTG)."
        return devices.joinToString("; ") { d ->
            val ifaceClass = if (d.interfaceCount > 0) d.getInterface(0).interfaceClass else -1
            val typeHint = if (ifaceClass == 3) "USB-HID" else "Class=$ifaceClass"
            String.format("%s [%04X:%04X, %s]", d.productName ?: "USB", d.vendorId, d.productId, typeHint)
        }
    }

    override suspend fun connect(): Boolean = withContext(Dispatchers.IO) {
        try {
            _status.value = ConnectionStatus.Connecting("Đang quét USB-OTG @ $baudRate...")
            val manager = context.getSystemService(Context.USB_SERVICE) as UsbManager
            val drivers = findDrivers(manager)
            if (drivers.isEmpty()) {
                val rawInfo = describeRawDevices(manager.deviceList.values)
                _status.value = ConnectionStatus.Error("Chưa nhận dạng chip Serial. Thấy: $rawInfo")
                return@withContext false
            }

            val driver = drivers.first()
            if (!manager.hasPermission(driver.device)) {
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val permIntent = Intent(ACTION_USB_PERMISSION).setPackage(context.packageName)
                val pending = PendingIntent.getBroadcast(context, 0, permIntent, flags)
                manager.requestPermission(driver.device, pending)
                _status.value = ConnectionStatus.Error(
                    String.format(
                        "Đã thấy %s [%04X:%04X]. Bấm OK cấp quyền USB rồi bấm Kết nối lại.",
                        driver.device.productName ?: "USB-Serial",
                        driver.device.vendorId,
                        driver.device.productId
                    )
                )
                return@withContext false
            }

            val connection = manager.openDevice(driver.device)
                ?: run {
                    _status.value = ConnectionStatus.Error("Không mở được cổng USB (thử rút ra cắm lại).")
                    return@withContext false
                }

            val port = driver.ports.first()
            port.open(connection)
            port.setParameters(baudRate, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
            try {
                port.dtr = true
                port.rts = true
            } catch (_: Exception) {}
            serialPort = port

            val deviceLabel = String.format(
                "%s [%04X:%04X @ %d]",
                driver.device.productName ?: "USB-Serial",
                driver.device.vendorId,
                driver.device.productId,
                baudRate
            )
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
