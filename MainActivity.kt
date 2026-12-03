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

        val footer = IslamicFooterView(this)
        page.addView(footer, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            (196 * resources.displayMetrics.density).toInt()
        ))
        scroll.addView(page)
        setContentView(scroll)
    }

    private fun matchWidth(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
}


/** Original footer artwork inspired by Islamic arabesque geometry and a golden shrine dome. */
private class IslamicFooterView(context: android.content.Context) : android.view.View(context) {
    private val density = resources.displayMetrics.density
    private val backgroundPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val linePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(218, 183, 111)
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 1.25f * density
    }
    private val goldPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(190, 151, 75)
        style = android.graphics.Paint.Style.FILL
    }
    private val darkPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(12, 48, 40)
        style = android.graphics.Paint.Style.FILL
    }
    private val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(250, 246, 235)
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val save = canvas.save()
        canvas.scale(density, density)
        val w = width / density
        val h = height / density

        backgroundPaint.shader = android.graphics.LinearGradient(
            0f, 0f, w, h,
            intArrayOf(Color.rgb(12, 48, 40), Color.rgb(27, 82, 65), Color.rgb(12, 48, 40)),
            null, android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(0f, 0f, w, h, 18f, 18f, backgroundPaint)
        backgroundPaint.shader = null

        // Two fine frames with four small arabesque flower ornaments.
        canvas.drawRoundRect(android.graphics.RectF(7f, 7f, w - 7f, h - 7f), 14f, 14f, linePaint)
        canvas.drawRoundRect(android.graphics.RectF(12f, 12f, w - 12f, h - 12f), 11f, 11f, linePaint)
        for (x in listOf(25f, w - 25f)) {
            for (y in listOf(25f, h - 25f)) {
                canvas.save()
                canvas.translate(x, y)
                canvas.drawCircle(0f, 0f, 7f, linePaint)
                canvas.drawCircle(0f, 0f, 2.5f, goldPaint)
                val leaf = android.graphics.Path().apply {
                    moveTo(0f, 0f); quadTo(12f, -12f, 17f, 0f)
                    quadTo(12f, 12f, 0f, 0f)
                }
                for (i in 0..3) {
                    canvas.save()
                    canvas.rotate(i * 90f)
                    canvas.drawPath(leaf, linePaint)
                    canvas.restore()
                }
                canvas.restore()
            }
        }

        // A calm, stylized shrine scene in gold.
        val cx = w / 2f
        val baseY = h * 0.53f
        val dome = android.graphics.Path().apply {
            moveTo(cx - 43f, baseY)
            cubicTo(cx - 42f, baseY - 38f, cx - 22f, baseY - 58f, cx, baseY - 62f)
            cubicTo(cx + 22f, baseY - 58f, cx + 42f, baseY - 38f, cx + 43f, baseY)
            close()
        }
        canvas.drawPath(dome, goldPaint)
        canvas.drawLine(cx, baseY - 62f, cx, baseY - 76f, linePaint)
        canvas.drawCircle(cx, baseY - 79f, 3f, goldPaint)
        canvas.drawRect(cx - 62f, baseY, cx + 62f, baseY + 9f, goldPaint)
        for (mx in listOf(cx - 78f, cx + 78f)) {
            canvas.drawRect(mx - 5f, baseY - 42f, mx + 5f, baseY + 8f, linePaint)
            canvas.drawCircle(mx, baseY - 43f, 6f, goldPaint)
            canvas.drawLine(mx, baseY - 54f, mx, baseY - 61f, linePaint)
        }
        val entrance = android.graphics.Path().apply {
            moveTo(cx - 17f, baseY + 9f)
            lineTo(cx - 17f, baseY - 9f)
            cubicTo(cx - 17f, baseY - 31f, cx + 17f, baseY - 31f, cx + 17f, baseY - 9f)
            lineTo(cx + 17f, baseY + 9f)
            close()
        }
        canvas.drawPath(entrance, darkPaint)

        // Tiny stars complete the quiet night-sky feeling.
        canvas.drawCircle(cx - 111f, 39f, 2f, goldPaint)
        canvas.drawCircle(cx + 111f, 39f, 2f, goldPaint)
        canvas.drawCircle(cx + 91f, 53f, 3f, goldPaint)
        canvas.drawCircle(cx + 93f, 51f, 3f, darkPaint)

        textPaint.textSize = 13f
        canvas.drawText("طراح و توسعه‌دهنده: سپهر جهانبخش", cx, h - 31f, textPaint)
        textPaint.textSize = 11f
        textPaint.color = Color.rgb(226, 198, 139)
        canvas.drawText("نسخه ۰.۱.۰", cx, h - 14f, textPaint)
        canvas.restoreToCount(save)
    }
}
