package com.thanhmio.vangsoremote.data

import android.content.Context

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("vangso_remote_prefs", Context.MODE_PRIVATE)

    var lastModelId: String
        get() = prefs.getString("last_model_id", "db_pro2") ?: "db_pro2"
        set(value) = prefs.edit().putString("last_model_id", value).apply()

    var lastWifiIp: String
        get() = prefs.getString("last_wifi_ip", "192.168.168.168") ?: "192.168.168.168"
        set(value) = prefs.edit().putString("last_wifi_ip", value).apply()

    var lastWifiPort: Int
        get() = prefs.getInt("last_wifi_port", 8889)
        set(value) = prefs.edit().putInt("last_wifi_port", value).apply()
}
