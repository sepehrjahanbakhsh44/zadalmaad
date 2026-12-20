package ir.sepehr.zadalmaad

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.RemoteViews

/**
 * Independent appearance preferences and RemoteViews for the two notification channels.
 * The day badge remains a fixed blue circle; user styling only affects surrounding text/background.
 */
internal object NotificationAppearance {
    data class Views(val compact: RemoteViews, val expanded: RemoteViews)

    private const val PREFS = "notification_appearance"
    private val textColors = intArrayOf(Color.rgb(31, 45, 61), Color.rgb(17, 103, 207), Color.rgb(125, 75, 35), Color.rgb(52, 73, 94))
    private val backgroundColors = intArrayOf(Color.WHITE, Color.rgb(239, 245, 251), Color.rgb(20, 35, 55), Color.rgb(255, 247, 230))
    private val textColorNames = arrayOf("ذغالی", "آبی", "قهوه‌ای", "سرمه‌ای")
    private val backgroundNames = arrayOf("سفید", "آبی بسیار روشن", "سرمه‌ای", "کرم")

    fun build(context: Context, kind: String, title: String, body: String, day: String): Views {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val font = prefs.getInt("${kind}_font", 0).coerceIn(0, 2)
        val size = prefs.getInt("${kind}_size", 12).coerceIn(10, 18).toFloat()
        val savedTextColor = prefs.getInt("${kind}_text", textColors[0])
        val textColor = if (savedTextColor == Color.WHITE) textColors[0] else savedTextColor
        val background = prefs.getInt("${kind}_background", backgroundColors[0])
        fun make(layout: Int): RemoteViews {
            val rv = RemoteViews(context.packageName, layout)
            rv.setInt(R.id.notification_root, "setBackgroundColor", background)
            val titleIds = intArrayOf(R.id.title_sans, R.id.title_medium, R.id.title_serif)
            val bodyIds = intArrayOf(R.id.body_sans, R.id.body_medium, R.id.body_serif)
            titleIds.forEachIndexed { index, id ->
                rv.setTextViewText(id, title)
                rv.setTextColor(id, textColor)
                rv.setTextViewTextSize(id, 2, size + 1f)
                rv.setViewVisibility(id, if (index == font) android.view.View.VISIBLE else android.view.View.GONE)
            }
            bodyIds.forEachIndexed { index, id ->
                rv.setTextViewText(id, body)
                rv.setTextColor(id, textColor)
                rv.setTextViewTextSize(id, 2, size)
                rv.setViewVisibility(id, if (index == font) android.view.View.VISIBLE else android.view.View.GONE)
            }
            rv.setTextViewText(R.id.day_number, day)
            return rv
        }
        return Views(make(R.layout.notification_compact), make(R.layout.notification_expanded))
    }

    fun showSettings(activity: Activity) {
        AlertDialog.Builder(activity)
            .setTitle("تنظیم ظاهر اعلان")
            .setItems(arrayOf("اعلان تقویم روزانه", "اعلان یادآور")) { _, which ->
                showEditor(activity, if (which == 0) "calendar" else "reminder")
            }
            .setNegativeButton("بستن", null)
            .show()
    }

    private fun showEditor(activity: Activity, kind: String) {
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 4)
        }
        fun caption(value: String): TextView = TextView(activity).apply {
            text = value
            textSize = 13f
            setTextColor(Color.rgb(31, 52, 76))
            setPadding(0, 12, 0, 5)
        }
        fun spinner(values: Array<String>, selected: Int): Spinner {
            val view = Spinner(activity)
            view.adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_dropdown_item, values)
            view.setSelection(selected)
            return view
        }
        root.addView(caption("فونت نوشته"))
        val font = spinner(arrayOf("وزیرمتن معمولی", "وزیرمتن متوسط", "وزیرمتن ضخیم"), prefs.getInt("${kind}_font", 0).coerceIn(0, 2))
        root.addView(font)
        root.addView(caption("اندازه نوشته"))
        val size = SeekBar(activity).apply {
            max = 8
            progress = (prefs.getInt("${kind}_size", 12) - 10).coerceIn(0, 8)
        }
        root.addView(size)
        root.addView(caption("رنگ نوشته"))
        val text = spinner(textColorNames, textColors.indexOf(prefs.getInt("${kind}_text", textColors[0]).let { if (it == Color.WHITE) textColors[0] else it }).coerceAtLeast(0))
        root.addView(text)
        root.addView(caption("رنگ پس‌زمینه"))
        val background = spinner(backgroundNames, backgroundColors.indexOf(prefs.getInt("${kind}_background", backgroundColors[0])).coerceAtLeast(0))
        root.addView(background)
        AlertDialog.Builder(activity)
            .setTitle(if (kind == "calendar") "ظاهر اعلان تقویم" else "ظاهر اعلان یادآور")
            .setView(root)
            .setPositiveButton("ذخیره") { _, _ ->
                prefs.edit()
                    .putInt("${kind}_font", font.selectedItemPosition)
                    .putInt("${kind}_size", size.progress + 10)
                    .putInt("${kind}_text", textColors[text.selectedItemPosition])
                    .putInt("${kind}_background", backgroundColors[background.selectedItemPosition])
                    .apply()
                CalendarDateNotification.schedule(activity)
            }
            .setNeutralButton("بازنشانی") { _, _ ->
                prefs.edit().remove("${kind}_font").remove("${kind}_size")
                     .remove("${kind}_text").remove("${kind}_background").apply()
                CalendarDateNotification.schedule(activity)
            }
            .setNegativeButton("انصراف", null)
            .show()
    }
}
