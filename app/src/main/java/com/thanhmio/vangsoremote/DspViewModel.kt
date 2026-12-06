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

    private val _state: MutableStateFlow<DspState>
    val state: StateFlow<DspState>

    var wifiIp: String
        get() = prefs.lastWifiIp
        set(value) { prefs.lastWifiIp = value }

    var wifiPort: Int
        get() = prefs.lastWifiPort
        set(value) { prefs.lastWifiPort = value }

    private var statusJob: Job? = null
    private var throttleJob: Job? = null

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
        maxVolume = profile.maxVolume,
        modeCount = profile.modes,
        feedbackMaxLevel = profile.feedbackLevels,
        eqMap = profile.defaultEqMap
    )

    fun selectCatalogModel(model: CatalogModel) {
        prefs.lastModelId = model.id
        activeProfile = repo.loadDeviceProfile(model.profilePath)
        driver = ProtocolDriverFactory.getDriver(activeProfile.protocolFamily)
        _state.value = buildInitialState(activeProfile)
    }

    fun connectDemo() = switchTransport(DemoTransport())

    fun connectUsb() = switchTransport(UsbOtgTransport(getApplication(), activeProfile.baudRate))

    fun connectWifi(ip: String, port: Int) {
        wifiIp = ip
        wifiPort = port
        switchTransport(WifiSocketTransport(getApplication(), ip, port))
    }

    fun disconnect() {
        viewModelScope.launch {
            transport.disconnect()
            _connectionStatus.value = ConnectionStatus.Disconnected
        }
    }

    private fun switchTransport(newTransport: DspTransport) {
        viewModelScope.launch {
            transport.disconnect()
            statusJob?.cancel()
            transport = newTransport
            statusJob = launch {
                transport.status.collect { _connectionStatus.value = it }
            }
            transport.connect()
        }
    }

    private fun sendThrottled(frame: ByteArray) {
        throttleJob?.cancel()
        throttleJob = viewModelScope.launch {
            delay(35)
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
        viewModelScope.launch { transport.send(driver.buildRecallModeFrame(mode)) }
    }

    fun saveMode(mode: Int) {
        _state.update { it.copy(activeMode = mode) }
        viewModelScope.launch { transport.send(driver.buildSaveModeFrame(mode)) }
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
