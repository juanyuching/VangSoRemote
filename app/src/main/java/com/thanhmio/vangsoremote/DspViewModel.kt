package com.thanhmio.vangsoremote

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thanhmio.vangsoremote.data.AppPreferences
import com.thanhmio.vangsoremote.data.BrandGroup
import com.thanhmio.vangsoremote.data.CatalogModel
import com.thanhmio.vangsoremote.data.DeviceProfile
import com.thanhmio.vangsoremote.data.ProfileRepository
import com.thanhmio.vangsoremote.dsp.*
import com.thanhmio.vangsoremote.transport.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayOutputStream

class DspViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = ProfileRepository(app)
    private val prefs = AppPreferences(app)

    val brandCatalog: List<BrandGroup> = repo.loadBrandCatalog()
    private val allModels: List<CatalogModel> = brandCatalog.flatMap { it.models }

    private var activeProfile: DeviceProfile
    private var driver: DspProtocolDriver
    private var transport: DspTransport = DemoTransport()

    private val _connectionStatus = MutableStateFlow<ConnectionStatus>(ConnectionStatus.Disconnected)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _hexLog = MutableStateFlow<List<String>>(emptyList())
    val hexLog: StateFlow<List<String>> = _hexLog.asStateFlow()

    private val _state: MutableStateFlow<DspState>
    val state: StateFlow<DspState>

    var wifiIp: String
        get() = prefs.lastWifiIp
        set(value) { prefs.lastWifiIp = value }

    var wifiPort: Int
        get() = prefs.lastWifiPort
        set(value) { prefs.lastWifiPort = value }

    private var statusJob: Job? = null
    private var rxJob: Job? = null
    private var throttleJob: Job? = null
    private val rxAccumulator = ByteArrayOutputStream()
    private var pendingModeNameIndex = -1

    init {
        val saved = allModels.firstOrNull { it.id == prefs.lastModelId } ?: allModels.first()
        activeProfile = repo.loadDeviceProfile(saved.profilePath)
        driver = ProtocolDriverFactory.getDriver(activeProfile.protocolFamily)
        _state = MutableStateFlow(buildInitialState(activeProfile))
        state = _state.asStateFlow()
    }

    private fun buildInitialState(profile: DeviceProfile): DspState = DspState(
        modelId = profile.id,
        modelName = profile.displayName,
        protocolFamily = profile.protocolFamily,
        baudRate = profile.baudRate,
        defaultWifiIp = profile.defaultWifiIp,
        defaultWifiPort = profile.defaultWifiPort,
        maxVolume = profile.maxVolume,
        modeCount = profile.modes,
        feedbackMaxLevel = profile.feedbackLevels,
        eqMap = profile.defaultEqMap
    )

    private fun appendLog(line: String) {
        _hexLog.update { (it + line).takeLast(14) }
    }

    private fun ByteArray.toHexPreview(): String =
        take(20).joinToString(" ") { String.format("%02X", it) } + if (size > 20) " ..." else ""

    fun selectCatalogModel(model: CatalogModel) {
        prefs.lastModelId = model.id
        activeProfile = repo.loadDeviceProfile(model.profilePath)
        driver = ProtocolDriverFactory.getDriver(activeProfile.protocolFamily)
        wifiIp = activeProfile.defaultWifiIp
        wifiPort = activeProfile.defaultWifiPort
        _state.value = buildInitialState(activeProfile)
        appendLog("Chọn ${activeProfile.displayName} (${activeProfile.baudRate} 8N1)")
    }

    fun connectDemo() = switchTransport(DemoTransport(), performHandshake = false)

    fun connectUsb() = switchTransport(UsbOtgTransport(getApplication(), activeProfile.baudRate), performHandshake = true)

    fun connectWifi(ip: String, port: Int) {
        wifiIp = ip
        wifiPort = port
        switchTransport(WifiSocketTransport(getApplication(), ip, port), performHandshake = true)
    }

    fun sendManualPing() {
        viewModelScope.launch {
            val pkt = driver.buildPingFrame()
            appendLog("TX Ping (${pkt.size}B): ${pkt.toHexPreview()}")
            transport.send(pkt)
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            rxJob?.cancel()
            transport.disconnect()
            _connectionStatus.value = ConnectionStatus.Disconnected
        }
    }

    private fun switchTransport(newTransport: DspTransport, performHandshake: Boolean) {
        viewModelScope.launch {
            rxJob?.cancel()
            transport.disconnect()
            statusJob?.cancel()
            rxAccumulator.reset()

            transport = newTransport
            statusJob = launch {
                transport.status.collect { _connectionStatus.value = it }
            }
            rxJob = launch {
                transport.incomingFrames.collect { chunk ->
                    appendLog("RX (${chunk.size}B): ${chunk.toHexPreview()}")
                    synchronized(rxAccumulator) {
                        rxAccumulator.write(chunk)
                        if (activeProfile.protocolFamily == "x_series") {
                            tryDecodeX5MicBlock(rxAccumulator.toByteArray())
                        } else if (activeProfile.protocolFamily == "db_pro2") {
                            tryDecodeDbPro2Frames()
                        }
                    }
                }
            }

            val ok = transport.connect()
            if (ok && performHandshake) {
                val ping = driver.buildPingFrame()
                appendLog("TX Connect: ${ping.toHexPreview()}")
                transport.send(ping)
                delay(200)

                val d = driver
                if (d is DbPro2ProtocolDriver) {
                    // Doc Mode hien tai & 3 Volume that tu vang dB PRO2
                    val reads = listOf(
                        DbPro2ProtocolDriver.SYS_CALL_MODE to "Mode",
                        DbPro2ProtocolDriver.SYS_MUSIC_VOL to "MusicVol",
                        DbPro2ProtocolDriver.SYS_MIC_VOL to "MicVol",
                        DbPro2ProtocolDriver.SYS_EFFECT_VOL to "EffVol"
                    )
                    for ((addr, label) in reads) {
                        val pkt = d.buildReadSystemParam(addr)
                        appendLog("TX Read $label: ${pkt.toHexPreview()}")
                        transport.send(pkt)
                        delay(160)
                    }
                    // Doc ten 6 Mode dang luu tren vang
                    for (m in 0 until 6) {
                        pendingModeNameIndex = m
                        val pkt = d.buildReadModeName(m)
                        transport.send(pkt)
                        delay(160)
                    }
                } else {
                    synchronized(rxAccumulator) { rxAccumulator.reset() }
                    val readMic = driver.buildReadMicBlockFrame()
                    appendLog("TX Read: ${readMic.toHexPreview()}")
                    transport.send(readMic)
                }
            }
        }
    }

    private fun tryDecodeDbPro2Frames() {
        val data = rxAccumulator.toByteArray()
        var i = 0
        var consumed = 0
        while (i + 4 <= data.size) {
            if ((data[i].toInt() and 0xFF) == 0xFC && (data[i + 1].toInt() and 0xFF) == 0xB9) {
                val bodyLen = data[i + 2].toInt() and 0xFF
                val totalLen = bodyLen + 3
                if (i + totalLen > data.size) break

                val cmd = data[i + 3].toInt() and 0xFF
                val mod = data[i + 4].toInt() and 0xFF
                if (cmd == 0xA0 && mod == 0x0A && totalLen >= 7) {
                    val addr = data[i + 5].toInt() and 0xFF
                    if (addr == 0x00 && totalLen > 7) {
                        val rawName = ByteArray(totalLen - 7) { idx ->
                            (((data[i + 6 + idx].toInt() and 0xFF) + 0x20) and 0xFF).toByte()
                        }
                        val nameStr = rawName.toString(Charsets.UTF_8).trim { it <= ' ' }
                        appendLog("Mode M${pendingModeNameIndex + 1}: $nameStr")
                    } else if (totalLen >= 9) {
                        val v = (data[i + 6].toInt() and 0xFF) or ((data[i + 7].toInt() and 0xFF) shl 8)
                        when (addr) {
                            DbPro2ProtocolDriver.SYS_CALL_MODE -> {
                                val mode1 = (v + 1).coerceIn(1, _state.value.modeCount)
                                _state.update { it.copy(activeMode = mode1) }
                                appendLog("-> Đang chạy Mode M$mode1")
                            }
                            DbPro2ProtocolDriver.SYS_MUSIC_VOL -> {
                                _state.update { it.copy(musicVol = v.coerceIn(0, it.maxVolume)) }
                                appendLog("-> Music Vol = $v")
                            }
                            DbPro2ProtocolDriver.SYS_MIC_VOL -> {
                                _state.update { it.copy(micVol = v.coerceIn(0, it.maxVolume)) }
                                appendLog("-> Mic Vol = $v")
                            }
                            DbPro2ProtocolDriver.SYS_EFFECT_VOL -> {
                                _state.update { it.copy(effectVol = v.coerceIn(0, it.maxVolume)) }
                                appendLog("-> Effect Vol = $v")
                            }
                        }
                    }
                }
                i += totalLen
                consumed = i
            } else {
                i++
                consumed = i
            }
        }
        if (consumed > 0) {
            val remaining = data.copyOfRange(consumed, data.size)
            rxAccumulator.reset()
            rxAccumulator.write(remaining)
        }
    }

    private fun tryDecodeX5MicBlock(resp: ByteArray) {
        val needed = 4 + XSeriesProtocolDriver.PEQ_START_OFFSET + 15 * XSeriesProtocolDriver.PEQ_STRIDE
        if (resp.size < needed) return
        val payload = resp.copyOfRange(4, resp.size)

        val decoded = mutableListOf<EqBand>()
        var validCount = 0
        for (i in 0 until 15) {
            val off = XSeriesProtocolDriver.PEQ_START_OFFSET + i * XSeriesProtocolDriver.PEQ_STRIDE
            val fRaw = (payload[off].toInt() and 0xFF) or ((payload[off + 1].toInt() and 0xFF) shl 8)
            val gRaw = ((payload[off + 2].toInt() and 0xFF) or (payload[off + 3].toInt() shl 8)).toShort().toInt()
            val qRaw = (payload[off + 4].toInt() and 0xFF) or ((payload[off + 5].toInt() and 0xFF) shl 8)

            val freq = fRaw.toFloat()
            val gain = gRaw / 10f
            val q = qRaw / 100f
            if (freq in 20f..20000f && gain in -20f..20f && q in 0.3f..35f) {
                validCount++
                decoded.add(EqBand(index = i + 1, freqHz = freq, gainDb = gain, q = q))
            } else {
                decoded.add(EqBand(index = i + 1, freqHz = 1000f, gainDb = 0f, q = 2.0f))
            }
        }

        if (validCount >= 10) {
            _state.update { cur ->
                val curMic = cur.eqMap[EqChannel.MIC] ?: return@update cur
                cur.copy(eqMap = cur.eqMap.toMutableMap().apply {
                    put(EqChannel.MIC, curMic.copy(bands = decoded))
                })
            }
            appendLog("Đã nạp 15 cần Mic PEQ gốc từ X5!")
            rxAccumulator.reset()
        }
    }

    private fun sendThrottled(frame: ByteArray) {
        throttleJob?.cancel()
        throttleJob = viewModelScope.launch {
            delay(40)
            appendLog("TX (${frame.size}B): ${frame.toHexPreview()}")
            transport.send(frame)
        }
    }

    fun setMusicVol(v: Int) {
        val clamped = v.coerceIn(0, _state.value.maxVolume)
        _state.update { it.copy(musicVol = clamped) }
        sendThrottled(driver.buildVolumeFrame(0x01, clamped))
    }

    fun setMicVol(v: Int) {
        val clamped = v.coerceIn(0, _state.value.maxVolume)
        _state.update { it.copy(micVol = clamped) }
        sendThrottled(driver.buildVolumeFrame(0x02, clamped))
    }

    fun setEffectVol(v: Int) {
        val clamped = v.coerceIn(0, _state.value.maxVolume)
        _state.update { it.copy(effectVol = clamped) }
        sendThrottled(driver.buildVolumeFrame(0x03, clamped))
    }

    fun toggleMusicMute() {
        val next = !_state.value.musicMute
        _state.update { it.copy(musicMute = next) }
        viewModelScope.launch { transport.send(driver.buildMuteFrame(0x01, next)) }
    }

    fun toggleMicMute() {
        val next = !_state.value.micMute
        _state.update { it.copy(micMute = next) }
        viewModelScope.launch { transport.send(driver.buildMuteFrame(0x02, next)) }
    }

    fun toggleEffectMute() {
        val next = !_state.value.effectMute
        _state.update { it.copy(effectMute = next) }
        viewModelScope.launch { transport.send(driver.buildMuteFrame(0x03, next)) }
    }

    fun setFeedbackLevel(level: Int) {
        val clamped = level.coerceIn(0, _state.value.feedbackMaxLevel)
        _state.update { it.copy(feedbackLevel = clamped) }
        viewModelScope.launch { transport.send(driver.buildFeedbackFrame(clamped)) }
    }

    fun recallMode(mode: Int) {
        _state.update { it.copy(activeMode = mode) }
        viewModelScope.launch {
            val pkt = driver.buildRecallModeFrame(mode)
            appendLog("TX Gọi M$mode: ${pkt.toHexPreview()}")
            transport.send(pkt)
        }
    }

    fun saveMode(mode: Int) {
        _state.update { it.copy(activeMode = mode) }
        viewModelScope.launch {
            val pkt = driver.buildSaveModeFrame(mode)
            appendLog("TX Lưu M$mode: ${pkt.toHexPreview()}")
            transport.send(pkt)
        }
    }

    fun updateEqBand(channel: EqChannel, updatedBand: EqBand) {
        _state.update { current ->
            val chEq = current.eqMap[channel] ?: return@update current
            val newBands = chEq.bands.map { if (it.index == updatedBand.index) updatedBand else it }
            current.copy(eqMap = current.eqMap.toMutableMap().apply { put(channel, chEq.copy(bands = newBands)) })
        }
        sendThrottled(driver.buildEqBandFrame(channel, updatedBand))
    }

    fun updateChannelFilter(channel: EqChannel, hpfHz: Float? = null, hpfEnabled: Boolean? = null, bypass: Boolean? = null) {
        _state.update { current ->
            val chEq = current.eqMap[channel] ?: return@update current
            val next = chEq.copy(
                hpfHz = hpfHz ?: chEq.hpfHz,
                hpfEnabled = hpfEnabled ?: chEq.hpfEnabled,
                bypass = bypass ?: chEq.bypass
            )
            current.copy(eqMap = current.eqMap.toMutableMap().apply { put(channel, next) })
        }
    }

    fun resetChannelEq(channel: EqChannel) {
        _state.update { current ->
            val chEq = current.eqMap[channel] ?: return@update current
            val flat = chEq.copy(bands = chEq.bands.map { it.copy(gainDb = 0f, q = 2.0f) })
            current.copy(eqMap = current.eqMap.toMutableMap().apply { put(channel, flat) })
        }
    }

    fun updateEcho(transform: (EchoState) -> EchoState) {
        _state.update { it.copy(echo = transform(it.echo)) }
    }

    fun updateReverb(transform: (ReverbState) -> ReverbState) {
        _state.update { it.copy(reverb = transform(it.reverb)) }
    }

    fun updateOutput(index: Int, transform: (OutputChannelState) -> OutputChannelState) {
        _state.update { current ->
            val list = current.outputs.toMutableList()
            if (index in list.indices) list[index] = transform(list[index])
            current.copy(outputs = list)
        }
    }

    fun importPresetJson(rawJson: String): Boolean {
        return try {
            val root = JSONObject(rawJson)
            _state.update { cur ->
                val echoObj = root.optJSONObject("echo")
                val revObj = root.optJSONObject("reverb")
                cur.copy(
                    musicVol = root.optInt("musicVol", cur.musicVol).coerceIn(0, cur.maxVolume),
                    micVol = root.optInt("micVol", cur.micVol).coerceIn(0, cur.maxVolume),
                    effectVol = root.optInt("effectVol", cur.effectVol).coerceIn(0, cur.maxVolume),
                    feedbackLevel = root.optInt("feedbackLevel", cur.feedbackLevel).coerceIn(0, cur.feedbackMaxLevel),
                    echo = if (echoObj != null) cur.echo.copy(
                        level = echoObj.optInt("level", cur.echo.level),
                        delayMs = echoObj.optInt("delayMs", cur.echo.delayMs),
                        repeatPct = echoObj.optInt("repeatPct", cur.echo.repeatPct)
                    ) else cur.echo,
                    reverb = if (revObj != null) cur.reverb.copy(
                        level = revObj.optInt("level", cur.reverb.level),
                        timeMs = revObj.optInt("timeMs", cur.reverb.timeMs)
                    ) else cur.reverb
                )
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
