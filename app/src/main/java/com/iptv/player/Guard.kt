package com.iptv.player
import android.app.Activity
import android.content.Context
import android.widget.Toast
import java.security.MessageDigest

// Parental PIN (4 digits). Only a salted hash is stored. After a correct entry it stays unlocked for 10 minutes.
object Guard {
    @Volatile private var until = 0L
    private fun p(c: Context) = c.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)
    private fun h(pin: String): String = MessageDigest.getInstance("SHA-256").digest(("taj:" + pin).toByteArray()).joinToString("") { "%02x".format(it) }
    fun hasPin(c: Context) = p(c).getString("PIN_H", null) != null
    fun setPin(c: Context, pin: String) { p(c).edit().putString("PIN_H", h(pin)).apply(); until = System.currentTimeMillis() + 10 * 60 * 1000L }
    fun clearPin(c: Context) { p(c).edit().remove("PIN_H").apply(); until = 0L }
    fun check(c: Context, pin: String) = p(c).getString("PIN_H", null) == h(pin)
    fun require(a: Activity, then: () -> Unit) {
        if (!hasPin(a) || System.currentTimeMillis() < until) { then(); return }
        askPin(a, a.getString(R.string.x_pin_enter)) { pin ->
            if (check(a, pin)) { until = System.currentTimeMillis() + 10 * 60 * 1000L; then(); true }
            else { Toast.makeText(a, a.getString(R.string.x_pin_wrong), Toast.LENGTH_SHORT).show(); false }
        }
    }
}
