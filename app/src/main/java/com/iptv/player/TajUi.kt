package com.iptv.player
import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

private val GOLD2 = Color.parseColor("#F5C842")
private fun d2(a: Activity, v: Int): Int = (v * a.resources.displayMetrics.density).toInt()
private fun bx(fill: Int, r: Float, sc: Int = 0, sw: Int = 0): GradientDrawable {
    val g = GradientDrawable(); g.shape = GradientDrawable.RECTANGLE; g.cornerRadius = r; g.setColor(fill); if (sw > 0) g.setStroke(sw, sc); return g
}
private fun focusBg(a: Activity, base: Int): StateListDrawable {
    val s = StateListDrawable()
    val hi = bx(Color.parseColor("#33F5C842"), d2(a, 12).toFloat(), GOLD2, d2(a, 2))
    s.addState(intArrayOf(android.R.attr.state_focused), hi)
    s.addState(intArrayOf(android.R.attr.state_pressed), hi)
    s.addState(intArrayOf(), bx(base, d2(a, 12).toFloat()))
    return s
}
private fun btn(a: Activity, text: String, w: Int, h: Int, size: Float, onClick: () -> Unit): TextView {
    val t = TextView(a); t.text = text; t.textSize = size; t.setTextColor(Color.WHITE); t.gravity = Gravity.CENTER
    t.isFocusable = true; t.isClickable = true; t.background = focusBg(a, Color.parseColor("#22FFFFFF"))
    val lp = LinearLayout.LayoutParams(d2(a, w), d2(a, h)); lp.setMargins(d2(a, 4), d2(a, 4), d2(a, 4), d2(a, 4)); t.layoutParams = lp
    t.setOnClickListener { onClick() }
    return t
}
private fun frame(a: Activity, d: Dialog, content: View, widthDp: Int) {
    val root = LinearLayout(a); root.orientation = LinearLayout.VERTICAL; root.gravity = Gravity.CENTER_HORIZONTAL
    root.background = bx(Color.parseColor("#F2121316"), d2(a, 18).toFloat())
    root.setPadding(d2(a, 20), d2(a, 18), d2(a, 20), d2(a, 18)); root.addView(content)
    d.setContentView(root)
    d.window?.let { w ->
        w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT)); w.setLayout(d2(a, widthDp), ViewGroup.LayoutParams.WRAP_CONTENT)
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND); w.setDimAmount(0.6f)
    }
}
private fun pinDigit(k: Int): Int = when (k) {
    in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> k - KeyEvent.KEYCODE_0
    in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> k - KeyEvent.KEYCODE_NUMPAD_0
    else -> -1
}

// 4-digit pad that works with touch, D-pad and number keys. onEntered returns true to close the dialog, false to clear and try again.
fun askPin(a: Activity, title: String, onEntered: (String) -> Boolean) {
    val d = Dialog(a); d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val sb = StringBuilder()
    val col = LinearLayout(a); col.orientation = LinearLayout.VERTICAL; col.gravity = Gravity.CENTER_HORIZONTAL
    val tt = TextView(a); tt.text = title; tt.setTextColor(Color.WHITE); tt.textSize = 18f; tt.gravity = Gravity.CENTER
    val dots = TextView(a); dots.setTextColor(GOLD2); dots.textSize = 28f; dots.gravity = Gravity.CENTER; dots.setPadding(0, d2(a, 10), 0, d2(a, 10))
    fun refresh() { dots.text = (0 until 4).joinToString("  ") { if (it < sb.length) "\u25CF" else "\u25CB" } }
    fun push(n: Int) {
        if (sb.length >= 4) return
        sb.append(n); refresh()
        if (sb.length == 4) { val pin = sb.toString(); if (onEntered(pin)) d.dismiss() else { sb.setLength(0); refresh() } }
    }
    fun back() { if (sb.isNotEmpty()) { sb.deleteCharAt(sb.length - 1); refresh() } }
    refresh()
    col.addView(tt); col.addView(dots)
    var five: View? = null
    val keys = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("\u232B", "0", "\u2715"))
    for (r in keys) {
        val row = LinearLayout(a); row.orientation = LinearLayout.HORIZONTAL; row.gravity = Gravity.CENTER_HORIZONTAL
        for (k in r) {
            val b = btn(a, k, 64, 52, 22f) { if (k == "\u232B") back() else if (k == "\u2715") d.dismiss() else push(k.toInt()) }
            if (k == "5") five = b
            row.addView(b)
        }
        col.addView(row)
    }
    frame(a, d, col, 280)
    d.setOnKeyListener { _, code, ev ->
        if (ev.action != KeyEvent.ACTION_DOWN) false
        else { val n = pinDigit(code); if (n >= 0) { push(n); true } else if (code == KeyEvent.KEYCODE_DEL) { back(); true } else false }
    }
    d.setOnShowListener { five?.requestFocus() }
    d.show()
}

fun askText(a: Activity, title: String, initial: String, onOk: (String) -> Unit) {
    val d = Dialog(a); d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val col = LinearLayout(a); col.orientation = LinearLayout.VERTICAL
    val tt = TextView(a); tt.text = title; tt.setTextColor(Color.WHITE); tt.textSize = 18f; tt.setPadding(0, 0, 0, d2(a, 10))
    val et = EditText(a); et.setText(initial); et.setSelection(et.text.length)
    et.setTextColor(Color.WHITE); et.setHintTextColor(0x66FFFFFF); et.hint = a.getString(R.string.x_name_hint)
    et.inputType = InputType.TYPE_CLASS_TEXT; et.isSingleLine = true; et.textSize = 18f
    val row = LinearLayout(a); row.orientation = LinearLayout.HORIZONTAL; row.gravity = Gravity.END
    row.addView(btn(a, a.getString(R.string.x_cancel), 110, 44, 16f) { d.dismiss() })
    row.addView(btn(a, a.getString(R.string.x_ok), 110, 44, 16f) { val s = et.text.toString().trim(); d.dismiss(); onOk(s) })
    et.setOnEditorActionListener { _, _, _ -> val s = et.text.toString().trim(); d.dismiss(); onOk(s); true }
    col.addView(tt); col.addView(et, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)); col.addView(row)
    frame(a, d, col, 380)
    d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
    d.show()
}
