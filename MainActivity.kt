package ir.sepehr.zadalmaad

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.graphics.Color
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
    private fun tr(fa: String, en: String, ar: String): String = when (language) { "en" -> en; "ar" -> ar; else -> fa }
    private val navy = Color.rgb(9, 48, 112)
    private val blue = Color.rgb(17, 103, 207)
    private val blueLight = Color.rgb(231, 246, 255)
    private val gold = Color.rgb(205, 164, 79)
    private val ink = Color.rgb(34, 49, 67)
    private val muted = Color.rgb(116, 132, 148)
    private val canvas = Color.rgb(244, 250, 253)
    private val white = Color.WHITE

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
        top.addView(actionIcon("⌕", tr("جستجو", "Search", "بحث")) { showSearchPopup() }.apply {
            translationY = -dp(3).toFloat()
        }, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.START or Gravity.CENTER_VERTICAL))
        header.addView(top, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, dp(76)
        ))

        // Search is opened from the header and floats above the home screen.
        page.addView(header, match())

        // Quick category chips
        val categories = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            clipToPadding = false
        }
        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(16), 0, dp(18))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        listOf(tr("قرآن کریم", "Holy Quran", "القرآن الكريم"), tr("ادعیه", "Prayers", "الأدعية"), tr("اذکار", "Remembrances", "الأذكار"), tr("مناسبت‌ها", "Occasions", "المناسبات"), tr("عبادات", "Worship", "العبادات")).forEachIndexed { index, item ->
            val chip = label(item, 12f, if (index == 0) white else navy, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(18), dp(10), dp(18), dp(10))
                background = rounded(if (index == 0) blue else white, 22,
                    if (index == 0) gold else Color.rgb(225, 235, 243))
                isClickable = true
                setOnClickListener { toast(item) }
            }
            val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40)).apply {
                marginStart = dp(6); marginEnd = dp(6)
            }
            chipRow.addView(chip, p)
        }
        categories.addView(chipRow)
        page.addView(categories, match())

        // Daily Quran verse card with a moonlit photographic background.
        val featured = FrameLayout(this).apply {
            background = rounded(Color.rgb(5, 24, 58), 22, gold)
            clipToOutline = true
            elevation = dp(4).toFloat()
        }
        val moonImage = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(R.drawable.verse_moon)
            contentDescription = tr("ماه درخشان در آسمان شب", "Bright moon in the night sky", "قمر مضيء في سماء الليل")
        }
        featured.addView(moonImage, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        val shade = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.argb(238, 3, 18, 48), Color.argb(28, 3, 18, 48)))
        }
        featured.addView(shade, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        val verseHeading = label(tr("آیه امروز", "Verse of the day", "آية اليوم"), 15f, Color.rgb(255, 224, 153), true).apply {
            gravity = Gravity.RIGHT
        }
        val verseArabic = label(tr("در حال دریافت آیه امروز...", "Loading today's verse...", "جارٍ تحميل آية اليوم..."), 15f, Color.rgb(255, 242, 211), true).apply {
            gravity = Gravity.RIGHT
            textDirection = View.TEXT_DIRECTION_RTL
            setLineSpacing(dp(2).toFloat(), 1.0f)
            maxLines = 2
        }
        val verseTranslation = label("", 11f, white).apply {
            gravity = Gravity.RIGHT
            textDirection = View.TEXT_DIRECTION_RTL
            setLineSpacing(dp(1).toFloat(), 1.0f)
            maxLines = 2
        }
        val verseReference = label("", 10f, Color.rgb(255, 224, 153), true).apply {
            gravity = Gravity.RIGHT
        }
        val verseAttribution = label(
            tr("ترجمه: مرکز رواد، نسخه ۱.۱.۳ • منبع: QuranEnc.com",
               "Translation: Rowwad Center, v1.0.21 • Source: QuranEnc.com",
               "المصدر: QuranEnc.com"),
            8f, Color.rgb(205, 220, 241)
        ).apply { gravity = Gravity.RIGHT }
        val featureText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(14), 0, dp(14))
            addView(verseHeading, match())
            addView(verseArabic, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) })
            addView(verseTranslation, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(7) })
            addView(verseReference, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) })
            addView(verseAttribution, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) })
        }
        val textWidth = (resources.displayMetrics.widthPixels / resources.displayMetrics.density * 0.70f).toInt()
        featured.addView(featureText, FrameLayout.LayoutParams(
            dp(textWidth.coerceAtLeast(220)), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.LEFT
        ).apply { leftMargin = dp(16); rightMargin = dp(64) })
        val featuredParams = match().apply {
            height = dp(218)
            bottomMargin = dp(22)
        }
        page.addView(featured, featuredParams)
        loadDailyVerse(verseArabic, verseTranslation, verseReference)

        val reminder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(15), dp(18), dp(15))
            background = rounded(Color.rgb(255, 252, 244), 18, Color.rgb(232, 211, 165))
        }
        reminder.addView(label(tr("یادآوری معنوی", "Spiritual reminder", "تذكير إيماني"), 14f, navy, true).apply { gravity = Gravity.RIGHT })
        reminder.addView(label(tr("امروز زمانی کوتاه را به تلاوت و ذکر اختصاص دهید.", "Set aside a little time today for recitation and remembrance.", "خصص اليوم وقتاً قصيراً للتلاوة والذكر."), 12f, muted).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(7), 0, 0)
        })
        page.addView(reminder, match().apply { bottomMargin = dp(18) })

        page.addView(label(tr("دسترسی سریع", "Quick access", "الوصول السريع"), 17f, ink, true).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(2), 0, dp(2), dp(12))
        }, match())

        val tiles = listOf(
            Tile(tr("قرآن کریم", "Holy Quran", "القرآن الكريم"), "۞", tr("تلاوت و مطالعه", "Recitation and reading", "التلاوة والقراءة")),
            Tile(tr("ترجمه و تفسیر", "Translation & Tafsir", "الترجمة والتفسير"), "文", tr("معانی آیات", "Meanings of verses", "معاني الآيات")),
            Tile(tr("ادعیه و زیارات", "Prayers & Ziyarat", "الأدعية والزيارات"), "✧", tr("مناجات و زیارت", "Supplications and visits", "المناجاة والزيارة")),
            Tile(tr("احکام و عبادات", "Rulings & Worship", "الأحكام والعبادات"), "☾", tr("راهنمای اعمال", "Worship guidance", "دليل العبادات")),
            Tile(tr("تقویم و مناسبت‌ها", "Calendar & Occasions", "التقويم والمناسبات"), "▦", tr("روزهای ویژه", "Special days", "الأيام الخاصة")),
            Tile(tr("ذکرشمار", "Dhikr Counter", "عداد الذكر"), "◉", tr("ذکر و صلوات", "Dhikr and Salawat", "الذكر والصلوات"))
        )
        tiles.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            pair.forEach { tile ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(10), dp(15), dp(10), dp(14))
                    background = rounded(white, 18, Color.rgb(231, 237, 241))
                    elevation = dp(2).toFloat()
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        if (tile.title == tr("ذکرشمار", "Dhikr Counter", "عداد الذكر")) showDhikrCounter()
                        else if (tile.title == tr("تقویم و مناسبت‌ها", "Calendar & Occasions", "التقويم والمناسبات")) showCalendarPage()
                        else showQuickAccessPage()
                    }
                }
                val icon = label(tile.symbol, 26f, gold, true).apply {
                    gravity = Gravity.CENTER
                    background = rounded(Color.rgb(255, 249, 235), 30, Color.rgb(239, 221, 181))
                }
                card.addView(icon, LinearLayout.LayoutParams(dp(52), dp(52)))
                card.addView(label(tile.title, 14f, ink, true).apply {
                    setPadding(0, dp(9), 0, dp(3))
                })
                card.addView(label(tile.subtitle, 10f, muted))
                val p = LinearLayout.LayoutParams(0, dp(132), 1f).apply {
                    marginStart = dp(5); marginEnd = dp(5); bottomMargin = dp(11)
                }
                row.addView(card, p)
            }
            page.addView(row, match())
        }

        page.addView(label(tr("زادالمعاد  •  طراحی توسط سپهر جهانبخش", "Zad Al-Maad • Designed by Sepehr Jahanbakhsh", "زاد المعاد • تصميم سپهر جهانبخش"), 11f, muted).apply {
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
        listOf(Triple("⌂", tr("خانه", "Home", "الرئيسية"), true), Triple("▦", tr("تقویم", "Calendar", "التقويم"), false),
            Triple("◉", tr("نشان‌شده‌ها", "Bookmarks", "المحفوظات"), false), Triple("♙", tr("کاربری", "Profile", "الحساب"), false)).forEach { item ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                setOnClickListener {
                    if (item.second == tr("تقویم", "Calendar", "التقويم")) showCalendarPage()
                    else toast(item.second)
                }
            }
            cell.addView(label(item.first, 22f, if (item.third) blue else muted, true))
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


    private fun showSearchPopup() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(18))
            background = rounded(white, 24, Color.rgb(218, 230, 242))
        }
        panel.addView(label(tr("جستجو در زادالمعاد", "Search Zad Al-Maad", "ابحث في زاد المعاد"), 18f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(0, 0, 0, dp(14))
        }, match())
        val field = EditText(this).apply {
            hint = tr("نام سوره، دعا، ذکر یا مناسبت...", "Surah, prayer, dhikr or occasion...", "اسم السورة أو الدعاء أو الذكر...")
            textSize = 14f
            setTextColor(ink)
            setHintTextColor(muted)
            background = rounded(Color.rgb(245, 249, 253), 15, Color.rgb(220, 230, 240))
            setPadding(dp(15), dp(12), dp(15), dp(12))
            setSingleLine(true)
            gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        panel.addView(field, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(54)))
        val dialog = AlertDialog.Builder(this).setView(panel).create()
        field.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val query = field.text.toString().trim()
                if (query.isNotEmpty()) toast(tr("جستجو برای: $query", "Searching: $query", "البحث عن: $query"))
                dialog.dismiss()
                true
            } else false
        }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setOnShowListener { dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.88f).toInt(), -2) }
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.88f).toInt(), -2)
        field.requestFocus()
    }

    private fun showDhikrCounter() {
        showingQuickAccessPage = true
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val dhikrOptions = arrayOf(
            tr("صلوات", "Salawat", "الصلوات"),
            tr("سُبْحَانَ اللَّهِ", "Subhan Allah", "سبحان الله"),
            tr("الْحَمْدُ لِلَّهِ", "Alhamdulillah", "الحمد لله"),
            tr("اللَّهُ أَكْبَرُ", "Allahu Akbar", "الله أكبر"),
            tr("لَا إِلَٰهَ إِلَّا اللَّهُ", "La ilaha illa Allah", "لا إله إلا الله"),
            tr("أَسْتَغْفِرُ اللَّهَ", "Astaghfirullah", "أستغفر الله")
        )
        var selectedIndex = 0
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
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    background = rounded(if (index == selectedIndex) Color.rgb(232, 244, 255) else Color.rgb(247, 249, 252), 16,
                        if (index == selectedIndex) blue else Color.rgb(231, 236, 242))
                    isClickable = true
                    setOnClickListener {
                        selectedIndex = index
                        selected.text = phrase
                        dialog.dismiss()
                    }
                }
                row.addView(label("✦", 18f, gold, true), LinearLayout.LayoutParams(dp(30), dp(38)))
                row.addView(label(phrase, 17f, navy, true).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT },
                    LinearLayout.LayoutParams(0, dp(38), 1f))
                row.addView(label(if (index == selectedIndex) "✓" else "›", 18f, blue, true))
                choices.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(62)).apply {
                    bottomMargin = dp(8)
                })
            }
            listScroll.addView(choices)
            listPanel.addView(listScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)))
            dialog = AlertDialog.Builder(this).setView(listPanel).create()
            dialog.show()
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.90f).toInt(), -2)
        }

        val countCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(22), dp(18), dp(24))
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
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(8), 0, dp(6))
        }
        countCard.addView(counter, match())
        countCard.addView(label(tr("هر لمس، یک گام به سوی آرامش", "Each tap, a step toward serenity", "كل ضغطة خطوة نحو السكينة"), 10f, Color.rgb(255, 226, 164)), match())
        root.addView(countCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(190)).apply {
            topMargin = dp(26)
        })
        root.addView(label(tr("برای هر بار ذکر، دکمهٔ شمارش را لمس کنید", "Tap the count button once for each remembrance", "اضغط زر العد مرة لكل ذكر"), 12f, muted).apply {
            gravity = Gravity.CENTER
        }, match())

        val countButton = TextView(this).apply {
            text = tr("＋  شمارش", "＋  Count", "＋  عد")
            textSize = 19f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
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

    private fun releaseNotesFor(version: String): String = when (version) {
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
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            background = rounded(white, 24, Color.rgb(224, 232, 241))
        }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(22), dp(16), dp(22))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(8, 54, 125), Color.rgb(19, 112, 199))).apply { cornerRadius = dp(20).toFloat() }
        }
        hero.addView(label("✧", 34f, Color.rgb(255, 224, 153), true), match())
        hero.addView(label(tr("به‌روزرسانی زادالمعاد", "Zad Al-Maad update", "تحديث زاد المعاد"), 19f, white, true), match())
        hero.addView(label(tr("نسخه $version", "Version $version", "الإصدار $version"), 13f, Color.rgb(255, 226, 164)), match())
        panel.addView(hero, match())
        panel.addView(label(tr("تغییرات این نسخه", "What’s new", "ما الجديد"), 16f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(18), 0, dp(10))
        }, match())
        notes.split("\n").forEach { line ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(9), dp(10), dp(9))
                background = rounded(Color.rgb(244, 249, 253), 12)
            }
            item.addView(label("✦", 15f, gold, true), LinearLayout.LayoutParams(dp(26), LinearLayout.LayoutParams.WRAP_CONTENT))
            item.addView(label(line.removePrefix("• ").trim(), 12f, ink).apply { gravity = Gravity.RIGHT }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val p = match().apply { bottomMargin = dp(7) }
            panel.addView(item, p)
        }
        AlertDialog.Builder(this)
            .setView(panel)
            .setPositiveButton(tr("متوجه شدم", "Got it", "حسناً")) { _, _ ->
                prefs.edit().putString("last_release_notes_version", version).apply()
            }
            .setOnCancelListener {
                prefs.edit().putString("last_release_notes_version", version).apply()
            }
            .show()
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
        hero.addView(label("🌐", 28f, Color.rgb(255, 226, 164), true), match())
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
            row.addView(label(if (index == 0) "ع" else if (index == 1) "A" else "ض", 20f, gold, true),
                LinearLayout.LayoutParams(dp(38), dp(38)))
            row.addView(label(labels[index], 15f, navy, true).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
            }, LinearLayout.LayoutParams(0, dp(38), 1f))
            row.addView(label(if (active) "✓" else "›", 19f, blue, true))
            panel.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58)).apply {
                topMargin = dp(7)
            })
        }
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.88f).toInt(), -2)
    }

    private fun showCalendarPage() {
        showingQuickAccessPage = true
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(20))
            setBackgroundColor(canvas)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = FrameLayout(this)
        val back = label("‹  " + tr("بازگشت", "Back", "رجوع"), 14f, navy, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            isClickable = true
            setOnClickListener {
                showingQuickAccessPage = false
                showHome()
            }
        }
        top.addView(back, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(tr("تقویم", "Calendar", "التقويم"), 21f, navy, true),
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(44), Gravity.CENTER))
        root.addView(top, match())
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(12), 0, dp(20)) }
        val today = java.util.Date()
        if (Build.VERSION.SDK_INT >= 24) {
            val locale = java.util.Locale("fa", "IR")
            val persian = android.icu.util.Calendar.getInstance(android.icu.util.ULocale("fa_IR@calendar=persian")).apply { time = today }
            val hijri = android.icu.util.Calendar.getInstance(android.icu.util.ULocale("ar_SA@calendar=islamic-umalqura")).apply { time = today }
            val monthNames = arrayOf("فروردین","اردیبهشت","خرداد","تیر","مرداد","شهریور","مهر","آبان","آذر","دی","بهمن","اسفند")
            val hijriNames = arrayOf("محرم","صفر","ربیع‌الاول","ربیع‌الثانی","جمادی‌الاول","جمادی‌الثانی","رجب","شعبان","رمضان","شوال","ذیقعده","ذیحجه")
            val month = persian.get(android.icu.util.Calendar.MONTH)
            val year = persian.get(android.icu.util.Calendar.YEAR)
            val day = persian.get(android.icu.util.Calendar.DAY_OF_MONTH)
            val hijriDay = hijri.get(android.icu.util.Calendar.DAY_OF_MONTH)
            val hijriMonth = hijriNames[hijri.get(android.icu.util.Calendar.MONTH).coerceIn(0, 11)]
            val hijriYear = hijri.get(android.icu.util.Calendar.YEAR)
            val hero = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(18), dp(20), dp(18), dp(20))
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.rgb(7, 48, 112), Color.rgb(20, 119, 207))).apply {
                    cornerRadius = dp(22).toFloat()
                    setStroke(dp(1), gold)
                }
            }
            hero.addView(label(tr("امروز", "Today", "اليوم"), 12f, Color.rgb(224, 239, 255)), match())
            hero.addView(label("${persianDigits(day.toString())} ${monthNames[month]} ${persianDigits(year.toString())}", 22f, white, true), match())
            hero.addView(label("${persianDigits(hijriDay.toString())} ${hijriMonth} ${persianDigits(hijriYear.toString())} هـ", 14f, Color.rgb(255, 226, 164), true), match())
            content.addView(hero, match())
            content.addView(label("${monthNames[month]} ${persianDigits(year.toString())}  •  ${hijriMonth} ${persianDigits(hijriYear.toString())} هـ", 16f, navy, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(22), 0, dp(14))
            }, match())
            val weekdays = arrayOf("ش", "ی", "د", "س", "چ", "پ", "ج")
            val headerRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            weekdays.forEach { name -> headerRow.addView(label(name, 12f, muted, true), LinearLayout.LayoutParams(0, dp(34), 1f)) }
            content.addView(headerRow, match())
            val monthCalendar = android.icu.util.Calendar.getInstance(android.icu.util.ULocale("fa_IR@calendar=persian")).apply {
                time = today
                set(android.icu.util.Calendar.DAY_OF_MONTH, 1)
            }
            val firstOffset = (monthCalendar.get(android.icu.util.Calendar.DAY_OF_WEEK) - android.icu.util.Calendar.SATURDAY + 7) % 7
            val daysInMonth = monthCalendar.getActualMaximum(android.icu.util.Calendar.DAY_OF_MONTH)
            val totalCells = ((firstOffset + daysInMonth + 6) / 7) * 7
            var current = 1
            for (week in 0 until totalCells / 7) {
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
                for (column in 0 until 7) {
                    val cellIndex = week * 7 + column
                    val cell: View = if (cellIndex < firstOffset || current > daysInMonth) {
                        label("", 12f, muted)
                    } else {
                        val persianDay = current++
                        val cellDate = android.icu.util.Calendar.getInstance(android.icu.util.ULocale("fa_IR@calendar=persian")).apply {
                            time = today
                            set(android.icu.util.Calendar.DAY_OF_MONTH, persianDay)
                        }.time
                        val cellHijri = android.icu.util.Calendar.getInstance(android.icu.util.ULocale("ar_SA@calendar=islamic-umalqura")).apply { time = cellDate }
                        val isToday = persianDay == day
                        LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER
                            setPadding(0, dp(5), 0, dp(5))
                            background = rounded(if (isToday) Color.rgb(224, 241, 255) else white, 12,
                                if (isToday) blue else Color.rgb(232, 237, 243))
                            addView(label(persianDigits(persianDay.toString()), 14f, if (isToday) blue else ink, true), match())
                            addView(label(persianDigits(cellHijri.get(android.icu.util.Calendar.DAY_OF_MONTH).toString()), 9f, muted), match())
                        }
                    }
                    row.addView(cell, LinearLayout.LayoutParams(0, dp(58), 1f).apply {
                        marginStart = dp(2); marginEnd = dp(2); bottomMargin = dp(4)
                    })
                }
                content.addView(row, match())
            }
            content.addView(label(tr("عدد بزرگ: هجری شمسی  •  عدد کوچک: هجری قمری", "Large number: Solar Hijri  •  Small number: Hijri lunar", "الرقم الكبير: شمسي  •  الصغير: هجري قمري"), 10f, muted).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, 0)
            }, match())
        } else {
            content.addView(label(tr("برای نمایش تقویم مشترک هجری شمسی و قمری، اندروید ۷ یا بالاتر لازم است.", "Android 7 or later is required for the combined calendar.", "يلزم أندرويد ٧ أو أحدث لعرض التقويمين."), 14f, ink).apply {
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(30), dp(20), dp(30))
            }, match())
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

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
            if (bold) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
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
