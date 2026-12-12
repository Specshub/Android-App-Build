package com.iptv.player
import android.widget.Toast
import com.iptv.player.data.model.*

const val GUIDE_ROW = "__guide"
private fun special(id: String) = id == "fav" || id == GUIDE_ROW || id == NEWG || id == PROT || id.startsWith("g:")

fun liveRows(a: LiveActivity): List<Row> {
    val cats = CatStore.apply(a, "live", a.rawCats, a.revealed)
    val groups = CatStore.groups(a).map { Row("g:" + it.id, "★ " + it.name) }
    return listOf(Row("fav", a.getString(R.string.cat_fav)), Row(GUIDE_ROW, "📅 " + a.getString(R.string.x_guide_row))) + groups + Row(NEWG, "＋ " + a.getString(R.string.x_grp_new)) + cats
}
fun submitLiveCats(a: LiveActivity) {
    val rows = liveRows(a)
    a.catAdapter.submitList(rows) { a.catAdapter.select(a.curCat.ifEmpty { null }) }
}

fun channelMenu(a: LiveActivity, r: Row): Boolean {
    val s = a.shown.firstOrNull { it.streamId.toString() == r.id } ?: return false
    val fav = FavoritesManager.getFavorites(a).any { it.streamId == s.streamId }
    val items = mutableListOf<PanelItem>()
    items.add(PanelItem(a.getString(if (fav) R.string.x_fav_remove else R.string.x_fav_add), fav) { toggleFav(a, r); if (a.curCat == "fav") selectLiveCat(a, "fav") })
    for (g in CatStore.groups(a)) {
        val inG = g.items.any { it.id == s.streamId }
        items.add(PanelItem("★ " + g.name, inG) {
            val now = CatStore.toggleInGroup(a, g.id, s)
            Toast.makeText(a, a.getString(if (now) R.string.x_grp_added else R.string.x_grp_removed), Toast.LENGTH_SHORT).show()
            if (a.curCat == "g:" + g.id) selectLiveCat(a, a.curCat)
        })
    }
    items.add(PanelItem("＋ " + a.getString(R.string.x_grp_new), false) {
        askText(a, a.getString(R.string.x_grp_name), "") { n ->
            if (n.isNotEmpty()) { val g = CatStore.newGroup(a, n); CatStore.toggleInGroup(a, g.id, s); submitLiveCats(a); Toast.makeText(a, a.getString(R.string.x_grp_added), Toast.LENGTH_SHORT).show() }
        }
    })
    val cur = CatStore.chName(a, s.streamId, nm(s.name))
    items.add(PanelItem(a.getString(R.string.x_ch_rename), false) {
        askText(a, a.getString(R.string.x_ch_rename), cur) { n -> CatStore.setChName(a, s.streamId, n.ifEmpty { null }); filterLive(a, a.b.etSearch.text.toString()) }
    })
    showPanel(a, cur, listOf(PanelSection(null, items)))
    return true
}

fun catMenuLive(a: LiveActivity, r: Row): Boolean {
    if (r.id == "fav" || r.id == GUIDE_ROW || r.id == NEWG || r.id == PROT) return false
    if (r.id.startsWith("g:")) {
        val gid = r.id.substring(2)
        val items = listOf(
            PanelItem(a.getString(R.string.x_cat_rename), false) {
                askText(a, a.getString(R.string.x_cat_rename), r.title.removePrefix("★ ")) { n -> if (n.isNotEmpty()) { CatStore.renameGroup(a, gid, n); submitLiveCats(a) } }
            },
            PanelItem(a.getString(R.string.x_grp_delete), false) {
                val wasCur = a.curCat == r.id
                CatStore.deleteGroup(a, gid); submitLiveCats(a)
                if (wasCur) selectLiveCat(a, "fav")
            })
        showPanel(a, r.title, listOf(PanelSection(null, items)))
        return true
    }
    val ids = a.catAdapter.currentList.map { it.id }.filter { !special(it) }
    catMenu(a, "live", r, ids) { submitLiveCats(a) }
    return true
}
