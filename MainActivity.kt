package ir.sepehr.zadalmaad

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val ink = Color.rgb(19, 47, 45)
    private val emerald = Color.rgb(7, 91, 79)
    private val gold = Color.rgb(190, 145, 65)
    private val paper = Color.rgb(247, 246, 239)
    private val muted = Color.rgb(111, 126, 119)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(5, 65, 61)
        window.navigationBarColor = white
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL

        val root = FrameLayout(this).apply { setBackgroundColor(paper) }
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            setPadding(0, 0, 0, dp(88))
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(22))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 65, 61), Color.rgb(11, 111, 99), Color.rgb(13, 83, 91))
            ).apply {
                cornerRadii = floatArrayOf(0f,0f,0f,0f,dp(28).toFloat(),dp(28).toFloat(),dp(28).toFloat(),dp(28).toFloat())
            }
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        brand.addView(label("زادالمعاد", 25f, white, true))
        brand.addView(label("همراه روزانه بندگی و آرامش", 11f, Color.rgb(220, 230, 218)))
        top.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(circleAction("⚙", "تنظیمات"), LinearLayout.LayoutParams(dp(44), dp(44)))
        header.addView(top, full())

        val search = EditText(this).apply {
            hint = "جست‌وجوی دعا، ذکر، مناسبت و اعمال..."
            textSize = 14f
            setSingleLine(true)
            setTextColor(ink)
            setHintTextColor(muted)
            gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
            setPadding(dp(18), 0, dp(18), 0)
            background = rounded(white, 18)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        header.addView(search, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(20) })
        page.addView(header, full())

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(22))
        }
        body.addView(sectionTitle("دسترسی سریع", "همیشه در دسترس"), full())
        val chipsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        listOf("امروز", "تعقیبات", "مناجات", "زیارات", "مناسبت‌ها").forEachIndexed { index, s ->
            val chip = label(s, 13f, if (index == 0) white else emerald, index == 0).apply {
                setPadding(dp(17), dp(10), dp(17), dp(10))
                background = rounded(if (index == 0) emerald else white, 24, if (index == 0) emerald else Color.rgb(226, 229, 218))
                setOnClickListener { toast("بخش $s") }
            }
            chips.addView(chip, LinearLayout.LayoutParams(-2, dp(40)).apply { marginStart = dp(7) })
        }
        chipsScroll.addView(chips)
        body.addView(chipsScroll, LinearLayout.LayoutParams(-1, dp(46)).apply { bottomMargin = dp(18) })

        val daily = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = rounded(Color.rgb(255, 253, 247), 22, Color.rgb(232, 220, 191))
        }
        val dailyText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        dailyText.addView(label("برنامه معنوی امروز", 17f, ink, true))
        dailyText.addView(label("ذکر روزانه، اعمال و یادآوری‌ها", 12f, muted).apply { setPadding(0, dp(6), 0, dp(10)) })
        dailyText.addView(label("مشاهده اعمال  ←", 12f, white, true).apply {
            setPadding(dp(13), dp(9), dp(13), dp(9))
            background = rounded(gold, 18)
            setOnClickListener { toast("اعمال روزانه") }
        })
        daily.addView(dailyText, LinearLayout.LayoutParams(0, -2, 1f))
        daily.addView(label("☼", 34f, gold).apply {
            background = rounded(Color.rgb(249, 239, 213), 40)
        }, LinearLayout.LayoutParams(dp(68), dp(68)))
        body.addView(daily, full().apply { bottomMargin = dp(24) })

        body.addView(sectionTitle("گنجینه زادالمعاد", "مجموعه‌ای برای هر روز"), full())
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val items = listOf(
            Triple("قرآن کریم", "تلاوت و ختم قرآن", "۞"),
            Triple("ادعیه و مناجات", "دعاهای روزانه و منتخب", "✧"),
            Triple("زیارات", "زیارت‌نامه‌های معتبر", "⌑"),
            Triple("نماز و تعقیبات", "نمازهای مستحبی و اعمال", "☾"),
            Triple("ذکرشمار", "ذکر و صلوات روزانه", "◉"),
            Triple("مناسبت‌ها", "تقویم و اعمال ویژه", "❋"),
            Triple("احکام و آداب", "راهنمای عبادت", "◇"),
            Triple("کتابخانه", "متون و منابع", "▤")
        )
        items.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            pair.forEach { item ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(14), dp(8), dp(14))
                    background = rounded(white, 18, Color.rgb(235, 232, 219))
                    elevation = dp(2).toFloat()
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { toast("بخش «${item.first}»") }
                }
                card.addView(label(item.third, 25f, gold).apply {
                    background = rounded(Color.rgb(250, 245, 231), 32)
                }, LinearLayout.LayoutParams(dp(54), dp(54)))
                card.addView(label(item.first, 14f, ink, true).apply { setPadding(0, dp(9), 0, dp(3)) })
                card.addView(label(item.second, 10f, muted))
                row.addView(card, LinearLayout.LayoutParams(0, dp(132), 1f).apply {
                    marginStart = dp(5); marginEnd = dp(5); bottomMargin = dp(10)
                })
            }
            grid.addView(row, full())
        }
        body.addView(grid, full())

        val quote = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = rounded(Color.rgb(232, 242, 235), 20)
        }
        quote.addView(label("«أَلا بِذِکرِ اللَّهِ تَطمَئِنُّ القُلُوبُ»", 17f, emerald, true))
        quote.addView(label("آرامش دل‌ها در یاد خداست", 12f, muted).apply { setPadding(0, dp(7), 0, 0) })
        body.addView(quote, full().apply { topMargin = dp(12) })
        body.addView(label("زادالمعاد  •  نسخه همراه", 11f, muted).apply {
            setPadding(0, dp(24), 0, dp(8))
        }, full())
        page.addView(body, full())
        scroll.addView(page)
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(white)
            elevation = dp(12).toFloat()
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        listOf("خانه" to "⌂", "کتابخانه" to "▤", "ذکرشمار" to "◉", "پروفایل" to "○").forEachIndexed { i, pair ->
            val tab = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setOnClickListener { toast(pair.first) }
            }
            tab.addView(label(pair.second, 22f, if (i == 0) emerald else muted, true))
            tab.addView(label(pair.first, 10f, if (i == 0) emerald else muted, i == 0).apply { setPadding(0, dp(2), 0, 0) })
            nav.addView(tab, LinearLayout.LayoutParams(0, dp(54), 1f))
        }
        root.addView(nav, FrameLayout.LayoutParams(-1, dp(70), Gravity.BOTTOM))
        setContentView(root)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun full() = LinearLayout.LayoutParams(-1, -2)
    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        }
    private fun sectionTitle(title: String, subtitle: String) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val left = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        left.addView(label(title, 18f, ink, true))
        left.addView(label(subtitle, 11f, muted).apply { setPadding(0, dp(3), 0, 0) })
        addView(left, LinearLayout.LayoutParams(0, -2, 1f))
        addView(label("✦", 19f, gold))
    }.apply { setPadding(dp(2), 0, dp(2), dp(12)) }

    private fun circleAction(symbol: String, name: String) = TextView(this).apply {
        text = symbol
        textSize = 22f
        gravity = Gravity.CENTER
        setTextColor(white)
        background = rounded(Color.argb(45, 255, 255, 255), 24, Color.argb(90, 255, 255, 255))
        contentDescription = name
        setOnClickListener { toast(name) }
    }
    private fun rounded(color: Int, radius: Int, stroke: Int? = null) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
