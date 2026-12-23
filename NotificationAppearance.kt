package ir.sepehr.zadalmaad

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.widget.RemoteViews

/**
 * User-configurable appearance for calendar and reminder notifications.
 * Preferences are shared by both notification types and survive app updates.
 */
object NotificationAppearance {
    private const val PREFS = "notification_appearance"
    private const val KEY_SIZE = "text_size"
    private const val KEY_COLOR = "text_color"

    data class NotificationViews(val compact: RemoteViews, val expanded: RemoteViews)

    fun showSettings(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val choices = arrayOf("اندازه متن: کوچک", "اندازه متن: متوسط", "اندازه متن: بزرگ", "رنگ متن: سفید", "رنگ متن: سرمه‌ای", "بازنشانی تنظیمات")
        AlertDialog.Builder(context)
            .setTitle("ظاهر اعلان‌ها")
            .setItems(choices) { dialog, which ->
                when (which) {
                    0 -> prefs.edit().putInt(KEY_SIZE, 12).apply()
                    1 -> prefs.edit().putInt(KEY_SIZE, 14).apply()
                    2 -> prefs.edit().putInt(KEY_SIZE, 16).apply()
                    3 -> prefs.edit().putInt(KEY_COLOR, Color.WHITE).apply()
                    4 -> prefs.edit().putInt(KEY_COLOR, Color.rgb(9, 48, 112)).apply()
                    5 -> prefs.edit().clear().apply()
                }
                dialog.dismiss()
                AlertDialog.Builder(context)
                    .setMessage("تنظیمات ظاهر اعلان ذخیره شد. از اعلان بعدی اعمال می‌شود.")
                    .setPositiveButton("باشه", null)
                    .show()
            }
            .setNegativeButton("بستن", null)
            .show()
    }

    fun build(context: Context, kind: String, title: String, details: String, solarDay: String): NotificationViews {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val size = prefs.getInt(KEY_SIZE, 14).toFloat()
        val color = prefs.getInt(KEY_COLOR, Color.WHITE)
        fun make(expanded: Boolean): RemoteViews {
            val view = RemoteViews(context.packageName, android.R.layout.simple_list_item_2)
            view.setTextViewText(android.R.id.text1, title)
            val suffix = if (solarDay.isNotBlank()) " • $solarDay" else ""
            val body = if (expanded) details else details.take(110)
            view.setTextViewText(android.R.id.text2, body + suffix)
            view.setTextColor(android.R.id.text1, color)
            view.setTextColor(android.R.id.text2, color)
            view.setTextViewTextSize(android.R.id.text1, 2, size + 1f)
            view.setTextViewTextSize(android.R.id.text2, 2, size)
            return view
        }
        return NotificationViews(make(false), make(true))
    }
}
