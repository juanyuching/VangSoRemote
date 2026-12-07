package com.thanhmio.vangsoremote.data

import android.content.Context
import com.thanhmio.vangsoremote.dsp.ChannelEqState
import com.thanhmio.vangsoremote.dsp.EqBand
import com.thanhmio.vangsoremote.dsp.EqChannel
import org.json.JSONObject

data class CatalogModel(
    val id: String,
    val name: String,
    val brand: String,
    val family: String,
    val profilePath: String,
    val transports: List<String>
)

data class BrandGroup(
    val brand: String,
    val models: List<CatalogModel>
)

data class DeviceProfile(
    val id: String,
    val displayName: String,
    val protocolFamily: String,
    val baudRate: Int,
    val defaultWifiIp: String,
    val defaultWifiPort: Int,
    val maxVolume: Int,
    val modes: Int,
    val feedbackLevels: Int,
    val defaultEqMap: Map<EqChannel, ChannelEqState>
)

class ProfileRepository(private val context: Context) {

    fun loadBrandCatalog(): List<BrandGroup> {
        val raw = context.assets.open("catalog.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val brandsArr = root.getJSONArray("brands")
        val groups = mutableListOf<BrandGroup>()
        for (i in 0 until brandsArr.length()) {
            val bObj = brandsArr.getJSONObject(i)
            val brandName = bObj.getString("brand")
            val modelsArr = bObj.getJSONArray("models")
            val models = mutableListOf<CatalogModel>()
            for (j in 0 until modelsArr.length()) {
                val m = modelsArr.getJSONObject(j)
                val tArr = m.getJSONArray("transports")
                val transports = List(tArr.length()) { idx -> tArr.getString(idx) }
                models.add(
                    CatalogModel(
                        id = m.getString("id"),
                        name = m.getString("name"),
                        brand = brandName,
                        family = m.getString("family"),
                        profilePath = m.getString("profilePath"),
                        transports = transports
                    )
                )
            }
            groups.add(BrandGroup(brandName, models))
        }
        return groups
    }

    fun loadDeviceProfile(profilePath: String): DeviceProfile {
        val raw = context.assets.open(profilePath).bufferedReader().use { it.readText() }
        val obj = JSONObject(raw)
        val channelsObj = obj.getJSONObject("channels")
        val eqMap = linkedMapOf<EqChannel, ChannelEqState>()

        EqChannel.entries.forEach { ch ->
            if (channelsObj.has(ch.name)) {
                val c = channelsObj.getJSONObject(ch.name)
                val freqArr = c.getJSONArray("freqs")
                val bands = List(freqArr.length()) { idx ->
                    EqBand(index = idx + 1, freqHz = freqArr.getDouble(idx).toFloat())
                }
                val hpf = c.optDouble("hpfDefault", 20.0).toFloat()
                val hasLpf = c.has("lpfDefault")
                val lpf = c.optDouble("lpfDefault", 20000.0).toFloat()
                eqMap[ch] = ChannelEqState(
                    channel = ch,
                    hpfHz = hpf,
                    hpfEnabled = ch == EqChannel.MIC || ch == EqChannel.SUB,
                    lpfHz = lpf,
                    lpfEnabled = hasLpf,
                    bands = bands
                )
            }
        }

        return DeviceProfile(
            id = obj.getString("id"),
            displayName = obj.getString("displayName"),
            protocolFamily = obj.getString("protocolFamily"),
            baudRate = obj.optInt("baudRate", 57600),
            defaultWifiIp = obj.optString("defaultWifiIp", "192.168.168.168"),
            defaultWifiPort = obj.optInt("defaultWifiPort", 8889),
            maxVolume = obj.optInt("maxVolume", 84),
            modes = obj.optInt("modes", 10),
            feedbackLevels = obj.optInt("feedbackLevels", 4),
            defaultEqMap = eqMap
        )
    }
}
