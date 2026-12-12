package com.iptv.player
import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class PanelItem(val label: String, val selected: Boolean, val onPick: () -> Unit)
class PanelSection(val title: String?, val items: List<PanelItem>)

private val GOLD = Color.parseColor("#F5C842")

private fun dp(a: Activity, v: Int): Int = (v * a.resources.displayMetrics.density).toInt()

private fun box(fill: Int, radius: Float, strokeColor: Int = 0, strokeWidth: Int = 0): GradientDrawable {
    val g = GradientDrawable()
    g.shape = GradientDrawable.RECTANGLE
    g.cornerRadius = radius
    g.setColor(fill)
    if (strokeWidth > 0) g.setStroke(strokeWidth, strokeColor)
    return g
}

fun showPanel(a: Activity, title: String, sections: List<PanelSection>) {
    val d = Dialog(a)
    d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val list = LinearLayout(a)
    list.orientation = LinearLayout.VERTICAL
    var first: View? = null
    var chosen: View? = null
    for (s in sections) {
        if (s.title != null) {
            val h = TextView(a)
            h.text = s.title; h.setTextColor(GOLD); h.textSize = 13f
            h.setPadding(dp(a, 8), dp(a, 14), dp(a, 8), dp(a, 6))
            list.addView(h)
        }
        for (item in s.items) {
            val row = LinearLayout(a)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.isFocusable = true
            row.isClickable = true
            row.setPadding(dp(a, 14), dp(a, 13), dp(a, 14), dp(a, 13))
            val bg = StateListDrawable()
            val hi = box(Color.parseColor("#33F5C842"), dp(a, 12).toFloat(), GOLD, dp(a, 2))
            bg.addState(intArrayOf(android.R.attr.state_focused), hi)
            bg.addState(intArrayOf(android.R.attr.state_pressed), hi)
            bg.addState(intArrayOf(), box(if (item.selected) Color.parseColor("#1AF5C842") else Color.TRANSPARENT, dp(a, 12).toFloat()))
            row.background = bg
            row.setOnClickListener { d.dismiss(); item.onPick() }
            val label = TextView(a)
            label.text = item.label; label.setTextColor(Color.WHITE); label.textSize = 17f
            row.addView(label, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val chk = TextView(a)
            chk.text = if (item.selected) "\u2713" else ""; chk.setTextColor(GOLD); chk.textSize = 18f
            row.addView(chk)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(a, 4)
            list.addView(row, lp)
            if (first == null) first = row
            if (item.selected && chosen == null) chosen = row
        }
    }
    val head = TextView(a)
    head.text = title; head.setTextColor(Color.WHITE); head.textSize = 20f; head.typeface = android.graphics.Typeface.DEFAULT_BOLD
    head.setPadding(dp(a, 8), 0, dp(a, 8), dp(a, 10))
    val scroll = ScrollView(a)
    scroll.addView(list)
    val root = LinearLayout(a)
    root.orientation = LinearLayout.VERTICAL
    root.background = box(Color.parseColor("#F2121316"), dp(a, 18).toFloat())
    root.setPadding(dp(a, 18), dp(a, 18), dp(a, 18), dp(a, 18))
    root.addView(head)
    root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
    val frame = FrameLayout(a)
    frame.setPadding(dp(a, 12), dp(a, 12), dp(a, 12), dp(a, 12))
    frame.addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    d.setContentView(frame)
    d.window?.let { w ->
        w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        w.setGravity(Gravity.END or Gravity.CENTER_VERTICAL)
        w.setLayout(dp(a, 400), WindowManager.LayoutParams.MATCH_PARENT)
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        w.setDimAmount(0.55f)
    }
    d.setOnShowListener { (chosen ?: first)?.requestFocus() }
    d.show()
}
