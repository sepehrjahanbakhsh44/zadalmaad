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
import android.widget.ScrollView
import android.widget.RemoteViews

/** Independent appearance preferences and BadeSaba-inspired blue RemoteViews for both channels. */
internal object NotificationAppearance {
    data class Views(val compact: RemoteViews, val expanded: RemoteViews)

    private const val PREFS = "notification_appearance"
    private val textColors = intArrayOf(Color.WHITE, Color.rgb(255, 230, 160), Color.rgb(220, 240, 255), Color.rgb(230, 255, 244))
    private val textColorNames = arrayOf("سفید", "طلایی روشن", "آبی روشن", "سبز روشن")
    
    fun build(context: Context, kind: String, title: String, body: String, day: String): Views {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val font = 1 // Vazirmatn Medium for all Persian notification text
        val size = prefs.getInt("${kind}_size", 12).coerceIn(10, 18).toFloat()
        val savedTextColor = prefs.getInt("${kind}_text", textColors[0])
        val textColor = textColors.firstOrNull { it == savedTextColor } ?: Color.WHITE
        fun make(layout: Int): RemoteViews {
            val rv = RemoteViews(context.packageName, layout)
            rv.setInt(R.id.notification_root, "setBackgroundResource", R.drawable.notification_blue_card)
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
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density + 0.5f).toInt()
        val navy = Color.rgb(7, 42, 94)
        val blue = Color.rgb(17, 103, 190)
        val gold = Color.rgb(211, 171, 91)
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(12))
            setBackgroundColor(Color.rgb(246, 249, 253))
            layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
        }
        val hero = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding(dp(18), dp(20), dp(18), dp(18))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(navy, blue, Color.rgb(20, 128, 164))
            ).apply { cornerRadius = dp(22).toFloat(); setStroke(dp(1), gold) }
            elevation = dp(4).toFloat()
        }
        hero.addView(TextView(activity).apply {
            text = "تنظیمات حرفه‌ای اعلان‌ها"
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = android.view.Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(-1, -2))
        hero.addView(TextView(activity).apply {
            text = "نمایش اعلان‌های تقویم و یادآور را مطابق سلیقه خود شخصی‌سازی کنید."
            textSize = 11f
            setTextColor(Color.rgb(224, 239, 255))
            gravity = android.view.Gravity.CENTER
            setPadding(0, dp(7), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))
        root.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })
        fun option(title: String, subtitle: String, icon: String, kind: String): LinearLayout {
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(14), dp(14), dp(14))
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.WHITE); cornerRadius = dp(17).toFloat()
                    setStroke(dp(1), Color.rgb(220, 230, 242))
                }
                elevation = dp(2).toFloat()
                isClickable = true
                isFocusable = true
                setOnClickListener { showEditor(activity, kind) }
            }
            val iconView = TextView(activity).apply {
                text = icon; textSize = 23f; gravity = android.view.Gravity.CENTER
                setTextColor(blue)
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.rgb(232, 242, 255)); cornerRadius = dp(13).toFloat()
                }
            }
            card.addView(iconView, LinearLayout.LayoutParams(dp(48), dp(48)))
            val labels = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, 0, 0)
            }
            labels.addView(TextView(activity).apply {
                text = title; textSize = 14f; setTextColor(navy)
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }, LinearLayout.LayoutParams(-1, -2))
            labels.addView(TextView(activity).apply {
                text = subtitle; textSize = 10f; setTextColor(Color.rgb(111, 128, 148))
                setPadding(0, dp(4), 0, 0)
            }, LinearLayout.LayoutParams(-1, -2))
            card.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(TextView(activity).apply {
                text = "‹"; textSize = 25f; setTextColor(gold); gravity = android.view.Gravity.CENTER
            }, LinearLayout.LayoutParams(dp(24), dp(40)))
            return card
        }
        root.addView(option("اعلان تقویم روزانه", "فونت، اندازه و رنگ پیام‌های تقویم", "▦", "calendar"),
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        root.addView(option("اعلان یادآور", "شخصی‌سازی ظاهر اعلان‌های یادآوری", "◷", "reminder"),
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        lateinit var dialog: AlertDialog
        val closeInside = TextView(activity).apply {
            text = "بستن"; textSize = 13f; gravity = android.view.Gravity.CENTER
            setTextColor(navy); typeface = android.graphics.Typeface.DEFAULT_BOLD
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(232,240,249)); cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.rgb(210,224,240))
            }
            isClickable = true; isFocusable = true; setOnClickListener { dialog.dismiss() }
        }
        root.addView(closeInside, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(12) })
        val scroll = ScrollView(activity).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = android.view.View.OVER_SCROLL_NEVER
            setPadding(0, 0, 0, dp(4))
            addView(root, android.view.ViewGroup.LayoutParams(-1, -2))
        }
        dialog = AlertDialog.Builder(activity)
            .setView(scroll)
            .create()
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            dialog.window?.setLayout(
                (activity.resources.displayMetrics.widthPixels - dp(32)).coerceAtLeast(dp(280)),
                android.view.WindowManager.LayoutParams.WRAP_CONTENT
            )
        }
        dialog.show()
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
        AlertDialog.Builder(activity)
            .setTitle(if (kind == "calendar") "ظاهر اعلان تقویم" else "ظاهر اعلان یادآور")
            .setView(root)
            .setPositiveButton("ذخیره") { _, _ ->
                prefs.edit()
                    .putInt("${kind}_font", font.selectedItemPosition)
                    .putInt("${kind}_size", size.progress + 10)
                    .putInt("${kind}_text", textColors[text.selectedItemPosition])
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
