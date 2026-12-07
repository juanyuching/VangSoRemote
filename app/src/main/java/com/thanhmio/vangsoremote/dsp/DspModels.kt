package com.thanhmio.vangsoremote.dsp

import org.json.JSONArray
import org.json.JSONObject

enum class EqChannel(val label: String) {
    MUSIC("Nhạc"),
    MIC("Micro"),
    ECHO("Echo"),
    MAIN("Main"),
    SUB("Sub"),
    CENTER("Center"),
    SURR("Surr")
}

enum class EqFilterType(val label: String, val code: Int) {
    PEAK("Peak", 0),
    LOW_SHELF("Low Shelf", 1),
    HIGH_SHELF("High Shelf", 2)
}

data class EqBand(
    val index: Int,
    val freqHz: Float,
    val gainDb: Float = 0f,
    val q: Float = 2.0f,
    val filterType: EqFilterType = EqFilterType.PEAK,
    val enabled: Boolean = true
)

data class ChannelEqState(
    val channel: EqChannel,
    val hpfHz: Float = 20f,
    val hpfEnabled: Boolean = false,
    val lpfHz: Float = 20000f,
    val lpfEnabled: Boolean = false,
    val bypass: Boolean = false,
    val bands: List<EqBand>
)

data class MicProcessingState(
    val feedbackLevel: Int = 2,
    val hpfHz: Int = 79,
    val compThresholdDbu: Int = 0,
    val compRatio: Float = 2.0f,
    val noiseGateDb: Int = -70
)

data class EchoState(
    val level: Int = 90,
    val direct: Int = 20,
    val preDelayMs: Int = 27,
    val delayMs: Int = 232,
    val repeatPct: Int = 56,
    val hpfHz: Int = 100,
    val lpfHz: Int = 10500
)

data class ReverbState(
    val level: Int = 50,
    val direct: Int = 10,
    val preDelayMs: Int = 0,
    val timeMs: Int = 2690,
    val hpfHz: Int = 101,
    val lpfHz: Int = 12700
)

data class OutputChannelState(
    val name: String,
    val musicMix: Int = 100,
    val micMix: Int = 100,
    val echoMix: Int = 100,
    val reverbMix: Int = 100,
    val delayMs: Float = 0f,
    val invertPhase: Boolean = false,
    val muted: Boolean = false
)

data class DspState(
    val modelId: String = "db_pro2",
    val modelName: String = "dB PRO2 / F35",
    val protocolFamily: String = "db_pro2",
    val baudRate: Int = 57600,
    val defaultWifiIp: String = "192.168.168.168",
    val defaultWifiPort: Int = 8889,
    val maxVolume: Int = 84,
    val modeCount: Int = 10,
    val feedbackMaxLevel: Int = 4,
    val activeMode: Int = 1,
    val modeNames: Map<Int, String> = (1..10).associateWith { "Mode $it" },
    val musicVol: Int = 15,
    val micVol: Int = 30,
    val effectVol: Int = 38,
    val musicMute: Boolean = false,
    val micMute: Boolean = false,
    val effectMute: Boolean = false,
    val micProc: MicProcessingState = MicProcessingState(),
    val echo: EchoState = EchoState(),
    val reverb: ReverbState = ReverbState(),
    val eqMap: Map<EqChannel, ChannelEqState> = emptyMap(),
    val outputs: List<OutputChannelState> = defaultOutputs()
) {
    fun currentModeLabel(): String {
        val name = modeNames[activeMode] ?: "Mode $activeMode"
        return "Mode $activeMode: $name"
    }

    fun toPresetJson(): String {
        val root = JSONObject()
        root.put("modelId", modelId)
        root.put("modelName", modelName)
        root.put("protocolFamily", protocolFamily)
        root.put("activeMode", activeMode)
        root.put("activeModeName", modeNames[activeMode] ?: "Mode $activeMode")
        root.put("musicVol", musicVol)
        root.put("micVol", micVol)
        root.put("effectVol", effectVol)

        root.put("micProc", JSONObject().apply {
            put("feedbackLevel", micProc.feedbackLevel)
            put("hpfHz", micProc.hpfHz)
            put("compThresholdDbu", micProc.compThresholdDbu)
            put("compRatio", micProc.compRatio)
        })

        root.put("echo", JSONObject().apply {
            put("level", echo.level)
            put("direct", echo.direct)
            put("preDelayMs", echo.preDelayMs)
            put("delayMs", echo.delayMs)
            put("repeatPct", echo.repeatPct)
            put("hpfHz", echo.hpfHz)
            put("lpfHz", echo.lpfHz)
        })

        root.put("reverb", JSONObject().apply {
            put("level", reverb.level)
            put("direct", reverb.direct)
            put("preDelayMs", reverb.preDelayMs)
            put("timeMs", reverb.timeMs)
            put("hpfHz", reverb.hpfHz)
            put("lpfHz", reverb.lpfHz)
        })

        val eqJson = JSONObject()
        eqMap.forEach { (ch, state) ->
            val arr = JSONArray()
            state.bands.forEach { b ->
                arr.put(JSONObject().apply {
                    put("i", b.index)
                    put("f", b.freqHz)
                    put("g", b.gainDb)
                    put("q", b.q)
                    put("t", b.filterType.code)
                })
            }
            eqJson.put(ch.name, arr)
        }
        root.put("eq", eqJson)
        return root.toString(2)
    }

    companion object {
        fun defaultOutputs(): List<OutputChannelState> = listOf(
            OutputChannelState("Main L/R", musicMix = 100, micMix = 100, echoMix = 100, reverbMix = 100),
            OutputChannelState("Subwoofer", musicMix = 100, micMix = 0, echoMix = 0, reverbMix = 0),
            OutputChannelState("Center", musicMix = 60, micMix = 100, echoMix = 80, reverbMix = 80),
            OutputChannelState("Surround L/R", musicMix = 80, micMix = 90, echoMix = 100, reverbMix = 100)
        )
    }
}
