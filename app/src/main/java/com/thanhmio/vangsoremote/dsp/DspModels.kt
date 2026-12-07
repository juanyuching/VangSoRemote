package com.thanhmio.vangsoremote.dsp

import org.json.JSONArray
import org.json.JSONObject

enum class EqChannel(val label: String) {
    MUSIC("Nhạc"),
    MIC("Micro"),
    MAIN("Main"),
    SUB("Sub"),
    CENTER("Center"),
    SURR("Surr")
}

data class EqBand(
    val index: Int,
    val freqHz: Float,
    val gainDb: Float = 0f,
    val q: Float = 2.0f,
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

data class EchoState(
    val level: Int = 65,
    val direct: Int = 100,
    val preDelayMs: Int = 20,
    val delayMs: Int = 220,
    val repeatPct: Int = 55,
    val hpfHz: Int = 120,
    val lpfHz: Int = 8500
)

data class ReverbState(
    val level: Int = 45,
    val direct: Int = 100,
    val preDelayMs: Int = 35,
    val timeMs: Int = 2600,
    val hpfHz: Int = 150,
    val lpfHz: Int = 9000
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
    val modelId: String = "x5",
    val modelName: String = "X5 / X6",
    val protocolFamily: String = "x_series",
    val baudRate: Int = 115200,
    val defaultWifiIp: String = "192.168.4.1",
    val defaultWifiPort: Int = 5000,
    val maxVolume: Int = 84,
    val modeCount: Int = 4,
    val feedbackMaxLevel: Int = 3,
    val activeMode: Int = 1,
    val musicVol: Int = 32,
    val micVol: Int = 35,
    val effectVol: Int = 34,
    val musicMute: Boolean = false,
    val micMute: Boolean = false,
    val effectMute: Boolean = false,
    val feedbackLevel: Int = 2,
    val echo: EchoState = EchoState(),
    val reverb: ReverbState = ReverbState(),
    val eqMap: Map<EqChannel, ChannelEqState> = emptyMap(),
    val outputs: List<OutputChannelState> = defaultOutputs()
) {
    fun toPresetJson(): String {
        val root = JSONObject()
        root.put("modelId", modelId)
        root.put("modelName", modelName)
        root.put("protocolFamily", protocolFamily)
        root.put("activeMode", activeMode)
        root.put("musicVol", musicVol)
        root.put("micVol", micVol)
        root.put("effectVol", effectVol)
        root.put("feedbackLevel", feedbackLevel)

        root.put("echo", JSONObject().apply {
            put("level", echo.level)
            put("direct", echo.direct)
            put("preDelayMs", echo.preDelayMs)
            put("delayMs", echo.delayMs)
            put("repeatPct", echo.repeatPct)
        })

        root.put("reverb", JSONObject().apply {
            put("level", reverb.level)
            put("direct", reverb.direct)
            put("preDelayMs", reverb.preDelayMs)
            put("timeMs", reverb.timeMs)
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
