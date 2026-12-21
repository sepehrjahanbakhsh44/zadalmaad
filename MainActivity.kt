package ir.sepehr.zadalmaad

import android.app.Activity
import android.animation.ValueAnimator
import android.content.Intent
import android.net.Uri
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.webkit.WebView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MainActivity : Activity() {
    private var language: String = "fa"
    private var isDarkTheme: Boolean = false
    private var showingQuickAccessPage: Boolean = false
    private var currentSubPage: String = ""
    private var lastNavigationSelection: String = "home"
    private var worshipSelectedChapterIndex: Int? = null
    private val usagePrefs by lazy { getSharedPreferences("usage_stats", MODE_PRIVATE) }
    private fun tr(fa: String, en: String, ar: String): String = when (language) { "en" -> en; "ar" -> ar; else -> fa }
    private val navy = Color.rgb(9, 48, 112)
    private val blue = Color.rgb(17, 103, 207)
    private val blueLight = Color.rgb(231, 246, 255)
    private val gold = Color.rgb(205, 164, 79)
    private val ink = Color.rgb(34, 49, 67)
    private val muted = Color.rgb(116, 132, 148)
    private val canvas = Color.WHITE
    private val white = Color.WHITE
    private val bodyTypeface: Typeface by lazy { Typeface.createFromAsset(assets, "fonts/Sahel-Regular.ttf") }
    private val quranArabicTypeface: Typeface by lazy { Typeface.createFromAsset(assets, "fonts/Amiri-Regular.ttf") }
    private var launchDailyVerseCoordinates: Pair<Int, Int>? = null
    private val offlineQuranData: JSONObject by lazy {
        assets.open("quran_offline.json").bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
    }
    private val offlineFiqhBook: JSONObject by lazy {
        assets.open("fiqh_book_offline.json").bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
    }
    private val officialCalendarEvents: JSONObject by lazy {
        assets.open("calendar_events.json").bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
    }
    private fun offlineAyahs(): org.json.JSONArray = offlineQuranData.optJSONArray("ayahs") ?: org.json.JSONArray()
    private fun offlineTranslationMap(): JSONObject = if (language == "ar") JSONObject() else offlineQuranData.optJSONObject(if (language == "en") "english" else "persian") ?: JSONObject()
    private fun offlineVerse(surahNumber: Int, ayahNumber: Int): JSONObject? {
        val ayahs = offlineAyahs()
        for (i in 0 until ayahs.length()) {
            val item = ayahs.optJSONObject(i) ?: continue
            if ((item.optJSONObject("surah")?.optInt("number") ?: 0) == surahNumber && item.optInt("numberInSurah") == ayahNumber) return item
        }
        return null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        isDarkTheme = getSharedPreferences("app_settings", MODE_PRIVATE).getBoolean("dark_theme", false)
        setTheme(if (isDarkTheme) R.style.AppThemeDark else R.style.AppThemeLight)
        super.onCreate(savedInstanceState)
        language = getSharedPreferences("app_settings", MODE_PRIVATE).getString("language", "fa") ?: "fa"
        selectDailyVerseForLaunch()
        window.statusBarColor = navy
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL

        showSplash()
    }

    private fun hasCalendarNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED

    override fun onResume() {
        super.onResume()
        val introCompleted = getSharedPreferences("app_settings", MODE_PRIVATE)
            .getBoolean("calendar_permission_prompt_completed", false)
        if (hasCalendarNotificationPermission() && (Build.VERSION.SDK_INT >= 33 || introCompleted))
            CalendarDateNotification.schedule(this)
        else CalendarDateNotification.cancel(this)
    }

    // Android requires the user to grant exact-alarm access in system settings.
    // Open that system page directly from the calendar notification enable action;
    // never interrupt the flow with an additional in-app dialog.
    private fun requestExactAlarmAccessIfNeeded() {
        if (Build.VERSION.SDK_INT < 31) return
        val alarmManager = getSystemService(ALARM_SERVICE) as android.app.AlarmManager
        if (alarmManager.canScheduleExactAlarms()) return
        try {
            startActivity(Intent(
                android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:$packageName")
            ))
        } catch (_: Exception) {
            // The notification remains usable with the inexact scheduling fallback.
        }
    }

    private fun showNotificationPermissionIntroThenHome() {
        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        val introCompleted = prefs.getBoolean("calendar_permission_prompt_completed", false)
        if (introCompleted) {
            if (hasCalendarNotificationPermission()) {
                requestExactAlarmAccessIfNeeded()
                CalendarDateNotification.schedule(this)
            }
            showHome()
        } else if (Build.VERSION.SDK_INT >= 33 && hasCalendarNotificationPermission()) {
            prefs.edit().putBoolean("calendar_permission_prompt_completed", true).apply()
            requestExactAlarmAccessIfNeeded()
            CalendarDateNotification.schedule(this)
            showHome()
        } else {
            showNotificationPermissionScreen()
        }
    }

    private fun showNotificationPermissionScreen() {
        val deepNavy = Color.rgb(5, 28, 67)
        val royalBlue = Color.rgb(9, 67, 137)
        val skyBlue = Color.rgb(20, 112, 190)
        val goldAccent = Color.rgb(226, 185, 105)
        val cardInk = Color.rgb(25, 45, 72)
        val softInk = Color.rgb(91, 108, 128)
        val success = Color.rgb(30, 145, 111)

        window.statusBarColor = deepNavy
        window.navigationBarColor = deepNavy
        window.decorView.systemUiVisibility = 0

        val root = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(deepNavy, royalBlue, skyBlue, Color.rgb(7, 48, 105))
            )
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        // Soft ornamental light spots add depth without relying on external image assets.
        val upperGlow = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(24, 255, 224, 160))
            }
        }
        root.addView(upperGlow, FrameLayout.LayoutParams(dp(220), dp(220), Gravity.TOP or Gravity.END).apply {
            topMargin = dp(52); rightMargin = -dp(82)
        })
        val lowerGlow = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(18, 117, 196, 255))
            }
        }
        root.addView(lowerGlow, FrameLayout.LayoutParams(dp(260), dp(260), Gravity.BOTTOM or Gravity.START).apply {
            bottomMargin = dp(100); leftMargin = -dp(130)
        })

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            background = ColorDrawable(Color.TRANSPARENT)
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(25), dp(26), dp(25), dp(26))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }


        val heroIcon = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(255, 231, 179), Color.rgb(203, 151, 59))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(2), Color.argb(225, 255, 255, 255))
            }
            elevation = dp(12).toFloat()
        }
        val heroGlyph = object : View(this) {
            private val p = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                canvas.save()
                canvas.scale(width / 76f, height / 76f)
                p.color = Color.rgb(9, 61, 119)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 4.2f
                p.strokeCap = Paint.Cap.ROUND
                p.strokeJoin = Paint.Join.ROUND
                canvas.drawRoundRect(RectF(12f, 17f, 64f, 65f), 7f, 7f, p)
                canvas.drawLine(12f, 29f, 64f, 29f, p)
                canvas.drawLine(24f, 10f, 24f, 21f, p)
                canvas.drawLine(52f, 10f, 52f, 21f, p)
                p.style = Paint.Style.FILL
                canvas.drawCircle(52f, 47f, 9f, p)
                canvas.drawRoundRect(RectF(39f, 56f, 65f, 64f), 5f, 5f, p)
                canvas.restore()
            }
        }
        heroIcon.addView(heroGlyph, FrameLayout.LayoutParams(dp(62), dp(62), Gravity.CENTER))
        content.addView(heroIcon, LinearLayout.LayoutParams(dp(112), dp(112)).apply {
            bottomMargin = dp(21)
        })

        content.addView(label(
            tr("یک یادآوری کوچک، هر روز", "A gentle daily reminder", "تذكير يومي لطيف"),
            11f, Color.rgb(226, 207, 165), true
        ).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(8)
        })
        content.addView(label(
            tr("تقویم روزانه زادالمعاد", "Zad Al-Maad Daily Calendar", "تقويم زاد المعاد اليومي"),
            23f, white, true
        ).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.createFromAsset(assets, "fonts/Sahel-Black.ttf")
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        content.addView(label(
            tr(
                "تاریخ امروز را همیشه به‌موقع ببینید؛ با یک اعلان آرام که هر روز به‌صورت خودکار به‌روز می‌شود.",
                "Keep today's date close at hand with a quiet notification that updates automatically every day.",
                "تابع تاريخ اليوم بسهولة عبر إشعار هادئ يتحدّث تلقائياً كل يوم."
            ), 12.5f, Color.rgb(226, 237, 250)
        ).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(5).toFloat(), 1.08f)
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(23) })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(18))
            background = rounded(Color.WHITE, 23, Color.rgb(224, 235, 247))
            elevation = dp(9).toFloat()
        }
        val cardHeading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val miniIcon = TextView(this).apply {
            text = "✦"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(147, 103, 31))
            background = rounded(Color.rgb(250, 241, 220), 12)
        }
        cardHeading.addView(miniIcon, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(14) })
        cardHeading.addView(label(
            tr("با فعال‌سازی اعلان چه چیزی دریافت می‌کنید؟", "What you get with notifications", "ماذا تستفيد من تفعيل الإشعارات؟"),
            12f, cardInk, true
        ).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(cardHeading, match())

        val separator = View(this).apply { setBackgroundColor(Color.rgb(235, 240, 246)) }
        card.addView(separator, LinearLayout.LayoutParams(-1, dp(1)).apply {
            topMargin = dp(15); bottomMargin = dp(11)
        })

        val benefits = listOf(
            Pair("◷", tr("تاریخ شمسی و قمری در یک نگاه", "Solar Hijri and lunar dates at a glance", "التاريخان الشمسي والهجري في لمحة")),
            Pair("↻", tr("به‌روزرسانی خودکار هر شب ساعت ۰۰:۰۰", "Automatic update every night at 00:00", "تحديث تلقائي كل ليلة عند 00:00")),
            Pair("✓", tr("اعلان ثابت و کم‌صدا؛ بدون مزاحمت", "A quiet, persistent notification", "إشعار ثابت وهادئ دون إزعاج"))
        )
        benefits.forEachIndexed { index, benefit ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(0, dp(8), 0, dp(8))
            }
            val symbol = TextView(this).apply {
                text = benefit.first
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(if (index == 2) success else Color.rgb(25, 111, 177))
                background = rounded(if (index == 2) Color.rgb(231, 247, 241) else Color.rgb(235, 245, 253), 11)
            }
            row.addView(symbol, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(14) })
            row.addView(label(benefit.second, 11f, cardInk).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(11), 0, 0, 0)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(row, match())
        }
        content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(20) })

        val enable = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(239, 199, 116), Color.rgb(215, 164, 73))
            ).apply {
                cornerRadius = dp(17).toFloat()
                setStroke(dp(1), Color.argb(210, 255, 242, 207))
            }
            elevation = dp(5).toFloat()
            isClickable = true
            isFocusable = true
            contentDescription = tr("فعال‌سازی اعلان تقویم", "Enable calendar notification", "تفعيل إشعار التقويم")
            addView(label(
                tr("فعال‌سازی اعلان تقویم", "Enable calendar notification", "تفعيل إشعار التقويم"),
                13f, Color.rgb(47, 43, 35), true
            ).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-2, -2))
            setOnClickListener {
                getSharedPreferences("app_settings", MODE_PRIVATE).edit()
                    .putBoolean("calendar_permission_prompt_completed", true).apply()
                if (Build.VERSION.SDK_INT >= 33 && !hasCalendarNotificationPermission()) {
                    requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 8301)
                } else {
                    requestExactAlarmAccessIfNeeded()
                    CalendarDateNotification.schedule(this@MainActivity)
                    showHome()
                }
            }
        }
        content.addView(enable, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) })

        content.addView(label(
            tr("فعلاً نه، بعداً", "Not now, maybe later", "ليس الآن، لاحقاً"),
            11f, Color.rgb(230, 240, 252)
        ).apply {
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(13), dp(18), dp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                getSharedPreferences("app_settings", MODE_PRIVATE).edit()
                    .putBoolean("calendar_permission_prompt_completed", true).apply()
                CalendarDateNotification.cancel(this@MainActivity)
                showHome()
            }
        }, LinearLayout.LayoutParams(-1, -2))

        content.addView(label(
            tr("هر زمان خواستید، از تنظیمات گوشی قابل تغییر است.", "You can change this anytime in your device settings.", "يمكنك تغيير ذلك في إعدادات جهازك في أي وقت."),
            9f, Color.rgb(197, 218, 241)
        ).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(7)
        })

        scroll.addView(content, FrameLayout.LayoutParams(-1, -2))
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    @Suppress("DEPRECATION")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 8301) {
            if (grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestExactAlarmAccessIfNeeded()
                CalendarDateNotification.schedule(this)
            }
            else CalendarDateNotification.cancel(this)
            showHome()
        }
    }

    override fun setContentView(view: View) {
        if (isDarkTheme) applyDarkTheme(view)
        super.setContentView(view)
        if (isDarkTheme) { window.statusBarColor = Color.rgb(18,25,38); window.navigationBarColor = Color.rgb(18,25,38); window.decorView.systemUiVisibility = 0 }
    }
    private fun applyDarkTheme(view: View) {
        if (view is TextView) {
            if (Color.luminance(view.currentTextColor) < 0.62f) view.setTextColor(Color.rgb(232,237,245))
            if (Color.luminance(view.currentHintTextColor) < 0.62f) view.setHintTextColor(Color.rgb(157,170,190))
        }
        val bg = view.background?.mutate()
        when (bg) {
            is ColorDrawable -> { if (Color.luminance(bg.color) > 0.68f) bg.color = Color.rgb(35,45,62); view.background = bg }
            is android.graphics.drawable.GradientDrawable -> {
                if (Build.VERSION.SDK_INT >= 24) {
                    val colors = bg.colors
                    if (colors != null && colors.all { Color.luminance(it) > 0.68f }) bg.colors = colors.map { Color.rgb(35,45,62) }.toIntArray()
                    else if (bg.color != null && Color.luminance(bg.color!!.defaultColor) > 0.68f) bg.setColor(Color.rgb(35,45,62))
                }
                view.background = bg
            }
        }
        if (view is android.view.ViewGroup) for (i in 0 until view.childCount) applyDarkTheme(view.getChildAt(i))
    }
    private fun themeToggleButton(): View {
        val button = FrameLayout(this).apply {
            contentDescription = tr("تغییر حالت شب و روز", "Toggle dark and light mode", "تبديل الوضع الليلي والنهاري")
            isClickable = true
            isFocusable = true
            background = rounded(Color.argb(35, 255, 255, 255), 24, Color.argb(90, 255, 255, 255))
            setOnClickListener { toggleTheme() }
        }
        val icon = object : View(this) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            init { setLayerType(View.LAYER_TYPE_SOFTWARE, null) }
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                canvas.save()
                canvas.scale(width / 64f, height / 64f)
                paint.style = Paint.Style.FILL
                paint.shader = null
                paint.color = Color.argb(75, 0, 0, 0)
                canvas.drawOval(9f, 53f, 56f, 62f, paint)
                paint.setShadowLayer(5f, 1f, 4f, Color.argb(95, 0, 0, 0))
                paint.shader = android.graphics.LinearGradient(10f, 7f, 54f, 56f,
                    if (isDarkTheme) Color.rgb(38, 63, 112) else Color.rgb(126, 211, 255),
                    if (isDarkTheme) Color.rgb(9, 25, 65) else Color.rgb(27, 105, 198),
                    android.graphics.Shader.TileMode.CLAMP)
                canvas.drawCircle(32f, 30f, 23f, paint)
                paint.clearShadowLayer()
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.2f
                paint.color = Color.argb(210, 224, 242, 255)
                canvas.drawCircle(32f, 30f, 23f, paint)
                paint.style = Paint.Style.FILL
                if (isDarkTheme) {
                    paint.color = Color.rgb(255, 210, 93)
                    for (a in 0 until 8) {
                        val angle = Math.toRadians((a * 45).toDouble())
                        val x1 = 32f + kotlin.math.cos(angle).toFloat() * 14f
                        val y1 = 30f + kotlin.math.sin(angle).toFloat() * 14f
                        val x2 = 32f + kotlin.math.cos(angle).toFloat() * 19f
                        val y2 = 30f + kotlin.math.sin(angle).toFloat() * 19f
                        paint.strokeWidth = 2.8f
                        paint.strokeCap = Paint.Cap.ROUND
                        canvas.drawLine(x1, y1, x2, y2, paint)
                    }
                    paint.style = Paint.Style.FILL
                    paint.setShadowLayer(3f, 1f, 2f, Color.argb(110, 0, 0, 0))
                    paint.shader = android.graphics.LinearGradient(21f, 17f, 43f, 45f,
                        Color.rgb(255, 250, 190), Color.rgb(244, 145, 43), android.graphics.Shader.TileMode.CLAMP)
                    canvas.drawCircle(32f, 30f, 10f, paint)
                    paint.shader = null
                    paint.clearShadowLayer()
                    paint.color = Color.argb(150, 255, 255, 255)
                    canvas.drawCircle(28f, 26f, 3f, paint)
                } else {
                    paint.setShadowLayer(3f, 1f, 3f, Color.argb(110, 0, 0, 0))
                    paint.shader = android.graphics.LinearGradient(17f, 13f, 45f, 48f,
                        Color.rgb(255, 255, 226), Color.rgb(239, 177, 69), android.graphics.Shader.TileMode.CLAMP)
                    canvas.drawCircle(29f, 29f, 15f, paint)
                    paint.shader = null
                    paint.clearShadowLayer()
                    paint.color = Color.rgb(48, 132, 213)
                    canvas.drawCircle(37f, 23f, 13f, paint)
                    paint.color = Color.argb(170, 255, 255, 255)
                    canvas.drawCircle(23f, 20f, 3f, paint)
                    paint.color = Color.rgb(255, 235, 169)
                    canvas.drawCircle(47f, 14f, 2f, paint)
                    canvas.drawCircle(15f, 39f, 1.8f, paint)
                }
                canvas.restore()
            }
        }
        button.addView(icon, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER))
        return button
    }

    private fun languageToggleButton(): View {
        val button = FrameLayout(this).apply {
            contentDescription = tr("تغییر زبان", "Change language", "تغيير اللغة")
            isClickable = true
            isFocusable = true
            background = rounded(Color.argb(35, 255, 255, 255), 24, Color.argb(90, 255, 255, 255))
            setOnClickListener { showLanguagePicker() }
        }
        button.addView(globeIconView(dp(30)), FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER))
        return button
    }

    private fun globeIconView(size: Int): View = object : View(this) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        init { setLayerType(View.LAYER_TYPE_SOFTWARE, null) }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.save()
            canvas.scale(width / 64f, height / 64f)
            paint.style = Paint.Style.FILL
            paint.shader = null
            paint.color = Color.argb(75, 0, 0, 0)
            canvas.drawOval(10f, 54f, 55f, 61f, paint)
            paint.setShadowLayer(5f, 1f, 4f, Color.argb(100, 0, 0, 0))
            paint.shader = android.graphics.LinearGradient(9f, 7f, 54f, 57f,
                Color.rgb(113, 220, 255), Color.rgb(12, 76, 169), android.graphics.Shader.TileMode.CLAMP)
            canvas.drawCircle(32f, 30f, 23f, paint)
            paint.shader = null
            paint.clearShadowLayer()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f
            paint.color = Color.rgb(255, 218, 126)
            canvas.drawCircle(32f, 30f, 23f, paint)
            paint.strokeWidth = 2.6f
            paint.color = Color.argb(225, 224, 247, 255)
            canvas.drawOval(21f, 7f, 43f, 53f, paint)
            canvas.drawOval(10f, 20f, 54f, 40f, paint)
            canvas.drawLine(10f, 30f, 54f, 30f, paint)
            paint.style = Paint.Style.FILL
            paint.shader = android.graphics.LinearGradient(14f, 10f, 32f, 32f,
                Color.argb(175, 255, 255, 255), Color.argb(0, 255, 255, 255), android.graphics.Shader.TileMode.CLAMP)
            canvas.drawOval(15f, 11f, 29f, 23f, paint)
            paint.shader = null
            paint.color = Color.argb(155, 255, 255, 255)
            canvas.drawCircle(24f, 14f, 2.2f, paint)
            canvas.restore()
        }
    }.apply { contentDescription = tr("کره زمین؛ تغییر زبان", "Globe; change language", "الكرة الأرضية؛ تغيير اللغة") }

    private fun notificationBellButton(): View {
        val prefs = getSharedPreferences("announcement_cache", MODE_PRIVATE)
        val button = FrameLayout(this).apply {
            contentDescription = tr("اطلاعیه‌ها", "Announcements", "الإعلانات")
            isClickable = true
            isFocusable = true
            background = rounded(Color.argb(35, 255, 255, 255), 24, Color.argb(90, 255, 255, 255))
            setOnClickListener { showAnnouncementsFeed() }
        }
        val glyph = object : View(this) {
            private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 3.2f
                strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
                color = Color.WHITE
            }
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas); canvas.save(); canvas.scale(width / 64f, height / 64f)
                canvas.drawArc(RectF(17f, 13f, 47f, 49f), 180f, 180f, false, p)
                canvas.drawLine(17f, 31f, 17f, 43f, p); canvas.drawLine(47f, 31f, 47f, 43f, p)
                canvas.drawLine(17f, 43f, 11f, 49f, p); canvas.drawLine(47f, 43f, 53f, 49f, p)
                canvas.drawLine(11f, 49f, 53f, 49f, p)
                canvas.drawArc(RectF(25f, 43f, 39f, 57f), 0f, 180f, false, p)
                canvas.restore()
            }
        }
        button.addView(glyph, FrameLayout.LayoutParams(dp(29), dp(29), Gravity.CENTER))
        fun refreshBadge() {
            val raw = prefs.getString("feed", null)
            var count = 0
            if (!raw.isNullOrBlank()) try {
                val arr = JSONObject(raw).optJSONArray("announcements") ?: org.json.JSONArray()
                val read = prefs.getStringSet("read_ids", emptySet()) ?: emptySet()
                count = (0 until arr.length()).count { i ->
                    val item = arr.optJSONObject(i) ?: return@count false
                    item.optBoolean("published", true) && item.optString("id") !in read
                }
            } catch (_: Exception) { }
            button.findViewWithTag<TextView>("unread_badge")?.let { button.removeView(it) }
            if (count > 0) {
                val badge = TextView(this).apply {
                    tag = "unread_badge"; text = if (count > 99) "99+" else count.toString()
                    textSize = 9f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                    setTextColor(Color.WHITE); background = rounded(Color.rgb(220, 55, 65), 10)
                    minWidth = dp(17); setPadding(dp(4), 0, dp(4), 0)
                }
                button.addView(badge, FrameLayout.LayoutParams(-2, dp(17), Gravity.TOP or Gravity.END))
            }
        }
        refreshBadge()
        button.tag = "announcement_bell"
        return button
    }

    private fun showAnnouncementsFeed() {
        val prefs = getSharedPreferences("announcement_cache", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(canvas)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(14))
        }
        header.addView(label("‹", 28f, blue, true).apply {
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            contentDescription = tr("بازگشت", "Back", "رجوع")
            setOnClickListener { showHome() }
        }, LinearLayout.LayoutParams(dp(42), dp(42)))
        header.addView(label(
            tr("اطلاعیه‌ها", "Announcements", "الإعلانات"),
            18f, if (isDarkTheme) white else navy, true
        ), LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(header, match())

        val status = label(
            tr("در حال دریافت آخرین اطلاعیه‌ها…", "Refreshing announcements…", "جارٍ تحديث الإعلانات…"),
            10.5f, muted
        ).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(18), dp(2), dp(18), dp(8))
        }
        root.addView(status, match())

        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(24))
        }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        fun render(raw: String) {
            list.removeAllViews()
            try {
                val arr = JSONObject(raw).optJSONArray("announcements")
                    ?: throw org.json.JSONException("Missing announcements array")
                val readIds = (prefs.getStringSet("read_ids", emptySet()) ?: emptySet()).toMutableSet()
                val items = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
                    .filter { it.optBoolean("published", true) }
                    .sortedByDescending { it.optString("publishedAt") }

                if (items.isEmpty()) {
                    list.addView(label(
                        tr("هنوز اطلاعیه‌ای منتشر نشده است.", "No announcements yet.", "لا توجد إعلانات حالياً."),
                        13f, muted
                    ).apply {
                        gravity = Gravity.CENTER
                        setPadding(0, dp(40), 0, dp(40))
                    }, match())
                }

                items.forEach { item ->
                    val id = item.optString("id")
                    val wasRead = id.isNotBlank() && id in readIds
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                        background = rounded(
                            if (isDarkTheme) Color.rgb(35,45,62) else Color.WHITE, 17,
                            if (isDarkTheme) Color.rgb(76,91,113) else Color.rgb(220,231,243)
                        )
                        isClickable = id.isNotBlank() && !wasRead
                        isFocusable = isClickable
                    }
                    val title = item.optString("title").ifBlank {
                        tr("اطلاعیه", "Announcement", "إعلان")
                    }
                    card.addView(label(title, 14f, if (wasRead) muted else blue, true), match())
                    val date = item.optString("publishedAt")
                    if (date.isNotBlank()) card.addView(label(date.replace("T", " ").take(16), 10f, muted), match())
                    card.addView(label(
                        item.optString("body"), 12f,
                        if (isDarkTheme) Color.rgb(230,235,243) else ink
                    ).apply {
                        setPadding(0, dp(8), 0, 0)
                        setLineSpacing(dp(3).toFloat(), 1.05f)
                        gravity = Gravity.START
                    }, match())

                    if (!wasRead && id.isNotBlank()) {
                        card.setOnClickListener {
                            val updatedReadIds = (prefs.getStringSet("read_ids", emptySet()) ?: emptySet()).toMutableSet()
                            updatedReadIds.add(id)
                            prefs.edit().putStringSet("read_ids", updatedReadIds).apply()
                            render(raw)
                        }
                    }
                    list.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                        bottomMargin = dp(10)
                    })
                }
            } catch (_: Exception) {
                list.removeAllViews()
                list.addView(label(
                    tr("ساختار اطلاعات اطلاعیه‌ها معتبر نیست.", "Announcement data is invalid.", "بيانات الإعلانات غير صالحة."),
                    12f, muted
                ), match())
            }
        }

        val cached = prefs.getString("feed", null)
        if (!cached.isNullOrBlank()) render(cached)
        else list.addView(label(
            tr("هنوز نسخه ذخیره‌شده‌ای از اطلاعیه‌ها وجود ندارد.", "No saved announcements are available yet.", "لا توجد إعلانات محفوظة بعد."),
            12f, muted
        ), match())

        setContentView(root)
        Thread {
            var connection: HttpURLConnection? = null
            try {
                val url = URL("https://raw.githubusercontent.com/sepehrjahanbakhsh44/zadalmaad/version-0.2.33-game-construction-countdown/announcements.json?t=" + System.currentTimeMillis())
                connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 12000
                    requestMethod = "GET"
                    useCaches = false
                    setRequestProperty("Cache-Control", "no-cache, no-store, max-age=0")
                    setRequestProperty("Pragma", "no-cache")
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Connection", "close")
                }
                val responseCode = connection.responseCode
                if (responseCode !in 200..299) throw java.io.IOException("HTTP $responseCode")
                val fresh = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val freshArray = JSONObject(fresh).optJSONArray("announcements")
                    ?: throw org.json.JSONException("Missing announcements array")
                prefs.edit().putString("feed", fresh).putLong("feed_fetched_at", System.currentTimeMillis()).apply()
                runOnUiThread {
                    if (!isFinishing) {
                        render(fresh)
                        val publishedCount = (0 until freshArray.length()).count { i ->
                            freshArray.optJSONObject(i)?.optBoolean("published", true) == true
                        }
                        status.text = tr(
                            "اطلاعیه‌ها به‌روز شد؛ $publishedCount مورد منتشرشده",
                            "Announcements updated; $publishedCount published",
                            "تم تحديث الإعلانات؛ $publishedCount منشور"
                        )
                        status.setTextColor(if (isDarkTheme) Color.rgb(125, 205, 160) else Color.rgb(36, 132, 91))
                    }
                }
            } catch (error: Exception) {
                val detail = error.message?.take(100).orEmpty()
                runOnUiThread {
                    if (!isFinishing) {
                        status.text = if (!cached.isNullOrBlank()) tr(
                            "اتصال برقرار نشد؛ آخرین اطلاعیه‌های ذخیره‌شده نمایش داده می‌شوند.",
                            "Could not connect; showing the last saved announcements.",
                            "تعذر الاتصال؛ يتم عرض آخر الإعلانات المحفوظة."
                        ) else tr(
                            "دریافت اطلاعیه‌ها ناموفق بود. اتصال اینترنت را بررسی و دوباره وارد شوید.",
                            "Could not load announcements. Check your connection and try again.",
                            "تعذر تحميل الإعلانات. تحقق من الاتصال وحاول مجدداً."
                        )
                        status.setTextColor(Color.rgb(190, 105, 45))
                        if (cached.isNullOrBlank()) {
                            list.removeAllViews()
                            list.addView(label(
                                tr("خطا: $detail", "Error: $detail", "خطأ: $detail"),
                                11f, muted
                            ), match())
                        }
                    }
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun toggleTheme() {
        isDarkTheme = !isDarkTheme
        getSharedPreferences("app_settings", MODE_PRIVATE).edit().putBoolean("dark_theme", isDarkTheme).apply()
        recreate()
    }
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        when (currentSubPage) {
            "story_detail" -> showQuranicStoriesPage()
            "prayer_detail" -> showPrayersPage()
            "worship" -> {
                if (worshipSelectedChapterIndex != null) {
                    worshipSelectedChapterIndex = null
                    showWorshipPage()
                } else {
                    currentSubPage = ""
                    showingQuickAccessPage = false
                    showHome()
                }
            }
            "stories", "quran", "prayers", "game" -> {
                currentSubPage = ""
                showingQuickAccessPage = false
                showHome()
            }
            else -> if (showingQuickAccessPage) {
                showingQuickAccessPage = false
                showHome()
            } else super.onBackPressed()
        }
    }

    private fun showQuickAccessPage() {
        showingQuickAccessPage = true
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setContentView(View(this).apply {
            setBackgroundColor(canvas)
        })
    }

    private fun quickAccessGlyph(kind: String, tint: Int): View = object : View(this) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.STROKE
            strokeWidth = 3.6f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.save()
            canvas.scale(width / 48f, height / 48f)
            when (kind) {
                "quran" -> {
                    // Premium Mushaf icon: emerald leather cover, gilded tooling,
                    // raised spine and a traditional eight-point ornamental medallion.
                    val cover = Path().apply {
                        moveTo(10f, 7f); quadTo(7f, 7f, 7f, 12f); lineTo(7f, 37f)
                        quadTo(7f, 41f, 12f, 40f); lineTo(37f, 40f)
                        quadTo(41f, 40f, 41f, 36f); lineTo(41f, 11f)
                        quadTo(41f, 7f, 37f, 7f); close()
                    }
                    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        shader = android.graphics.LinearGradient(7f, 7f, 41f, 41f,
                            intArrayOf(Color.rgb(8, 91, 72), Color.rgb(4, 55, 49), Color.rgb(13, 105, 78)),
                            null, android.graphics.Shader.TileMode.CLAMP)
                    }
                    canvas.drawPath(cover, fill)
                    val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(226, 190, 111); style = Paint.Style.STROKE
                        strokeWidth = 1.25f; strokeJoin = Paint.Join.ROUND
                    }
                    canvas.drawRoundRect(RectF(10f, 10f, 38f, 37f), 2.5f, 2.5f, goldPaint)
                    canvas.drawLine(13f, 9f, 13f, 38f, goldPaint)
                    canvas.drawLine(16f, 13f, 35f, 13f, goldPaint)
                    canvas.drawLine(16f, 34f, 35f, 34f, goldPaint)
                    val medallion = Path().apply {
                        for (i in 0 until 16) {
                            val a = Math.PI * i / 8.0 - Math.PI / 2.0
                            val r = if (i % 2 == 0) 9f else 6.2f
                            val x = 26f + kotlin.math.cos(a).toFloat() * r
                            val y = 23.5f + kotlin.math.sin(a).toFloat() * r
                            if (i == 0) moveTo(x, y) else lineTo(x, y)
                        }
                        close()
                    }
                    val medFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(12, 77, 62); style = Paint.Style.FILL
                    }
                    canvas.drawPath(medallion, medFill)
                    canvas.drawPath(medallion, goldPaint)
                    canvas.drawCircle(26f, 23.5f, 3.2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(235, 205, 135); style = Paint.Style.FILL
                    })
                    canvas.drawCircle(26f, 23.5f, 1.35f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(12, 77, 62); style = Paint.Style.FILL
                    })
                    // Small gilded corner flourishes.
                    for (x in listOf(17f, 35f)) for (y in listOf(17f, 30f)) {
                        canvas.drawCircle(x, y, 1f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(235, 205, 135); style = Paint.Style.FILL
                        })
                    }
                    fill.shader = null
                }
                "stories" -> {
                    canvas.drawRoundRect(RectF(8f, 8f, 40f, 40f), 7f, 7f, p)
                    canvas.drawLine(14f, 17f, 34f, 17f, p); canvas.drawLine(14f, 24f, 31f, 24f, p)
                    canvas.drawCircle(24f, 33f, 3f, p)
                }
                "prayers" -> {
                    canvas.drawCircle(24f, 24f, 16f, p)
                    canvas.drawPath(Path().apply { moveTo(15f, 25f); quadTo(24f, 10f, 33f, 25f); quadTo(24f, 39f, 15f, 25f) }, p)
                    canvas.drawCircle(24f, 24f, 3f, p)
                }
                "worship" -> {
                    canvas.drawRoundRect(RectF(10f, 8f, 38f, 40f), 5f, 5f, p)
                    canvas.drawLine(16f, 17f, 32f, 17f, p); canvas.drawLine(16f, 24f, 32f, 24f, p)
                    canvas.drawLine(16f, 31f, 27f, 31f, p)
                }
                "calendar" -> {
                    canvas.drawRoundRect(RectF(7f, 10f, 41f, 39f), 5f, 5f, p)
                    canvas.drawLine(7f, 19f, 41f, 19f, p)
                    canvas.drawLine(16f, 6f, 16f, 14f, p); canvas.drawLine(32f, 6f, 32f, 14f, p)
                    canvas.drawCircle(17f, 27f, 2f, p); canvas.drawCircle(25f, 27f, 2f, p); canvas.drawCircle(33f, 27f, 2f, p)
                }
                "dhikr" -> {
                    canvas.drawCircle(24f, 24f, 13f, p)
                    for (i in 0 until 8) {
                        val a = Math.PI * 2.0 * i / 8.0
                        canvas.drawCircle((24 + 18 * kotlin.math.cos(a)).toFloat(), (24 + 18 * kotlin.math.sin(a)).toFloat(), 2.1f, p)
                    }
                    canvas.drawCircle(24f, 24f, 3f, p)
                }
                "game" -> {
                    canvas.drawRoundRect(RectF(6f, 13f, 42f, 35f), 8f, 8f, p)
                    canvas.drawLine(14f, 24f, 23f, 24f, p); canvas.drawLine(18.5f, 19.5f, 18.5f, 28.5f, p)
                    canvas.drawCircle(31f, 22f, 2f, p); canvas.drawCircle(36f, 27f, 2f, p)
                }
                "settings" -> {
                    canvas.drawCircle(24f, 24f, 13f, p); canvas.drawCircle(24f, 24f, 5f, p)
                    for (i in 0 until 8) {
                        val a = Math.PI * 2.0 * i / 8.0
                        val x1 = 24 + 14 * kotlin.math.cos(a); val y1 = 24 + 14 * kotlin.math.sin(a)
                        val x2 = 24 + 19 * kotlin.math.cos(a); val y2 = 24 + 19 * kotlin.math.sin(a)
                        canvas.drawLine(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat(), p)
                    }
                }
                else -> {
                    canvas.drawCircle(24f, 24f, 17f, p)
                    canvas.drawCircle(24f, 16f, 1.5f, p)
                    canvas.drawLine(24f, 22f, 24f, 32f, p)
                }
            }
            canvas.restore()
        }
    }

    private fun showSplash() {
        window.statusBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        // One full-screen canvas is kept throughout the transition, so the
        // welcome page never resizes or flashes between separate layouts.
        val splash = FrameLayout(this).apply {
            setBackgroundColor(Color.WHITE)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(24), dp(28), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val appIcon = ImageView(this).apply {
            setImageDrawable(getDrawable(R.mipmap.ic_launcher))
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            contentDescription = tr("نشان زادالمعاد", "Zad Al-Maad icon", "شعار زاد المعاد")
        }
        content.addView(appIcon, LinearLayout.LayoutParams(dp(132), dp(132)).apply {
            bottomMargin = dp(22)
        })
        val welcome = TextView(this).apply {
            text = tr("به زادالمعاد خوش آمدید", "Welcome to Zad Al-Maad", "مرحباً بك في زاد المعاد")
            textSize = 25f
            setTextColor(navy)
            gravity = Gravity.CENTER
            typeface = Typeface.createFromAsset(assets, "fonts/Sahel-Black.ttf")
            alpha = 0f
            translationY = dp(12).toFloat()
        }
        content.addView(welcome, match())
        val version = TextView(this).apply {
            text = persianDigits("نسخه ${appVersionName()}")
            textSize = 10f
            setTextColor(blue)
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
            typeface = Typeface.createFromAsset(assets, "fonts/Sahel-Black.ttf")
            alpha = 0f
        }
        content.addView(version, match())
        splash.addView(content, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
            Gravity.CENTER
        ))

        // Begin with only the app mark centered. Then lift it into its final
        // place while the welcome copy gently appears beneath it.
        appIcon.translationY = dp(76).toFloat()
        setContentView(splash)
        Handler(mainLooper).postDelayed({
            appIcon.animate()
                .translationY(0f)
                .setDuration(900)
                .setInterpolator(DecelerateInterpolator(1.8f))
                .start()
            welcome.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(180)
                .setDuration(720)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
            version.animate()
                .alpha(1f)
                .setStartDelay(420)
                .setDuration(620)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .withEndAction {
                    Handler(mainLooper).postDelayed({ showNotificationPermissionIntroThenHome() }, 1050)
                }
                .start()
        }, 650)
    }

    /**
     * Home screen composition root.
     * Header, scrollable content and bottom navigation are independent view sections.
     */
    private fun showHome() {
        // Draw the blue home header behind the transparent system status bar.
        window.statusBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(canvas)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val header = createHomeHeader()
        root.addView(header, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val bodyScroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(canvas)
        }
        val body = createHomeBody()
        bodyScroll.addView(body)
        root.addView(bodyScroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val footer = createHomeFooter()
        root.addView(footer, LinearLayout.LayoutParams(-1, dp(76)).apply {
            marginStart = dp(16)
            marginEnd = dp(16)
        })

        // Animate each section independently; changes inside one section do not
        // require rebuilding the layout rules of the other sections.
        for (index in 0 until body.childCount) {
            body.getChildAt(index).apply {
                alpha = 0f
                translationY = dp(14).toFloat()
            }
        }
        footer.alpha = 0f
        footer.translationY = dp(8).toFloat()
        setContentView(root)
        for (index in 0 until body.childCount) {
            body.getChildAt(index).animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(index * 42L)
                .setDuration(460)
                .setInterpolator(DecelerateInterpolator(1.7f))
                .start()
        }
        footer.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(180)
            .setDuration(420)
            .setInterpolator(DecelerateInterpolator(1.7f))
            .start()
    }

    /** Header section: brand identity and global appearance/language controls. */
    // Full-width home header layout, with seamless status-bar integration and gold lower trim.
    private fun createHomeHeader(): View {
        // Premium blue identity header
        val statusBarHeight = resources.getIdentifier("status_bar_height", "dimen", "android")
            .takeIf { it > 0 }?.let { resources.getDimensionPixelSize(it) } ?: dp(24)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Keep the content clear of status icons while the background reaches the screen edge.
            setPadding(dp(18), statusBarHeight + dp(14), dp(18), dp(18))
            val blueGradient = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(4, 35, 91), Color.rgb(13, 91, 178), Color.rgb(35, 145, 218), Color.rgb(7, 72, 151))
            ).apply {
                // Full-bleed header: square top corners meet both screen edges;
                // only the lower corners stay softly rounded.
                setCornerRadii(floatArrayOf(
                    0f, 0f,
                    0f, 0f,
                    dp(18).toFloat(), dp(18).toFloat(),
                    dp(18).toFloat(), dp(18).toFloat()
                ))
                setStroke(dp(1), Color.argb(150, 255, 225, 160))
            }
            // Clean blue gradient; the white arabesque is added as a separate image below.
            background = blueGradient
            elevation = dp(12).toFloat()
            clipToOutline = true
        }

        header.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.TRANSPARENT, Color.argb(210, 255, 255, 255), Color.TRANSPARENT)).apply {
                cornerRadius = dp(3).toFloat()
            }
            alpha = 0.72f
        }, LinearLayout.LayoutParams(dp(82), dp(3)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(5)
        })

        // Center the brand against the full blue header, independently of the language action.
        val top = FrameLayout(this)
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        brand.addView(label("زادالمعاد", 25f, white, true).apply {
            typeface = Typeface.createFromAsset(assets, "fonts/Lalezar-Regular.ttf")
            gravity = Gravity.CENTER
            setShadowLayer(dp(4).toFloat(), 0f, dp(3).toFloat(), Color.argb(175, 0, 20, 55))
        })
        brand.addView(label(tr("همراه معنوی زندگی", "Your spiritual companion", "رفيقك الروحي"), 12f, Color.rgb(232, 243, 255)).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            includeFontPadding = false
        })
        top.addView(brand, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ).apply { leftMargin = dp(44); rightMargin = dp(44) })
        top.addView(languageToggleButton().apply {
            translationY = -dp(3).toFloat()
        }, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.END or Gravity.CENTER_VERTICAL))
        top.addView(notificationBellButton().apply {
            translationY = -dp(3).toFloat()
        }, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.START or Gravity.CENTER_VERTICAL))
        header.addView(top, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, dp(76)
        ))

        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.islimi_header)
            scaleType = ImageView.ScaleType.FIT_CENTER
            alpha = 0.94f
            contentDescription = "تزئین اسلیمی سفید"
        }, LinearLayout.LayoutParams(-1, dp(42)).apply {
            topMargin = dp(4)
            bottomMargin = dp(2)
        })

        return header
    }

    /** Body section: announcements, daily verse, assistant banner and quick links. */
    private fun createHomeBody(): LinearLayout {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(22))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(canvas)
        }
        // Announcements are shown only on the dedicated page opened from the bell.
        page.addView(View(this).apply { setBackgroundColor(Color.TRANSPARENT) },
            LinearLayout.LayoutParams(1, dp(18)))

        val featured = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(4, 25, 62), Color.rgb(9, 66, 126), Color.rgb(4, 35, 83))).apply {
                cornerRadius = dp(15).toFloat()
                setStroke(dp(1), gold)
            }
            clipToOutline = true
            elevation = dp(3).toFloat()
        }
        val tickerContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(7), dp(13), dp(7))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val tickerHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        tickerHeader.addView(label("●", 9f, Color.rgb(255, 190, 90), true),
            LinearLayout.LayoutParams(dp(14), dp(18)))
        tickerHeader.addView(label(tr("آیه امروز", "VERSE OF THE DAY", "آية اليوم"), 10f, Color.rgb(255, 224, 153), true).apply {
            gravity = Gravity.CENTER_VERTICAL
        }, LinearLayout.LayoutParams(-2, dp(18)))
        tickerHeader.addView(View(this).apply { setBackgroundColor(Color.argb(110,255,255,255)) },
            LinearLayout.LayoutParams(0, dp(1), 1f).apply { marginStart = dp(8) })
        tickerContent.addView(tickerHeader, match())
        val tickerTrack = FrameLayout(this).apply {
            clipChildren = true
            clipToPadding = true
        }
        val verseArabic = label(tr("در حال دریافت آیه امروز...", "Loading today's verse...", "جارٍ تحميل آية اليوم..."), 16f, white, true).apply {
            gravity = Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            textDirection = View.TEXT_DIRECTION_RTL
            typeface = quranArabicTypeface
            setSingleLine(true)
            setHorizontallyScrolling(true)
            maxLines = 1
            ellipsize = null
            includeFontPadding = false
        }
        tickerTrack.addView(verseArabic, FrameLayout.LayoutParams(-2, dp(34), Gravity.CENTER_VERTICAL))
        tickerContent.addView(tickerTrack, LinearLayout.LayoutParams(-1, dp(34)))
        val verseTranslation = label("", 1f, white)
        val verseReference = label("", 1f, white)
        val verseAttribution = label("", 1f, white)
        verseTranslation.visibility = View.GONE
        verseReference.visibility = View.GONE
        verseAttribution.visibility = View.GONE
        tickerContent.addView(verseTranslation)
        tickerContent.addView(verseReference)
        tickerContent.addView(verseAttribution)
        featured.addView(tickerContent, FrameLayout.LayoutParams(-1, -1))
        fun runVerseTicker() {
            if (!verseArabic.isAttachedToWindow || tickerTrack.width == 0 || verseArabic.width == 0) return
            verseArabic.animate().cancel()
            val textWidth = verseArabic.width.toFloat()
            val travel = tickerTrack.width + textWidth
            verseArabic.translationX = -textWidth
            verseArabic.animate()
                .translationX(tickerTrack.width.toFloat())
                .setDuration((travel / resources.displayMetrics.density * 22f).toLong().coerceAtLeast(1000L))
                .setInterpolator(LinearInterpolator())
                .withEndAction { runVerseTicker() }
                .start()
        }
        verseArabic.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (tickerTrack.width > 0) tickerTrack.post { runVerseTicker() }
        }
        tickerTrack.post { runVerseTicker() }
        page.addView(featured, match().apply {
            height = dp(82)
            topMargin = dp(0)
            bottomMargin = dp(18)
        })
        loadDailyVerse(verseArabic, verseTranslation, verseReference)

        // Full-width assistant banner artwork, preserving the former card's 74dp height (v0.2.44).
        val reminder = ImageView(this).apply {
            setImageResource(R.drawable.dastiarhushmand_icon)
            scaleType = ImageView.ScaleType.FIT_XY
            background = rounded(Color.TRANSPARENT, 19)
            clipToOutline = true
            isClickable = true
            isFocusable = true
            contentDescription = tr("دستیار هوشمند زادالمعاد", "Zad Al-Maad AI Assistant", "مساعد زاد المعاد الذكي")
            setOnClickListener { showSmartAssistantChat() }
        }
        page.addView(reminder, match().apply {
            height = dp(90)
            bottomMargin = dp(18)
        })

        page.addView(label(tr("دسترسی سریع", "Quick access", "الوصول السريع"), 17f, ink, true).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(2), 0, dp(2), dp(12))
        }, match())

        // Compact three-column quick-access grid. Every tile is wired to an
        // existing destination; the icon artwork is drawn natively in Canvas.
        val quickItems = listOf(
            Triple(tr("قرآن کریم", "Holy Quran", "القرآن الكريم"), "quran", "quran"),
            Triple(tr("داستان‌های قرآنی", "Quranic Stories", "القصص القرآني"), "stories", "stories"),
            Triple(tr("ادعیه و زیارات", "Prayers & Ziyarat", "الأدعية والزيارات"), "duas", "prayers"),
            Triple(tr("احکام و عبادات", "Rulings & Worship", "الأحكام والعبادات"), "fiqh", "worship"),
            Triple(tr("تقویم و مناسبت‌ها", "Calendar & Occasions", "التقويم والمناسبات"), "calendar", "calendar"),
            Triple(tr("ذکرشمار", "Dhikr Counter", "عداد الذكر"), "dhikr", "dhikr")
        )
        val quickAccents = listOf(
            Color.rgb(24, 111, 196), Color.rgb(24, 137, 148), Color.rgb(117, 83, 164),
            Color.rgb(178, 119, 49), Color.rgb(37, 132, 119), Color.rgb(83, 108, 165)
        )
        quickItems.chunked(3).forEachIndexed { rowIndex, rowItems ->
            val tileRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            rowItems.forEachIndexed { columnIndex, item ->
                val index = rowIndex * 3 + columnIndex
                val accent = quickAccents[index]
                val cardColor = if (isDarkTheme) Color.rgb(35, 45, 62) else Color.WHITE
                val borderColor = if (isDarkTheme) Color.rgb(65, 81, 105) else Color.rgb(226, 234, 244)
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(5), dp(10), dp(5), dp(9))
                    background = rounded(cardColor, 17, borderColor)
                    elevation = if (isDarkTheme) dp(1).toFloat() else dp(3).toFloat()
                    isClickable = true
                    isFocusable = true
                    contentDescription = item.first
                    setOnClickListener {
                        when (item.third) {
                            "quran" -> { recordUsage("quran"); showQuranPage() }
                            "stories" -> { recordUsage("stories"); showQuranicStoriesPage() }
                            "prayers" -> { recordUsage("prayers"); showPrayersPage() }
                            "worship" -> { recordUsage("worship"); showWorshipPage() }
                            "calendar" -> { recordUsage("calendar"); showCalendarPage() }
                            "dhikr" -> { recordUsage("dhikr"); showDhikrCounter() }
                            "game" -> showGamePage()
                            "settings" -> showSettingsPage()
                            "about" -> showAboutPage()
                        }
                    }
                }
                card.addView(label(item.first, 10.5f,
                    if (isDarkTheme) Color.rgb(232, 237, 245) else ink, true).apply {
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    maxLines = 2
                    setLineSpacing(dp(1).toFloat(), 1f)
                }, LinearLayout.LayoutParams(-1, dp(30)))
                tileRow.addView(card, LinearLayout.LayoutParams(0, dp(98), 1f).apply {
                    marginStart = dp(4)
                    marginEnd = dp(4)
                    bottomMargin = dp(9)
                })
            }
            page.addView(tileRow, match())
        }

        page.addView(label(tr("زادالمعاد  •  طراحی توسط سپهر جهانبخش", "Zad Al-Maad • Designed by Sepehr Jahanbakhsh", "زاد المعاد • تصميم سپهر جهانبخش") + "  •  " + tr("نسخه ", "Version ", "الإصدار ") + appVersionName(), 11f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(8))
        }, match())
        return page
    }

    /** Footer section: bottom navigation only. */
    private fun createHomeFooter(): View = createBottomNavigation("home")

    private fun createBottomNavigation(selected: String): View {
        val previousSelection = lastNavigationSelection
        lastNavigationSelection = selected
        val frame = FrameLayout(this).apply {
            setPadding(dp(10), dp(2), dp(10), dp(8))
            clipChildren = false
            clipToPadding = false
            background = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
        }
        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(5), dp(4), dp(5), dp(4))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.WHITE, Color.rgb(250, 252, 255))
            ).apply {
                cornerRadius = dp(32).toFloat()
                setStroke(dp(1), Color.rgb(225, 233, 243))
            }
            elevation = dp(7).toFloat()
        }
        val itemViews = mutableMapOf<String, View>()
        fun item(key: String, title: String, icon: String): View {
            val active = selected == key
            val view = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                contentDescription = title
                setOnClickListener {
                    when (key) {
                        "calendar" -> showCalendarPage()
                        "game" -> showGamePage()
                        "about" -> showAboutPage()
                        "settings" -> showSettingsPage()
                    }
                }
                val iconTint = if (isDarkTheme) Color.WHITE
                    else if (active) blue else Color.rgb(58, 72, 91)
                addView(navigationIcon(icon, iconTint),
                    LinearLayout.LayoutParams(dp(25), dp(25)))
                addView(label(title, 9.5f, if (active) blue else Color.rgb(75, 88, 106), active).apply {
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                    setPadding(0, dp(3), 0, 0)
                })
            }
            itemViews[key] = view
            return view
        }
        dock.addView(item("game", tr("بازی", "Games", "الألعاب"), "game"),
            LinearLayout.LayoutParams(0, dp(58), 1f))
        dock.addView(item("calendar", tr("تقویم", "Calendar", "التقويم"), "calendar"),
            LinearLayout.LayoutParams(0, dp(58), 1f))
        val homeSlot = FrameLayout(this).apply {
            isClickable = true
            isFocusable = true
            contentDescription = tr("خانه", "Home", "الرئيسية")
            setOnClickListener { showHome() }
            addView(navigationIcon("home", if (isDarkTheme) Color.WHITE else blue),
                FrameLayout.LayoutParams(dp(29), dp(29), Gravity.CENTER))
        }
        dock.addView(homeSlot, LinearLayout.LayoutParams(dp(62), dp(58)))
        dock.addView(item("about", tr("درباره ما", "About", "من نحن"), "about"),
            LinearLayout.LayoutParams(0, dp(58), 1f))
        dock.addView(item("settings", tr("تنظیمات", "Settings", "الإعدادات"), "settings"),
            LinearLayout.LayoutParams(0, dp(58), 1f))
        frame.addView(dock, FrameLayout.LayoutParams(-1, dp(66), Gravity.BOTTOM))

        val activeIcon = when (selected) {
            "game" -> "game"
            "calendar" -> "calendar"
            "about" -> "about"
            "settings" -> "settings"
            else -> "home"
        }
        val movingCircle = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(28, 123, 255), Color.rgb(0, 91, 220))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(2), Color.WHITE)
            }
            elevation = dp(10).toFloat()
            isClickable = true
            isFocusable = true
            contentDescription = when (selected) {
                "game" -> tr("بازی", "Games", "الألعاب")
                "calendar" -> tr("تقویم", "Calendar", "التقويم")
                "about" -> tr("درباره ما", "About", "من نحن")
                "settings" -> tr("تنظیمات", "Settings", "الإعدادات")
                else -> tr("خانه", "Home", "الرئيسية")
            }
            setOnClickListener {
                when (selected) {
                    "game" -> showGamePage()
                    "calendar" -> showCalendarPage()
                    "about" -> showAboutPage()
                    "settings" -> showSettingsPage()
                    else -> showHome()
                }
            }
        }
        movingCircle.addView(navigationIcon(activeIcon, Color.WHITE, selected == "home"),
            FrameLayout.LayoutParams(dp(29), dp(29), Gravity.CENTER))
        frame.addView(movingCircle, FrameLayout.LayoutParams(dp(62), dp(62), Gravity.TOP or Gravity.LEFT))

        fun targetView(key: String): View =
            if (key == "home") homeSlot else itemViews[key] ?: homeSlot

        fun alignIndicator(key: String, animate: Boolean) {
            val target = targetView(key)
            val frameLocation = IntArray(2)
            val targetLocation = IntArray(2)
            frame.getLocationOnScreen(frameLocation)
            target.getLocationOnScreen(targetLocation)
            val targetX = targetLocation[0] + target.width / 2f - frameLocation[0] - movingCircle.left - dp(31)
            val targetY = targetLocation[1] + target.height / 2f - frameLocation[1] - movingCircle.top - dp(31)
            if (animate) {
                movingCircle.animate()
                    .translationX(targetX)
                    .translationY(targetY)
                    .setDuration(360)
                    .setInterpolator(DecelerateInterpolator(1.6f))
                    .start()
            } else {
                movingCircle.translationX = targetX
                movingCircle.translationY = targetY
            }
        }
        frame.post {
            alignIndicator(previousSelection, false)
            if (previousSelection != selected) {
                alignIndicator(selected, true)
            } else {
                alignIndicator(selected, false)
            }
        }
        return frame
    }

    private fun navigationIcon(kind: String, tint: Int, filled: Boolean = false): View = object : View(this) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = if (filled) Paint.Style.FILL else Paint.Style.STROKE
            strokeWidth = 4.2f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.save()
            canvas.scale(width / 64f, height / 64f)
            when (kind) {
                "home" -> {
                    val roof = Path().apply {
                        moveTo(8f, 30f); lineTo(32f, 9f); lineTo(56f, 30f)
                        if (filled) { lineTo(49f, 36f); lineTo(32f, 21f); lineTo(15f, 36f) }
                    }
                    if (filled) {
                        roof.close()
                        canvas.drawPath(roof, paint)
                        canvas.drawRoundRect(RectF(16f, 29f, 48f, 56f), 4f, 4f, paint)
                        val door = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0, 91, 220); style = Paint.Style.FILL }
                        canvas.drawRoundRect(RectF(28f, 39f, 37f, 56f), 2f, 2f, door)
                    } else {
                        canvas.drawPath(roof, paint)
                        canvas.drawRoundRect(RectF(17f, 29f, 47f, 55f), 4f, 4f, paint)
                        canvas.drawLine(28f, 55f, 28f, 41f, paint)
                    }
                }
                "calendar" -> {
                    canvas.drawRoundRect(RectF(10f, 15f, 54f, 55f), 7f, 7f, paint)
                    canvas.drawLine(10f, 28f, 54f, 28f, paint)
                    canvas.drawLine(22f, 9f, 22f, 21f, paint)
                    canvas.drawLine(42f, 9f, 42f, 21f, paint)
                    for (y in listOf(37f, 46f)) for (x in listOf(22f, 32f, 42f)) canvas.drawCircle(x, y, 1.7f, paint)
                }
                "about" -> {
                    canvas.drawCircle(32f, 32f, 23f, paint)
                    canvas.drawCircle(32f, 20f, 2.2f, paint)
                    canvas.drawLine(32f, 29f, 32f, 44f, paint)
                }
                "settings" -> {
                    // Classic six-tooth cog: evenly spaced teeth and a clear central hub.
                    val gear = Path()
                    for (i in 0 until 6) {
                        val center = Math.PI * i / 3.0
                        val points = listOf(
                            Pair(center - 0.25, 18.5),
                            Pair(center - 0.25, 25.0),
                            Pair(center + 0.25, 25.0),
                            Pair(center + 0.25, 18.5)
                        )
                        for ((angle, radius) in points) {
                            val x = 32f + (radius * kotlin.math.cos(angle)).toFloat()
                            val y = 32f + (radius * kotlin.math.sin(angle)).toFloat()
                            if (gear.isEmpty) gear.moveTo(x, y) else gear.lineTo(x, y)
                        }
                    }
                    gear.close()
                    canvas.drawPath(gear, paint)
                    canvas.drawCircle(32f, 32f, 9.5f, paint)
                }
                "game" -> {
                    val path = Path().apply {
                        moveTo(18f, 20f); quadTo(9f, 20f, 7f, 32f); lineTo(4f, 45f)
                        quadTo(3f, 55f, 14f, 54f); lineTo(24f, 44f); lineTo(40f, 44f)
                        lineTo(50f, 54f); quadTo(61f, 55f, 60f, 45f); lineTo(57f, 32f)
                        quadTo(55f, 20f, 46f, 20f); close()
                    }
                    canvas.drawPath(path, paint)
                    canvas.drawLine(16f, 32f, 27f, 32f, paint)
                    canvas.drawLine(21.5f, 26.5f, 21.5f, 37.5f, paint)
                    canvas.drawCircle(43f, 29f, 2f, paint)
                    canvas.drawCircle(50f, 36f, 2f, paint)
                }
            }
            canvas.restore()
        }
    }

    private fun showSearchPopup() {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20),dp(20),dp(20),dp(18)); background = rounded(white,24,Color.rgb(218,230,242)) }
        panel.addView(label(tr("جست‌وجو در قرآن کریم","Search the Holy Quran","البحث في القرآن الكريم"),18f,navy,true).apply { gravity=Gravity.RIGHT },match())
        panel.addView(label(tr("جست‌وجوی واژه، عبارت یا معنی ترجمه آیات","Search words, phrases or translated meanings","ابحث عن كلمة أو عبارة أو معنى الترجمة"),10f,muted).apply { gravity=Gravity.RIGHT; setPadding(0,0,0,dp(13)) },match())
        val field=EditText(this).apply {
            hint=tr("مثلاً: صبر، رحمت، نماز...","e.g. patience, mercy, prayer...","مثلاً: الصبر، الرحمة، الصلاة...")
            textSize=14f; setTextColor(ink); setHintTextColor(muted); background=rounded(Color.rgb(245,249,253),15,Color.rgb(220,230,240))
            setPadding(dp(15),dp(12),dp(15),dp(12)); setSingleLine(true); gravity=Gravity.CENTER_VERTICAL or Gravity.RIGHT; imeOptions=EditorInfo.IME_ACTION_SEARCH
        }
        panel.addView(field,LinearLayout.LayoutParams(-1,dp(54)))
        val searchButton=label(tr("جست‌وجو","Search","بحث"),14f,white,true).apply { background=rounded(blue,14); setPadding(dp(14),dp(12),dp(14),dp(12)); isClickable=true }
        panel.addView(searchButton,LinearLayout.LayoutParams(-1,dp(48)).apply { topMargin=dp(12) })
        val dialog=AlertDialog.Builder(this).setView(panel).create()
        val runSearch={ val query=field.text.toString().trim(); if(query.isNotEmpty()){ searchQuran(query); dialog.dismiss() } }
        searchButton.setOnClickListener { runSearch() }
        field.setOnEditorActionListener { _,actionId,_ -> if(actionId==EditorInfo.IME_ACTION_SEARCH){runSearch();true}else false }
        dialog.show(); dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout((resources.displayMetrics.widthPixels*0.88f).toInt(),-2); field.requestFocus()
    }

    private fun searchQuran(query: String) {
        val key=if(language=="en") "english_rwwad" else "persian_ih"
        val encoded=java.net.URLEncoder.encode(query,"UTF-8")
        val progress=AlertDialog.Builder(this).setMessage(tr("در حال جست‌وجو در متن و ترجمه قرآن...","Searching Quran text and translation...","جارٍ البحث في نص القرآن وترجمته...")).create()
        progress.show()
        Thread {
            var connection:java.net.HttpURLConnection?=null
            try {
                val url=java.net.URL("https://quranenc.com/api/v1/search/"+key+"/"+encoded)
                connection=(url.openConnection() as java.net.HttpURLConnection).apply { connectTimeout=15000; readTimeout=25000; requestMethod="GET"; setRequestProperty("User-Agent","ZadAlMaad/0.1.46") }
                val response=org.json.JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use{it.readText()})
                val results=response.optJSONArray("result") ?: org.json.JSONArray()
                runOnUiThread {
                    if(isFinishing)return@runOnUiThread
                    progress.dismiss()
                    if(results.length()==0) AlertDialog.Builder(this).setMessage(tr("نتیجه‌ای برای این عبارت پیدا نشد.","No results were found.","لم يتم العثور على نتائج.")).setPositiveButton(tr("باشه","OK","حسناً"),null).show()
                    else {
                        val entries=ArrayList<String>(); val objects=ArrayList<org.json.JSONObject>()
                        for(i in 0 until results.length()){
                            val item=results.optJSONObject(i)?:continue; objects.add(item)
                            val sn=item.optString("sura",item.optString("sura_number","")); val an=item.optString("aya",item.optString("aya_number",""))
                            entries.add(tr("سوره","Surah","سورة")+" "+sn+" • "+tr("آیه","Ayah","آية")+" "+an+"\n"+item.optString("translation",item.optString("translation_text",""))+"\n"+item.optString("arabic_text",""))
                        }
                        AlertDialog.Builder(this).setTitle(tr("نتایج جست‌وجو","Search results","نتائج البحث")).setItems(entries.toTypedArray()){_,which->
                            val item=objects[which]
                            val title=tr("سوره","Surah","سورة")+" "+item.optString("sura",item.optString("sura_number","?"))+" • "+tr("آیه","Ayah","آية")+" "+item.optString("aya",item.optString("aya_number","?"))
                            AlertDialog.Builder(this).setTitle(title).setMessage(item.optString("arabic_text","")+"\n\n"+item.optString("translation",item.optString("translation_text",""))).setPositiveButton(tr("بستن","Close","إغلاق"),null).show()
                        }.show()
                    }
                }
            } catch(_:Exception) {
                runOnUiThread { if(!isFinishing){progress.dismiss();AlertDialog.Builder(this).setMessage(tr("جست‌وجو انجام نشد. اتصال اینترنت را بررسی و دوباره تلاش کنید.","Search failed. Check your internet connection and try again.","تعذر البحث. تحقق من اتصال الإنترنت وحاول مجدداً.")).setPositiveButton(tr("باشه","OK","حسناً"),null).show()} }
            } finally { connection?.disconnect() }
        }.start()
    }

    private data class QuranStory(val title: String, val category: String, val summary: String)

    private fun quranStories(): List<QuranStory> = listOf(
        QuranStory("آفرینش آدم و سجده فرشتگان","آفرینش","خداوند آفرینش انسان را به فرشتگان خبر داد و آنان را به سجده فرمان داد. فرشتگان اطاعت کردند، اما ابلیس از روی تکبر سرپیچی کرد. این روایت بر کرامت انسان و خطر خودبزرگ‌بینی تأکید دارد."),
        QuranStory("آدم و حوا در بهشت","آفرینش","آدم و همسرش از نزدیک شدن به درختی نهی شدند؛ وسوسه شیطان سبب لغزش آنان شد، اما با اعتراف و توبه، رحمت الهی را خواستند و خدا توبه‌شان را پذیرفت."),
        QuranStory("هابيل و قابيل","پیامبران و اقوام","دو فرزند آدم قربانی پیشکش کردند؛ قربانی یکی پذیرفته شد و دیگری از حسادت برادرش را کشت. خداوند با فرستادن کلاغ چگونگی پوشاندن پیکر را به او آموخت."),
        QuranStory("کشتی نوح","پیامبران و اقوام","نوح سال‌ها قوم خود را دعوت کرد. به فرمان خدا کشتی ساخته شد و مؤمنان و جفت‌هایی از جانوران در آن جای گرفتند. طوفان آمد و نجات در ایمان و اطاعت بود."),
        QuranStory("نوح و پسرش","پیامبران و اقوام","هنگام طوفان، نوح فرزندش را به کشتی فراخواند؛ اما او به کوه دل بست و موج میانشان جدایی افکند. داستان، مسئولیت فردی و اهمیت ایمان را نشان می‌دهد."),
        QuranStory("هود و قوم عاد","پیامبران و اقوام","هود قوم نیرومند عاد را به یکتاپرستی و کنار گذاشتن غرور دعوت کرد. آنان هشدار را نپذیرفتند و تندبادی سهمگین فرا رسید."),
        QuranStory("صالح و ناقه الهی","پیامبران و اقوام","صالح برای قوم ثمود نشانه‌ای روشن آورد: ماده‌شتر الهی. سرکشان آن را پی کردند و از فرمان پیامبر روی گرداندند؛ عاقبت عذاب فرا رسید."),
        QuranStory("ابراهیم و شکستن بت‌ها","پیامبران و اقوام","ابراهیم با اندیشه و گفت‌وگو، بی‌جان بودن بت‌ها را به قومش نشان داد و آنان را به خردورزی و پرستش خدای یگانه فراخواند."),
        QuranStory("ابراهیم در آتش","پیامبران و اقوام","مخالفان، ابراهیم را در آتش افکندند. خداوند به آتش فرمان داد برای او سرد و سلامت باشد و نقشه آنان بی‌اثر ماند."),
        QuranStory("ابراهیم و اسماعیل؛ بنای کعبه","پیامبران و اقوام","ابراهیم و اسماعیل پایه‌های خانه کعبه را بالا بردند و از پروردگار خواستند این خدمت را بپذیرد؛ نمونه‌ای از اخلاص در عبادت."),
        QuranStory("آزمون ابراهیم و اسماعیل","پیامبران و اقوام","ابراهیم مأموریتی دشوار را در رؤیا دید و با فرزندش در میان گذاشت. هر دو تسلیم فرمان خدا شدند و قربانی بزرگی جایگزین شد."),
        QuranStory("مهمانان ابراهیم","پیامبران و اقوام","فرشتگان در چهره مهمان به خانه ابراهیم آمدند. او شتابان پذیرایی کرد و آنان بشارت فرزند و خبر مأموریت خود را دادند."),
        QuranStory("لوط و قوم گناهکار","پیامبران و اقوام","لوط قوم خود را از رفتارهای زشت بازداشت، اما آنان اندرز را نپذیرفتند. سرانجام لوط و مؤمنان نجات یافتند."),
        QuranStory("یوسف؛ رؤیای یازده ستاره","پیامبران و اقوام","یوسف نوجوان خوابی دید که خورشید و ماه و یازده ستاره برایش سجده می‌کردند. یعقوب از او خواست خواب را برای برادران بازگو نکند."),
        QuranStory("یوسف و چاه","پیامبران و اقوام","برادران یوسف از حسادت او را در چاه افکندند. کاروانی او را یافت و به مصر برد؛ یعقوب با صبر نیکو به رحمت خدا امید داشت."),
        QuranStory("یوسف در خانه عزیز مصر","پیامبران و اقوام","یوسف در معرض وسوسه قرار گرفت، اما پاکدامنی را برگزید و به خدا پناه برد؛ نمونه‌ای از استواری اخلاقی در خلوت."),
        QuranStory("یوسف و زندان","پیامبران و اقوام","یوسف با وجود بی‌گناهی به زندان افتاد. خواب دو زندانی را تعبیر کرد و فرصت را برای دعوت به توحید به کار گرفت."),
        QuranStory("یوسف و خواب پادشاه","پیامبران و اقوام","یوسف خواب پادشاه مصر را به سال‌های فراوانی و خشکسالی تعبیر کرد و برنامه ذخیره محصول پیشنهاد داد؛ دانش و تدبیر مردم را نجات داد."),
        QuranStory("دیدار دوباره یوسف و خانواده","پیامبران و اقوام","یوسف برادران را بخشید و پیراهنش را برای پدر فرستاد. یعقوب بینایی خود را بازیافت و خانواده دوباره گرد هم آمدند."),
        QuranStory("موسی در گهواره","پیامبران و اقوام","مادر موسی کودک را در صندوق نهاد و به رود سپرد. صندوق به کاخ فرعون رسید و موسی دوباره به آغوش مادر بازگشت."),
        QuranStory("موسی و آتش طور","پیامبران و اقوام","موسی در راه آتشی دید و نزدیک شد؛ آنجا ندای الهی را شنید و به رسالت برگزیده شد. عصا و دست روشن نشانه‌های مأموریت او بودند."),
        QuranStory("موسی و فرعون","پیامبران و اقوام","موسی و هارون فرعون را به رهایی بنی‌اسرائیل و ایمان دعوت کردند. فرعون تکبر ورزید و نشانه‌ها را انکار کرد."),
        QuranStory("موسی و ساحران","پیامبران و اقوام","ساحران دریافتند نشانه موسی جادو نیست و ایمان آوردند. آنان تهدید فرعون را به بهای پایداری در ایمان پذیرفتند."),
        QuranStory("شکافته شدن دریا","پیامبران و اقوام","موسی قوم خود را از مصر بیرون برد. خداوند دریا را شکافت و بنی‌اسرائیل گذشتند؛ فرعون و سپاهش در آب گرفتار شدند."),
        QuranStory("موسی و خضر","پیامبران و اقوام","موسی برای آموختن دانشی ویژه همراه خضر شد. رخدادهای شگفت با توضیح خضر معنای دیگری یافت؛ درس فروتنی در آموختن."),
        QuranStory("گوساله‌پرستی بنی‌اسرائیل","پیامبران و اقوام","در غیاب موسی، گروهی فریب سامری را خوردند و گوساله‌ای ساختند. موسی بازگشت و آنان را از انحراف بازداشت."),
        QuranStory("داوود و جالوت","پیامبران و اقوام","داوود جوان با توکل و شجاعت در برابر جالوت ایستاد و پیروز شد؛ پیروزی به ایمان وابسته است، نه بزرگی سپاه."),
        QuranStory("سلیمان و مورچه","پیامبران و اقوام","مورچه‌ای سپاه سلیمان را از آسیب رسیدن به مورچگان آگاه کرد. سلیمان سخن او را شنید و شکر نعمت به جا آورد."),
        QuranStory("سلیمان و هدهد","پیامبران و اقوام","هدهد از سرزمین سبا خبر آورد که مردمانش خورشید را می‌پرستند. سلیمان نامه‌ای حکیمانه فرستاد و آنان را به توحید دعوت کرد."),
        QuranStory("ملکه سبا و تخت شگفت‌انگیز","پیامبران و اقوام","ملکه سبا با دیدن نشانه‌های حکمت سلیمان از غرور سلطنت فاصله گرفت، حقیقت را شناخت و به خدای یگانه ایمان آورد."),
        QuranStory("ایوب و صبر در بیماری","پیامبران و اقوام","ایوب با رنجی طولانی روبه‌رو شد، اما با ادب دعا کرد. خداوند رنج او را برطرف ساخت و رحمت و برکت را بازگرداند."),
        QuranStory("یونس در شکم ماهی","پیامبران و اقوام","یونس در تاریکی‌ها خدا را خواند و به خطای خود اعتراف کرد. خداوند دعایش را پذیرفت و نجاتش داد."),
        QuranStory("زکریا و دعای فرزند","پیامبران و اقوام","زکریا در سالخوردگی با امید از خداوند فرزندی پاک خواست. فرشتگان او را به یحیی بشارت دادند."),
        QuranStory("مریم و روزی محراب","بانوان و الگوها","زکریا هر بار به محراب مریم وارد می‌شد، نزد او روزی ویژه‌ای می‌یافت. مریم آن را از جانب خدا می‌دانست."),
        QuranStory("بشارت تولد عیسی","بانوان و الگوها","فرشته به مریم بشارت فرزندی پاک داد. تولد عیسی نشانه‌ای از قدرت آفرینش الهی شد."),
        QuranStory("تولد عیسی و درخت خرما","بانوان و الگوها","مریم در تنهایی به کنار درخت خرما پناه برد. به او آرامش داده شد و از خرما و آب بهره گرفت."),
        QuranStory("سخن گفتن عیسی در گهواره","بانوان و الگوها","عیسی در گهواره به فرمان خدا سخن گفت و بندگی و پیامبری خود را اعلام کرد؛ نشانه‌ای برای آشکار شدن پاکدامنی مریم."),
        QuranStory("اصحاب کهف","ایمان و پایداری","جوانانی برای حفظ ایمان به غاری پناه بردند. خداوند آنان را سالیان دراز به خوابی عمیق فرو برد و سپس بیدار کرد."),
        QuranStory("باغداران ناسپاس","ایمان و پایداری","صاحبان باغ تصمیم گرفتند محصول را دور از چشم نیازمندان برداشت کنند. آفت باغ را فراگرفت و آنان به خطای خود پی بردند."),
        QuranStory("دو صاحب باغ","ایمان و پایداری","مردی ثروتمند به باغ‌هایش مغرور شد و قیامت را بعید دانست. دوست مؤمنش او را به یاد خدا انداخت؛ سرانجام باغ‌ها نابود شد."),
        QuranStory("لقمان و سفارش‌های حکیمانه","حکمت و اخلاق","لقمان به فرزندش سفارش کرد شرک نورزد، نماز برپا دارد، به نیکی دعوت کند و شکیبا باشد؛ نقشه‌ای برای زندگی اخلاقی."),
        QuranStory("ذوالقرنین و سد یأجوج و مأجوج","ایمان و پایداری","ذوالقرنین با کمک مردم سدی استوار ساخت تا آنان را از آسیب یأجوج و مأجوج حفظ کند و موفقیت را لطف پروردگار دانست."),
        QuranStory("قارون و گنج‌هایش","پیامبران و اقوام","قارون به ثروت خود مغرور شد و آن را حاصل دانش خویش پنداشت. سرانجام خود و خانه‌اش در زمین فرو رفتند."),
        QuranStory("اصحاب فیل","نشانه‌های الهی","سپاهی برای آسیب به خانه خدا حرکت کرد، اما نقشه‌اش ناکام ماند. این سوره از حفاظت الهی و ناتوانی قدرت متکبر می‌گوید."),
        QuranStory("اصحاب سبت","پیامبران و اقوام","گروهی با حیله می‌خواستند فرمان تعطیلی ماهیگیری در شنبه را دور بزنند. داستان، ظاهر‌سازی در برابر فرمان الهی را نکوهش می‌کند."),
        QuranStory("مائده آسمانی حواریون","پیامبران و اقوام","حواریون از عیسی نشانه‌ای آسمانی خواستند. عیسی دعا کرد و درباره مسئولیت سنگین پس از دریافت نشانه هشدار داد."),
        QuranStory("مؤمن آل فرعون","ایمان و پایداری","مردی مؤمن از خاندان فرعون با استدلال قوم را اندرز داد و از موسی دفاع کرد؛ نمونه‌ای از شجاعت اخلاقی."),
        QuranStory("اصحاب اخدود","ایمان و پایداری","مؤمنانی به سبب ایمان گرفتار آزار و گودال‌های آتش شدند. پایداری آنان در برابر ظلم در قرآن یاد شده است."),
        QuranStory("اصحاب قریه و پیام‌آوران","ایمان و پایداری","مردی از دورترین نقطه شهر شتابان آمد و قومش را به پیروی از پیام‌آوران دعوت کرد؛ او پاداشی نمی‌خواست."),
        QuranStory("مردی که از کنار شهر ویران گذشت","نشانه‌های الهی","مردی از کنار شهری ویران گذشت و از زنده شدن مردگان شگفت‌زده شد. خداوند او را مدتی میراند و سپس زنده کرد."),
        QuranStory("گاو بنی‌اسرائیل","پیامبران و اقوام","در ماجرای قتلی ناشناخته، بنی‌اسرائیل مأمور شدند گاوی را ذبح کنند. پرسش‌های پیاپی کار را بر آنان دشوار کرد."),
        QuranStory("آزمون طالوت و رودخانه","ایمان و پایداری","طالوت سپاه را کنار رودخانه آزمود. گروه اندکی پایدار ماندند و پیروزی به استقامت و اعتماد وابسته شد."),
        QuranStory("اصحاب رس","پیامبران و اقوام","قرآن از اصحاب رس در شمار اقوامی یاد می‌کند که پیامبران را تکذیب کردند؛ سرگذشت منکران پیشین مایه عبرت است."),
        QuranStory("سبأ و سیل عَرِم","پیامبران و اقوام","مردم سبأ از باغ‌ها و نعمت‌ها برخوردار بودند، اما روی گرداندند. سیل عرم سرزمین آبادشان را دگرگون کرد."),
        QuranStory("دعای اصحاب کهف","ایمان و پایداری","جوانان کهف پیش از پناه بردن به غار دعا کردند که رحمت و راه درست نصیبشان شود؛ نمونه توکل در تصمیم بزرگ."),
        QuranStory("توبه سه مؤمن در ماجرای تبوک","ایمان و پایداری","سه مؤمن با صداقت به خطای خود اعتراف کردند و پس از دوره‌ای دشوار، توبه‌شان پذیرفته شد."),
        QuranStory("هجرت پیامبر و غار ثور","پیامبران و اقوام","در مسیر هجرت، پیامبر و همراهش در غار پناه گرفتند. پیامبر به همراه خود آرامش داد و یادآور شد خدا با آنان است."),
        QuranStory("صلح حدیبیه","ایمان و پایداری","مسلمانان با وجود ممانعت از زیارت خانه خدا پیمانی بستند که قرآن آن را فتحی آشکار خواند؛ گاهی حکمت فراتر از برداشت فوری است."),
QuranStory("شعیب و مردم مدین","پیامبران و اقوام","شعیب مردم مدین را به یکتاپرستی، رعایت پیمانه و وزن و پرهیز از کم‌فروشی دعوت کرد؛ اما گروهی دعوت او را نپذیرفتند."),
        QuranStory("شعیب و اصحاب ایکه","پیامبران و اقوام","قرآن از دعوت شعیب به اصحاب ایکه و هشدار او درباره کم‌فروشی و فساد یاد می‌کند و سرانجام تکذیب‌کنندگان را بیان می‌کند."),
        QuranStory("الیاس و پرستش بعل","پیامبران و اقوام","الیاس قوم خود را از پرستش بعل بازداشت و به پرستش خداوند، پروردگار خود و نیاکانشان فراخواند."),
        QuranStory("هاروت و ماروت در بابل","نشانه‌های الهی","آیه‌ای از سوره بقره از هاروت و ماروت در بابل و ماجرای آموزش آزمون‌گونه سحر یاد می‌کند و بر کفر نورزیدن هشدار می‌دهد."),
        QuranStory("بنی‌اسرائیل و درخواست دیدن خدا","پیامبران و اقوام","در قرآن از درخواست گروهی از بنی‌اسرائیل برای دیدن آشکار خدا و نیز دعای موسی و زنده‌شدن آنان پس از صاعقه یاد شده است.")
    )



    /**
     * Lightweight native Canvas scene for the Quran game.
     * All motion is local/offline and uses Android's animation clock.
     */
    private inner class AnimatedYasinScene(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var phase = 0f
        private var animator: ValueAnimator? = null

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (animator == null) {
                animator = ValueAnimator.ofFloat(0f, (Math.PI * 2.0).toFloat()).apply {
                    duration = 4200L
                    repeatCount = ValueAnimator.INFINITE
                    interpolator = LinearInterpolator()
                    addUpdateListener {
                        phase = it.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
            }
        }

        override fun onDetachedFromWindow() {
            animator?.cancel()
            animator = null
            super.onDetachedFromWindow()
        }

        private fun starPath(cx: Float, cy: Float, outer: Float, inner: Float): Path {
            val path = Path()
            for (i in 0 until 10) {
                val radius = if (i % 2 == 0) outer else inner
                val angle = (-Math.PI / 2.0 + i * Math.PI / 5.0).toFloat()
                val x = cx + kotlin.math.cos(angle) * radius
                val y = cy + kotlin.math.sin(angle) * radius
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            return path
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val sx = width / 360f
            val sy = height / 190f
            canvas.save()
            canvas.scale(sx, sy)

            paint.shader = android.graphics.LinearGradient(
                0f, 0f, 360f, 190f,
                intArrayOf(Color.rgb(197, 236, 244), Color.rgb(238, 249, 225), Color.rgb(255, 239, 196)),
                null, android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(RectF(0f, 0f, 360f, 190f), 26f, 26f, paint)
            paint.shader = null

            // Soft clouds and layered hills create a playful 2.5D landscape.
            paint.color = Color.argb(180, 255, 255, 255)
            canvas.drawCircle(58f, 35f, 15f, paint)
            canvas.drawCircle(76f, 29f, 19f, paint)
            canvas.drawCircle(95f, 37f, 14f, paint)
            canvas.drawCircle(302f, 48f, 12f, paint)
            canvas.drawCircle(317f, 42f, 17f, paint)
            canvas.drawCircle(334f, 49f, 12f, paint)

            paint.color = Color.rgb(154, 211, 177)
            canvas.drawOval(RectF(-35f, 112f, 205f, 220f), paint)
            paint.color = Color.rgb(119, 190, 159)
            canvas.drawOval(RectF(125f, 122f, 400f, 220f), paint)

            // Fantasy mosque silhouette.
            paint.color = Color.rgb(247, 249, 235)
            canvas.drawRoundRect(RectF(32f, 83f, 130f, 151f), 9f, 9f, paint)
            canvas.drawRect(46f, 64f, 55f, 111f, paint)
            canvas.drawRect(108f, 64f, 117f, 111f, paint)
            paint.color = Color.rgb(41, 151, 157)
            canvas.drawOval(RectF(54f, 48f, 109f, 103f), paint)
            paint.color = Color.rgb(255, 205, 91)
            canvas.drawCircle(81.5f, 44f, 4f, paint)
            paint.color = Color.rgb(9, 69, 105)
            canvas.drawRoundRect(RectF(70f, 111f, 93f, 151f), 12f, 12f, paint)

            // Floating stars gently pulse and drift.
            val pulse = 0.82f + 0.18f * kotlin.math.sin(phase * 2f)
            paint.color = Color.rgb(255, 190, 65)
            canvas.save()
            canvas.rotate(phase * 18f, 178f, 39f)
            canvas.scale(pulse, pulse, 178f, 39f)
            canvas.drawPath(starPath(178f, 39f, 13f, 5.5f), paint)
            canvas.restore()
            canvas.save()
            canvas.rotate(-phase * 13f, 218f, 72f)
            canvas.drawPath(starPath(218f, 72f, 8f, 3.5f), paint)
            canvas.restore()

            // Cartoon child hero: rounded clothes, friendly face and a waving arm.
            val bob = kotlin.math.sin(phase) * 3.2f
            canvas.save()
            canvas.translate(0f, bob)
            paint.color = Color.rgb(255, 211, 174)
            canvas.drawCircle(267f, 88f, 24f, paint)
            paint.color = Color.rgb(27, 65, 78)
            canvas.drawOval(RectF(244f, 60f, 290f, 83f), paint)
            paint.color = Color.rgb(23, 145, 143)
            canvas.drawRoundRect(RectF(238f, 111f, 296f, 174f), 18f, 18f, paint)
            paint.color = Color.rgb(246, 238, 213)
            canvas.drawRoundRect(RectF(255f, 112f, 279f, 173f), 8f, 8f, paint)
            paint.color = Color.rgb(255, 211, 174)
            paint.strokeWidth = 9f
            paint.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(243f, 124f, 226f, 101f + kotlin.math.sin(phase * 1.7f) * 8f, paint)
            canvas.drawLine(291f, 124f, 307f, 144f, paint)
            paint.color = Color.rgb(38, 58, 80)
            canvas.drawRoundRect(RectF(247f, 169f, 263f, 184f), 6f, 6f, paint)
            canvas.drawRoundRect(RectF(275f, 169f, 291f, 184f), 6f, 6f, paint)
            paint.color = Color.rgb(73, 48, 38)
            canvas.drawCircle(259f, 89f, 2.2f, paint)
            canvas.drawCircle(275f, 89f, 2.2f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.color = Color.rgb(176, 91, 75)
            val smile = Path().apply { moveTo(260f, 99f); quadTo(267f, 106f, 275f, 99f) }
            canvas.drawPath(smile, paint)
            paint.style = Paint.Style.FILL
            canvas.restore()

            paint.color = Color.rgb(255, 255, 255)
            canvas.drawCircle(201f, 117f, 3f, paint)
            canvas.drawCircle(219f, 28f, 2f, paint)
            canvas.restore()
        }
    }

    private fun showPuzzleStarReward(onContinue: () -> Unit) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(18), dp(20), dp(16))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(255, 252, 237), Color.rgb(231, 247, 255))).apply {
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.rgb(237, 205, 125))
            }
        }
        val scene = AnimatedYasinScene(this)
        panel.addView(scene, LinearLayout.LayoutParams(-1, dp(112)))
        val star = TextView(this).apply {
            text = "⭐"
            textSize = 48f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(245, 174, 43))
        }
        panel.addView(star, LinearLayout.LayoutParams(-1, dp(66)))
        val title = label(tr("آفرین قهرمان! یک ستاره گرفتی", "Amazing! You earned a star!", "أحسنت يا بطل! حصلت على نجمة"), 18f, navy, true)
        title.gravity = Gravity.CENTER
        title.textAlignment = View.TEXT_ALIGNMENT_CENTER
        panel.addView(title, match())
        val subtitle = label(tr("۱۰ امتیاز به گنجینه‌ات اضافه شد.", "10 points added to your treasure.", "أضيفت ١٠ نقاط إلى رصيدك."), 12f, Color.rgb(48, 125, 105))
        subtitle.gravity = Gravity.CENTER
        subtitle.setPadding(0, dp(7), 0, dp(2))
        panel.addView(subtitle, match())

        val dialog = AlertDialog.Builder(this)
            .setView(panel)
            .setCancelable(false)
            .setPositiveButton(tr("ادامه ماجراجویی", "Continue adventure", "تابع المغامرة")) { _, _ -> onContinue() }
            .create()
        dialog.setOnShowListener {
            star.scaleX = 0.25f
            star.scaleY = 0.25f
            star.alpha = 0.2f
            star.animate().scaleX(1.2f).scaleY(1.2f).alpha(1f).rotationBy(360f)
                .setDuration(650L).withEndAction {
                    star.animate().scaleX(1f).scaleY(1f).setDuration(220L).start()
                }.start()
        }
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
    }

    // Quran metadata may contain Arabic vowel marks. Keep the sacred verse text untouched,
    // but render surah titles in a clean, readable form in the game level list.
    private fun cleanSurahDisplayName(value: String): String =
        value.replace(Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]"), "")
            .replace("ـ", "")
            .replace(Regex("\\s+"), " ")
            .trim()

    // Small native 2D artwork replaces platform-dependent emoji glyphs in the game UI.
    private inner class PuzzleArtworkView(
        context: android.content.Context,
        private val starOnly: Boolean = false
    ) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        init { setLayerType(View.LAYER_TYPE_SOFTWARE, null) }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (width == 0 || height == 0) return
            canvas.save()
            canvas.scale(width / 100f, height / 100f)
            if (starOnly) {
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(55, 255, 213, 111)
                canvas.drawCircle(50f, 50f, 39f, paint)
                val star = Path().apply {
                    for (i in 0 until 10) {
                        val angle = Math.toRadians(-90.0 + i * 36.0)
                        val radius = if (i % 2 == 0) 34f else 15f
                        val x = 50f + kotlin.math.cos(angle).toFloat() * radius
                        val y = 50f + kotlin.math.sin(angle).toFloat() * radius
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                paint.shader = android.graphics.LinearGradient(22f, 18f, 76f, 82f,
                    Color.rgb(255, 226, 133), Color.rgb(218, 143, 38), android.graphics.Shader.TileMode.CLAMP)
                paint.setShadowLayer(5f, 0f, 4f, Color.argb(100, 112, 69, 14))
                canvas.drawPath(star, paint)
                paint.clearShadowLayer(); paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f
                paint.color = Color.rgb(255, 248, 215)
                canvas.drawPath(star, paint)
            } else {
                fun tile(cx: Float, cy: Float, rotation: Float, top: Int, bottom: Int) {
                    canvas.save()
                    canvas.rotate(rotation, cx, cy)
                    val rect = RectF(cx - 23f, cy - 23f, cx + 23f, cy + 23f)
                    paint.style = Paint.Style.FILL
                    paint.shader = android.graphics.LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
                        top, bottom, android.graphics.Shader.TileMode.CLAMP)
                    paint.setShadowLayer(5f, 0f, 4f, Color.argb(95, 3, 28, 65))
                    canvas.drawRoundRect(rect, 10f, 10f, paint)
                    paint.clearShadowLayer(); paint.shader = null
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2f
                    paint.color = Color.argb(220, 255, 255, 255)
                    canvas.drawRoundRect(rect, 10f, 10f, paint)
                    paint.style = Paint.Style.FILL
                    paint.color = Color.argb(105, 255, 255, 255)
                    canvas.drawRoundRect(RectF(rect.left + 5f, rect.top + 5f, rect.right - 5f, rect.top + 10f),
                        3f, 3f, paint)
                    canvas.restore()
                }
                tile(35f, 56f, -13f, Color.rgb(75, 196, 221), Color.rgb(17, 112, 180))
                tile(65f, 47f, 12f, Color.rgb(255, 203, 91), Color.rgb(239, 132, 61))
                tile(50f, 28f, 3f, Color.rgb(125, 218, 174), Color.rgb(30, 151, 124))
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                canvas.drawCircle(50f, 28f, 4f, paint)
                canvas.drawCircle(35f, 56f, 4f, paint)
                canvas.drawCircle(65f, 47f, 4f, paint)
                paint.color = Color.rgb(255, 236, 174)
                canvas.drawCircle(82f, 17f, 3f, paint)
                canvas.drawCircle(15f, 27f, 2f, paint)
            }
            canvas.restore()
        }
    }

    private fun showGamePage() {
        currentSubPage = "game"
        showingQuickAccessPage = true
        val pageBg = if (isDarkTheme) Color.rgb(17, 27, 42) else Color.rgb(248, 250, 253)
        val cardBg = if (isDarkTheme) Color.rgb(27, 41, 59) else Color.WHITE
        val primaryInk = if (isDarkTheme) Color.rgb(237, 242, 249) else ink
        val secondaryInk = if (isDarkTheme) Color.rgb(174, 188, 205) else muted
        val outline = if (isDarkTheme) Color.rgb(58, 76, 98) else Color.rgb(226, 233, 241)
        window.statusBarColor = pageBg
        window.navigationBarColor = if (isDarkTheme) pageBg else Color.WHITE
        window.decorView.systemUiVisibility = if (isDarkTheme) 0 else
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pageBg)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(18), dp(18), dp(18), dp(22))
        }
        content.addView(label(tr("بازی‌های زادالمعاد", "Zad Al-Maad Games", "ألعاب زاد المعاد"), 20f, primaryInk, true).apply {
            gravity = Gravity.RIGHT
        }, LinearLayout.LayoutParams(-1, -2))
        content.addView(label(
            tr("فضایی تازه برای یادگیری و سرگرمی؛ در حال آماده‌سازی", "A new space for learning and discovery is being prepared", "مساحة جديدة للتعلّم والمتعة قيد التجهيز"),
            10.5f, secondaryInk
        ).apply { gravity = Gravity.RIGHT }, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(5); bottomMargin = dp(16)
        })

        val transcriptCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(pale, 22, Color.rgb(191,215,240))
            setPadding(dp(10), dp(9), dp(10), dp(9))
            elevation = dp(4).toFloat()
        }
        val transcriptHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(4), 0, dp(4), dp(6))
        }
        transcriptHeader.addView(label(tr("گفت‌وگوی شما با کیهان", "Your conversation with Kihaan", "محادثتك مع كيهان"), 10f, navyBlue, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        transcriptHeader.addView(label(tr("پاسخ‌های هوشمند", "AI responses", "إجابات ذكية"), 9f, Color.rgb(102,128,157)))
        transcriptCard.addView(transcriptHeader, match())

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
            setPadding(dp(2), dp(2), dp(2), dp(5))
            background = rounded(Color.rgb(232,241,251), 15, Color.rgb(219,231,245))
        }
        val messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(5), dp(7), dp(5), dp(9))
        }
        scroll.addView(messages, android.view.ViewGroup.LayoutParams(-1, -2))
        transcriptCard.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(transcriptCard, LinearLayout.LayoutParams(-1, 0, 1f))

        fun persistHistory() {
            val array = org.json.JSONArray()
            history.takeLast(60).forEach { (text, user) ->
                array.put(JSONObject().put("text", text).put("user", user))
            }
            prefs.edit().putString("messages", array.toString()).apply()
        }

        fun addMessage(message: String, fromUser: Boolean, save: Boolean = true): View {
            val block = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = if (fromUser) Gravity.START else Gravity.END
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(0, dp(5), 0, dp(5))
            }
            val sender = label(if (fromUser) tr("شما", "You", "أنت") else "✦  کیهان", 9f,
                if (fromUser) Color.rgb(79,111,148) else Color.rgb(20,91,157), true).apply {
                setPadding(dp(5), 0, dp(5), dp(4))
            }
            block.addView(sender)
            val bubble = TextView(this).apply {
                text = message
                textSize = 13f
                setTextColor(if (fromUser) Color.WHITE else textInk)
                typeface = bodyTypeface
                gravity = if (language == "en") Gravity.LEFT else Gravity.RIGHT
                textDirection = if (language == "en") View.TEXT_DIRECTION_LTR else View.TEXT_DIRECTION_RTL
                setLineSpacing(dp(5).toFloat(), 1.08f)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    if (fromUser) intArrayOf(Color.rgb(11,83,159), Color.rgb(22,126,198))
                    else intArrayOf(Color.WHITE, Color.rgb(247,251,255))).apply {
                    cornerRadii = if (fromUser)
                        floatArrayOf(dp(18).toFloat(),dp(18).toFloat(),dp(5).toFloat(),dp(5).toFloat(),dp(18).toFloat(),dp(18).toFloat(),dp(18).toFloat(),dp(18).toFloat())
                    else
                        floatArrayOf(dp(5).toFloat(),dp(5).toFloat(),dp(18).toFloat(),dp(18).toFloat(),dp(18).toFloat(),dp(18).toFloat(),dp(18).toFloat(),dp(18).toFloat())
                    setStroke(dp(1), if (fromUser) Color.rgb(55,139,204) else Color.rgb(220,231,243))
                }
                elevation = dp(2).toFloat()
                setOnLongClickListener {
                    val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Kihaan", message))
                    Toast.makeText(this@MainActivity, tr("متن کپی شد", "Copied", "تم النسخ"), Toast.LENGTH_SHORT).show()
                    true
                }
            }
            block.addView(bubble, LinearLayout.LayoutParams(-2, -2).apply { width = (resources.displayMetrics.widthPixels * 0.79f).toInt() })
            messages.addView(block, match())
            if (save) {
                history.add(message to fromUser)
                persistHistory()
            }
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
            return block
        }

        fun showWelcome() {
            val welcome = tr(
                "سلام! من کیهان هستم؛ همراه هوشمند شما در فهم قرآن کریم و معارف اسلامی.\n\nمی‌توانید دربارهٔ آیات، ترجمه و تفسیر، پیامبران، تاریخ اسلام، دعاها و احکام شرعی بپرسید.\n\nپاسخ‌ها را با دقت و با پرهیز از نقل آیه یا حدیث نامعتبر ارائه می‌کنم.",
                "Peace be upon you! I am Kihaan, your companion for the Quran and Islamic knowledge. Ask about verses, translation, tafsir, prophets, Islamic history, supplications and religious rulings. I aim to distinguish established sources from uncertainty.",
                "السلام عليكم! أنا كيهان، رفيقك لفهم القرآن والمعارف الإسلامية. اسأل عن الآيات والترجمة والتفسير والأنبياء والتاريخ الإسلامي والأدعية والأحكام الشرعية."
            )
            addMessage(welcome, false)
        }

        fun rebuildTranscript() {
            messages.removeAllViews()
            if (history.isEmpty()) showWelcome()
            else history.forEach { (text, user) -> addMessage(text, user, false) }
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(8), dp(6), dp(7), dp(6))
            background = rounded(Color.WHITE, 20, Color.rgb(179,205,232))
            elevation = dp(6).toFloat()
        }
        val input = EditText(this).apply {
            hint = tr("سؤال دینی یا قرآنی خود را بنویسید…", "Ask a Quranic or Islamic question…", "اكتب سؤالك القرآني أو الإسلامي…")
            textSize = 12.5f
            setTextColor(textInk)
            setHintTextColor(Color.rgb(133,151,174))
            typeface = bodyTypeface
            gravity = Gravity.CENTER_VERTICAL or if (language == "en") Gravity.LEFT else Gravity.RIGHT
            textDirection = if (language == "en") View.TEXT_DIRECTION_LTR else View.TEXT_DIRECTION_RTL
            maxLines = 4
            minLines = 1
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(9), dp(8), dp(9), dp(8))
            background = null
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        newChat.setOnClickListener {
            val topics = arrayOf(
                tr("گفت‌وگوی آزاد", "Open conversation", "محادثة مفتوحة"),
                tr("تفسیر آیه", "Explain a verse", "تفسير آية"),
                tr("داستان پیامبران", "Prophets' stories", "قصص الأنبياء"),
                tr("احکام نماز", "Prayer rulings", "أحكام الصلاة"),
                tr("فضیلت دعا", "Virtue of dua", "فضل الدعاء")
            )
            val starters = arrayOf(
                "",
                tr("لطفاً این آیه را تفسیر کن: ", "Please explain this verse: ", "يرجى تفسير هذه الآية: "),
                tr("دربارهٔ داستان پیامبران توضیح بده: ", "Tell me about the prophets: ", "حدثني عن قصص الأنبياء: "),
                tr("دربارهٔ احکام نماز راهنمایی کن: ", "Explain the rulings of prayer: ", "اشرح أحكام الصلاة: "),
                tr("دربارهٔ فضیلت و آداب دعا توضیح بده: ", "Explain the virtues and etiquette of dua: ", "اشرح فضل الدعاء وآدابه: ")
            )
            AlertDialog.Builder(this)
                .setTitle(tr("موضوع گفت‌وگوی تازه", "Choose a new chat topic", "اختر موضوع محادثة جديدة"))
                .setItems(topics) { _, which ->
                    history.clear()
                    persistHistory()
                    rebuildTranscript()
                    input.setText(starters[which])
                    input.setSelection(input.text.length)
                    input.requestFocus()
                }
                .setNegativeButton(tr("انصراف", "Cancel", "إلغاء"), null)
                .show()
        }

        val send = label("➤", 19f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(8,83,163), Color.rgb(22,139,210))).apply { cornerRadius = dp(15).toFloat() }
            elevation = dp(3).toFloat()
            isClickable = true
            isFocusable = true
        }
        composer.addView(send, LinearLayout.LayoutParams(dp(46), dp(44)))
        root.addView(composer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        root.addView(label(tr("کیهان فقط در حوزهٔ دین، قرآن و معارف اسلامی پاسخ می‌دهد.", "Kihaan is focused exclusively on religion, the Quran and Islamic knowledge.", "يجيب كيهان حصراً في الدين والقرآن والمعارف الإسلامية."), 8.5f, softText).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, 0)
        }, match())

        var waiting = false
        fun sendMessage() {
            val question = input.text.toString().trim()
            if (question.isBlank() || waiting) return
            input.setText("")
            addMessage(question, true)
            waiting = true
            send.isEnabled = false
            send.alpha = 0.55f
            val typing = addMessage(tr("کیهان در حال بررسی پرسش شماست…", "Kihaan is thinking…", "كيهان يراجع سؤالك…"), false, false)

            Thread {
                var answer = ""
                try {
                    val endpoint = "https://kihaan-zadalmaad.zadalmaad-api.workers.dev/chat"
                    if (endpoint.isBlank()) {
                        throw IllegalStateException("KIHAAN_BACKEND_NOT_CONFIGURED")
                    }
                    val payload = JSONObject().put("messages", org.json.JSONArray().apply {
                        history.takeLast(18).forEach { (content, user) ->
                            put(JSONObject().put("role", if (user) "user" else "assistant").put("content", content))
                        }
                    })
                    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 15000
                        readTimeout = 60000
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        setRequestProperty("Accept", "application/json")
                    }
                    try {
                        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                        val code = connection.responseCode
                        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                        val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                        val json = JSONObject(raw)
                        if (code !in 200..299) {
                            answer = json.optString("error").ifBlank { tr("سرویس کیهان موقتاً در دسترس نیست. کمی بعد دوباره تلاش کنید.", "Kihaan is temporarily unavailable. Please try again.", "خدمة كيهان غير متاحة مؤقتاً. حاول لاحقاً.") }
                        } else {
                            answer = json.optString("reply", "")
                            if (answer.isBlank()) answer = tr("پاسخی دریافت نشد. لطفاً دوباره تلاش کنید.", "No answer was received. Please try again.", "لم يصل رد. حاول مرة أخرى.")
                        }
                    } finally { connection.disconnect() }
                } catch (e: Exception) {
                    answer = if (e.message == "KIHAAN_BACKEND_NOT_CONFIGURED")
                        tr("اتصال امن هوش مصنوعی هنوز راه‌اندازی نشده است. پس از استقرار سرور کیهان، این بخش فعال می‌شود.", "Secure AI connection is not configured yet. It will be available after the Kihaan server is deployed.", "لم يتم إعداد اتصال الذكاء الاصطناعي الآمن بعد.")
                    else {
                        val detail = e.javaClass.simpleName + (e.message?.takeIf { it.isNotBlank() }?.let { ": " + it.take(120) } ?: "")
                        tr("خطای ارتباط با کیهان: " + detail, "Kihaan connection error: " + detail, "خطأ الاتصال بكيهان: " + detail)
                    }
                }
                answer = sanitizePersianAssistantAnswer(answer)
                runOnUiThread {
                    messages.removeView(typing)
                    if (answer.isNotBlank()) addMessage(answer, false)
                    waiting = false
                    send.isEnabled = true
                    send.alpha = 1f
                }
            }.start()
        }
        send.setOnClickListener { sendMessage() }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) { sendMessage(); true } else false
        }
        prompts.forEachIndexed { index, _ ->
            (suggestions.getChildAt(index) as? View)?.setOnClickListener {
                input.setText(when(index) {
                    0 -> tr("لطفاً یک آیه از سوره حمد را تفسیر کن.", "Please explain a verse from Al-Fatiha.", "فسّر لي آية من سورة الفاتحة.")
                    1 -> tr("یکی از داستان‌های قرآنی پیامبران را توضیح بده.", "Tell me a Quranic story about a prophet.", "اشرح لي قصة نبي من القرآن.")
                    2 -> tr("شرایط و احکام صحیح بودن نماز چیست؟", "What are the conditions for a valid prayer?", "ما شروط صحة الصلاة؟")
                    else -> tr("درباره جایگاه دعا در قرآن توضیح بده.", "Explain the place of supplication in the Quran.", "اشرح مكانة الدعاء في القرآن.")
                })
                input.setSelection(input.text.length)
                input.requestFocus()
            }
        }

        if (history.isEmpty()) showWelcome() else rebuildTranscript()
        setContentView(root)
    }

    private fun sanitizePersianAssistantAnswer(raw: String): String {
        var clean = raw.trim()
        clean = clean.replace(Regex("""(?is)^.*?(?:پاسخ نهایی|متن پاسخ نهایی)\s*[:：]\s*"""), "")
        val questionMarker = clean.lastIndexOf("پرسش واقعی کاربر:")
        if (questionMarker >= 0) clean = clean.substring(questionMarker + "پرسش واقعی کاربر:".length).trim()
        clean = clean.replace(Regex("""(?is)\u0060{3}(?:[a-zA-Z]+)?"""), "")
        clean = clean.replace(Regex("""<[^>]*>"""), " ")
        clean = clean.replace(Regex("""(?im)^\s*(?:دستور داخلی|system prompt|دستور سیستم|طبق دستورهای? بالا|به عنوان یک مدل زبانی|به‌عنوان هوش مصنوعی)[^\n]*"""), "")
        clean = clean.replace(Regex("""[ \t]{2,}"""), " ")
        return clean.replace(Regex("""\n{3,}"""), "\n\n").trim()
    }
    private fun releaseNotesFor(version: String): String = when (version) {
        "0.2.54" -> tr(
            "• جایگزینی آیکون تغییر حالت شب و روز در سربرگ صفحه اصلی با زنگوله اطلاعیه‌ها و شمارنده اطلاعیه‌های خوانده‌نشده\n• افزودن صفحه فید اطلاعیه‌ها با مرتب‌سازی از جدیدترین به قدیمی‌ترین و ثبت وضعیت خوانده‌شدن",
            "• Replaced the home header theme toggle with an announcements bell and unread counter\n• Added a newest-first announcement feed with read tracking",
            "• استبدال زر الوضع الليلي في الصفحة الرئيسية بجرس الإعلانات وعدّاد غير المقروء\n• إضافة موجز للإعلانات مرتباً من الأحدث إلى الأقدم مع تتبع المقروء"
        )

        "0.2.51" -> tr(
            "• استفاده از وزیرمتن ضخیم برای اعداد داخل قاب روز و نشان عددی اعلان\\n• استفاده از وزیرمتن متوسط برای تمام متن‌های فارسی اعلان تقویم و یادآور\\n• حفظ طراحی کارت آبی و نمایش تاریخ شمسی و قمری بدون تاریخ میلادی",
            "• Applied Vazirmatn Bold to the day number in the frame and notification day badge\\n• Applied Vazirmatn Medium to all Persian calendar and reminder notification text\\n• Retained the blue card design and Solar Hijri/lunar dates without Gregorian date",
            "• استخدام خط وزيرمتن العريض لأرقام اليوم داخل الإطار وشارة الإشعار\\n• استخدام خط وزيرمتن المتوسط لجميع النصوص الفارسية في إشعارات التقويم والتذكير\\n• الحفاظ على البطاقة الزرقاء وعرض التاريخين الشمسي والهجري دون الميلادي"
        )
        "0.2.50" -> tr(
            "• بازطراحی اعلان تقویم و یادآور با کارت آبی گوشه‌گرد و نوشته‌های سفید به سبک بادصبا\n• قاب سفید ظریف برای نشان روز و حفظ نمایش تاریخ شمسی و قمری؛ بدون تاریخ میلادی\n• یکسان‌سازی ظاهر اعلان کوچک و بازشده و حفظ فونت وزیرمتن",
            "• Redesigned calendar and reminder notifications with a rounded blue card and white text inspired by BadeSaba\n• Added a subtle white day frame while keeping Solar Hijri and lunar dates only; no Gregorian date\n• Unified compact and expanded layouts and retained Vazirmatn",
            "• إعادة تصميم إشعارات التقويم والتذكير ببطاقة زرقاء مستديرة ونص أبيض مستوحى من بادصبا\n• إضافة إطار أبيض رقيق لرقم اليوم مع إبقاء التاريخين الهجري الشمسي والقمري فقط دون الميلادي\n• توحيد مظهر الإشعارين المصغر والموسع مع الحفاظ على خط وزيرمتن"
        )
        "0.2.49" -> tr(
            "• تبدیل نشان روز سمت راست اعلان به یک دایره آبی یکپارچه با عدد سفید و حذف حلقه/دایره داخلی\n• انتقال متن اعلان به کارت سفید با گوشه‌های گرد و حذف نشان عددی تکراری از داخل کارت\n• استفاده از فونت وزیرمتن در متن اعلان‌ها و کاهش اندازه نوشته برای نمایش متناسب‌تر",
            "• Replaced the right-side day marker with a single solid blue circle and white day number\n• Added a softly rounded white text card and removed the duplicate day badge from inside it\n• Applied Vazirmatn to notification text and reduced its size for a better fit",
            "• استبدال علامة اليوم اليمنى بدائرة زرقاء موحدة ورقم أبيض مع إزالة الدائرة الداخلية\n• وضع نص الإشعار داخل بطاقة بيضاء بزوايا مستديرة وحذف شارة الرقم المكررة من داخلها\n• استخدام خط وزيرمتن لنص الإشعارات مع تقليل الحجم لعرض أنسب"
        )
        "0.2.48" -> tr(
            "• افزودن کانال مستقل اعلان تقویم روزانه و کانال جداگانه یادآورهای شخصی\n• طراحی اختصاصی اعلان کوچک و بزرگ با امکان انتخاب فونت، اندازه نوشته، رنگ متن و پس‌زمینه برای هر کانال\n• نمایش یادآور ثبت‌شده در تقویم در روز مربوط؛ حفظ نشان دایره‌ای روز",
            "• Added independent channels for the daily calendar and personal reminders\n• Added dedicated compact and expanded notification layouts, with separate font, text size, text color and background settings for each channel\n• Personal calendar reminders are delivered on their selected date; the day badge is preserved",
            "• إضافة قناتين مستقلتين لإشعار التقويم اليومي والتذكيرات الشخصية\n• تصميم مخصص للإشعار المصغر والموسع مع إعدادات مستقلة للخط والحجم ولون النص والخلفية لكل قناة\n• عرض التذكير الشخصي في التاريخ المحدد مع الحفاظ على شارة اليوم الدائرية"
        )
        "0.2.33" -> tr(
            "• بازطراحی صفحه بازی با تصویرسازی آرام و اختصاصی از کارگر، کلاه ایمنی، چکش، بیل، آجر و ماسه؛ هماهنگ با فضای متین زادالمعاد\n• افزودن شمارش معکوس ۱۵ روزه تا افتتاح صفحه بازی؛ زمان شروع برای همه کاربران بر اساس زمان ساخت نسخه و بدون وابستگی به اولین اجرای شخصی\n• حفظ نوار پیمایش و پشتیبانی از حالت روشن، تاریک و سه زبان برنامه",
            "• Redesigned the Games page with a restrained construction illustration featuring a worker, hard hat, hammer, shovel, bricks and sand\n• Added a 15-day opening countdown anchored to this release build, shared by all users rather than each user's first launch\n• Preserved navigation and support for light, dark and all three app languages",
            "• إعادة تصميم صفحة الألعاب برسوم هادئة لعامل وخوذة ومطرقة ومجرفة وطوب ورمال، بما ينسجم مع هوية زاد المعاد\n• إضافة عدّ تنازلي لمدة ١٥ يوماً حتى افتتاح الصفحة، يبدأ وفق وقت إنشاء هذا الإصدار لجميع المستخدمين\n• الحفاظ على شريط التنقل ودعم الوضعين الفاتح والداكن واللغات الثلاث"
        )
        "0.2.18" -> tr(
            "• تکمیل صفحه بازی قرآنی کودکانه و جایگزینی پیام «صفحه در حال تکمیل» با باغ تعاملی محمد یاسین\n• فعال‌سازی مسیر کامل جزء ۳۰ شامل ۳۷ سوره از نبأ تا ناس، نمایش پیشرفت، ستاره‌ها و امتیازها\n• افزودن راهنمای بازی و ذخیره آفلاین پیشرفت؛ حفظ امکان بازبینی سوره‌های تکمیل‌شده",
            "• Completed the children's Quran game hub, replacing the under-development message with Mohammad Yasin's interactive garden\n• Enabled the full Juz 30 journey across 37 surahs, with progress, stars and points\n• Added gameplay instructions and offline progress saving; completed surahs can be replayed",
            "• إكمال صفحة لعبة القرآن للأطفال واستبدال رسالة قيد التطوير بحديقة محمد ياسين التفاعلية\n• تفعيل رحلة الجزء الثلاثين كاملة عبر ٣٧ سورة مع عرض التقدم والنجوم والنقاط\n• إضافة إرشادات اللعب وحفظ التقدم دون إنترنت مع إمكانية إعادة السور المكتملة"
        )

        "0.2.16" -> tr(
            "• حذف کامل صفحه و موتور بازی Godot از برنامه؛ با لمس آیکون بازی پیام «صفحه در حال تکمیل» نمایش داده می‌شود.",
            "• Removed the Godot game screen and engine from the app; tapping the Games icon now shows “This page is under development.”",
            "• إزالة صفحة ومحرك لعبة Godot من التطبيق؛ عند لمس أيقونة الألعاب تظهر رسالة «الصفحة قيد الإعداد»."
        )
        "0.2.15" -> tr(
            """• بازطراحی حرفه‌ای بازی Godot با کارت‌های برجسته، نقشه مسیر سوره‌ها، نمایش پیشرفت و انیمیشن‌های سبک و کودک‌پسند
• استفاده از تصویر باکیفیت محمد یاسین و فونت عربی Amiri در محیط بازی
• بهبود پازل واژه‌ها با محل پاسخ، بازگردانی واژه و بررسی نهایی ترتیب؛ حفظ امتیاز ستاره‌ای و پیشرفت مرحله‌ها
• نمایش بازی به‌صورت تمام‌صفحه و لبه‌به‌لبه در موبایل، بدون نوارهای سیاه بالا و پایین""",
            """• Redesigned the Godot game with premium cards, a surah journey map, progress display and lightweight child-friendly motion
• Added the high-resolution Mohammad Yasin artwork and Amiri Arabic font
• Improved the word puzzle with an answer area, undo and explicit answer checking while preserving stars and stage progress
• Made gameplay immersive edge-to-edge on phones, without black bars at the top or bottom""",
            """• إعادة تصميم لعبة Godot ببطاقات احترافية ومسار للسور وعرض التقدم وحركة مناسبة للأطفال
• استخدام صورة عالية الدقة لمحمد ياسين وخط Amiri العربي
• تحسين أحجية الكلمات بمنطقة للإجابة والتراجع والتحقق من الترتيب مع الحفاظ على النجوم والتقدم
• تشغيل اللعبة بملء الشاشة من الحافة إلى الحافة دون أشرطة سوداء أعلى وأسفل"""
        )
        "0.2.14" -> tr(
            "• بازطراحی کامل بازی Godot به باغ کارتونی محمد یاسین با نور، گل و پروانه؛ جایگزینی صفحه آغازین Godot با تصویر بازی\n• افزودن فصل اول حفظ جزء ۳۰ قرآن کریم و قفل نگه‌داشتن فصل‌های بعدی برای نسخه‌های آینده\n• باز شدن مرحله‌های آیه به ترتیب در هر سوره، نمایش متن عربی، پخش تلاوت و پازل چیدن واژه‌ها با ذخیره پیشرفت و ستاره‌ها\n• حفظ ساختار و عملکرد سایر صفحه‌های زادالمعاد",
            "• Rebuilt the Godot game as Mohammad Yasin's cartoon Quran garden with light, flowers and butterflies; replaced the Godot startup splash with game artwork\n• Added Juz 30 memorization as the first chapter; future chapters remain locked\n• Added sequential ayah stages for each surah, Arabic text, verse recitation, word-order puzzles, and saved progress and stars\n• Preserved the structure and behavior of the other ZadAlMaad screens",
            "• إعادة تصميم لعبة Godot كحديقة قرآنية كرتونية لمحمد ياسين مع النور والزهور والفراشات واستبدال شاشة بدء Godot برسمة اللعبة\n• إضافة حفظ الجزء الثلاثين كالفصل الأول مع إبقاء الفصول التالية مقفلة للإصدارات القادمة\n• إضافة مراحل الآيات بالتسلسل لكل سورة مع النص العربي والتلاوة وأحجية ترتيب الكلمات وحفظ التقدم والنجوم\n• الحفاظ على بنية ووظائف بقية صفحات زاد المعاد"
        )
        "0.2.3" -> tr(
            "• کوچک‌تر و یکسان‌سازی کادر گزینهٔ فعال در نوار پایین و حذف هالهٔ تیره اطراف آن\\n• افزودن مناسبت‌های منتخب تقویم رسمی سال ۱۴۰۵ با تفکیک تعطیلی رسمی و مناسبت عادی؛ نمایش نشان در روزهای دارای رویداد و فهرست ماهانه با امکان انتخاب روز\\n• حذف محاسبهٔ حدسی مناسبت‌های قمری؛ در سال‌های فاقد دادهٔ رسمی، رویداد ساختگی نمایش داده نمی‌شود",
            "• Refined the selected bottom-navigation state and removed the dark halo\\n• Added official 1405 Solar Hijri occasions, distinguishing public holidays from other occasions, with day markers and a selectable monthly list\\n• Removed estimated recurring lunar events; unsupported years do not display invented dates",
            "• تحسين حالة التحديد في شريط التنقل وإزالة الهالة الداكنة\\n• إضافة مناسبات ١٤٠٥ الرسمية مع تمييز العطلات الرسمية وعرض قائمة شهرية قابلة للاختيار\\n• إزالة المناسبات القمرية التقديرية وعدم عرض تواريخ غير موثقة"
        )
        "0.2.2" -> tr(
            "• یکپارچه‌سازی ظاهر برنامه با تم آبی و سفید و بازطراحی نوار پایین با زمینه سفید، خطوط آبی ملایم و سایه سبک\n• نمایش نوار ناوبری در صفحه‌های خانه، تقویم و درباره ما\n• مشخص‌شدن واضح گزینه فعال با پس‌زمینه آبی روشن، قاب آبی و نشانگر زیر عنوان؛ حفظ آیکون‌های اصلی و مسیرهای ناوبری",
            "• Unified the app around a clean blue-and-white theme and refined the bottom dock with a white surface, soft blue borders and a restrained shadow\n• Made the navigation dock available on Home, Calendar and About screens\n• Added a clear selected state with a pale-blue surface, blue outline and underline indicator while preserving the original icons and destinations",
            "• توحيد مظهر التطبيق بالأزرق والأبيض وتحسين شريط التنقل بخلفية بيضاء وحدود زرقاء ناعمة وظل خفيف\n• إظهار شريط التنقل في صفحات الرئيسية والتقويم ومن نحن\n• توضيح الخيار المحدد بخلفية زرقاء فاتحة وإطار أزرق ومؤشر أسفل العنوان مع الحفاظ على الأيقونات الأصلية ومسارات التنقل"
        )
        "0.2.1" -> tr(
            "• بازطراحی نوار پایین صفحهٔ اصلی به داک شناور با گرادیان چندلایهٔ سرمه‌ای و زمردی، قاب طلایی ظریف، سایهٔ عمیق و انعکاس نوری\n• برجسته‌سازی تب خانه با هاله و سطح نورانی اختصاصی؛ آیکون‌های اصلی و عملکرد همهٔ گزینه‌ها بدون تغییر حفظ شده‌اند",
            "• Redesigned the home bottom bar as a floating dock with layered midnight-blue and emerald gradients, a subtle gold rim, soft depth shadow and a refined light reflection\n• Added a luminous selected Home surface while preserving all original icons and navigation behavior",
            "• إعادة تصميم شريط التنقل السفلي كلوحة عائمة بتدرجات زمردية وزرقاء داكنة وإطار ذهبي وظل وانعكاس ضوئي ناعم\n• إبراز تبويب الرئيسية بسطح مضيء مع الحفاظ على الأيقونات الأصلية ووظائف التنقل"
        )
        "0.1.95" -> tr(
            "• حذف کامل پنجره جداگانه درخواست دسترسی «هشدارها و یادآورها»\n• انتقال درخواست دسترسی زمان‌بندی دقیق به مسیر فعال‌سازی اعلان تقویم؛ در اندروید ۱۲ و بالاتر صفحه سیستمی مجوز مستقیماً از دکمه طلایی باز می‌شود\n• حفظ زمان‌بندی تقریبی به‌عنوان جایگزین در صورت ندادن مجوز دقیق",
            "• Removed the separate in-app exact-alarm permission dialog\n• Integrated exact-alarm access into the calendar notification enable flow; Android 12+ opens the system permission page directly from the gold button\n• Kept inexact scheduling as a fallback if exact-alarm access is not granted",
            "• إزالة نافذة التطبيق المنفصلة لطلب إذن المنبهات الدقيقة\n• دمج طلب إذن المنبهات الدقيقة مع تفعيل إشعار التقويم؛ في أندرويد 12 وما بعده تُفتح صفحة الإذن النظامية مباشرة من الزر الذهبي\n• الإبقاء على الجدولة التقريبية كخيار بديل عند عدم منح الإذن الدقيق"
        )
        "0.1.94" -> tr(
            "• حذف نام و نشان زادالمعاد از بالای صفحه معرفی مجوز اعلان برای خلوت‌تر شدن چیدمان\n• افزایش فاصله میان آیکون‌ها و متن‌های کارت سفید برای خوانایی بهتر\n• حذف علامت تیک از دکمه طلایی فعال‌سازی اعلان",
            "• Removed the brand name and icon from the top of the notification-permission introduction for a cleaner layout\n• Increased spacing between icons and text in the white benefits card\n• Removed the checkmark from the gold enable-notification button",
            "• إزالة اسم وشعار زاد المعاد من أعلى شاشة تعريف إذن الإشعارات لتبسيط التصميم\n• زيادة المسافة بين الأيقونات والنصوص في البطاقة البيضاء\n• إزالة علامة الصح من زر تفعيل الإشعارات الذهبي"
        )
        "0.1.90" -> tr(
            "• حرفه‌ای‌تر شدن اعلان تقویم با نشان اختصاصی تک‌رنگ، چیدمان خواناتر تاریخ شمسی و قمری و ظاهر هماهنگ با هویت بصری زادالمعاد\n• سه‌بعدی‌تر شدن سربرگ صفحه اصلی با گرادیان چندلایه، نور و برجستگی\n• ارتقای کارت‌های بازی و کاشی‌های پازل با رنگ، عمق و سایه؛ افزودن امکان بازی مجدد هر سوره پس از تکمیل مراحل",
            "• Refreshed the calendar notification with a dedicated monochrome icon, clearer Solar Hijri and lunar date layout, and consistent ZadAlmaad styling\n• Added layered gradients, highlights and depth to the home header\n• Enhanced game cards and puzzle tiles with color and elevation; completed surahs can now be replayed",
            "• تحسين إشعار التقويم بأيقونة أحادية اللون وتنسيق أوضح للتاريخين الشمسي والهجري\n• إضافة تدرجات وإضاءة وعمق ثلاثي الأبعاد إلى رأس الصفحة الرئيسية\n• تطوير بطاقات الألعاب ومربعات الأحجية وإتاحة إعادة لعب السور المكتملة"
        )
        "0.1.86" -> tr(
            "• حذف نشان عدددار تکراری از اعلان و نمایش تنها یک دایرهٔ عدددار در سمت راست؛ بزرگ‌تر شدن عدد داخل دایره ۴۵ درصد و قطر دایره ۱۰ درصد",
            "• Removed the duplicate numbered badge and kept one numbered circle at the right edge; enlarged the number by 45% and the circle by 10%",
            "• إزالة الشارة الرقمية المكررة والإبقاء على دائرة رقمية واحدة في الجهة اليمنى؛ تكبير الرقم بنسبة ٤٥٪ والدائرة بنسبة ١٠٪"
        )
        "0.1.85" -> tr(
            "• نمایش عدد روز شمسی به‌جای شکلک در نشان دایره‌ای آبی اعلان و نمایش تاریخ به ترتیب روز | ماه | سال، مانند ۱۶ | آذر | ۱۴۰۵",
            "• Replaced the notification symbol with the Solar Hijri day number in a blue circular badge and formatted the date as day | month | year",
            "• استبدال رمز الإشعار برقم اليوم الشمسي داخل دائرة زرقاء، وتنسيق التاريخ بالترتيب يوم | شهر | سنة"
        )
        "0.1.84" -> tr(
            "• نمایش صفحهٔ حرفه‌ای معرفی اعلان و درخواست مجوز بلافاصله پس از صفحهٔ خوش‌آمدگویی؛ امکان فعال‌سازی یا رد درخواست",
            "• Added a polished notification-permission introduction immediately after the welcome screen, with enable and not-now actions",
            "• إضافة شاشة أنيقة للتعريف بالإشعارات وطلب الإذن مباشرة بعد شاشة الترحيب، مع خياري التفعيل والتأجيل"
        )
        "0.1.83" -> tr(
            "• افزودن اعلان ثابت تقویم زادالمعاد شامل تاریخ شمسی، تاریخ قمری و نام روز؛ به‌روزرسانی روزانه ساعت ۶ صبح و فعال‌سازی پس از اعطای مجوز اعلان",
            "• Added a persistent Zad Al-Maad calendar notification with Solar Hijri date, lunar date and weekday; daily update at 6 AM after notification permission is granted",
            "• إضافة إشعار تقويم ثابت لزاد المعاد يتضمن التاريخ الشمسي والقمري واسم اليوم، مع تحديث يومي الساعة السادسة صباحاً بعد منح إذن الإشعارات"
        )

        "0.1.82" -> tr(
            "• به‌روزرسانی عنوان صاحب اثر در بخش احکام و عبادات به «امام شهید آیت‌الله العظمی سیدعلی حسینی خامنه‌ای»\n• اصلاح بازگشت در احکام و عبادات تا از صفحه موضوعات به فهرست فصل‌ها و سپس به صفحه اصلی برگردد\n• افزودن پیام اختصاصی محمد یاسین جان به صفحه بازی",
            "• Updated the attribution in Rulings & Worship to “Martyr Imam Grand Ayatollah Sayyid Ali Hosseini Khamenei”\n• Fixed Back navigation in Rulings & Worship to return from a chapter to the chapter list before Home\n• Added a dedication to Mohammad Yasin on the Games page",
            "• تحديث نسبة الكتاب في قسم الأحكام والعبادات إلى «الإمام الشهيد آية الله العظمى السيد علي الحسيني الخامنئي»\n• إصلاح زر الرجوع في قسم الأحكام والعبادات للعودة من الباب إلى قائمة الأبواب قبل الصفحة الرئيسية\n• إضافة إهداء إلى محمد ياسين في صفحة الألعاب"
        )

        "0.1.79" -> tr(
            "• تبدیل آیکون تغییر حالت شب و روز به نماد سه‌بعدی ماه و خورشید با سایه، برجستگی و نورپردازی؛ حفظ عملکرد و ذخیره انتخاب کاربر\n• تبدیل آیکون تغییر زبان به کره زمین سه‌بعدی با خطوط طول و عرض جغرافیایی و جلوه براق؛ حفظ انتخاب زبان فارسی، انگلیسی و عربی\n• حفظ آیکون‌های سه‌بعدی نوار پایین از نسخه ۰٫۱٫۷۸ و تمام محتوای قبلی برنامه",
            "• Redesigned the dark/light mode control as a 3D sun-and-moon icon with depth, highlights and shadows while preserving its behavior and saved preference\n• Redesigned the language control as a glossy 3D globe with latitude and longitude lines; Persian, English and Arabic selection remains unchanged\n• Retained the 3D bottom navigation icons from 0.1.78 and all existing app content",
            "• إعادة تصميم زر الوضع الليلي والنهاري بأيقونة ثلاثية الأبعاد للشمس والقمر مع الظلال والإضاءة مع الحفاظ على الوظيفة والإعداد المحفوظ\n• إعادة تصميم زر اللغة ككرة أرضية ثلاثية الأبعاد لامعة مع خطوط الطول والعرض مع الحفاظ على اللغات الفارسية والإنجليزية والعربية\n• الإبقاء على أيقونات التنقل ثلاثية الأبعاد من الإصدار 0.1.78 وجميع محتويات التطبيق السابقة"
        )

        "0.1.80" -> tr(
            "• هماهنگ‌سازی آیکون‌های خانه، تقویم و درباره ما با سبک دوبعدی و رنگی آیکون بازی؛ حفظ عملکرد و چیدمان نوار پایین\n• افزودن متن کامل کتاب اجوبة الاستفتائات شامل ۵۶ فصل و ۱۸۳ عنوان محتوایی به حافظه داخلی برنامه؛ مطالعه و جست‌وجوی پرسش‌ها و پاسخ‌ها بدون اینترنت\n• افزودن جست‌وجوی سراسری در متن پرسش‌ها و پاسخ‌ها و نمایش موضوعی متن کامل هر بخش، با حفظ عبارت‌های منبع و ذکر مأخذ رسمی",
            "• Matched the Home, Calendar and About icons to the colorful 2D Games icon style while preserving navigation behavior and bottom-bar layout\n• Bundled the complete Ajwibat al-Istifta’at book (56 chapters and 183 content entries) in app storage for offline reading and search\n• Added full-text search across the book’s questions and answers and expandable topic-by-topic reading, preserving the source wording and attribution",
            "• توحيد أيقونات الرئيسية والتقويم ومن نحن مع أسلوب أيقونة الألعاب الملون ثنائي الأبعاد مع الحفاظ على وظائف التنقل وتخطيط الشريط السفلي\n• تضمين كتاب أجوبة الاستفتاءات كاملاً، في 56 باباً و183 مادة، داخل التطبيق للقراءة والبحث دون اتصال بالإنترنت\n• إضافة البحث الكامل في الأسئلة والأجوبة وعرض النصوص بحسب الموضوع مع الحفاظ على نص المصدر وبياناته"
        )
        "0.1.77" -> tr(
            "• اصلاح مسیر ساخت APK؛ شماره نسخه در تنظیمات ساخت، اطلاعات نصب‌شده و صفحه تغییرات روی ۰٫۱٫۷۷ هماهنگ شده است\n• جایگزینی گزینه «کاربری» با «بازی» و افزودن صفحه مستقل و آماده توسعه بازی‌ها؛ منطق بازی پس از دریافت قوانین شما افزوده می‌شود\n• افزودن پنج روایت قرآنی جدید با نمایش متن عربی و ترجمه فارسی آیات و ارجاع دقیق سوره و آیه به‌صورت آفلاین\n• حفظ فهرست ۱۱ فصل و موضوعات احکام و عبادات به‌صورت آفلاین؛ متن کامل استفتائات تا زمان احراز مجوز بازنشر در برنامه کپی نمی‌شود",
            "• Fixed the APK build pipeline so build metadata, installed version and release notes consistently report 0.1.77\n• Replaced the Profile tab with Games and added a dedicated game landing page; gameplay will follow your rules and instructions\n• Added five Quran narratives with exact Arabic verses, Persian translations and references, available offline\n• Kept the 11-chapter Fiqh and Worship index offline; full official Q&A text is not copied into the app without confirmed republication permission",
            "• إصلاح مسار بناء APK لتتطابق بيانات البناء والإصدار المثبت وملاحظات الإصدار على 0.1.77\n• استبدال تبويب الحساب بالألعاب وإضافة صفحة مستقلة جاهزة للتطوير؛ ستضاف آلية اللعب بعد تلقي تعليماتك\n• إضافة خمس قصص قرآنية مع الآيات العربية وترجمتها الفارسية ومراجعها الدقيقة دون اتصال\n• الإبقاء على فهرس أبواب الفقه والعبادات الأحد عشر دون اتصال، وعدم نسخ النص الكامل للاستفتاءات دون التحقق من إذن إعادة النشر"
        )
        "0.1.76" -> tr(
            "• اصلاح عنوان‌ها و ارجاع‌های مربوط به آیت‌الله العظمی امام خامنه‌ای با افزودن عنوان «رهبر شهید» در جای مناسب\n• آفلاین‌سازی نمایهٔ ۱۱ فصل و موضوعات بخش احکام و عبادات؛ مشاهدهٔ فهرست و موضوعات بدون اینترنت، با حفظ پیوند منبع رسمی برای متن کامل استفتائات",
            "• Updated references to Grand Ayatollah Imam Khamenei with the appropriate designation “Martyr Leader”\n• Made the 11-chapter Fiqh and Worship index and its topic lists available offline; the official full-text Q&A source remains online",
            "• تحديث الإشارات إلى آية الله العظمى الإمام الخامنئي بإضافة وصف «القائد الشهيد» في مواضعه المناسبة\n• إتاحة فهرس أبواب وموضوعات قسم الفقه والعبادات، المؤلف من ١١ باباً، دون اتصال؛ ويبقى النص الكامل للاستفتاءات متاحاً عبر المصدر الرسمي على الإنترنت"
        )
        "0.1.75" -> tr(
            "• حذف متن‌های تأملی و توصیه‌های ساخته‌شده از صفحه داستان‌ها؛ نمایش آیات مرتبط هر داستان با متن عربی، ترجمه دقیق فارسی و نشانی سوره و آیه از قرآن آفلاین\n• تفکیک سه متن متفاوت با عنوان‌های روشن: دعای فرج بلدالأمین، دعای فرج امام زمان «إلهی عظم البلاء» و دعای سلامتی امام زمان «اللهم کن لولیک»؛ اصلاح جایگزینی عبارت «فلان بن فلان» مطابق مفاتیح\n• گسترش مجموعه دعاها و زیارات با متون عربی و ترجمه فارسی از مفاتیح الجنان، همراه با مأخذ هر مدخل\n• افزودن آرشیو موضوعی فصل‌ها و موضوعات اجوبة الاستفتائات آیت‌الله سیدعلی خامنه‌ای، رهبر شهید، با پیوند به متن رسمی و توضیح تاریخی بودن آرشیو",
            "• Replaced generic reflections and life-advice text in Quranic stories with the related Quran verses, Arabic text, exact Persian translation, and surah/ayah references from the offline Quran\n• Distinguished three separate texts: the Balad al-Amin relief supplication, Imam al-Mahdi relief supplication “Ilahi azuma al-bala”, and the Imam's well-being supplication “Allahumma kun liwaliyyik”; corrected the placeholder substitution according to Mafatih\n• Expanded the prayer and ziyarat library with Arabic texts, Persian translations, and source references from Mafatih al-Jinan\n• Added a topic-organized archive index for Martyr Ayatollah Sayyid Ali Khamenei's Ajwibat al-Istifta'at, linking to the official text and identifying it as a historical archive",
            "• استبدال التأملات العامة في القصص بآيات القرآن ذات الصلة ونصها العربي وترجمتها الفارسية الدقيقة مع مراجع السورة والآية من القرآن دون اتصال\n• التمييز بين ثلاثة أدعية مختلفة للفرج وسلامة الإمام، وتصحيح استبدال عبارة «فلان بن فلان» وفق مفاتيح الجنان\n• توسيع مكتبة الأدعية والزيارات بنصوصها العربية وترجماتها الفارسية مع ذكر المصادر\n• إضافة فهرس موضوعي لأبواب أجوبة الاستفتاءات للسيد علي الخامنئي الشهيد مع رابط النص الرسمي والتنبيه إلى أن الأرشيف تاريخي"
        )
        "0.1.73" -> tr(
            "• قرار گرفتن متن کامل قرآن، ترجمه فارسی و انگلیسی و اطلاعات صفحات و اجزاء درون APK؛ مطالعه قرآن و آیه روزانه بدون اینترنت\n• افزودن متن کامل و ترجمه فارسی ۹ دعای منتخب و زیارت از منبع مفاتیح‌الجنان به‌صورت آفلاین، با نمایش بسم‌الله در ابتدای متن\n• وسط‌چین شدن عنوان و توضیح «کیهان، همراه قرآنی هوشمند» در صفحه دستیار\n• به‌روزرسانی توضیحات تغییرات نسخه بر اساس اصلاحات واقعی هر انتشار",
            "• Bundled the complete Quran, Persian and English translations, and page/juz metadata in the APK for offline reading and daily verses\n• Added nine complete selected prayers and ziyarat with Persian translations from Mafatih al-Jinan, available offline with Bismillah\n• Centered the Kihaan smart Quran companion heading and description\n• Updated release notes to reflect actual release changes",
            "• تضمين القرآن كاملاً وترجمتيه الفارسية والإنجليزية وبيانات الصفحات والأجزاء داخل ملف APK للقراءة دون اتصال\n• إضافة تسعة أدعية وزيارات مختارة كاملة مع ترجمتها الفارسية من مفاتيح الجنان، متاحة دون اتصال مع البسملة\n• توسيط عنوان ووصف كيهان المرافق القرآني الذكي\n• تحديث ملاحظات الإصدار لتعكس التغييرات الفعلية"
        )
        "0.1.68" -> tr(
            "• بازطراحی مطالعه قرآن بر اساس صفحات واقعی مصحف؛ نمایش جداگانه آیات هر صفحه، پیمایش صفحه‌به‌صفحه و درج شماره صفحه در پایین مصحف",
            "• Rebuilt Quran reading around the actual Mushaf page layout, showing only each page's verses with page-by-page navigation and a page number footer",
            "• إعادة بناء قراءة القرآن وفق صفحات المصحف الفعلية، مع عرض آيات كل صفحة على حدة والتنقل صفحةً بصفحة وإظهار رقم الصفحة أسفل المصحف"
        )
        "0.1.66" -> tr(
            "• جایگزینی نماد ماه و خورشید با آیکون حرفه‌ای و مینیمال تنظیمات نمایش؛ قابلیت تغییر حالت شب و روز حفظ شده است",
            "• Replaced the moon/sun artwork with a refined, minimal appearance-settings icon while preserving the dark/light toggle",
            "• استبدال رسم القمر والشمس بأيقونة أنيقة وبسيطة لإعدادات المظهر مع الحفاظ على تبديل الوضع الليلي والنهاري"
        )
        "0.1.64" -> tr(
            "• بازطراحی صفحه قرآن با چیدمان الهام‌گرفته از مصحف، انتخاب سریع سوره و صفحه و جزء، و نشانگرهای خوانای آیات\n• ساده‌سازی جست‌وجو و حذف بخش قاری و کنترل‌های پخش از صفحه مطالعه قرآن",
            "• Redesigned Quran reading with a Mushaf-inspired layout, quick surah/page/juz selectors and clear verse markers\n• Streamlined Quran navigation and kept reciter/audio controls off the reading screen",
            "• إعادة تصميم قراءة القرآن بتنسيق مستوحى من المصحف مع اختيار السورة والصفحة والجزء وعلامات آيات واضحة\n• تبسيط التنقل وإبعاد أدوات القارئ والصوت عن صفحة القراءة"
        )
        "0.1.63" -> tr(
            "• بازطراحی نماد تغییر حالت شب و روز با طرح برداری حرفه‌ای ماه و خورشید\n• یکسان‌سازی اندازه ۳۶dp، قاب و محل قرارگیری کلید تغییر حالت شب و روز با کلید تغییر زبان در سربرگ صفحه اصلی",
            "• Replaced the night/day toggle artwork with a crisp custom moon-and-sun vector-style icon\n• Matched its 36dp size, frame and header placement precisely to the language button",
            "• إعادة تصميم رمز الوضع الليلي والنهاري برسم متجهي أنيق للقمر والشمس\n• توحيد حجمه 36dp وإطاره وموضعه تماماً مع زر تغيير اللغة في رأس الصفحة الرئيسية"
        )
        "0.1.62" -> tr(
            "• کوچک‌شدن ۳۰ درصدی محتوای آیکون برنامه نسبت به نسخه ۰.۱.۶۱، با حفظ مرکزیت، طرح و پس‌زمینه",
            "• Reduced the launcher artwork by 30% from v0.1.61 while preserving its centered layout, design and background",
            "• تصغير محتوى أيقونة التطبيق بنسبة 30٪ مقارنة بالإصدار 0.1.61 مع الحفاظ على التوسيط والتصميم والخلفية"
        )
        "0.1.60" -> tr(
            "• طراحی دوباره و حرفه‌ای‌تر کلید تغییر حالت شب و روز با نمادهای اختصاصی و جلوه برجسته\n• تنظیم سرعت نوار آیه امروز برای حرکت یکنواخت\n• جداسازی دستورهای داخلی کیهان از پاسخ نهایی و پالایش متن خروجی\n• ارتقای ظاهر صفحه قرآن، قاب مصحف، انتخاب سوره و پنجره جست‌وجو\n• افزایش اندازه نشان برنامه در صفحه خوش‌آمد و اصلاح نمایش نشان آغاز اندروید",
            "• Refined dark/light mode icon, ticker speed, Kihaan answer isolation, Quran UI and app launch icon",
            "• تحسين زر الوضع الليلي وسرعة الشريط وإجابات كيهان وتصميم القرآن وشعار التطبيق"
        )
        "0.1.59" -> tr(
            "• جایگزینی آیکون جست‌وجوی سربرگ با کلید تغییر حالت شب و روز در سراسر برنامه\n• اصلاح انتخاب تصادفی آیه امروز و نمایش نام فارسی سوره با درنظرگرفتن حافظهٔ اجرای روزانه\n• بازطراحی پاسخ‌گویی کیهان برای درک پرسش طبیعی و پاسخ مرتبط، بدون محدودیت واژه‌های کلیدی یا افشای جزئیات داخلی برنامه\n• افزودن جست‌وجوی قرآن بر اساس سوره، آیه، صفحه، جزء و حزب و نمایش پیوسته آیات در صفحه‌ای با حال‌وهوای مصحف",
            "• Replaced the header search icon with an app-wide dark/light mode toggle\n• Fixed per-launch random daily verses and Persian surah names\n• Improved Kihaan to understand natural questions without keyword gating or exposing app internals\n• Added Quran navigation by surah, ayah, page, juz and hizb, with continuous Mushaf-style reading",
            "• استبدال أيقونة البحث في الترويسة بزر الوضع الليلي والنهاري على مستوى التطبيق\n• إصلاح اختيار الآية اليومية عشوائياً وعرض اسم السورة بالفارسية\n• تحسين كيهان لفهم الأسئلة الطبيعية دون تقييد الكلمات المفتاحية أو كشف تفاصيل التطبيق الداخلية\n• إضافة البحث حسب السورة والآية والصفحة والجزء والحزب مع عرض متصل للآيات بتصميم مستوحى من المصحف"
        )
        "0.1.58" -> tr(
            "• بهبود پاسخ‌های کیهان با پاسخ مستقیم، کوتاه و بدون مقدمه و توضیحات اضافه\n• انتخاب تصادفی آیه کوتاه در هر بار اجرای برنامه، بدون تکرار آیه اجرای قبلی\n• نمایش نام سوره با حروف به‌جای شماره سوره",
            "• Improved Kihaan with concise, direct answers and no unnecessary introductions or explanations\n• Selects a short verse at each app launch without repeating the previous launch's verse\n• Displays surah names instead of surah numbers",
            "• تحسين إجابات كيهان لتكون مباشرة ومختصرة دون مقدمات أو شروح زائدة\n• اختيار آية قصيرة عشوائياً عند كل تشغيل مع تجنب تكرار آية التشغيل السابق\n• عرض اسم السورة بدلاً من رقمها"
        )
        "0.1.57" -> tr(
            "• نمایش آیه عربی، ترجمه فارسی، نام سوره و شماره آیه در یک نوار متحرک یکپارچه\\n• تنظیم پاسخ‌گویی کیهان به زبان فارسی و حذف واژه‌های لاتین و کد از پاسخ‌ها",
            "• Combined the Arabic verse, Persian translation, surah name and ayah number in one moving ticker\\n• Made Kihaan answer in Persian and filter Latin words and code from responses",
            "• جمع الآية العربية والترجمة الفارسية واسم السورة ورقم الآية في شريط متحرك واحد\\n• ضبط إجابات كيهان باللغة الفارسية وإزالة الكلمات اللاتينية والرموز البرمجية"
        )
        "0.1.55" -> tr(
            "• حذف کامل بنر تبلیغاتی صفحهٔ اصلی\n• فعال‌سازی گفت‌وگوی هوشمند کیهان با اتصال به NestAPI\n• محدودسازی موضوع گفتگو به قرآن و مباحث اسلامی",
            "• Completely removed the home advertising banner\n• Enabled Kihaan AI chat using NestAPI\n• Restricted chat topics to Quranic and Islamic subjects",
            "• إزالة لافتة الإعلان من الصفحة الرئيسية\n• تفعيل محادثة كيهان الذكية عبر NestAPI\n• حصر المحادثة في القرآن والموضوعات الإسلامية"
        )
        "0.1.54" -> tr(
            "• حذف علامت پیکان از انتخاب زبان و نمایش تیک برای زبان فعال\n• بازطراحی کارت آیه امروز با متن‌های وسط‌چین و فونت عربی امیری\n• جایگزینی دسته‌بندی‌های زیر سربرگ با نوار تبلیغاتی متحرک",
            "• Removed the language-row arrow, keeping only the active check mark\n• Refined the daily verse card with centered text and Amiri Arabic typography\n• Replaced the home category chips with an animated advertising ticker",
            "• إزالة سهم اختيار اللغة والإبقاء على علامة التحديد للغة النشطة\n• تحسين بطاقة آية اليوم مع توسيط النص وخط أميري العربي\n• استبدال تصنيفات الصفحة الرئيسية بشريط إعلاني متحرك"
        )
        "0.1.53" -> tr(
            "• تثبیت امضای برنامه برای امکان نصب نسخه‌های جدید روی نسخه قبلی بدون حذف برنامه",
            "• Stabilized app signing so future versions can install over the previous version",
            "• تثبيت توقيع التطبيق لتثبيت الإصدارات الجديدة فوق السابقة دون حذف التطبيق"
        )
        "0.1.52" -> tr(
            "• کوچک‌تر شدن تصویر ربات در صفحه اصلی و وسط‌چین شدن متن کنار آن",
            "• Reduced the robot image on the home screen and centered the adjacent text",
            "• تصغير صورة الروبوت في الشاشة الرئيسية وتوسيط النص المجاور لها"
        )
        "0.1.51" -> tr(
            "• جابه‌جایی جزئی تصویر ربات به سمت راست در زبانه دستیار هوشمند برای فاصله گرفتن از متن",
            "• Shifted the robot image slightly to the right on the Smart Assistant tab to create more space from the text",
            "• تحريك صورة الروبوت قليلاً إلى اليمين في تبويب المساعد الذكي لإبعادها عن النص"
        )
        "0.1.50" -> tr(
            "• کوچک‌تر شدن تصویر ربات در زبانه دستیار هوشمند برای ایجاد تعادل بهتر در چیدمان",
            "• Reduced the assistant robot image size on the Smart Assistant tab for a more balanced layout",
            "• تصغير صورة الروبوت في تبويب المساعد الذكي لتحقيق توازن أفضل في التخطيط"
        )
        "0.1.48" -> tr(
            "• ایجاد فاصلهٔ بیشتر میان تصویر ربات و عنوان دستیار هوشمند برای چیدمان متعادل‌تر\n• هماهنگ‌سازی فونت دکمهٔ «متوجه شدم» با فونت نوشته‌های پنجره و بازطراحی کادر تغییرات نسخه با ظاهر حرفه‌ای‌تر",
            "• Added more breathing room between the robot image and assistant title for a balanced layout\n• Matched the “Got it” button typography to the release-note text and refined the update dialog with a more polished card design",
            "• زيادة المسافة بين صورة الروبوت وعنوان المساعد لتحقيق توازن أفضل\n• توحيد خط زر «حسناً» مع نصوص النافذة وتحسين تصميم نافذة التحديث"
        )
        "0.1.47" -> tr(
            "• جایگزینی شکلک ربات دستیار هوشمند با تصویر ربات سفید و آبیِ الهام‌گرفته از طرح ارائه‌شده؛ بهبود نمایش تصویر در صفحه دستیار و کارت ورود",
            "• Replaced the AI assistant emoji with a friendly white-and-blue robot illustration inspired by the supplied reference; improved its display on the assistant screen and entry card",
            "• استبدال رمز المساعد بصورة روبوت ودود بالأبيض والأزرق مستوحاة من الصورة المرجعية، وتحسين عرضها في صفحة المساعد وبطاقة الدخول"
        )
        "0.1.46" -> tr(
            """• افزودن امکان ثبت و حذف ذکرهای دلخواه و اصلاح فاصله‌گذاری و نشان انتخاب در فهرست اذکار
• اصلاح چیدمان شمارنده و نمایش کامل راهنمای زیر آن
• فعال‌سازی جست‌وجوی واژه‌ها و معانی ترجمه آیات قرآن
• تبدیل یادآوری معنوی به ورودی دستیار هوشمند و افزودن صفحه گفت‌وگو؛ پاسخ‌گویی هوشمند فعلاً غیرفعال است""",
            """• Added custom dhikr creation and removal, with refined list spacing and selection marks
• Fixed counter layout and helper-text visibility
• Enabled Quran word and translated-meaning search
• Introduced an AI assistant entry and chat screen; automated answers remain disabled for now""",
            """• إضافة إنشاء الأذكار المخصصة وحذفها وتحسين المسافات وعلامة الاختيار
• إصلاح تخطيط العداد وإظهار النص الإرشادي كاملاً
• تفعيل البحث عن كلمات القرآن ومعاني الترجمة
• إضافة مدخل للمساعد الذكي وصفحة محادثة مع إبقاء الردود التلقائية معطلة حالياً"""
        )
        "0.1.45" -> tr(
            """• بازطراحی خانه‌های دسترسی سریع با کارت‌های گرادیانی، عمق بصری و نشان‌های نمادین؛ حذف حروف از بالای کارت‌ها
• اختصاص فونت عربی امیری فقط به متن آیات در صفحه قرآن کریم
• جایگزینی نشان سربرگ انتخاب زبان با آیکون جهان و اصلاح حروف نشان زبان‌ها""",
            """• Redesigned quick-access tiles with premium gradient cards, visual depth and symbolic icons; removed letter badges
• Applied the Amiri Arabic typeface only to Quran verses
• Replaced the language dialog header mark with a globe and corrected language initials""",
            """• إعادة تصميم بطاقات الوصول السريع بتدرجات لونية وعمق بصري ورموز، مع إزالة الحروف من أعلاها
• تخصيص خط أميري العربي لآيات القرآن فقط
• استبدال علامة نافذة اللغة بأيقونة الكرة الأرضية وتصحيح أحرف اللغات"""
        )
        "0.1.44" -> tr(
            "• یکپارچه‌سازی تایپوگرافی بخش‌های برنامه با خانواده فونت حرفه‌ای و خوانای ساحل\n• ایجاد هماهنگی میان متن‌های عادی و عنوان‌ها با حفظ تفاوت ظریف در اندازه و وزن فونت\n• حفظ فونت اختصاصی صفحه خوش‌آمدگویی، نام زادالمعاد در سربرگ صفحه اصلی و پنجره تغییرات نسخه",
            "• Unified app typography with the professional, readable Sahel font family\n• Harmonized body text and headings using subtle size and weight differences\n• Preserved the dedicated welcome, home brand heading and release-notes typography",
            "• توحيد الخطوط في أقسام التطبيق باستخدام عائلة ساحل الاحترافية والواضحة\n• تنسيق النصوص والعناوين مع فروق دقيقة في الحجم والسماكة\n• الإبقاء على الخط الخاص بصفحة الترحيب واسم زاد المعاد في ترويسة الرئيسية وملاحظات الإصدار"
        )
        "0.1.42" -> tr(
            "• بازطراحی پنجره ثبت یادآوری تقویم با ظاهر حرفه‌ای، تاریخ مشخص و کادر نوشتاری خوانا\n• افزایش اندازه و بهبود فونت هر ده بخش صفحه درباره ما\n• استفاده از تایپوگرافی حرفه‌ای و خواناتر در پنجره تغییرات نسخه",
            "• Redesigned the calendar reminder dialog with a polished layout and clearer date and text field\n• Improved typography and increased text size across all ten About Us sections\n• Applied more readable professional typography to release notes",
            "• إعادة تصميم نافذة تذكير التقويم بتنسيق احترافي وحقل كتابة أوضح\n• تحسين الخط وزيادة حجم النص في أقسام صفحة من نحن العشرة\n• تحسين الخط في نافذة ملاحظات الإصدار"
        )
        "0.1.41" -> tr(
            "• افزودن صفحهٔ حرفه‌ای «درباره ما» و معرفی تاریخچه و هدف زادالمعاد\n• هوشمندسازی یادآوری معنوی بر پایهٔ میزان استفاده از بخش‌های برنامه\n• ارتقای طراحی صفحهٔ اصلی و کارت آیهٔ روز با ارتفاع کمتر\n• تقویم ماه‌گرد با امکان جابه‌جایی ماه‌ها، نمایش مناسبت‌ها و ثبت یادآور شخصی",
            "• Added a premium About Us page explaining the app’s story and purpose\n• Personalized spiritual reminders based on local usage activity\n• Refined home screen and a more compact daily verse card\n• Navigable calendar with daily occasions and personal reminders",
            "• إضافة صفحة احترافية للتعريف بالتطبيق وقصته وأهدافه\n• تذكيرات روحية ذكية حسب استخدام الأقسام\n• تحسين الصفحة الرئيسية وبطاقة آية اليوم\n• تقويم قابل للتنقل مع المناسبات والتذكيرات الشخصية"
        )
        "0.1.40" -> tr(
            "• بزرگ‌تر شدن سربرگ و نمایش کامل عبارت همراه معنوی زندگی\n• انتقال یادآوری معنوی به بالای دسترسی سریع\n• بازطراحی پنجره انتخاب زبان\n• جایگزینی کتابخانه با تقویم مشترک هجری شمسی و قمری",
            "• Expanded header and improved tagline display\n• Spiritual reminder moved above quick access\n• Premium language selector redesign\n• Replaced Library with a combined Solar Hijri and lunar calendar",
            "• توسيع الترويسة وتحسين عرض العبارة التعريفية\n• نقل التذكير الروحي إلى أعلى الوصول السريع\n• إعادة تصميم نافذة اختيار اللغة\n• استبدال المكتبة بتقويم شمسي وهجري مشترك"
        )
        "0.1.39" -> tr(
            "• انتقال جستجو به پنجرهٔ شناور از آیکون سربرگ\n• بازطراحی حرفه‌ای صفحهٔ ذکرشمار و فهرست انتخاب ذکر",
            "• Search now opens in a floating header dialog\n• Premium redesign of the dhikr counter and selection list",
            "• نقل البحث إلى نافذة منبثقة من رأس الصفحة\n• إعادة تصميم احترافية لعداد الأذكار وقائمة الاختيار"
        )
        "0.1.38" -> tr(
            "• تغییر متن پایانی صفحه به «طراحی توسط سپهر جهانبخش»\n• باریک‌تر شدن کادر جست‌وجو و افزایش ارتفاع آن\n• افزودن ذکرشمار تعاملی با امکان انتخاب ذکر، شمارش با دکمهٔ اختصاصی و صفر کردن شمارنده",
            "• Updated footer credit\n• Refined search field\n• Added interactive dhikr counter",
            "• تحديث عبارة حقوق التصميم\n• ضبط حقل البحث\n• إضافة عداد تفاعلي للأذكار"
        )
        "0.1.37" -> tr(
            "• به‌روزرسانی متن تغییرات متناسب با نسخهٔ نصب‌شده\\n• تنظیم دوبارهٔ ابعاد کادر جست‌وجو و بازگرداندن ارتفاع مناسب\\n• نمایش آیه‌های کوتاه‌تر با اندازهٔ خواناتر و درج دقیق نام سوره و شمارهٔ آیه\\n• اصلاح املای «آیه» و وسط‌چین شدن متقارن عنوان زادالمعاد در سربرگ",
            "• Release notes now match the installed app version\\n• Search field width and height refined\\n• Shorter daily verses with readable typography and clear surah and ayah references\\n• Corrected the Persian spelling of Ayah and precisely centered the app title",
            "• تحديث ملاحظات الإصدار لتطابق النسخة المثبتة\\n• ضبط أبعاد حقل البحث\\n• آيات يومية أقصر مع توضيح السورة ورقم الآية\\n• تصحيح كتابة كلمة الآية وتوسيط عنوان التطبيق بدقة"
        )
        "0.1.43" -> tr(
            "• بازطراحی پنجرهٔ تغییرات با فونت ظریف و خوانا، بدون نوشته‌های درشت\n• هماهنگ‌سازی ظاهر کارت‌ها، خانه‌های تقویم و ابزارهای قابل انتخاب با طراحی حرفه‌ای و حذف شکلک‌های ساده\n• افزودن مطالعهٔ قرآن کریم به ترتیب سوره‌ها و آیه‌به‌آیه، همراه با ترجمه و پیمایش آیات",
            "• Refined, readable release-note typography without oversized bold text\n• Professional redesign of home tiles, calendar cells and selectable controls; simple emojis removed\n• Added ordered Quran reading by surah and ayah, with translation and verse navigation",
            "• تحسين خطوط ملاحظات الإصدار لتكون أنيقة وواضحة دون نص عريض أو كبير\n• تطوير بطاقات الصفحة الرئيسية وخلايا التقويم وعناصر الاختيار وإزالة الرموز التعبيرية البسيطة\n• إضافة قراءة القرآن حسب ترتيب السور والآيات مع الترجمة والتنقل بين الآيات"
        )
        else -> tr(
            "• بهبودهای نسخهٔ $version و اصلاحات رابط کاربری",
            "• Improvements and interface refinements in version $version",
            "• تحسينات وتعديلات الواجهة في الإصدار $version"
        )
    }

    private fun showReleaseNotes() {
        val version = appVersionName()
        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        if (prefs.getString("last_release_notes_version", "") == version) return

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                setColor(white)
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), Color.rgb(205, 220, 237))
            }
        }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 39, 91), Color.rgb(10, 91, 166), Color.rgb(28, 137, 213))).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.rgb(92, 174, 235))
            }
        }
        hero.addView(label("✧", 27f, Color.rgb(255, 224, 153), true), match())
        hero.addView(label(tr("به‌روزرسانی زادالمعاد", "Zad Al-Maad update", "تحديث زاد المعاد"), 17f, white, true), match())
        hero.addView(label(tr("نسخه $version", "Version $version", "الإصدار $version"), 12f, Color.rgb(255, 226, 164)), match())
        panel.addView(hero, match())

        panel.addView(label(tr("تغییرات این نسخه", "What’s new", "ما الجديد"), 15f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(14), 0, dp(9))
        }, match())

        val notesList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        releaseNotesFor(version).split("\\n").filter { it.isNotBlank() }.forEach { line ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(11), dp(12), dp(11))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(248, 251, 255))
                    cornerRadius = dp(14).toFloat()
                    setStroke(dp(1), Color.rgb(222, 233, 245))
                }
            }
            item.addView(View(this).apply { background = rounded(gold, 4) },
                LinearLayout.LayoutParams(dp(3), dp(28)).apply { marginEnd = dp(10) })
            item.addView(label(line.removePrefix("• ").trim(), 12f, ink).apply {
                gravity = Gravity.RIGHT
                setLineSpacing(dp(3).toFloat(), 1.05f)
                includeFontPadding = false
                typeface = Typeface.createFromAsset(assets, "fonts/Sahel-Regular.ttf")
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            notesList.addView(item, match().apply { bottomMargin = dp(8) })
        }

        val notesScroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(notesList)
        }
        val screenHeightDp = (resources.displayMetrics.heightPixels / resources.displayMetrics.density).toInt()
        val notesHeight = (screenHeightDp * 0.30f).toInt().coerceIn(130, 260)
        panel.addView(notesScroll, LinearLayout.LayoutParams(-1, dp(notesHeight)))

        val confirm = label(tr("متوجه شدم", "Got it", "حسناً"), 14f, white, true).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.createFromAsset(assets, "fonts/Sahel-Regular.ttf")
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(111, 76, 220), Color.rgb(31, 100, 220))).apply {
                cornerRadius = dp(18).toFloat()
            }
            isClickable = true
            isFocusable = true
            setPadding(dp(16), dp(13), dp(16), dp(13))
        }
        panel.addView(confirm, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(7) })

        val dialog = AlertDialog.Builder(this).setView(panel).create()
        confirm.setOnClickListener {
            prefs.edit().putString("last_release_notes_version", version).apply()
            dialog.dismiss()
        }
        dialog.setOnCancelListener {
            prefs.edit().putString("last_release_notes_version", version).apply()
        }
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.92f).toInt(), -2)
        }
        dialog.show()
    }

    // A rotating collection of concise verses keeps the daily card balanced and readable.
    private fun selectDailyVerseForLaunch() {
        val choices = dailyVerseChoices()
        val prefs = getSharedPreferences("daily_verse", MODE_PRIVATE)
        val previous = prefs.getInt("last_launch_index", -1)
        var selected = if (choices.size > 1) java.util.Random().nextInt(choices.size) else 0
        if (choices.size > 1 && selected == previous) {
            selected = (selected + 1 + java.util.Random().nextInt(choices.size - 1)) % choices.size
        }
        launchDailyVerseCoordinates = choices[selected]
        prefs.edit().putInt("last_launch_index", selected).apply()
    }

    private fun dailyVerseChoices(): List<Pair<Int, Int>> = listOf(
        93 to 5, 94 to 5, 94 to 6, 87 to 14, 87 to 15,
        89 to 27, 89 to 28, 89 to 29, 89 to 30,
        2 to 152, 13 to 28, 14 to 7, 16 to 97, 20 to 46,
        29 to 69, 40 to 60, 3 to 139, 65 to 3, 8 to 46,
        15 to 56, 50 to 16, 55 to 13, 55 to 60,
        93 to 3, 93 to 4, 94 to 7, 94 to 8,
        41 to 30, 2 to 153, 3 to 160
    )

    private fun dailyVerseCoordinates(): Pair<Int, Int> =
        launchDailyVerseCoordinates ?: dailyVerseChoices().first()

    private fun surahName(number: Int): String {
        val persian = listOf(
            "فاتحه","بقره","آل‌عمران","نساء","مائده","انعام","اعراف","انفال","توبه","یونس",
            "هود","یوسف","رعد","ابراهیم","حجر","نحل","اسراء","کهف","مریم","طه",
            "انبیاء","حج","مؤمنون","نور","فرقان","شعراء","نمل","قصص","عنکبوت","روم",
            "لقمان","سجده","احزاب","سبأ","فاطر","یس","صافات","ص","زمر","غافر",
            "فصلت","شوری","زخرف","دخان","جاثیه","احقاف","محمد","فتح","حجرات","ق",
            "ذاریات","طور","نجم","قمر","رحمن","واقعه","حدید","مجادله","حشر","ممتحنه",
            "صف","جمعه","منافقون","تغابن","طلاق","تحریم","ملک","قلم","حاقه","معارج",
            "نوح","جن","مزمل","مدثر","قیامت","انسان","مرسلات","نبأ","نازعات","عبس",
            "تکویر","انفطار","مطففین","انشقاق","بروج","طارق","اعلی","غاشیه","فجر","بلد",
            "شمس","لیل","ضحی","شرح","تین","علق","قدر","بینه","زلزال","عادیات",
            "قارعه","تکاثر","عصر","همزه","فیل","قریش","ماعون","کوثر","کافرون","نصر",
            "مسد","اخلاص","فلق","ناس"
        )
        val english = listOf(
            "Al-Fatihah","Al-Baqarah","Ali 'Imran","An-Nisa","Al-Ma'idah","Al-An'am","Al-A'raf","Al-Anfal","At-Tawbah","Yunus",
            "Hud","Yusuf","Ar-Ra'd","Ibrahim","Al-Hijr","An-Nahl","Al-Isra","Al-Kahf","Maryam","Ta-Ha",
            "Al-Anbiya","Al-Hajj","Al-Mu'minun","An-Nur","Al-Furqan","Ash-Shu'ara","An-Naml","Al-Qasas","Al-Ankabut","Ar-Rum",
            "Luqman","As-Sajdah","Al-Ahzab","Saba","Fatir","Ya-Sin","As-Saffat","Sad","Az-Zumar","Ghafir",
            "Fussilat","Ash-Shura","Az-Zukhruf","Ad-Dukhan","Al-Jathiyah","Al-Ahqaf","Muhammad","Al-Fath","Al-Hujurat","Qaf",
            "Adh-Dhariyat","At-Tur","An-Najm","Al-Qamar","Ar-Rahman","Al-Waqi'ah","Al-Hadid","Al-Mujadilah","Al-Hashr","Al-Mumtahanah",
            "As-Saff","Al-Jumu'ah","Al-Munafiqun","At-Taghabun","At-Talaq","At-Tahrim","Al-Mulk","Al-Qalam","Al-Haqqah","Al-Ma'arij",
            "Nuh","Al-Jinn","Al-Muzzammil","Al-Muddaththir","Al-Qiyamah","Al-Insan","Al-Mursalat","An-Naba","An-Nazi'at","Abasa",
            "At-Takwir","Al-Infitar","Al-Mutaffifin","Al-Inshiqaq","Al-Buruj","At-Tariq","Al-A'la","Al-Ghashiyah","Al-Fajr","Al-Balad",
            "Ash-Shams","Al-Layl","Ad-Duha","Ash-Sharh","At-Tin","Al-Alaq","Al-Qadr","Al-Bayyinah","Az-Zalzalah","Al-Adiyat",
            "Al-Qari'ah","At-Takathur","Al-Asr","Al-Humazah","Al-Fil","Quraysh","Al-Ma'un","Al-Kawthar","Al-Kafirun","An-Nasr",
            "Al-Masad","Al-Ikhlas","Al-Falaq","An-Nas"
        )
        val arabic = listOf(
            "الفاتحة","البقرة","آل عمران","النساء","المائدة","الأنعام","الأعراف","الأنفال","التوبة","يونس",
            "هود","يوسف","الرعد","إبراهيم","الحجر","النحل","الإسراء","الكهف","مريم","طه",
            "الأنبياء","الحج","المؤمنون","النور","الفرقان","الشعراء","النمل","القصص","العنكبوت","الروم",
            "لقمان","السجدة","الأحزاب","سبأ","فاطر","يس","الصافات","ص","الزمر","غافر",
            "فصلت","الشورى","الزخرف","الدخان","الجاثية","الأحقاف","محمد","الفتح","الحجرات","ق",
            "الذاريات","الطور","النجم","القمر","الرحمن","الواقعة","الحديد","المجادلة","الحشر","الممتحنة",
            "الصف","الجمعة","المنافقون","التغابن","الطلاق","التحريم","الملك","القلم","الحاقة","المعارج",
            "نوح","الجن","المزمل","المدثر","القيامة","الإنسان","المرسلات","النبأ","النازعات","عبس",
            "التكوير","الانفطار","المطففين","الانشقاق","البروج","الطارق","الأعلى","الغاشية","الفجر","البلد",
            "الشمس","الليل","الضحى","الشرح","التين","العلق","القدر","البينة","الزلزلة","العاديات",
            "القارعة","التكاثر","العصر","الهمزة","الفيل","قريش","الماعون","الكوثر","الكافرون","النصر",
            "المسد","الإخلاص","الفلق","الناس"
        )
        val index = number - 1
        if (index !in 0..113) return "غير معروفة"
        return when (language) {
            "en" -> english[index]
            "ar" -> arabic[index]
            else -> persian[index]
        }
    }

    private fun loadDailyVerse(arabicView: TextView, translationView: TextView, referenceView: TextView) {
        val coords = dailyVerseCoordinates()
        val verse = offlineVerse(coords.first, coords.second)
        if (verse == null) {
            arabicView.text = "دادهٔ آیهٔ امروز در دسترس نیست"
            translationView.visibility = View.GONE
            return
        }
        val arabic = verse.optString("text")
        val translation = offlineTranslationMap().optString(coords.first.toString() + ":" + coords.second)
        val reference = surahName(coords.first) + " • آیه " + coords.second
        val tickerText = listOf(arabic, translation, reference).filter { it.isNotBlank() }.joinToString("     ◈     ")
        arabicView.text = persianDigits(tickerText)
        arabicView.setHorizontallyScrolling(true)
        arabicView.layoutParams = FrameLayout.LayoutParams(
            kotlin.math.ceil(arabicView.paint.measureText(tickerText)).toInt() + dp(28),
            dp(34), Gravity.CENTER_VERTICAL
        )
        arabicView.requestLayout()
        translationView.text = translation
        referenceView.text = reference
        translationView.visibility = View.GONE
    }

    private fun appVersionName(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "نامشخص"
    } catch (_: Exception) { "نامشخص" }

    private fun loadLalezar(): Typeface =
        Typeface.createFromAsset(assets, "fonts/Lalezar-Regular.ttf")

    private data class Tile(val title: String, val symbol: String, val subtitle: String)

    private fun showLanguagePicker() {
        val labels = arrayOf("فارسی", "English", "العربية")
        val codes = arrayOf("fa", "en", "ar")
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(18))
            background = rounded(white, 24, Color.rgb(218, 230, 242))
        }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(18), dp(16), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(7, 48, 112), Color.rgb(20, 119, 207), Color.rgb(8, 75, 151))).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), gold)
            }
        }
        hero.addView(globeIconView(dp(42)), LinearLayout.LayoutParams(dp(42), dp(42)).apply { gravity = Gravity.CENTER })
        hero.addView(label(tr("زبان دلخواهتان را انتخاب کنید", "Choose your language", "اختر لغتك المفضلة"), 17f, white, true), match())
        hero.addView(label(tr("رابط کاربری زادالمعاد", "Zad Al-Maad interface", "واجهة زاد المعاد"), 10f, Color.rgb(220, 237, 255)), match())
        panel.addView(hero, match())
        panel.addView(label(tr("زبان برنامه", "App language", "لغة التطبيق"), 14f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(16), 0, dp(10))
        }, match())
        val dialog = AlertDialog.Builder(this).setView(panel).create()
        codes.forEachIndexed { index, code ->
            val active = code == language
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(15), dp(13), dp(15), dp(13))
                background = rounded(if (active) Color.rgb(232, 244, 255) else Color.rgb(247, 249, 252),
                    15, if (active) blue else Color.rgb(230, 236, 243))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    dialog.dismiss()
                    if (code != language) {
                        language = code
                        getSharedPreferences("app_settings", MODE_PRIVATE).edit().putString("language", language).apply()
                        recreate()
                    }
                }
            }
            row.addView(label(if (index == 0) "ف" else if (index == 1) "A" else "ع", 20f, gold, true),
                LinearLayout.LayoutParams(dp(38), dp(38)))
            row.addView(label(labels[index], 15f, navy, true).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
            }, LinearLayout.LayoutParams(0, dp(38), 1f))
            row.addView(label(if (active) "✓" else "", 19f, blue, true))
            panel.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58)).apply {
                topMargin = dp(7)
            })
        }
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.88f).toInt(), -2)
    }

    private fun recordUsage(section: String) {
        usagePrefs.edit().putInt(section, usagePrefs.getInt(section, 0) + 1).putLong("last_" + section, System.currentTimeMillis()).apply()
    }

    private fun smartReminderMessage(): String {
        val sections = listOf("quran", "tafsir", "prayers", "worship", "calendar", "dhikr")
        val counts = sections.associateWith { usagePrefs.getInt(it, 0) }
        if (counts.values.sum() == 0) return tr(
            "برای شروع یک عادت زیبا، امروز چند آیه تلاوت کنید و سپس یک ذکر کوتاه بخوانید.",
            "Begin a meaningful routine: read a few verses today, then pause for a short remembrance.",
            "ابدأ عادة جميلة اليوم بتلاوة آيات قليلة ثم ذكر قصير."
        )
        val mostUsed = counts.maxByOrNull { it.value }?.key ?: "quran"
        val leastUsed = sections.filter { it != mostUsed }.minByOrNull { counts[it] ?: 0 } ?: "dhikr"
        val suggestions = mapOf(
            "quran" to tr("امروز پس از تلاوت قرآن، چند دقیقه را به تدبر در ترجمه آیات اختصاص دهید.", "After Quran reading, spend a few minutes reflecting on the translation.", "بعد تلاوة القرآن، خصص دقائق للتدبر في معاني الآيات."),
            "tafsir" to tr("مطالعه ترجمه را با تلاوت چند آیه و یک ذکر آرام‌بخش همراه کنید.", "Balance your study with a few verses and a calming remembrance.", "وازن دراستك بتلاوة آيات وذكر يبعث الطمأنينة."),
            "prayers" to tr("در کنار دعاها، امروز زمانی کوتاه برای تلاوت قرآن در نظر بگیرید.", "Alongside your prayers, make a little time for Quran recitation.", "إلى جانب الأدعية، خصص وقتاً قصيراً لتلاوة القرآن."),
            "worship" to tr("دانسته‌های عبادی را با یک دعای کوتاه و ذکر روزانه همراه کنید.", "Pair your worship learning with a short supplication and daily dhikr.", "رافق تعلم العبادات بدعاء قصير وذكر يومي."),
            "calendar" to tr("تقویم را دنبال می‌کنید؛ مناسبت روز را ببینید و با یک دعا گرامی بدارید.", "You visit the calendar often; check today’s occasion and mark it with a prayer.", "تابع التقويم باستمرار؛ تعرف على مناسبة اليوم وأحيها بالدعاء."),
            "dhikr" to tr("ذکر را به‌خوبی دنبال می‌کنید؛ امروز چند آیه هم تلاوت کنید.", "You keep up with dhikr; add a few Quran verses today.", "تحافظ على الذكر؛ أضف تلاوة بعض الآيات اليوم.")
        )
        val prefix = when (leastUsed) {
            "quran" -> tr("پیشنهاد تازه: ", "A gentle suggestion: ", "اقتراح لطيف: ")
            "tafsir" -> tr("برای تنوع: ", "For variety: ", "للتنويع: ")
            "prayers" -> tr("یک گام معنوی دیگر: ", "One more spiritual step: ", "خطوة إيمانية أخرى: ")
            "worship" -> tr("پیشنهاد امروز: ", "Today’s suggestion: ", "اقتراح اليوم: ")
            "calendar" -> tr("یادآوری شخصی: ", "A personal reminder: ", "تذكير شخصي: ")
            else -> tr("برای تعادل برنامه: ", "To balance your routine: ", "لتوازن وردك: ")
        }
        return prefix + (suggestions[mostUsed] ?: suggestions["quran"]!!)
    }

    private fun showSettingsPage() {
        showingQuickAccessPage = true
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), 0)
            setBackgroundColor(canvas)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = FrameLayout(this)
        top.addView(label(tr("تنظیمات", "Settings", "الإعدادات"), 20f, navy, true),
            FrameLayout.LayoutParams(-1, dp(46), Gravity.CENTER))
        root.addView(top, match())
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(16), 0, dp(12))
        }
        val themeCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(Color.WHITE, 18, Color.rgb(225, 233, 243))
            elevation = dp(2).toFloat()
        }
        themeCard.addView(label(tr("نمایش روشن و تاریک", "Light and dark appearance", "المظهر الفاتح والداكن"), 13f, ink, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        themeCard.addView(themeToggleButton(), LinearLayout.LayoutParams(dp(48), dp(48)))
        content.addView(themeCard, match().apply { bottomMargin = dp(12) })
        val languageCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(Color.WHITE, 18, Color.rgb(225, 233, 243))
            elevation = dp(2).toFloat()
        }
        languageCard.addView(label(tr("زبان برنامه", "App language", "لغة التطبيق"), 13f, ink, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        languageCard.addView(languageToggleButton(), LinearLayout.LayoutParams(dp(48), dp(48)))
        content.addView(languageCard, match())
        val notificationCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(Color.WHITE, 18, Color.rgb(225, 233, 243))
            elevation = dp(2).toFloat()
            isClickable = true
            setOnClickListener { NotificationAppearance.showSettings(this@MainActivity) }
        }
        notificationCard.addView(label("ظاهر اعلان‌ها", 13f, ink, true), match())
        notificationCard.addView(label("تنظیم جداگانه فونت، اندازه و رنگ تقویم و یادآور", 10f, muted).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(5), 0, 0)
        }, match())
        content.addView(notificationCard, match().apply { topMargin = dp(12) })
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(createBottomNavigation("settings"), LinearLayout.LayoutParams(-1, dp(76)).apply { marginStart = -dp(2); marginEnd = -dp(2) })
        setContentView(root)
    }

    private fun showAboutPage() {
        showingQuickAccessPage = true
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(14), dp(18), 0); setBackgroundColor(canvas); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val top = FrameLayout(this)
        val back = label("‹  " + tr("بازگشت", "Back", "رجوع"), 14f, navy, true).apply { setPadding(dp(10), dp(8), dp(10), dp(8)); isClickable = true; setOnClickListener { showingQuickAccessPage = false; showHome() } }
        top.addView(back, FrameLayout.LayoutParams(-2, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(tr("درباره ما", "About us", "من نحن"), 20f, navy, true), FrameLayout.LayoutParams(-1, dp(44), Gravity.CENTER))
        root.addView(top, match())
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(24)) }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(20), dp(26), dp(20), dp(24))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(6,43,102), Color.rgb(18,111,201), Color.rgb(8,72,148))).apply { cornerRadius = dp(26).toFloat(); setStroke(dp(1), gold) }
            elevation = dp(5).toFloat()
        }
        hero.addView(label("✧", 34f, Color.rgb(255,224,153), true), match())
        hero.addView(label("زادالمعاد", 28f, white, true).apply { typeface = loadLalezar() }, match())
        hero.addView(label(tr("همراه معنوی زندگی", "Your spiritual companion", "رفيقك الروحي"), 13f, Color.rgb(230,242,255)), match())
        hero.addView(label(tr("روایتی از ایمان، اندیشه و همراهی", "A journey of faith, reflection and companionship", "رحلة إيمان وتأمل ورفقة"), 10f, Color.rgb(255,226,164)), match())
        content.addView(hero, match())
        content.addView(label(tr("داستان شکل‌گیری زادالمعاد", "The story of Zad Al-Maad", "قصة زاد المعاد"), 16f, navy, true).apply { gravity = Gravity.RIGHT; setPadding(0, dp(20), 0, dp(10)) }, match())
        val story = listOf(
            "زادالمعاد با یک ایده ساده شکل گرفت: فراهم کردن همراهی معنوی و دسترسی آسان به محتوای ارزشمند دینی در زندگی روزمره.",
            "هدف این بود که قرآن، دعاها، اذکار، مناسبت‌ها و راهنمای عبادات در محیطی منظم و خوش‌ساخت کنار یکدیگر قرار بگیرند.",
            "این برنامه برای کوتاه‌تر کردن فاصله میان علاقه‌مندان به معارف اسلامی و منابع کاربردی و قابل استفاده طراحی شد.",
            "سادگی در دسترسی، خوانایی متن‌ها و آرامش بصری از اصول مهم طراحی زادالمعاد بوده‌اند.",
            "در مسیر ساخت، تلاش شد تجربه‌ای فراهم شود که هم برای استفاده روزانه مناسب باشد و هم مسیر رشد و یادگیری را آسان کند.",
            "تقویم شمسی و قمری، آیه روز و ابزارهای یادآوری، برای پیوند دادن زمان روزمره با لحظه‌های معنوی در نظر گرفته شده‌اند.",
            "پشت این تجربه، ماه‌ها تلاش شبانه‌روزی، آزمون، بازبینی و بهبود مستمر قرار دارد.",
            "این مسیر چندماهه با پیگیری و کوشش سپهر جهانبخش پیش رفته تا ایده اولیه به محصولی قابل استفاده تبدیل شود.",
            "زادالمعاد همچنان با نگاه به بازخورد کاربران و نیازهای واقعی آنان توسعه پیدا می‌کند.",
            "امید ما این است که این برنامه همراهی کوچک اما ماندگار برای لحظه‌های تلاوت، دعا، یاد خدا و آرامش شما باشد."
        )
        story.forEachIndexed { index, paragraph ->
            val card = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(12), dp(12), dp(12)); background = rounded(white, 15, Color.rgb(228,235,242)); elevation = dp(1).toFloat() }
            card.addView(label(persianDigits((index + 1).toString()), 13f, gold, true), LinearLayout.LayoutParams(dp(30), -1))
            card.addView(label(paragraph, 14f, ink).apply {
                gravity = Gravity.RIGHT
                setLineSpacing(dp(4).toFloat(), 1.05f)
                typeface = loadSahel()
                includeFontPadding = true
            }, LinearLayout.LayoutParams(0, -2, 1f))
            content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        content.addView(label(tr("با سپاس از همراهی شما", "Thank you for being part of our journey", "شكراً لكونكم جزءاً من رحلتنا"), 13f, navy, true).apply { setPadding(0, dp(14), 0, dp(10)) }, match())
        content.addView(label("سپهر جهانبخش", 15f, gold, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(2), 0, dp(8)); typeface = loadLalezar() }, match())
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(createBottomNavigation("about"), LinearLayout.LayoutParams(-1, dp(76)).apply { marginStart = -dp(2); marginEnd = -dp(2) })
        setContentView(root)
    }

    private fun showCalendarPage() {
        showingQuickAccessPage = true
        recordUsage("calendar")
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), 0); setBackgroundColor(canvas); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val top = FrameLayout(this)
        val back = label("‹  " + tr("بازگشت", "Back", "رجوع"), 14f, navy, true).apply {
            setPadding(dp(10), dp(8), dp(10), dp(8)); isClickable = true
            setOnClickListener { showingQuickAccessPage = false; showHome() }
        }
        top.addView(back, FrameLayout.LayoutParams(-2, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(tr("تقویم و مناسبت‌ها", "Calendar & occasions", "التقويم والمناسبات"), 19f, navy, true), FrameLayout.LayoutParams(-1, dp(44), Gravity.CENTER))
        root.addView(top, match())
        if (Build.VERSION.SDK_INT < 24) {
            root.addView(label(tr("برای نمایش تقویم ترکیبی، اندروید ۷ یا بالاتر لازم است.", "Android 7 or later is required.", "يلزم أندرويد ٧ أو أحدث."), 14f, ink), match())
            root.addView(createBottomNavigation("calendar"), LinearLayout.LayoutParams(-1, dp(76)))
            setContentView(root); return
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(20)) }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(createBottomNavigation("calendar"), LinearLayout.LayoutParams(-1, dp(76)))
        val solarNames = arrayOf("فروردین","اردیبهشت","خرداد","تیر","مرداد","شهریور","مهر","آبان","آذر","دی","بهمن","اسفند")
        val lunarNames = arrayOf("محرم","صفر","ربیع‌الاول","ربیع‌الثانی","جمادی‌الاول","جمادی‌الثانی","رجب","شعبان","رمضان","شوال","ذیقعده","ذیحجه")
        val solarLocale = android.icu.util.ULocale("fa_IR@calendar=persian")
        val lunarLocale = android.icu.util.ULocale("ar_SA@calendar=islamic-umalqura")
        val today = java.util.Date()
        val offset = intArrayOf(0)
        var selectedDate = today
        val reminders = getSharedPreferences("calendar_reminders", MODE_PRIVATE)
        fun key(date: java.util.Date) = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(date)
        fun eventEntries(date: java.util.Date): List<JSONObject> {
            val p = android.icu.util.Calendar.getInstance(solarLocale).apply { time = date }
            val eventKey = String.format(
                java.util.Locale.US, "%04d-%02d-%02d",
                p.get(android.icu.util.Calendar.YEAR),
                p.get(android.icu.util.Calendar.MONTH) + 1,
                p.get(android.icu.util.Calendar.DAY_OF_MONTH)
            )
            val yearData = officialCalendarEvents.optJSONObject("years")
                ?.optJSONObject(p.get(android.icu.util.Calendar.YEAR).toString())
                ?: return emptyList()
            val entries = yearData.optJSONArray(eventKey) ?: return emptyList()
            return (0 until entries.length()).mapNotNull { entries.optJSONObject(it) }
        }
        fun renderMonth() {
            content.removeAllViews()
            val monthCal = android.icu.util.Calendar.getInstance(solarLocale).apply {
                time = today; set(android.icu.util.Calendar.DAY_OF_MONTH, 1); add(android.icu.util.Calendar.MONTH, offset[0])
            }
            val month = monthCal.get(android.icu.util.Calendar.MONTH)
            val year = monthCal.get(android.icu.util.Calendar.YEAR)
            val chosenSolar = android.icu.util.Calendar.getInstance(solarLocale).apply { time = selectedDate }
            val chosenLunar = android.icu.util.Calendar.getInstance(lunarLocale).apply { time = selectedDate }
            val hero = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(16), dp(14), dp(16), dp(14))
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(7,48,112), Color.rgb(20,119,207), Color.rgb(8,75,151))).apply { cornerRadius = dp(22).toFloat(); setStroke(dp(1), gold) }
                elevation = dp(4).toFloat()
            }
            hero.addView(label(tr("تاریخ انتخاب‌شده", "Selected date", "التاريخ المحدد"), 11f, Color.rgb(224,239,255)), match())
            hero.addView(label(persianDigits(chosenSolar.get(android.icu.util.Calendar.DAY_OF_MONTH).toString()) + " " + solarNames[chosenSolar.get(android.icu.util.Calendar.MONTH)] + " " + persianDigits(chosenSolar.get(android.icu.util.Calendar.YEAR).toString()), 20f, white, true), match())
            hero.addView(label(persianDigits(chosenLunar.get(android.icu.util.Calendar.DAY_OF_MONTH).toString()) + " " + lunarNames[chosenLunar.get(android.icu.util.Calendar.MONTH).coerceIn(0,11)] + " " + persianDigits(chosenLunar.get(android.icu.util.Calendar.YEAR).toString()) + " هـ", 13f, Color.rgb(255,226,164), true), match())
            content.addView(hero, match())
            val monthBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(0, dp(12), 0, dp(7)) }
            fun arrow(symbol: String, delta: Int) = label(symbol, 24f, navy, true).apply {
                background = rounded(white, 13, Color.rgb(224,232,241)); isClickable = true; setPadding(dp(12), dp(5), dp(12), dp(5))
                setOnClickListener { offset[0] += delta; renderMonth() }
            }
            monthBar.addView(arrow("›", 1), LinearLayout.LayoutParams(dp(46), dp(40)))
            monthBar.addView(label(solarNames[month] + " " + persianDigits(year.toString()), 16f, navy, true), LinearLayout.LayoutParams(0, dp(40), 1f))
            monthBar.addView(arrow("‹", -1), LinearLayout.LayoutParams(dp(46), dp(40)))
            content.addView(monthBar, match())
            val weekdays = arrayOf("ش","ی","د","س","چ","پ","ج")
            val weekRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            weekdays.forEachIndexed { index, dayName -> weekRow.addView(label(dayName, 11f, if (index == 6) Color.rgb(177,65,65) else muted, true), LinearLayout.LayoutParams(0, dp(30), 1f)) }
            content.addView(weekRow, match())
            val first = (monthCal.get(android.icu.util.Calendar.DAY_OF_WEEK) - android.icu.util.Calendar.SATURDAY + 7) % 7
            val days = monthCal.getActualMaximum(android.icu.util.Calendar.DAY_OF_MONTH)
            val cells = ((first + days + 6) / 7) * 7
            var day = 1
            for (week in 0 until cells / 7) {
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
                for (col in 0..6) {
                    val idx = week * 7 + col
                    val cell: View = if (idx < first || day > days) label("", 12f, muted) else {
                        val n = day++
                        val dcal = monthCal.clone() as android.icu.util.Calendar
                        dcal.set(android.icu.util.Calendar.DAY_OF_MONTH, n)
                        val d = dcal.time
                        val lunar = android.icu.util.Calendar.getInstance(lunarLocale).apply { time = d }
                        val selected = key(d) == key(selectedDate)
                        val todayCell = key(d) == key(today)
                        val hasReminder = !reminders.getString(key(d), "").isNullOrBlank()
                        val dayEvents = eventEntries(d)
                        val hasHoliday = dayEvents.any { it.optString("type") == "holiday" }
                        val isFriday = dcal.get(android.icu.util.Calendar.DAY_OF_WEEK) == android.icu.util.Calendar.FRIDAY
                        val isRedDay = hasHoliday || isFriday
                        LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(0, dp(3), 0, dp(3))
                            background = rounded(if (isRedDay) Color.rgb(190, 54, 59) else if (selected) Color.rgb(222,239,255) else white, 10, if (isRedDay) Color.rgb(166, 38, 44) else if (selected) blue else if (todayCell) gold else Color.rgb(232,237,243))
                            isClickable = true
                            addView(label(persianDigits(n.toString()), 14f, if (isRedDay) Color.WHITE else if (selected) blue else ink, true), match())
                            addView(label(persianDigits(lunar.get(android.icu.util.Calendar.DAY_OF_MONTH).toString()), 9f, muted), match())
                            if (hasReminder || dayEvents.isNotEmpty()) addView(View(this@MainActivity).apply {
                                background = rounded(if (isRedDay) Color.rgb(255, 224, 224) else if (hasReminder) gold else blue, 3)
                            }, LinearLayout.LayoutParams(dp(16), dp(2)))
                            setOnClickListener { selectedDate = d; renderMonth() }
                        }
                    }
                    row.addView(cell, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(2); marginEnd = dp(2); bottomMargin = dp(3) })
                }
                content.addView(row, match())
            }
            content.addView(label(tr("عدد بزرگ: شمسی  •  عدد کوچک: قمری  •  آبی: مناسبت  •  قرمز: تعطیل رسمی  •  طلایی: یادآور", "Large: Solar  •  Small: lunar  •  Blue: occasion  •  Red: holiday  •  Gold: reminder", "الكبير: شمسي  •  الصغير: هجري  •  الأزرق: مناسبة  •  الأحمر: عطلة  •  الذهبي: تذكير"), 9f, muted).apply { gravity = Gravity.CENTER; setPadding(0, dp(7), 0, dp(10)) }, match())
            val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(13), dp(14), dp(13)); background = rounded(white, 18, Color.rgb(225,233,241)) }
            panel.addView(label(tr("مناسبت‌ها و یادآوری روز", "Daily occasions & reminder", "مناسبات وتذكير اليوم"), 14f, navy, true).apply { gravity = Gravity.RIGHT }, match())
            val todaysEvents = eventEntries(selectedDate)
            val saved = reminders.getString(key(selectedDate), "") ?: ""
            if (todaysEvents.isEmpty() && saved.isBlank()) panel.addView(label(tr("مناسبتی برای این روز ثبت نشده است.", "No occasion is listed for this date.", "لا توجد مناسبة مدرجة لهذا اليوم."), 11f, muted).apply { gravity = Gravity.RIGHT; setPadding(0, dp(9), 0, 0) }, match())
            todaysEvents.forEach { event ->
                val holiday = event.optString("type") == "holiday"
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    setPadding(0, dp(8), 0, 0)
                }
                val selectedCalendar = android.icu.util.Calendar.getInstance(solarLocale).apply { time = selectedDate }
                val selectedIsFriday = selectedCalendar.get(android.icu.util.Calendar.DAY_OF_WEEK) == android.icu.util.Calendar.FRIDAY
                val redEvent = holiday || selectedIsFriday
                row.addView(label(if (holiday) "تعطیل رسمی" else if (selectedIsFriday) "جمعه" else "مناسبت", 9f,
                    if (redEvent) Color.rgb(177, 65, 65) else blue, true).apply {
                    background = rounded(if (redEvent) Color.rgb(255, 239, 239) else blueLight, 8)
                    setPadding(dp(8), dp(5), dp(8), dp(5))
                }, LinearLayout.LayoutParams(-2, -2))
                row.addView(label(event.optString("title"), 11f, if (redEvent) Color.rgb(177, 65, 65) else ink, true).apply {
                    gravity = Gravity.RIGHT
                    setLineSpacing(dp(2).toFloat(), 1.0f)
                    setPadding(dp(8), 0, 0, 0)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                panel.addView(row, match())
            }
            if (saved.isNotBlank()) panel.addView(label("◷  " + saved, 12f, blue, true).apply { gravity = Gravity.RIGHT; setPadding(0, dp(8), 0, 0) }, match())
            val add = label((if (saved.isBlank()) "＋  " else "✎  ") + tr("ثبت یا ویرایش یادآوری", "Add or edit reminder", "إضافة أو تعديل تذكير"), 12f, blue, true).apply {
                background = rounded(Color.rgb(235,246,255), 13, Color.rgb(202,225,246)); setPadding(dp(12), dp(12), dp(12), dp(12)); isClickable = true
                setOnClickListener {
                    val dialogPanel = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(20), dp(18), dp(20), dp(16))
                        background = rounded(white, 24, Color.rgb(224, 232, 241))
                    }
                    val dialogHero = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        setPadding(dp(14), dp(17), dp(14), dp(17))
                        background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.rgb(7, 48, 112), Color.rgb(20, 119, 207))).apply {
                            cornerRadius = dp(19).toFloat()
                            setStroke(dp(1), gold)
                        }
                    }
                    dialogHero.addView(label("◷", 28f, Color.rgb(255, 226, 164), true), match())
                    dialogHero.addView(label(tr("یادآوری روزانه شما", "Your personal reminder", "تذكيرك الشخصي"), 17f, white, true).apply {
                        typeface = loadSahel()
                    }, match())
                    val solarForDialog = android.icu.util.Calendar.getInstance(solarLocale).apply { time = selectedDate }
                    val dateTitle = persianDigits(solarForDialog.get(android.icu.util.Calendar.DAY_OF_MONTH).toString()) + " " +
                        solarNames[solarForDialog.get(android.icu.util.Calendar.MONTH)] + " " +
                        persianDigits(solarForDialog.get(android.icu.util.Calendar.YEAR).toString())
                    dialogHero.addView(label(dateTitle, 12f, Color.rgb(230, 242, 255)), match())
                    dialogPanel.addView(dialogHero, match())
                    dialogPanel.addView(label(tr("متن یادآوری", "Reminder text", "نص التذكير"), 14f, navy, true).apply {
                        gravity = Gravity.RIGHT
                        typeface = loadSahel()
                        setPadding(0, dp(17), 0, dp(8))
                    }, match())
                    val input = EditText(this@MainActivity).apply {
                        setText(saved)
                        hint = tr("برای این روز یادداشتی بنویسید...", "Write a note for this day...", "اكتب ملاحظة لهذا اليوم...")
                        minLines = 3
                        maxLines = 5
                        textSize = 15f
                        gravity = Gravity.TOP or Gravity.RIGHT
                        setTextColor(ink)
                        setHintTextColor(muted)
                        typeface = loadSahel()
                        setPadding(dp(14), dp(13), dp(14), dp(13))
                        background = rounded(Color.rgb(246, 250, 254), 15, Color.rgb(210, 225, 239))
                    }
                    dialogPanel.addView(input, LinearLayout.LayoutParams(-1, -2))
                    dialogPanel.addView(label(tr("یادآوری فقط روی همین دستگاه ذخیره می‌شود.", "This reminder is saved on this device only.", "يُحفظ هذا التذكير على هذا الجهاز فقط."), 10f, muted).apply {
                        gravity = Gravity.RIGHT
                        setPadding(0, dp(9), 0, 0)
                    }, match())
                    val reminderDialog = AlertDialog.Builder(this@MainActivity)
                        .setView(dialogPanel)
                        .setPositiveButton(tr("ذخیره یادآوری", "Save reminder", "حفظ التذكير")) { _, _ ->
                            val value = input.text.toString().trim()
                            if (value.isBlank()) reminders.edit().remove(key(selectedDate)).apply()
                            else reminders.edit().putString(key(selectedDate), value).apply()
                            CalendarDateNotification.schedule(this@MainActivity)
                            renderMonth()
                        }
                        .setNegativeButton(if (saved.isNotBlank()) tr("حذف", "Delete", "حذف") else tr("انصراف", "Cancel", "إلغاء")) { _, _ ->
                            if (saved.isNotBlank()) {
                                reminders.edit().remove(key(selectedDate)).apply()
                                CalendarDateNotification.schedule(this@MainActivity)
                                renderMonth()
                            }
                        }
                        .create()
                    reminderDialog.setOnShowListener {
                        reminderDialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(blue)
                        reminderDialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(if (saved.isNotBlank()) Color.rgb(190, 65, 65) else muted)
                    }
                    reminderDialog.show()
                }
            }
            panel.addView(add, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
            content.addView(panel, match())

            val monthEvents = mutableListOf<Pair<java.util.Date, JSONObject>>()
            for (dayNumber in 1..days) {
                val eventDate = (monthCal.clone() as android.icu.util.Calendar).apply {
                    set(android.icu.util.Calendar.DAY_OF_MONTH, dayNumber)
                }.time
                eventEntries(eventDate).forEach { monthEvents.add(eventDate to it) }
            }
            val monthPanel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(13), dp(14), dp(13))
                background = rounded(white, 18, Color.rgb(225,233,241))
            }
            monthPanel.addView(label(tr("فهرست مناسبت‌های این ماه", "This month's occasions", "مناسبات هذا الشهر"), 14f, navy, true).apply {
                gravity = Gravity.RIGHT
            }, match())
            if (monthEvents.isEmpty()) {
                monthPanel.addView(label(
                    tr("برای این سال، دادهٔ رسمی این ماه در برنامه موجود نیست؛ از نمایش مناسبت حدسی خودداری شده است.",
                       "No official data for this month is bundled; estimated occasions are not shown.",
                       "لا تتوفر بيانات رسمية لهذا الشهر؛ لذلك لا تُعرض مناسبات تقديرية."),
                    10f, muted
                ).apply { gravity = Gravity.RIGHT; setPadding(0, dp(8), 0, 0) }, match())
            } else {
                monthEvents.forEach { (eventDate, event) ->
                    val eventCal = android.icu.util.Calendar.getInstance(solarLocale).apply { time = eventDate }
                    val holiday = event.optString("type") == "holiday"
                    val eventRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutDirection = View.LAYOUT_DIRECTION_RTL
                        isClickable = true
                        setPadding(0, dp(8), 0, dp(8))
                        setOnClickListener { selectedDate = eventDate; renderMonth() }
                    }
                    eventRow.addView(label(persianDigits(eventCal.get(android.icu.util.Calendar.DAY_OF_MONTH).toString()), 13f,
                        if (holiday) Color.rgb(177,65,65) else blue, true), LinearLayout.LayoutParams(dp(28), -2))
                    val eventIsFriday = eventCal.get(android.icu.util.Calendar.DAY_OF_WEEK) == android.icu.util.Calendar.FRIDAY
                    eventRow.addView(label(event.optString("title"), 10.5f, if (holiday || eventIsFriday) Color.rgb(177,65,65) else ink).apply {
                        gravity = Gravity.RIGHT
                        setLineSpacing(dp(2).toFloat(), 1.0f)
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                    monthPanel.addView(eventRow, match())
                    monthPanel.addView(View(this).apply { setBackgroundColor(Color.rgb(239,243,248)) },
                        LinearLayout.LayoutParams(-1, dp(1)))
                }
            }
            content.addView(monthPanel, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        }
        renderMonth()
        setContentView(root)
    }

    private fun loadSahel(): Typeface = bodyTypeface

    private fun toast(value: String) {
        Toast.makeText(this, value, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun match() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun rounded(color: Int, radius: Int, stroke: Int? = null) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun westernDigits(value: String): String = value.map { ch ->
        when (ch) {
            '۰' -> '0'; '۱' -> '1'; '۲' -> '2'; '۳' -> '3'; '۴' -> '4'
            '۵' -> '5'; '۶' -> '6'; '۷' -> '7'; '۸' -> '8'; '۹' -> '9'
            '٠' -> '0'; '١' -> '1'; '٢' -> '2'; '٣' -> '3'; '٤' -> '4'
            '٥' -> '5'; '٦' -> '6'; '٧' -> '7'; '٨' -> '8'; '٩' -> '9'
            else -> ch
        }
    }.joinToString("")

    private fun persianDigits(value: String): String {
        if (language != "fa") return value
        val digits = charArrayOf('۰','۱','۲','۳','۴','۵','۶','۷','۸','۹')
        return value.map { ch -> if (ch in '0'..'9') digits[ch - '0'] else ch }.joinToString("")
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = persianDigits(value)
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            setTypeface(if (bold) Typeface.create(bodyTypeface, Typeface.BOLD) else bodyTypeface)
            includeFontPadding = false
        }

    private fun actionIcon(symbol: String, description: String, action: () -> Unit) =
        label(symbol, 24f, white, true).apply {
            contentDescription = description
            gravity = Gravity.CENTER
            background = rounded(Color.argb(35, 255, 255, 255), 24, Color.argb(90, 255, 255, 255))
            isClickable = true
            setOnClickListener { action() }
        }
}

/**
 * Posts one ongoing calendar notification and keeps its daily midnight refresh alarm alive.
 * Notification permission is mandatory; exact-alarm access is optional and an
 * inexact idle-safe fallback is used when Android does not grant it.
 */
internal object CalendarDateNotification {
    private const val CHANNEL_ID = "zad_almaad_daily_calendar"
    private const val NOTIFICATION_ID = 8301
    private const val REMINDER_CHANNEL_ID = "zad_almaad_personal_reminders"
    private const val REQUEST_CODE = 8301
    private const val ACTION_DAILY = "ir.sepehr.zadalmaad.ACTION_DAILY_CALENDAR"

    fun schedule(context: android.content.Context) {
        if (!notificationsAllowed(context)) {
            cancel(context)
            return
        }
        createChannel(context)
        // Each notification channel is independent: disabling the calendar channel
        // must not prevent a personal reminder from being delivered.
        postToday(context)
        postReminder(context)
        val alarmManager = context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
        val pending = alarmPendingIntent(context)
        alarmManager.cancel(pending)
        val now = System.currentTimeMillis()
        val nextMidnight = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            if (timeInMillis <= now) add(java.util.Calendar.DAY_OF_YEAR, 1)
        }
        try {
            if (android.os.Build.VERSION.SDK_INT >= 31 && alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, nextMidnight.timeInMillis, pending)
            } else if (android.os.Build.VERSION.SDK_INT >= 23) {
                alarmManager.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, nextMidnight.timeInMillis, pending)
            } else {
                alarmManager.set(android.app.AlarmManager.RTC_WAKEUP, nextMidnight.timeInMillis, pending)
            }
        } catch (_: SecurityException) {
            if (android.os.Build.VERSION.SDK_INT >= 23)
                alarmManager.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, nextMidnight.timeInMillis, pending)
            else alarmManager.set(android.app.AlarmManager.RTC_WAKEUP, nextMidnight.timeInMillis, pending)
        }
    }

    fun cancel(context: android.content.Context) {
        val alarmManager = context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
        alarmManager.cancel(alarmPendingIntent(context))
        val manager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.cancel(NOTIFICATION_ID)
        manager.cancel(8302)
    }

    private fun notificationsAllowed(context: android.content.Context): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return false
        if (android.os.Build.VERSION.SDK_INT >= 24) {
            val manager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            if (!manager.areNotificationsEnabled()) return false
        }
        return true
    }

    private fun alarmPendingIntent(context: android.content.Context): android.app.PendingIntent {
        val intent = android.content.Intent(context, CalendarDateAlarmReceiver::class.java).setAction(ACTION_DAILY)
        val flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT or
            (if (android.os.Build.VERSION.SDK_INT >= 23) android.app.PendingIntent.FLAG_IMMUTABLE else 0)
        return android.app.PendingIntent.getBroadcast(context, REQUEST_CODE, intent, flags)
    }

    private fun createChannel(context: android.content.Context) {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            val manager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            val channel = android.app.NotificationChannel(
                CHANNEL_ID, "تقویم روزانه زادالمعاد", android.app.NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "نمایش تاریخ شمسی و قمری؛ به‌روزرسانی خودکار هر شب ساعت ۰۰:۰۰"
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
            val reminderChannel = android.app.NotificationChannel(
                REMINDER_CHANNEL_ID, "یادآورهای شخصی زادالمعاد", android.app.NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "یادآوری‌های ثبت‌شده در تقویم زادالمعاد"
                setShowBadge(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            }
            manager.createNotificationChannel(reminderChannel)
        }
    }

    private fun dateLines(): Triple<String, String, String> {
        val today = java.util.Date()
        if (android.os.Build.VERSION.SDK_INT < 24) {
            fun faDigits(value: String): String {
                val persian = charArrayOf('۰','۱','۲','۳','۴','۵','۶','۷','۸','۹')
                return value.map { ch -> if (ch in '0'..'9') persian[ch - '0'] else ch }.joinToString("")
            }
            val weekday = java.text.SimpleDateFormat("EEEE", java.util.Locale("fa", "IR")).format(today)
            val date = faDigits(java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.US).format(today))
            return Triple(weekday, date, "")
        }
        val solarLocale = android.icu.util.ULocale("fa_IR@calendar=persian")
        val lunarLocale = android.icu.util.ULocale("fa_IR@calendar=islamic-umalqura")
        val weekday = android.icu.text.SimpleDateFormat("EEEE", solarLocale).apply {
            timeZone = android.icu.util.TimeZone.getDefault()
        }.format(today)
        val solarDate = android.icu.text.SimpleDateFormat("d MMMM yyyy", solarLocale).apply {
            timeZone = android.icu.util.TimeZone.getDefault()
        }.format(today)
        val lunarDate = android.icu.text.SimpleDateFormat("d MMMM yyyy", lunarLocale).apply {
            timeZone = android.icu.util.TimeZone.getDefault()
        }.format(today)
        fun faDigits(value: String): String {
            val persian = charArrayOf('۰','۱','۲','۳','۴','۵','۶','۷','۸','۹')
            return value.map { ch -> if (ch in '0'..'9') persian[ch - '0'] else ch }.joinToString("")
        }
        return Triple(weekday, faDigits(solarDate), faDigits(lunarDate))
    }

    private fun postToday(context: android.content.Context) {
        if (!notificationsAllowed(context)) return
        val (weekday, solarDate, lunarDate) = dateLines()
        val openApp = android.app.PendingIntent.getActivity(
            context, 8302,
            android.content.Intent(context, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                (if (android.os.Build.VERSION.SDK_INT >= 23) android.app.PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val builder = if (android.os.Build.VERSION.SDK_INT >= 26)
            android.app.Notification.Builder(context, CHANNEL_ID)
        else android.app.Notification.Builder(context)
        // Keep both calendar dates together on one line without calendar labels.
        val details = "$weekday | $solarDate"
        val solarDay = solarDate.substringBefore(" ").trim().ifBlank { solarDate.take(2) }
        // Android small icons are monochrome masks. Keep the day cut out so
        // Android can apply its notification tint consistently.
        val smallIconBitmap = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
        val iconCanvas = android.graphics.Canvas(smallIconBitmap)
        val circlePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = android.graphics.Paint.Style.FILL
        }
        iconCanvas.drawCircle(48f, 48f, 40f, circlePaint)
        val appTypeface = try {
            android.graphics.Typeface.createFromAsset(context.assets, "fonts/Vazirmatn-Bold.ttf")
        } catch (_: Exception) {
            android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        }
        val numberPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.FILL
            typeface = appTypeface
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = if (solarDay.length >= 2) 88f else 92f
            val maxTextExtent = 90f
            val measuredWidth = measureText(solarDay).coerceAtLeast(1f)
            val measuredHeight = (fontMetrics.descent - fontMetrics.ascent).coerceAtLeast(1f)
            textSize *= minOf(1f, maxTextExtent / measuredWidth, maxTextExtent / measuredHeight)
            color = android.graphics.Color.WHITE
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT)
        }
        val metrics = numberPaint.fontMetrics
        val baseline = 48f - (metrics.ascent + metrics.descent) / 2f
        iconCanvas.drawText(solarDay, 48f, baseline, numberPaint)

        // The only visible day badge is the RTL RemoteViews circle on the right.
        val notificationBuilder = builder
        if (android.os.Build.VERSION.SDK_INT < 24) {
            notificationBuilder.setStyle(android.app.Notification.BigTextStyle()
                .setBigContentTitle("زادالمعاد • همراه معنوی شما")
                .bigText(details))
        }
        if (android.os.Build.VERSION.SDK_INT >= 24) {
            val custom = NotificationAppearance.build(context, "calendar", "زادالمعاد • همراه معنوی شما", details, solarDay)
            notificationBuilder.setCustomContentView(custom.compact)
                .setCustomBigContentView(custom.expanded)
                .setStyle(android.app.Notification.DecoratedCustomViewStyle())
        }
        notificationBuilder.setSmallIcon(android.graphics.drawable.Icon.createWithBitmap(smallIconBitmap))
        notificationBuilder.setColor(android.graphics.Color.rgb(17, 103, 207))
            .setContentTitle("زادالمعاد • همراه معنوی شما")
            .setContentText(details)
            
            .setContentIntent(openApp)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(android.app.Notification.CATEGORY_REMINDER)
            .setVisibility(android.app.Notification.VISIBILITY_PUBLIC)
            .setPriority(android.app.Notification.PRIORITY_LOW)
        val notification = notificationBuilder.build()
        val manager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun postReminder(context: android.content.Context) {
        if (!notificationsAllowed(context)) return
        val todayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val reminderText = context.getSharedPreferences("calendar_reminders", android.content.Context.MODE_PRIVATE)
            .getString(todayKey, "").orEmpty().trim()
        val deliveryPrefs = context.getSharedPreferences("notification_delivery", android.content.Context.MODE_PRIVATE)
        if (reminderText.isBlank()) {
            val manager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            manager.cancel(8302)
            deliveryPrefs.edit().remove("last_reminder_signature").apply()
            return
        }
        val deliverySignature = "$todayKey|$reminderText"
        if (deliveryPrefs.getString("last_reminder_signature", "") == deliverySignature) return
        val (_, solarDate, _) = dateLines()
        val day = solarDate.substringBefore(" ").trim().ifBlank { solarDate.take(2) }
        val title = "یادآور شخصی شما"
        val openApp = android.app.PendingIntent.getActivity(
            context, 8303,
            android.content.Intent(context, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                (if (android.os.Build.VERSION.SDK_INT >= 23) android.app.PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val builder = if (android.os.Build.VERSION.SDK_INT >= 26)
            android.app.Notification.Builder(context, REMINDER_CHANNEL_ID)
        else android.app.Notification.Builder(context)
        if (android.os.Build.VERSION.SDK_INT >= 24) {
            val custom = NotificationAppearance.build(context, "reminder", title, reminderText, day)
            builder.setCustomContentView(custom.compact)
                .setCustomBigContentView(custom.expanded)
                .setStyle(android.app.Notification.DecoratedCustomViewStyle())
        }
        val notification = builder
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(reminderText)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(android.app.Notification.CATEGORY_REMINDER)
            .setVisibility(android.app.Notification.VISIBILITY_PRIVATE)
            .setPriority(android.app.Notification.PRIORITY_DEFAULT)
            .build()
        val manager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(8302, notification)
        deliveryPrefs.edit().putString("last_reminder_signature", deliverySignature).apply()
    }
}

class CalendarDateAlarmReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: android.content.Intent?) {
        CalendarDateNotification.schedule(context)
    }
}

class CalendarDateBootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: android.content.Intent?) {
        val action = intent?.action ?: return
        if (action == android.content.Intent.ACTION_BOOT_COMPLETED ||
            action == android.content.Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == android.content.Intent.ACTION_TIME_CHANGED ||
            action == android.content.Intent.ACTION_TIMEZONE_CHANGED ||
            action == android.app.AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED) {
            CalendarDateNotification.schedule(context)
        }
    }
}
