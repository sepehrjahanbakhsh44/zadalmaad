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

        // Redesigned footer: a refined arabesque panel with the actual build version.
        val installedVersion = packageManager.getPackageInfo(packageName, 0).versionName ?: "0.1"\n        val footer = IslamicFooterView(this, installedVersion)
        page.addView(footer, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            (174 * resources.displayMetrics.density).toInt()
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

/** Refined Persian-Islamic footer panel; replaces the previous simple dome illustration. */
private class IslamicFooterView(
    context: android.content.Context,
    private val appVersion: String
) : android.view.View(context) {
    private val density = resources.displayMetrics.density
    private val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val gold = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(222, 184, 105)
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 1.15f
    }
    private val goldFill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(222, 184, 105)
        style = android.graphics.Paint.Style.FILL
    }
    private val ivory = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(255, 247, 224)
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = Typeface.create("serif", Typeface.BOLD)
    }
    private val mutedGold = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(232, 204, 148)
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val checkpoint = canvas.save()
        canvas.scale(density, density)
        val w = width / density
        val h = height / density
        val cx = w / 2f

        fill.shader = android.graphics.LinearGradient(
            0f, 0f, w, h,
            intArrayOf(Color.rgb(7, 42, 37), Color.rgb(22, 83, 68), Color.rgb(7, 42, 37)),
            null, android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(0f, 0f, w, h, 20f, 20f, fill)
        fill.shader = null

        // Layered mihrab-inspired arch.
        val arch = android.graphics.Path().apply {
            moveTo(13f, h - 14f)
            lineTo(13f, 68f)
            cubicTo(13f, 48f, 28f, 40f, 43f, 37f)
            cubicTo(w * .30f, 31f, w * .39f, 8f, cx, 7f)
            cubicTo(w * .61f, 8f, w * .70f, 31f, w - 43f, 37f)
            cubicTo(w - 28f, 40f, w - 13f, 48f, w - 13f, 68f)
            lineTo(w - 13f, h - 14f)
        }
        canvas.drawPath(arch, gold)
        val inner = android.graphics.Path(arch).apply {
            // A second fine line inset from the outer arch.
            offset(0f, 5f)
        }
        canvas.drawPath(inner, gold.apply { alpha = 155 })
        gold.alpha = 255

        // Repeating eight-point rosettes along both sides.
        fun rosette(x: Float, y: Float, radius: Float) {
            canvas.save()
            canvas.translate(x, y)
            for (i in 0..7) {
                canvas.save()
                canvas.rotate(i * 45f)
                val petal = android.graphics.Path().apply {
                    moveTo(0f, -radius)
                    quadTo(radius * .42f, -radius * .42f, 0f, 0f)
                    quadTo(-radius * .42f, -radius * .42f, 0f, -radius)
                }
                canvas.drawPath(petal, gold)
                canvas.restore()
            }
            canvas.drawCircle(0f, 0f, 2f, goldFill)
            canvas.restore()
        }
        for (y in listOf(59f, 88f, 117f)) {
            rosette(29f, y, 8f)
            rosette(w - 29f, y, 8f)
        }

        // Delicate central geometric medallion.
        canvas.drawCircle(cx, 45f, 17f, gold)
        canvas.drawCircle(cx, 45f, 12f, gold)
        canvas.drawLine(cx - 8f, 45f, cx + 8f, 45f, gold)
        canvas.drawLine(cx, 37f, cx, 53f, gold)
        canvas.drawCircle(cx, 45f, 2.5f, goldFill)

        // Typography kept clear and legible.
        ivory.textSize = 16f
        canvas.drawText("طراح و توسعه‌دهنده: سپهر جهانبخش", cx, h - 48f, ivory)
        mutedGold.textSize = 12f
        canvas.drawText("نسخه  $appVersion", cx, h - 27f, mutedGold)

        // Fine separator and centered diamond ornament.
        canvas.drawLine(cx - 72f, h - 17f, cx - 9f, h - 17f, gold)
        canvas.drawLine(cx + 9f, h - 17f, cx + 72f, h - 17f, gold)
        val diamond = android.graphics.Path().apply {
            moveTo(cx, h - 21f); lineTo(cx + 4f, h - 17f)
            lineTo(cx, h - 13f); lineTo(cx - 4f, h - 17f); close()
        }
        canvas.drawPath(diamond, goldFill)
        canvas.restoreToCount(checkpoint)
    }
}
