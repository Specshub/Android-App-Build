package com.iptv.player
import android.content.Context

object AppCfg {
    @Volatile var dohMode = 0
    @Volatile var afrMode = 1
    @Volatile var epgOffsetH = 0
    fun load(c: Context) {
        val p = c.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)
        dohMode = p.getInt("DOH", 0); afrMode = p.getInt("AFR", 1); epgOffsetH = p.getInt("EPG_OFF", 0)
    }
}
