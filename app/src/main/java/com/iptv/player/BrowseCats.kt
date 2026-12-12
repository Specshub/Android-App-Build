package com.iptv.player

fun submitBrowseCats(a: BrowseActivity): List<Row> {
    val l = CatStore.apply(a, a.ctype, a.rawCats, a.revealed)
    a.catAdapter.submitList(l) { a.catAdapter.select(a.curCat) }
    return l
}
fun browseCatMenu(a: BrowseActivity, r: Row): Boolean {
    if (r.id == PROT) return false
    val ids = a.catAdapter.currentList.map { it.id }.filter { it != PROT }
    catMenu(a, a.ctype, r, ids) { submitBrowseCats(a) }
    return true
}
