package com.iptv.player
import android.content.Context
import android.view.View
import com.iptv.player.data.local.DeviceManager

fun showPane(a: SettingsActivity, i: Int) {
    val panes = listOf<View>(a.b.paneAccount, a.b.paneGeneral, a.b.panePlayer) + listOfNotNull(a.extraPane)
    val tabs = listOf<View>(a.b.tabAccount, a.b.tabGeneral, a.b.tabPlayer) + listOfNotNull(a.extraTab)
    panes.forEachIndexed { k, v -> v.visibility = if (k == i) View.VISIBLE else View.GONE }
    tabs.forEachIndexed { k, t -> t.isSelected = k == i }
}
fun setupSettings(a: SettingsActivity) {
    val p = a.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)
    a.b.vExpiry.text = p.getString("SUBTXT", null)?.takeIf { it.isNotEmpty() } ?: p.getString("EXPIRES", null)?.takeIf { it.isNotEmpty() } ?: "—"
    a.b.vKey.text = DeviceManager.getKey(a); a.b.vMac.text = DeviceManager.getMac(a)
    a.b.vVersion.text = a.packageManager.getPackageInfo(a.packageName, 0).versionName ?: "1.0"
    a.b.tabAccount.setOnClickListener { showPane(a, 0) }; a.b.tabGeneral.setOnClickListener { showPane(a, 1) }; a.b.tabPlayer.setOnClickListener { showPane(a, 2) }
    a.b.btnTheme.setOnClickListener { toggleTheme(a) }
    a.b.btnLogout.setOnClickListener { performLogout(a) }
    a.b.swAuto.isChecked = p.getBoolean("AUTO_PLAY", true); a.b.swAuto.setOnCheckedChangeListener { _, on -> p.edit().putBoolean("AUTO_PLAY", on).apply() }
    a.b.vDevice.text = android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL
    a.b.swFill.isChecked = p.getBoolean("FILL_SCREEN", true); a.b.swFill.setOnCheckedChangeListener { _, on -> p.edit().putBoolean("FILL_SCREEN", on).remove("VIDEO_MODE").apply() }
    a.b.swNext.isChecked = p.getBoolean("AUTO_NEXT", true); a.b.swNext.setOnCheckedChangeListener { _, on -> p.edit().putBoolean("AUTO_NEXT", on).apply() }
    addPrivacyRow(a, R.id.paneGeneral, a.b.btnTheme)
    buildAdvancedTab(a)
    showPane(a, 0)
}
