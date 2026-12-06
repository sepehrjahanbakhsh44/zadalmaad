package ir.sepehr.zadalmaad

import android.app.Activity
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
import android.text.Editable
import android.text.TextWatcher
import android.text.Html
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private var language: String = "fa"
    private var showingQuickAccessPage: Boolean = false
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        language = getSharedPreferences("app_settings", MODE_PRIVATE).getString("language", "fa") ?: "fa"
        window.statusBarColor = navy
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL

        showSplash()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (showingQuickAccessPage) {
            showingQuickAccessPage = false
            showHome()
        } else {
            super.onBackPressed()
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
        }
        content.addView(appIcon, LinearLayout.LayoutParams(dp(116), dp(116)).apply {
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
        window.statusBarColor = Color.rgb(8, 39, 133)
        window.navigationBarColor = Color.rgb(246, 248, 255)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(239, 244, 255))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(Color.rgb(239, 244, 255))
        }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), dp(12))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        // Deep-blue curved brand header inspired by the supplied reference.
        val header = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 28, 112), Color.rgb(8, 65, 190), Color.rgb(16, 104, 221))).apply {
                cornerRadii = floatArrayOf(0f,0f,0f,0f,dp(72).toFloat(),dp(72).toFloat(),dp(72).toFloat(),dp(72).toFloat())
            }
            setPadding(dp(16), dp(8), dp(16), dp(14))
        }
        val headerContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val top = FrameLayout(this)
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        brand.addView(label("زادالمعاد", 29f, white, true).apply {
            typeface = Typeface.createFromAsset(assets, "fonts/Lalezar-Regular.ttf")
            gravity = Gravity.CENTER
            includeFontPadding = false
        })
        brand.addView(label(tr("همراه معنوی زندگی", "Your spiritual companion", "رفيقك الروحي"), 14f,
            Color.rgb(236, 245, 255), true).apply { gravity = Gravity.CENTER })
        top.addView(brand, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER).apply {
            leftMargin = dp(58); rightMargin = dp(58)
        })
        fun headerAction(symbol: String, description: String, action: () -> Unit): View =
            TextView(this).apply {
                text = symbol
                textSize = 25f
                gravity = Gravity.CENTER
                setTextColor(white)
                background = GradientDrawable().apply {
                    setColor(Color.argb(35, 255, 255, 255))
                    cornerRadius = dp(40).toFloat()
                    setStroke(dp(1), Color.argb(120, 160, 205, 255))
                }
                contentDescription = description
                isClickable = true
                isFocusable = true
                setOnClickListener { action() }
            }
        top.addView(headerAction("◎", tr("تنظیمات و زبان", "Settings and language", "الإعدادات واللغة")) { showLanguagePicker() },
            FrameLayout.LayoutParams(dp(42), dp(42), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(headerAction("⌕", tr("جستجو", "Search", "بحث")) { showSearchPopup() },
            FrameLayout.LayoutParams(dp(42), dp(42), Gravity.END or Gravity.CENTER_VERTICAL))
        headerContent.addView(top, LinearLayout.LayoutParams(-1, dp(106)))
        header.addView(headerContent, FrameLayout.LayoutParams(-1, -1))
        page.addView(header, LinearLayout.LayoutParams(-1, dp(173)))

        // Horizontal category shortcuts.
        val categoryScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val categoryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(16), 0, dp(17))
        }
        val categories = listOf(
            Triple("📖", tr("قرآن کریم", "Holy Quran", "القرآن الكريم"), "quran"),
            Triple("🙏", tr("ادعیه", "Prayers", "الأدعية"), "prayers"),
            Triple("📿", tr("اذکار", "Remembrances", "الأذكار"), "dhikr"),
            Triple("▦", tr("مناسبت‌ها", "Occasions", "المناسبات"), "calendar"),
            Triple("🕌", tr("احکام و عبادات", "Rulings & worship", "الأحكام والعبادات"), "worship"),
            Triple("🎮", tr("بازی", "Game", "اللعبة"), "game")
        )
        categories.forEachIndexed { index, item ->
            val chip = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(12), dp(8), dp(12), dp(8))
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    if (index == 0) intArrayOf(Color.rgb(18, 117, 244), Color.rgb(8, 54, 209))
                    else intArrayOf(Color.rgb(255,255,255), Color.rgb(240,246,255))).apply {
                    cornerRadius = dp(26).toFloat()
                    setStroke(dp(1), Color.rgb(211, 226, 255))
                }
                elevation = dp(3).toFloat()
                isClickable = true
                setOnClickListener {
                    when(item.third) {
                        "quran" -> showQuranPage()
                        "dhikr" -> showDhikrCounter()
                        "calendar" -> showCalendarPage()
                        "worship" -> showOfflineAhkamPage()
                        "game" -> showGamePage()
                        "prayers" -> showQuickAccessPage()
                        else -> showQuickAccessPage()
                    }
                }
            }
            chip.addView(label(item.first, 19f, if (index == 0) white else Color.rgb(15, 91, 195), true))
            chip.addView(label(item.second, 11f, if (index == 0) white else navy, true).apply {
                setPadding(dp(5), 0, 0, 0)
            })
            categoryRow.addView(chip, LinearLayout.LayoutParams(-2, dp(43)).apply {
                marginStart = dp(5); marginEnd = dp(5)
            })
        }
        categoryScroll.addView(categoryRow)
        page.addView(categoryScroll, LinearLayout.LayoutParams(-1, -2))

        // Daily verse card: centered typography on a clean midnight-blue panel,
        // matching the user's right-hand reference (no moon image on this design).
        val featured = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(4, 20, 52), Color.rgb(5, 28, 67), Color.rgb(3, 19, 49))).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), Color.rgb(74, 106, 165))
            }
            clipToOutline = true
            elevation = dp(5).toFloat()
        }
        val verseColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        verseColumn.addView(label("📖  " + tr("آیه امروز", "Verse of the day", "آية اليوم"), 18f,
            Color.rgb(255, 202, 91), true).apply { gravity = Gravity.CENTER })
        val verseArabic = label(tr("در حال دریافت آیه امروز...", "Loading today's verse...", "جارٍ تحميل آية اليوم..."),
            24f, white, true).apply {
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            maxLines = 2
            setLineSpacing(dp(4).toFloat(), 1f)
            typeface = Typeface.createFromAsset(assets, "fonts/Amiri-Regular.ttf")
        }
        val verseTranslation = label("", 15f, Color.rgb(244, 247, 255)).apply {
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            maxLines = 2
        }
        val verseReference = label("", 13f, Color.rgb(203, 218, 243)).apply { gravity = Gravity.CENTER }
        verseColumn.addView(verseArabic, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
        verseColumn.addView(verseTranslation, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        verseColumn.addView(verseReference, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })
        featured.addView(verseColumn, FrameLayout.LayoutParams(-1, -1))
        page.addView(featured, LinearLayout.LayoutParams(-1, dp(220)).apply {
            bottomMargin = dp(20)
        })
        loadDailyVerse(verseArabic, verseTranslation, verseReference)

        // Assistant banner: text is on the right, illustrated robot on the left,
        // with a round blue arrow at the lower-right of the text area.
        val assistant = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(226, 244, 255), Color.rgb(240, 249, 255), Color.rgb(213, 237, 255))).apply {
                cornerRadius = dp(25).toFloat()
                setStroke(dp(1), Color.rgb(198, 218, 246))
            }
            clipToOutline = true
            elevation = dp(4).toFloat()
            isClickable = true
            isFocusable = true
            setOnClickListener { showSmartAssistantChat() }
        }
        val assistantCopy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(8), dp(14), dp(14), dp(12))
        }
        assistantCopy.addView(label(tr("دستیار هوشمند زادالمعاد", "Zad Al-Maad Smart Assistant", "مساعد زاد المعاد الذكي"),
            20f, Color.rgb(8, 32, 113), true).apply {
            gravity = Gravity.RIGHT
            maxLines = 2
            includeFontPadding = false
        })
        assistantCopy.addView(label(tr("برای ورود به فضای گفت‌وگو لمس کنید", "Tap to enter the chat", "اضغط للدخول إلى المحادثة"),
            15f, Color.rgb(13, 61, 143), true).apply {
            gravity = Gravity.RIGHT
            maxLines = 2
            setPadding(0, dp(8), 0, 0)
        })
        val enter = TextView(this).apply {
            text = "➜"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(white)
            background = GradientDrawable().apply {
                setColor(Color.rgb(22, 79, 220))
                cornerRadius = dp(40).toFloat()
            }
        }
        assistantCopy.addView(enter, LinearLayout.LayoutParams(dp(58), dp(58)).apply {
            topMargin = dp(14)
            gravity = Gravity.RIGHT
        })
        assistant.addView(assistantCopy, FrameLayout.LayoutParams(
            (resources.displayMetrics.widthPixels / resources.displayMetrics.density * 0.58f).toInt().let { dp(it) },
            -1, Gravity.END))
        assistant.addView(ImageView(this).apply {
            setImageResource(R.drawable.assistant_robot)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = tr("ربات دستیار هوشمند زادالمعاد", "Zad Al-Maad assistant robot", "روبوت مساعد زاد المعاد")
        }, FrameLayout.LayoutParams(dp(190), dp(202), Gravity.START or Gravity.BOTTOM).apply {
            leftMargin = dp(2)
            bottomMargin = dp(2)
        })
        page.addView(assistant, LinearLayout.LayoutParams(-1, dp(220)).apply {
            bottomMargin = dp(12)
        })

        scroll.addView(page)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        // Bottom navigation: Home remains visibly selected.
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(5), dp(8), dp(5))
            background = GradientDrawable().apply {
                setColor(Color.rgb(250, 251, 255))
                cornerRadii = floatArrayOf(dp(24).toFloat(),dp(24).toFloat(),dp(24).toFloat(),dp(24).toFloat(),0f,0f,0f,0f)
                setStroke(dp(1), Color.rgb(223, 231, 255))
            }
            elevation = dp(12).toFloat()
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        listOf(Triple("home", tr("خانه", "Home", "الرئيسية"), true), Triple("calendar", tr("تقویم", "Calendar", "التقويم"), false),
            Triple("about", tr("درباره ما", "About us", "من نحن"), false), Triple("game", tr("بازی", "Game", "اللعبة"), false)).forEach { item ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(4), dp(4), dp(4))
                background = rounded(if (item.third) Color.rgb(230, 238, 255) else Color.TRANSPARENT, 20)
                isClickable = true
                setOnClickListener {
                    when (item.first) {
                        "calendar" -> { recordUsage("calendar"); showCalendarPage() }
                        "about" -> showAboutPage()
                        "game" -> showGamePage()
                        else -> showHome()
                    }
                }
            }
            cell.addView(navigationIcon(item.first), LinearLayout.LayoutParams(dp(29), dp(29)))
            cell.addView(label(item.second, 11f, if (item.third) Color.rgb(24, 62, 210) else Color.rgb(62, 75, 139), item.third))
            nav.addView(cell, LinearLayout.LayoutParams(0, dp(62), 1f))
        }
        root.addView(nav, LinearLayout.LayoutParams(-1, dp(84)))
        for (index in 0 until page.childCount) {
            page.getChildAt(index).apply { alpha = 0f; translationY = dp(10).toFloat() }
        }
        setContentView(root)
        for (index in 0 until page.childCount) {
            page.getChildAt(index).animate().alpha(1f).translationY(0f)
                .setStartDelay(index * 28L).setDuration(380)
                .setInterpolator(DecelerateInterpolator(1.6f)).start()
        }
        showReleaseNotes()
    }


    private fun showSearchPopup() {
        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        val historyKey = "quran_search_history"
        val history = prefs.getString(historyKey, "")?.split("|")?.filter { it.isNotBlank() }?.distinct()?.take(8)?.toMutableList() ?: mutableListOf()
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(canvas)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(18), dp(14), dp(18), dp(24))
        }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(22), dp(18), dp(22))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 43, 112), Color.rgb(15, 105, 204), Color.rgb(7, 67, 151))).apply {
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.rgb(125, 183, 240))
            }
        }
        hero.addView(label("⌕", 30f, Color.rgb(255, 224, 153), true), match())
        hero.addView(label(tr("جست‌وجو در قرآن کریم", "Search the Holy Quran", "البحث في القرآن الكريم"), 20f, white, true), match())
        hero.addView(label(tr("واژه، عبارت یا معنای آیات را پیدا کنید", "Find a word, phrase or meaning in the verses", "ابحث عن كلمة أو عبارة أو معنى في الآيات"), 11f, Color.rgb(225, 239, 255)), match())
        content.addView(hero, match())

        val field = EditText(this).apply {
            hint = tr("مثلاً: صبر، رحمت، نماز...", "e.g. patience, mercy, prayer...", "مثلاً: الصبر، الرحمة، الصلاة...")
            textSize = 14f
            setTextColor(ink)
            setHintTextColor(muted)
            background = rounded(white, 18, Color.rgb(205, 222, 245))
            setPadding(dp(16), dp(13), dp(16), dp(13))
            setSingleLine(true)
            gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        content.addView(field, LinearLayout.LayoutParams(-1, dp(58)).apply { topMargin = dp(16) })

        val searchButton = label(tr("جست‌وجو در آیات", "Search verses", "البحث في الآيات"), 14f, white, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(35, 126, 238), Color.rgb(14, 62, 211))).apply { cornerRadius = dp(17).toFloat() }
            setPadding(dp(14), dp(13), dp(14), dp(13))
            isClickable = true
            isFocusable = true
        }
        content.addView(searchButton, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(10) })

        content.addView(label(tr("جست‌وجو در متن عربی و ترجمه", "Search Arabic text and translation", "البحث في النص العربي والترجمة"), 11f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(4))
        }, match())

        val recentHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(20), 0, dp(9))
        }
        recentHeader.addView(label(tr("جست‌وجوهای اخیر", "Recent searches", "عمليات البحث الأخيرة"), 15f, navy, true), LinearLayout.LayoutParams(0, -2, 1f))
        val clearHistory = label(tr("پاک‌کردن", "Clear", "مسح"), 10f, blue, true).apply { isClickable = true }
        recentHeader.addView(clearHistory)
        content.addView(recentHeader, match())
        val recentWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(white, 17, Color.rgb(224, 234, 247))
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val recentRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun refreshHistory() {
            recentRows.removeAllViews()
            if (history.isEmpty()) {
                recentRows.addView(label(tr("هنوز جست‌وجویی ثبت نشده است.", "No recent searches yet.", "لا توجد عمليات بحث سابقة."), 11f, muted).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(10), 0, dp(10))
                }, match())
            } else {
                history.take(5).forEach { term ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutDirection = View.LAYOUT_DIRECTION_RTL
                        setPadding(dp(5), dp(8), dp(5), dp(8))
                        isClickable = true
                        setOnClickListener { field.setText(term); field.setSelection(field.text.length) }
                    }
                    row.addView(label("◷", 17f, blue), LinearLayout.LayoutParams(dp(30), -2))
                    row.addView(label(term, 12f, ink).apply { gravity = Gravity.RIGHT }, LinearLayout.LayoutParams(0, -2, 1f))
                    row.addView(label("›", 18f, muted))
                    recentRows.addView(row, match())
                }
            }
        }
        refreshHistory()
        recentWrap.addView(recentRows, match())
        content.addView(recentWrap, match())
        clearHistory.setOnClickListener {
            history.clear()
            prefs.edit().remove(historyKey).apply()
            refreshHistory()
        }

        content.addView(label(tr("موضوعات پیشنهادی", "Suggested topics", "موضوعات مقترحة"), 15f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(20), 0, dp(10))
        }, match())
        val topics = listOf(
            tr("آرامش و امید", "Peace & hope", "السكينة والأمل"),
            tr("صبر", "Patience", "الصبر"),
            tr("رحمت", "Mercy", "الرحمة"),
            tr("نماز", "Prayer", "الصلاة"),
            tr("توبه", "Repentance", "التوبة"),
            tr("شکرگزاری", "Gratitude", "الشكر")
        )
        topics.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            pair.forEach { topic ->
                val chip = label("✦  $topic", 12f, navy, true).apply {
                    gravity = Gravity.CENTER
                    background = rounded(Color.rgb(239, 246, 255), 16, Color.rgb(207, 225, 248))
                    setPadding(dp(8), dp(13), dp(8), dp(13))
                    isClickable = true
                    setOnClickListener { field.setText(topic); field.setSelection(field.text.length) }
                }
                row.addView(chip, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    marginStart = dp(4); marginEnd = dp(4); bottomMargin = dp(8)
                })
            }
            if (pair.size == 1) row.addView(View(this), LinearLayout.LayoutParams(0, dp(48), 1f))
            content.addView(row, match())
        }
        content.addView(label(tr("نتایج جست‌وجو پس از انتخاب عبارت، همراه با متن آیه و ترجمه نمایش داده می‌شوند.", "Search results show the verse text and its translation.", "تظهر نتائج البحث مع نص الآية وترجمتها."), 10f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(14), dp(10), dp(8))
            background = rounded(Color.rgb(246, 249, 253), 15)
        }, match())

        scroll.addView(content)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val dialog = AlertDialog.Builder(this).setView(page).create()
        val runSearch = {
            val query = field.text.toString().trim()
            if (query.isNotEmpty()) {
                history.remove(query)
                history.add(0, query)
                while (history.size > 8) history.removeAt(history.lastIndex)
                prefs.edit().putString(historyKey, history.joinToString("|")).apply()
                searchQuran(query)
                dialog.dismiss()
            }
        }
        searchButton.setOnClickListener { runSearch() }
        field.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { runSearch(); true } else false
        }
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(-1, -1)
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

    private fun showQuranPage() {
        showingQuickAccessPage = true
        recordUsage("quran")
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val surahNames = arrayOf(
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
        var surah = 1
        var ayah = 0
        var ayat = org.json.JSONArray()
        val cache = getSharedPreferences("quran_surah_cache", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(16))
            setBackgroundColor(canvas)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = FrameLayout(this)
        val back = label("‹  " + tr("بازگشت", "Back", "رجوع"), 14f, navy).apply {
            setPadding(dp(10), dp(8), dp(10), dp(8))
            isClickable = true
            setOnClickListener { showingQuickAccessPage = false; showHome() }
        }
        top.addView(back, FrameLayout.LayoutParams(-2, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(tr("قرآن کریم", "The Holy Quran", "القرآن الكريم"), 19f, navy), FrameLayout.LayoutParams(-1, dp(44), Gravity.CENTER))
        root.addView(top, match())
        val surahPicker = label("", 15f, navy).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = rounded(white, 15, Color.rgb(218, 230, 242))
            isClickable = true
            isFocusable = true
        }
        root.addView(surahPicker, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) })
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(2), dp(18), dp(2), dp(18))
        }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val reference = label("", 12f, gold).apply { setPadding(0, dp(8), 0, dp(14)) }
        val arabic = label(tr("در حال دریافت آیات سوره...", "Loading surah verses...", "جارٍ تحميل آيات السورة..."), 25f, navy).apply {
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            setLineSpacing(dp(12).toFloat(), 1.15f)
            setPadding(dp(12), dp(20), dp(12), dp(20))
            typeface = quranArabicTypeface
        }
        val translation = label("", 15f, ink).apply {
            gravity = Gravity.CENTER
            textDirection = if (language == "en") View.TEXT_DIRECTION_LTR else View.TEXT_DIRECTION_RTL
            setLineSpacing(dp(7).toFloat(), 1.12f)
            setPadding(dp(14), dp(16), dp(14), dp(16))
            typeface = Typeface.createFromAsset(assets, "fonts/Sahel-Regular.ttf")
        }
        val verseCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(12), dp(10), dp(12))
            background = rounded(white, 22, Color.rgb(224, 232, 241))
            elevation = dp(2).toFloat()
        }
        verseCard.addView(reference, match())
        verseCard.addView(arabic, match())
        verseCard.addView(View(this).apply { background = rounded(Color.rgb(229, 236, 243), 1) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(6); bottomMargin = dp(6) })
        verseCard.addView(translation, match())
        body.addView(verseCard, match())
        body.addView(label("Source: QuranEnc.com", 10f, muted).apply {
            text = when (language) { "en" -> "Translation source: QuranEnc.com"; "ar" -> "المصدر: QuranEnc.com"; else -> "منبع ترجمه: QuranEnc.com" }
            setPadding(0, dp(12), 0, 0)
        }, match())
        val navigation = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(12), 0, 0)
        }
        fun navButton(caption: String) = TextView(this).apply {
            text = caption
            textSize = 13f
            setTextColor(navy)
            gravity = Gravity.CENTER
            typeface = Typeface.createFromAsset(assets, "fonts/Sahel-Regular.ttf")
            background = rounded(white, 14, Color.rgb(215, 228, 240))
            isClickable = true
            isFocusable = true
        }
        val previous = navButton(tr("آیهٔ قبل", "Previous ayah", "الآية السابقة"))
        val next = navButton(tr("آیهٔ بعد", "Next ayah", "الآية التالية"))
        navigation.addView(previous, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(5) })
        navigation.addView(next, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(5) })
        root.addView(navigation, match())
        lateinit var render: () -> Unit
        fun loadSurah(number: Int, startAtEnd: Boolean = false) {
            surah = number.coerceIn(1, 114)
            ayah = 0
            surahPicker.text = persianDigits(surahNames[surah - 1] + "  •  " + tr("سوره", "Surah", "سورة") + " " + surah)
            val cached = cache.getString("surah_${language}_$surah", null)
            if (cached != null) {
                try { ayat = org.json.JSONArray(cached); ayah = if (startAtEnd) ayat.length() - 1 else 0; render(); return }
                catch (_: Exception) { cache.edit().remove("surah_$surah").apply() }
            }
            arabic.text = tr("در حال دریافت آیات...", "Loading verses...", "جارٍ تحميل الآيات...")
            translation.text = ""
            reference.text = ""
            previous.isEnabled = false
            next.isEnabled = false
            val key = if (language == "en") "english_rwwad" else "persian_ih"
            Thread {
                var connection: java.net.HttpURLConnection? = null
                try {
                    val url = java.net.URL("https://quranenc.com/api/v1/translation/sura/" + key + "/" + surah)
                    connection = (url.openConnection() as java.net.HttpURLConnection).apply {
                        connectTimeout = 15000
                        readTimeout = 20000
                        requestMethod = "GET"
                        setRequestProperty("User-Agent", "ZadAlMaad/0.1.43")
                    }
                    val json = org.json.JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                    val result = json.getJSONArray("result")
                    cache.edit().putString("surah_${language}_$surah", result.toString()).apply()
                    runOnUiThread {
                        if (!isFinishing && showingQuickAccessPage) { ayat = result; ayah = if (startAtEnd) result.length() - 1 else 0; render() }
                    }
                } catch (_: Exception) {
                    runOnUiThread {
                        if (!isFinishing && showingQuickAccessPage) {
                            arabic.text = tr("دریافت آیات ممکن نشد. اتصال اینترنت را بررسی و دوباره سوره را انتخاب کنید.",
                                "Could not load verses. Check your internet connection and select the surah again.",
                                "تعذر تحميل الآيات. تحقق من اتصال الإنترنت ثم اختر السورة مجدداً.")
                            translation.text = ""
                        }
                    }
                } finally { connection?.disconnect() }
            }.start()
        }
        render = {
            if (ayat.length() > 0) {
                ayah = ayah.coerceIn(0, ayat.length() - 1)
                val verse = ayat.getJSONObject(ayah)
                arabic.text = verse.optString("arabic_text")
                translation.text = if (language == "ar") "" else verse.optString("translation")
                translation.visibility = if (translation.text.isBlank()) View.GONE else View.VISIBLE
                reference.text = persianDigits(surahNames[surah - 1] + "  •  " + tr("آیه", "Ayah", "آية") + " " + verse.optString("aya"))
                previous.isEnabled = surah > 1 || ayah > 0
                next.isEnabled = surah < 114 || ayah < ayat.length() - 1
                previous.alpha = if (previous.isEnabled) 1f else 0.4f
                next.alpha = if (next.isEnabled) 1f else 0.4f
            }
        }
        previous.setOnClickListener {
            if (ayah > 0) ayah-- else if (surah > 1) { loadSurah(surah - 1, true); return@setOnClickListener }
            render()
            scroll.smoothScrollTo(0, 0)
        }
        next.setOnClickListener {
            if (ayah < ayat.length() - 1) ayah++ else if (surah < 114) { loadSurah(surah + 1); return@setOnClickListener }
            render()
            scroll.smoothScrollTo(0, 0)
        }
        surahPicker.setOnClickListener {
            AlertDialog.Builder(this).setTitle(tr("انتخاب سوره", "Choose a surah", "اختر سورة"))
                .setItems(surahNames) { _, which -> loadSurah(which + 1) }.show()
        }
        loadSurah(1)
        setContentView(root)
    }

    private fun showDhikrCounter() {
        showingQuickAccessPage = true
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val defaultDhikrOptions=listOf(tr("صلوات","Salawat","الصلوات"),tr("سُبْحَانَ اللَّهِ","Subhan Allah","سبحان الله"),tr("الْحَمْدُ لِلَّهِ","Alhamdulillah","الحمد لله"),tr("اللَّهُ أَكْبَرُ","Allahu Akbar","الله أكبر"),tr("لَا إِلَٰهَ إِلَّا اللَّهُ","La ilaha illa Allah","لا إله إلا الله"),tr("أَسْتَغْفِرُ اللَّهَ","Astaghfirullah","أستغفر الله"))
        val dhikrPrefs=getSharedPreferences("custom_dhikr",MODE_PRIVATE)
        val customDhikr=dhikrPrefs.getStringSet("items",emptySet())?.toMutableList()?:mutableListOf()
        val dhikrOptions=(defaultDhikrOptions+customDhikr).toMutableList()
        var selectedIndex=0
        var count = 0

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(18), dp(22), dp(24))
            setBackgroundColor(canvas)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = FrameLayout(this)
        val back = label("‹  " + tr("بازگشت", "Back", "رجوع"), 15f, navy, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            isClickable = true
            setOnClickListener {
                showingQuickAccessPage = false
                showHome()
            }
        }
        top.addView(back, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(tr("ذکرشمار", "Dhikr Counter", "عداد الذكر"), 20f, navy, true),
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(44), Gravity.CENTER))
        root.addView(top, match())

        root.addView(label(tr("ذکر مورد نظر را انتخاب کنید", "Choose a remembrance", "اختر الذكر"), 13f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(28), 0, dp(10))
        }, match())

        val selected = label(dhikrOptions[selectedIndex], 21f, navy, true).apply {
            gravity = Gravity.CENTER
            background = rounded(white, 18, Color.rgb(224, 232, 241))
            setPadding(dp(16), dp(17), dp(16), dp(17))
        }
        root.addView(selected, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        selected.isClickable = true
        selected.setOnClickListener {
            val listPanel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(18), dp(18), dp(18), dp(14))
                background = rounded(white, 24)
            }
            listPanel.addView(label(tr("گنجینهٔ اذکار", "Dhikr collection", "مجموعة الأذكار"), 19f, navy, true).apply {
                gravity = Gravity.RIGHT
                setPadding(0, 0, 0, dp(4))
            }, match())
            listPanel.addView(label(tr("ذکر دلخواهتان را انتخاب کنید", "Choose your remembrance", "اختر الذكر الذي تريده"), 11f, muted).apply {
                gravity = Gravity.RIGHT
                setPadding(0, 0, 0, dp(12))
            }, match())
            lateinit var dialog: AlertDialog
            val listScroll = ScrollView(this)
            val choices = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            dhikrOptions.forEachIndexed { index, phrase ->
                val row=LinearLayout(this).apply {
                    orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(dp(16),dp(13),dp(16),dp(13))
                    background=rounded(if(index==selectedIndex)Color.rgb(232,244,255)else Color.rgb(247,249,252),16,if(index==selectedIndex)blue else Color.rgb(231,236,242))
                    isClickable=true; setOnClickListener{selectedIndex=index;selected.text=phrase;dialog.dismiss()}
                }
                row.addView(View(this).apply{background=rounded(gold,3)},LinearLayout.LayoutParams(dp(3),dp(24)).apply{marginStart=dp(10);marginEnd=dp(10)})
                row.addView(label(phrase,17f,navy,true).apply{gravity=Gravity.CENTER_VERTICAL or Gravity.RIGHT},LinearLayout.LayoutParams(0,dp(38),1f))
                row.addView(label(if(index==selectedIndex)"✓" else "",18f,blue,true))
                if(index>=defaultDhikrOptions.size) row.setOnLongClickListener{
                    AlertDialog.Builder(this).setMessage(tr("این ذکر دلخواه حذف شود؟","Remove this custom remembrance?","هل تريد حذف هذا الذكر المخصص؟"))
                    .setNegativeButton(tr("انصراف","Cancel","إلغاء"),null).setPositiveButton(tr("حذف","Remove","حذف")){_,_->
                        val removed=dhikrOptions.removeAt(index);customDhikr.remove(removed);dhikrPrefs.edit().putStringSet("items",customDhikr.toSet()).apply()
                        selectedIndex=selectedIndex.coerceAtMost(dhikrOptions.lastIndex);selected.text=dhikrOptions[selectedIndex];dialog.dismiss();selected.performClick()
                    }.show();true
                }
                choices.addView(row,LinearLayout.LayoutParams(-1,dp(62)).apply{bottomMargin=dp(8)})
            }
            val addCustom=label(tr("＋  افزودن ذکر دلخواه","＋  Add custom remembrance","＋  إضافة ذكر مخصص"),13f,blue,true).apply{
                gravity=Gravity.CENTER;background=rounded(Color.rgb(235,246,255),14,Color.rgb(203,224,243));setPadding(dp(12),dp(13),dp(12),dp(13));isClickable=true
                setOnClickListener{
                    val input=EditText(this@MainActivity).apply{hint=tr("عبارت ذکر دلخواه را بنویسید","Enter your remembrance","اكتب الذكر الذي تريده");textSize=15f;gravity=Gravity.RIGHT;typeface=bodyTypeface}
                    AlertDialog.Builder(this@MainActivity).setTitle(tr("ذکر دلخواه جدید","New custom remembrance","ذكر مخصص جديد")).setView(input)
                    .setNegativeButton(tr("انصراف","Cancel","إلغاء"),null).setPositiveButton(tr("افزودن","Add","إضافة")){_,_->
                        val value=input.text.toString().trim()
                        if(value.isNotBlank()&&!dhikrOptions.contains(value)){customDhikr.add(value);dhikrPrefs.edit().putStringSet("items",customDhikr.toSet()).apply();dhikrOptions.add(value);selectedIndex=dhikrOptions.lastIndex;selected.text=value;dialog.dismiss()}
                    }.show()
                }
            }
            choices.addView(addCustom,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(4);bottomMargin=dp(8)})
            choices.addView(label(tr("برای حذف ذکر دلخواه، آن را چند لحظه نگه دارید.","Long-press a custom item to remove it.","اضغط مطولاً على الذكر المخصص لحذفه."),9f,muted).apply{gravity=Gravity.CENTER;setPadding(0,dp(4),0,dp(4))},match())
            listScroll.addView(choices)
            listPanel.addView(listScroll,LinearLayout.LayoutParams(-1,dp(340)))
            dialog = AlertDialog.Builder(this).setView(listPanel).create()
            dialog.show()
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.90f).toInt(), -2)
        }

        val countCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(20), dp(18), dp(20))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(7, 48, 112), Color.rgb(20, 119, 207), Color.rgb(8, 75, 151))).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), gold)
            }
            elevation = dp(8).toFloat()
        }
        countCard.addView(label(tr("شمار ذکر", "Dhikr count", "عدد الذكر"), 13f, Color.rgb(222, 237, 255), true), match())
        val counter = label("۰", 64f, white, true).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
            setPadding(0, dp(8), 0, dp(6))
        }
        countCard.addView(counter, match())
        countCard.addView(label(tr("هر لمس، یک گام به سوی آرامش", "Each tap, a step toward serenity", "كل ضغطة خطوة نحو السكينة"), 10f, Color.rgb(255, 226, 164)), match())
        root.addView(countCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, -2).apply { topMargin = dp(18) })
        root.addView(label(tr("برای هر بار ذکر، دکمهٔ شمارش را لمس کنید", "Tap the count button once for each remembrance", "اضغط زر العد مرة لكل ذكر"), 12f, muted).apply {
            gravity=Gravity.CENTER;maxLines=2;setPadding(dp(8),dp(10),dp(8),dp(4))
        },match())

        val countButton = TextView(this).apply {
            text = tr("＋  شمارش", "＋  Count", "＋  عد")
            textSize = 19f
            setTextColor(Color.WHITE)
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.rgb(8, 83, 177), Color.rgb(27, 137, 224))).apply { cornerRadius = dp(20).toFloat() }
            isClickable = true
            isFocusable = true
            setOnClickListener {
                count += 1
                counter.text = persianDigits(count.toString())
            }
        }
        root.addView(countButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(60)).apply {
            topMargin = dp(28)
        })

        val resetButton = TextView(this).apply {
            text = tr("بازگردانی شمارنده به صفر", "Reset counter to zero", "إعادة العداد إلى الصفر")
            textSize = 14f
            setTextColor(navy)
            gravity = Gravity.CENTER
            background = rounded(white, 16, Color.rgb(215, 225, 235))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                count = 0
                counter.text = persianDigits("0")
            }
        }
        root.addView(resetButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52)).apply {
            topMargin = dp(12)
        })
        setContentView(root)
    }

    // Refined assistant conversation preview and accessible topic shortcuts.
    private fun showSmartAssistantChat() {
        showingQuickAccessPage = true
        window.statusBarColor = Color.rgb(5, 43, 112)
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(canvas)
        }
        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(10), dp(16), dp(18))
        }
        val header = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(4, 37, 102), Color.rgb(12, 91, 178), Color.rgb(20, 126, 213))).apply {
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.rgb(255, 218, 145))
            }
            setPadding(dp(12), dp(12), dp(12), dp(16))
        }
        val back = label("‹  " + tr("بازگشت", "Back", "رجوع"), 13f, white, true).apply {
            setPadding(dp(8), dp(7), dp(8), dp(7))
            isClickable = true
            setOnClickListener { showingQuickAccessPage = false; showHome() }
        }
        header.addView(back, FrameLayout.LayoutParams(-2, dp(40), Gravity.TOP or Gravity.START))
        val history = label("◷", 22f, white, true).apply {
            gravity = Gravity.CENTER
            isClickable = true
            contentDescription = tr("گفت‌وگوهای قبلی", "Previous chats", "المحادثات السابقة")
        }
        header.addView(history, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.TOP or Gravity.END))
        header.addView(label("☾", 23f, Color.rgb(255, 222, 151), true),
            FrameLayout.LayoutParams(-1, dp(34), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(3) })
        header.addView(label(tr("دستیار هوشمند", "AI Assistant", "المساعد الذكي"), 20f, white, true),
            FrameLayout.LayoutParams(-1, dp(38), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(36) })
        header.addView(label("✧  ───────────────  ✧", 10f, Color.rgb(255, 218, 145)),
            FrameLayout.LayoutParams(-1, dp(22), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(72) })
        body.addView(header, match())

        val welcome = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(Color.rgb(238, 246, 255), 22, Color.rgb(204, 224, 249))
        }
        val welcomeText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        welcomeText.addView(label(tr("سلام! 👋", "Hello! 👋", "مرحباً! 👋"), 17f, navy, true).apply { gravity = Gravity.RIGHT }, match())
        welcomeText.addView(label(tr("به دستیار هوشمند زادالمعاد خوش آمدید. درباره قرآن، معارف اسلامی و احکام بپرسید.", "Welcome to Zad Al-Maad. Explore the Quran, Islamic teachings and practical guidance.", "مرحباً بك في مساعد زاد المعاد. اسأل عن القرآن والمعارف الإسلامية والأحكام."), 11f, ink).apply {
            gravity = Gravity.RIGHT
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(0, dp(6), 0, 0)
        }, match())
        welcome.addView(welcomeText, LinearLayout.LayoutParams(0, -2, 1f))
        val robotArt = ImageView(this).apply {
            setImageResource(R.drawable.assistant_robot)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = tr("ربات دستیار هوشمند", "AI assistant robot", "روبوت المساعد الذكي")
        }
        welcome.addView(robotArt, LinearLayout.LayoutParams(dp(116), dp(124)))
        body.addView(welcome, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        val notice = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = rounded(white, 17, Color.rgb(218, 231, 248))
        }
        notice.addView(label("ⓘ", 20f, blue, true), LinearLayout.LayoutParams(dp(32), -2))
        notice.addView(label(tr("پاسخ‌های این دستیار پس از اتصال به سرویس هوش مصنوعی فعال می‌شوند.", "Automated answers will be enabled once the AI service is connected.", "سيتم تفعيل الردود الآلية بعد ربط خدمة الذكاء الاصطناعي."), 10f, muted).apply {
            gravity = Gravity.RIGHT
            setLineSpacing(dp(3).toFloat(), 1f)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        body.addView(notice, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        body.addView(label(tr("نمونهٔ گفت‌وگو", "Conversation preview", "مثال للمحادثة"), 14f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(18), 0, dp(8))
        }, match())
        val question = label(tr("برای آرامش دل چه دعایی بخوانم؟", "Which prayer can I read for peace of heart?", "ما الدعاء الذي أقرؤه لطمأنينة القلب؟"), 12f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = rounded(Color.rgb(218, 233, 255), 18, Color.rgb(200, 221, 250))
        }
        body.addView(question, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(4); marginStart = dp(35)
        })
        val answer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(white, 20, Color.rgb(221, 232, 246))
        }
        answer.addView(label(tr("برای آرامش دل، این دعای قرآنی را می‌توانید بخوانید:", "For peace of heart, you may recite this Quranic supplication:", "لطمأنينة القلب، يمكنك قراءة هذا الدعاء القرآني:"), 12f, ink).apply {
            gravity = Gravity.RIGHT
        }, match())
        answer.addView(label("﴿رَبِّ اشْرَحْ لِي صَدْرِي ۝ وَيَسِّرْ لِي أَمْرِي﴾", 17f, Color.rgb(20, 62, 166), true).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(dp(5), dp(13), dp(5), dp(13))
            typeface = Typeface.create("serif", Typeface.BOLD)
        }, match())
        answer.addView(label(tr("پروردگارا! سینه‌ام را گشاده دار و کارم را برایم آسان گردان.", "My Lord, expand my breast and make my task easy for me.", "رَبِّ اشْرَحْ لِي صَدْرِي وَيَسِّرْ لِي أَمْرِي."), 12f, ink).apply {
            gravity = Gravity.RIGHT
            setLineSpacing(dp(4).toFloat(), 1f)
        }, match())
        answer.addView(label(tr("سوره طه، آیات ۲۵ و ۲۶  •  نمونه پاسخ", "Surah Taha, verses 25–26  •  Sample answer", "سورة طه، الآيتان ٢٥ و٢٦  •  إجابة نموذجية"), 10f, blue, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }, match())
        body.addView(answer, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(9); marginEnd = dp(20)
        })

        body.addView(label(tr("موضوعات کاربردی", "Explore topics", "موضوعات مقترحة"), 14f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(18), 0, dp(9))
        }, match())
        val topicNames = listOf(
            tr("تفسیر یک آیه", "Verse explanation", "تفسير آية"),
            tr("دعای آرامش", "Prayer for peace", "دعاء السكينة"),
            tr("احکام نماز", "Prayer rulings", "أحكام الصلاة"),
            tr("معنای یک ذکر", "Dhikr meaning", "معنى الذكر")
        )
        topicNames.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            pair.forEach { topic ->
                row.addView(label("✧  $topic", 11f, navy, true).apply {
                    gravity = Gravity.CENTER
                    background = rounded(white, 17, Color.rgb(215, 229, 248))
                    setPadding(dp(5), dp(13), dp(5), dp(13))
                }, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    marginStart = dp(4); marginEnd = dp(4); bottomMargin = dp(8)
                })
            }
            body.addView(row, match())
        }

        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = rounded(white, 22, Color.rgb(212, 226, 246))
            elevation = dp(4).toFloat()
        }
        val input = EditText(this).apply {
            hint = tr("پاسخ‌گویی به‌زودی فعال می‌شود...", "Chat will be available soon...", "ستتوفر المحادثة قريباً...")
            isEnabled = false
            textSize = 12f
            setTextColor(ink)
            setHintTextColor(muted)
            background = rounded(Color.rgb(246, 249, 255), 18)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        composer.addView(input, LinearLayout.LayoutParams(0, dp(50), 1f))
        composer.addView(label("➤", 21f, white, true).apply {
            gravity = Gravity.CENTER
            background = rounded(blue, 50)
        }, LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginStart = dp(8) })
        root.addView(composer, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(12), dp(7), dp(12), dp(10))
        })
        setContentView(root)
    }

    private fun releaseNotesFor(version: String): String = when (version) {
        "0.1.85" -> tr(
            "• حفظ و یکپارچه‌سازی آیکون‌های دوبعدی و رنگی خانه، تقویم و درباره ما با سبک آیکون بازی؛ عملکرد و مسیرهای پیمایش بدون تغییر",
            "• Preserved and aligned the colorful 2D Home, Calendar and About icons with the game icon style; navigation behavior remains unchanged",
            "• الحفاظ على الأيقونات الملونة ثنائية الأبعاد للرئيسية والتقويم ومن نحن بأسلوب أيقونة اللعبة، مع بقاء التنقل كما هو"
        )
        "0.1.80" -> tr(
            "• بازطراحی آیکون‌های خانه، تقویم و درباره ما با جزئیات دوبعدی و رنگ‌های شاد، هماهنگ با سبک آیکون بازی؛ بدون تغییر در عملکرد بخش‌ها",
            "• Refined the Home, Calendar and About icons with colorful 2D details matching the Games icon style, while preserving all navigation behavior",
            "• تحسين أيقونات الرئيسية والتقويم ومن نحن بتفاصيل ملونة ثنائية الأبعاد تتناسق مع أيقونة الألعاب، مع الحفاظ على وظائف التنقل"
        )
        "0.1.78" -> tr(
            "• تبدیل احکام و عبادات به کتابخانه واقعی آفلاین با متن کامل منبع، دسته‌بندی موضوعی و جست‌وجو در پرسش‌ها و پاسخ‌ها\n• افزودن کتاب رسمی اجوبة‌الاستفتائات به بسته نصب برنامه؛ مطالعه پس از نصب بدون اینترنت\n• طراحی آیکون‌های دوبعدی و رنگی اختصاصی برای خانه، تقویم، درباره ما و بازی\n• حفظ پیام اختصاصی صفحه بازی برای محمد یاسین و هم‌سن‌وسال‌های او",
            "• Turned rulings and worship into a full offline library with topic categories and question-and-answer search\n• Bundled the official Ajwibat al-Istifta'at book so reading works without internet after installation\n• Added custom colorful 2D icons for Home, Calendar, About and Game\n• Preserved the dedicated message on the game page",
            "• تحويل الأحكام والعبادات إلى مكتبة كاملة دون اتصال مع تصنيف وبحث في الأسئلة والأجوبة\n• تضمين كتاب أجوبة الاستفتاءات الرسمي في حزمة التطبيق للقراءة دون إنترنت بعد التثبيت\n• إضافة أيقونات ثنائية الأبعاد وملونة للرئيسية والتقويم ومن نحن واللعبة\n• الإبقاء على الرسالة الخاصة في صفحة اللعبة"
        )
        "0.1.54" -> tr(
            "• بازطراحی کامل صفحه تغییرات نسخه مطابق طرح تأییدشده؛ افزودن تصویر ربات، نشان نسخه، ردیف‌های تصویری و دکمه متوجه شدم درون کادر",
            "• Redesigned the release-notes screen to match the approved reference, with the assistant robot, version badge, illustrated update rows and an in-frame confirmation button",
            "• إعادة تصميم صفحة ملاحظات الإصدار وفق التصميم المعتمد مع صورة الروبوت وشارة الإصدار وصفوف مرئية وزر التأكيد داخل الإطار"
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
        "0.1.57" -> tr(
            "• بازطراحی صفحهٔ تغییرات نسخه با ظاهر مدرن، چیدمان منظم و خوانایی بهتر\\n• نمایش برجسته‌تر شماره نسخه و دسته‌بندی کارت‌مانند موارد تغییر",
            "• Redesigned release notes with a modern layout and improved readability\\n• Clearer version identity and refined change cards",
            "• إعادة تصميم ملاحظات الإصدار بتخطيط عصري ووضوح أفضل\\n• إبراز رقم الإصدار وتنظيم التغييرات في بطاقات أنيقة"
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

        val notes = releaseNotesFor(version)
            .split(Regex("\\\\n|\\n"))
            .filter { it.isNotBlank() }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(Color.rgb(247, 249, 255), 28, Color.rgb(222, 230, 245))
        }

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(12), dp(12), dp(12))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 28, 91), Color.rgb(13, 76, 174), Color.rgb(35, 112, 213))).apply {
                cornerRadius = dp(23).toFloat()
            }
        }
        val heroCopy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        heroCopy.addView(label(tr("به زادالمعاد خوش آمدید", "Welcome to Zad Al-Maad", "مرحباً بك في زاد المعاد"),
            11f, Color.rgb(205, 225, 255), true).apply { gravity = Gravity.RIGHT }, match())
        heroCopy.addView(label(tr("تازه‌های این نسخه", "What's new", "ما الجديد"),
            21f, white, true).apply {
            gravity = Gravity.RIGHT
            typeface = Typeface.createFromAsset(assets, "fonts/Sahel-Black.ttf")
            setPadding(0, dp(5), 0, dp(3))
        }, match())
        val versionBadge = label(persianDigits("نسخه $version"), 12f, Color.rgb(255, 239, 202), true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = rounded(Color.argb(38, 255, 255, 255), 24, Color.argb(110, 255, 255, 255))
        }
        heroCopy.addView(versionBadge, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        hero.addView(heroCopy, LinearLayout.LayoutParams(0, dp(112), 1f))
        hero.addView(ImageView(this).apply {
            setImageResource(R.drawable.assistant_robot)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = tr("دستیار زادالمعاد", "Zad Al-Maad assistant", "مساعد زاد المعاد")
        }, LinearLayout.LayoutParams(dp(104), dp(112)))
        panel.addView(hero, LinearLayout.LayoutParams(-1, dp(136)))

        val section = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(3), dp(16), dp(3), dp(10))
        }
        section.addView(label(tr("مرور تغییرات", "Release highlights", "أبرز التغييرات"),
            15f, Color.rgb(25, 43, 82), true).apply { gravity = Gravity.RIGHT },
            LinearLayout.LayoutParams(0, -2, 1f))
        section.addView(label(persianDigits("${notes.size} مورد"), 10f, Color.rgb(35, 91, 174), true).apply {
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = rounded(Color.rgb(229, 239, 255), 20)
        }, LinearLayout.LayoutParams(-2, -2))
        panel.addView(section, match())

        val notesList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val symbols = listOf("✦", "◈", "✓", "＋", "⌁")
        val accents = listOf(
            Color.rgb(40, 105, 213), Color.rgb(111, 83, 202),
            Color.rgb(26, 145, 123), Color.rgb(202, 143, 45), Color.rgb(61, 126, 181)
        )
        notes.forEachIndexed { index, rawLine ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(12), dp(12), dp(12), dp(12))
                background = rounded(white, 17, Color.rgb(229, 234, 244))
                elevation = dp(1).toFloat()
            }
            val accent = accents[index % accents.size]
            card.addView(label(symbols[index % symbols.size], 19f, accent, true).apply {
                background = rounded(Color.rgb(239, 244, 255), 13)
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(11) })
            val copy = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
            }
            copy.addView(label(rawLine.trim().removePrefix("•").trim(), 12.5f,
                Color.rgb(31, 43, 64), true).apply {
                gravity = Gravity.RIGHT
                setLineSpacing(dp(3).toFloat(), 1.02f)
                includeFontPadding = false
                typeface = Typeface.createFromAsset(assets, "fonts/Sahel-Black.ttf")
            }, match())
            card.addView(copy, LinearLayout.LayoutParams(0, -2, 1f))
            notesList.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(8)
            })
        }

        val notesScroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(notesList)
        }
        val screenHeightDp = (resources.displayMetrics.heightPixels / resources.displayMetrics.density).toInt()
        val notesHeight = (screenHeightDp * 0.34f).toInt().coerceIn(145, 285)
        panel.addView(notesScroll, LinearLayout.LayoutParams(-1, dp(notesHeight)))

        val confirm = TextView(this).apply {
            text = tr("ادامه", "Continue", "متابعة") + "   ✓"
            textSize = 15f
            setTextColor(white)
            gravity = Gravity.CENTER
            typeface = Typeface.createFromAsset(assets, "fonts/Sahel-Black.ttf")
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(23, 91, 205), Color.rgb(43, 125, 225))).apply {
                cornerRadius = dp(17).toFloat()
            }
            elevation = dp(3).toFloat()
            isClickable = true
            isFocusable = true
            setPadding(dp(16), dp(13), dp(16), dp(13))
        }
        panel.addView(confirm, LinearLayout.LayoutParams(-1, dp(52)).apply {
            topMargin = dp(10)
        })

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
            dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.93f).toInt(), -2)
        }
        dialog.show()
    }

    // A rotating collection of concise verses keeps the daily card balanced and readable.
    private fun dailyVerseCoordinates(): Pair<Int, Int> {
        val shortVerses = arrayOf(
            Pair(93, 5), Pair(94, 5), Pair(94, 6), Pair(87, 14), Pair(87, 15),
            Pair(89, 27), Pair(89, 28), Pair(89, 29), Pair(89, 30), Pair(2, 152),
            Pair(13, 28), Pair(14, 7), Pair(16, 97), Pair(20, 46), Pair(29, 69),
            Pair(39, 53), Pair(40, 60), Pair(2, 286), Pair(3, 139), Pair(65, 3),
            Pair(8, 46), Pair(15, 56), Pair(39, 10), Pair(50, 16), Pair(55, 13),
            Pair(55, 60), Pair(93, 3), Pair(93, 4), Pair(94, 7), Pair(94, 8)
        )
        val day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR) - 1
        return shortVerses[day % shortVerses.size]
    }

    private fun loadDailyVerse(arabicView: TextView, translationView: TextView, referenceView: TextView) {
        val prefs = getSharedPreferences("daily_verse", MODE_PRIVATE)
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

        fun render(arabic: String, translation: String, reference: String) {
            arabicView.text = arabic
            translationView.text = translation
            referenceView.text = reference
            translationView.visibility = if (translation.isBlank()) View.GONE else View.VISIBLE
        }

        val cacheDate = "$today-$language"
        if (prefs.getString("date", "") == cacheDate) {
            render(
                prefs.getString("arabic", "") ?: "",
                prefs.getString("translation", "") ?: "",
                prefs.getString("reference", "") ?: ""
            )
            return
        }

        val coords = dailyVerseCoordinates()
        Thread {
            var connection: java.net.HttpURLConnection? = null
            try {
                val translationKey = if (language == "en") "english_rwwad" else "persian_ih"
                val url = java.net.URL(
                    "https://quranenc.com/api/v1/translation/aya/" +
                        translationKey + "/" + coords.first + "/" + coords.second +
                        "?without_footnotes_symbols=1"
                )
                connection = (url.openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 10000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "ZadAlMaad/0.1.36")
                }
                val jsonText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val result = org.json.JSONObject(jsonText).getJSONObject("result")
                val arabic = result.optString("arabic_text")
                val translation = if (language == "ar") "" else result.optString("translation")
                val referenceNumber = result.optString("sura") + ":" + result.optString("aya")
                val reference = when (language) {
                    "en" -> "Surah " + result.optString("sura") + " • Ayah " + result.optString("aya")
                    "ar" -> "سورة " + result.optString("sura") + " • آية " + result.optString("aya")
                    else -> "سوره " + result.optString("sura") + " • آیه " + result.optString("aya")
                }
                prefs.edit()
                    .putString("date", cacheDate)
                    .putString("arabic", arabic)
                    .putString("translation", translation)
                    .putString("reference", reference)
                    .putString("reference_number", referenceNumber)
                    .apply()
                runOnUiThread {
                    if (!isFinishing) render(arabic, translation, reference)
                }
            } catch (_: Exception) {
                runOnUiThread {
                    if (!isFinishing) {
                        val fallbackArabic = "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ"
                        val fallbackTranslation = when (language) {
                            "en" -> "Surely in the remembrance of Allah do hearts find comfort."
                            "ar" -> ""
                            else -> "آگاه باشید که دل‌ها با یاد خدا آرام می‌گیرند."
                        }
                        val fallbackReference = when (language) {
                            "en" -> "Surah 13 • Ayah 28"
                            "ar" -> "سورة ۱۳ • آية ۲۸"
                            else -> "سوره ۱۳ • آیه ۲۸"
                        }
                        render(fallbackArabic, fallbackTranslation, fallbackReference)
                    }
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun appVersionName(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "0.1.36"
    } catch (_: Exception) { "0.1.37" }

    private fun loadLalezar(): Typeface =
        Typeface.createFromAsset(assets, "fonts/Lalezar-Regular.ttf")

    private data class Tile(val title: String, val symbol: String, val subtitle: String)

    private fun showLanguagePicker() {
        val labels = arrayOf("فارسی", "العربية", "English")
        val subtitles = arrayOf(
            tr("زبان پیش‌فرض برنامه", "Default app language", "اللغة الافتراضية للتطبيق"),
            "اللغة العربية",
            "English language"
        )
        val codes = arrayOf("fa", "ar", "en")
        val flags = arrayOf("🇮🇷", "🇸🇦", "🇬🇧")
        var selectedCode = language
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = rounded(white, 26, Color.rgb(211, 226, 247))
        }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(15), dp(18), dp(15), dp(20))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(4, 38, 104), Color.rgb(15, 103, 202), Color.rgb(8, 67, 151))).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.rgb(255, 218, 135))
            }
        }
        hero.addView(label("☾", 26f, Color.rgb(255, 224, 153), true), match())
        hero.addView(label(tr("تغییر زبان", "Change language", "تغيير اللغة"), 19f, white, true), match())
        hero.addView(label(tr("زبان دلخواه خود را انتخاب کنید", "Choose your preferred language", "اختر لغتك المفضلة"), 11f, Color.rgb(225, 239, 255)), match())
        panel.addView(hero, match())

        panel.addView(label(tr("زبان‌های در دسترس", "Available languages", "اللغات المتاحة"), 14f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(15), 0, dp(9))
        }, match())

        val rows = ArrayList<LinearLayout>()
        val checks = ArrayList<TextView>()
        codes.forEachIndexed { index, code ->
            val selected = code == selectedCode
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = rounded(if (selected) Color.rgb(231, 243, 255) else Color.rgb(249, 251, 255),
                    18, if (selected) Color.rgb(32, 126, 235) else Color.rgb(225, 233, 245))
                elevation = if (selected) dp(3).toFloat() else 0f
                isClickable = true
                isFocusable = true
            }
            row.addView(label(flags[index], 27f, navy, true), LinearLayout.LayoutParams(dp(48), dp(48)))
            val copy = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(9), 0, dp(7), 0)
            }
            copy.addView(label(labels[index], 16f, navy, true).apply { gravity = Gravity.RIGHT }, match())
            copy.addView(label(subtitles[index], 10f, muted).apply { gravity = Gravity.RIGHT; setPadding(0, dp(4), 0, 0) }, match())
            row.addView(copy, LinearLayout.LayoutParams(0, -2, 1f))
            val check = label(if (selected) "✓" else "○", 22f, if (selected) blue else muted, true).apply {
                gravity = Gravity.CENTER
            }
            checks.add(check)
            row.addView(check, LinearLayout.LayoutParams(dp(34), dp(42)))
            rows.add(row)
            panel.addView(row, LinearLayout.LayoutParams(-1, dp(76)).apply { bottomMargin = dp(9) })
        }

        val preview = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(Color.rgb(245, 249, 255), 17, Color.rgb(225, 235, 248))
        }
        preview.addView(label(tr("پیش‌نمایش زبان انتخاب‌شده", "Selected language preview", "معاينة اللغة المختارة"), 11f, muted), match())
        val previewText = label("", 15f, navy, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(5), 0, 0) }
        preview.addView(previewText, match())
        panel.addView(preview, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) })

        val applyButton = label(tr("اعمال زبان", "Apply language", "تطبيق اللغة"), 15f, white, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(39, 130, 239), Color.rgb(15, 62, 211))).apply { cornerRadius = dp(19).toFloat() }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            isClickable = true
            isFocusable = true
        }
        panel.addView(applyButton, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(12) })

        fun updateSelection() {
            codes.forEachIndexed { index, code ->
                val active = code == selectedCode
                rows[index].background = rounded(
                    if (active) Color.rgb(231, 243, 255) else Color.rgb(249, 251, 255),
                    18, if (active) Color.rgb(32, 126, 235) else Color.rgb(225, 233, 245)
                )
                rows[index].elevation = if (active) dp(3).toFloat() else 0f
                checks[index].text = if (active) "✓" else "○"
                checks[index].setTextColor(if (active) blue else muted)
            }
            previewText.text = when (selectedCode) {
                "en" -> "Your spiritual companion"
                "ar" -> "رفيقك الروحي في الحياة"
                else -> "همراه معنوی زندگی"
            }
        }
        rows.forEachIndexed { index, row ->
            row.setOnClickListener {
                selectedCode = codes[index]
                updateSelection()
            }
        }
        updateSelection()

        val dialog = AlertDialog.Builder(this).setView(panel).create()
        applyButton.setOnClickListener {
            dialog.dismiss()
            if (selectedCode != language) {
                language = selectedCode
                getSharedPreferences("app_settings", MODE_PRIVATE).edit().putString("language", language).apply()
                recreate()
            }
        }
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.92f).toInt(), -2)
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

    private fun showAboutPage() {
        showingQuickAccessPage = true
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(14), dp(18), dp(18)); setBackgroundColor(canvas); layoutDirection = View.LAYOUT_DIRECTION_RTL }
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
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }


    /**
     * Entirely local worship/fiqh index. No network calls are made from this
     * screen. Specific rulings are intentionally not fabricated: each topic
     * points users to the official office archive for a verified ruling.
     */
    private data class OfflineFiqhEntry(
        val category: String,
        val title: String,
        val text: String
    )

    private fun ensureOfflineFiqhBook(): File {
        val target = File(filesDir, "fiqh_source.epub")
        if (!target.exists() || target.length() < 100_000L) {
            assets.open("fiqh_source.epub").use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
        return target
    }

    private fun offlineXmlText(element: Element, tag: String): String {
        val nodes = element.getElementsByTagNameNS("*", tag)
        return if (nodes.length > 0) nodes.item(0)?.textContent?.trim().orEmpty() else ""
    }

    private fun readOfflineFiqhEntries(): List<OfflineFiqhEntry> {
        val book = ensureOfflineFiqhBook()
        ZipFile(book).use { archive ->
            val ncxEntry = archive.getEntry("OEBPS/book.ncx")
                ?: throw IllegalStateException("فهرست کتاب در بسته آفلاین پیدا نشد.")
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                try { setFeature("http://xml.org/sax/features/external-general-entities", false) } catch (_: Exception) {}
                try { setFeature("http://xml.org/sax/features/external-parameter-entities", false) } catch (_: Exception) {}
                try { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) } catch (_: Exception) {}
            }
            val document = archive.getInputStream(ncxEntry).use { factory.newDocumentBuilder().parse(it) }
            val nodes = document.getElementsByTagNameNS("*", "navPoint")
            val entries = ArrayList<OfflineFiqhEntry>(nodes.length)
            for (index in 0 until nodes.length) {
                val element = nodes.item(index) as? Element ?: continue
                val contentNodes = element.getElementsByTagNameNS("*", "content")
                if (contentNodes.length == 0) continue
                val src = (contentNodes.item(0) as? Element)?.getAttribute("src").orEmpty()
                if (src.isBlank() || src.endsWith("no_data.html")) continue
                val parent = element.parentNode as? Element
                val category = if (parent != null && parent.localName == "navPoint") {
                    offlineXmlText(parent, "navLabel").ifBlank { "سایر موضوعات" }
                } else {
                    "سایر موضوعات"
                }
                val title = offlineXmlText(element, "navLabel").ifBlank { category }
                val archivePath = if (src.startsWith("OEBPS/")) src else "OEBPS/$src"
                val page = archive.getEntry(archivePath) ?: continue
                val html = archive.getInputStream(page).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val plain = (if (Build.VERSION.SDK_INT >= 24) {
                    Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY)
                } else {
                    @Suppress("DEPRECATION")
                    Html.fromHtml(html)
                }).toString()
                    .replace('\u00a0', ' ')
                    .replace(Regex("[ \\t]+"), " ")
                    .replace(Regex("\\n{3,}"), "\\n\\n")
                    .trim()
                if (plain.isNotBlank()) entries.add(OfflineFiqhEntry(category, title, plain))
            }
            if (entries.isEmpty()) throw IllegalStateException("متن موضوعات کتاب در بسته آفلاین خالی است.")
            return entries
        }
    }

    private fun showOfflineAhkamPage() {
        showingQuickAccessPage = true
        recordUsage("worship")
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(16))
            setBackgroundColor(canvas)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = FrameLayout(this)
        val back = label("‹  " + tr("بازگشت", "Back", "رجوع"), 14f, navy, true).apply {
            setPadding(dp(10), dp(8), dp(10), dp(8))
            isClickable = true
            setOnClickListener { showingQuickAccessPage = false; showHome() }
        }
        top.addView(back, FrameLayout.LayoutParams(-2, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(tr("احکام و عبادات آفلاین", "Offline rulings & worship", "الأحكام والعبادات دون اتصال"), 18f, navy, true),
            FrameLayout.LayoutParams(-1, dp(44), Gravity.CENTER))
        root.addView(top, match())

        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(10), 0, dp(20))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(18), dp(16), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 37, 101), Color.rgb(15, 105, 190))).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), gold)
            }
        }
        hero.addView(label("🕌", 30f, Color.rgb(255, 224, 153), true), match())
        hero.addView(label(tr("کتابخانه کامل آفلاین احکام و عبادات", "Complete offline rulings library", "مكتبة الأحكام والعبادات دون اتصال"), 17f, white, true), match())
        hero.addView(label("اجوبة‌الاستفتائات  •  Leader.ir", 11f, Color.rgb(235, 243, 255)), match())
        content.addView(hero, match())

        val status = label(tr("در حال آماده‌سازی متن کتاب برای مطالعه آفلاین...", "Preparing the offline book...", "جارٍ إعداد الكتاب للقراءة دون اتصال..."), 12f, muted)
        status.setPadding(dp(8), dp(16), dp(8), dp(12))
        content.addView(status, match())
        setContentView(root)

        Thread {
            try {
                val entries = readOfflineFiqhEntries()
                runOnUiThread { renderOfflineFiqhLibrary(content, entries) }
            } catch (error: Exception) {
                runOnUiThread {
                    status.text = tr(
                        "بسته کتاب آفلاین در نسخه نصب‌شده پیدا نشد یا قابل خواندن نیست. لطفاً نسخه‌ای را نصب کنید که بسته محتوای رسمی در زمان ساخت به آن افزوده شده باشد.\\n\\nجزئیات: " + (error.message ?: "خطای نامشخص"),
                        "The offline book package is missing or unreadable. Install a build that includes the official content package.\\n\\nDetails: " + (error.message ?: "Unknown error"),
                        "حزمة الكتاب غير موجودة أو يتعذر قراءتها. ثبّت إصداراً يتضمن المحتوى الرسمي.\\n\\nالتفاصيل: " + (error.message ?: "خطأ غير معروف")
                    )
                    status.setTextColor(Color.rgb(170, 65, 55))
                }
            }
        }.start()
    }

    private fun renderOfflineFiqhLibrary(container: LinearLayout, entries: List<OfflineFiqhEntry>) {
        container.removeAllViews()
        container.addView(label(
            tr("همه متن کتاب روی همین دستگاه ذخیره و جست‌وجو می‌شود؛ برای مطالعه به اینترنت نیازی نیست.",
                "The full book is stored and searched on this device; reading does not need internet.",
                "يُخزّن الكتاب كاملاً على هذا الجهاز ويمكن البحث فيه دون الحاجة إلى الإنترنت."),
            11f, Color.rgb(34, 112, 82), true
        ).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(Color.rgb(232, 248, 239), 14, Color.rgb(190, 225, 202))
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        val search = EditText(this).apply {
            hint = tr("جست‌وجو در عنوان، پرسش و پاسخ...", "Search titles, questions and answers...", "ابحث في العناوين والأسئلة والأجوبة...")
            textSize = 13f
            setSingleLine(true)
            setTextColor(ink)
            setHintTextColor(muted)
            typeface = bodyTypeface
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(11), dp(13), dp(11))
            background = rounded(white, 14, Color.rgb(211, 226, 241))
        }
        container.addView(search, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val categoryScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val categoryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        categoryScroll.addView(categoryRow)
        container.addView(categoryScroll, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val results = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        container.addView(results, match())
        val categories = listOf(tr("همه", "All", "الكل")) + entries.map { it.category }.distinct()
        val selectedCategory = arrayOf(categories.first())

        fun renderResults() {
            results.removeAllViews()
            val query = search.text.toString().trim()
            val filtered = entries.filter { entry ->
                (selectedCategory[0] == categories.first() || entry.category == selectedCategory[0]) &&
                    (query.isBlank() || entry.title.contains(query, true) || entry.text.contains(query, true) || entry.category.contains(query, true))
            }
            results.addView(label(
                tr("${filtered.size} موضوع از ${entries.size} موضوع", "${filtered.size} of ${entries.size} topics", "${filtered.size} من ${entries.size} موضوع"),
                10f, muted, true
            ).apply { gravity = Gravity.RIGHT; setPadding(0, dp(2), 0, dp(8)) }, match())
            if (filtered.isEmpty()) {
                results.addView(label(tr("نتیجه‌ای پیدا نشد.", "No results found.", "لم يتم العثور على نتائج."), 13f, muted).apply {
                    setPadding(dp(12), dp(20), dp(12), dp(20))
                }, match())
            }
            filtered.take(250).forEach { entry ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    setPadding(dp(13), dp(12), dp(13), dp(12))
                    background = rounded(white, 15, Color.rgb(221, 231, 242))
                    elevation = dp(1).toFloat()
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { showOfflineFiqhDetail(entry) }
                }
                card.addView(label(entry.title, 13f, navy, true).apply { gravity = Gravity.RIGHT }, match())
                card.addView(label(entry.category, 10f, blue).apply { gravity = Gravity.RIGHT; setPadding(0, dp(4), 0, 0) }, match())
                val preview = entry.text.replace("\\n", " ").take(150)
                card.addView(label(preview, 10f, muted).apply {
                    gravity = Gravity.RIGHT
                    maxLines = 2
                    setPadding(0, dp(5), 0, 0)
                }, match())
                results.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
            }
        }

        fun refreshChips() {
            categoryRow.removeAllViews()
            categories.forEach { name ->
                val active = name == selectedCategory[0]
                val item = label(name, 10f, if (active) white else navy, true).apply {
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    background = rounded(if (active) blue else white, 18, if (active) blue else Color.rgb(215, 227, 240))
                    isClickable = true
                    setOnClickListener { selectedCategory[0] = name; refreshChips(); renderResults() }
                }
                categoryRow.addView(item, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(6) })
            }
        }
        refreshChips()
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderResults() }
            override fun afterTextChanged(s: Editable?) {}
        })
        renderResults()
    }

    private fun showOfflineFiqhDetail(entry: OfflineFiqhEntry) {
        showingQuickAccessPage = true
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(16))
            setBackgroundColor(canvas)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = FrameLayout(this)
        val back = label("‹  " + tr("بازگشت به فهرست", "Back to topics", "العودة إلى الموضوعات"), 13f, navy, true).apply {
            setPadding(dp(10), dp(8), dp(10), dp(8))
            isClickable = true
            setOnClickListener { showOfflineAhkamPage() }
        }
        top.addView(back, FrameLayout.LayoutParams(-2, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(entry.title, 16f, navy, true), FrameLayout.LayoutParams(-1, dp(44), Gravity.CENTER))
        root.addView(top, match())
        val scroll = ScrollView(this)
        val body = TextView(this).apply {
            text = entry.text
            textSize = 14f
            setTextColor(ink)
            typeface = bodyTypeface
            gravity = Gravity.RIGHT
            textDirection = View.TEXT_DIRECTION_RTL
            setLineSpacing(dp(5).toFloat(), 1.05f)
            setPadding(dp(14), dp(16), dp(14), dp(16))
            background = rounded(white, 18, Color.rgb(222, 231, 240))
        }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(8) })
        root.addView(label("منبع: اجوبة‌الاستفتائات — پایگاه رسمی Leader.ir", 10f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(9), 0, 0)
        }, match())
        setContentView(root)
    }


    private fun showGamePage() {
        showingQuickAccessPage = true
        recordUsage("game")
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(16))
            setBackgroundColor(canvas)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = FrameLayout(this)
        val back = label("‹  " + tr("بازگشت", "Back", "رجوع"), 14f, navy, true).apply {
            setPadding(dp(10), dp(8), dp(10), dp(8))
            isClickable = true
            setOnClickListener { showingQuickAccessPage = false; showHome() }
        }
        top.addView(back, FrameLayout.LayoutParams(-2, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(tr("بازی دانستنی‌های قرآنی", "Quran knowledge game", "لعبة المعلومات القرآنية"), 18f, navy, true),
            FrameLayout.LayoutParams(-1, dp(44), Gravity.CENTER))
        root.addView(top, match())
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(12), 0, dp(18))
        }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(22), dp(18), dp(22))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 36, 100), Color.rgb(17, 107, 207), Color.rgb(7, 67, 151))).apply {
                cornerRadius = dp(25).toFloat()
                setStroke(dp(1), gold)
            }
        }
        hero.addView(label("🎮", 38f, Color.rgb(255, 224, 153), true), match())
        hero.addView(label(tr("بازی و یادگیری", "Play and learn", "العب والْتعلّم"), 21f, white, true), match())
        hero.addView(label("این قسمت را برای استفاده دوست عزیزم محمد یاسین عزیز و هم سن های او طراحی و توسعه داده ام.", 12f, Color.rgb(245, 248, 255))
            .apply { gravity = Gravity.CENTER; setPadding(dp(5), dp(12), dp(5), dp(4)); setLineSpacing(dp(4).toFloat(), 1f) }, match())
        content.addView(hero, match())
        content.addView(label(tr("یک پرسش کوتاه؛ یک نکته تازه", "A quick question; a new fact", "سؤال قصير ومعلومة جديدة"), 15f, navy, true)
            .apply { gravity = Gravity.CENTER; setPadding(0, dp(18), 0, dp(10)) }, match())
        val question = label("", 16f, navy, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(18), dp(14), dp(18))
            background = rounded(white, 18, Color.rgb(219, 231, 245))
        }
        content.addView(question, match())
        val answerArea = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(12), 0, 0) }
        content.addView(answerArea, match())
        val quiz = listOf(
            Triple("اولین سوره قرآن کریم کدام است؟", listOf("سوره حمد", "سوره بقره", "سوره ناس"), 0),
            Triple("قرآن کریم چند سوره دارد؟", listOf("۱۱۰ سوره", "۱۱۴ سوره", "۱۲۰ سوره"), 1),
            Triple("آخرین سوره قرآن کریم کدام است؟", listOf("فلق", "کوثر", "ناس"), 2)
        )
        var questionIndex = 0
        fun renderQuestion() {
            val item = quiz[questionIndex]
            question.text = persianDigits(item.first)
            answerArea.removeAllViews()
            item.second.forEachIndexed { optionIndex, option ->
                val choice = label(option, 14f, navy, true).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(12), dp(14), dp(12), dp(14))
                    background = rounded(Color.rgb(239, 246, 255), 15, Color.rgb(211, 226, 246))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        val correct = optionIndex == item.third
                        Toast.makeText(this@MainActivity,
                            if (correct) tr("آفرین! پاسخ درست است 🌟", "Correct! Well done 🌟", "أحسنت! إجابة صحيحة 🌟")
                            else tr("این بار درست نبود؛ پاسخ صحیح: " + item.second[item.third], "Not quite. Correct answer: " + item.second[item.third], "ليست صحيحة. الإجابة: " + item.second[item.third]),
                            Toast.LENGTH_LONG).show()
                        questionIndex = (questionIndex + 1) % quiz.size
                        renderQuestion()
                    }
                }
                answerArea.addView(choice, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
            }
        }
        renderQuestion()
        content.addView(label(tr("این بازی کاملاً آفلاین است و پاسخ‌ها داخل برنامه قرار دارند.", "This game is fully offline; all questions are bundled in the app.", "هذه اللعبة تعمل دون اتصال وجميع الأسئلة مضمنة في التطبيق."), 10f, muted)
            .apply { gravity = Gravity.CENTER; setPadding(0, dp(14), 0, 0) }, match())
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun showCalendarPage() {
        showingQuickAccessPage = true
        recordUsage("calendar")
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(16)); setBackgroundColor(canvas); layoutDirection = View.LAYOUT_DIRECTION_RTL }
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
            setContentView(root); return
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(20)) }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val solarNames = arrayOf("فروردین","اردیبهشت","خرداد","تیر","مرداد","شهریور","مهر","آبان","آذر","دی","بهمن","اسفند")
        val lunarNames = arrayOf("محرم","صفر","ربیع‌الاول","ربیع‌الثانی","جمادی‌الاول","جمادی‌الثانی","رجب","شعبان","رمضان","شوال","ذیقعده","ذیحجه")
        val solarLocale = android.icu.util.ULocale("fa_IR@calendar=persian")
        val lunarLocale = android.icu.util.ULocale("ar_SA@calendar=islamic-umalqura")
        val today = java.util.Date()
        val offset = intArrayOf(0)
        var selectedDate = today
        val reminders = getSharedPreferences("calendar_reminders", MODE_PRIVATE)
        fun key(date: java.util.Date) = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(date)
        fun events(date: java.util.Date): List<String> {
            val p = android.icu.util.Calendar.getInstance(solarLocale).apply { time = date }
            val h = android.icu.util.Calendar.getInstance(lunarLocale).apply { time = date }
            val sm = p.get(android.icu.util.Calendar.MONTH) + 1
            val sd = p.get(android.icu.util.Calendar.DAY_OF_MONTH)
            val lm = h.get(android.icu.util.Calendar.MONTH) + 1
            val ld = h.get(android.icu.util.Calendar.DAY_OF_MONTH)
            val out = mutableListOf<String>()
            if (sm == 1 && sd == 1) out.add("نوروز")
            if (sm == 1 && sd == 13) out.add("روز طبیعت")
            when (lm to ld) {
                1 to 1 -> out.add("آغاز سال قمری")
                1 to 10 -> out.add("عاشورای حسینی")
                2 to 20 -> out.add("اربعین حسینی")
                3 to 17 -> out.add("میلاد پیامبر اکرم (ص)")
                7 to 13 -> out.add("ولادت امام علی (ع)")
                8 to 15 -> out.add("ولادت امام مهدی (عج)")
                9 to 1 -> out.add("آغاز ماه مبارک رمضان")
                9 to 21 -> out.add("شهادت امیرالمؤمنین (ع)")
                10 to 1 -> out.add("عید سعید فطر")
                12 to 10 -> out.add("عید قربان")
                12 to 18 -> out.add("عید غدیر خم")
            }
            return out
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
            weekdays.forEach { weekRow.addView(label(it, 11f, muted, true), LinearLayout.LayoutParams(0, dp(30), 1f)) }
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
                        LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(0, dp(3), 0, dp(3))
                            background = rounded(if (selected) Color.rgb(222,239,255) else white, 10, if (selected) blue else if (todayCell) gold else Color.rgb(232,237,243))
                            isClickable = true
                            addView(label(persianDigits(n.toString()), 14f, if (selected) blue else ink, true), match())
                            addView(label(persianDigits(lunar.get(android.icu.util.Calendar.DAY_OF_MONTH).toString()), 9f, muted), match())
                            if (hasReminder) addView(View(this@MainActivity).apply { background = rounded(gold, 3) }, LinearLayout.LayoutParams(dp(16), dp(2)))
                            setOnClickListener { selectedDate = d; renderMonth() }
                        }
                    }
                    row.addView(cell, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(2); marginEnd = dp(2); bottomMargin = dp(3) })
                }
                content.addView(row, match())
            }
            content.addView(label(tr("عدد بزرگ: شمسی  •  عدد کوچک: قمری  •  نقطه: یادآور", "Large: Solar  •  Small: lunar  •  Dot: reminder", "الكبير: شمسي  •  الصغير: هجري  •  النقطة: تذكير"), 9f, muted).apply { gravity = Gravity.CENTER; setPadding(0, dp(7), 0, dp(10)) }, match())
            val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(13), dp(14), dp(13)); background = rounded(white, 18, Color.rgb(225,233,241)) }
            panel.addView(label(tr("مناسبت‌ها و یادآوری روز", "Daily occasions & reminder", "مناسبات وتذكير اليوم"), 14f, navy, true).apply { gravity = Gravity.RIGHT }, match())
            val todaysEvents = events(selectedDate)
            val saved = reminders.getString(key(selectedDate), "") ?: ""
            if (todaysEvents.isEmpty() && saved.isBlank()) panel.addView(label(tr("مناسبتی برای این روز ثبت نشده است.", "No occasion is listed for this date.", "لا توجد مناسبة مدرجة لهذا اليوم."), 11f, muted).apply { gravity = Gravity.RIGHT; setPadding(0, dp(9), 0, 0) }, match())
            todaysEvents.forEach { event -> panel.addView(label("✦  " + event, 12f, ink, true).apply { gravity = Gravity.RIGHT; setPadding(0, dp(8), 0, 0) }, match()) }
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
                            renderMonth()
                        }
                        .setNegativeButton(if (saved.isNotBlank()) tr("حذف", "Delete", "حذف") else tr("انصراف", "Cancel", "إلغاء")) { _, _ ->
                            if (saved.isNotBlank()) {
                                reminders.edit().remove(key(selectedDate)).apply()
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

    private fun navigationIcon(kind: String): View = object : View(this) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        private fun fill(color: Int) {
            paint.style = Paint.Style.FILL
            paint.color = color
            paint.strokeWidth = dp(2).toFloat()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val u = minOf(width, height).toFloat() * 0.88f

            when (kind) {
                "home" -> {
                    // Bright, layered little house: orange roof, blue walls and sunny details.
                    fill(Color.rgb(255, 190, 83))
                    canvas.drawRoundRect(RectF(cx + u*.20f, cy-u*.43f, cx+u*.34f, cy-u*.12f), u*.035f, u*.035f, paint)
                    val roof = Path().apply {
                        moveTo(cx-u*.48f, cy-u*.015f)
                        lineTo(cx-u*.39f, cy-u*.12f)
                        lineTo(cx, cy-u*.49f)
                        lineTo(cx+u*.39f, cy-u*.12f)
                        lineTo(cx+u*.48f, cy-u*.015f)
                        close()
                    }
                    fill(Color.rgb(244, 133, 65))
                    canvas.drawPath(roof, paint)
                    fill(Color.rgb(48, 139, 218))
                    canvas.drawRoundRect(RectF(cx-u*.35f, cy-u*.08f, cx+u*.35f, cy+u*.43f), u*.065f, u*.065f, paint)
                    fill(Color.rgb(255, 222, 125))
                    canvas.drawRoundRect(RectF(cx-u*.085f, cy+u*.16f, cx+u*.085f, cy+u*.43f), u*.035f, u*.035f, paint)
                    fill(Color.rgb(224, 247, 255))
                    canvas.drawRoundRect(RectF(cx-u*.255f, cy+u*.035f, cx-u*.105f, cy+u*.18f), u*.025f, u*.025f, paint)
                    canvas.drawRoundRect(RectF(cx+u*.105f, cy+u*.035f, cx+u*.255f, cy+u*.18f), u*.025f, u*.025f, paint)
                    fill(Color.rgb(255, 177, 69))
                    canvas.drawCircle(cx+u*.045f, cy+u*.29f, u*.018f, paint)
                }
                "calendar" -> {
                    // Rounded calendar tile with coral header, golden rings and colorful date marks.
                    fill(Color.rgb(36, 112, 184))
                    canvas.drawRoundRect(RectF(cx-u*.41f, cy-u*.34f, cx+u*.41f, cy+u*.42f), u*.12f, u*.12f, paint)
                    fill(Color.rgb(54, 153, 222))
                    canvas.drawRoundRect(RectF(cx-u*.38f, cy-u*.36f, cx+u*.38f, cy+u*.37f), u*.11f, u*.11f, paint)
                    fill(Color.rgb(247, 119, 96))
                    canvas.drawRoundRect(RectF(cx-u*.38f, cy-u*.36f, cx+u*.38f, cy-u*.105f), u*.10f, u*.10f, paint)
                    fill(Color.rgb(255, 222, 125))
                    canvas.drawRoundRect(RectF(cx-u*.245f, cy-u*.49f, cx-u*.14f, cy-u*.20f), u*.05f, u*.05f, paint)
                    canvas.drawRoundRect(RectF(cx+u*.14f, cy-u*.49f, cx+u*.245f, cy-u*.20f), u*.05f, u*.05f, paint)
                    val dates = intArrayOf(Color.WHITE, Color.WHITE, Color.rgb(255,220,125), Color.WHITE, Color.rgb(255,220,125), Color.WHITE)
                    var index = 0
                    for (row in 0..1) for (col in 0..2) {
                        fill(dates[index++])
                        val x = cx-u*.23f+col*u*.23f
                        val y = cy+u*.025f+row*u*.20f
                        canvas.drawRoundRect(RectF(x-u*.055f,y-u*.045f,x+u*.055f,y+u*.045f),u*.025f,u*.025f,paint)
                    }
                }
                "about" -> {
                    // Friendly layered information badge, drawn in the same flat game-like palette.
                    fill(Color.rgb(20, 119, 111))
                    canvas.drawCircle(cx, cy+u*.025f, u*.44f, paint)
                    fill(Color.rgb(43, 183, 155))
                    canvas.drawCircle(cx, cy-u*.015f, u*.38f, paint)
                    fill(Color.rgb(112, 224, 194))
                    canvas.drawCircle(cx-u*.13f, cy-u*.16f, u*.10f, paint)
                    fill(Color.WHITE)
                    canvas.drawCircle(cx, cy-u*.17f, u*.055f, paint)
                    paint.style = Paint.Style.STROKE
                    paint.color = Color.WHITE
                    paint.strokeWidth = u*.105f
                    paint.strokeCap = Paint.Cap.ROUND
                    canvas.drawLine(cx, cy-u*.015f, cx, cy+u*.20f, paint)
                    paint.style = Paint.Style.FILL
                    canvas.drawRoundRect(RectF(cx-u*.13f,cy+u*.17f,cx+u*.13f,cy+u*.27f),u*.045f,u*.045f,paint)
                }
                else -> {
                    fill(Color.rgb(116, 92, 205))
                    canvas.drawRoundRect(RectF(cx-u*.46f,cy-u*.27f,cx+u*.46f,cy+u*.29f),u*.22f,u*.22f,paint)
                    fill(Color.WHITE)
                    canvas.drawRoundRect(RectF(cx-u*.31f,cy-u*.045f,cx-u*.09f,cy+u*.045f),u*.025f,u*.025f,paint)
                    canvas.drawRoundRect(RectF(cx-u*.245f,cy-u*.11f,cx-u*.155f,cy+u*.11f),u*.025f,u*.025f,paint)
                    fill(Color.rgb(255,205,87))
                    canvas.drawCircle(cx+u*.20f,cy-u*.055f,u*.075f,paint)
                    fill(Color.rgb(255,112,111))
                    canvas.drawCircle(cx+u*.32f,cy+u*.09f,u*.075f,paint)
                }
            }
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