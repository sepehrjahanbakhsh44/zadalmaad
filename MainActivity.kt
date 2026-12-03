package ir.sepehr.zadalmaad

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val deepGreen = Color.rgb(7, 48, 42)
    private val green = Color.rgb(17, 91, 75)
    private val gold = Color.rgb(207, 151, 53)
    private val cream = Color.rgb(250, 246, 232)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = deepGreen
        window.navigationBarColor = deepGreen
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL

        val scroll = ScrollView(this).apply { setBackgroundColor(cream) }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(14), dp(16), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(14))
            background = rounded(deepGreen, 26)
        }
        val artwork = ImageView(this).apply {
            setImageResource(R.drawable.zadalmaad_art)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "نشان زادالمعاد؛ قرآن کریم و حرم"
        }
        hero.addView(artwork, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(250)
        ))
        hero.addView(text("زادالمعاد", 27f, Color.WHITE, true))
        hero.addView(text("همراه معنوی شما در مسیر بندگی", 14f, Color.rgb(244, 215, 157)))
        page.addView(hero, matchWidth())

        val basmala = text("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", 20f, green, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(22), 0, dp(18))
        }
        page.addView(basmala, matchWidth())

        val progress = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = rounded(Color.WHITE, 20, gold)
        }
        progress.addView(text("📖  پیشرفت ختم قرآن", 18f, deepGreen, true))
        progress.addView(text("۰ از ۶۰۴ صفحه", 15f, green, true))
        progress.addView(text("با تلاوت هر روز، یک گام به نور نزدیک‌تر شوید", 12f, Color.DKGRAY))
        val progressParams = matchWidth().apply { bottomMargin = dp(22) }
        page.addView(progress, progressParams)

        page.addView(text("گنجینه زادالمعاد", 20f, deepGreen, true).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(4), 0, dp(4), dp(12))
        }, matchWidth())

        val items = listOf(
            "📖  قرآن کریم", "🕌  نماز قضا", "🌙  روزه قضا",
            "✨  ذکر ایام هفته", "📿  صلوات‌شمار", "🌹  زیارت عاشورا",
            "🤲  دعای توسل", "📜  دعای کمیل", "🕊  ادعیه و زیارات"
        )
        items.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            pair.forEach { label ->
                val button = TextView(this).apply {
                    text = label
                    textSize = 15f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setTextColor(deepGreen)
                    setPadding(dp(8), dp(18), dp(8), dp(18))
                    background = rounded(Color.WHITE, 16, Color.rgb(231, 214, 174))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        Toast.makeText(this@MainActivity,
                            "بخش «$label» در مرحله بعد تکمیل می‌شود.",
                            Toast.LENGTH_SHORT).show()
                    }
                }
                val params = LinearLayout.LayoutParams(0, dp(66), 1f).apply {
                    marginStart = dp(5); marginEnd = dp(5); bottomMargin = dp(10)
                }
                row.addView(button, params)
            }
            if (pair.size == 1) row.addView(View(this), LinearLayout.LayoutParams(0, dp(66), 1f))
            page.addView(row, matchWidth())
        }

        page.addView(text("زادالمعاد  •  نسخه ۰٫۱", 12f, Color.rgb(132, 108, 66)).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(4))
        }, matchWidth())

        scroll.addView(page)
        setContentView(scroll)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun matchWidth() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    )
    private fun rounded(color: Int, radius: Int, stroke: Int? = null) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }
    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        }
}
