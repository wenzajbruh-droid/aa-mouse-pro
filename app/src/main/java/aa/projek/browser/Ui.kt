package aa.projek.browser

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.TextView

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun Context.iconBtn(label: String, w: Int = 40, onClick: () -> Unit): TextView = TextView(this).apply {
    text = label; setTextColor(Color.WHITE); textSize = 16f; gravity = Gravity.CENTER
    minWidth = dp(w); setOnClickListener { onClick() }
}
