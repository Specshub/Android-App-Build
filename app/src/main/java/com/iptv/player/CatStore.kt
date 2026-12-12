package com.iptv.player
import android.content.Context
import com.iptv.player.data.model.LiveStream
import org.json.JSONArray
import org.json.JSONObject

const val PROT = "__prot"
const val NEWG = "__newg"
private const val LOCK = "\uD83D\uDD12 "

class GItem(val id: Int, val name: String, val icon: String?, val cat: String)
class Grp(val id: String, var name: String, val items: MutableList<GItem>)

// Local-only user choices (hidden/protected categories, order, renames, custom groups). Never touches the data downloaded from the provider.
object CatStore {
    private fun p(c: Context) = c.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)

    fun hidden(c: Context, t: String): Set<String> = p(c).getStringSet("HID_$t", null) ?: emptySet()
    fun setHidden(c: Context, t: String, id: String, on: Boolean) {
        val s = hidden(c, t).toMutableSet(); if (on) s.add(id) else s.remove(id)
        p(c).edit().putStringSet("HID_$t", s).apply()
    }
    fun clearHidden(c: Context) { p(c).edit().remove("HID_live").remove("HID_vod").remove("HID_series").putBoolean("LOCK_ADULT", false).apply() }
    fun adultAuto(c: Context) = p(c).getBoolean("LOCK_ADULT", true)
    fun setAdultAuto(c: Context, on: Boolean) { p(c).edit().putBoolean("LOCK_ADULT", on).apply() }

    // ids that must stay out of lists and search: user-protected ones + (live only) adult categories detected by name
    fun lockedIds(c: Context, t: String): Set<String> = (p(c).getStringSet("LCK_$t", null) ?: emptySet()) + hidden(c, t)
    fun noteAdult(c: Context, t: String, cats: List<Pair<String, String>>) {
        if (t != "live") return
        val ids = if (adultAuto(c)) cats.filter { adultCat(it.second) }.map { it.first }.toSet() else emptySet()
        p(c).edit().putStringSet("LCK_$t", ids).apply()
    }

    fun order(c: Context, t: String): List<String> = (p(c).getString("ORD_$t", "") ?: "").split(",").filter { it.isNotEmpty() }
    fun setOrder(c: Context, t: String, l: List<String>) { p(c).edit().putString("ORD_$t", l.joinToString(",")).apply() }
    fun catName(c: Context, t: String, id: String, orig: String): String = p(c).getString("CN_${t}_$id", null) ?: orig
    fun setCatName(c: Context, t: String, id: String, name: String?) {
        val e = p(c).edit(); if (name.isNullOrBlank()) e.remove("CN_${t}_$id") else e.putString("CN_${t}_$id", name.trim()); e.apply()
    }
    fun chName(c: Context, id: Int, orig: String): String = p(c).getString("CH_$id", null) ?: orig
    fun setChName(c: Context, id: Int, name: String?) {
        val e = p(c).edit(); if (name.isNullOrBlank()) e.remove("CH_$id") else e.putString("CH_$id", name.trim()); e.apply()
    }

    // Takes the provider's categories (id + original title) and returns what the user should see: renamed, ordered, protected ones removed (or marked when revealed).
    fun apply(c: Context, t: String, rows: List<Row>, revealed: Boolean): List<Row> {
        val hid = hidden(c, t); val auto = t == "live" && adultAuto(c)
        val adultIds = if (auto) rows.filter { adultCat(it.title) }.map { it.id }.toSet() else emptySet()
        if (t == "live") p(c).edit().putStringSet("LCK_live", adultIds).apply()
        val lk = hid + adultIds
        val ord = order(c, t)
        val named = rows.map { it.copy(title = catName(c, t, it.id, it.title)) }
        val sorted = named.sortedBy { r -> ord.indexOf(r.id).let { if (it < 0) Int.MAX_VALUE else it } }
        val vis = if (revealed) sorted.map { if (it.id in lk) it.copy(title = LOCK + it.title) else it } else sorted.filter { it.id !in lk }
        val anyLocked = rows.any { it.id in lk }
        return if (anyLocked && !revealed) vis + Row(PROT, LOCK + c.getString(R.string.x_prot_cats)) else vis
    }

    // ---- custom groups (live channels) ----
    fun groups(c: Context): MutableList<Grp> {
        val out = mutableListOf<Grp>()
        try {
            val a = JSONArray(p(c).getString("GROUPS", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i); val arr = o.optJSONArray("items") ?: JSONArray()
                val l = mutableListOf<GItem>()
                for (k in 0 until arr.length()) { val x = arr.getJSONObject(k); l.add(GItem(x.optInt("id"), x.optString("name"), if (x.has("icon")) x.optString("icon") else null, x.optString("cat"))) }
                out.add(Grp(o.optString("id"), o.optString("name"), l))
            }
        } catch (e: Exception) { }
        return out
    }
    fun saveGroups(c: Context, l: List<Grp>) {
        val a = JSONArray()
        for (g in l) {
            val arr = JSONArray()
            for (x in g.items) { val o = JSONObject(); o.put("id", x.id); o.put("name", x.name); if (x.icon != null) o.put("icon", x.icon); o.put("cat", x.cat); arr.put(o) }
            val o = JSONObject(); o.put("id", g.id); o.put("name", g.name); o.put("items", arr); a.put(o)
        }
        p(c).edit().putString("GROUPS", a.toString()).apply()
    }
    fun newGroup(c: Context, name: String): Grp {
        val l = groups(c); val g = Grp(System.currentTimeMillis().toString(), name.trim(), mutableListOf()); l.add(g); saveGroups(c, l); return g
    }
    fun renameGroup(c: Context, gid: String, name: String) { val l = groups(c); l.firstOrNull { it.id == gid }?.name = name.trim(); saveGroups(c, l) }
    fun deleteGroup(c: Context, gid: String) { val l = groups(c); l.removeAll { it.id == gid }; saveGroups(c, l) }
    // returns true if the channel is in the group after the call
    fun toggleInGroup(c: Context, gid: String, s: LiveStream): Boolean {
        val l = groups(c); val g = l.firstOrNull { it.id == gid } ?: return false
        val had = g.items.removeAll { it.id == s.streamId }
        if (!had) g.items.add(GItem(s.streamId, s.name, s.streamIcon, s.categoryId))
        saveGroups(c, l); return !had
    }
    fun groupStreams(c: Context, gid: String): List<LiveStream> =
        groups(c).firstOrNull { it.id == gid }?.items?.map { LiveStream(num = 0, name = it.name, streamId = it.id, streamIcon = it.icon, categoryId = it.cat) } ?: emptyList()
}
