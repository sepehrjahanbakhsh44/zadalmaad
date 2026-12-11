package ir.sepehr.zadalmaad

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Native, offline-first Quran mini-game integrated into Zad Al-Maad. */
class GameActivity : Activity() {
    private val navy = Color.rgb(5, 35, 105)
    private val blue = Color.rgb(18, 100, 205)
    private val gold = Color.rgb(224, 181, 91)
    private val cream = Color.rgb(255, 250, 233)
    private val ink = Color.rgb(31, 48, 77)
    private var score = 0
    private var selectedWords = mutableListOf<String>()
    private val targetWords = listOf("قُلْ", "هُوَ", "اللَّهُ", "أَحَدٌ")
    private val wordPool = listOf("أَحَدٌ", "اللَّهُ", "قُلْ", "هُوَ", "الصَّمَدُ", "لَمْ")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = navy
        window.navigationBarColor = navy
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        showWelcome()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun panel(color: Int, radius: Int = 22) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), Color.rgb(220, 226, 238))
    }
    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
    private fun base(title: String): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(20))
            setBackgroundColor(Color.rgb(237, 245, 255))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = panel(navy, 22); setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        top.addView(label("‹", 28f, Color.WHITE, true).apply {
            setOnClickListener { showWelcome() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        top.addView(label(title, 20f, Color.WHITE, true), LinearLayout.LayoutParams(0, dp(48), 1f))
        top.addView(label("⭐ $score", 15f, gold, true), LinearLayout.LayoutParams(dp(76), dp(48)))
        root.addView(top, LinearLayout.LayoutParams(-1, -2))
        return root
    }
    private fun action(value: String, color: Int = blue, tap: () -> Unit) =
        label(value, 17f, Color.WHITE, true).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(color, Color.rgb(35, 137, 218))).apply {
                cornerRadius = dp(17).toFloat()
                setStroke(dp(1), if (color == navy) gold else Color.rgb(180, 211, 246))
            }
            elevation = dp(3).toFloat(); isClickable = true; isFocusable = true
            setOnClickListener { tap() }
        }

    private fun showWelcome() {
        val root = base("زادالمعاد | باغ دانایی")
        root.addView(label("🌳", 58f, Color.rgb(40, 135, 83), true), LinearLayout.LayoutParams(-1, dp(90)))
        root.addView(label("سلام قهرمان قرآنی!", 27f, navy, true))
        root.addView(label("با بازی، آیه‌های نورانی قرآن را یاد بگیر.", 16f, ink))
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = panel(cream, 26); setPadding(dp(16), dp(22), dp(16), dp(22))
        }
        hero.addView(label("🧒🏻  محمد یاسین", 22f, navy, true))
        hero.addView(label("آماده‌ای یک ماجراجویی قرآنی را شروع کنی؟", 15f, ink))
        root.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20) })
        root.addView(action("🧩  پازل کلمات سوره اخلاص") { showPuzzle() },
            LinearLayout.LayoutParams(-1, dp(62)).apply { topMargin = dp(22) })
        root.addView(action("📖  تمرین حفظ آیه", Color.rgb(19, 128, 105)) { showMemorize() },
            LinearLayout.LayoutParams(-1, dp(62)).apply { topMargin = dp(12) })
        root.addView(label("هر پاسخ درست = یک ستاره طلایی ⭐", 14f, Color.rgb(133, 99, 34), true))
        setContentView(root)
    }

    private fun showPuzzle() {
        selectedWords.clear()
        val root = base("پازل سوره اخلاص")
        root.addView(label("کلمه‌ها را به ترتیب آیه لمس کن", 19f, navy, true))
        root.addView(label("قُلْ هُوَ اللَّهُ أَحَدٌ", 27f, navy, true).apply {
            background = panel(cream, 18)
        }, LinearLayout.LayoutParams(-1, dp(76)).apply { topMargin = dp(12) })
        val chosen = label("جایگاه پاسخ‌ها:  ـــــ   ـــــ   ـــــ   ـــــ", 18f, ink, true)
        root.addView(chosen, LinearLayout.LayoutParams(-1, dp(66)).apply { topMargin = dp(14) })
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        wordPool.shuffled().forEach { word ->
            grid.addView(action(word, Color.rgb(49, 91, 166)) {
                if (selectedWords.size < targetWords.size) {
                    selectedWords.add(word); chosen.text = selectedWords.joinToString("   ")
                    if (selectedWords.size == targetWords.size) {
                        if (selectedWords == targetWords) {
                            score += 10
                            Toast.makeText(this, "آفرین! ده ستاره گرفتی ⭐", Toast.LENGTH_LONG).show()
                        } else Toast.makeText(this, "یک بار دیگر تلاش کن!", Toast.LENGTH_SHORT).show()
                        root.postDelayed({ showPuzzle() }, 1100)
                    }
                }
            }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(6) })
        }
        root.addView(grid, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        root.addView(action("بازگشت به باغ", navy) { showWelcome() },
            LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(14) })
        setContentView(root)
    }

    private fun showMemorize() {
        val root = base("تمرین حفظ")
        root.addView(label("سوره اخلاص | آیه ۱", 18f, navy, true))
        root.addView(label("قُلْ هُوَ اللَّهُ أَحَدٌ", 31f, navy, true).apply {
            background = panel(cream, 22); setPadding(dp(12), dp(30), dp(12), dp(30))
        }, LinearLayout.LayoutParams(-1, dp(116)).apply { topMargin = dp(22) })
        root.addView(label("بگو: اوست خداوند یگانه", 18f, ink))
        root.addView(action("آیه را یاد گرفتم! ⭐", Color.rgb(19, 128, 105)) {
            score += 5
            Toast.makeText(this, "عالی بود! پنج ستاره گرفتی.", Toast.LENGTH_SHORT).show()
            showWelcome()
        }, LinearLayout.LayoutParams(-1, dp(60)).apply { topMargin = dp(28) })
        root.addView(action("بازگشت", navy) { showWelcome() },
            LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(12) })
        setContentView(root)
    }
}
