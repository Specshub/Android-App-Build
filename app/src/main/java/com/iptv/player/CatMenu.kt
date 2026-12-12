package com.iptv.player
import android.app.Activity
import android.widget.Toast

// Long-press menu for a category row. ids = the categories currently displayed, in display order (used for reordering).
fun catMenu(a: Activity, t: String, r: Row, ids: List<String>, refresh: () -> Unit) {
    fun mv(d: Int) {
        val l = ids.toMutableList(); val i = l.indexOf(r.id); if (i < 0) return
        l.removeAt(i); l.add((i + d).coerceIn(0, l.size), r.id); CatStore.setOrder(a, t, l); refresh()
    }
    val items = mutableListOf<PanelItem>()
    items.add(PanelItem(a.getString(R.string.x_cat_top), false) { mv(-ids.size) })
    items.add(PanelItem(a.getString(R.string.x_cat_up), false) { mv(-1) })
    items.add(PanelItem(a.getString(R.string.x_cat_down), false) { mv(1) })
    val shown = r.title.removePrefix("\uD83D\uDD12 ")
    items.add(PanelItem(a.getString(R.string.x_cat_rename), false) {
        askText(a, a.getString(R.string.x_cat_rename), shown) { n -> CatStore.setCatName(a, t, r.id, n.ifEmpty { null }); refresh() }
    })
    val hid = r.id in CatStore.hidden(a, t)
    val auto = !hid && r.id in CatStore.lockedIds(a, t)
    if (auto) {
        items.add(PanelItem(a.getString(R.string.x_cat_auto_locked), true) { Toast.makeText(a, a.getString(R.string.x_cat_auto_hint), Toast.LENGTH_LONG).show() })
    } else {
        items.add(PanelItem(a.getString(if (hid) R.string.x_cat_unprotect else R.string.x_cat_protect), hid) {
            if (hid) Guard.require(a) { CatStore.setHidden(a, t, r.id, false); refresh() }
            else {
                CatStore.setHidden(a, t, r.id, true); refresh()
                if (!Guard.hasPin(a)) Toast.makeText(a, a.getString(R.string.x_cat_nopin_hint), Toast.LENGTH_LONG).show()
            }
        })
    }
    showPanel(a, shown, listOf(PanelSection(null, items)))
}
