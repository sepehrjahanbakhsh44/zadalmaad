package ir.sepehr.zadalmaad

// Rebuild trigger after fixing notification color spinner naming.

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
        val font = prefs.getInt("${kind}_font", 0).coerceIn(0, 2) // Yekan by default; keep the two existing Vazirmatn choices.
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
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val dark = activity.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .getBoolean("dark_theme", false)
        val palette = if (dark) ZadAlmaadDesignSystem.dark else ZadAlmaadDesignSystem.light
        val navy = palette.textPrimary
        val blue = palette.primary
        val gold = palette.accent
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(14))
            setBackgroundColor(palette.background)
            layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
        }
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding(dp(4), dp(5), dp(4), dp(14))
        }
        header.addView(TextView(activity).apply {
            text = "استودیوی اعلان زادالمعاد"
            textSize = 20f; setTextColor(navy); gravity = android.view.Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(-1, -2))
        header.addView(TextView(activity).apply {
            text = "پیش‌نمایش زنده و شخصی‌سازی جزئیات نمایش"
            textSize = 11f; setTextColor(palette.textSecondary); gravity = android.view.Gravity.CENTER
            setPadding(0, dp(5), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))
        root.addView(header, LinearLayout.LayoutParams(-1, -2))
        val preview = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 43, 94), Color.rgb(16, 111, 190), Color.rgb(16, 78, 145))
            ).apply { cornerRadius = dp(20).toFloat() }
            elevation = dp(3).toFloat()
        }
        val dayBadge = TextView(activity).apply {
            text = "۲۴"; textSize = 23f; gravity = android.view.Gravity.CENTER
            setTextColor(Color.WHITE); typeface = android.graphics.Typeface.createFromAsset(activity.assets, "fonts/Yekan.ttf")
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.argb(28,255,255,255)); cornerRadius = dp(13).toFloat()
                setStroke(dp(1), Color.argb(150,255,255,255))
            }
        }
        preview.addView(dayBadge, LinearLayout.LayoutParams(dp(54), dp(54)))
        val previewText = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0)
        }
        val previewTitle = TextView(activity).apply {
            text = "زادالمعاد • همراه معنوی شما"; textSize = 13f
            setTextColor(Color.WHITE); typeface = android.graphics.Typeface.createFromAsset(activity.assets, "fonts/Yekan.ttf")
        }
        val previewBody = TextView(activity).apply {
            text = "امروز را با یاد خدا و آرامش آغاز کنید."; textSize = 11f
            setTextColor(Color.rgb(224,239,255)); setPadding(0, dp(4), 0, 0)
            typeface = android.graphics.Typeface.createFromAsset(activity.assets, "fonts/Yekan.ttf")
        }
        previewText.addView(previewTitle, LinearLayout.LayoutParams(-1,-2))
        previewText.addView(previewBody, LinearLayout.LayoutParams(-1,-2))
        preview.addView(previewText, LinearLayout.LayoutParams(0,-2,1f))
        root.addView(preview, LinearLayout.LayoutParams(-1,-2))
        val description = TextView(activity).apply {
            text = "هر اعلان را جداگانه تنظیم کنید؛ تغییرات پس از ذخیره روی اعلان‌های بعدی اعمال می‌شود."
            textSize = 11f; setTextColor(palette.textSecondary)
            setPadding(dp(3),dp(12),dp(3),dp(10))
        }
        root.addView(description, LinearLayout.LayoutParams(-1,-2))
        fun channelCard(title: String, subtitle: String, icon: String, kind: String): LinearLayout {
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(13), dp(13), dp(13), dp(13))
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(palette.surface); cornerRadius = dp(17).toFloat()
                    setStroke(dp(1), palette.outline)
                }
                elevation = dp(2).toFloat()
                isClickable = true; isFocusable = true
                setOnClickListener { showEditor(activity, kind) }
            }
            val iconView = TextView(activity).apply {
                text = icon; textSize = 22f; gravity = android.view.Gravity.CENTER
                setTextColor(blue)
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.rgb(232,242,255)); cornerRadius = dp(13).toFloat()
                }
            }
            card.addView(iconView, LinearLayout.LayoutParams(dp(46),dp(46)))
            val labels = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11),0,0,0) }
            labels.addView(TextView(activity).apply {
                text=title; textSize=13f; setTextColor(palette.primary); typeface=android.graphics.Typeface.DEFAULT_BOLD
            },LinearLayout.LayoutParams(-1,-2))
            labels.addView(TextView(activity).apply {
                text=subtitle; textSize=10f; setTextColor(palette.textSecondary); setPadding(0,dp(4),0,0)
            },LinearLayout.LayoutParams(-1,-2))
            card.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
            card.addView(TextView(activity).apply { text="‹"; textSize=25f; setTextColor(gold) })
            return card
        }
        root.addView(channelCard("اعلان تقویم روزانه","فونت، اندازه و رنگ پیام‌های تقویم","▦","calendar"),
            LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(9) })
        root.addView(channelCard("اعلان یادآور","ظاهر اعلان‌های یادآوری شخصی","◷","reminder"),
            LinearLayout.LayoutParams(-1,-2))
        lateinit var dialog: AlertDialog
        val close = TextView(activity).apply {
            text="بستن"; textSize=12f; gravity=android.view.Gravity.CENTER
            setTextColor(navy); typeface=android.graphics.Typeface.DEFAULT_BOLD
            background=android.graphics.drawable.GradientDrawable().apply {
                setColor(palette.primarySoft); cornerRadius=dp(14).toFloat()
            }
            setPadding(dp(12),dp(12),dp(12),dp(12)); isClickable=true
            setOnClickListener { dialog.dismiss() }
        }
        root.addView(close,LinearLayout.LayoutParams(-1,dp(46)).apply { topMargin=dp(12) })
        val scroll = ScrollView(activity).apply {
            isFillViewport=true; overScrollMode=android.view.View.OVER_SCROLL_NEVER
            addView(root,android.view.ViewGroup.LayoutParams(-1,-2))
        }
        dialog=AlertDialog.Builder(activity).setView(scroll).create()
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            dialog.window?.setLayout((activity.resources.displayMetrics.widthPixels-dp(28)).coerceAtLeast(dp(290)),
                android.view.WindowManager.LayoutParams.WRAP_CONTENT)
        }
        dialog.show()
    }

    private fun showEditor(activity: Activity, kind: String) {
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val dark = activity.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .getBoolean("dark_theme", false)
        val palette = if (dark) ZadAlmaadDesignSystem.dark else ZadAlmaadDesignSystem.light
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density + 0.5f).toInt()
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
            setPadding(dp(20), dp(12), dp(20), dp(8))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(palette.surface)
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), palette.outline)
            }
        }
        fun caption(value: String): TextView = TextView(activity).apply {
            text = value
            textSize = 13f
            setTextColor(palette.textPrimary)
            typeface = android.graphics.Typeface.createFromAsset(activity.assets, "fonts/Sahel-Regular.ttf")
            setPadding(0, dp(14), 0, dp(7))
        }
        fun spinner(values: Array<String>, selected: Int): Spinner {
            val view = Spinner(activity)
            view.adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_dropdown_item, values)
            view.setSelection(selected)
            return view
        }
        root.addView(caption("نوع قلم"))
        val font = spinner(arrayOf("یکان", "وزیرمتن متوسط", "وزیرمتن ضخیم"), prefs.getInt("${kind}_font", 0).coerceIn(0, 2))
        root.addView(font)
        root.addView(caption("اندازه نوشته"))
        val size = SeekBar(activity).apply {
            max = 8
            progress = (prefs.getInt("${kind}_size", 12) - 10).coerceIn(0, 8)
            progressTintList = android.content.res.ColorStateList.valueOf(palette.primary)
            thumbTintList = android.content.res.ColorStateList.valueOf(palette.primary)
        }
        root.addView(size)
        root.addView(caption("رنگ نوشته"))
        val savedColor = prefs.getInt("${kind}_text", textColors[0])
        val textColorSpinner = spinner(textColorNames, textColors.indexOf(savedColor).coerceAtLeast(0))
        root.addView(textColorSpinner)
        val helper = TextView(activity).apply {
            text = "تغییرات پس از ذخیره روی اعلان‌های بعدی اعمال می‌شود."
            textSize = 11f
            setTextColor(palette.textSecondary)
            setPadding(0, dp(12), 0, dp(4))
        }
        root.addView(helper)
        val dialog = AlertDialog.Builder(activity)
            .setTitle(if (kind == "calendar") "شخصی‌سازی اعلان تقویم" else "شخصی‌سازی اعلان یادآور")
            .setView(root)
            .setPositiveButton("ذخیره", null)
            .setNeutralButton("بازنشانی", null)
            .setNegativeButton("انصراف", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(palette.primary)
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(palette.textSecondary)
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(palette.textSecondary)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener {
                prefs.edit()
                    .putInt("${kind}_font", font.selectedItemPosition)
                    .putInt("${kind}_size", size.progress + 10)
                    .putInt("${kind}_text", textColors[textColorSpinner.selectedItemPosition])
                    .apply()
                CalendarDateNotification.schedule(activity)
                dialog.dismiss()
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener {
                prefs.edit().remove("${kind}_font").remove("${kind}_size")
                    .remove("${kind}_text").remove("${kind}_background").apply()
                CalendarDateNotification.schedule(activity)
                dialog.dismiss()
            }
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        }
        dialog.show()
    }
}
