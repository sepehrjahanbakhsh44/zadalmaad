package ir.sepehr.zadalmaad

import android.app.Activity
import android.os.Bundle
import android.graphics.Typeface
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val green = Color.rgb(18, 61, 50)
    private val gold = Color.rgb(190, 151, 75)
    private val cream = Color.rgb(250, 246, 235)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = green
        window.navigationBarColor = green
        window.decorView.layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL

        val scroll = ScrollView(this).apply { setBackgroundColor(green) }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(18, 22, 18, 24)
            layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
        }

        val header = TextView(this).apply {
            text = "☪  زادالمعاد  ☪\n\nهمراه معنوی برای بندگی خداوند\n\nبسم الله الرحمن الرحیم\n\nتصویر حرم مطهر امام رضا (ع) در سربرگ نسخه نهایی قرار می‌گیرد."
            textSize = 21f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(18, 28, 18, 28)
            setBackgroundColor(green)
        }
        page.addView(header, matchWidth())

        val progress = TextView(this).apply {
            text = "📖  پیشرفت ختم قرآن\n۰ از ۶۰۴ صفحه\n\nهنوز مطالعه‌ای ثبت نشده است"
            textSize = 19f
            setTextColor(green)
            gravity = Gravity.CENTER
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(14, 22, 14, 22)
            setBackgroundColor(cream)
        }
        val progressParams = matchWidth()
        progressParams.bottomMargin = 18
        page.addView(progress, progressParams)

        val items = listOf(
            "📖 قرآن کریم", "🕌 نماز قضا", "🌙 روزه قضا",
            "✨ ذکر ایام هفته", "📿 صلوات‌شمار", "🌹 زیارت عاشورا",
            "🤲 دعای توسل", "📜 دعای کمیل", "🕊 سایر ادعیه و زیارات"
        )

        items.forEach { label ->
            val button = Button(this).apply {
                text = label
                textSize = 17f
                setTextColor(green)
                setBackgroundColor(cream)
                isAllCaps = false
                setOnClickListener {
                    Toast.makeText(this@MainActivity,
                        "بخش «$label» در مرحله بعد تکمیل می‌شود.",
                        Toast.LENGTH_SHORT).show()
                }
            }
            val params = matchWidth()
            params.bottomMargin = 10
            page.addView(button, params)
        }

        val footer = TextView(this).apply {
            text = "طراح و توسعه‌دهنده: سپهر جهانبخش\nنسخه ۰.۱.۰"
            textSize = 16f
            setTextColor(gold)
            gravity = Gravity.CENTER
            setPadding(12, 24, 12, 12)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        }
        page.addView(footer, matchWidth())
        scroll.addView(page)
        setContentView(scroll)
    }

    private fun matchWidth(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
}
