package ir.sepehr.zadalmaad

import android.app.Activity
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
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MainActivity : Activity() {
    private var language: String = "fa"
    private var isDarkTheme: Boolean = false
    private var showingQuickAccessPage: Boolean = false
    private var currentSubPage: String = ""
    private val usagePrefs by lazy { getSharedPreferences("usage_stats", MODE_PRIVATE) }
    private fun tr(fa: String, en: String, ar: String): String = when (language) { "en" -> en; "ar" -> ar; else -> fa }
    private val navy = Color.rgb(9, 48, 112)
    private val blue = Color.rgb(17, 103, 207)
    private val blueLight = Color.rgb(231, 246, 255)
    private val gold = Color.rgb(205, 164, 79)
    private val ink = Color.rgb(34, 49, 67)
    private val muted = Color.rgb(116, 132, 148)
    private val canvas = Color.rgb(244, 250, 253)
    private val white = Color.WHITE
    private val bodyTypeface: Typeface by lazy { Typeface.createFromAsset(assets, "fonts/Sahel-Regular.ttf") }
    private val quranArabicTypeface: Typeface by lazy { Typeface.createFromAsset(assets, "fonts/Amiri-Regular.ttf") }
    private var launchDailyVerseCoordinates: Pair<Int, Int>? = null
    private val offlineQuranData: JSONObject by lazy {
        assets.open("quran_offline.json").bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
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
        // v0.1.66: refined contrast glyph replaces the previous moon/sun artwork.
        // Its split disc communicates appearance settings without using a night symbol.
        val icon = object : View(this) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val cx = width / 2f
                val cy = height / 2f
                val r = dp(8).toFloat()
                paint.style = Paint.Style.FILL
                canvas.save()
                canvas.clipRect(cx - r, cy - r, cx, cy + r)
                canvas.drawCircle(cx, cy, r, paint)
                canvas.restore()
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = dp(2).toFloat()
                canvas.drawCircle(cx, cy, r, paint)
                canvas.drawLine(cx, cy - r + dp(1).toFloat(), cx, cy + r - dp(1).toFloat(), paint)
                paint.strokeWidth = dp(2).toFloat()
                val rayStart = r + dp(2).toFloat()
                val rayEnd = rayStart + dp(2).toFloat()
                canvas.drawLine(cx + dp(1).toFloat(), cy - rayStart, cx + dp(1).toFloat(), cy - rayEnd, paint)
                canvas.drawLine(cx + rayStart, cy - dp(1).toFloat(), cx + rayEnd, cy - dp(1).toFloat(), paint)
                canvas.drawLine(cx + dp(1).toFloat(), cy + rayStart, cx + dp(1).toFloat(), cy + rayEnd, paint)
            }
        }
        button.addView(icon, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
        return button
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
            "stories", "quran", "prayers", "worship", "game" -> {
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
                    Handler(mainLooper).postDelayed({ showHome() }, 1050)
                }
                .start()
        }, 650)
    }

    private fun showHome() {
        window.statusBarColor = navy
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(canvas)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(canvas)
        }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(22))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        // Premium blue identity header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(22))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(8, 61, 143), Color.rgb(20, 119, 218), Color.rgb(7, 77, 157))
            ).apply { cornerRadii = floatArrayOf(0f,0f,0f,0f,dp(26).toFloat(),dp(26).toFloat(),dp(26).toFloat(),dp(26).toFloat()) }
        }

        // Center the brand against the full blue header, independently of the language action.
        val top = FrameLayout(this)
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        brand.addView(label("زادالمعاد", 25f, white, true).apply {
            typeface = Typeface.createFromAsset(assets, "fonts/Lalezar-Regular.ttf")
            gravity = Gravity.CENTER
        })
        brand.addView(label(tr("همراه معنوی زندگی", "Your spiritual companion", "رفيقك الروحي"), 12f, Color.rgb(232, 243, 255)).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            includeFontPadding = false
        })
        top.addView(brand, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ).apply { leftMargin = dp(44); rightMargin = dp(44) })
        top.addView(actionIcon("🌐", tr("تغییر زبان", "Change language", "تغيير اللغة")) { showLanguagePicker() }.apply {
            translationY = -dp(3).toFloat()
        }, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.END or Gravity.CENTER_VERTICAL))
        top.addView(themeToggleButton().apply {
            translationY = -dp(3).toFloat()
        }, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.START or Gravity.CENTER_VERTICAL))
        header.addView(top, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, dp(76)
        ))

        page.addView(header, match())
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

        val reminder = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(255,253,247), Color.rgb(239,247,255))).apply {
                cornerRadius = dp(19).toFloat(); setStroke(dp(1), Color.rgb(224,211,177))
            }
            isClickable = true; isFocusable = true; setOnClickListener { showSmartAssistantChat() }
        }
        reminder.addView(ImageView(this).apply {
            setImageResource(R.drawable.assistant_robot)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = tr("ربات دستیار هوشمند","AI assistant robot","روبوت المساعد الذكي")
        }, LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginStart = dp(10) })
        val assistantCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        assistantCopy.addView(label(tr("دستیار هوشمند زادالمعاد", "Zad Al-Maad AI Assistant", "مساعد زاد المعاد الذكي"), 14f, navy, true).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER }, match())
        assistantCopy.addView(label(tr("برای ورود به فضای گفت‌وگو لمس کنید", "Tap to open the chat space", "اضغط لفتح مساحة المحادثة"), 11f, muted).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; setPadding(0, dp(5), 0, 0) }, match())
        reminder.addView(assistantCopy, LinearLayout.LayoutParams(0, -2, 1f))
        reminder.addView(label("‹", 25f, blue, true), LinearLayout.LayoutParams(dp(24), -2))
        page.addView(reminder, match().apply { bottomMargin = dp(18) })

        page.addView(label(tr("دسترسی سریع", "Quick access", "الوصول السريع"), 17f, ink, true).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(2), 0, dp(2), dp(12))
        }, match())

        val tiles = listOf(
            Tile(tr("قرآن کریم", "Holy Quran", "القرآن الكريم"), "", ""),
            Tile(tr("داستان‌های قرآنی", "Quranic Stories", "القصص القرآني"), "", ""),
            Tile(tr("ادعیه و زیارات", "Prayers & Ziyarat", "الأدعية والزيارات"), "", ""),
            Tile(tr("احکام و عبادات", "Rulings & Worship", "الأحكام والعبادات"), "", ""),
            Tile(tr("تقویم و مناسبت‌ها", "Calendar & Occasions", "التقويم والمناسبات"), "", ""),
            Tile(tr("ذکرشمار", "Dhikr Counter", "عداد الذكر"), "", "")
        )
        val tileGradients = listOf(
            intArrayOf(Color.rgb(7, 48, 105), Color.rgb(18, 105, 174)),
            intArrayOf(Color.rgb(18, 76, 111), Color.rgb(25, 132, 151)),
            intArrayOf(Color.rgb(65, 45, 105), Color.rgb(111, 69, 145)),
            intArrayOf(Color.rgb(103, 61, 38), Color.rgb(155, 101, 48)),
            intArrayOf(Color.rgb(29, 75, 85), Color.rgb(43, 125, 119)),
            intArrayOf(Color.rgb(55, 66, 105), Color.rgb(86, 103, 151))
        )
        tiles.chunked(2).forEachIndexed { rowIndex, pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            pair.forEachIndexed { pairIndex, tile ->
                val tileIndex = rowIndex * 2 + pairIndex
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(10), dp(13), dp(10), dp(12))
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        tileGradients[tileIndex]
                    ).apply {
                        cornerRadius = dp(20).toFloat()
                        setStroke(dp(1), Color.argb(105, 255, 255, 255))
                    }
                    elevation = dp(5).toFloat()
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        val usageKey = when (tile.title) {
                            tr("قرآن کریم", "Holy Quran", "القرآن الكريم") -> "quran"
                            tr("داستان‌های قرآنی", "Quranic Stories", "القصص القرآني") -> "stories"
                            tr("ادعیه و زیارات", "Prayers & Ziyarat", "الأدعية والزيارات") -> "prayers"
                            tr("احکام و عبادات", "Rulings & Worship", "الأحكام والعبادات") -> "worship"
                            tr("تقویم و مناسبت‌ها", "Calendar & Occasions", "التقويم والمناسبات") -> "calendar"
                            else -> "dhikr"
                        }
                        recordUsage(usageKey)
                        if (usageKey == "dhikr") showDhikrCounter()
                        else if (usageKey == "calendar") showCalendarPage()
                        else if (usageKey == "quran") showQuranPage()
                        else if (usageKey == "stories") showQuranicStoriesPage()
                        else if (usageKey == "prayers") showPrayersPage()
                        else if (usageKey == "worship") showWorshipPage()
                        else showQuickAccessPage()
                    }
                }
                card.addView(label(tile.title, 16f, white, true).apply {
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                }, LinearLayout.LayoutParams(-1, -1))
                val p = LinearLayout.LayoutParams(0, dp(92), 1f).apply {
                    marginStart = dp(5); marginEnd = dp(5); bottomMargin = dp(11)
                }
                row.addView(card, p)
            }
            page.addView(row, match())
        }

        page.addView(label(tr("زادالمعاد  •  طراحی توسط سپهر جهانبخش", "Zad Al-Maad • Designed by Sepehr Jahanbakhsh", "زاد المعاد • تصميم سپهر جهانبخش") + "  •  " + tr("نسخه ", "Version ", "الإصدار ") + appVersionName(), 11f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(8))
        }, match())

        scroll.addView(page)
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        // Fixed bottom navigation
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(7), dp(8), dp(7))
            setBackgroundColor(white)
            elevation = dp(12).toFloat()
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        listOf(Triple("home", tr("خانه", "Home", "الرئيسية"), true), Triple("calendar", tr("تقویم", "Calendar", "التقويم"), false),
            Triple("about", tr("درباره ما", "About us", "من نحن"), false), Triple("game", tr("بازی", "Games", "الألعاب"), false)).forEach { item ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                setOnClickListener {
                    if (item.second == tr("تقویم", "Calendar", "التقويم")) {
                        recordUsage("calendar")
                        showCalendarPage()
                    } else if (item.second == tr("درباره ما", "About us", "من نحن")) {
                        showAboutPage()
                    } else if (item.second == tr("بازی", "Games", "الألعاب")) {
                        showGamePage()
                    }
                }
            }
            cell.addView(navigationIcon(item.first), LinearLayout.LayoutParams(dp(30), dp(30)))
            cell.addView(label(item.second, 10f, if (item.third) blue else muted, item.third))
            nav.addView(cell, LinearLayout.LayoutParams(0, dp(52), 1f))
        }
        root.addView(nav, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(66)
        ))
        // Reveal the home screen with a restrained, staggered entrance.
        // The small upward motion and fade create depth without slowing navigation.
        for (index in 0 until page.childCount) {
            page.getChildAt(index).apply {
                alpha = 0f
                translationY = dp(14).toFloat()
            }
        }
        nav.alpha = 0f
        nav.translationY = dp(8).toFloat()
        setContentView(root)
        for (index in 0 until page.childCount) {
            page.getChildAt(index).animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(index * 42L)
                .setDuration(460)
                .setInterpolator(DecelerateInterpolator(1.7f))
                .start()
        }
        nav.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(180)
            .setDuration(420)
            .setInterpolator(DecelerateInterpolator(1.7f))
            .start()
        showReleaseNotes()
    }


    // v0.1.78: compact, colorful 3D-style navigation icons drawn locally.
    // No external image assets or network requests are needed.
    private fun navigationIcon(kind: String): View = object : View(this) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        init { setLayerType(View.LAYER_TYPE_SOFTWARE, null) }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.save()
            canvas.scale(width / 64f, height / 64f)
            fun fill(color: Int, radius: Float = 0f, shadow: Boolean = false) {
                p.shader = null; p.style = Paint.Style.FILL; p.color = color
                p.clearShadowLayer()
                if (shadow) p.setShadowLayer(4f, 1f, 4f, Color.argb(75, 12, 31, 65))
            }
            fun gradient(top: Int, bottom: Int) {
                p.clearShadowLayer(); p.style = Paint.Style.FILL
                p.shader = android.graphics.LinearGradient(8f, 5f, 52f, 58f, top, bottom, android.graphics.Shader.TileMode.CLAMP)
            }
            fun path(points: Array<Pair<Float, Float>>) {
                val shape = Path()
                shape.moveTo(points[0].first, points[0].second)
                for (i in 1 until points.size) shape.lineTo(points[i].first, points[i].second)
                shape.close()
                canvas.drawPath(shape, p)
            }
            // Soft contact shadow anchors each raised icon.
            fill(Color.argb(35, 18, 38, 68))
            canvas.drawOval(9f, 53f, 56f, 62f, p)
            when (kind) {
                "home" -> {
                    gradient(Color.rgb(255, 190, 75), Color.rgb(218, 91, 39)); p.setShadowLayer(4f, 1f, 3f, Color.argb(80,0,0,0))
                    path(arrayOf(8f to 29f, 31f to 8f, 55f to 29f, 49f to 35f, 31f to 19f, 14f to 35f))
                    p.shader = null; p.clearShadowLayer()
                    gradient(Color.rgb(91, 190, 255), Color.rgb(25, 99, 205))
                    path(arrayOf(15f to 30f, 31f to 16f, 48f to 30f, 48f to 50f, 15f to 50f))
                    fill(Color.rgb(15, 67, 145)); canvas.drawRoundRect(27f, 34f, 37f, 50f, 3f, 3f, p)
                    fill(Color.rgb(207, 240, 255)); canvas.drawRoundRect(19f, 34f, 25f, 41f, 1.5f, 1.5f, p)
                    fill(Color.rgb(207, 240, 255)); canvas.drawRoundRect(39f, 34f, 44f, 41f, 1.5f, 1.5f, p)
                    fill(Color.argb(100,255,255,255)); p.style = Paint.Style.STROKE; p.strokeWidth = 2f
                    canvas.drawLine(18f, 31f, 31f, 20f, p); canvas.drawLine(31f,20f,44f,31f,p)
                }
                "calendar" -> {
                    gradient(Color.rgb(255, 117, 112), Color.rgb(185, 43, 71)); p.setShadowLayer(4f,1f,3f,Color.argb(75,0,0,0))
                    canvas.drawRoundRect(9f, 15f, 55f, 54f, 8f, 8f, p)
                    p.shader = null; p.clearShadowLayer()
                    gradient(Color.rgb(255, 222, 125), Color.rgb(239, 145, 55))
                    canvas.drawRoundRect(9f, 12f, 55f, 30f, 7f, 7f, p)
                    fill(Color.rgb(255, 249, 225)); canvas.drawRoundRect(14f, 28f, 50f, 49f, 4f, 4f, p)
                    fill(Color.rgb(211, 69, 76))
                    for (x in listOf(21f,32f,43f)) canvas.drawRoundRect(x-2f, 5f, x+2f, 20f, 2f, 2f, p)
                    for (y in listOf(34f,42f)) for (x in listOf(22f,32f,42f)) {
                        fill(if (x == 32f && y == 42f) Color.rgb(245,157,48) else Color.rgb(111,166,218))
                        canvas.drawRoundRect(x-2.5f,y-2.5f,x+2.5f,y+2.5f,2f,2f,p)
                    }
                    fill(Color.argb(90,255,255,255)); canvas.drawRoundRect(14f,29f,50f,32f,2f,2f,p)
                }
                "about" -> {
                    fill(Color.rgb(15, 73, 139), 0f, true); canvas.drawCircle(32f,32f,25f,p)
                    gradient(Color.rgb(115, 214, 255), Color.rgb(30, 104, 198)); p.setShadowLayer(3f,1f,3f,Color.argb(70,0,0,0))
                    canvas.drawCircle(31f,29f,22f,p)
                    fill(Color.rgb(255, 221, 130)); canvas.drawCircle(31f,29f,15f,p)
                    fill(Color.rgb(32, 99, 166)); canvas.drawCircle(31f,29f,12f,p)
                    fill(Color.WHITE); canvas.drawRoundRect(28.5f,27f,33.5f,39f,2.5f,2.5f,p)
                    canvas.drawCircle(31f,21f,2.8f,p)
                    fill(Color.argb(110,255,255,255)); p.style=Paint.Style.STROKE; p.strokeWidth=2f
                    canvas.drawArc(13f,10f,51f,48f,205f,105f,false,p)
                }
                "game" -> {
                    gradient(Color.rgb(142, 236, 171), Color.rgb(30, 151, 111)); p.setShadowLayer(4f,1f,3f,Color.argb(80,0,0,0))
                    val body = Path().apply {
                        moveTo(18f,20f); quadTo(9f,20f,7f,31f); lineTo(4f,45f); quadTo(3f,55f,13f,54f)
                        lineTo(23f,44f); lineTo(41f,44f); lineTo(51f,54f); quadTo(61f,55f,60f,45f)
                        lineTo(57f,31f); quadTo(55f,20f,46f,20f); close()
                    }
                    canvas.drawPath(body,p); p.shader=null; p.clearShadowLayer()
                    fill(Color.rgb(16, 105, 83)); canvas.drawRoundRect(14f,30f,30f,34f,2f,2f,p); canvas.drawRoundRect(20f,24f,24f,40f,2f,2f,p)
                    fill(Color.rgb(255, 231, 123)); canvas.drawCircle(43f,30f,4f,p)
                    fill(Color.rgb(255, 117, 111)); canvas.drawCircle(50f,37f,3.5f,p)
                    fill(Color.argb(100,255,255,255)); p.style=Paint.Style.STROKE; p.strokeWidth=2f
                    canvas.drawArc(8f,19f,55f,54f,195f,145f,false,p)
                }
            }
            canvas.restore()
        }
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