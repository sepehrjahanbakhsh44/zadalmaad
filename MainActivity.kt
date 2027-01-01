// Release 0.3.66: Kihaan profile title and Persian chat date order.
// Release 0.3.64: Kihaan chat status, message receipts and circular document action.
// Release 0.3.63: Kihaan composer controls reordered and profile header placed in rounded card.
// Release 0.3.55: Kihaan full-width profile, avatar messages and delayed typewriter greeting.
// v0.3.18: Restore complete Persian glyph coverage in Quran page headers.
// v0.2.90 release build marker
package ir.sepehr.zadalmaad

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.setContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import android.graphics.pdf.PdfDocument
import android.text.StaticLayout
import android.text.TextPaint
import android.text.Layout
import android.text.TextDirectionHeuristics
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
import android.widget.ProgressBar
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.webkit.WebView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// v0.2.85: Add a private, local-only Muraqabe Amaal journal for daily reflection and gradual improvement.
// Build guard aligned with versionCode 100185 / versionName 0.2.85.
// v0.2.66: Quran reading progress, memorization, search and typography controls.
class MainActivity : Activity() {
    private var language: String = "fa"
    private var isDarkTheme: Boolean = false
    // Track the home header separately so display-cutout insets can protect its content
    // without moving the full-bleed background away from the top edge.
    private var homeRootForInsets: View? = null
    private var homeHeaderForInsets: View? = null
    private var homeHeaderBasePaddingTop: Int = 0
    private var showingQuickAccessPage: Boolean = false
    private var kihaanConnectivityCallback: android.net.ConnectivityManager.NetworkCallback? = null
    private var releaseNotesPromptedThisSession: Boolean = false
    @Volatile private var announcementRefreshInFlight: Boolean = false
    private var currentSubPage: String = ""
    private var lastNavigationSelection: String = "home"
    private var worshipSelectedChapterIndex: Int? = null
    private val usagePrefs by lazy { getSharedPreferences("usage_stats", MODE_PRIVATE) }
    private fun tr(fa: String, en: String, ar: String): String = when (language) { "en" -> en; "ar" -> ar; else -> fa }
    // Shared semantic color and typography tokens; screen-specific colors will be migrated incrementally.
    private val designPalette get() = if (isDarkTheme) ZadAlmaadDesignSystem.dark else ZadAlmaadDesignSystem.light
    private val navy get() = designPalette.primaryStrong
    private val blue get() = designPalette.primary
    private val blueLight get() = designPalette.primarySoft
    private val gold get() = designPalette.accent
    private val ink get() = designPalette.textPrimary
    private val muted get() = designPalette.textSecondary
    private val canvas get() = designPalette.background
    private val white = Color.WHITE
    private val bodyTypeface: Typeface by lazy { Typeface.createFromAsset(assets, ZadAlmaadDesignSystem.FontAssets.persianBody) }
    private val quranArabicTypeface: Typeface by lazy { Typeface.createFromAsset(assets, ZadAlmaadDesignSystem.FontAssets.quranArabic) }
    private val sgKaraLightTypeface: Typeface by lazy { Typeface.createFromAsset(assets, ZadAlmaadDesignSystem.FontAssets.brandLight) }
    private val sgKaraRegularTypeface: Typeface by lazy { Typeface.createFromAsset(assets, ZadAlmaadDesignSystem.FontAssets.brandRegular) }
    private val sgKaraSemiBoldTypeface: Typeface by lazy { Typeface.createFromAsset(assets, ZadAlmaadDesignSystem.FontAssets.brandSemiBold) }
    private var launchDailyVerseCoordinates: Pair<Int, Int>? = null
    private var pendingChatPdfBytes: ByteArray? = null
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
        // Keep Android's system bars white with dark system icons in the light theme.
        window.statusBarColor = if (isDarkTheme) Color.rgb(18, 25, 38) else Color.WHITE
        window.navigationBarColor = if (isDarkTheme) Color.rgb(18, 25, 38) else Color.WHITE
        window.decorView.systemUiVisibility = if (isDarkTheme) 0 else
            (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL

        showSplash()
    }

    private fun hasCalendarNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        kihaanConnectivityCallback?.let { callback ->
            try {
                (getSystemService(CONNECTIVITY_SERVICE) as android.net.ConnectivityManager)
                    .unregisterNetworkCallback(callback)
            } catch (_: Exception) { }
        }
        kihaanConnectivityCallback = null
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        val hasNotificationPermission = hasCalendarNotificationPermission()
        val hasExplicitCalendarChoice = prefs.contains("calendar_notifications_enabled")
        val promptCompleted = prefs.getBoolean("calendar_permission_prompt_completed", false)
        val activationSkipped = prefs.getBoolean("calendar_activation_skipped", false)

        // Preserve the calendar notification for users upgrading from releases
        // that predate the explicit opt-in preference. Do not interpret a missing
        // preference as an opt-out and cancel their existing alarm/notification.
        if (!hasExplicitCalendarChoice && promptCompleted && !activationSkipped && hasNotificationPermission) {
            prefs.edit().putBoolean("calendar_notifications_enabled", true).apply()
        }

        // The daily calendar notification is a core app feature: restore it on every
        // app launch/resume whenever Android grants notification access. This also
        // repairs installations upgraded from builds that stored an old "skipped"
        // choice, without requiring the user to revisit the onboarding screen.
        if (hasNotificationPermission) {
            prefs.edit()
                .putBoolean("calendar_notifications_enabled", true)
                .putBoolean("calendar_activation_skipped", false)
                .apply()
            CalendarDateNotification.schedule(this)
        }
        refreshAnnouncementBadge()
        refreshAnnouncementsSilently()
    }

    private fun unreadAnnouncementCount(raw: String?): Int {
        if (raw.isNullOrBlank()) return 0
        return try {
            val prefs = getSharedPreferences("announcement_cache", MODE_PRIVATE)
            val arr = JSONObject(raw).optJSONArray("announcements") ?: org.json.JSONArray()
            val read = prefs.getStringSet("read_ids", emptySet()) ?: emptySet()
            (0 until arr.length()).count { i ->
                val item = arr.optJSONObject(i) ?: return@count false
                item.optBoolean("published", true) && item.optString("id") !in read
            }
        } catch (_: Exception) { 0 }
    }

    private fun refreshAnnouncementBadge() {
        val prefs = getSharedPreferences("announcement_cache", MODE_PRIVATE)
        val count = unreadAnnouncementCount(prefs.getString("feed", null))
        val button = window.decorView.findViewWithTag<View>("announcement_bell") as? FrameLayout ?: return
        button.findViewWithTag<TextView>("unread_badge")?.let { button.removeView(it) }
        if (count > 0) {
            val badge = TextView(this).apply {
                tag = "unread_badge"; text = persianDigits(if (count > 99) "99+" else count.toString())
                textSize = 10f; typeface = sgKaraSemiBoldTypeface; gravity = Gravity.CENTER
                setTextColor(Color.WHITE); background = rounded(Color.rgb(220, 55, 65), 10)
                minWidth = dp(19); setPadding(dp(5), 0, dp(5), 0)
            }
            button.addView(badge, FrameLayout.LayoutParams(-2, dp(17), Gravity.TOP or Gravity.END))
        }
    }

    private fun refreshAnnouncementsSilently() {
        if (announcementRefreshInFlight || isFinishing || isDestroyed) return
        announcementRefreshInFlight = true
        Thread {
            var connection: HttpURLConnection? = null
            try {
                val url = URL("https://raw.githubusercontent.com/sepehrjahanbakhsh44/zadalmaad/ui/design-system-foundation/announcements.json?t=" + System.currentTimeMillis())
                connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000; readTimeout = 12000; requestMethod = "GET"; useCaches = false
                    setRequestProperty("Cache-Control", "no-cache, no-store, max-age=0")
                    setRequestProperty("Pragma", "no-cache"); setRequestProperty("Accept", "application/json")
                    setRequestProperty("Connection", "close")
                }
                val code = connection.responseCode
                if (code !in 200..299) throw java.io.IOException("HTTP $code")
                val fresh = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                JSONObject(fresh).optJSONArray("announcements") ?: throw org.json.JSONException("Missing announcements array")
                getSharedPreferences("announcement_cache", MODE_PRIVATE).edit()
                    .putString("feed", fresh).putLong("feed_fetched_at", System.currentTimeMillis()).apply()
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        refreshAnnouncementBadge()
                        // Update only the badge in the background. Rebuilding the feed here
                        // would reset the user's current disclosure state while they interact.
                    }
                }
            } catch (_: Exception) {
                // Keep the last known feed and its unread badge available offline.
            } finally {
                connection?.disconnect()
                announcementRefreshInFlight = false
            }
        }.start()
    }

    private fun standardBackButton(action: () -> Unit): TextView =
        label("‹", 27f, blue, true).apply {
            gravity = Gravity.CENTER
            background = rounded(if (isDarkTheme) Color.rgb(37,53,74) else Color.WHITE, 15,
                if (isDarkTheme) Color.rgb(70,91,118) else Color.rgb(220,231,243))
            minWidth = dp(46); minHeight = dp(44)
            isClickable = true; isFocusable = true
            contentDescription = tr("بازگشت", "Back", "رجوع")
            setOnClickListener { action() }
        }

    private fun centeredPageHeader(title: String, onBack: () -> Unit): FrameLayout =
        FrameLayout(this).apply {
            addView(standardBackButton(onBack), FrameLayout.LayoutParams(dp(46), dp(46), Gravity.START or Gravity.CENTER_VERTICAL))
            addView(label(title, 19f, if (isDarkTheme) white else navy, true).apply {
                gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER
            }, FrameLayout.LayoutParams(-1, dp(48), Gravity.CENTER))
            applySgKaraText(this)
        }

    // Returns true only when Android's special exact-alarm access screen was opened.
    private fun requestExactAlarmAccessIfNeeded(): Boolean {
        if (Build.VERSION.SDK_INT < 31) return false
        val alarmManager = getSystemService(ALARM_SERVICE) as android.app.AlarmManager
        if (alarmManager.canScheduleExactAlarms()) return false
        return try {
            startActivityForResult(Intent(
                android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:$packageName")
            ), 8302)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun continueCalendarActivation() {
        getSharedPreferences("app_settings", MODE_PRIVATE).edit()
            .putBoolean("calendar_permission_prompt_completed", true)
            .putBoolean("calendar_notifications_enabled", true)
            .putBoolean("calendar_activation_skipped", false).apply()
        if (requestExactAlarmAccessIfNeeded()) return
        CalendarDateNotification.schedule(this)
        showHome()
    }

    private fun showNotificationPermissionIntroThenHome() {
        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        if (hasCalendarNotificationPermission()) {
            // Fresh installs and upgrades should immediately restore the persistent
            // calendar notification; old "not now" preferences must not suppress it.
            prefs.edit()
                .putBoolean("calendar_permission_prompt_completed", true)
                .putBoolean("calendar_notifications_enabled", true)
                .putBoolean("calendar_activation_skipped", false)
                .apply()
            CalendarDateNotification.schedule(this)
            showHome()
        } else {
            // Android 13+ requires the user to grant POST_NOTIFICATIONS at runtime.
            // No app can publish a notification before this permission is granted.
            showNotificationPermissionScreen()
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 8282) {
            val bytes = pendingChatPdfBytes
            pendingChatPdfBytes = null
            if (resultCode == RESULT_OK && data?.data != null && bytes != null) {
                try {
                    contentResolver.openOutputStream(data.data!!)?.use { it.write(bytes) }
                    Toast.makeText(this, tr("فایل PDF گفتگو ذخیره شد.", "Chat PDF saved.", "تم حفظ ملف PDF للمحادثة."), Toast.LENGTH_LONG).show()
                } catch (_: Exception) {
                    Toast.makeText(this, tr("ذخیره فایل PDF ناموفق بود.", "Could not save the PDF.", "تعذر حفظ ملف PDF."), Toast.LENGTH_LONG).show()
                }
            }
        } else if (requestCode == 8302) {
            getSharedPreferences("app_settings", MODE_PRIVATE).edit()
                .putBoolean("calendar_permission_prompt_completed", true).apply()
            if (hasCalendarNotificationPermission()) CalendarDateNotification.schedule(this)
            // Keep the existing calendar notification; a permission check must never dismiss it.
            showHome()
        }
    }

    private fun openAppNotificationSettings() {
        try {
            val intent = if (Build.VERSION.SDK_INT >= 26) {
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
                }
            } else Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            startActivity(intent)
        } catch (_: Exception) {
            try { startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
            catch (_: Exception) { Toast.makeText(this, tr("تنظیمات اعلان برنامه در دسترس نیست.", "App notification settings are unavailable.", "إعدادات إشعارات التطبيق غير متاحة."), Toast.LENGTH_LONG).show() }
        }
    }

    private fun showNotificationPermissionScreen() {
        val deepNavy = Color.rgb(5, 28, 67)
        window.statusBarColor = deepNavy
        window.navigationBarColor = deepNavy
        window.decorView.systemUiVisibility = 0

        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        val composeView = androidx.compose.ui.platform.ComposeView(this).apply {
            setContent {
                NotificationPermissionContent(
                    title = tr("تقویم روزانه زادالمعاد", "Zad Al-Maad Daily Calendar", "تقويم زاد المعاد اليومي"),
                    eyebrow = tr("یک یادآوری کوچک، هر روز", "A gentle daily reminder", "تذكير يومي لطيف"),
                    description = tr(
                        "تاریخ امروز را همیشه به‌موقع ببینید؛ با یک اعلان آرام که هر روز به‌صورت خودکار به‌روز می‌شود.",
                        "Keep today's date close at hand with a quiet notification that updates automatically every day.",
                        "تابع تاريخ اليوم بسهولة عبر إشعار هادئ يتحدّث تلقائياً كل يوم."
                    ),
                    benefitsTitle = tr("با فعال‌سازی اعلان چه چیزی دریافت می‌کنید؟", "What you get with notifications", "ماذا تستفيد من تفعيل الإشعارات؟"),
                    benefits = listOf(
                        tr("تاریخ شمسی و قمری در یک نگاه", "Solar Hijri and lunar dates at a glance", "التاريخان الشمسي والهجري في لمحة"),
                        tr("به‌روزرسانی خودکار هر شب ساعت ۰۰:۰۰", "Automatic update every night at 00:00", "تحديث تلقائي كل ليلة عند 00:00"),
                        tr("اعلان ثابت و کم‌صدا؛ بدون مزاحمت", "A quiet, persistent notification", "إشعار ثابت وهادئ دون إزعاج")
                    ),
                    enableText = tr("فعال‌سازی اعلان تقویم", "Enable calendar notification", "تفعيل إشعار التقويم"),
                    laterText = tr("فعلاً لازم نیست؛ بعداً انجام می‌دهم", "Not now — I'll do this later", "ليس الآن — سأفعل ذلك لاحقاً"),
                    footer = tr("برای نمایش اعلان تقویم، مجوز اعلان را فعال کنید.", "Allow notifications to keep the daily calendar visible.", "اسمح بالإشعارات لإبقاء التقويم اليومي ظاهراً."),
                    settingsHint = tr("هر زمان خواستید، از تنظیمات گوشی قابل تغییر است.", "You can change this anytime in your device settings.", "يمكنك تغيير ذلك في إعدادات جهازك في أي وقت."),
                    onEnable = {
                        if (Build.VERSION.SDK_INT >= 33 && !hasCalendarNotificationPermission()) {
                            prefs.edit().putBoolean("calendar_permission_requested", true).apply()
                            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 8301)
                        } else {
                            continueCalendarActivation()
                        }
                    },
                    onLater = {
                        prefs.edit().putBoolean("calendar_permission_prompt_completed", true)
                            .putBoolean("calendar_notifications_enabled", false)
                            .putBoolean("calendar_activation_skipped", true).apply()
                        // Do not dismiss an existing calendar notification from the onboarding flow.
                        showHome()
                    }
                )
            }
        }
        composeView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        setContentView(composeView)
    }

    @androidx.compose.runtime.Composable
    private fun NotificationPermissionContent(
        title: String,
        eyebrow: String,
        description: String,
        benefitsTitle: String,
        benefits: List<String>,
        enableText: String,
        laterText: String,
        footer: String,
        settingsHint: String,
        onEnable: () -> Unit,
        onLater: () -> Unit
    ) {
        val navy = androidx.compose.ui.graphics.Color(0xFF051C43)
        val royalBlue = androidx.compose.ui.graphics.Color(0xFF094389)
        val skyBlue = androidx.compose.ui.graphics.Color(0xFF1470BE)
        val gold = androidx.compose.ui.graphics.Color(0xFFE2B969)
        val ink = androidx.compose.ui.graphics.Color(0xFF192D48)
        val muted = androidx.compose.ui.graphics.Color(0xFF5B6C80)
        val paleGold = androidx.compose.ui.graphics.Color(0xFFFFE7B3)
        val white = androidx.compose.ui.graphics.Color.White

        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            colors = listOf(navy, royalBlue, skyBlue, androidx.compose.ui.graphics.Color(0xFF073069)),
                            start = androidx.compose.ui.geometry.Offset.Zero,
                            end = androidx.compose.ui.geometry.Offset(900f, 1500f)
                        )
                    )
            ) {
                // Decorative light blooms add depth while keeping the existing visual identity.
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier
                        .size(230.dp)
                        .offset(x = 115.dp, y = 42.dp)
                        .background(
                            androidx.compose.ui.graphics.Brush.radialGradient(
                                listOf(androidx.compose.ui.graphics.Color(0x30FFE0A0), androidx.compose.ui.graphics.Color.Transparent)
                            ),
                            androidx.compose.foundation.shape.CircleShape
                        )
                )
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier
                        .align(androidx.compose.ui.Alignment.BottomStart)
                        .size(270.dp)
                        .offset(x = (-125).dp, y = 95.dp)
                        .background(
                            androidx.compose.ui.graphics.Brush.radialGradient(
                                listOf(androidx.compose.ui.graphics.Color(0x2275C4FF), androidx.compose.ui.graphics.Color.Transparent)
                            ),
                            androidx.compose.foundation.shape.CircleShape
                        )
                )
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .verticalScroll(androidx.compose.foundation.rememberScrollState())
                        .padding(horizontal = 25.dp, vertical = 26.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                ) {
                    androidx.compose.foundation.layout.Box(
                        modifier = androidx.compose.ui.Modifier
                            .padding(bottom = 21.dp)
                            .size(112.dp)
                            .shadow(12.dp, androidx.compose.foundation.shape.CircleShape)
                            .background(
                                androidx.compose.ui.graphics.Brush.linearGradient(listOf(paleGold, gold)),
                                androidx.compose.foundation.shape.CircleShape
                            )
                            .border(2.dp, white.copy(alpha = 0.88f), androidx.compose.foundation.shape.CircleShape),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        androidx.compose.foundation.Canvas(modifier = androidx.compose.ui.Modifier.size(66.dp)) {
                            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 4.dp.toPx())
                            val blue = androidx.compose.ui.graphics.Color(0xFF093D77)
                            drawRoundRect(blue, topLeft = androidx.compose.ui.geometry.Offset(size.width * .16f, size.height * .24f),
                                size = androidx.compose.ui.geometry.Size(size.width * .68f, size.height * .62f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(7.dp.toPx()), style = stroke)
                            drawLine(blue, androidx.compose.ui.geometry.Offset(size.width * .16f, size.height * .40f),
                                androidx.compose.ui.geometry.Offset(size.width * .84f, size.height * .40f), 4.dp.toPx())
                            drawLine(blue, androidx.compose.ui.geometry.Offset(size.width * .32f, size.height * .12f),
                                androidx.compose.ui.geometry.Offset(size.width * .32f, size.height * .30f), 4.dp.toPx())
                            drawLine(blue, androidx.compose.ui.geometry.Offset(size.width * .68f, size.height * .12f),
                                androidx.compose.ui.geometry.Offset(size.width * .68f, size.height * .30f), 4.dp.toPx())
                            drawCircle(blue, radius = size.minDimension * .115f,
                                center = androidx.compose.ui.geometry.Offset(size.width * .68f, size.height * .63f))
                        }
                    }
                    androidx.compose.material3.Text(
                        text = eyebrow,
                        color = androidx.compose.ui.graphics.Color(0xFFE2CFA5),
                        fontSize = 11.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = androidx.compose.ui.Modifier.padding(bottom = 8.dp)
                    )
                    androidx.compose.material3.Text(
                        text = title,
                        color = white,
                        fontSize = 23.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = androidx.compose.ui.Modifier.padding(bottom = 10.dp)
                    )
                    androidx.compose.material3.Text(
                        text = description,
                        color = androidx.compose.ui.graphics.Color(0xFFE2EDFA),
                        fontSize = 12.5.sp,
                        lineHeight = 21.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = androidx.compose.ui.Modifier.padding(bottom = 23.dp)
                    )
                    androidx.compose.material3.Surface(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(23.dp),
                        color = white,
                        border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFFE0EBF7)),
                        shadowElevation = 9.dp
                    ) {
                        androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp)) {
                            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                androidx.compose.foundation.layout.Box(
                                    modifier = androidx.compose.ui.Modifier
                                        .size(38.dp)
                                        .background(androidx.compose.ui.graphics.Color(0xFFFAF1DC), androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
                                    contentAlignment = androidx.compose.ui.Alignment.Center
                                ) {
                                    androidx.compose.material3.Text("✦", color = androidx.compose.ui.graphics.Color(0xFF93671F), fontSize = 18.sp)
                                }
                                androidx.compose.material3.Text(
                                    benefitsTitle,
                                    color = ink,
                                    fontSize = 12.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    modifier = androidx.compose.ui.Modifier.weight(1f).padding(start = 12.dp)
                                )
                            }
                            androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(15.dp))
                            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxWidth().height(1.dp).background(androidx.compose.ui.graphics.Color(0xFFEBF0F6)))
                            benefits.forEachIndexed { index, benefit ->
                                androidx.compose.foundation.layout.Row(
                                    modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                ) {
                                    val iconColor = if (index == 2) androidx.compose.ui.graphics.Color(0xFF1E916F) else androidx.compose.ui.graphics.Color(0xFF196FB1)
                                    androidx.compose.foundation.layout.Box(
                                        modifier = androidx.compose.ui.Modifier
                                            .size(36.dp)
                                            .background(if (index == 2) androidx.compose.ui.graphics.Color(0xFFE7F7F1) else androidx.compose.ui.graphics.Color(0xFFEBF5FD), androidx.compose.foundation.shape.RoundedCornerShape(11.dp)),
                                        contentAlignment = androidx.compose.ui.Alignment.Center
                                    ) {
                                        androidx.compose.material3.Text(listOf("◷", "↻", "✓")[index], color = iconColor, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                    }
                                    androidx.compose.material3.Text(
                                        benefit,
                                        color = ink,
                                        fontSize = 11.sp,
                                        lineHeight = 17.sp,
                                        modifier = androidx.compose.ui.Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                    androidx.compose.material3.Button(
                        onClick = onEnable,
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(56.dp).padding(bottom = 7.dp),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(17.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = gold,
                            contentColor = androidx.compose.ui.graphics.Color(0xFF2F2B23)
                        ),
                        elevation = androidx.compose.material3.ButtonDefaults.buttonElevation(defaultElevation = 5.dp, pressedElevation = 2.dp)
                    ) {
                        androidx.compose.material3.Text(enableText, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                    androidx.compose.material3.OutlinedButton(
                        onClick = onLater,
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, white.copy(alpha = 0.45f)),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = white)
                    ) {
                        androidx.compose.material3.Text(laterText, fontSize = 11.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    }
                    androidx.compose.material3.Text(
                        footer,
                        color = androidx.compose.ui.graphics.Color(0xFFE6F0FC),
                        fontSize = 10.5.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = androidx.compose.ui.Modifier.padding(horizontal = 12.dp, vertical = 13.dp)
                    )
                    androidx.compose.material3.Text(
                        settingsHint,
                        color = androidx.compose.ui.graphics.Color(0xFFC5DAF1),
                        fontSize = 9.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = androidx.compose.ui.Modifier.padding(top = 7.dp, bottom = 8.dp)
                    )
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 8301) {
            val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
            if (grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                continueCalendarActivation()
            } else {
                // A denial is not a blocker: record the onboarding choice and continue to home.
                prefs.edit().putBoolean("calendar_permission_prompt_completed", true)
                    .putBoolean("calendar_notifications_enabled", false)
                    .putBoolean("calendar_activation_skipped", true).apply()
                // Permission denial blocks new posts, but must not explicitly cancel an existing notification.
                Toast.makeText(this, tr("مجوز اعلان فعال نشد؛ هر زمان خواستید می‌توانید بعداً آن را فعال کنید.", "Notifications were not enabled. You can turn them on later in settings.", "لم يتم تفعيل الإشعارات؛ يمكنك تفعيلها لاحقاً من الإعدادات."), Toast.LENGTH_LONG).show()
                showHome()
            }
        }
    }

    override fun setContentView(view: View) {
        if (isDarkTheme) applyDarkTheme(view)
        val isHomeRoot = view === homeRootForInsets
        if (!isHomeRoot) {
            homeRootForInsets = null
            homeHeaderForInsets = null
            homeHeaderBasePaddingTop = 0
        }
        val baseLeft = view.paddingLeft
        val baseTop = view.paddingTop
        val baseRight = view.paddingRight
        val baseBottom = view.paddingBottom
        super.setContentView(view)
        // Android 15 enforces edge-to-edge for targetSdk 35. Apply safe system-bar
        // and display-cutout insets to every screen so controls never sit under a
        // camera hole, status icons, gesture bar, or three-button navigation bar.
        view.setOnApplyWindowInsetsListener { target, insets ->
            var safeLeft: Int
            var safeTop: Int
            var safeRight: Int
            var safeBottom: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val safe = insets.getInsets(
                    android.view.WindowInsets.Type.systemBars() or
                        android.view.WindowInsets.Type.displayCutout()
                )
                safeLeft = safe.left
                safeTop = safe.top
                safeRight = safe.right
                safeBottom = safe.bottom
            } else {
                val cutout = if (Build.VERSION.SDK_INT >= 28) insets.displayCutout else null
                safeLeft = maxOf(insets.systemWindowInsetLeft, cutout?.safeInsetLeft ?: 0)
                safeTop = maxOf(insets.systemWindowInsetTop, cutout?.safeInsetTop ?: 0)
                safeRight = maxOf(insets.systemWindowInsetRight, cutout?.safeInsetRight ?: 0)
                safeBottom = maxOf(insets.systemWindowInsetBottom, cutout?.safeInsetBottom ?: 0)
            }
            target.setPadding(
                baseLeft + safeLeft,
                baseTop + if (isHomeRoot) 0 else safeTop,
                baseRight + safeRight,
                baseBottom + safeBottom
            )
            if (isHomeRoot) {
                homeHeaderForInsets?.let { header ->
                    header.setPadding(
                        header.paddingLeft,
                        maxOf(homeHeaderBasePaddingTop, safeTop + dp(14)),
                        header.paddingRight,
                        header.paddingBottom
                    )
                }
            }
            insets
        }
        view.requestApplyInsets()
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
            background = null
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
            background = null
            setOnClickListener { showLanguagePicker() }
        }
        // Keep the globe glyph exactly the same 30dp size as the bell glyph.
        button.addView(globeIconView(dp(30)), FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER))
        return button
    }

    // Flat blue-and-turquoise globe, drawn at the same 64x64 scale as the bell.
    // Minimal white globe glyph, with no enclosing button circle or colored fill.
    private fun globeIconView(size: Int): View = object : View(this) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.save()
            canvas.scale(width / 64f, height / 64f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3.2f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = Color.WHITE
            canvas.drawCircle(32f, 32f, 25f, paint)
            canvas.drawOval(RectF(21f, 7f, 43f, 57f), paint)
            canvas.drawOval(RectF(7f, 21f, 57f, 43f), paint)
            canvas.drawLine(8f, 32f, 56f, 32f, paint)
            canvas.restore()
        }
    }.apply { contentDescription = tr("کره زمین؛ تغییر زبان", "Globe; change language", "الكرة الأرضية؛ تغيير اللغة") }

    private fun notificationBellButton(): View {
        val prefs = getSharedPreferences("announcement_cache", MODE_PRIVATE)
        val button = FrameLayout(this).apply {
            contentDescription = tr("اطلاعیه‌ها", "Announcements", "الإعلانات")
            isClickable = true
            isFocusable = true
            background = null
            setOnClickListener { showAnnouncementsFeed() }
        }
        val glyph = object : View(this) {
            private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                canvas.save()
                canvas.scale(width / 64f, height / 64f)

                // Solid white bell silhouette for clear contrast on the blue header.
                val bell = Path().apply {
                    moveTo(32f, 8f)
                    cubicTo(22f, 8f, 16f, 16f, 16f, 27f)
                    lineTo(16f, 39f)
                    cubicTo(16f, 43f, 12f, 46f, 10f, 49f)
                    cubicTo(9f, 52f, 12f, 54f, 17f, 54f)
                    lineTo(47f, 54f)
                    cubicTo(52f, 54f, 55f, 52f, 54f, 49f)
                    cubicTo(52f, 46f, 48f, 43f, 48f, 39f)
                    lineTo(48f, 27f)
                    cubicTo(48f, 16f, 42f, 8f, 32f, 8f)
                    close()
                }
                p.shader = null
                p.color = Color.WHITE
                canvas.drawPath(bell, p)
                canvas.drawCircle(32f, 58f, 5f, p)

                canvas.restore()
            }
        }
        // Match the globe's 30dp glyph size; the two 36dp header buttons remain mirrored.
        button.addView(glyph, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER))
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
                    textSize = 9f; typeface = sgKaraSemiBoldTypeface; gravity = Gravity.CENTER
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
        currentSubPage = "announcements"
        showingQuickAccessPage = false
        // Match the system status bar to the top edge of the announcements header.
        window.statusBarColor = Color.rgb(7, 39, 88)
        if (Build.VERSION.SDK_INT >= 29) {
            // Prevent Android from adding a contrasting divider/scrim above the header.
            window.isStatusBarContrastEnforced = false
        }
        window.decorView.systemUiVisibility =
            window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        val prefs = getSharedPreferences("announcement_cache", MODE_PRIVATE)
        val palette = designPalette
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.background)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            tag = "announcement_feed_root"
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(0), dp(18), dp(12))
            // Keep the announcement header uniformly navy from left to right.
            background = GradientDrawable().apply {
                setColor(Color.rgb(7, 39, 88))
                setCornerRadii(floatArrayOf(
                    0f, 0f, 0f, 0f,
                    dp(18).toFloat(), dp(18).toFloat(),
                    dp(18).toFloat(), dp(18).toFloat()
                ))
            }
        }
        header.addView(label("‹", 27f, white, true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.argb(35, 255, 255, 255), 15, Color.argb(90, 255, 255, 255))
            minWidth = dp(46); minHeight = dp(44)
            isClickable = true; isFocusable = true
            contentDescription = tr("بازگشت", "Back", "رجوع")
            setOnClickListener { currentSubPage = ""; showHome() }
        }, LinearLayout.LayoutParams(dp(46), dp(46)))
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        heading.addView(label(
            tr("مرکز اطلاعیه‌ها", "Announcement Center", "مركز الإعلانات"),
            18f, white, true
        ).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            includeFontPadding = true
            setPadding(0, dp(4), 0, dp(4))
        }, match())
        heading.addView(label(
            tr("«آخرین خبرها و پیام‌های زادالمعاد»", "«News and updates from ZadAlmaad»", "«آخر الأخبار والتحديثات»"),
            10f, Color.rgb(232, 243, 255)
        ).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(0, dp(4), 0, 0)
        }, match())
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(8); marginEnd = dp(8)
        })
        header.addView(View(this), LinearLayout.LayoutParams(dp(46), dp(46)))
        applySgKaraText(header)
        root.addView(header, LinearLayout.LayoutParams(-1, -2))

        val status = label(
            tr("در حال دریافت آخرین اطلاعیه‌ها…", "Refreshing announcements…", "جارٍ تحديث الإعلانات…"),
            10.5f, palette.textSecondary
        ).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(palette.primarySoft, ZadAlmaadDesignSystem.Radius.medium)
        }
        root.addView(status, LinearLayout.LayoutParams(-1, -2).apply {
            marginStart = dp(14); marginEnd = dp(14); topMargin = dp(10); bottomMargin = dp(8)
        })

        // The status banner already communicates the refresh state; omit the duplicate summary row.

        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(6), dp(14), dp(28))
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
                val unreadCount = items.count { it.optString("id").isNotBlank() && it.optString("id") !in readIds }
                status.text = tr(
                    "اطلاعیه‌ها به‌روز شد | ${persianDigits(items.size.toString())} منتشر شده | ${persianDigits(unreadCount.toString())} خوانده نشده",
                    "Announcements updated | ${items.size} published | ${unreadCount} unread",
                    "تم تحديث الإعلانات | ${items.size} منشور | ${unreadCount} غير مقروء"
                )
                status.setTextColor(palette.success)

                if (items.isEmpty()) {
                    val empty = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        setPadding(dp(20), dp(34), dp(20), dp(34))
                        background = rounded(palette.surface, ZadAlmaadDesignSystem.Radius.large, palette.outline)
                    }
                    empty.addView(label("🔔", 30f, palette.accent).apply { gravity = Gravity.CENTER }, match())
                    empty.addView(label(
                        tr("هنوز اطلاعیه‌ای منتشر نشده است.", "No announcements yet.", "لا توجد إعلانات حالياً."),
                        13f, palette.textSecondary
                    ).apply { gravity = Gravity.CENTER; setPadding(0, dp(6), 0, 0) }, match())
                    list.addView(empty, match())
                }

                items.forEach { item ->
                    val id = item.optString("id")
                    var wasRead = id.isNotBlank() && id in readIds
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(18), dp(17), dp(18), dp(17))
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TOP_BOTTOM,
                            intArrayOf(palette.surface, palette.surfaceElevated)
                        ).apply {
                            cornerRadius = dp(ZadAlmaadDesignSystem.Radius.large).toFloat()
                            setStroke(dp(1), palette.outline)
                        }
                        elevation = dp(ZadAlmaadDesignSystem.Elevation.subtleDp).toFloat()
                    }
                    val meta = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutDirection = View.LAYOUT_DIRECTION_RTL
                    }
                    val details = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_VERTICAL or Gravity.END
                        layoutDirection = View.LAYOUT_DIRECTION_RTL
                    }
                    val state = label(
                        if (wasRead) tr("خوانده‌شده", "READ", "مقروء") else tr("تازه", "NEW", "جديد"),
                        9f, if (wasRead) palette.textSecondary else palette.textOnPrimary, true
                    ).apply {
                        gravity = Gravity.CENTER
                        setPadding(dp(10), dp(5), dp(10), dp(5))
                        background = rounded(
                            if (wasRead) palette.primarySoft else palette.success,
                            ZadAlmaadDesignSystem.Radius.pill
                        )
                    }
                    details.addView(state, LinearLayout.LayoutParams(-2, -2).apply {
                        gravity = Gravity.END
                    })

                    val date = item.optString("publishedAt")
                    if (date.isNotBlank()) {
                        val tehranDate = try {
                            val parsed = listOf(
                                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                                "yyyy-MM-dd'T'HH:mm:ssXXX",
                                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                                "yyyy-MM-dd'T'HH:mm:ss'Z'"
                            ).firstNotNullOfOrNull { pattern ->
                                try {
                                    java.text.SimpleDateFormat(pattern, java.util.Locale.US).apply {
                                        timeZone = java.util.TimeZone.getTimeZone("UTC")
                                        isLenient = false
                                    }.parse(date)
                                } catch (_: Exception) { null }
                            } ?: throw IllegalArgumentException("Invalid announcement date")
                            val tehranZone = java.util.TimeZone.getTimeZone("Asia/Tehran")
                            if (Build.VERSION.SDK_INT >= 24) {
                                android.icu.text.SimpleDateFormat(
                                    "yyyy/MM/dd  HH:mm",
                                    android.icu.util.ULocale("fa_IR@calendar=persian")
                                ).apply {
                                    timeZone = android.icu.util.TimeZone.getTimeZone("Asia/Tehran")
                                }.format(parsed)
                            } else {
                                java.text.DateFormat.getDateTimeInstance(
                                    java.text.DateFormat.SHORT, java.text.DateFormat.SHORT,
                                    java.util.Locale("fa", "IR")
                                ).apply { timeZone = tehranZone }.format(parsed)
                            }
                        } catch (_: Exception) { date }
                        details.addView(label(tehranDate, 10f, palette.textSecondary).apply {
                            gravity = Gravity.END
                            textAlignment = View.TEXT_ALIGNMENT_VIEW_END
                            layoutDirection = View.LAYOUT_DIRECTION_RTL
                            setPadding(0, dp(4), 0, 0)
                        }, LinearLayout.LayoutParams(-2, -2).apply {
                            gravity = Gravity.END
                        })
                    }

                    val titleView = label(
                        item.optString("title").ifBlank { tr("اطلاعیه", "Announcement", "إعلان") },
                        13f, if (wasRead) palette.textPrimary else palette.primary, true
                    ).apply {
                        gravity = Gravity.CENTER_VERTICAL or Gravity.START
                        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                        layoutDirection = View.LAYOUT_DIRECTION_RTL
                        setPadding(0, dp(5), dp(8), 0)
                        setLineSpacing(dp(2).toFloat(), 1.04f)
                        typeface = sgKaraSemiBoldTypeface
                        isClickable = true
                        isFocusable = true
                    }
                    meta.addView(details, LinearLayout.LayoutParams(-2, -2).apply {
                        gravity = Gravity.CENTER_VERTICAL or Gravity.END
                    })
                    meta.addView(titleView, LinearLayout.LayoutParams(0, -2, 1f).apply {
                        gravity = Gravity.CENTER_VERTICAL
                    })
                    card.addView(meta, match())

                    val fullText = item.optString("body")
                    val bodyView = label(fullText, 13f, palette.textPrimary).apply {
                        // Keep a clear visual gap between the announcement heading and its body.
                        setPadding(0, dp(18), 0, 0)
                        setLineSpacing(dp(5).toFloat(), 1.08f)
                        gravity = Gravity.START
                        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                        layoutDirection = View.LAYOUT_DIRECTION_RTL
                        visibility = View.GONE
                    }
                    card.addView(bodyView, match())

                    titleView.setOnClickListener {
                        val expand = bodyView.visibility != View.VISIBLE
                        bodyView.visibility = if (expand) View.VISIBLE else View.GONE
                        if (expand && id.isNotBlank() && id !in readIds) {
                            readIds.add(id)
                            prefs.edit().putStringSet("read_ids", readIds).apply()
                            wasRead = true
                            state.text = tr("خوانده‌شده", "READ", "مقروء")
                            state.setTextColor(palette.textSecondary)
                            state.background = rounded(palette.primarySoft, ZadAlmaadDesignSystem.Radius.pill)
                            titleView.setTextColor(palette.textPrimary)
                            val remainingUnread = (unreadCount - 1).coerceAtLeast(0)
                            status.text = tr(
                                "اطلاعیه‌ها به‌روز شد | ${persianDigits(items.size.toString())} منتشر شده | ${persianDigits(remainingUnread.toString())} خوانده نشده",
                                "Announcements updated | ${items.size} published | ${remainingUnread} unread",
                                "تم تحديث الإعلانات | ${items.size} منشور | ${remainingUnread} غير مقروء"
                            )
                            refreshAnnouncementBadge()
                        }
                    }
                    list.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                        bottomMargin = dp(12)
                    })
                }
            } catch (_: Exception) {
                list.removeAllViews()
                list.addView(label(
                    tr("ساختار اطلاعات اطلاعیه‌ها معتبر نیست.", "Announcement data is invalid.", "بيانات الإعلانات غير صالحة."),
                    12f, palette.textSecondary
                ), match())
            }
        }

        applySgKaraText(list)
        val cached = prefs.getString("feed", null)
        if (!cached.isNullOrBlank()) render(cached)
        else {
            status.text = tr("در انتظار دریافت اطلاعیه‌ها…", "Waiting for announcements…", "بانتظار الإعلانات…")
            list.addView(label(
                tr("هنوز نسخه ذخیره‌شده‌ای از اطلاعیه‌ها وجود ندارد.", "No saved announcements are available yet.", "لا توجد إعلانات محفوظة بعد."),
                12f, palette.textSecondary
            ), match())
        }
        setContentView(root)
        Thread {
            var connection: HttpURLConnection? = null
            try {
                val url = URL("https://raw.githubusercontent.com/sepehrjahanbakhsh44/zadalmaad/ui/design-system-foundation/announcements.json?t=" + System.currentTimeMillis())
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
                        status.setTextColor(palette.warning)
                        if (cached.isNullOrBlank()) {
                            list.removeAllViews()
                            list.addView(label(
                                tr("خطا: $detail", "Error: $detail", "خطأ: $detail"),
                                11f, palette.textSecondary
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
            "quran_lesson" -> showQuranPage()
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
            "stories", "quran", "prayers", "game", "announcements" -> {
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
        // Restore the home screen system navigation area after leaving Kihaan chat.
        // The chat screen uses a dark navigation bar, so explicitly reset its color here.
        window.navigationBarColor = if (isDarkTheme) Color.rgb(18, 25, 38) else Color.WHITE
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.navigationBarDividerColor = if (isDarkTheme) Color.rgb(18, 25, 38) else Color.WHITE
        }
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
        homeRootForInsets = root
        homeHeaderForInsets = header
        homeHeaderBasePaddingTop = header.paddingTop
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
        refreshAnnouncementBadge()
        refreshAnnouncementsSilently()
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
        if (!releaseNotesPromptedThisSession) {
            releaseNotesPromptedThisSession = true
            root.postDelayed({ if (!isFinishing && !isDestroyed) showReleaseNotes() }, 650L)
        }
    }

    /** Header section: brand identity and global appearance/language controls. */
    private fun createHomeHeader(): View {
        // Premium blue identity header
        val statusBarHeight = resources.getIdentifier("status_bar_height", "dimen", "android")
            .takeIf { it > 0 }?.let { resources.getDimensionPixelSize(it) } ?: dp(24)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Keep the content clear of status icons while the background reaches the screen edge.
            setPadding(dp(20), statusBarHeight + dp(12), dp(20), dp(14))
            val blueGradient = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(7, 39, 88), Color.rgb(13, 76, 139), Color.rgb(19, 103, 166))
            ).apply {
                // Full-bleed header: square top corners meet both screen edges;
                // only the lower corners stay softly rounded.
                setCornerRadii(floatArrayOf(
                    0f, 0f,
                    0f, 0f,
                    dp(18).toFloat(), dp(18).toFloat(),
                    dp(18).toFloat(), dp(18).toFloat()
                ))
                setStroke(dp(1), Color.argb(95, 220, 190, 125))
            }
            // Clean blue gradient; the white arabesque is added as a separate image below.
            background = blueGradient
            elevation = dp(5).toFloat()
            clipToOutline = true
        }

        header.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.TRANSPARENT, Color.argb(210, 255, 255, 255), Color.TRANSPARENT)).apply {
                cornerRadius = dp(3).toFloat()
            }
            alpha = 0.38f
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
            setShadowLayer(dp(2).toFloat(), 0f, dp(1).toFloat(), Color.argb(120, 0, 20, 55))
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
            alpha = 0.48f
            contentDescription = "تزئین اسلیمی سفید"
        }, LinearLayout.LayoutParams(-1, dp(26)).apply {
            topMargin = dp(1)
            bottomMargin = dp(0)
        })

        return header
    }

    /** Body section: announcements, daily verse, assistant banner and quick links. */
    private fun createHomeBody(): LinearLayout {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(canvas)
        }
        // Announcements are shown only on the dedicated page opened from the bell.
        page.addView(View(this).apply { setBackgroundColor(Color.TRANSPARENT) },
            LinearLayout.LayoutParams(1, dp(10)))

        // Premium Quran ticker integrated directly into the home background.
        val verseSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(2), dp(5), dp(2), dp(5))
            setBackgroundColor(Color.TRANSPARENT)
        }
        val tickerHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        tickerHeader.addView(label("◆", 8f, gold, true),
            LinearLayout.LayoutParams(dp(15), dp(19)))
        tickerHeader.addView(label(
            tr("آیه امروز", "VERSE OF THE DAY", "آية اليوم"),
            10f, if (isDarkTheme) gold else Color.rgb(151, 112, 42), true
        ).apply { gravity = Gravity.CENTER_VERTICAL },
            LinearLayout.LayoutParams(-2, dp(19)))
        tickerHeader.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.TRANSPARENT, if (isDarkTheme) Color.argb(115, 205, 164, 79) else Color.argb(135, 190, 145, 55)))
        }, LinearLayout.LayoutParams(0, dp(1), 1f).apply { marginStart = dp(10) })
        verseSection.addView(tickerHeader, match())

        val tickerTrack = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val verseArabic = label(
            tr("در حال دریافت آیه امروز...", "Loading today's verse...", "جارٍ تحميل آية اليوم..."),
            16f, if (isDarkTheme) Color.WHITE else Color.rgb(23, 48, 75), true
        ).apply {
            gravity = Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            typeface = quranArabicTypeface
            maxLines = 1
            ellipsize = null
            includeFontPadding = true
        }
        tickerTrack.addView(verseArabic, FrameLayout.LayoutParams(-2, dp(48), Gravity.CENTER_VERTICAL))
        verseSection.addView(tickerTrack, LinearLayout.LayoutParams(-1, dp(50)))

        val verseTranslation = label("", 1f, muted)
        val verseReference = label("", 1f, muted)
        val verseAttribution = label("", 1f, muted)
        verseTranslation.visibility = View.GONE
        verseReference.visibility = View.GONE
        verseAttribution.visibility = View.GONE
        verseSection.addView(verseTranslation)
        verseSection.addView(verseReference)
        verseSection.addView(verseAttribution)
        page.addView(verseSection, LinearLayout.LayoutParams(-1, dp(75)).apply {
            topMargin = dp(0)
            bottomMargin = dp(13)
        })
        loadDailyVerse(verseArabic, verseTranslation, verseReference)

        // Premium native assistant card: replaces the old static banner artwork.
        val reminder = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(8, 43, 82), Color.rgb(12, 76, 116), Color.rgb(14, 91, 112))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.argb(170, 205, 164, 79))
            }
            clipToOutline = true
            elevation = dp(4).toFloat()
            isClickable = true
            isFocusable = true
            contentDescription = tr("گفت‌وگو با دستیار هوشمند کیهان", "Chat with Kihaan AI Assistant", "تحدث مع مساعد كيهان الذكي")
            setOnClickListener { showSmartAssistantChat() }
        }
        // Subtle decorative glow, kept behind the readable content.
        reminder.addView(View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(24, 115, 224, 231))
            }
        }, FrameLayout.LayoutParams(dp(112), dp(112), Gravity.TOP or Gravity.END).apply {
            topMargin = -dp(43); rightMargin = -dp(24)
        })
        val assistantContent = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(15), dp(12), dp(15), dp(12))
        }
        val assistantText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val assistantEyebrow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val assistantStatusDot = object : View(this) {
            private var blinkAnimator: ValueAnimator? = null

            init {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.rgb(105, 229, 184))
                }
            }

            override fun onAttachedToWindow() {
                super.onAttachedToWindow()
                blinkAnimator?.cancel()
                blinkAnimator = ValueAnimator.ofFloat(1f, 0.18f).apply {
                    duration = 850L
                    repeatCount = ValueAnimator.INFINITE
                    repeatMode = ValueAnimator.REVERSE
                    interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                    addUpdateListener { alpha = it.animatedValue as Float }
                    start()
                }
            }

            override fun onDetachedFromWindow() {
                blinkAnimator?.cancel()
                blinkAnimator = null
                alpha = 1f
                super.onDetachedFromWindow()
            }
        }
        assistantEyebrow.addView(assistantStatusDot, LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(5) })
        assistantEyebrow.addView(label(
            tr("همراه هوشمند شما", "YOUR AI COMPANION", "رفيقك الذكي"),
            8.5f, Color.rgb(171, 224, 235), true
        ).apply { gravity = Gravity.CENTER_VERTICAL })
        assistantText.addView(assistantEyebrow, match())
        assistantText.addView(label(
            tr("دستیار هوشمند کیهان", "Kihaan AI Assistant", "مساعد كيهان الذكي"),
            14f, Color.WHITE, true
        ).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(4), 0, dp(3))
        }, match())
        assistantText.addView(label(
            tr("پاسخ‌گو، همراه و همیشه در دسترس", "Ask, explore and find guidance", "اسأل واستكشف واعثر على الإرشاد"),
            9f, Color.rgb(210, 230, 243)
        ).apply { gravity = Gravity.RIGHT }, match())
        applySgKaraText(assistantText.getChildAt(1))
        applySgKaraText(assistantText.getChildAt(2))
        val assistantRobot = ImageView(this).apply {
            setImageResource(R.drawable.assistant_robot_home_exact)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = tr("تصویر ربات دستیار هوشمند کیهان", "Kihaan AI assistant robot", "صورة روبوت كيهان المساعد الذكي")
        }
        assistantContent.addView(assistantRobot, LinearLayout.LayoutParams(dp(68), dp(72)).apply {
            marginEnd = dp(8)
        })
        assistantContent.addView(assistantText, LinearLayout.LayoutParams(0, -2, 1f))
        val assistantAction = TextView(this).apply {
            text = "‹"
            textSize = 27f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(Color.rgb(255, 231, 183))
            // The previous circular outline is removed; rotate the bare chevron
            // 180 degrees counter-clockwise so it points left.
            background = ColorDrawable(Color.TRANSPARENT)
            rotation = 180f
            elevation = 0f
        }
        assistantContent.addView(assistantAction, LinearLayout.LayoutParams(dp(38), dp(38)).apply {
            marginStart = dp(8)
        })
        reminder.addView(assistantContent, FrameLayout.LayoutParams(-1, -1))
        page.addView(reminder, match().apply {
            height = dp(100)
            bottomMargin = dp(22)
        })

        page.addView(label(tr("گنجینهٔ زادالمعاد", "ZadAlmaad Collection", "كنوز زاد المعاد"), 17f, ink, true).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(2), 0, dp(2), dp(10))
        }, match())

        // Compact three-column quick-access grid. Every tile is wired to an
        // existing destination; the icon artwork is drawn natively in Canvas.
        val quickItems = listOf(
            Triple(tr("قرآن کریم", "Holy Quran", "القرآن الكريم"), "quran", "quran"),
            Triple(tr("داستان‌های قرآنی", "Quranic Stories", "القصص القرآني"), "stories", "stories"),
            Triple(tr("مراقبهٔ اعمال", "Daily Self-Reflection", "مراقبة الأعمال"), "muraqabe", "muraqabe"),
            Triple(tr("ادعیه و زیارات", "Prayers & Ziyarat", "الأدعية والزيارات"), "duas", "prayers"),
            Triple(tr("احکام و عبادات", "Rulings & Worship", "الأحكام والعبادات"), "fiqh", "worship"),
            Triple(tr("ذکرشمار", "Dhikr Counter", "عداد الذكر"), "dhikr", "dhikr")
        )
        quickItems.chunked(3).forEachIndexed { rowIndex, rowItems ->
            val tileRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            rowItems.forEachIndexed { columnIndex, item ->
                val index = rowIndex * 3 + columnIndex
                val cardColor = designPalette.surface
                val borderColor = designPalette.outline
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(5), dp(8), dp(5), dp(8))
                    background = rounded(cardColor, ZadAlmaadDesignSystem.Radius.large, borderColor)
                    elevation = if (isDarkTheme) dp(1).toFloat() else dp(2).toFloat()
                    isClickable = true
                    isFocusable = true
                    contentDescription = item.first
                    setOnClickListener {
                        when (item.third) {
                            "quran" -> { recordUsage("quran"); showQuranPage() }
                            "stories" -> { recordUsage("stories"); showQuranicStoriesPage() }
                            "muraqabe" -> { recordUsage("muraqabe_amaal"); showMuraqabeAmaalPage() }
                            "prayers" -> { recordUsage("prayers"); showPrayersPage() }
                            "worship" -> { recordUsage("worship"); showWorshipPage() }
                            "dhikr" -> { recordUsage("dhikr"); showDhikrCounter() }
                            "game" -> showGamePage()
                            "settings" -> showSettingsPage()
                            "about" -> showAboutPage()
                        }
                    }
                }
                card.addView(label(item.first, 11.5f, designPalette.textPrimary, true).apply {
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    maxLines = 2
                    setLineSpacing(dp(1).toFloat(), 1f)
                    typeface = sgKaraSemiBoldTypeface
                }, LinearLayout.LayoutParams(-1, dp(30)))
                tileRow.addView(card, LinearLayout.LayoutParams(0, dp(98), 1f).apply {
                    marginStart = dp(4)
                    marginEnd = dp(4)
                    bottomMargin = dp(10)
                })
            }
            page.addView(tileRow, match())
        }

        page.addView(label(tr("زادالمعاد  •  طراحی توسط سپهر جهانبخش", "Zad Al-Maad • Designed by Sepehr Jahanbakhsh", "زاد المعاد • تصميم سپهر جهانبخش") + "  •  " + tr("نسخه ", "Version ", "الإصدار ") + appVersionName(), 11f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(10))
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
            elevation = 0f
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
                    typeface = sgKaraSemiBoldTypeface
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
            elevation = 0f
            isClickable = true
            isFocusable = true
            // Prevent the indicator's default top-left position from flashing
            // over a navigation item before its first layout positioning.
            alpha = 0f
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
            movingCircle.animate().cancel()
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
            // First place the indicator at the previous selection while hidden.
            // Reveal it only after its starting coordinates are correct.
            alignIndicator(previousSelection, false)
            movingCircle.alpha = 1f
            if (previousSelection != selected) {
                alignIndicator(selected, true)
            } else {
                alignIndicator(selected, false)
            }
        }
        frame.post { installNavigationAutoHide(frame) }
        return frame
    }

    private fun installNavigationAutoHide(navigation: View) {
        if (Build.VERSION.SDK_INT < 23) return
        val root = navigation.rootView
        fun visit(view: View) {
            if (view is ScrollView) {
                var previousY = view.scrollY
                view.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                    val delta = scrollY - oldScrollY
                    if (kotlin.math.abs(delta) >= dp(7)) {
                        val shouldHide = delta > 0 && scrollY > dp(28)
                        navigation.animate().cancel()
                        navigation.animate()
                            .translationY(if (shouldHide) (navigation.height + dp(20)).toFloat() else 0f)
                            .alpha(if (shouldHide) 0f else 1f)
                            .setDuration(190L)
                            .setInterpolator(DecelerateInterpolator())
                            .start()
                        navigation.isClickable = !shouldHide
                        previousY = scrollY
                    }
                }
            }
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) visit(view.getChildAt(i))
            }
        }
        visit(root)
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
        window.statusBarColor = pageBg
        window.navigationBarColor = if (isDarkTheme) pageBg else Color.WHITE
        window.decorView.systemUiVisibility = if (isDarkTheme) 0 else
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pageBg)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(12), dp(24), dp(18))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val yasinImage = ImageView(this).apply {
            assets.open("mohammad_yasin_reference.png").use { stream ->
                setImageBitmap(android.graphics.BitmapFactory.decodeStream(stream))
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            contentDescription = "محمد یاسین، دستیار صفحه بازی‌های زادالمعاد"
        }
        center.addView(yasinImage, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            bottomMargin = dp(14)
        })
        val message = label(
            "محمد یاسین، دستیار صفحه بازی‌های زادالمعاد، به‌زودی صندوقچهٔ بازی‌ها رو باز می‌کنه و کلی براتون بازی داره. این صفحه مخصوص کودکای ناز قرآن‌آموز طراحی شده.",
            16f,
            if (isDarkTheme) Color.rgb(240, 235, 222) else Color.rgb(35, 55, 78),
            true
        ).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setLineSpacing(dp(4).toFloat(), 1.05f)
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        center.addView(message, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))
        root.addView(center, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(createBottomNavigation("game"), LinearLayout.LayoutParams(-1, dp(76)).apply {
            marginStart = dp(16); marginEnd = dp(16)
        })
        setContentView(root)
        refreshAnnouncementBadge()
    }

    private fun showQuranPuzzleGame() {
        currentSubPage = "quran_puzzle"
        showingQuickAccessPage = true
        val prefs = getSharedPreferences("quran_puzzle_progress", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(10), dp(16), dp(18))
            setBackgroundColor(canvas); layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = FrameLayout(this)
        top.addView(label("‹  " + tr("بازگشت", "Back", "رجوع"), 13f, navy, true).apply {
            setPadding(dp(8), dp(8), dp(8), dp(8)); isClickable = true
            setOnClickListener { showGamePage() }
        }, FrameLayout.LayoutParams(-2, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(tr("پازل حفظ قرآن", "Quran Memory Puzzle", "أحجية حفظ القرآن"), 18f, navy, true),
            FrameLayout.LayoutParams(-1, dp(44), Gravity.CENTER))
        applySgKaraText(top)
        root.addView(top, match())
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(20)) }
        scroll.addView(content); root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        content.addView(label(tr("یکی از ۳۷ سوره جزء سی‌ام را انتخاب کن", "Choose one of the 37 surahs in Juz 30", "اختر إحدى سور الجزء الثلاثين الـ٣٧"), 15f, navy, true).apply {
            gravity = Gravity.RIGHT; setPadding(0, dp(6), 0, dp(10))
        }, match())
        for (sn in 78..114) {
            val first = offlineVerse(sn, 1)
            val surahName = cleanSurahDisplayName(first?.optJSONObject("surah")?.optString("name", "سوره " + sn) ?: "سوره " + sn)
            val total = (1..300).takeWhile { offlineVerse(sn, it) != null }.size
            val nextAyah = prefs.getInt("s" + sn, 1)
            val completed = nextAyah > total
            val earnedStars = (nextAyah - 1).coerceIn(0, total)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(13), dp(14), dp(13))
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    if (completed) intArrayOf(Color.rgb(229, 250, 239), Color.rgb(246, 255, 249))
                    else intArrayOf(Color.WHITE, Color.rgb(233, 245, 255))).apply {
                    cornerRadius = dp(18).toFloat()
                    setStroke(dp(1), if (completed) Color.rgb(139, 218, 174) else Color.rgb(198, 222, 246))
                }
                elevation = dp(4).toFloat()
                isClickable = true; isFocusable = true
                setOnClickListener {
                    if (completed) {
                        prefs.edit().putInt("s" + sn, 1).apply()
                        showQuranPuzzleVerse(sn, 1)
                    } else showQuranPuzzleVerse(sn, nextAyah)
                }
            }
            card.addView(label(persianDigits(sn.toString()), 14f, gold, true), LinearLayout.LayoutParams(dp(34), -2))
            val levelInfo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
            levelInfo.addView(label(surahName, 15f, navy, true), match())
            levelInfo.addView(label(tr("ستاره ", "Stars ", "نجوم ") + persianDigits("$earnedStars / $total"), 10f, Color.rgb(190, 139, 35), true).apply {
                setPadding(0, dp(3), 0, 0)
            }, match())
            card.addView(levelInfo, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(label(if (completed) tr("↻ بازی مجدد", "↻ Replay", "↻ أعد اللعب") else persianDigits(nextAyah.toString() + "/" + total),
                if (completed) 10f else 11f, if (completed) Color.rgb(24, 139, 91) else muted, true))
            content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        content.addView(label(
            tr("امتیاز کل: ", "Total points: ", "مجموع النقاط: ") + persianDigits(prefs.getInt("score", 0).toString()) +
                "     " + tr("ستاره: ", "Stars: ", "النجوم: ") + persianDigits(prefs.getInt("stars", 0).toString()),
            13f, gold, true
        ).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(8)) }, match())
        root.addView(createBottomNavigation("game"), LinearLayout.LayoutParams(-1, dp(76)).apply { marginStart = dp(16); marginEnd = dp(16) })
        setContentView(root)
    }

    private fun showQuranPuzzleVerse(surah: Int, ayah: Int) {
        val prefs = getSharedPreferences("quran_puzzle_progress", MODE_PRIVATE)
        val verse = offlineVerse(surah, ayah)
        if (verse == null) {
            Toast.makeText(this, tr("آفرین! این سوره را کامل کردی.", "Great! You completed this surah.", "أحسنت! أكملت هذه السورة."), Toast.LENGTH_LONG).show()
            showQuranPuzzleGame()
            return
        }
        val words = verse.optString("text", "").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        currentSubPage = "quran_puzzle"
        showingQuickAccessPage = true
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(10), dp(16), dp(18))
            setBackgroundColor(canvas); layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = FrameLayout(this)
        top.addView(label("‹  " + tr("فهرست سوره‌ها", "Surah list", "قائمة السور"), 12f, navy, true).apply {
            setPadding(dp(8), dp(8), dp(8), dp(8)); isClickable = true; setOnClickListener { showQuranPuzzleGame() }
        }, FrameLayout.LayoutParams(-2, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(tr("مرحله ", "Stage ", "المرحلة ") + persianDigits(ayah.toString()), 18f, navy, true),
            FrameLayout.LayoutParams(-1, dp(44), Gravity.CENTER))
        applySgKaraText(top)
        root.addView(top, match())
        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(12), dp(4), dp(24)) }
        scroll.addView(body); root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val memorizeCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(18), dp(20), dp(18), dp(20))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(4,31,76), Color.rgb(10,91,157), Color.rgb(20,132,184))).apply {
                cornerRadius = dp(24).toFloat(); setStroke(dp(2), Color.rgb(255,218,132))
            }
            elevation = dp(10).toFloat()
        }
        memorizeCard.addView(label(tr("آیه را بخوان و حفظ کن", "Read and memorize the verse", "اقرأ الآية واحفظها"), 14f, Color.rgb(255,226,164), true), match())
        val verseView = label(verse.optString("text", ""), 25f, white, true).apply {
            gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; typeface = quranArabicTypeface
            setLineSpacing(dp(12).toFloat(), 1.2f); setPadding(0, dp(16), 0, dp(16))
        }
        memorizeCard.addView(verseView, match()); body.addView(memorizeCard, match())
        body.addView(label(tr("وقتی آماده شدی، کلمات مخلوط را به ترتیب آیه بچین.", "When ready, arrange the shuffled words in verse order.", "عندما تكون مستعداً، رتّب الكلمات المختلطة حسب ترتيب الآية."), 12f, muted).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(8))
        }, match())
        val start = label(tr("حفظ کردم؛ شروع پازل", "I memorized it — start puzzle", "حفظتها — ابدأ الأحجية"), 14f, white, true).apply {
            gravity = Gravity.CENTER; background = rounded(blue, 15); setPadding(dp(12), dp(14), dp(12), dp(14))
            isClickable = true; isFocusable = true
        }
        body.addView(start, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        start.setOnClickListener {
            verseView.visibility = View.GONE; start.visibility = View.GONE
            val shuffled = words.indices.shuffled()
            val chosen = mutableListOf<Int>()
            // v0.1.91: keep long verse answers within the available card width.
            // A wrapping grid keeps every selected word inside the answer card,
            // even when a verse contains many words or unusually long Arabic tokens.
            val answer = android.widget.GridLayout(this).apply {
                columnCount = 3
                orientation = android.widget.GridLayout.HORIZONTAL
                useDefaultMargins = false
                alignmentMode = android.widget.GridLayout.ALIGN_MARGINS
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(7), dp(9), dp(7), dp(9))
                background = rounded(white, 14, Color.rgb(220,230,240))
            }
            val options = android.widget.GridLayout(this).apply { columnCount = 2 }
            val status = label("", 13f, navy, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(8)) }
            fun refreshPuzzle() {
                answer.removeAllViews(); options.removeAllViews()
                chosen.forEachIndexed { index, wordIndex ->
                    val chip = label(words[wordIndex], 15f, white, true).apply {
                        gravity = Gravity.CENTER
                        maxLines = 3
                        maxWidth = dp(104)
                        breakStrategy = android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY
                        hyphenationFrequency = android.text.Layout.HYPHENATION_FREQUENCY_NONE
                        background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.rgb(24, 133, 218), Color.rgb(8, 77, 164))).apply {
                            cornerRadius = dp(12).toFloat()
                            setStroke(dp(1), Color.rgb(151, 211, 255))
                        }
                        elevation = dp(3).toFloat()
                        setPadding(dp(6), dp(9), dp(6), dp(9))
                        setOnClickListener { chosen.removeAt(index); refreshPuzzle() }
                    }
                    val answerLp = android.widget.GridLayout.LayoutParams().apply {
                        width = 0; height = -2
                        columnSpec = android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f)
                        setMargins(dp(2), dp(3), dp(2), dp(3))
                    }
                    answer.addView(chip, answerLp)
                }
                shuffled.forEach { wordIndex ->
                    if (!chosen.contains(wordIndex)) {
                        val chip = label(words[wordIndex], 17f, navy, true).apply {
                            gravity = Gravity.CENTER
                            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                                intArrayOf(Color.WHITE, Color.rgb(221, 241, 255))).apply {
                                cornerRadius = dp(12).toFloat()
                                setStroke(dp(1), Color.rgb(173, 211, 241))
                            }
                            elevation = dp(2).toFloat()
                            setPadding(dp(9), dp(11), dp(9), dp(11))
                            setOnClickListener { chosen.add(wordIndex); refreshPuzzle() }
                        }
                        val lp = android.widget.GridLayout.LayoutParams().apply {
                            width = 0; height = -2; columnSpec = android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f)
                            setMargins(dp(3), dp(3), dp(3), dp(3))
                        }
                        options.addView(chip, lp)
                    }
                }
                status.text = persianDigits(chosen.size.toString() + " / " + words.size)
            }
            body.addView(label(tr("کلمات را به ترتیب آیه انتخاب کن", "Select words in verse order", "اختر الكلمات حسب ترتيب الآية"), 14f, navy, true).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(8))
            }, match())
            body.addView(answer, match()); body.addView(options, match()); body.addView(status, match())
            val check = label(tr("بررسی پاسخ", "Check answer", "تحقق من الإجابة"), 14f, white, true).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.rgb(20, 157, 111), Color.rgb(9, 119, 93))).apply {
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), Color.rgb(155, 237, 199))
                }
                elevation = dp(5).toFloat()
                setPadding(dp(12), dp(14), dp(12), dp(14))
                isClickable = true; isFocusable = true
                setOnClickListener {
                    if (chosen == words.indices.toList()) {
                        prefs.edit()
                            .putInt("s" + surah, ayah + 1)
                            .putInt("score", prefs.getInt("score", 0) + 10)
                            .putInt("stars", prefs.getInt("stars", 0) + 1)
                            .apply()
                        showPuzzleStarReward {
                            showQuranPuzzleVerse(surah, ayah + 1)
                        }
                    } else {
                        status.text = tr("هنوز درست نیست؛ دوباره تلاش کن.", "Not quite. Try again.", "ليست صحيحة بعد. حاول مرة أخرى.")
                        status.setTextColor(Color.rgb(190,65,65))
                    }
                }
            }
            body.addView(check, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
            refreshPuzzle()
        }
        root.addView(createBottomNavigation("game"), LinearLayout.LayoutParams(-1, dp(76)).apply { marginStart = dp(16); marginEnd = dp(16) })
        setContentView(root)
    }

    // Match the Announcement Center header typography, dimensions and back control exactly.
    private fun createQuranicStoriesHeader(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(18), dp(0), dp(18), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.rgb(7, 39, 88))
                setCornerRadii(floatArrayOf(
                    0f, 0f, 0f, 0f,
                    dp(18).toFloat(), dp(18).toFloat(),
                    dp(18).toFloat(), dp(18).toFloat()
                ))
            }
            addView(label("‹", 27f, white, true).apply {
                gravity = Gravity.CENTER
                background = rounded(Color.argb(35, 255, 255, 255), 15, Color.argb(90, 255, 255, 255))
                minWidth = dp(46); minHeight = dp(44)
                isClickable = true; isFocusable = true
                contentDescription = tr("بازگشت", "Back", "رجوع")
                setOnClickListener { currentSubPage = ""; showingQuickAccessPage = false; showHome() }
            }, LinearLayout.LayoutParams(dp(46), dp(46)))
            val heading = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            heading.addView(label(
                tr("داستان‌های قرآنی", "Quranic Stories", "القصص القرآني"),
                18f, white, true
            ).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                includeFontPadding = true
                setPadding(0, dp(4), 0, dp(4))
            }, match())
            heading.addView(label(
                tr("«روایت های شنیدنی از قرآن»", "«Engaging stories from the Quran»", "«قصص شيقة من القرآن»"),
                10f, Color.rgb(232, 243, 255)
            ).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(0, dp(4), 0, 0)
            }, match())
            addView(heading, LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginStart = dp(8); marginEnd = dp(8)
            })
            addView(View(this@MainActivity), LinearLayout.LayoutParams(dp(46), dp(46)))
            applySgKaraText(this)
        }
    }

    private fun showQuranicStoriesPage() {
        currentSubPage = "stories"
        showingQuickAccessPage = true
        window.statusBarColor = Color.rgb(7, 39, 88)
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(canvas); setPadding(0, 0, 0, dp(16)); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        root.addView(createQuranicStoriesHeader(), LinearLayout.LayoutParams(-1, -2))
        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(24)) }
        scroll.addView(content); root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val stories = quranStories()
        // Keep the topic prompt as the first content element; omit the redundant story-count row.
        content.addView(label(tr("موضوع داستان را انتخاب کنید", "Choose a story topic", "اختر موضوع القصة"), 15f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(5), 0, dp(9))
        }, match())
        val categories = listOf("همه", "پیامبران و اقوام", "آفرینش", "بانوان و الگوها", "ایمان و پایداری", "حکمت و اخلاق", "نشانه‌های الهی")
        val categoryScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val categoryRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        categoryScroll.addView(categoryRow); content.addView(categoryScroll, LinearLayout.LayoutParams(-1, dp(46)))
        val listTitle = label("", 14f, navy, true).apply { gravity = Gravity.RIGHT; setPadding(0, dp(17), 0, dp(8)) }
        content.addView(listTitle, match())
        val cards = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(cards, match())
        var selectedCategory = "همه"
        fun renderStories() {
            cards.removeAllViews()
            val filtered = if (selectedCategory == "همه") stories else stories.filter { it.category == selectedCategory }
            listTitle.text = persianDigits(filtered.size.toString()) + "  " + tr("داستان برای مطالعه", "stories to explore", "قصة للقراءة")
            filtered.forEachIndexed { index, story ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(13), dp(13), dp(13), dp(13))
                    background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.WHITE, Color.rgb(242,248,253))).apply { cornerRadius = dp(17).toFloat(); setStroke(dp(1), Color.rgb(220,231,241)) }
                    elevation = dp(2).toFloat(); isClickable = true; isFocusable = true
                    setOnClickListener { showQuranStoryDetail(story, index + 1) }
                }
                val number = FrameLayout(this).apply {
                    background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(8,56,120), Color.rgb(23,126,174))).apply { cornerRadius = dp(13).toFloat() }
                    addView(label(persianDigits((index + 1).toString()), 14f, white, true), FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER))
                }
                card.addView(number, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(11) })
                val copy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
                copy.addView(label(story.title, 13f, navy, true).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; maxLines = 2 }, match())
                copy.addView(label(story.category, 10f, Color.rgb(15,126,150), true).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; setPadding(0, dp(5), 0, 0) }, match())
                card.addView(copy, LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(label("←", 22f, gold, true).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER }, LinearLayout.LayoutParams(dp(28), dp(36)))
                cards.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
            }
        }
        fun renderCategories() {
            categoryRow.removeAllViews()
            categories.forEach { category ->
                val chip = label(category, 10f, if (category == selectedCategory) white else navy, true).apply {
                    setPadding(dp(13), dp(8), dp(13), dp(8))
                    background = rounded(if (category == selectedCategory) Color.rgb(8,67,137) else Color.WHITE, 18, if (category == selectedCategory) gold else Color.rgb(210,224,237))
                    isClickable = true
                    setOnClickListener { selectedCategory = category; renderCategories(); renderStories() }
                }
                categoryRow.addView(chip, LinearLayout.LayoutParams(-2, dp(38)).apply { marginEnd = dp(6) })
            }
        }
        renderCategories(); renderStories()
        setContentView(root)
    }


    private fun showPrayersPage() {
        currentSubPage = "prayers"
        showingQuickAccessPage = true
        recordUsage("prayers")
        // Match the Muraqabe Amaal header: navy status bar with light system icons.
        window.statusBarColor = Color.rgb(7, 39, 88)
        window.navigationBarColor = if (isDarkTheme) Color.rgb(18, 25, 38) else Color.WHITE
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        window.decorView.systemUiVisibility = if (isDarkTheme) 0 else
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        data class PrayerItem(val title: String, val category: String, val lines: List<Pair<String, String>>, val source: String, val sourceUrl: String)
        val prayerData = JSONObject(assets.open("prayers_offline.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            .optJSONArray("prayers") ?: org.json.JSONArray()
        val items = (0 until prayerData.length()).map { index ->
            val item = prayerData.getJSONObject(index)
            val sourceLines = item.optJSONArray("lines") ?: org.json.JSONArray()
            val lines = (0 until sourceLines.length()).map { lineIndex ->
                val line = sourceLines.getJSONObject(lineIndex)
                line.optString("ar") to line.optString("fa")
            }
            val title = item.optString("title")
                .replace(Regex("[←→➜➝➞➟›»❯❮⟵⟶➤➔]+"), "")
                .trim()
            val rawCategory = item.optString("category").trim()
            val category = when {
                title.startsWith("زیارت") || rawCategory.contains("زیارت") -> "زیارت"
                title.startsWith("مناجات") || rawCategory.contains("مناجات") -> "مناجات"
                else -> "دعا"
            }
            PrayerItem(title, category, lines, item.optString("source"), item.optString("source_url"))
        }
        fun createPrayersHeader(): View {
            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(0), dp(18), dp(12))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(7, 39, 88))
                    setCornerRadii(floatArrayOf(
                        0f, 0f, 0f, 0f,
                        dp(18).toFloat(), dp(18).toFloat(),
                        dp(18).toFloat(), dp(18).toFloat()
                    ))
                }
            }
            header.addView(label("‹", 27f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                background = rounded(Color.argb(35, 255, 255, 255), 15, Color.argb(90, 255, 255, 255))
                minWidth = dp(46); minHeight = dp(44)
                isClickable = true; isFocusable = true
                contentDescription = tr("بازگشت", "Back", "رجوع")
                setOnClickListener { currentSubPage = ""; showingQuickAccessPage = false; showHome() }
            }, LinearLayout.LayoutParams(dp(46), dp(46)))
            val heading = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            heading.addView(label(
                tr("ادعیه و زیارات", "Prayers & Ziyarat", "الأدعية والزيارات"),
                18f, Color.WHITE, true
            ).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                includeFontPadding = true
                setPadding(0, dp(4), 0, dp(4))
            }, match())
            heading.addView(label(
                tr("«نجوای دل»", "«Whispers of the Heart»", "«همسات القلب»"),
                10f, Color.rgb(232, 243, 255)
            ).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(0, dp(4), 0, 0)
            }, match())
            header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginStart = dp(8); marginEnd = dp(8)
            })
            header.addView(View(this), LinearLayout.LayoutParams(dp(46), dp(46)))
            applySgKaraText(header)
            return header
        }

        fun createPrayersBody(): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, 0)
            // Android 15 draws the status bar edge-to-edge. Keep its inset area
            // the same deep navy as this page header while the content stays on canvas.
            background = android.graphics.drawable.LayerDrawable(arrayOf(
                ColorDrawable(canvas),
                ColorDrawable(Color.rgb(7, 39, 88))
            )).apply {
                setLayerSize(1, -1, dp(28))
                setLayerGravity(1, Gravity.TOP)
            }
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root.addView(createPrayersHeader(), LinearLayout.LayoutParams(-1, -2))
        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        val content = createPrayersBody()
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        content.addView(label("مجموعه را بر اساس نوع متن انتخاب کنید", 14f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(14), 0, dp(12))
        }, match())

        val categoryOptions = listOf("همه", "دعا", "زیارت", "مناجات")
        var selectedCategory = "همه"
        val categoryBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(4))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        content.addView(categoryBar, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(14)
        })
        val cards = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(cards, match())

        fun renderPrayerCards() {
            cards.removeAllViews()
            val filteredItems = if (selectedCategory == "همه") items else items.filter { it.category == selectedCategory }
            filteredItems.forEachIndexed { index, item ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(13), dp(13), dp(13), dp(13))
                    background = GradientDrawable().apply {
                        setColor(Color.WHITE)
                        cornerRadius = dp(15).toFloat()
                        setStroke(dp(1), Color.rgb(225, 233, 241))
                    }
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { showPrayerDetail(item.title, item.category, item.lines, item.source, item.sourceUrl) }
                }
                val num = TextView(this).apply {
                    text = persianDigits((index + 1).toString())
                    textSize = 13f
                    typeface = bodyTypeface
                    gravity = Gravity.CENTER
                    setTextColor(navy)
                    background = GradientDrawable().apply {
                        setColor(Color.rgb(235, 242, 249))
                        cornerRadius = dp(11).toFloat()
                    }
                }
                card.addView(num, LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                    marginStart = dp(11)
                })
                card.addView(TextView(this).apply {
                    text = item.title
                    textSize = 13f
                    typeface = bodyTypeface
                    setTextColor(navy)
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                }, LinearLayout.LayoutParams(0, -2, 1f))
                cards.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(8)
                })
            }
            if (filteredItems.isEmpty()) {
                cards.addView(label("در این دسته هنوز موردی ثبت نشده است.", 12f, muted).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(24), 0, dp(24))
                }, match())
            }
        }

        fun renderPrayerCategories() {
            categoryBar.removeAllViews()
            categoryOptions.forEach { option ->
                val count = if (option == "همه") items.size else items.count { it.category == option }
                val selected = selectedCategory == option
                val chip = TextView(this).apply {
                    text = option
                    textSize = 11f
                    typeface = sgKaraSemiBoldTypeface
                    gravity = Gravity.CENTER
                    setTextColor(if (selected) Color.WHITE else navy)
                    setPadding(dp(11), dp(10), dp(11), dp(10))
                    background = GradientDrawable().apply {
                        setColor(if (selected) navy else Color.WHITE)
                        cornerRadius = dp(12).toFloat()
                        setStroke(dp(1), if (selected) navy else Color.rgb(218, 228, 238))
                    }
                    isClickable = true
                    isFocusable = true
                    contentDescription = "$option، $count مورد"
                    setOnClickListener {
                        selectedCategory = option
                        renderPrayerCategories()
                        renderPrayerCards()
                    }
                }
                categoryBar.addView(chip, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginStart = if (option == categoryOptions.first()) 0 else dp(5)
                })
            }
        }

        renderPrayerCategories()
        renderPrayerCards()
        setContentView(root)
    }

    private fun showPrayerDetail(title: String, category: String, lines: List<Pair<String, String>>, source: String = "", sourceUrl: String = "") {
        currentSubPage = "prayer_detail"
        showingQuickAccessPage = true
        // Match the Muraqabe Amaal header: navy status bar with light system icons.
        window.statusBarColor = Color.rgb(7, 39, 88)
        window.navigationBarColor = if (isDarkTheme) Color.rgb(18, 25, 38) else Color.WHITE
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        window.decorView.systemUiVisibility = if (isDarkTheme) 0 else
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(10), dp(16), dp(16)); setBackgroundColor(canvas); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val top = FrameLayout(this)
        val back = standardBackButton { showPrayersPage() }
        top.addView(back, FrameLayout.LayoutParams(-2, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(title, 17f, navy, true), FrameLayout.LayoutParams(-1, dp(44), Gravity.CENTER))
        applySgKaraText(top)
        root.addView(top, match())
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(12), 0, dp(24)) }
        scroll.addView(content); root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        content.addView(label("متن عربی و ترجمه فارسی، سطر به سطر", 14f, navy, true).apply { gravity = Gravity.RIGHT; setPadding(0, dp(18), 0, dp(10)) }, match())
        val arabicFont = Typeface.createFromAsset(assets, "fonts/Amiri-Regular.ttf")
        (listOf("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ" to "به نام خداوند بخشنده مهربان.") + lines).forEach { (arabicText, translationText) ->
            val lineCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(15), dp(15), dp(15), dp(14))
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.WHITE, Color.rgb(246,250,253))).apply { cornerRadius = dp(16).toFloat(); setStroke(dp(1), Color.rgb(225,234,243)) }
            }
            lineCard.addView(TextView(this).apply {
                text = arabicText; textSize = 23f; setTextColor(navy); gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL
                typeface = arabicFont; setLineSpacing(dp(8).toFloat(), 1.14f); setPadding(dp(6), dp(7), dp(6), dp(12))
                includeFontPadding = true
            }, match())
            lineCard.addView(View(this).apply { setBackgroundColor(Color.rgb(226,234,242)) }, LinearLayout.LayoutParams(-1, dp(1)))
            lineCard.addView(TextView(this).apply {
                text = translationText; textSize = 15f; setTextColor(designPalette.textPrimary); gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL
                typeface = bodyTypeface; setLineSpacing(dp(7).toFloat(), 1.12f); setPadding(dp(6), dp(12), dp(6), dp(5))
                includeFontPadding = true
            }, match())
            content.addView(lineCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(13) })
        }
        setContentView(root)
    }

    private fun showWorshipPage() {
        currentSubPage = "worship"
        showingQuickAccessPage = true
        recordUsage("worship")
        // Match the Muraqabe Amaal header: navy status bar with light system icons.
        window.statusBarColor = Color.rgb(7, 39, 88)
        window.navigationBarColor = if (isDarkTheme) Color.rgb(18, 25, 38) else Color.WHITE
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        window.decorView.systemUiVisibility = if (isDarkTheme) 0 else
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        data class FiqhTopic(val title: String, val content: String)
        data class FiqhChapter(val title: String, val topics: List<FiqhTopic>)

        // Keep the archive in memory, but create topic/body views only on demand.
        val book = offlineFiqhBook
        val chapterArray = book.optJSONArray("chapters") ?: org.json.JSONArray()
        val stats = book.optJSONObject("stats")
        val chapters = ArrayList<FiqhChapter>(chapterArray.length())
        for (i in 0 until chapterArray.length()) {
            val item = chapterArray.optJSONObject(i) ?: continue
            val topicsJson = item.optJSONArray("topics") ?: org.json.JSONArray()
            val topics = ArrayList<FiqhTopic>(topicsJson.length())
            for (j in 0 until topicsJson.length()) {
                val topic = topicsJson.optJSONObject(j) ?: continue
                topics.add(FiqhTopic(topic.optString("title"), topic.optString("content")))
            }
            chapters.add(FiqhChapter(item.optString("title"), topics))
        }

        fun createWorshipHeader(): View {
            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(0), dp(18), dp(12))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(7, 39, 88))
                    setCornerRadii(floatArrayOf(
                        0f, 0f, 0f, 0f,
                        dp(18).toFloat(), dp(18).toFloat(),
                        dp(18).toFloat(), dp(18).toFloat()
                    ))
                }
            }
            header.addView(label("‹", 27f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                background = rounded(Color.argb(35, 255, 255, 255), 15, Color.argb(90, 255, 255, 255))
                minWidth = dp(46); minHeight = dp(44)
                isClickable = true; isFocusable = true
                contentDescription = tr("بازگشت", "Back", "رجوع")
                setOnClickListener { showingQuickAccessPage = false; showHome() }
            }, LinearLayout.LayoutParams(dp(46), dp(46)))
            val heading = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            heading.addView(label(
                tr("احکام و عبادات", "Rulings & Worship", "الأحكام والعبادات"),
                18f, Color.WHITE, true
            ).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                includeFontPadding = true
                setPadding(0, dp(4), 0, dp(4))
            }, match())
            heading.addView(label(
                tr("«سیر الی الله»", "«The Journey to God»", "«السير إلى الله»"),
                10f, Color.rgb(232, 243, 255)
            ).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(0, dp(4), 0, 0)
            }, match())
            header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginStart = dp(8); marginEnd = dp(8)
            })
            header.addView(View(this), LinearLayout.LayoutParams(dp(46), dp(46)))
            applySgKaraText(header)
            return header
        }

        fun createWorshipBody(searchView: EditText, scrollView: ScrollView): LinearLayout =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(10), dp(16), dp(12))
                setBackgroundColor(designPalette.background)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                addView(searchView, LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(7); bottomMargin = dp(9)
                })
                addView(scrollView, LinearLayout.LayoutParams(-1, 0, 1f))
            }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, 0)
            // Match the status-bar inset to the header on Android 15 edge-to-edge.
            background = android.graphics.drawable.LayerDrawable(arrayOf(
                ColorDrawable(designPalette.background),
                ColorDrawable(Color.rgb(7, 39, 88))
            )).apply {
                setLayerSize(1, -1, dp(28))
                setLayerGravity(1, Gravity.TOP)
            }
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val worshipHeader = createWorshipHeader()
        root.addView(worshipHeader, LinearLayout.LayoutParams(-1, -2))

        val search = EditText(this).apply {
            hint = tr("جست‌وجو در متن همه پرسش‌ها و پاسخ‌ها", "Search all questions and answers", "ابحث في جميع الأسئلة والأجوبة")
            textSize = 13f
            setTextColor(ink)
            setHintTextColor(muted)
            typeface = bodyTypeface
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            textDirection = View.TEXT_DIRECTION_RTL
            setPadding(dp(14), dp(11), dp(14), dp(11))
            background = rounded(designPalette.surface, 14, designPalette.outline)
        }
        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(3), 0, dp(22))
        }
        scroll.addView(content)

        // The worship body owns its background, spacing, search field and scrollable content.
        // Keeping it separate from the header prevents visual changes from leaking across sections.
        val worshipBody = createWorshipBody(search, scroll)
        root.addView(worshipBody, LinearLayout.LayoutParams(-1, 0, 1f))

        fun addIntro() {
            val hero = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(18), dp(18), dp(18), dp(16))
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(75,43,29), Color.rgb(143,91,42))).apply {
                    cornerRadius = dp(22).toFloat()
                    setStroke(dp(1), gold)
                }
            }
            hero.addView(label("متن کامل آفلاین اجوبة الاستفتائات", 18f, white, true), match())
            hero.addView(label("امام شهید آیت‌الله العظمی سیدعلی حسینی خامنه‌ای", 12f, Color.rgb(255,235,202)), match())
            val chapterCount = stats?.optInt("chapters", chapters.size) ?: chapters.size
            val topicCount = stats?.optInt("topics", chapters.map { it.topics.size }.sum()) ?: chapters.map { it.topics.size }.sum()
            val contentCount = stats?.optInt("contentEntries", 0) ?: 0
            hero.addView(label(persianDigits(chapterCount.toString()) + " فصل  •  " + persianDigits(topicCount.toString()) + " عنوان  •  " + persianDigits(contentCount.toString()) + " متن پرسش‌وپاسخ", 11f, Color.rgb(255,235,202)), match())
            content.addView(hero, match())

            val notice = label(
                "متن کتاب داخل برنامه ذخیره شده و مطالعه و جست‌وجوی آن بدون اینترنت انجام می‌شود. برای سبک و سریع ماندن صفحه، متن هر موضوع فقط پس از انتخاب آن ساخته و نمایش داده می‌شود. این مجموعه آرشیوی از متن منبع است و جایگزین مراجعه به مرجع تقلید فعلی شما نیست.",
                11f, ink
            ).apply {
                gravity = Gravity.RIGHT
                setPadding(dp(13), dp(11), dp(13), dp(11))
                setLineSpacing(dp(3).toFloat(), 1.03f)
                background = rounded(designPalette.surface, 14, designPalette.outline)
            }
            content.addView(notice, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10); bottomMargin = dp(9) })
        }

        fun addSource() {
            val source = label("منبع کتاب: پایگاه رسمی Leader.ir  •  نسخهٔ آفلاین ذخیره‌شده در برنامه", 10f, muted).apply {
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(16), dp(8), dp(8))
                isClickable = true
                setOnClickListener {
                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.leader.ir/fa/book/2/اجوبة‌الاستفتائات"))) }
                    catch (_: Exception) { Toast.makeText(this@MainActivity, "امکان باز کردن منبع وجود ندارد.", Toast.LENGTH_SHORT).show() }
                }
            }
            content.addView(source, match())
        }

        lateinit var renderChapter: (Int, String) -> Unit

        fun renderChapterList(rawQuery: String) {
            worshipSelectedChapterIndex = null
            val query = rawQuery.trim().lowercase()
            content.removeAllViews()
            addIntro()
            var matchingCount = 0

            chapters.forEachIndexed { index, chapter ->
                val matches = if (query.isEmpty()) emptyList() else chapter.topics.filter {
                    it.title.lowercase().contains(query) || it.content.lowercase().contains(query)
                }
                val chapterMatches = query.isEmpty() || chapter.title.lowercase().contains(query) || matches.isNotEmpty()
                if (!chapterMatches) return@forEachIndexed
                val count = if (query.isEmpty()) chapter.topics.size else matches.size
                matchingCount += matches.size

                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(14), dp(14), dp(14))
                    background = rounded(designPalette.surface, 15, Color.rgb(220,231,241))
                    elevation = dp(1).toFloat()
                    isClickable = true
                    isFocusable = true
                }
                card.addView(label(persianDigits((index + 1).toString()), 13f, gold, true), LinearLayout.LayoutParams(dp(30), -2))
                card.addView(label(chapter.title, 13f, navy, true), LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(label(persianDigits(count.toString() + " عنوان  ›"), 10f, muted))
                card.setOnClickListener { renderChapter(index, query) }
                content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) })
            }

            if (query.isNotEmpty()) {
                val msg = if (matchingCount == 0) "نتیجه‌ای برای «" + rawQuery + "» پیدا نشد." else
                    "در " + persianDigits(matchingCount.toString()) + " عنوان نتیجه پیدا شد؛ برای مشاهده، فصل مربوط را لمس کنید."
                content.addView(label(msg, 11f, muted).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(12), dp(8), dp(8))
                }, match())
            }
            addSource()
        }

        renderChapter = fun(index: Int, filter: String) {
            val chapter = chapters.getOrNull(index) ?: return
            worshipSelectedChapterIndex = index
            val query = filter.trim().lowercase()
            content.removeAllViews()

            val chapterTop = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(8), dp(4), dp(12))
            }
            val listBack = label("‹  " + tr("فهرست فصل‌ها", "All chapters", "جميع الأبواب"), 12f, blue, true).apply {
                isClickable = true
                setOnClickListener { renderChapterList(search.text?.toString() ?: "") }
            }
            chapterTop.addView(listBack, LinearLayout.LayoutParams(0, -2, 1f))
            chapterTop.addView(label(persianDigits((index + 1).toString() + " از " + chapters.size.toString()), 10f, muted))
            content.addView(chapterTop, match())
            content.addView(label(chapter.title, 17f, navy, true), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

            val visibleTopics = if (query.isEmpty()) chapter.topics else chapter.topics.filter {
                it.title.lowercase().contains(query) || it.content.lowercase().contains(query)
            }
            visibleTopics.forEach { topic ->
                if (topic.title.isBlank() && topic.content.isBlank()) return@forEach
                val topicCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    background = rounded(designPalette.surface, 13, designPalette.outline)
                }
                val heading = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                heading.addView(label(topic.title.ifBlank { "بدون عنوان" }, 12f, blue, true), LinearLayout.LayoutParams(0, -2, 1f))
                val arrow = label("⌄", 17f, gold, true)
                heading.addView(arrow)
                topicCard.addView(heading, match())

                var body: TextView? = null
                var expanded = false
                fun toggleBody() {
                    if (!expanded) {
                        val textView = label(topic.content, 12f, ink).apply {
                            gravity = Gravity.RIGHT
                            textDirection = View.TEXT_DIRECTION_RTL
                            setTextIsSelectable(true)
                            setLineSpacing(dp(5).toFloat(), 1.05f)
                            setPadding(dp(4), dp(11), dp(4), dp(4))
                        }
                        body = textView
                        topicCard.addView(textView, match())
                        expanded = true
                        arrow.text = "⌃"
                    } else {
                        body?.let { topicCard.removeView(it) }
                        body = null
                        expanded = false
                        arrow.text = "⌄"
                    }
                }
                topicCard.setOnClickListener { toggleBody() }
                content.addView(topicCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) })
            }
            if (visibleTopics.isEmpty()) {
                content.addView(label("در این فصل موضوعی مطابق عبارت جست‌وجو پیدا نشد.", 11f, muted), match())
            }
            addSource()
            scroll.post { scroll.scrollTo(0, 0) }
        }

        renderChapterList("")
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        var pendingSearch: Runnable? = null
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                pendingSearch?.let { handler.removeCallbacks(it) }
                val value = s?.toString() ?: ""
                val task = Runnable { renderChapterList(value) }
                pendingSearch = task
                handler.postDelayed(task, 280)
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        setContentView(root)
    }

    private fun quranStoryVerseRefs(title: String): List<Pair<Int, Int>> {
        val ranges: List<Triple<Int, Int, Int>> = when (title) {
            "آفرینش آدم و سجده فرشتگان" -> listOf(Triple(2,30,34), Triple(7,11,18), Triple(15,28,43), Triple(38,71,85))
            "آدم و حوا در بهشت" -> listOf(Triple(2,35,39), Triple(7,19,25), Triple(20,115,123))
            "هابيل و قابيل" -> listOf(Triple(5,27,31))
            "کشتی نوح" -> listOf(Triple(11,25,49), Triple(23,23,30))
            "نوح و پسرش" -> listOf(Triple(11,42,47))
            "هود و قوم عاد" -> listOf(Triple(7,65,72), Triple(11,50,60), Triple(26,123,140))
            "صالح و ناقه الهی" -> listOf(Triple(7,73,79), Triple(11,61,68), Triple(26,141,159))
            "ابراهیم و شکستن بت‌ها" -> listOf(Triple(21,51,67))
            "ابراهیم در آتش" -> listOf(Triple(21,68,70), Triple(37,97,98))
            "ابراهیم و اسماعیل؛ بنای کعبه" -> listOf(Triple(2,124,129), Triple(14,35,41))
            "آزمون ابراهیم و اسماعیل" -> listOf(Triple(37,99,111))
            "مهمانان ابراهیم" -> listOf(Triple(11,69,76), Triple(15,51,60), Triple(51,24,37))
            "لوط و قوم گناهکار" -> listOf(Triple(11,77,83), Triple(26,160,175), Triple(29,28,35))
            "یوسف؛ رؤیای یازده ستاره" -> listOf(Triple(12,4,6))
            "یوسف و چاه" -> listOf(Triple(12,7,18))
            "یوسف در خانه عزیز مصر" -> listOf(Triple(12,21,35))
            "یوسف و زندان" -> listOf(Triple(12,36,42))
            "یوسف و خواب پادشاه" -> listOf(Triple(12,43,57))
            "دیدار دوباره یوسف و خانواده" -> listOf(Triple(12,58,101))
            "موسی در گهواره" -> listOf(Triple(20,37,40), Triple(28,7,13))
            "موسی و آتش طور" -> listOf(Triple(20,9,24), Triple(27,7,14))
            "موسی و فرعون" -> listOf(Triple(20,43,79), Triple(28,36,42))
            "موسی و ساحران" -> listOf(Triple(7,109,126), Triple(20,56,73))
            "شکافته شدن دریا" -> listOf(Triple(26,52,68), Triple(10,90,92))
            "موسی و خضر" -> listOf(Triple(18,60,82))
            "گوساله‌پرستی بنی‌اسرائیل" -> listOf(Triple(7,148,154), Triple(20,83,98))
            "داوود و جالوت" -> listOf(Triple(2,246,251))
            "سلیمان و مورچه" -> listOf(Triple(27,15,19))
            "سلیمان و هدهد" -> listOf(Triple(27,20,28))
            "ملکه سبا و تخت شگفت‌انگیز" -> listOf(Triple(27,29,44))
            "ایوب و صبر در بیماری" -> listOf(Triple(21,83,84), Triple(38,41,44))
            "یونس در شکم ماهی" -> listOf(Triple(21,87,88), Triple(37,139,148))
            "زکریا و دعای فرزند" -> listOf(Triple(3,38,41), Triple(19,2,15), Triple(21,89,90))
            "مریم و روزی محراب" -> listOf(Triple(3,37,37))
            "بشارت تولد عیسی" -> listOf(Triple(3,42,47), Triple(19,16,21))
            "تولد عیسی و درخت خرما" -> listOf(Triple(19,22,26))
            "سخن گفتن عیسی در گهواره" -> listOf(Triple(19,27,33))
            "اصحاب کهف" -> listOf(Triple(18,9,26))
            "باغداران ناسپاس" -> listOf(Triple(68,17,33))
            "دو صاحب باغ" -> listOf(Triple(18,32,44))
            "لقمان و سفارش‌های حکیمانه" -> listOf(Triple(31,12,19))
            "ذوالقرنین و سد یأجوج و مأجوج" -> listOf(Triple(18,83,98))
            "قارون و گنج‌هایش" -> listOf(Triple(28,76,82))
            "اصحاب فیل" -> listOf(Triple(105,1,5))
            "اصحاب سبت" -> listOf(Triple(7,163,166), Triple(2,65,66))
            "مائده آسمانی حواریون" -> listOf(Triple(5,112,115))
            "مؤمن آل فرعون" -> listOf(Triple(40,28,45))
            "اصحاب اخدود" -> listOf(Triple(85,4,10))
            "اصحاب قریه و پیام‌آوران" -> listOf(Triple(36,13,27))
            "مردی که از کنار شهر ویران گذشت" -> listOf(Triple(2,259,259))
            "گاو بنی‌اسرائیل" -> listOf(Triple(2,67,73))
            "آزمون طالوت و رودخانه" -> listOf(Triple(2,246,252))
            "اصحاب رس" -> listOf(Triple(25,38,38), Triple(50,12,14))
            "سبأ و سیل عَرِم" -> listOf(Triple(34,15,19))
            "دعای اصحاب کهف" -> listOf(Triple(18,10,16))
            "توبه سه مؤمن در ماجرای تبوک" -> listOf(Triple(9,118,118))
            "هجرت پیامبر و غار ثور" -> listOf(Triple(9,40,40))
            "صلح حدیبیه" -> listOf(Triple(48,1,29))
            "شعیب و مردم مدین" -> listOf(Triple(7,85,93), Triple(11,84,95), Triple(29,36,37))
            "شعیب و اصحاب ایکه" -> listOf(Triple(26,176,191), Triple(15,78,79))
            "الیاس و پرستش بعل" -> listOf(Triple(37,123,132))
            "هاروت و ماروت در بابل" -> listOf(Triple(2,102,102))
            "بنی‌اسرائیل و درخواست دیدن خدا" -> listOf(Triple(2,55,56), Triple(7,155,156))
            else -> emptyList()
        }
        return ranges.flatMap { (surah, first, last) -> (first..last).map { surah to it } }
    }

    private fun showQuranStoryDetail(story: QuranStory, number: Int) {
        currentSubPage = "story_detail"
        showingQuickAccessPage = true
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(canvas); setPadding(dp(16), dp(10), dp(16), dp(18)); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val top = FrameLayout(this)
        val back = label("‹", 27f, navy, true).apply {
            gravity = Gravity.CENTER
            contentDescription = tr("بازگشت به همه داستان‌ها", "Back to all stories", "العودة إلى كل القصص")
            background = rounded(if (isDarkTheme) Color.rgb(37,53,74) else Color.WHITE, 15,
                if (isDarkTheme) Color.rgb(70,91,118) else Color.rgb(220,231,243))
            minWidth = dp(46); minHeight = dp(44)
            isClickable = true
            isFocusable = true
            setOnClickListener { showQuranicStoriesPage() }
        }
        top.addView(back, FrameLayout.LayoutParams(dp(46), dp(46), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(tr("روایت قرآنی", "Quranic narrative", "قصة قرآنية"), 17f, navy, true), FrameLayout.LayoutParams(-1, dp(44), Gravity.CENTER))
        applySgKaraText(top)
        root.addView(top, match())
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(12), 0, dp(24)) }
        scroll.addView(content); root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(20), dp(24), dp(20), dp(24))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(5,39,91), Color.rgb(13,101,166), Color.rgb(17,130,148))).apply { cornerRadius = dp(24).toFloat(); setStroke(dp(1), gold) }
            elevation = dp(4).toFloat()
        }
        hero.addView(label(tr("داستان شماره ", "Story ", "القصة ") + persianDigits(number.toString()), 11f, Color.rgb(255,226,164), true), match())
        hero.addView(label(story.title, 21f, white, true).apply { setPadding(0, dp(8), 0, dp(8)); setLineSpacing(dp(4).toFloat(), 1.05f) }, match())
        hero.addView(label(story.category, 11f, Color.rgb(225,241,255)), match())
        content.addView(hero, match())
        content.addView(label(tr("متن روایت بر پایه آیات قرآن", "The account, directly from Quranic verses", "نص القصة من الآيات القرآنية"), 16f, navy, true).apply { gravity = Gravity.RIGHT; setPadding(0, dp(22), 0, dp(9)) }, match())
        val refs = quranStoryVerseRefs(story.title)
        val translationMap = offlineTranslationMap()
        if (refs.isEmpty()) {
            content.addView(label("برای این عنوان، نشانی آیات در نسخه منبع ثبت نشده است؛ بنابراین متنی به داستان افزوده نشده است.", 14f, ink).apply {
                gravity = Gravity.RIGHT
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = rounded(Color.WHITE, 16, Color.rgb(222,232,241))
            }, match())
        } else {
            refs.forEach { ref ->
                val surahNumber = ref.first
                val ayahNumber = ref.second
                val verse = offlineVerse(surahNumber, ayahNumber)
                val translated = translationMap.optString("$surahNumber:$ayahNumber")
                if (verse != null && translated.isNotBlank()) {
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(15), dp(13), dp(15), dp(14))
                        background = rounded(Color.WHITE, 16, Color.rgb(222,232,241))
                    }
                    card.addView(label(surahName(surahNumber) + " • آیه " + persianDigits(ayahNumber.toString()), 11f, Color.rgb(15,126,150), true).apply {
                        gravity = Gravity.RIGHT
                    }, match())
                    card.addView(label(verse.optString("text"), 17f, navy, true).apply {
                        gravity = Gravity.RIGHT
                        textDirection = View.TEXT_DIRECTION_RTL
                        typeface = quranArabicTypeface
                        setLineSpacing(dp(5).toFloat(), 1.12f)
                        setPadding(0, dp(10), 0, dp(9))
                    }, match())
                    card.addView(label(translated, 14f, ink).apply {
                        gravity = Gravity.RIGHT
                        textDirection = View.TEXT_DIRECTION_RTL
                        setLineSpacing(dp(5).toFloat(), 1.12f)
                    }, match())
                    content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
                }
            }
        }
        content.addView(label(
            "منبع: متن قرآن عثمانی و ترجمهٔ فارسی مرکز ترجمهٔ رواد، منتشرشده در QuranEnc، نسخهٔ ۱.۱.۳. ترجمهٔ آیات بدون بازنویسی نمایش داده می‌شود.",
            11f, muted
        ).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(12), dp(14), dp(12), dp(14))
            setLineSpacing(dp(3).toFloat(), 1.05f)
            background = rounded(Color.rgb(239,247,252), 14, Color.rgb(211,228,240))
        }, match())
        setContentView(root)
    }

    private fun hasValidatedInternetConnection(): Boolean {
        val connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            ?: return false
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun showQuranLessonSource(lesson: String, lessonNumber: Int, showInternetNotice: Boolean = true) {
        currentSubPage = "quran_lesson"
        showingQuickAccessPage = true
        val lessons = listOf(
            "آشنایی با حروف", "آشنایی با صداها؛ فتحه و الف مدی",
            "آشنایی با صداها؛ کسره و یاء مدی", "آشنایی با صداها؛ ضمه و واو مدی",
            "علامت سکون", "علامت تشدید", "علامت مد", "علامت تنوین",
            "حروف ناخوانا؛ بخش اول", "حروف ناخوانا؛ بخش دوم",
            "حروف ناخوانا؛ بخش سوم", "حروف ناخوانا؛ بخش چهارم",
            "حروف ناخوانا؛ بخش پنجم", "حروف ناخوانا؛ بخش ششم",
            "اشباع", "نحوه خواندن تنوین در کنار همزه وصل",
            "نحوه خواندن از ابتدای همزه وصل", "نحوه وقف بر کلمات",
            "علائم وقف؛ جلسه پایانی"
        )
        val prefs = getSharedPreferences("quran_reading_course", MODE_PRIVATE)
        prefs.edit().putInt("last_lesson", lessonNumber).apply()
        val pageBackground = if (isDarkTheme) Color.rgb(20, 27, 38) else Color.rgb(246, 248, 251)
        val cardBackground = if (isDarkTheme) Color.rgb(31, 41, 56) else Color.WHITE
        val primaryText = if (isDarkTheme) Color.rgb(235, 240, 248) else navy
        val secondaryText = if (isDarkTheme) Color.rgb(174, 188, 207) else muted
        val accent = if (isDarkTheme) Color.rgb(222, 183, 105) else Color.rgb(176, 128, 45)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(pageBackground)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(cardBackground)
        }
        header.addView(standardBackButton { showQuranPage() }, LinearLayout.LayoutParams(dp(46), dp(44)))
        header.addView(label("آموزش روخوانی و روان‌خوانی", 16f, primaryText, true).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        header.addView(View(this), LinearLayout.LayoutParams(dp(46), dp(44)))
        root.addView(header, LinearLayout.LayoutParams(-1, -2))

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(12), dp(14), dp(20))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val lessonTitle = label("جلسهٔ " + persianDigits(lessonNumber.toString()) + "  |  " + lesson,
            15f, primaryText, true).apply {
            gravity = Gravity.RIGHT
            setLineSpacing(dp(3).toFloat(), 1.05f)
        }
        content.addView(lessonTitle, match().apply { bottomMargin = dp(10) })

        val playerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.BLACK)
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), if (isDarkTheme) Color.rgb(68, 80, 98) else Color.rgb(210, 218, 228))
            }
            clipToOutline = true
            elevation = dp(3).toFloat()
        }
        val playerLabel = label("پخش اختصاصی درس", 11f, Color.WHITE, true).apply {
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.rgb(16, 38, 69))
            }
        }
        playerCard.addView(playerLabel, match())
        val webView = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadsImagesAutomatically = true
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            webChromeClient = android.webkit.WebChromeClient()
        }
        val aparatVideoUrls = listOf(
            "https://www.aparat.com/video/video/embed/videohash/bJnw5/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/j8Xay/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/OGWd0/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/hMd5m/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/nG7bk/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/nT4Zv/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/wTIox/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/P9t0I/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/1csHL/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/AqbN6/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/FP6gn/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/DuXWR/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/slZu4/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/do23i/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/il6w2/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/WK8z7/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/UdRQG/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/FEheW/vt/frame",
            "https://www.aparat.com/video/video/embed/videohash/ie4GD/vt/frame"
        )
        webView.loadUrl(aparatVideoUrls[lessonNumber.coerceIn(1, aparatVideoUrls.size) - 1])
        playerCard.addView(webView, LinearLayout.LayoutParams(-1, dp(218)))
        content.addView(playerCard, match().apply { bottomMargin = dp(12) })

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        fun navButton(caption: String, enabled: Boolean, action: () -> Unit): TextView =
            label(caption, 12f, if (enabled) primaryText else secondaryText, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(12), dp(8), dp(12))
                background = GradientDrawable().apply {
                    setColor(if (isDarkTheme) Color.rgb(39, 51, 68) else Color.WHITE)
                    cornerRadius = dp(12).toFloat()
                    setStroke(dp(1), if (isDarkTheme) Color.rgb(62, 76, 96) else Color.rgb(221, 229, 238))
                }
                isEnabled = enabled
                alpha = if (enabled) 1f else 0.45f
                setOnClickListener { if (enabled) action() }
            }
        nav.addView(navButton("→ جلسهٔ قبل", lessonNumber > 1) {
            showQuranLessonSource(lessons[lessonNumber - 2], lessonNumber - 1, false)
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(4) })
        nav.addView(navButton("جلسهٔ بعد ←", lessonNumber < lessons.size) {
            showQuranLessonSource(lessons[lessonNumber], lessonNumber + 1, false)
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(4) })
        content.addView(nav, match().apply { bottomMargin = dp(12) })

        val progressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(cardBackground); cornerRadius = dp(14).toFloat()
                setStroke(dp(1), if (isDarkTheme) Color.rgb(62, 76, 96) else Color.rgb(224, 232, 240))
            }
        }
        val doneKey = "done_$lessonNumber"
        val done = prefs.getBoolean(doneKey, false)
        val progressText = label(if (done) "✓ این جلسه را کامل کرده‌ام" else "این جلسه هنوز تکمیل نشده است",
            12f, if (done) Color.rgb(35, 145, 105) else primaryText, true).apply {
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
        }
        val markButton = label(if (done) "تکمیل شد" else "علامت‌گذاری", 11f, accent, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(9), dp(10), dp(9))
            background = GradientDrawable().apply {
                setColor(if (isDarkTheme) Color.rgb(56, 49, 35) else Color.rgb(255, 248, 232))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), accent)
            }
            setOnClickListener {
                val next = !prefs.getBoolean(doneKey, false)
                prefs.edit().putBoolean(doneKey, next).apply()
                progressText.text = if (next) "✓ این جلسه را کامل کرده‌ام" else "این جلسه هنوز تکمیل نشده است"
                progressText.setTextColor(if (next) Color.rgb(35, 145, 105) else primaryText)
                text = if (next) "تکمیل شد" else "علامت‌گذاری"
            }
        }
        progressRow.addView(progressText, LinearLayout.LayoutParams(0, -2, 1f))
        progressRow.addView(markButton, LinearLayout.LayoutParams(-2, -2))
        content.addView(progressRow, match().apply { bottomMargin = dp(12) })

        val sectionTitle = label("فهرست جلسات دوره", 14f, primaryText, true).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(2), dp(4), dp(2), dp(8))
        }
        content.addView(sectionTitle, match())
        val lessonList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(cardBackground); cornerRadius = dp(14).toFloat()
                setStroke(dp(1), if (isDarkTheme) Color.rgb(62, 76, 96) else Color.rgb(224, 232, 240))
            }
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        lessons.forEachIndexed { index, title ->
            val number = index + 1
            val selected = number == lessonNumber
            val completed = prefs.getBoolean("done_$number", false)
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(9), dp(9), dp(9), dp(9))
                background = if (selected) GradientDrawable().apply {
                    setColor(if (isDarkTheme) Color.rgb(45, 59, 78) else Color.rgb(235, 243, 252))
                    cornerRadius = dp(10).toFloat()
                } else ColorDrawable(Color.TRANSPARENT)
                isClickable = true
                isFocusable = true
                setOnClickListener { showQuranLessonSource(title, number, false) }
            }
            item.addView(label(persianDigits(number.toString()), 11f, if (selected) accent else secondaryText, true).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (selected) Color.argb(28, 190, 143, 57) else if (isDarkTheme) Color.rgb(43, 55, 72) else Color.rgb(241, 244, 248))
                }
            }, LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(14) })
            item.addView(label(title, 14f, primaryText, selected).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT },
                LinearLayout.LayoutParams(0, -2, 1f))
            item.addView(label(if (completed) "✓" else if (selected) "●" else "", 14f,
                if (completed) Color.rgb(35, 145, 105) else accent, true).apply { gravity = Gravity.CENTER },
                LinearLayout.LayoutParams(dp(24), dp(30)))
            lessonList.addView(item, LinearLayout.LayoutParams(-1, -2).apply {
                if (index < lessons.lastIndex) bottomMargin = dp(2)
            })
        }
        content.addView(lessonList, match().apply { bottomMargin = dp(12) })

        val notesTitle = label("یادداشت‌های این جلسه", 14f, primaryText, true).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(2), dp(3), dp(2), dp(8))
        }
        content.addView(notesTitle, match())
        val notes = EditText(this).apply {
            setText(prefs.getString("notes_$lessonNumber", "") ?: "")
            hint = "نکته‌ها و تمرین‌های این جلسه را اینجا بنویسید…"
            textSize = 12f
            typeface = bodyTypeface
            setTextColor(primaryText)
            setHintTextColor(secondaryText)
            gravity = Gravity.TOP or Gravity.RIGHT
            minLines = 3
            maxLines = 7
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = GradientDrawable().apply {
                setColor(cardBackground); cornerRadius = dp(12).toFloat()
                setStroke(dp(1), if (isDarkTheme) Color.rgb(62, 76, 96) else Color.rgb(224, 232, 240))
            }
        }
        content.addView(notes, match().apply { bottomMargin = dp(8) })
        val saveNotes = label("ذخیرهٔ یادداشت", 12f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(11), dp(14), dp(11))
            background = GradientDrawable().apply {
                setColor(if (isDarkTheme) Color.rgb(28, 87, 139) else Color.rgb(12, 72, 137))
                cornerRadius = dp(11).toFloat()
            }
            setOnClickListener {
                prefs.edit().putString("notes_$lessonNumber", notes.text.toString()).apply()
                Toast.makeText(this@MainActivity, "یادداشت جلسه ذخیره شد.", Toast.LENGTH_SHORT).show()
            }
        }
        content.addView(saveNotes, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        setContentView(root)

        if (showInternetNotice && !hasValidatedInternetConnection()) {
            val noticeContent = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(22), dp(22), dp(22), dp(8))
                background = rounded(cardBackground, 22, if (isDarkTheme) Color.rgb(67, 83, 105) else Color.rgb(221, 231, 241))
            }
            val noticeIcon = TextView(this).apply {
                text = "i"
                textSize = 23f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isDarkTheme) Color.rgb(48, 111, 165) else Color.rgb(18, 91, 157))
                }
            }
            noticeContent.addView(noticeIcon, LinearLayout.LayoutParams(dp(48), dp(48)).apply { bottomMargin = dp(12) })
            noticeContent.addView(label("نکتهٔ مهم دربارهٔ اتصال اینترنت", 16f, primaryText, true).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(0, 0, 0, dp(10))
            }, match())
            noticeContent.addView(label(
                "برای مشاهده و پخش درس‌های آموزش روخوانی و روان‌خوانی، اتصال گوشی به اینترنت ضروری است. لطفاً پیش از ادامه، از فعال بودن اینترنت و دسترسی مناسب آن مطمئن شوید.",
                14f, secondaryText
            ).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setLineSpacing(dp(5).toFloat(), 1.08f)
            }, match())
            val noticeConfirm = label("متوجه شدم", 14f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                minHeight = dp(46)
                setPadding(dp(18), dp(10), dp(18), dp(10))
                background = GradientDrawable().apply {
                    setColor(if (isDarkTheme) Color.rgb(35, 91, 143) else Color.rgb(18, 91, 157))
                    cornerRadius = dp(14).toFloat()
                }
            }
            noticeContent.addView(noticeConfirm, LinearLayout.LayoutParams(-1, dp(46)).apply {
                topMargin = dp(16)
            })
            noticeContent.setPadding(dp(22), dp(22), dp(22), dp(22))
            val noticeDialog = android.app.AlertDialog.Builder(this)
                .setView(noticeContent)
                .create()
            noticeConfirm.setOnClickListener { noticeDialog.dismiss() }
            noticeDialog.setOnShowListener {
                noticeDialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            }
            noticeDialog.show()
        }
    }

    private fun showQuranPage() {
        currentSubPage = "quran"
        showingQuickAccessPage = true
        recordUsage("quran")
        // Match the Quran reader status bar to the announcements header.
        val quranHeaderNavy = Color.rgb(7, 39, 88)
        window.statusBarColor = quranHeaderNavy
        window.navigationBarColor = Color.WHITE
        if (Build.VERSION.SDK_INT >= 29) window.isStatusBarContrastEnforced = false
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val surahNames = (1..114).map { surahName(it) }.toTypedArray()
        var surah = 1
        var ayah = 0
        var ayat = org.json.JSONArray()
        val cache = getSharedPreferences("quran_surah_cache", MODE_PRIVATE)
        // Page shell: a fixed full-width header above an independently padded body.
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, 0)
            setBackgroundColor(Color.WHITE)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(18), dp(0), dp(18), dp(12))
            background = GradientDrawable().apply {
                setColor(quranHeaderNavy)
                setCornerRadii(floatArrayOf(
                    0f, 0f, 0f, 0f,
                    dp(18).toFloat(), dp(18).toFloat(),
                    dp(18).toFloat(), dp(18).toFloat()
                ))
            }
        }
        val back = label("‹", 27f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.argb(35, 255, 255, 255), 15, Color.argb(90, 255, 255, 255))
            minWidth = dp(46); minHeight = dp(44)
            isClickable = true; isFocusable = true
            contentDescription = tr("بازگشت", "Back", "رجوع")
            setOnClickListener { currentSubPage = ""; showingQuickAccessPage = false; showHome() }
        }
        top.addView(back, LinearLayout.LayoutParams(dp(46), dp(46)))
        val quranHeading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        quranHeading.addView(label(
            tr("قرآن کریم", "The Holy Quran", "القرآن الكريم"),
            18f, Color.WHITE, true
        ).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            includeFontPadding = true
            setPadding(0, dp(4), 0, dp(4))
        }, match())
        quranHeading.addView(label(
            tr("«تلاوت و تدبر در آیات الهی»", "«Recitation and reflection on the divine verses»", "«تلاوة وتدبر آيات الله»"),
            10f, Color.rgb(232, 243, 255)
        ).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(0, dp(4), 0, 0)
        }, match())
        top.addView(quranHeading, LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(8); marginEnd = dp(8)
        })
        val menuButton = label("☰", 22f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.argb(35, 255, 255, 255), 15, Color.argb(90, 255, 255, 255))
            elevation = 0f
            setTextColor(Color.WHITE)
            isClickable = true; isFocusable = true
            contentDescription = tr("فهرست و ابزارهای قرآن", "Quran navigation and tools", "فهرس وأدوات القرآن")
        }
        top.addView(menuButton, LinearLayout.LayoutParams(dp(46), dp(46)))
        // Header is fixed at the top; Quran scrolling is confined to the body below.
        // Header touches both screen edges; its lower rounded corners remain visible.
        applySgKaraText(top)
        root.addView(top, LinearLayout.LayoutParams(-1, -2))
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(7), dp(12), dp(12))
            setBackgroundColor(Color.WHITE)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        fun selector(caption: String) = label(caption, 12f, Color.rgb(15, 73, 137), true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(9), dp(5), dp(9))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.WHITE, Color.rgb(232, 242, 255))).apply {
                cornerRadius = dp(7).toFloat()
            }
            elevation = 0f
            isClickable = true
            isFocusable = true
        }
        val quranPrefs = getSharedPreferences("quran_reading_progress", MODE_PRIVATE)
        val todayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val dailyPages = quranPrefs.getStringSet("daily_" + todayKey, emptySet())?.toMutableSet() ?: mutableSetOf()
        val memorizedPages = quranPrefs.getStringSet("memorized_pages", emptySet())?.toMutableSet() ?: mutableSetOf()
        if (!quranPrefs.getBoolean("reader_font_reset_v0271", false)) {
            quranPrefs.edit().putFloat("arabic_font_size", 19.5f).putBoolean("reader_font_reset_v0271", true).apply()
        }
        var quranFontSize = quranPrefs.getFloat("arabic_font_size", 19.5f).coerceIn(14f, 34f)
        var currentPage = quranPrefs.getInt("last_page", 1).coerceIn(1, 604)
        val surahPicker = selector("☷  " + tr("سوره ۱", "Surah 1", "سورة ١") + "   ↕")
        val pagePicker = selector("▤  " + tr("صفحه ۱", "Page 1", "صفحة ١") + "   ↕")
        val juzPicker = selector("◈  " + tr("جزء ۱", "Juz 1", "جزء ١") + "   ↕")
        val selectors = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        selectors.addView(surahPicker, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(4) })
        selectors.addView(pagePicker, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginStart = dp(2); marginEnd = dp(2) })
        selectors.addView(juzPicker, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginStart = dp(4) })
        body.addView(selectors, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(3); bottomMargin = 0 })
        body.addView(View(this).apply { setBackgroundColor(Color.rgb(174, 202, 235)) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { bottomMargin = dp(5) })

        lateinit var arabic: TextView
        var jumpToQuranPage: (Int) -> Unit = { }
        val progressCard = LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; setPadding(dp(15),dp(13),dp(15),dp(13))
            background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.WHITE,Color.rgb(235,244,255))).apply {
                cornerRadius=dp(19).toFloat(); setStroke(dp(1),Color.rgb(190,211,239))
            }; elevation=dp(2).toFloat()
        }
        val progressHeading=label(tr("مسیر تلاوت شما","YOUR QURAN JOURNEY","رحلتك مع القرآن"),10f,Color.rgb(28,92,164),true).apply { gravity=Gravity.RIGHT; letterSpacing=0.10f }
        val dailyProgressLabel=label("",11f,Color.rgb(5,43,102),true).apply { gravity=Gravity.RIGHT }
        val memorizationProgressLabel=label("",11f,Color.rgb(5,43,102),true).apply { gravity=Gravity.RIGHT }
        fun progressTrack(): ProgressBar = ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply {
            max=100; progress=0
            progressTintList=android.content.res.ColorStateList.valueOf(Color.rgb(17,108,190))
            progressBackgroundTintList=android.content.res.ColorStateList.valueOf(Color.rgb(218,231,247))
            minimumHeight=dp(5)
        }
        val dailyTrack=progressTrack(); val memorizationTrack=progressTrack()
        fun refreshQuranProgress() {
            val dailyPercent=(dailyPages.size*5).coerceAtMost(100)
            val memorizedPercent=memorizedPages.size*100/604
            dailyProgressLabel.text=tr("مطالعه امروز","TODAY'S READING","قراءة اليوم")+"   "+persianDigits(dailyPercent.toString()+"%  •  "+dailyPages.size+"/20 "+tr("صفحه","pages","صفحة"))
            memorizationProgressLabel.text=tr("حفظ قرآن","MEMORIZATION","حفظ القرآن")+"   "+persianDigits(memorizedPercent.toString()+"%  •  "+memorizedPages.size+"/604 "+tr("صفحه","pages","صفحة"))
            dailyTrack.progress=dailyPercent; memorizationTrack.progress=memorizedPercent
        }
        progressCard.addView(progressHeading,match())
        progressCard.addView(dailyProgressLabel,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(9) })
        progressCard.addView(dailyTrack,LinearLayout.LayoutParams(-1,dp(5)).apply { topMargin=dp(6) })
        progressCard.addView(memorizationProgressLabel,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(11) })
        progressCard.addView(memorizationTrack,LinearLayout.LayoutParams(-1,dp(5)).apply { topMargin=dp(6) })
        refreshQuranProgress()
        fun toolButton(c:String)=TextView(this).apply { text=c; textSize=12f; setTextColor(Color.rgb(5,64,130)); gravity=Gravity.CENTER; typeface=bodyTypeface; setPadding(dp(10),dp(10),dp(10),dp(10)); background=rounded(Color.rgb(232,242,255),14,Color.rgb(190,211,239)); isClickable=true; isFocusable=true }
        val searchWordsButton=toolButton("⌕ "+tr("جست‌وجو","Search","بحث"))
        val memorizeButton=toolButton(tr("☆ حفظ این صفحه","☆ Memorize page","☆ حفظ الصفحة"))
        fun refreshMemorizeButton() { val done=memorizedPages.contains(currentPage.toString()); memorizeButton.text=if(done) tr("✓ در فهرست حفظ","✓ In memorization list","✓ ضمن قائمة الحفظ") else tr("☆ حفظ این صفحه","☆ Memorize page","☆ حفظ الصفحة") }
        memorizeButton.setOnClickListener { val key=currentPage.toString(); if(!memorizedPages.add(key)) memorizedPages.remove(key); quranPrefs.edit().putStringSet("memorized_pages",memorizedPages.toSet()).apply(); refreshQuranProgress(); refreshMemorizeButton() }
        searchWordsButton.setOnClickListener {
            val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(16),dp(16),dp(16),dp(12)); background=rounded(Color.rgb(249,251,255),20,Color.rgb(207,220,235)) }
            panel.addView(label(tr("جست‌وجوی واژه در قرآن","Search the Quran","البحث في القرآن"),17f,navy,true),match())
            val field=EditText(this).apply { hint=tr("واژه عربی یا فارسی","Arabic or Persian word","كلمة عربية أو فارسية"); textSize=14f; gravity=Gravity.CENTER_VERTICAL or Gravity.RIGHT; setSingleLine(true); setPadding(dp(12),dp(10),dp(12),dp(10)); background=rounded(Color.WHITE,12,Color.rgb(215,225,237)) }
            panel.addView(field,LinearLayout.LayoutParams(-1,dp(48)).apply { topMargin=dp(10) })
            val dialog=AlertDialog.Builder(this).setView(panel).setNegativeButton(tr("بستن","Close","إغلاق"),null).create()
            val go=toolButton(tr("جست‌وجو","Search","بحث")); panel.addView(go,LinearLayout.LayoutParams(-1,dp(44)).apply { topMargin=dp(9) })
            go.setOnClickListener {
                val query=field.text.toString().trim()
                if(query.isNotEmpty()) {
                    fun norm(v:String):String { return v.replace(Regex("[\\u064B-\\u065F\\u0670]"),"").replace('ي','ی').replace('ك','ک').replace('أ','ا').replace('إ','ا').replace('آ','ا').lowercase() }
                    val needle=norm(query); val translations=offlineTranslationMap(); val found=ArrayList<org.json.JSONObject>(); val all=offlineAyahs()
                    for(i in 0 until all.length()) { val item=all.optJSONObject(i) ?: continue; val sn=item.optJSONObject("surah")?.optInt("number") ?: 0; val an=item.optInt("numberInSurah"); if(norm(item.optString("text")).contains(needle)||norm(translations.optString(sn.toString()+":"+an)).contains(needle)) found.add(item); if(found.size>=80) break }
                    if(found.isEmpty()) toast(tr("نتیجه‌ای پیدا نشد.","No results found.","لم يتم العثور على نتائج."))
                    else { val rows=found.map { item -> val sn=(item.optJSONObject("surah")?.optInt("number") ?: 1).coerceIn(1,114); persianDigits(surahNames[sn-1]+" • "+tr("آیه","Ayah","آية")+" "+item.optInt("numberInSurah")+" • "+tr("صفحه","Page","صفحة")+" "+item.optInt("page")) }.toTypedArray(); AlertDialog.Builder(this).setTitle(tr("نتایج جست‌وجو","Search results","نتائج البحث")).setItems(rows) { _,which -> jumpToQuranPage(found[which].optInt("page",1)) }.setNegativeButton(tr("بستن","Close","إغلاق"),null).show() }
                }
                dialog.dismiss()
            }
            dialog.show(); dialog.window?.setBackgroundDrawableResource(android.R.color.transparent); dialog.window?.setLayout((resources.displayMetrics.widthPixels*0.90f).toInt(),-2)
        }
        val surahBanner = label("", 22f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            typeface = quranArabicTypeface
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(74, 139, 211), Color.rgb(31, 100, 177), Color.rgb(10, 58, 126))).apply {
                cornerRadius = dp(13).toFloat()
            }
            elevation = dp(1).toFloat()
        }
        body.addView(surahBanner, LinearLayout.LayoutParams(-1, dp(56)).apply { bottomMargin = dp(4) })
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val quranContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16),dp(8),dp(16),dp(22))
            background=ColorDrawable(Color.WHITE); elevation=0f
        }
        scroll.addView(quranContent)
        body.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val reference = label("", 12f, gold).apply { setPadding(0, dp(2), 0, dp(6)) }
        arabic = label(tr("در حال دریافت آیات سوره...", "Loading surah verses...", "جارٍ تحميل آيات السورة..."), 25f, navy).apply {
            gravity = Gravity.RIGHT
            textDirection = View.TEXT_DIRECTION_RTL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setLineSpacing(dp(8).toFloat(), 1.16f)
            setPadding(dp(5), dp(10), dp(5), dp(12))
            includeFontPadding = false
            if (Build.VERSION.SDK_INT >= 26) {
                justificationMode = android.text.Layout.JUSTIFICATION_MODE_INTER_WORD
                breakStrategy = android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY
            }
            typeface = quranArabicTypeface
            textSize = quranFontSize
        }
        val translation = label("", 14.5f, ink).apply {
            gravity = if (language == "en") Gravity.LEFT else Gravity.RIGHT
            textDirection = if (language == "en") View.TEXT_DIRECTION_LTR else View.TEXT_DIRECTION_RTL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setLineSpacing(dp(6).toFloat(), 1.12f)
            setPadding(dp(9), dp(12), dp(9), dp(12))
            includeFontPadding = false
            if (Build.VERSION.SDK_INT >= 26 && language != "en") {
                justificationMode = android.text.Layout.JUSTIFICATION_MODE_INTER_WORD
                breakStrategy = android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY
            }
            typeface = bodyTypeface
        }
        var quranFontBold = quranPrefs.getBoolean("arabic_font_bold", false)
        var quranFontFamily = quranPrefs.getString("arabic_font_family", "amiri") ?: "amiri"
        fun applyReaderTypography() {
            val face = if (quranFontFamily == "serif") Typeface.SERIF else quranArabicTypeface
            arabic.typeface = Typeface.create(face, if (quranFontBold) Typeface.BOLD else Typeface.NORMAL)
            arabic.textSize = quranFontSize
            translation.typeface = Typeface.create(bodyTypeface, if (quranFontBold) Typeface.BOLD else Typeface.NORMAL)
            translation.textSize = (quranFontSize * 0.76f).coerceIn(13f, 25f)
        }
        applyReaderTypography()
        val verseCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8),dp(12),dp(8),dp(16))
            background=rounded(designPalette.surfaceElevated, ZadAlmaadDesignSystem.Radius.large, designPalette.divider)
            elevation=0f
        }
        verseCard.addView(reference, match())
        verseCard.addView(arabic, match())
        verseCard.addView(View(this).apply { background = rounded(Color.rgb(229, 236, 243), 1) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(6); bottomMargin = dp(6) })
        verseCard.addView(translation, match())
        quranContent.addView(verseCard, match())
        quranContent.addView(label("Source: QuranEnc.com", 10f, muted).apply {
            text = when (language) { "en" -> "Translation source: QuranEnc.com"; "ar" -> "المصدر: QuranEnc.com"; else -> "منبع ترجمه: QuranEnc.com" }
            setPadding(0, dp(12), 0, 0)
        }, match())
        val pageFooter = label("", 12f, Color.rgb(105, 119, 124), true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(5), dp(4), dp(5))
            background = ColorDrawable(Color.TRANSPARENT)
            elevation = 0f
        }
        quranContent.addView(pageFooter, LinearLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.CENTER
            topMargin = dp(8)
        })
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
        val previous = navButton("‹  " + tr("صفحهٔ قبل", "Previous page", "الصفحة السابقة"))
        val next = navButton(tr("صفحهٔ بعد", "Next page", "الصفحة التالية") + "  ›")
        navigation.addView(previous, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(5) })
        navigation.addView(next, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(5) })
        body.addView(navigation, match())
        lateinit var render: () -> Unit
        var pageAyahs = org.json.JSONArray()
        var pageRequestId = 0
        val pageTranslationMap = HashMap<String, String>()
        fun renderPage() {
            if (pageAyahs.length() == 0) return
            val arabicPage = android.text.SpannableStringBuilder()
            val translationPage = StringBuilder()
            var firstSurah = 0
            var firstAyah = 0
            var lastSurah = 0
            var lastAyah = 0
            for (i in 0 until pageAyahs.length()) {
                val item = pageAyahs.getJSONObject(i)
                val surahObject = item.optJSONObject("surah")
                val surahNumber = surahObject?.optInt("number", 0) ?: 0
                val ayahNumber = item.optInt("numberInSurah", 0)
                if (i == 0) { firstSurah = surahNumber; firstAyah = ayahNumber }
                lastSurah = surahNumber
                lastAyah = ayahNumber

                // At each surah's first ayah, place basmala on a separate first line except At-Tawbah.
                // Al-Fatiha's first ayah is already the basmala and must not be duplicated.
                if (ayahNumber == 1 && surahNumber != 1 && surahNumber != 9) {
                    if (arabicPage.isNotEmpty()) arabicPage.append("\n")
                    val basmalaStart = arabicPage.length
                    arabicPage.append("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ")
                    val basmalaEnd = arabicPage.length
                    arabicPage.setSpan(android.text.style.RelativeSizeSpan(0.92f),
                        basmalaStart, basmalaEnd, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    arabicPage.setSpan(android.text.style.AlignmentSpan.Standard(android.text.Layout.Alignment.ALIGN_CENTER),
                        basmalaStart, basmalaEnd, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    arabicPage.append("\n")
                } else if (i > 0 && arabicPage.isNotEmpty()) {
                    arabicPage.append(" ")
                }

                val verseText = item.optString("text")
                arabicPage.append(
                    if (ayahNumber == 1 && surahNumber != 1 && surahNumber != 9)
                        removeLeadingBasmala(verseText)
                    else verseText
                )
                val markerStart = arabicPage.length
                arabicPage.append(" ۝").append(persianDigits(ayahNumber.toString())).append(" ")
                val markerEnd = arabicPage.length
                arabicPage.setSpan(android.text.style.ForegroundColorSpan(Color.rgb(177, 133, 48)),
                    markerStart, markerEnd, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                arabicPage.setSpan(android.text.style.RelativeSizeSpan(0.78f),
                    markerStart, markerEnd, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                val key = "$surahNumber:$ayahNumber"
                val translated = pageTranslationMap[key].orEmpty()
                if (language != "ar" && translated.isNotBlank()) {
                    if (translationPage.isNotEmpty()) translationPage.append("\n")
                    translationPage.append(persianDigits(ayahNumber.toString())).append(" ـ ").append(translated)
                }
            }
            arabic.text = arabicPage
            translation.text = translationPage.toString()
            translation.visibility = if (translation.text.isBlank()) View.GONE else View.VISIBLE
            reference.text = if (firstSurah == lastSurah)
                persianDigits(surahNames[firstSurah - 1] + "  •  " + tr("آیات", "Ayahs", "آيات") + " " + firstAyah + "–" + lastAyah)
            else
                persianDigits(surahNames[firstSurah - 1] + " " + firstAyah + "  تا  " + surahNames[lastSurah - 1] + " " + lastAyah)
            pageFooter.text = tr("صفحهٔ ", "Page ", "صفحة ") + persianDigits(currentPage.toString())
            previous.isEnabled = currentPage > 1
            next.isEnabled = currentPage < 604
            previous.alpha = if (previous.isEnabled) 1f else 0.4f
            next.alpha = if (next.isEnabled) 1f else 0.4f
            scroll.post { scroll.scrollTo(0, 0) }
        }
        fun loadMushafPage(number: Int) {
            if (number !in 1..604) return
            currentPage = number
            quranPrefs.edit().putInt("last_page",number).apply()
            dailyPages.add(number.toString())
            quranPrefs.edit().putStringSet("daily_" + todayKey,dailyPages.toSet()).apply()
            refreshQuranProgress()
            refreshMemorizeButton()
            pagePicker.text = "▤  " + tr("صفحه ", "Page ", "صفحة ") + persianDigits(number.toString()) + "   ↕"
            try {
                val all = offlineAyahs()
                val verses = org.json.JSONArray()
                val translations = HashMap<String, String>()
                val translationMap = offlineTranslationMap()
                for (i in 0 until all.length()) {
                    val item = all.getJSONObject(i)
                    if (item.optInt("page") == number) {
                        verses.put(item)
                        val surahNo = item.optJSONObject("surah")?.optInt("number") ?: 0
                        val ayahNo = item.optInt("numberInSurah")
                        val translated = translationMap.optString("$surahNo:$ayahNo")
                        if (translated.isNotBlank()) translations["$surahNo:$ayahNo"] = translated
                    }
                }
                if (verses.length() == 0) throw Exception("Offline page not found")
                pageAyahs = verses
                pageTranslationMap.clear()
                pageTranslationMap.putAll(translations)
                val first = verses.getJSONObject(0)
                surah = (first.optJSONObject("surah")?.optInt("number") ?: 1).coerceIn(1,114)
                surahPicker.text = "☷  " + persianDigits(surahNames[surah - 1]) + "   ↕"
                surahBanner.text = surahNames[surah - 1]
                val firstJuz = first.optInt("juz", 1)
                if (firstJuz in 1..30) juzPicker.text = "◈  " + tr("جزء ", "Juz ", "جزء ") + persianDigits(firstJuz.toString())
                renderPage()
            } catch (_: Exception) {
                arabic.text = tr("دادهٔ آفلاین قرآن در دسترس نیست.", "Offline Quran data is unavailable.", "بيانات القرآن دون اتصال غير متاحة.")
                translation.text = ""
            }
        }
        jumpToQuranPage = { page -> loadMushafPage(page) }
        fun loadSurah(number: Int, startAtEnd: Boolean = false, startAtAyah: Int = -1) {
            surah = number.coerceIn(1, 114)
            val all = offlineAyahs()
            val matches = (0 until all.length()).mapNotNull { all.optJSONObject(it) }
                .filter { (it.optJSONObject("surah")?.optInt("number") ?: 0) == surah }
            if (matches.isEmpty()) { toast("اطلاعات سوره پیدا نشد."); return }
            val chosen = when {
                startAtAyah >= 0 -> matches.firstOrNull { it.optInt("numberInSurah") >= startAtAyah + 1 }
                startAtEnd -> matches.last()
                else -> matches.first()
            } ?: matches.first()
            loadMushafPage(chosen.optInt("page", 1))
        }
        fun locateByQuranIndex(kind: String, number: Int) {
            if (kind == "page") { loadMushafPage(number); return }
            val valid = when (kind) { "juz" -> number in 1..30; else -> number in 1..60 }
            if (!valid) { toast(when (kind) { "juz" -> "شماره جزء باید بین ۱ تا ۳۰ باشد"; else -> "شماره حزب باید بین ۱ تا ۶۰ باشد" }); return }
            val all = offlineAyahs()
            var target: JSONObject? = null
            for (i in 0 until all.length()) {
                val item = all.optJSONObject(i) ?: continue
                if ((kind == "juz" && item.optInt("juz") == number) ||
                    (kind == "hizb" && item.optInt("hizbQuarter") == ((number - 1) * 4 + 1))) { target = item; break }
            }
            if (target == null) { toast("محل مورد نظر پیدا نشد."); return }
            loadMushafPage(target.optInt("page", 1))
        }
        previous.setOnClickListener {
            if (currentPage > 1) locateByQuranIndex("page", currentPage - 1)
            else toast(tr("ابتدای قرآن هستید.", "You are at the beginning of the Quran.", "أنت في بداية القرآن."))
        }
        next.setOnClickListener {
            if (currentPage < 604) locateByQuranIndex("page", currentPage + 1)
            else toast(tr("به پایان قرآن رسیده‌اید.", "You have reached the end of the Quran.", "لقد وصلت إلى نهاية القرآن."))
        }
        fun showSurahPicker() {
            val panel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(16), dp(16), dp(13))
                background = rounded(Color.rgb(245, 249, 255), 22, Color.rgb(190, 211, 239))
            }
            val hero = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(13), dp(14), dp(13))
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.rgb(17, 91, 166), Color.rgb(5, 43, 102))).apply {
                    cornerRadius = dp(14).toFloat()
                }
            }
            hero.addView(label(tr("فهرست سوره‌های قرآن", "Quran surah index", "فهرس سور القرآن"), 17f, white, true), match())
            hero.addView(label(tr("سوره مورد نظر را جست‌وجو یا انتخاب کنید", "Search or select a surah", "ابحث عن السورة المطلوبة أو اخترها"), 10f, Color.rgb(225, 239, 255)), match())
            panel.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
            val search = EditText(this).apply {
                hint = tr("جست‌وجوی نام یا شماره سوره", "Search by surah name or number", "ابحث باسم السورة أو رقمها")
                textSize = 14f
                isSingleLine = true
                gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
                setPadding(dp(14), dp(10), dp(14), dp(10))
                background = rounded(Color.WHITE, 13, Color.rgb(190, 211, 239))
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            panel.addView(search, LinearLayout.LayoutParams(-1, dp(48)).apply { bottomMargin = dp(10) })
            val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val scroll = ScrollView(this).apply {
                addView(list)
                isFillViewport = false
            }
            panel.addView(scroll, LinearLayout.LayoutParams(-1, dp(390)))
            val dialog = AlertDialog.Builder(this).setView(panel).create()
            fun populateSurahs(query: String) {
                list.removeAllViews()
                val normalized = westernDigits(query.trim()).lowercase()
                surahNames.forEachIndexed { index, name ->
                    val number = index + 1
                    if (normalized.isEmpty() || name.lowercase().contains(normalized) || number.toString().contains(normalized)) {
                        val row = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            layoutDirection = View.LAYOUT_DIRECTION_RTL
                            setPadding(dp(12), dp(8), dp(12), dp(8))
                            background = rounded(if (number == surah) Color.rgb(232, 242, 255) else Color.WHITE, 12,
                                if (number == surah) Color.rgb(17, 91, 166) else Color.rgb(220, 232, 247))
                            isClickable = true
                            isFocusable = true
                            setOnClickListener { dialog.dismiss(); loadSurah(number) }
                        }
                        row.addView(label(persianDigits(number.toString()), 12f, blue, true).apply { gravity = Gravity.CENTER },
                            LinearLayout.LayoutParams(dp(34), dp(34)))
                        row.addView(label(name, 14f, navy, true).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT },
                            LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
                        row.addView(label(if (number == surah) "✓" else "›", 18f, if (number == surah) blue else muted, true))
                        list.addView(row, LinearLayout.LayoutParams(-1, dp(48)).apply { bottomMargin = dp(5) })
                    }
                }
            }
            populateSurahs("")
            search.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { populateSurahs(s?.toString() ?: "") }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
            dialog.show()
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.90f).toInt(), -2)
        }

        fun promptQuranNumber(kind: String) {
            val title = when (kind) {
                "ayah" -> tr("رفتن به آیه (شماره سوره:آیه)", "Go to ayah (surah:ayah)", "الانتقال إلى الآية")
                "page" -> tr("رفتن به صفحه", "Go to page", "الانتقال إلى الصفحة")
                "juz" -> tr("رفتن به جزء", "Go to juz", "الانتقال إلى الجزء")
                else -> tr("رفتن به حزب", "Go to hizb", "الانتقال إلى الحزب")
            }
            val panel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(18), dp(18), dp(18), dp(8))
                background = rounded(Color.rgb(249, 251, 255), 22, Color.rgb(207, 220, 235))
            }
            val hero = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(14), dp(14), dp(14))
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.rgb(5, 43, 102), Color.rgb(17, 108, 190), Color.rgb(8, 73, 147))).apply {
                    cornerRadius = dp(17).toFloat()
                    setStroke(dp(1), gold)
                }
            }
            hero.addView(label("۞", 24f, Color.rgb(255, 224, 153), true), match())
            hero.addView(label(title, 16f, white, true), match())
            val guidance = when (kind) {
                "ayah" -> tr("شماره سوره و آیه را با دونقطه وارد کنید", "Enter surah and ayah separated by a colon", "أدخل رقم السورة والآية مفصولين بنقطتين")
                "page" -> tr("شماره صفحه‌ای از ۱ تا ۶۰۴", "Page number from 1 to 604", "رقم الصفحة من ١ إلى ٦٠٤")
                "juz" -> tr("شماره جزء از ۱ تا ۳۰", "Juz number from 1 to 30", "رقم الجزء من ١ إلى ٣٠")
                else -> tr("شماره حزب از ۱ تا ۶۰", "Hizb number from 1 to 60", "رقم الحزب من ١ إلى ٦٠")
            }
            hero.addView(label(guidance, 10f, Color.rgb(225, 239, 255)), match())
            panel.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })
            val field = EditText(this).apply {
                hint = if (kind == "ayah") "مثلاً ۲:۲۵۵" else when (kind) { "page" -> "۱ تا ۶۰۴"; "juz" -> "۱ تا ۳۰"; else -> "۱ تا ۶۰" }
                inputType = if (kind == "ayah") android.text.InputType.TYPE_CLASS_TEXT else android.text.InputType.TYPE_CLASS_NUMBER
                textSize = 17f
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(13), dp(14), dp(13))
                background = rounded(Color.WHITE, 13, Color.rgb(215, 225, 237))
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                isSingleLine = true
            }
            panel.addView(field, LinearLayout.LayoutParams(-1, dp(52)))
            AlertDialog.Builder(this).setView(panel).setNegativeButton(tr("انصراف", "Cancel", "إلغاء"), null)
                .setPositiveButton(tr("رفتن به موقعیت", "Go to location", "انتقال إلى الموضع")) { _, _ ->
                    val value = westernDigits(field.text.toString().trim()).replace('：', ':')
                    if (kind == "ayah") {
                        val parts = value.split(":")
                        val sn = parts.getOrNull(0)?.toIntOrNull() ?: 0
                        val an = parts.getOrNull(1)?.toIntOrNull() ?: 0
                        if (sn in 1..114 && an > 0) loadSurah(sn, false, an - 1) else toast("قالب آیه را مانند ۲:۲۵۵ وارد کنید.")
                    } else locateByQuranIndex(kind, value.toIntOrNull() ?: 0)
                }.show().also { it.window?.setBackgroundDrawableResource(android.R.color.transparent) }
        }
        fun showIndexPicker(kind: String) {
            val isPage = kind == "page"
            val maximum = if (isPage) 604 else 30
            val title = if (isPage) tr("فهرست صفحات قرآن", "Quran page index", "فهرس صفحات القرآن")
                else tr("فهرست جزءهای قرآن", "Quran juz index", "فهرس أجزاء القرآن")
            val panel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(16), dp(16), dp(12))
                background = rounded(Color.rgb(249,251,255), 22, Color.rgb(207,220,235))
            }
            val hero = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(13), dp(12), dp(13))
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.rgb(5,43,102), Color.rgb(17,108,190))).apply {
                    cornerRadius = dp(17).toFloat(); setStroke(dp(1), gold)
                }
            }
            hero.addView(label(title, 16f, white, true), match())
            panel.addView(hero, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(11) })
            val search = EditText(this).apply {
                hint = tr("جست‌وجوی شماره", "Search number", "ابحث عن الرقم")
                textSize = 14f; isSingleLine = true; gravity = Gravity.CENTER
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
                setPadding(dp(12), dp(9), dp(12), dp(9))
                background = rounded(white, 12, Color.rgb(215,225,237))
            }
            panel.addView(search, LinearLayout.LayoutParams(-1, dp(44)).apply { bottomMargin = dp(9) })
            val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val scrollList = ScrollView(this).apply { addView(list) }
            panel.addView(scrollList, LinearLayout.LayoutParams(-1, dp(350)))
            val dialog = AlertDialog.Builder(this).setView(panel).create()
            fun populate(query: String) {
                list.removeAllViews()
                val normalized = westernDigits(query.trim())
                val numbers = (1..maximum).filter { normalized.isBlank() || it.toString().contains(normalized) }
                numbers.chunked(3).forEach { group ->
                    val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
                    group.forEach { number ->
                        val item = label(persianDigits(number.toString()), 14f, navy, true).apply {
                            background = rounded(if (number == if (isPage) currentPage else 0) Color.rgb(229,242,255) else white,
                                11, if (number == if (isPage) currentPage else 0) blue else Color.rgb(225,232,240))
                            isClickable = true; isFocusable = true
                            setOnClickListener { dialog.dismiss(); locateByQuranIndex(kind, number) }
                        }
                        row.addView(item, LinearLayout.LayoutParams(0, dp(43), 1f).apply {
                            marginStart = dp(3); marginEnd = dp(3); bottomMargin = dp(6)
                        })
                    }
                    repeat(3-group.size) { row.addView(View(this), LinearLayout.LayoutParams(0, dp(43), 1f)) }
                    list.addView(row, match())
                }
            }
            populate("")
            search.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { populate(s?.toString() ?: "") }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
            dialog.show()
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.90f).toInt(), -2)
        }
        surahPicker.setOnClickListener { showSurahPicker() }
        pagePicker.setOnClickListener { showIndexPicker("page") }
        juzPicker.setOnClickListener { showIndexPicker("juz") }
        val drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(18), dp(14), dp(14))
            minimumHeight = resources.displayMetrics.heightPixels
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(if (isDarkTheme) Color.rgb(24, 33, 47) else Color.WHITE)
                // The drawer opens from the left; round only its two exposed right corners.
                val corner = dp(28).toFloat()
                cornerRadii = floatArrayOf(0f, 0f, corner, corner, corner, corner, 0f, 0f)
            }
            // Clip the drawer surface to its rounded outline and avoid a second inner frame.
            clipToOutline = true
        }
        val drawerHeader = label(tr("راهنما و تنظیمات قرآن", "Quran guide & settings", "دليل وإعدادات القرآن"), 13f,
            if (isDarkTheme) Color.rgb(235, 240, 248) else navy, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(9), dp(8), dp(9))
            background = rounded(if (isDarkTheme) Color.rgb(38, 51, 69) else Color.rgb(242, 246, 250), 11,
                if (isDarkTheme) Color.rgb(62, 76, 96) else Color.rgb(224, 232, 240))
        }
        drawer.addView(drawerHeader, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(10) })
        lateinit var drawerPopup: PopupWindow
        fun drawerAction(caption: String, onClick: () -> Unit): TextView =
            label(caption, 12f, if (isDarkTheme) Color.rgb(226, 234, 245) else navy, true).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
                setPadding(dp(13), dp(10), dp(13), dp(10))
                background = rounded(if (isDarkTheme) Color.rgb(31, 42, 58) else Color.rgb(248, 250, 252), 11,
                    if (isDarkTheme) Color.rgb(62, 76, 96) else Color.rgb(224, 232, 240))
                isClickable = true; isFocusable = true
                setOnClickListener { drawerPopup.dismiss(); onClick() }
            }
        drawer.addView(drawerAction("▤  " + tr("آموزش روخوانی و روان‌خوانی", "Quran reading course", "دورة قراءة القرآن")) {
            val lessons = listOf(
                "آشنایی با حروف", "آشنایی با صداها؛ فتحه و الف مدی",
                "آشنایی با صداها؛ کسره و یاء مدی", "آشنایی با صداها؛ ضمه و واو مدی",
                "علامت سکون", "علامت تشدید", "علامت مد", "علامت تنوین",
                "حروف ناخوانا؛ بخش اول", "حروف ناخوانا؛ بخش دوم",
                "حروف ناخوانا؛ بخش سوم", "حروف ناخوانا؛ بخش چهارم",
                "حروف ناخوانا؛ بخش پنجم", "حروف ناخوانا؛ بخش ششم",
                "اشباع", "نحوه خواندن تنوین در کنار همزه وصل",
                "نحوه خواندن از ابتدای همزه وصل", "نحوه وقف بر کلمات",
                "علائم وقف؛ جلسه پایانی"
            )
            val lastLesson = getSharedPreferences("quran_reading_course", MODE_PRIVATE)
                .getInt("last_lesson", 1).coerceIn(1, lessons.size)
            showQuranLessonSource(lessons[lastLesson - 1], lastLesson)
        }, LinearLayout.LayoutParams(-1, dp(48)).apply { bottomMargin = dp(8) })
        val settingsItem = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(13), dp(8), dp(13), dp(8))
            background = rounded(if (isDarkTheme) Color.rgb(38, 51, 69) else Color.rgb(242, 246, 250), 11,
                if (isDarkTheme) Color.rgb(62, 76, 96) else Color.rgb(224, 232, 240))
            isClickable = true; isFocusable = true
        }
        val settingsTitle = label("⚙  " + tr("تنظیمات نمایش قرآن", "Quran display settings", "إعدادات عرض القرآن"), 12f,
            if (isDarkTheme) Color.rgb(226, 234, 245) else navy, true).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
        }
        val settingsChevron = label("⌄", 21f,
            if (isDarkTheme) Color.rgb(155, 190, 232) else Color.rgb(55, 105, 165), true).apply {
            gravity = Gravity.CENTER
            includeFontPadding = false
        }
        settingsItem.addView(settingsTitle, LinearLayout.LayoutParams(0, -1, 1f))
        settingsItem.addView(settingsChevron, LinearLayout.LayoutParams(dp(28), -1))
        drawer.addView(settingsItem, LinearLayout.LayoutParams(-1, dp(48)).apply { bottomMargin = dp(8) })
        val settingsSubmenu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(9), dp(9), dp(9), dp(9))
            background = rounded(if (isDarkTheme) Color.rgb(28, 38, 53) else Color.rgb(246, 248, 251), 12,
                if (isDarkTheme) Color.rgb(62, 76, 96) else Color.rgb(224, 232, 240))
            visibility = View.GONE
        }
        val sizeCaption = label("", 11f, if (isDarkTheme) Color.rgb(210, 221, 235) else navy, true).apply { gravity = Gravity.CENTER }
        fun refreshSizeCaption() { sizeCaption.text = tr("اندازه متن قرآن: ", "Quran text size: ", "حجم نص القرآن: ") + persianDigits(String.format(java.util.Locale.US, "%.1f", quranFontSize)) }
        refreshSizeCaption()
        settingsSubmenu.addView(sizeCaption, LinearLayout.LayoutParams(-1, dp(30)))
        val sizeControls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun sizeButton(symbol: String, change: () -> Unit) = label(symbol, 19f, if (isDarkTheme) Color.rgb(226, 234, 245) else navy, true).apply {
            gravity = Gravity.CENTER
            background = rounded(if (isDarkTheme) Color.rgb(38, 51, 69) else Color.WHITE, 9,
                if (isDarkTheme) Color.rgb(62, 76, 96) else Color.rgb(224, 232, 240))
            isClickable = true; isFocusable = true
            setOnClickListener { change() }
        }
        sizeControls.addView(sizeButton("−") {
            quranFontSize = (quranFontSize - 1f).coerceAtLeast(14f)
            quranPrefs.edit().putFloat("arabic_font_size", quranFontSize).apply()
            applyReaderTypography(); refreshSizeCaption()
        }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { marginEnd = dp(5) })
        sizeControls.addView(sizeButton("+") {
            quranFontSize = (quranFontSize + 1f).coerceAtMost(34f)
            quranPrefs.edit().putFloat("arabic_font_size", quranFontSize).apply()
            applyReaderTypography(); refreshSizeCaption()
        }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { marginStart = dp(5) })
        settingsSubmenu.addView(sizeControls, LinearLayout.LayoutParams(-1, dp(36)).apply { bottomMargin = dp(7) })
        lateinit var boldItem: TextView
        boldItem = drawerAction("", {
            quranFontBold = !quranFontBold
            quranPrefs.edit().putBoolean("arabic_font_bold", quranFontBold).apply()
            applyReaderTypography()
            boldItem.text = tr("متن ضخیم", "Bold text", "نص عريض") + if (quranFontBold) "   ✓" else "   ○"
        })
        boldItem.text = tr("متن ضخیم", "Bold text", "نص عريض") + if (quranFontBold) "   ✓" else "   ○"
        boldItem.background = rounded(if (isDarkTheme) Color.rgb(38, 51, 69) else Color.WHITE, 9,
            if (isDarkTheme) Color.rgb(62, 76, 96) else Color.rgb(224, 232, 240))
        boldItem.setOnClickListener {
            quranFontBold = !quranFontBold
            quranPrefs.edit().putBoolean("arabic_font_bold", quranFontBold).apply()
            applyReaderTypography()
            boldItem.text = tr("متن ضخیم", "Bold text", "نص عريض") + if (quranFontBold) "   ✓" else "   ○"
        }
        settingsSubmenu.addView(boldItem, LinearLayout.LayoutParams(-1, dp(38)).apply { bottomMargin = dp(6) })
        lateinit var fontItem: TextView
        fontItem = drawerAction("", {})
        fun updateFontLabel() {
            fontItem.text = tr("نوع قلم: ", "Font: ", "الخط: ") +
                if (quranFontFamily == "serif") tr("سریف", "Serif", "سيريف")
                else tr("امیری", "Amiri", "أميري")
        }
        updateFontLabel()
        fontItem.background = rounded(if (isDarkTheme) Color.rgb(38, 51, 69) else Color.WHITE, 9,
            if (isDarkTheme) Color.rgb(62, 76, 96) else Color.rgb(224, 232, 240))
        fontItem.setOnClickListener {
            val blue = Color.rgb(17, 91, 166)
            val paleBlue = Color.rgb(239, 246, 255)
            val borderBlue = Color.rgb(190, 211, 239)
            val previewText = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"
            lateinit var fontDialog: AlertDialog
            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(18), dp(18), dp(18), dp(14))
                background = rounded(Color.rgb(246, 249, 255), 22, borderBlue)
            }
            content.addView(label(
                tr("قلم دلخواه خود را انتخاب کنید", "Choose your preferred font", "اختر الخط الذي تفضله"),
                17f, Color.rgb(18, 54, 100), true
            ).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(0, 0, 0, dp(5))
            }, match())
            content.addView(label(
                tr("پیش‌نمایش متن قرآن با هر قلم", "Quran text preview in each font", "معاينة نص القرآن بكل خط"),
                11f, muted
            ).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(0, 0, 0, dp(15))
            }, match())

            fun addFontChoice(family: String, name: String, description: String) {
                val selected = quranFontFamily == family
                val choice = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    background = rounded(
                        if (selected) Color.rgb(226, 239, 255) else Color.WHITE,
                        16,
                        if (selected) blue else borderBlue
                    )
                    isClickable = true
                    isFocusable = true
                }
                val header = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                }
                header.addView(label(name, 14f, if (selected) blue else ink, true), LinearLayout.LayoutParams(0, -2, 1f))
                header.addView(label(
                    if (selected) tr("انتخاب‌شده ✓", "Selected ✓", "محدد ✓")
                    else tr("انتخاب", "Select", "اختيار"),
                    10f, if (selected) blue else Color.rgb(91, 116, 148), true
                ).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-2, -2))
                choice.addView(header, match())
                choice.addView(label(previewText, 23f, Color.rgb(22, 48, 83)).apply {
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    typeface = android.graphics.Typeface.create(
                        if (family == "amiri") quranArabicTypeface else android.graphics.Typeface.SERIF,
                        android.graphics.Typeface.NORMAL
                    )
                    setPadding(0, dp(12), 0, dp(5))
                    includeFontPadding = true
                }, match())
                choice.addView(label(description, 10f, muted).apply {
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                }, match())
                content.addView(choice, LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(10)
                })
                choice.setOnClickListener {
                    quranFontFamily = family
                    quranPrefs.edit().putString("arabic_font_family", quranFontFamily).apply()
                    applyReaderTypography()
                    updateFontLabel()
                    fontDialog.dismiss()
                }
            }
            addFontChoice(
                "amiri",
                tr("امیری (نسخ)", "Amiri (Naskh)", "أميري (نسخ)"),
                tr("سبک سنتی و مناسب متن قرآن", "Traditional style for Quran text", "أسلوب تقليدي مناسب لنص القرآن")
            )
            addFontChoice(
                "serif",
                tr("سریف ساده", "Classic Serif", "سيريف كلاسيكي"),
                tr("ظاهر ساده و خوانا", "Simple and readable appearance", "مظهر بسيط وسهل القراءة")
            )
            fontDialog = AlertDialog.Builder(this)
                .setView(content)
                .setNegativeButton(tr("بستن", "Close", "إغلاق"), null)
                .create()
            fontDialog.show()
            fontDialog.window?.apply {
                setBackgroundDrawableResource(android.R.color.transparent)
                setLayout(
                    (resources.displayMetrics.widthPixels - dp(36)).coerceAtMost(dp(420)),
                    -2
                )
            }
        }
        settingsSubmenu.addView(fontItem, LinearLayout.LayoutParams(-1, dp(38)))
        drawer.addView(settingsSubmenu, LinearLayout.LayoutParams(-1, -2))
        var drawerSwipeStartX = 0f
        var drawerSwipeStartY = 0f
        drawerPopup = PopupWindow(drawer, (resources.displayMetrics.widthPixels * 0.70f).toInt(), -1, true).apply {
            setBackgroundDrawable(android.graphics.drawable.GradientDrawable().apply {
                setColor(if (isDarkTheme) Color.rgb(24, 33, 47) else Color.WHITE)
                val corner = dp(28).toFloat()
                cornerRadii = floatArrayOf(0f, 0f, corner, corner, corner, corner, 0f, 0f)
            })
            isOutsideTouchable = true
            elevation = dp(10).toFloat()
            setTouchInterceptor { _, event ->
                when (event.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        drawerSwipeStartX = event.rawX
                        drawerSwipeStartY = event.rawY
                        false
                    }
                    android.view.MotionEvent.ACTION_UP -> {
                        val deltaX = event.rawX - drawerSwipeStartX
                        val deltaY = event.rawY - drawerSwipeStartY
                        if (deltaX < -dp(72) && kotlin.math.abs(deltaX) > kotlin.math.abs(deltaY) * 1.2f) {
                            dismiss()
                            true
                        } else false
                    }
                    else -> false
                }
            }
        }
        settingsItem.setOnClickListener {
            settingsSubmenu.visibility = if (settingsSubmenu.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            settingsChevron.animate()
                .rotation(if (settingsSubmenu.visibility == View.VISIBLE) 180f else 0f)
                .setDuration(180)
                .start()
            if (drawerPopup.isShowing) drawerPopup.update((resources.displayMetrics.widthPixels * 0.70f).toInt(), -1)
        }
        menuButton.setOnClickListener {
            if (!drawerPopup.isShowing) {
                val drawerWidth = (resources.displayMetrics.widthPixels * 0.70f).toInt()
                drawer.translationX = -drawerWidth.toFloat()
                drawerPopup.showAtLocation(root, Gravity.TOP or Gravity.LEFT, 0, 0)
                drawer.post {
                    drawer.animate()
                        .translationX(0f)
                        .setDuration(260)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
            } else {
                drawerPopup.dismiss()
            }
        }
        refreshMemorizeButton()
        loadMushafPage(currentPage)
        setContentView(root)
    }

    // v0.2.86: Premium, expandable biography/will/guide and daily self-accountability journal.
    /** Private on-device journal with period comparisons and user-controlled deletion. */
    private fun showMuraqabeAmaalPage() {
        currentSubPage = "muraqabe_amaal"
        showingQuickAccessPage = true
        // Restore the original navy status bar used with the full-width reflection header.
        window.statusBarColor = Color.rgb(7, 39, 88)
        window.navigationBarColor = if (isDarkTheme) Color.rgb(18, 25, 38) else Color.WHITE
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        window.decorView.systemUiVisibility = if (isDarkTheme) 0 else
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val prefs = getSharedPreferences("muraqabe_amaal_private", MODE_PRIVATE)
        fun entries(): org.json.JSONArray = try {
            org.json.JSONArray(prefs.getString("entries", "[]") ?: "[]")
        } catch (_: Exception) { org.json.JSONArray() }
        fun saveEntries(data: org.json.JSONArray) { prefs.edit().putString("entries", data.toString()).apply() }

        // Ten fixed reflection prompts. The red cross is a decorative, non-interactive marker.
        val defaultExamples = listOf(
            "امروز نمازهایم را با توجه و آرامش خواندم یا برای بهترشدن آن قدمی برداشتم؟",
            "در گفتارم از غیبت، دروغ، تمسخر و رنجاندن دیگران دوری کردم؟",
            "هنگام خشم، پیش از پاسخ‌دادن مکث کردم و خویشتن‌داری نشان دادم؟",
            "چشم و گوشم را از آنچه برایم سودمند و شایسته نبود حفظ کردم؟",
            "حق خانواده و اطرافیان را رعایت کردم و با آنان مهربان بودم؟",
            "امروز وقت و فرصت‌هایم را در کارهای بیهوده هدر ندادم؟",
            "اگر خطایی کردم، آن را پذیرفتم و برای جبرانش تصمیم گرفتم؟",
            "در انجام کارهای خوب، نیت خود را از خودنمایی و انتظار تحسین پاک کردم؟",
            "به جای عیب‌جویی از دیگران، به اصلاح رفتار خودم توجه کردم؟",
            "پیش از خواب، نعمت‌ها و لغزش‌های امروز را منصفانه مرور کردم؟"
        )
        fun examples(): org.json.JSONArray {
            val saved = try {
                if (prefs.contains("examples")) org.json.JSONArray(prefs.getString("examples", "[]") ?: "[]")
                else null
            } catch (_: Exception) { null }
            // Older builds could persist an empty list after sample deletion. Restore the
            // ten built-in prompts instead of leaving the sample section blank.
            if (saved == null || saved.length() == 0) {
                return org.json.JSONArray().apply {
                    defaultExamples.forEach { put(it) }
                    prefs.edit().putString("examples", toString()).apply()
                }
            }
            val normalized = org.json.JSONArray()
            for (i in 0 until minOf(saved.length(), defaultExamples.size)) {
                val value = saved.optString(i).trim()
                if (value.isNotEmpty()) normalized.put(value)
            }
            if (normalized.length() == 0) {
                defaultExamples.forEach { normalized.put(it) }
            }
            if (normalized.length() != saved.length()) prefs.edit().putString("examples", normalized.toString()).apply()
            return normalized
        }
        fun saveExamples(data: org.json.JSONArray) { prefs.edit().putString("examples", data.toString()).apply() }

        // Restore the original full-width deep-navy header.
        fun createMuraqabeHeader(): View {
            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(0), dp(18), dp(12))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(7, 39, 88))
                    setCornerRadii(floatArrayOf(
                        0f, 0f, 0f, 0f,
                        dp(18).toFloat(), dp(18).toFloat(),
                        dp(18).toFloat(), dp(18).toFloat()
                    ))
                }
            }
            header.addView(label("‹", 27f, white, true).apply {
                gravity = Gravity.CENTER
                background = rounded(Color.argb(35, 255, 255, 255), 15, Color.argb(90, 255, 255, 255))
                minWidth = dp(46); minHeight = dp(44)
                isClickable = true; isFocusable = true
                contentDescription = tr("بازگشت", "Back", "رجوع")
                setOnClickListener { showingQuickAccessPage = false; showHome() }
            }, LinearLayout.LayoutParams(dp(46), dp(46)))
            val heading = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            heading.addView(label(
                tr("مراقبه اعمال", "Daily Self-Reflection", "مراقبة الأعمال"),
                18f, white, true
            ).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                includeFontPadding = true
                setPadding(0, dp(4), 0, dp(4))
            }, match())
            heading.addView(label(
                tr("«خلوت با خویشتن»", "«A Moment with Yourself»", "«خلوة مع الذات»"),
                10f, Color.rgb(232, 243, 255)
            ).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(0, dp(4), 0, 0)
            }, match())
            header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginStart = dp(8); marginEnd = dp(8)
            })
            header.addView(View(this), LinearLayout.LayoutParams(dp(46), dp(46)))
            applySgKaraText(header)
            return header
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(canvas)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root.addView(createMuraqabeHeader(), LinearLayout.LayoutParams(-1, -2))

        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        fun card(): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = rounded(designPalette.surface, ZadAlmaadDesignSystem.Radius.large, designPalette.outline)
            elevation = dp(1).toFloat()
        }
        fun bodyText(value: String, size: Float = 12f, color: Int = ink): TextView =
            label(value, size, color).apply {
                gravity = Gravity.RIGHT
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                includeFontPadding = true
                setLineSpacing(dp(8).toFloat(), 1.16f)
                setPadding(paddingLeft, dp(5), paddingRight, dp(7))
            }

        fun decorativeCross(): FrameLayout = FrameLayout(this).apply {
            isClickable = false
            isFocusable = false
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(255, 239, 241))
                setStroke(dp(1), Color.rgb(244, 190, 197))
            }
            addView(View(this@MainActivity).apply { setBackgroundColor(Color.rgb(190, 35, 52)); rotation = 45f },
                FrameLayout.LayoutParams(dp(18), dp(3), Gravity.CENTER))
            addView(View(this@MainActivity).apply { setBackgroundColor(Color.rgb(190, 35, 52)); rotation = -45f },
                FrameLayout.LayoutParams(dp(18), dp(3), Gravity.CENTER))
        }
        fun actionButton(title: String, backgroundColor: Int = blue, foreground: Int = Color.WHITE): android.widget.Button =
            android.widget.Button(this).apply {
                text = title
                textSize = 12f
                isAllCaps = false
                setTextColor(foreground)
                typeface = sgKaraSemiBoldTypeface
                background = rounded(backgroundColor, 13, backgroundColor)
                minimumHeight = dp(44)
                stateListAnimator = null
            }

        lateinit var render: () -> Unit

        fun addEntry() {
            val deepNavy = Color.rgb(5, 28, 67)
            val royalBlue = Color.rgb(12, 72, 139)
            val accentGold = Color.rgb(222, 181, 104)
            val dialog = android.app.Dialog(this)
            val outer = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                background = GradientDrawable().apply {
                    setColor(if (isDarkTheme) Color.rgb(19, 30, 45) else Color.WHITE)
                    cornerRadius = dp(26).toFloat()
                    setStroke(dp(1), if (isDarkTheme) Color.rgb(58, 76, 99) else Color.rgb(225, 233, 243))
                }
                clipToOutline = true
                elevation = dp(18).toFloat()
            }

            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(22), dp(20), dp(22), dp(20))
                background = GradientDrawable(
                    GradientDrawable.Orientation.RIGHT_LEFT,
                    intArrayOf(deepNavy, royalBlue)
                ).apply {
                    cornerRadii = floatArrayOf(dp(26).toFloat(), dp(26).toFloat(), dp(26).toFloat(), dp(26).toFloat(),
                        0f, 0f, 0f, 0f)
                }
            }
            val emblem = TextView(this).apply {
                text = "✦"
                textSize = 23f
                gravity = Gravity.CENTER
                setTextColor(accentGold)
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(35, 255, 255, 255))
                    setStroke(dp(1), Color.argb(90, 255, 255, 255))
                }
            }
            header.addView(emblem, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(14) })
            val heading = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
            }
            heading.addView(TextView(this).apply {
                text = "ثبت مورد تازه"
                textSize = 19f
                setTextColor(Color.WHITE)
                typeface = sgKaraSemiBoldTypeface
                gravity = Gravity.RIGHT
                includeFontPadding = false
            })
            heading.addView(TextView(this).apply {
                text = "یک قدم کوچک برای رشد و آرامش درونی"
                textSize = 10.5f
                setTextColor(Color.rgb(218, 231, 247))
                typeface = sgKaraLightTypeface
                gravity = Gravity.RIGHT
                includeFontPadding = false
                setPadding(0, dp(7), 0, 0)
            })
            header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
            outer.addView(header, LinearLayout.LayoutParams(-1, -2))

            val body = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(22), dp(22), dp(22), dp(10))
            }
            body.addView(TextView(this).apply {
                text = "رفتاری را که می‌خواهی صادقانه اصلاح کنی بنویس:"
                textSize = 13f
                setTextColor(if (isDarkTheme) Color.rgb(221, 232, 245) else navy)
                typeface = sgKaraSemiBoldTypeface
                gravity = Gravity.RIGHT
                includeFontPadding = false
            })
            body.addView(TextView(this).apply {
                text = "بدون قضاوت؛ فقط برای شناخت بهتر خودت."
                textSize = 10.5f
                setTextColor(muted)
                typeface = sgKaraLightTypeface
                gravity = Gravity.RIGHT
                includeFontPadding = false
                setPadding(0, dp(7), 0, dp(13))
            })
            val inputShell = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    setColor(if (isDarkTheme) Color.rgb(27, 42, 60) else Color.rgb(246, 249, 253))
                    cornerRadius = dp(18).toFloat()
                    setStroke(dp(1), if (isDarkTheme) Color.rgb(70, 96, 126) else Color.rgb(211, 224, 240))
                }
                setPadding(dp(14), dp(10), dp(14), dp(10))
            }
            val behavior = EditText(this).apply {
                hint = "مثلاً تندی در گفتار، غیبت، دروغ یا اتلاف وقت..."
                textSize = 13f
                setTextColor(if (isDarkTheme) Color.WHITE else ink)
                setHintTextColor(muted)
                gravity = Gravity.RIGHT or Gravity.TOP
                textDirection = View.TEXT_DIRECTION_RTL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                minLines = 3
                maxLines = 5
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                background = ColorDrawable(Color.TRANSPARENT)
                setPadding(0, dp(3), 0, dp(3))
                includeFontPadding = false
            }
            inputShell.addView(behavior, FrameLayout.LayoutParams(-1, dp(112)))
            body.addView(inputShell, LinearLayout.LayoutParams(-1, -2))
            outer.addView(body, LinearLayout.LayoutParams(-1, -2))

            val footer = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                setPadding(dp(22), dp(10), dp(22), dp(20))
            }
            val cancel = TextView(this).apply {
                text = "انصراف"
                textSize = 13f
                setTextColor(if (isDarkTheme) Color.rgb(190, 207, 226) else Color.rgb(91, 108, 128))
                typeface = sgKaraSemiBoldTypeface
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(if (isDarkTheme) Color.rgb(34, 48, 65) else Color.rgb(247, 249, 252))
                    cornerRadius = dp(14).toFloat()
                    setStroke(dp(1), if (isDarkTheme) Color.rgb(66, 83, 104) else Color.rgb(224, 231, 239))
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { dialog.dismiss() }
            }
            val save = TextView(this).apply {
                text = "ثبت یادداشت"
                textSize = 13f
                setTextColor(Color.WHITE)
                typeface = sgKaraSemiBoldTypeface
                gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.RIGHT_LEFT,
                    intArrayOf(royalBlue, Color.rgb(25, 112, 190))
                ).apply { cornerRadius = dp(14).toFloat() }
                isClickable = true
                isFocusable = true
                elevation = dp(2).toFloat()
            }
            footer.addView(cancel, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(8) })
            footer.addView(save, LinearLayout.LayoutParams(0, dp(48), 1.35f).apply { marginStart = dp(8) })
            outer.addView(footer, LinearLayout.LayoutParams(-1, -2))

            save.setOnClickListener {
                val value = behavior.text.toString().trim()
                if (value.isEmpty()) {
                    behavior.error = "متن مورد را وارد کنید"
                    behavior.requestFocus()
                    return@setOnClickListener
                }
                val data = entries()
                data.put(org.json.JSONObject().apply {
                    put("behavior", value)
                    put("createdAt", System.currentTimeMillis())
                    put("positiveSteps", 0)
                })
                saveEntries(data)
                dialog.dismiss()
                render()
            }

            dialog.setContentView(outer)
            dialog.setCanceledOnTouchOutside(true)
            dialog.window?.let { window ->
                window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                window.setDimAmount(0.64f)
                window.setLayout(resources.displayMetrics.widthPixels - dp(42), -2)
                window.setGravity(Gravity.CENTER)
                window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            }
            dialog.show()
            dialog.window?.setLayout(resources.displayMetrics.widthPixels - dp(42), -2)
        }

        render = {
            content.removeAllViews()
            val data = entries()
            val sampleData = examples()

            val martyrPortrait = ImageView(this).apply {
                assets.open("muraqabe_portrait.jpg").use { stream ->
                    setImageBitmap(android.graphics.BitmapFactory.decodeStream(stream))
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = "تصویر شهید علی بلورچی"
                adjustViewBounds = true
            }
            content.addView(martyrPortrait, LinearLayout.LayoutParams(dp(210), dp(307)).apply {
                gravity = Gravity.CENTER
                bottomMargin = dp(2)
            })

            content.addView(bodyText("دفترچه مراقبه اعمال شهید علی بلورچی", 14f, navy).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                typeface = sgKaraSemiBoldTypeface
                setPadding(dp(4), dp(10), dp(4), dp(14))
            }, LinearLayout.LayoutParams(-1, -2))

            // Expandable information panels.
            fun accordion(title: String, detail: String, accent: Int) {
                val panel = card()
                val header = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    isClickable = true
                    isFocusable = true
                }
                val marker = TextView(this).apply {
                    text = "＋"
                    textSize = 20f
                    setTextColor(accent)
                    gravity = Gravity.CENTER
                    typeface = sgKaraSemiBoldTypeface
                }
                val heading = bodyText(title, 14f, navy).apply {
                    typeface = sgKaraSemiBoldTypeface
                    gravity = Gravity.CENTER_VERTICAL
                }
                header.addView(heading, LinearLayout.LayoutParams(0, dp(40), 1f))
                header.addView(marker, LinearLayout.LayoutParams(dp(34), dp(40)))
                val detailView = bodyText(detail, 11.5f, ink).apply {
                    visibility = View.GONE
                    setPadding(dp(3), dp(10), dp(3), dp(3))
                }
                header.setOnClickListener {
                    val open = detailView.visibility != View.VISIBLE
                    detailView.visibility = if (open) View.VISIBLE else View.GONE
                    marker.text = if (open) "−" else "＋"
                }
                panel.addView(header)
                panel.addView(detailView)
                content.addView(panel, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
            }

            accordion(
                "معرفی شهید",
                "شهید مهران (علی) بلورچی در ۱۵ اردیبهشت ۱۳۴۵ در تهران و در خانواده‌ای با ریشهٔ کاشانی متولد شد. او در سال ۱۳۶۳ با رتبهٔ پنجم کنکور سراسری در رشتهٔ مهندسی برق دانشگاه صنعتی شریف پذیرفته شد. در کنار تحصیل، به جلسات اخلاق آیت‌الله حق‌شناس می‌رفت و از سال‌های میانی دههٔ ۱۳۶۰ مراقبه و محاسبهٔ نفس را با نوشتن یادداشت‌های روزانه جدی گرفت. در سال‌های پایانی زندگی خواست او را علی صدا کنند. سرانجام در ۱۲ اسفند ۱۳۶۵ در منطقهٔ عملیاتی شلمچه به شهادت رسید. یادداشت‌ها و نامه‌های او بعدها در مجموعه‌هایی مانند «بلورچی» و «تنهای تنها» گردآوری شد. این معرفی، خلاصه‌ای مستند و بازنویسی‌شده از زندگی اوست.",
                Color.rgb(35, 122, 203)
            )
            accordion(
                "وصیت‌نامه شهید",
                "چکیدهٔ مضمون وصیت‌نامهٔ منتشرشده: تأکید بر توحید و پیروی از قرآن و اهل‌بیت؛ انجام عمل نیک همراه با اخلاص؛ تقوا و یاد خدا؛ بیرون‌کردن دلبستگی افراطی به دنیا از دل؛ تقویت شناخت و آگاهی با مطالعه؛ اصلاح خویشتن پیش از عیب‌جویی از دیگران؛ خوش‌رفتاری و جذب دل‌ها به جای رنجاندن مردم؛ احترام و خدمت به خانواده‌های شهدا و قدردانی از رزمندگان. در پایان نیز از اطرافیان طلب حلالیت می‌کند. این بخش خلاصه و بازنویسی است، نه متن کامل وصیت‌نامه؛ برای مطالعهٔ متن کامل باید به نسخهٔ منتشرشدهٔ وصیت‌نامه و کتاب‌های گردآوری‌شده مراجعه کرد.",
                Color.rgb(183, 139, 49)
            )
            accordion(
                "راهنمای استفاده از مراقبه اعمال",
                "۱) پرسش‌های نمونه را بخوان و از آن‌ها برای مرور رفتارهای روزانه کمک بگیر؛ ضربدر قرمز فقط نشانه‌ای تزئینی است.\n۲) برای ثبت یادداشت شخصی روی کادر آبی «ثبت مورد تازه» بزن.\n۳) رفتار یا موضوعی را که می‌خواهی اصلاح کنی کوتاه و روشن بنویس و ثبت را تأیید کن.\n۴) یادداشت‌ها همراه با تاریخ در پایین صفحه نمایش داده می‌شوند.\n۵) در بخش روند، تعداد ثبت‌های ۲۴ ساعت، ۷ روز و ۳۰ روز اخیر را با بازهٔ پیش از هرکدام مقایسه کن؛ درصد تغییر بر اساس مقایسهٔ ۳۰ روز اخیر با ۳۰ روز قبل محاسبه می‌شود.\n۶) داده‌ها فقط روی همین دستگاه ذخیره می‌شوند. دکمهٔ پاک‌کردن همهٔ داده‌ها پس از تأیید، یادداشت‌ها را پاک و نمونه‌ها را به حالت اولیه برمی‌گرداند.",
                Color.rgb(36, 145, 117)
            )

            // Ten built-in reflection prompts, presented as the same expandable
            // plus/minus accordion used by the three information panels above.
            val samplePanel = card()
            val sampleHeader = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                isClickable = true
                isFocusable = true
            }
            val sampleMarker = TextView(this).apply {
                text = "＋"
                textSize = 20f
                setTextColor(Color.rgb(36, 145, 117))
                gravity = Gravity.CENTER
                typeface = sgKaraSemiBoldTypeface
            }
            sampleHeader.addView(bodyText("۱۰ نمونه برای مراقبهٔ روزانه", 15f, navy).apply {
                typeface = sgKaraSemiBoldTypeface
                gravity = Gravity.CENTER_VERTICAL
            }, LinearLayout.LayoutParams(0, dp(40), 1f))
            sampleHeader.addView(sampleMarker, LinearLayout.LayoutParams(dp(34), dp(40)))
            val sampleDetails = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                visibility = View.GONE
            }
            sampleDetails.addView(bodyText("این ۱۰ جمله، نمونه‌های ثابت برای مرور روزانه‌اند. ضربدر قرمز کنار هر مورد فقط یک نشان تزئینی است؛ دکمه نیست و هیچ نمونه‌ای را حذف نمی‌کند.", 10.5f, muted).apply {
                setPadding(dp(3), dp(10), dp(3), dp(8))
            })
            if (sampleData.length() == 0) {
                sampleDetails.addView(bodyText("نمونه‌ای باقی نمانده است؛ دفترچهٔ شخصی خودت را ادامه بده.", 11f, muted))
            } else {
                for (i in 0 until sampleData.length()) {
                    val phrase = sampleData.optString(i)
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutDirection = View.LAYOUT_DIRECTION_RTL
                        setPadding(0, dp(4), 0, dp(4))
                    }
                    row.addView(decorativeCross(), LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginStart = dp(10) })
                    row.addView(bodyText(persianDigits((i + 1).toString()) + ". " + phrase, 12.5f, ink).apply {
                        typeface = sgKaraRegularTypeface
                        setLineSpacing(dp(9).toFloat(), 1.16f)
                        setPadding(0, dp(8), 0, dp(10))
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                    sampleDetails.addView(row)
                    if (i < sampleData.length() - 1) {
                        sampleDetails.addView(View(this).apply { setBackgroundColor(Color.rgb(237, 242, 248)) },
                            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(2); bottomMargin = dp(2) })
                    }
                }
            }
            sampleHeader.setOnClickListener {
                val open = sampleDetails.visibility != View.VISIBLE
                sampleDetails.visibility = if (open) View.VISIBLE else View.GONE
                sampleMarker.text = if (open) "−" else "＋"
            }
            samplePanel.addView(sampleHeader)
            samplePanel.addView(sampleDetails)
            content.addView(samplePanel, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })

            // Period-over-period analysis based on the timestamps of the user's own records.
            val now = System.currentTimeMillis()
            fun countBetween(from: Long, until: Long): Int {
                var count = 0
                for (i in 0 until data.length()) {
                    val stamp = data.optJSONObject(i)?.optLong("createdAt", 0L) ?: 0L
                    if (stamp >= from && stamp < until) count++
                }
                return count
            }
            fun periodCount(duration: Long): Pair<Int, Int> =
                countBetween(now - duration, now) to countBetween(now - duration * 2L, now - duration)
            val dayCounts = periodCount(24L * 60L * 60L * 1000L)
            val weekCounts = periodCount(7L * 24L * 60L * 60L * 1000L)
            val monthCounts = periodCount(30L * 24L * 60L * 60L * 1000L)
            val previousMonth = monthCounts.second
            val currentMonth = monthCounts.first
            val changePercent = when {
                previousMonth == 0 && currentMonth == 0 -> 0
                previousMonth == 0 -> -100
                else -> (((previousMonth - currentMonth).toDouble() / previousMonth.toDouble()) * 100.0).toInt()
            }
            val analysis = card().apply {
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = rounded(Color.WHITE, 20, Color.rgb(202, 220, 241))
            }
            analysis.addView(bodyText("روند مراقبهٔ تو", 15f, navy).apply { typeface = sgKaraSemiBoldTypeface })
            analysis.addView(bodyText("مقایسهٔ سه بازه در کنار هم؛ درصد تغییر بر اساس ۳۰ روز اخیر نسبت به ۳۰ روز قبل است.", 10.5f, muted))
            val statsRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(10))
            }
            fun statCell(caption: String, counts: Pair<Int, Int>) = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(3), dp(8), dp(3), dp(8))
                background = rounded(Color.rgb(241, 247, 255), 13, Color.rgb(220, 232, 247))
                addView(bodyText(caption, 10.5f, navy).apply { typeface = sgKaraSemiBoldTypeface; gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER }, match())
                addView(bodyText("اخیر  ${persianDigits(counts.first.toString())}", 10f, blue).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; setPadding(0, dp(5), 0, dp(2)) }, match())
                addView(bodyText("قبل  ${persianDigits(counts.second.toString())}", 9.5f, muted).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER }, match())
            }
            statsRow.addView(statCell("۲۴ ساعت", dayCounts), LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(4) })
            statsRow.addView(statCell("۷ روز", weekCounts), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(2); marginEnd = dp(2) })
            statsRow.addView(statCell("۳۰ روز", monthCounts), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(4) })
            analysis.addView(statsRow)
            val percentColor = if (changePercent >= 0) Color.rgb(24, 132, 93) else Color.rgb(190, 75, 58)
            val percentPanel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.rgb(232, 246, 241), Color.rgb(238, 246, 255))).apply { cornerRadius = dp(14).toFloat() }
            }
            percentPanel.addView(label(persianDigits((if (changePercent > 0) "+" else "") + changePercent.toString()) + "٪", 25f, percentColor, true).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                includeFontPadding = true
                setPadding(dp(4), dp(7), dp(4), dp(8))
                setLineSpacing(dp(6).toFloat(), 1.1f)
                typeface = sgKaraSemiBoldTypeface
            }, match())
            percentPanel.addView(bodyText("درصد کاهش / افزایش موارد ثبت‌شده در ۳۰ روز اخیر", 10f, muted).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER }, match())
            analysis.addView(percentPanel)
            val trend = when {
                currentMonth < previousMonth -> "تعداد ثبت‌ها کمتر شده است؛ این تغییر را فرصتی برای ادامهٔ آرام مسیر بدان."
                currentMonth > previousMonth -> "تعداد ثبت‌ها بیشتر شده است؛ شاید توجهت دقیق‌تر شده باشد. آمار را بدون سرزنش مرور کن."
                else -> "تعداد ثبت‌ها ثابت مانده است؛ استمرار در خودآگاهی ارزشمند است."
            }
            analysis.addView(bodyText(trend, 10.5f, muted).apply { setPadding(0, dp(10), 0, dp(2)) })
            content.addView(analysis, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

            val addPanel = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = rounded(designPalette.surface, 16, designPalette.outline)
                isClickable = true
                isFocusable = true
                setOnClickListener { addEntry() }
            }
            addPanel.addView(TextView(this).apply {
                text = "＋"; textSize = 24f; gravity = Gravity.CENTER; setTextColor(navy)
            }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginStart = dp(10) })
            val addCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            addCopy.addView(label("ثبت مورد تازه", 14f, navy, true).apply { typeface = sgKaraSemiBoldTypeface; includeFontPadding = true }, match())
            addCopy.addView(label("یادداشت شخصی را ثبت کن و بعداً روند آن را مرور کن.", 10.5f, muted).apply { includeFontPadding = true; setPadding(0, dp(4), 0, 0) }, match())
            addPanel.addView(addCopy, LinearLayout.LayoutParams(0, -2, 1f))
            content.addView(addPanel, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(14) })
            content.addView(bodyText(
                if (data.length() == 0) "هنوز موردی ثبت نکرده‌ای؛ می‌توانی با یک یادداشت کوچک شروع کنی."
                else "موارد ثبت‌شدهٔ من  •  " + persianDigits(data.length().toString()),
                14f, navy
            ).apply {
                typeface = sgKaraSemiBoldTypeface
                setPadding(dp(2), dp(3), dp(2), dp(9))
            })
            if (data.length() == 0) {
                val empty = card()
                empty.addView(bodyText("این دفترچه جای سرزنش نیست. فقط آنچه را می‌خواهی بهتر کنی بنویس و برای فردا یک قدم عملی در نظر بگیر.", 11.5f, muted))
                content.addView(empty, match())
            } else {
                for (index in data.length() - 1 downTo 0) {
                    val item = data.optJSONObject(index) ?: continue
                    val itemCard = card()
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutDirection = View.LAYOUT_DIRECTION_RTL
                    }
                    row.addView(bodyText(item.optString("behavior"), 12.5f, navy).apply {
                        typeface = sgKaraSemiBoldTypeface
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                    row.addView(decorativeCross(), LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginStart = dp(8) })
                    itemCard.addView(row)
                    val date = java.text.DateFormat.getDateTimeInstance(
                        java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, java.util.Locale("fa", "IR")
                    ).format(java.util.Date(item.optLong("createdAt", System.currentTimeMillis())))
                    itemCard.addView(bodyText(date, 9.5f, muted).apply { setPadding(0, dp(5), 0, 0) })
                    if (item.optString("trigger").isNotBlank()) {
                        itemCard.addView(bodyText("زمینه: " + item.optString("trigger"), 10.5f, muted).apply { setPadding(0, dp(5), 0, 0) })
                    }
                    if (item.optString("alternative").isNotBlank()) {
                        itemCard.addView(bodyText("قدم جایگزین: " + item.optString("alternative"), 10.5f, Color.rgb(31, 112, 88)).apply {
                            setPadding(0, dp(4), 0, 0)
                        })
                    }
                    content.addView(itemCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
                }
            }

            val clearAll = android.widget.Button(this).apply {
                text = "پاک‌کردن همهٔ داده‌های دفترچه"
                textSize = 11.5f
                isAllCaps = false
                setTextColor(Color.rgb(174, 42, 52))
                background = rounded(Color.rgb(255, 245, 245), 13, Color.rgb(242, 211, 214))
                setOnClickListener {
                    android.app.AlertDialog.Builder(this@MainActivity)
                        .setTitle("حذف همهٔ داده‌ها")
                        .setMessage("تمام یادداشت‌های شخصی و تغییرات فهرست نمونه‌ها پاک و نمونه‌های اولیه بازیابی می‌شوند. این کار قابل بازگشت نیست. ادامه می‌دهی؟")
                        .setNegativeButton("انصراف", null)
                        .setPositiveButton("بله، پاک شود") { _, _ ->
                            prefs.edit().remove("entries").remove("examples").apply()
                            render()
                        }.show()
                }
            }
            content.addView(clearAll, LinearLayout.LayoutParams(-1, dp(46)).apply {
                topMargin = dp(12)
                bottomMargin = dp(8)
            })
            content.addView(bodyText(
                "حریم خصوصی: یادداشت‌ها در فضای خصوصی برنامه روی همین دستگاه نگهداری می‌شوند و این صفحه آن‌ها را به سرور ارسال نمی‌کند. برای اطمینان، از دستگاه مشترک محافظت کن.",
                10f, muted
            ).apply { setPadding(dp(4), dp(8), dp(4), 0) }, match())
        }
        render()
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
            setBackgroundColor(designPalette.background)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = FrameLayout(this)
        val back = standardBackButton { showingQuickAccessPage = false; showHome() }
        top.addView(back, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(tr("ذکرشمار", "Dhikr Counter", "عداد الذكر"), 20f, navy, true),
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(44), Gravity.CENTER))
        applySgKaraText(top)
        root.addView(top, match())

        root.addView(label(tr("ذکر مورد نظر را انتخاب کنید", "Choose a remembrance", "اختر الذكر"), 13f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(28), 0, dp(10))
        }, match())

        val selected = label("✧  " + dhikrOptions[selectedIndex] + "    ↕", 19f, navy, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.WHITE, Color.rgb(235,245,255))).apply {
                cornerRadius = dp(19).toFloat()
                setStroke(dp(1), Color.rgb(205,220,237))
            }
            elevation = dp(3).toFloat()
            setPadding(dp(16), dp(18), dp(16), dp(18))
            isFocusable = true
            contentDescription = tr("انتخاب ذکر", "Choose remembrance", "اختر الذكر")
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
                    isClickable=true; setOnClickListener{selectedIndex=index;selected.text="✧  "+phrase+"    ↕";dialog.dismiss()}
                }
                row.addView(View(this).apply{background=rounded(gold,3)},LinearLayout.LayoutParams(dp(3),dp(24)).apply{marginStart=dp(10);marginEnd=dp(10)})
                row.addView(label(phrase,17f,navy,true).apply{gravity=Gravity.CENTER_VERTICAL or Gravity.RIGHT},LinearLayout.LayoutParams(0,dp(38),1f))
                row.addView(label(if(index==selectedIndex)"✓" else "",18f,blue,true))
                if(index>=defaultDhikrOptions.size) row.setOnLongClickListener{
                    AlertDialog.Builder(this).setMessage(tr("این ذکر دلخواه حذف شود؟","Remove this custom remembrance?","هل تريد حذف هذا الذكر المخصص؟"))
                    .setNegativeButton(tr("انصراف","Cancel","إلغاء"),null).setPositiveButton(tr("حذف","Remove","حذف")){_,_->
                        val removed=dhikrOptions.removeAt(index);customDhikr.remove(removed);dhikrPrefs.edit().putStringSet("items",customDhikr.toSet()).apply()
                        selectedIndex=selectedIndex.coerceAtMost(dhikrOptions.lastIndex);selected.text="✧  "+dhikrOptions[selectedIndex]+"    ↕";dialog.dismiss();selected.performClick()
                    }.show();true
                }
                choices.addView(row,LinearLayout.LayoutParams(-1,dp(62)).apply{bottomMargin=dp(8)})
            }
            val addCustom=label(tr("＋  افزودن ذکر دلخواه","＋  Add custom remembrance","＋  إضافة ذكر مخصص"),13f,blue,true).apply{
                gravity=Gravity.CENTER;background=rounded(Color.rgb(235,246,255),14,Color.rgb(203,224,243));setPadding(dp(12),dp(13),dp(12),dp(13));isClickable=true
                setOnClickListener{
                    val panel = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(16))
                        background = rounded(designPalette.surface, 22, Color.rgb(218, 231, 245))
                    }
                    val emblem = FrameLayout(this@MainActivity).apply {
                        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(8, 67, 142), Color.rgb(24, 137, 196))).apply { shape = GradientDrawable.OVAL; setStroke(dp(1), gold) }
                    }
                    emblem.addView(label("✧", 27f, Color.rgb(255, 226, 164), true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(dp(62), dp(62), Gravity.CENTER))
                    panel.addView(emblem, LinearLayout.LayoutParams(dp(72), dp(72)).apply { gravity = Gravity.CENTER; bottomMargin = dp(12) })
                    panel.addView(label(tr("ذکر تازه‌ای به گنجینه‌ات اضافه کن", "Add a new remembrance", "أضف ذكراً جديداً"), 17f, navy, true).apply { gravity = Gravity.CENTER }, match())
                    panel.addView(label(tr("عبارت دلخواهت را وارد کن تا همیشه در فهرست اذکار بماند.", "Enter a phrase to keep it in your personal collection.", "اكتب العبارة لتبقى في مجموعة أذكارك."), 11f, muted).apply { gravity = Gravity.CENTER }, match())
                    val input = EditText(this@MainActivity).apply {
                        hint = tr("متن ذکر را اینجا بنویسید", "Type your remembrance here", "اكتب الذكر هنا")
                        textSize = 15f; gravity = Gravity.RIGHT; typeface = bodyTypeface
                        minLines = 2; maxLines = 4; setPadding(dp(14), dp(12), dp(14), dp(12))
                        background = rounded(designPalette.surfaceElevated, 14, Color.rgb(205, 221, 239))
                    }
                    panel.addView(input, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
                    AlertDialog.Builder(this@MainActivity).setView(panel)
                    .setNegativeButton(tr("انصراف","Cancel","إلغاء"),null).setPositiveButton(tr("افزودن به گنجینه","Add to collection","إضافة إلى المجموعة")){_,_->
                        val value=input.text.toString().trim()
                        if(value.isNotBlank()&&!dhikrOptions.contains(value)){customDhikr.add(value);dhikrPrefs.edit().putStringSet("items",customDhikr.toSet()).apply();dhikrOptions.add(value);selectedIndex=dhikrOptions.lastIndex;selected.text="✧  "+value+"    ↕";dialog.dismiss()}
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
            elevation = dp(3).toFloat()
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
            background = rounded(white, 16, designPalette.outline)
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

    private fun showKihaanExportOptions(history: List<Pair<String, Boolean>>, onFinish: (() -> Unit)? = null) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(18), dp(18), dp(18), dp(16))
            background = rounded(if (isDarkTheme) Color.rgb(20,34,52) else Color.WHITE, 24,
                if (isDarkTheme) Color.rgb(68,91,117) else Color.rgb(211,227,243))
        }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(18), dp(17), dp(18), dp(17))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5,29,68), Color.rgb(9,78,143), Color.rgb(15,119,180))).apply {
                cornerRadius = dp(20).toFloat(); setStroke(dp(1), Color.rgb(222,184,112))
            }
        }
        hero.addView(label("＋", 27f, Color.rgb(255,224,153), true), match())
        hero.addView(label(tr("ابزارهای گفت‌وگوی کیهان", "Kihaan conversation tools", "أدوات محادثة كيهان"),16f,Color.WHITE,true).apply { gravity=Gravity.CENTER },match())
        hero.addView(label(tr("مدیریت و دریافت نسخه‌ای از گفت‌وگو", "Manage and export your conversation", "إدارة المحادثة وتصديرها"),10f,Color.rgb(215,234,253)).apply { gravity=Gravity.CENTER },match())
        panel.addView(hero, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(14) })
        val dialog = AlertDialog.Builder(this).setView(panel).create()
        val exportCard = LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; layoutDirection=View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14),dp(14),dp(14),dp(14))
            background=rounded(if(isDarkTheme) Color.rgb(31,49,71) else Color.rgb(246,250,255),18,
                if(isDarkTheme) Color.rgb(76,101,130) else Color.rgb(215,229,245))
            isClickable=true; isFocusable=true
            setOnClickListener {
                if(history.isEmpty()) Toast.makeText(this@MainActivity,tr("هنوز پیامی برای خروجی گرفتن وجود ندارد.","There are no messages to export yet.","لا توجد رسائل لتصديرها بعد."),Toast.LENGTH_LONG).show()
                else { dialog.dismiss(); showChatPdfSaveDialog(history) }
            }
        }
        exportCard.addView(label("PDF",17f,Color.WHITE,true).apply {
            gravity=Gravity.CENTER; background=rounded(Color.rgb(16,105,185),13)
        },LinearLayout.LayoutParams(dp(54),dp(54)))
        val details=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_VERTICAL }
        details.addView(label(tr("دریافت فایل PDF گفتگو","Export chat as PDF","تصدير المحادثة PDF"),13f,if(isDarkTheme) Color.WHITE else navy,true),match())
        details.addView(label(tr("همراه با مشخصات برنامه، زمان و شماره صفحات","Includes app details, timestamp and page numbers","مع بيانات التطبيق والوقت وأرقام الصفحات"),9f,muted).apply { setPadding(0,dp(4),0,0) },match())
        exportCard.addView(details,LinearLayout.LayoutParams(0,-2,1f).apply { marginStart=dp(12) })
        exportCard.addView(label("‹",24f,gold,true))
        panel.addView(exportCard,match())
        val textCard = label(tr("اشتراک یا دریافت متن گفتگو","Share or export chat text","مشاركة أو تصدير نص المحادثة"),12f,if(isDarkTheme) Color.WHITE else navy,true).apply {
            gravity=Gravity.CENTER
            setPadding(dp(10),dp(14),dp(10),dp(14))
            background=rounded(if(isDarkTheme) Color.rgb(31,49,71) else Color.rgb(246,250,255),15)
            isClickable=true
            setOnClickListener {
                if (history.isNotEmpty()) {
                    val body=history.joinToString("\n\n") { (message, user) -> (if(user) tr("شما","You","أنت") else "کیهان")+"\n"+message }
                    val share=Intent(Intent.ACTION_SEND).apply { type="text/plain"; putExtra(Intent.EXTRA_TEXT,body) }
                    dialog.dismiss()
                    startActivity(Intent.createChooser(share,tr("متن گفت‌وگو","Chat text","نص المحادثة")))
                } else Toast.makeText(this@MainActivity,tr("گفتگویی برای دریافت وجود ندارد.","There is no conversation to export.","لا توجد محادثة لتصديرها."),Toast.LENGTH_SHORT).show()
            }
        }
        panel.addView(textCard,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(9) })
        if (onFinish != null) {
            val finish=label(tr("پایان وصیت‌نامه و بازگشت","Finish will and return","إنهاء الوصية والعودة"),12f,if(isDarkTheme) Color.WHITE else navy,true).apply {
                gravity=Gravity.CENTER; setPadding(dp(10),dp(14),dp(10),dp(14))
                background=rounded(if(isDarkTheme) Color.rgb(62,48,37) else Color.rgb(255,247,232),15,Color.rgb(222,184,112))
                isClickable=true; setOnClickListener { dialog.dismiss(); onFinish() }
            }
            panel.addView(finish,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(9) })
        }
        val close=label(tr("بستن","Close","إغلاق"),12f,if(isDarkTheme) Color.WHITE else navy,true).apply {
            gravity=Gravity.CENTER; background=rounded(if(isDarkTheme) Color.rgb(39,56,78) else Color.rgb(237,243,250),14)
            setPadding(dp(12),dp(12),dp(12),dp(12)); isClickable=true; setOnClickListener { dialog.dismiss() }
        }
        panel.addView(close,LinearLayout.LayoutParams(-1,dp(46)).apply { topMargin=dp(12) })
        dialog.setCanceledOnTouchOutside(true); dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout((resources.displayMetrics.widthPixels*0.91f).toInt(),-2)
    }

    private fun showKihaanEmojiPicker(input: EditText) {
        val emojis = listOf(
            "😀","😃","😄","😁","😆","😅","🤣","😂","🙂","🙃","🫠","😉","😊","😇","🥰","😍","🤩","☺️","🥲","🤗","🤭","🤔","🫡","🤨","😐","😮‍💨","😬","🤥","😴","😷","🤒","🤕","🤢","🤮","🥶","🥴","🤠",
            "✋🏻","🖖","🖐","🤚","👋","🫱","🫲","🫳","🤞","✌️","🤏","🤌","👌🏻","🫷","🫸","🫴","🫰","👈🏻","👉","👆"
        )
        val grid = android.widget.GridLayout(this).apply {
            columnCount = 6
            useDefaultMargins = false
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(tr("انتخاب ایموجی", "Choose an emoji", "اختر رمزاً تعبيرياً"))
            .setView(ScrollView(this).apply {
                isFillViewport = true
                addView(grid, android.view.ViewGroup.LayoutParams(-1, -2))
            })
            .setNegativeButton(tr("بستن", "Close", "إغلاق"), null)
            .create()
        emojis.forEach { emoji ->
            val item = TextView(this).apply {
                text = emoji
                textSize = 27f
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                contentDescription = emoji
                setBackgroundResource(android.R.drawable.list_selector_background)
                setOnClickListener {
                    val start = input.selectionStart.coerceAtLeast(0)
                    val end = input.selectionEnd.coerceAtLeast(start)
                    input.text.replace(start, end, emoji)
                    input.setSelection((start + emoji.length).coerceAtMost(input.text.length))
                    input.requestFocus()
                }
            }
            grid.addView(item, android.widget.GridLayout.LayoutParams().apply {
                width = dp(48)
                height = dp(48)
                setMargins(dp(2), dp(2), dp(2), dp(2))
            })
        }
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
    }

    private fun showChatPdfSaveDialog(history: List<Pair<String, Boolean>>) {
        try {
            val pageWidth=595; val pageHeight=842; val margin=44; val contentTop=112; val contentBottom=790
            val contentHeight=contentBottom-contentTop
            val text=buildString {
                history.forEachIndexed { index,item ->
                    append(if(item.second) tr("شما","You","أنت") else "کیهان")
                    append("  •  "); append(item.first.trim())
                    if(index!=history.lastIndex) append("\n\n")
                }
            }
            val paint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.rgb(38,52,70); textSize=14f; typeface=bodyTypeface }
            val layout=StaticLayout(text,0,text.length,paint,pageWidth-margin*2,
                Layout.Alignment.ALIGN_NORMAL,1.18f,5f,false)
            val pages=((layout.height+contentHeight-1)/contentHeight).coerceAtLeast(1)
            val pdf=PdfDocument()
            val titlePaint=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.rgb(7,45,99); textSize=19f; typeface=sgKaraSemiBoldTypeface; textAlign=Paint.Align.CENTER }
            val metaPaint=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.rgb(91,108,128); textSize=10f; typeface=bodyTypeface; textAlign=Paint.Align.CENTER }
            val footerPaint=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.rgb(91,108,128); textSize=10f; typeface=bodyTypeface; textAlign=Paint.Align.CENTER }
            val linePaint=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.rgb(213,226,240); strokeWidth=1f }
            val stamp=tehranJalaliTimestamp()
            for(pageIndex in 0 until pages) {
                val info=PdfDocument.PageInfo.Builder(pageWidth,pageHeight,pageIndex+1).create()
                val page=pdf.startPage(info); val c=page.canvas; c.drawColor(Color.WHITE)
                c.drawText(tr("گفت‌وگوی شما با کیهان","Your conversation with Kihaan","محادثتك مع كيهان"),pageWidth/2f,48f,titlePaint)
                c.drawText(tr("زادالمعاد  •  دستیار هوشمند کیهان","Zad Al-Maad  •  Kihaan AI assistant","زاد المعاد  •  المساعد الذكي كيهان"),pageWidth/2f,70f,metaPaint)
                c.drawText(tr("تاریخ و ساعت: ","Date and time: ","التاريخ والوقت: ")+stamp+
                    tr("  •  نسخه ","  •  Version ","  •  الإصدار ")+appVersionName(),pageWidth/2f,88f,metaPaint)
                c.drawLine(margin.toFloat(),98f,(pageWidth-margin).toFloat(),98f,linePaint)
                c.save(); c.clipRect(margin,contentTop,pageWidth-margin,contentBottom)
                c.translate(margin.toFloat(),(contentTop-pageIndex*contentHeight).toFloat()); layout.draw(c); c.restore()
                c.drawLine(margin.toFloat(),810f,(pageWidth-margin).toFloat(),810f,linePaint)
                val pageLabel=if(language=="en") "${pageIndex+1} of $pages" else "[ ${persianDigits((pageIndex+1).toString())} از ${persianDigits(pages.toString())} ]"
                c.drawText(pageLabel,pageWidth/2f,829f,footerPaint); pdf.finishPage(page)
            }
            val output=java.io.ByteArrayOutputStream(); pdf.writeTo(output); pdf.close()
            pendingChatPdfBytes=output.toByteArray()
            val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type="application/pdf"
                putExtra(Intent.EXTRA_TITLE,"ZadAlmaad-Kihaan-Chat-${appVersionName()}.pdf")
            }
            @Suppress("DEPRECATION")
            startActivityForResult(intent,8282)
        } catch(e:Exception) {
            pendingChatPdfBytes=null
            Toast.makeText(this,tr("ساخت فایل PDF ناموفق بود: ","Could not create PDF: ","تعذر إنشاء PDF: ")+(e.message?:""),Toast.LENGTH_LONG).show()
        }
    }

    private fun showSmartAssistantChat(willWriting: Boolean = false) {
        showingQuickAccessPage = true
        // Restore the system status and navigation bars to the light default appearance.
        window.statusBarColor = Color.WHITE
        window.navigationBarColor = Color.WHITE
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.navigationBarDividerColor = Color.WHITE
        }
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)

        val prefs = getSharedPreferences("kihaan_chat", MODE_PRIVATE)
        // Each visit starts a fresh conversation; no previous transcript is restored.
        prefs.edit().remove("messages").apply()
        val history = mutableListOf<Pair<String, Boolean>>()

        val deep = Color.rgb(5, 24, 58)
        val navyBlue = Color.rgb(7, 45, 99)
        val royal = Color.rgb(12, 91, 174)
        val goldAccent = Color.rgb(222, 184, 112)
        val pale = Color.rgb(239, 246, 255)
        val textInk = Color.rgb(29, 48, 73)
        val softText = Color.rgb(164, 184, 208)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, 0, 0, 0)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(deep, Color.rgb(8, 39, 82), Color.rgb(11, 66, 116)))
        }

        // Minimal full-bleed chat surface: no in-page toolbar or title header.
        val transcriptCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(0, 0, 0, 0)
            elevation = 0f
            stateListAnimator = null
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
            setPadding(dp(2), dp(2), dp(2), dp(5))
            setBackgroundColor(Color.WHITE)
        }
        val messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(5), dp(7), dp(5), dp(9))
        }
        scroll.addView(messages, android.view.ViewGroup.LayoutParams(-1, -2))
        root.addView(transcriptCard, LinearLayout.LayoutParams(-1, 0, 1f))

        fun kihaanAvatar(sizeDp: Int): ImageView {
            return ImageView(this).apply {
                setImageResource(R.drawable.assistant_robot)
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.WHITE)
                    setStroke(dp(1), Color.rgb(190, 218, 245))
                }
                clipToOutline = true
                elevation = dp(2).toFloat()
                contentDescription = "Kihaan"
                layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
            }
        }

        val profileBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            // Full-width profile strip: remove the rounded card frame and outer elevation.
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(248,252,255), Color.rgb(228,240,254))).apply {
                shape = GradientDrawable.RECTANGLE
            }
            elevation = 0f
        }
        profileBar.addView(kihaanAvatar(54), LinearLayout.LayoutParams(dp(54), dp(54)))
        val profileDetails = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            setPadding(dp(11), 0, 0, 0)
        }
        val profileTitleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        profileTitleRow.addView(label("کیهان | دستیار هوشمند", 13f, navyBlue, true).apply {
            typeface = sgKaraSemiBoldTypeface
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            isSingleLine = true
        }, LinearLayout.LayoutParams(-2, -2))
        val verifiedBadge = object : View(this) {
            private val badgePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            private val badgePath = android.graphics.Path()
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                val cx = width / 2f
                val cy = height / 2f
                val radius = minOf(width, height) * 0.47f
                badgePath.reset()
                for (i in 0 until 24) {
                    val angle = Math.PI * i / 12.0 - Math.PI / 2.0
                    val r = radius * if (i % 2 == 0) 1f else 0.88f
                    val x = cx + (kotlin.math.cos(angle) * r).toFloat()
                    val y = cy + (kotlin.math.sin(angle) * r).toFloat()
                    if (i == 0) badgePath.moveTo(x, y) else badgePath.lineTo(x, y)
                }
                badgePath.close()
                badgePaint.style = android.graphics.Paint.Style.FILL
                badgePaint.shader = android.graphics.LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
                    Color.rgb(38, 153, 246), Color.rgb(0, 91, 214), android.graphics.Shader.TileMode.CLAMP)
                canvas.drawPath(badgePath, badgePaint)
                badgePaint.shader = null
                badgePaint.style = android.graphics.Paint.Style.STROKE
                badgePaint.strokeWidth = dp(1).toFloat()
                badgePaint.color = Color.argb(75, 255, 255, 255)
                canvas.drawPath(badgePath, badgePaint)
                val check = android.graphics.Path().apply {
                    moveTo(cx - radius * 0.43f, cy + radius * 0.02f)
                    lineTo(cx - radius * 0.10f, cy + radius * 0.34f)
                    lineTo(cx + radius * 0.48f, cy - radius * 0.34f)
                }
                badgePaint.color = Color.WHITE
                badgePaint.strokeWidth = dp(2).toFloat()
                badgePaint.strokeCap = android.graphics.Paint.Cap.ROUND
                badgePaint.strokeJoin = android.graphics.Paint.Join.ROUND
                canvas.drawPath(check, badgePaint)
            }
        }.apply {
            contentDescription = "نشان تأییدشده کیهان"
        }
        profileTitleRow.addView(verifiedBadge, LinearLayout.LayoutParams(dp(19), dp(19)).apply {
            marginStart = dp(5)
        })
        profileDetails.addView(profileTitleRow, LinearLayout.LayoutParams(-1, -2))
        val onlineRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val statusDot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(190, 65, 65))
            }
        }
        onlineRow.addView(statusDot, LinearLayout.LayoutParams(dp(9), dp(9)).apply { marginEnd = dp(3) })
        val profileStatus = label(tr("آفلاین", "Offline", "غير متصل"), 12f, Color.rgb(190,65,65)).apply {
            typeface = sgKaraRegularTypeface
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            includeFontPadding = true
            isSingleLine = true
            minWidth = dp(0)
            minHeight = dp(25)
            setPadding(dp(4), dp(2), dp(4), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        onlineRow.clipChildren = false
        onlineRow.clipToPadding = false
        onlineRow.addView(profileStatus)
        profileDetails.addView(onlineRow, LinearLayout.LayoutParams(-1, -2))
        profileBar.addView(profileDetails, LinearLayout.LayoutParams(0, -2, 1f))
        val moreButton = label("⋮", 28f, navyBlue, true).apply {
            gravity = Gravity.CENTER
            contentDescription = tr("گزینه‌های بیشتر", "More options", "خيارات إضافية")
            setPadding(dp(10), 0, dp(4), 0)
            isClickable = true
            isFocusable = true
        }
        moreButton.setOnClickListener { showKihaanExportOptions(history, if (willWriting) ({ showSmartAssistantChat(false) }) else null) }
        profileBar.addView(moreButton, LinearLayout.LayoutParams(dp(36), dp(54)))
        transcriptCard.addView(profileBar, LinearLayout.LayoutParams(-1, -2))

        transcriptCard.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        fun persistHistory() {
            val array = org.json.JSONArray()
            history.takeLast(60).forEach { (text, user) ->
                array.put(JSONObject().put("text", text).put("user", user))
            }
            prefs.edit().putString("messages", array.toString()).apply()
        }

        fun addMessage(message: String, fromUser: Boolean, save: Boolean = true): TextView {
            val block = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = (if (fromUser) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
                // Physical left/right positioning is stable regardless of Persian RTL text direction.
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                setPadding(0, dp(5), 0, dp(5))
            }
            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                gravity = if (fromUser) Gravity.RIGHT else Gravity.LEFT
            }
            if (fromUser) {
                val sender = label(tr("شما", "You", "أنت"), 9f, Color.rgb(79,111,148), true).apply {
                    setPadding(dp(5), 0, dp(5), dp(4))
                }
                content.addView(sender)
            }
            val bubble = TextView(this).apply {
                text = message
                textSize = 14f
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
                elevation = 0f
                stateListAnimator = null
            }
            bubble.setOnLongClickListener {
                val currentMessage = bubble.text?.toString().orEmpty()
                if (currentMessage.isNotBlank()) {
                    val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Kihaan", currentMessage))
                    Toast.makeText(this@MainActivity, tr("متن کپی شد", "Copied", "تم النسخ"), Toast.LENGTH_SHORT).show()
                }
                true
            }
            content.addView(bubble, LinearLayout.LayoutParams(-1, -2).apply {
                width = (resources.displayMetrics.widthPixels * if (fromUser) 0.79f else 0.70f).toInt()
            })
            // Read the bubble's live text so copy works with streamed Kihaan replies.
            val copyAction = TextView(this).apply {
                text = tr("📑 کپی", "📑 Copy", "📑 نسخ")
                textSize = 11f
                typeface = bodyTypeface
                setTextColor(if (isDarkTheme) Color.rgb(143, 190, 235) else Color.rgb(40, 112, 177))
                gravity = Gravity.CENTER
                setPadding(dp(7), dp(2), dp(7), dp(2))
                isClickable = true
                isFocusable = true
                contentDescription = tr("کپی متن پیام در کلیپ‌بورد", "Copy message to clipboard", "نسخ الرسالة إلى الحافظة")
                setOnClickListener {
                    val currentMessage = bubble.text?.toString().orEmpty()
                    if (currentMessage.isNotBlank()) {
                        val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Kihaan", currentMessage))
                        Toast.makeText(this@MainActivity, tr("متن پیام در کلیپ‌بورد ذخیره شد.", "Message copied to clipboard.", "تم نسخ الرسالة إلى الحافظة."), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            if (fromUser) {
                val deliveryInfo = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutDirection = View.LAYOUT_DIRECTION_LTR
                    gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
                    setPadding(dp(4), dp(3), dp(3), 0)
                }
                deliveryInfo.addView(copyAction, LinearLayout.LayoutParams(-2, dp(26)))
                deliveryInfo.addView(TextView(this).apply {
                    val timeParts = java.util.Calendar.getInstance().let { cal ->
                        "%02d:%02d".format(java.util.Locale.US,
                            cal.get(java.util.Calendar.HOUR_OF_DAY),
                            cal.get(java.util.Calendar.MINUTE))
                    }
                    val persianDigits = charArrayOf('۰','۱','۲','۳','۴','۵','۶','۷','۸','۹')
                    text = buildString(timeParts.length) {
                        timeParts.forEach { ch ->
                            append(if (ch in '0'..'9') persianDigits[ch - '0'] else ch)
                        }
                    }
                    textDirection = View.TEXT_DIRECTION_RTL
                    textSize = 9f
                    setTextColor(Color.rgb(105, 125, 146))
                    typeface = bodyTypeface
                    gravity = Gravity.CENTER_VERTICAL
                }, LinearLayout.LayoutParams(-2, -2))
                deliveryInfo.addView(TextView(this).apply {
                    text = "✓✓"
                    textSize = 12f
                    setTextColor(Color.rgb(25, 190, 105))
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(5), 0, 0, 0)
                }, LinearLayout.LayoutParams(-2, -2))
                content.addView(deliveryInfo, LinearLayout.LayoutParams(-1, -2))
            } else {
                content.addView(copyAction, LinearLayout.LayoutParams(-2, dp(30)).apply {
                    gravity = Gravity.LEFT
                })
            }
            if (!fromUser) {
                block.addView(kihaanAvatar(34), LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                    marginEnd = dp(7)
                    gravity = Gravity.TOP
                })
            }
            block.addView(content, LinearLayout.LayoutParams(-2, -2))
            messages.addView(block, LinearLayout.LayoutParams(-1, -2))
            if (save) {
                history.add(message to fromUser)
                persistHistory()
            }
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
            return bubble
        }

        fun typeText(target: TextView, text: String, onDone: (() -> Unit)? = null) {
            val points = text.codePoints().toArray()
            var index = 0
            val handler = Handler(Looper.getMainLooper())
            val ticker = object : Runnable {
                override fun run() {
                    if (!showingQuickAccessPage || isFinishing) return
                    val next = minOf(index + 2, points.size)
                    if (next > index) {
                        target.append(String(points, index, next - index))
                        index = next
                        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
                    }
                    if (index < points.size) handler.postDelayed(this, 24L) else onDone?.invoke()
                }
            }
            handler.post(ticker)
        }

        fun showWelcome() {
            val welcome = tr(
                "سلام، من کیهانم! 🌱\nهمراه هوشمند شما برای درک بهتر قرآن کریم و شناخت معارف اسلامی.",
                "Peace be upon you! I am Kihaan, your companion for the Quran and Islamic knowledge. Ask about verses, translation, tafsir, prophets, Islamic history, supplications and religious rulings. I aim to distinguish established sources from uncertainty.",
                "السلام عليكم! أنا كيهان، رفيقك لفهم القرآن والمعارف الإسلامية. اسأل عن الآيات والترجمة والتفسير والأنبياء والتاريخ الإسلامي والأدعية والأحكام الشرعية."
            )
            val bubble = addMessage("", false, false) as TextView
            typeText(bubble, welcome) {
                history.add(welcome to false)
                persistHistory()
            }
        }

        fun showWillIntro() {
            val intro = tr(
                "به صفحهٔ وصیت‌نامه‌نویسی کیهان خوش آمدید. 🌿\nشما اکنون از امکان اختصاصی نوشتن وصیت‌نامه استفاده می‌کنید. در این بخش، کیهان قدم‌به‌قدم همراه شماست تا خواسته‌ها، حقوق دیگران، بدهی‌ها، امانت‌ها و موارد مهم زندگی‌تان را سامان دهید و در قالب پیش‌نویسی روشن ثبت کنید. متن نهایی قابل بازبینی و ویرایش خواهد بود و برای اطمینان از درستی شرعی و قانونی، بهتر است آن را با متخصص آگاه به شرایط محل زندگی‌تان بررسی کنید.\n\nآیا آماده‌اید برای خودتان یک وصیت‌نامه بنویسید و آن را همواره پیش خود داشته باشید؟ لطفاً «بله» یا «خیر» را بنویسید.",
                "Welcome to Kihaan’s will-writing page. You are using the dedicated will-writing feature. Kihaan will guide you step by step in organizing your wishes, responsibilities, debts, entrusted property and other important matters into an editable draft. The final document should be reviewed for religious and legal suitability in your location.\n\nAre you ready to write a will for yourself and keep it with you? Please answer “Yes” or “No.”",
                "أهلاً بك في صفحة كتابة الوصية لدى كيهان. أنت تستخدم الآن ميزة كتابة الوصية المخصصة. سيرافقك كيهان خطوة بخطوة لتنظيم رغباتك وحقوق الآخرين وديونك وأماناتك وسائر الأمور المهمة في مسودة واضحة قابلة للمراجعة والتعديل. وينبغي مراجعة النص للتأكد من ملاءمته الشرعية والقانونية في بلدك.\n\nهل أنت مستعد لكتابة وصية لنفسك والاحتفاظ بها معك؟ يرجى الإجابة بنعم أو لا."
            )
            val bubble = addMessage("", false, false) as TextView
            typeText(bubble, intro) {
                history.add(intro to false)
                persistHistory()
            }
        }

        fun showWillQuestionsIntro() {
            val intro = tr(
                "بسیار خوب. با هم مرحله‌به‌مرحله پیش می‌رویم. ابتدا درباره بدهی‌ها و طلب‌ها، امانت‌ها و حقوق دیگران صحبت می‌کنیم؛ سپس به امور عبادی انجام‌نشده، اموال و دارایی‌ها، افراد موردنظر، وصی و خواسته‌های شخصی و خانوادگی می‌رسیم. از کدام مورد شروع کنیم؟",
                "Great. We’ll proceed step by step, starting with debts, claims, entrusted property and others’ rights, then covering outstanding religious duties, assets, beneficiaries, the executor and personal or family wishes. Which would you like to begin with?",
                "حسنًا، سنتقدم معًا خطوة بخطوة. نبدأ بالديون والمستحقات والأمانات وحقوق الآخرين، ثم نتناول الواجبات الدينية غير المؤداة والممتلكات والموصي له والوصي والرغبات الشخصية والعائلية. بأي موضوع ترغب أن نبدأ؟"
            )
            val bubble = addMessage("", false, false) as TextView
            typeText(bubble, intro) {
                history.add(intro to false)
                persistHistory()
            }
        }

        var awaitingWillConfirmation = willWriting
        var welcomeStarted = false
        var waiting = false
        if (willWriting) {
            welcomeStarted = true
            showWillIntro()
        }
        fun refreshConnectionStatus() {
            val online = hasValidatedInternetConnection()
            if (!waiting || !online) {
                profileStatus.text = if (online) tr("آنلاین", "Online", "متصل") else tr("آفلاین", "Offline", "غير متصل")
                profileStatus.setTextColor(if (online) Color.rgb(55,139,94) else Color.rgb(190,65,65))
            }
            (statusDot.background as? GradientDrawable)?.setColor(
                if (online) Color.rgb(39,183,104) else Color.rgb(190,65,65)
            )
            if (online && !welcomeStarted && history.isEmpty() && showingQuickAccessPage && !isFinishing) {
                welcomeStarted = true
                if (willWriting) showWillIntro() else showWelcome()
            }
        }

        val prompts = listOf(
            tr("تفسیر آیه", "Explain a verse", "تفسير آية"),
            tr("داستان پیامبران", "Prophets' stories", "قصص الأنبياء"),
            tr("احکام نماز", "Prayer rulings", "أحكام الصلاة"),
            tr("فضیلت دعا", "Virtue of dua", "فضل الدعاء")
        )
        val starters = listOf(
            tr("لطفاً یک آیه از سوره حمد را تفسیر کن.", "Please explain a verse from Al-Fatiha.", "فسّر لي آية من سورة الفاتحة."),
            tr("یکی از داستان‌های قرآنی پیامبران را توضیح بده.", "Tell me a Quranic story about a prophet.", "اشرح لي قصة نبي من القرآن."),
            tr("شرایط و احکام صحیح بودن نماز چیست؟", "What are the conditions for a valid prayer?", "ما شروط صحة الصلاة؟"),
            tr("درباره جایگاه دعا در قرآن توضیح بده.", "Explain the place of supplication in the Quran.", "اشرح مكانة الدعاء في القرآن.")
        )

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(8), dp(6), dp(7), dp(6))
            background = rounded(Color.WHITE, 20, Color.rgb(179,205,232))
            elevation = 0f
            stateListAnimator = null
            translationZ = 0f
        }
        val input = EditText(this).apply {
            hint = if (willWriting) tr("موارد موردنظرت برای وصیت‌نامه را بنویس…", "Describe what you want included in your will…", "اكتب ما تريد تضمينه في وصيتك…") else tr("سؤال دینی یا قرآنی خود را بنویسید…", "Ask a Quranic or Islamic question…", "اكتب سؤالك القرآني أو الإسلامي…")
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
        val topicButton = label("📜", 25f, Color.BLACK, true).apply {
            gravity = Gravity.CENTER
            contentDescription = tr("نوشتن وصیت‌نامه", "Write a will", "كتابة وصية")
            background = ColorDrawable(Color.TRANSPARENT)
            isClickable = true
            isFocusable = true
        }
        topicButton.visibility = if (willWriting) View.GONE else View.VISIBLE
        topicButton.setOnClickListener { showSmartAssistantChat(true) }
        val send = label("➤", 19f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(8,83,163), Color.rgb(22,139,210))).apply { shape = GradientDrawable.OVAL }
            elevation = 0f
            isClickable = true
            isFocusable = true
        }
        // Swap the + and send button positions while keeping the message field centered.
        composer.addView(send, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(5) })
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        composer.addView(topicButton, LinearLayout.LayoutParams(dp(42), dp(42)))
        // Keep the composer inside the chat surface, anchored below the transcript.
        transcriptCard.addView(composer, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(8), dp(8), dp(8), dp(8))
        })

        // Android 11+ reports IME insets explicitly (including edge-to-edge Android 15);
        // older releases use ADJUST_RESIZE. Reserve that space so the composer stays above the keyboard.
        root.setOnApplyWindowInsetsListener { view, insets ->
            val imeBottom = if (Build.VERSION.SDK_INT >= 30 &&
                insets.isVisible(android.view.WindowInsets.Type.ime())) {
                insets.getInsets(android.view.WindowInsets.Type.ime()).bottom
            } else 0
            view.setPadding(0, 0, 0, imeBottom)
            insets
        }
        input.setOnFocusChangeListener { field, hasFocus ->
            if (hasFocus) field.postDelayed({
                val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                imm.showSoftInput(field, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
            }, 120L)
        }

        fun sendMessage() {
            val question = input.text.toString().trim()
            if (question.isBlank() || waiting) return
            if (willWriting && awaitingWillConfirmation) {
                val normalized = question.trim().lowercase()
                    .replace("ي", "ی").replace("ك", "ک")
                    .replace("‌", "").replace(" ", "")
                val yes = normalized in setOf("بله", "بلی", "آره", "اره", "yes", "y", "نعم")
                val no = normalized in setOf("خیر", "نه", "نخیر", "no", "n")
                if (!yes && !no) {
                    Toast.makeText(this, tr("لطفاً فقط «بله» یا «خیر» پاسخ دهید.", "Please answer “Yes” or “No.”", "يرجى الإجابة بنعم أو لا."), Toast.LENGTH_SHORT).show()
                    return
                }
                input.setText("")
                addMessage(question, true)
                awaitingWillConfirmation = false
                if (yes) {
                    showWillQuestionsIntro()
                } else {
                    Toast.makeText(this, tr("به گفت‌وگوی عادی کیهان بازمی‌گردید.", "Returning to the regular Kihaan chat.", "ستعود إلى محادثة كيهان العادية."), Toast.LENGTH_SHORT).show()
                    showSmartAssistantChat(false)
                }
                return
            }
            if (!hasValidatedInternetConnection()) {
                refreshConnectionStatus()
                Toast.makeText(this, tr("اتصال اینترنت برقرار نیست. پس از اتصال دوباره تلاش کنید.", "No internet connection. Please reconnect and try again.", "لا يوجد اتصال بالإنترنت. أعد الاتصال وحاول مجدداً."), Toast.LENGTH_SHORT).show()
                return
            }
            input.setText("")
            addMessage(question, true)
            waiting = true
            send.isEnabled = false
            send.alpha = 0.55f
            profileStatus.text = tr("در حال تایپ…", "Typing…", "يكتب الآن…")
            profileStatus.setTextColor(Color.rgb(207, 143, 45))

            Thread {
                var answer = ""
                try {
                    val endpoint = "https://kihaan-zadalmaad.zadalmaad-api.workers.dev/chat"
                    if (endpoint.isBlank()) {
                        throw IllegalStateException("KIHAAN_BACKEND_NOT_CONFIGURED")
                    }
                    val payload = JSONObject().put("messages", org.json.JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content",
                            "دستور قطعی زبان: تمام پاسخ‌های تو در همه گفتگوهای کیهان، بدون توجه به زبان تنظیم‌شدهٔ رابط برنامه، باید فقط به زبان فارسی روان و طبیعی و با خط فارسی باشند. هرگز به انگلیسی، چینی، عربی یا زبان دیگری پاسخ نده. از واژه‌ها و جمله‌های انگلیسی، چینی، حروف و نویسه‌های چینی، و متن چندزبانه استفاده نکن. اصطلاحات تخصصی و نام‌های خارجی را تا جای ممکن به فارسی توضیح بده یا آوانویسی کن. اگر کاربر به زبان دیگری نوشت، منظورش را بفهم اما پاسخ را فارسی بده. این قاعده برای همه موضوعات و تمام مراحل گفتگو لازم‌الاجراست."))
                        if (willWriting) put(JSONObject().put("role", "system").put("content",
                            "در این حالت فقط در زمینه تنظیم وصیت‌نامه کمک کن و تمام گفتگو و متن وصیت‌نامه را فارسی بنویس. درباره بدهی‌ها، امانت‌ها، دارایی‌ها، افراد تحت تکفل، حقوق دیگران، امور عبادی، خواسته‌های خیریه، وصی، حوزه قضایی و مذهب فقهی سؤال‌های روشن بپرس. اطلاعات شخصی یا حقوقی را حدس نزن و اعتبار قانونی را تضمین نکن. ادعا نکن نوشتن وصیت‌نامه برای همه مسلمانان در هر سن و شرایطی مطلقاً واجب یا مستحب است. توضیح بده احکام فقهی و قوانین ارث کشورها متفاوت‌اند؛ بدهی و امانت را از وصیت تبرعی جدا کن و بازبینی متخصص حقوقی و دینی محل را توصیه کن. در پایان متن وصیت‌نامه‌ای روشن و قابل ویرایش با جای خالی برای اطلاعات نامشخص تهیه کن و بگو دریافت پی‌دی‌اف یا متن گفتگو از منوی سه‌نقطه ممکن است."))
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
                            answer = "سرویس کیهان موقتاً در دسترس نیست. کمی بعد دوباره تلاش کنید."
                        } else {
                            answer = json.optString("reply", "")
                            if (answer.isBlank()) answer = "پاسخی دریافت نشد. لطفاً دوباره تلاش کنید."
                        }
                    } finally { connection.disconnect() }
                } catch (e: Exception) {
                    answer = if (e.message == "KIHAAN_BACKEND_NOT_CONFIGURED")
                        "اتصال امن هوش مصنوعی هنوز راه‌اندازی نشده است. پس از راه‌اندازی سرور کیهان، این بخش فعال می‌شود."
                    else {
                        "ارتباط با کیهان موقتاً برقرار نشد. لطفاً کمی بعد دوباره تلاش کنید."
                    }
                }
                answer = sanitizePersianAssistantAnswer(answer)
                runOnUiThread {
                    if (answer.isNotBlank() && showingQuickAccessPage && !isFinishing) {
                        val answerBlock = addMessage("", false, false)
                        val answerBubble = answerBlock as? TextView
                        if (answerBubble == null) {
                            history.add(answer to false)
                            persistHistory()
                            waiting = false
                            send.isEnabled = true
                            send.alpha = 1f
                            refreshConnectionStatus()
                        } else {
                            val codePoints = answer.codePoints().toArray()
                            var cursor = 0
                            val typewriterHandler = Handler(Looper.getMainLooper())
                            val typewriter = object : Runnable {
                                override fun run() {
                                    if (!showingQuickAccessPage || isFinishing) return
                                    val end = minOf(cursor + 2, codePoints.size)
                                    if (end > cursor) {
                                        answerBubble.append(String(codePoints, cursor, end - cursor))
                                        cursor = end
                                        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
                                    }
                                    if (cursor < codePoints.size) {
                                        typewriterHandler.postDelayed(this, 22L)
                                    } else {
                                        history.add(answer to false)
                                        persistHistory()
                                        waiting = false
                                        send.isEnabled = true
                                        send.alpha = 1f
                                        refreshConnectionStatus()
                                    }
                                }
                            }
                            typewriterHandler.post(typewriter)
                        }
                    } else {
                        waiting = false
                        send.isEnabled = true
                        send.alpha = 1f
                        refreshConnectionStatus()
                    }
                }
            }.start()
        }
        send.setOnClickListener { sendMessage() }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) { sendMessage(); true } else false
        }


        setContentView(root)

        val connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        kihaanConnectivityCallback?.let { oldCallback ->
            try { connectivityManager.unregisterNetworkCallback(oldCallback) } catch (_: Exception) { }
        }
        val networkCallback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                runOnUiThread { if (showingQuickAccessPage && !isFinishing) refreshConnectionStatus() }
            }
            override fun onLost(network: android.net.Network) {
                runOnUiThread { if (showingQuickAccessPage && !isFinishing) refreshConnectionStatus() }
            }
            override fun onCapabilitiesChanged(network: android.net.Network, networkCapabilities: android.net.NetworkCapabilities) {
                runOnUiThread { if (showingQuickAccessPage && !isFinishing) refreshConnectionStatus() }
            }
        }
        kihaanConnectivityCallback = networkCallback
        try {
            if (Build.VERSION.SDK_INT >= 24) connectivityManager.registerDefaultNetworkCallback(networkCallback)
        } catch (_: Exception) { }
        refreshConnectionStatus()
        Handler(Looper.getMainLooper()).postDelayed({
            if (showingQuickAccessPage && !isFinishing && history.isEmpty() && hasValidatedInternetConnection() && !welcomeStarted) {
                welcomeStarted = true
                if (willWriting) showWillIntro() else showWelcome()
            }
        }, 1000L)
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
    // Version 0.3.90: notification day badge sizes are 90 (one digit) and 75 (two digits).
    // Release notes are available in Persian, English, and Arabic.
    private fun releaseNotesFor(version: String): String = when (version) {
        "0.4.4" -> tr(
            """• حذف قاب‌ها و پس‌زمینه‌های دایره‌ای دور آیکون کرهٔ زمین و زنگوله در هدر صفحهٔ اصلی؛ نمایش هر دو آیکون با طرح سفید یکدست و هماهنگ با هدر آبی
• حفظ اندازه، جایگاه، عملکرد تغییر زبان و باز شدن صفحهٔ اطلاعیه‌ها؛ نشان قرمز اطلاعیه‌های خوانده‌نشده نیز حفظ شده است""",
            """• Removed the circular frames and backgrounds around the globe and bell icons in the home-screen header; both icons now use clean white artwork coordinated with the blue header
• Preserved their size, placement, language-switching and announcements actions, as well as the red unread-announcements badge""",
            """• إزالة الإطارات والخلفيات الدائرية حول أيقونتي الكرة الأرضية والجرس في ترويسة الصفحة الرئيسية، وعرضهما باللون الأبيض بما يتناسق مع الترويسة الزرقاء
• الحفاظ على الحجم والموضع ووظيفة تغيير اللغة وفتح الإعلانات، مع الإبقاء على الشارة الحمراء للإعلانات غير المقروءة"""
        )
        "0.4.3" -> tr(
            """• کاهش بسیار بیشتر فاصلهٔ عمودی تاریخ قمری از تاریخ شمسی در خانه‌های تقویم و جمع‌وجورتر شدن نمایشگر دو تاریخ
• بازطراحی نشان روز جاری به مستطیل گوشه‌گرد آبی با جلوهٔ گرادیانی، حاشیهٔ روشن و برجستگی؛ پوشش هم‌زمان عدد شمسی و قمری
• اصلاح نگارش عبارت‌های «گنجینهٔ زادالمعاد» و «مراقبهٔ اعمال» با همزهٔ اضافه""",
            """• Further reduced the vertical gap between the Solar Hijri and lunar dates in calendar cells for a more compact display
• Redesigned the current-day marker as a rounded blue gradient rectangle with a light border and raised effect, enclosing both date numbers
• Corrected the Persian ezafe spelling in the “Zad Al-Ma'ad Treasury” and “Daily Reflection” labels""",
            """• تقليل المسافة العمودية بين التاريخ الهجري الشمسي والتاريخ القمري بدرجة أكبر في خلايا التقويم
• إعادة تصميم مؤشر اليوم الحالي كمستطيل أزرق متدرج بحواف دائرية وإطار فاتح وتأثير بارز، يضم رقمي التاريخين
• تصحيح كتابة الإضافة في عبارتي «خزانة زاد المعاد» و«مراقبة الأعمال»"""
        )
        "0.4.2" -> tr(
            """• نمایش تاریخ هجری قمری در زیر عدد روز شمسی با فاصلهٔ کمتر و چیدمان عمودی در خانه‌های تقویم
• حذف عنوان و دکمهٔ بازگشت از بالای صفحهٔ بازی؛ حفظ تصویر، توضیحات، نوار پیمایش و عملکرد بازی
• حفظ تغییرات تقویم نسخهٔ ۰٫۴٫۱ و سایر قابلیت‌های نسخهٔ پیشین""",
            """• Displayed the Hijri date directly below the Solar Hijri day number with tighter vertical spacing in calendar cells
• Removed the title and back button from the top of the Games page while preserving its artwork, description, navigation bar, and game functionality
• Retained the version 0.4.1 calendar improvements and all other previous features""",
            """• عرض التاريخ الهجري أسفل رقم اليوم الهجري الشمسي مباشرةً مع تقليل المسافة وترتيب عمودي في خلايا التقويم
• إزالة العنوان وزر الرجوع من أعلى صفحة الألعاب مع الحفاظ على الصورة والوصف وشريط التنقل ووظائف اللعبة
• الحفاظ على تحسينات التقويم في الإصدار 0.4.1 وسائر ميزات الإصدار السابق"""
        )
        "0.3.96" -> tr(
            """• تثبیت کارت دستیار هوشمند کیهان با ظاهر اصلی نسخهٔ ۰٫۳٫۹۳؛ حفظ تصویر ربات، نشان وضعیت و متن معرفی
• حفظ تغییرات تازهٔ صفحهٔ اصلی و نوار آیهٔ قرآن همراه با ترجمه
• یکپارچه‌سازی اصلاحات اخیر رابط کاربری در نسخهٔ جدید""",
            """• Restored the Kihaan assistant card to its original version 0.3.93 appearance, preserving the robot artwork, status indicator, and introductory text
• Preserved the latest home-screen and Quran verse ticker updates, including the translation
• Consolidated the recent interface refinements in this release""",
            """• إعادة بطاقة مساعد كيهان إلى مظهرها الأصلي في الإصدار 0.3.93 مع الحفاظ على صورة الروبوت ومؤشر الحالة والنص التعريفي
• الحفاظ على تحديثات الصفحة الرئيسية وشريط الآية القرآنية مع الترجمة
• دمج تحسينات الواجهة الأخيرة في هذا الإصدار"""
        )
        "0.3.95" -> tr(
            """• بازگرداندن کارت اختصاصی دستیار هوشمند کیهان به صفحهٔ اصلی همراه با تصویر ربات و حفظ عنوان و نوشته‌های قبلی
• طراحی دوبارهٔ کارت کیهان با ظاهر مستقل و حرفه‌ای؛ لمس کارت، گفت‌وگوی کیهان را باز می‌کند
• اصلاح شمارهٔ آیه در نوار «آیه امروز» برای نمایش ارقام فارسی (۱۲۳۴۵۶۷۸۹۰) به‌جای ارقام لاتین""",
            """• Restored the dedicated Kihaan assistant card on the home screen, including its robot artwork and original title and copy
• Redesigned the card with a distinct premium appearance; tapping it opens Kihaan chat
• Fixed the daily-verse reference to use Persian digits (۱۲۳۴۵۶۷۸۹۰) instead of Western digits""",
            """• استعادة بطاقة مساعد كيهان المخصصة في الصفحة الرئيسية مع صورة الروبوت والعنوان والنصوص الأصلية
• إعادة تصميم البطاقة بمظهر مستقل واحترافي، مع فتح محادثة كيهان عند لمسها
• تصحيح رقم الآية في شريط «آية اليوم» لعرض الأرقام الفارسية (۱۲۳۴۵۶۷۸۹۰) بدلاً من الأرقام الغربية"""
        )
        "0.3.93" -> tr(
            """• بازطراحی سربرگ صفحهٔ ادعیه و زیارات با عنوان «ادعیه و زیارات» و زیرعنوان «نجوای دل»
• بازطراحی سربرگ صفحهٔ احکام و عبادات با الگوی یکسان هدر مراقبه اعمال و زیرعنوان «سیر الی الله»
• تفکیک ساختار هدر و بدنهٔ دو صفحه در توابع مستقل، با حفظ محتوای دعاها، جست‌وجو و فصل‌ها""",
            """• Redesigned the Prayers & Ziyarat header with the subtitle “Whispers of the Heart”
• Redesigned the Rulings & Worship header to match the Daily Self-Reflection header, with the subtitle “The Journey to God”
• Separated the header and body structures into dedicated functions while preserving prayers, search, and chapter content""",
            """• إعادة تصميم ترويسة صفحة الأدعية والزيارات مع العنوان الفرعي «همسات القلب»
• إعادة تصميم ترويسة صفحة الأحكام والعبادات لتطابق ترويسة مراقبة الأعمال، مع العنوان الفرعي «السير إلى الله»
• فصل بنية الترويسة والمحتوى في دوال مستقلة مع الحفاظ على الأدعية والبحث والفصول"""
        )
        "0.3.84" -> tr(
            "• نسخهٔ ۰٫۳٫۸۴ بر پایهٔ نسخهٔ ۰٫۳٫۷۸ ساخته شده است",
            "• Version 0.3.84 is based on version 0.3.78",
            "• الإصدار 0.3.84 مبني على الإصدار 0.3.78"
        )
        "0.3.89" -> tr(
            "• به‌روزرسانی آیکون برنامه و تنظیم اندازه و حاشیهٔ آن برای نمایش استانداردتر در صفحهٔ اصلی گوشی\n• تنظیم اندازهٔ عدد داخل دایرهٔ اعلان اندروید: عدد تک‌رقمی ۹۰ و عدد دورقمی ۷۵",
            "• Updated the app launcher icon and adjusted its size and inset for a more standard home-screen appearance\n• Set the Android notification circle number size to 90 for single-digit days and 75 for two-digit days",
            "• تحديث أيقونة التطبيق وضبط حجمها وهوامشها لتظهر بشكل أكثر توافقاً على الشاشة الرئيسية\n• ضبط حجم رقم دائرة إشعار أندرويد إلى ٩٠ للأرقام الأحادية و٧٥ للأرقام الثنائية"
        )
        "0.3.92" -> tr(
            """• تکمیل مناسبت‌های تقویم آفلاین برای دی ۱۴۰۵ و بهمن تا اسفند ۱۴۰۵ و فروردین تا تیر ۱۴۰۶
• افزودن مناسبت‌های ملی، مذهبی، تاریخی، فرهنگی و جهانی در تاریخ‌های مربوط و حفظ رویدادهای قبلی تقویم
• به‌روزرسانی محتوای تقویم بر پایهٔ نسخهٔ ۰٫۳٫۹۱""",
            """• Completed the offline calendar events for Dey 1405, Bahman–Esfand 1405, and Farvardin–Tir 1406
• Added national, religious, historical, cultural, and international observances on their corresponding dates while preserving existing events
• Updated calendar content based on version 0.3.91""",
            """• استكمال مناسبات التقويم دون اتصال لشهر دي ١٤٠٥ ومن بهمن إلى اسفند ١٤٠٥ ومن فروردين إلى تير ١٤٠٦
• إضافة المناسبات الوطنية والدينية والتاريخية والثقافية والعالمية في تواريخها مع الحفاظ على الأحداث السابقة
• تحديث محتوى التقويم استناداً إلى الإصدار 0.3.91"""
        )
        "0.3.90" -> tr(
            "• تنظیم اندازهٔ عدد داخل دایرهٔ اعلان اندروید: عدد تک‌رقمی ۹۰ و عدد دورقمی ۷۵\n• حفظ و نمایش متن تغییرات نسخه به زبان فارسی، انگلیسی و عربی",
            "• Set the Android notification circle number size to 90 for single-digit days and 75 for two-digit days\n• Added localized release notes in Persian, English, and Arabic",
            "• ضبط حجم رقم دائرة إشعار أندرويد إلى ٩٠ للأرقام الأحادية و٧٥ للأرقام الثنائية\n• إضافة ملاحظات الإصدار باللغات الفارسية والإنجليزية والعربية"
        )
        "0.3.75" -> tr(
            "• کاهش فاصلهٔ بالای سربرگ صفحهٔ مراقبه اعمال از ۲۰dp به ۱۸dp",
            "• Reduced the top padding of the Muraqabe Amaal header from 20dp to 18dp",
            "• تقليل المسافة العلوية لترويسة صفحة مراقبة الأعمال من ٢٠dp إلى ١٨dp"
        )
        "0.3.74" -> tr(
            "• کاهش فاصلهٔ بالای محتوای سربرگ صفحهٔ مراقبه اعمال از ۲۲dp به ۲۰dp",
            "• Reduced the top content padding in the Muraqabe Amaal header from 22dp to 20dp",
            "• تقليل المسافة العلوية لمحتوى ترويسة مراقبة الأعمال من ٢٢dp إلى ٢٠dp"
        )
        "0.3.73" -> tr(
            """• اصلاح عملکرد کپی پاسخ‌های کیهان برای کپی متن کامل و به‌روز پیام
• انتقال گزینهٔ کپی پیام‌های کاربر به کنار ساعت و استفاده از نماد 📑
• حذف سایه از کادرهای پیام و نوار نوشتن کیهان
• بازگرداندن سربرگ مراقبه اعمال به طرح قبلی همراه با حفظ زیرعنوان""",
            """• Fixed Kihaan reply copying to use the complete, current message text
• Moved the user-message copy action beside the timestamp and changed its icon to 📑
• Removed shadows from Kihaan message cards and composer
• Restored the previous Muraqabe Amaal header while retaining its subtitle""",
            """• إصلاح نسخ ردود كيهان لاستخدام النص الكامل والمحدّث للرسالة
• نقل خيار نسخ رسائل المستخدم بجانب الوقت وتغيير رمزه إلى 📑
• إزالة الظلال من بطاقات الرسائل وشريط الكتابة في كيهان
• استعادة الترويسة السابقة لمراقبة الأعمال مع الإبقاء على العنوان الفرعي"""
        )
        "0.3.71" -> tr(
            """• بازطراحی پیام آغازین حالت وصیت‌نامه: خوش‌آمدگویی روشن و توضیح درباره استفاده از امکان اختصاصی وصیت‌نامه‌نویسی
• افزودن پرسش تأیید آمادگی برای نوشتن و نگهداری وصیت‌نامه
• با پاسخ «بله»، راهنمای مرحله‌ای وصیت‌نامه آغاز می‌شود و با پاسخ «خیر»، کاربر به گفت‌وگوی عادی کیهان بازمی‌گردد""",
            """• Updated the will-writing welcome message to clearly explain the dedicated feature
• Added an explicit readiness confirmation before drafting a will
• “Yes” starts the guided will-writing flow; “No” returns to the regular Kihaan chat""",
            """• تحديث رسالة الترحيب في وضع كتابة الوصية لتوضيح الميزة المخصصة
• إضافة سؤال صريح للتأكد من الاستعداد قبل كتابة الوصية
• تؤدي إجابة «نعم» إلى بدء الخطوات الإرشادية، بينما تعيد إجابة «لا» المستخدم إلى محادثة كيهان العادية"""
        )
        "0.3.70" -> tr(
            """• الزام همهٔ پاسخ‌های کیهان به زبان فارسی روان و خط فارسی؛ جلوگیری از پاسخ‌های انگلیسی، چینی و چندزبانه
• افزودن حالت اختصاصی نگارش وصیت‌نامه با راهنمای آغازین، پرسش‌های مرحله‌ای و دستورهای ویژه برای تهیهٔ متن قابل ویرایش
• جایگزینی نشان ورود به نگارش وصیت‌نامه با نماد 📜 و افزودن امکان اشتراک‌گذاری متن گفتگو و پایان حالت وصیت‌نامه از منوی سه‌نقطه
• حفظ بهبودهای نسخهٔ پیشین، از جمله حذف نشان تزئینی از فهرست صفحات و جزءهای قرآن""",
            """• Enforced fluent Persian-only replies in all Kihaan conversations, preventing English, Chinese, and mixed-language responses
• Added a dedicated will-writing mode with an introduction, guided questions, and focused instructions for an editable draft
• Replaced the will-writing entry icon with 📜 and added chat-text sharing and a finish-mode action in the overflow menu
• Retained the previous release improvements, including removal of decorative marks from Quran page and Juz indexes""",
            """• فرض الردود بالفارسية الواضحة في جميع محادثات كيهان ومنع الردود الإنجليزية والصينية ومتعددة اللغات
• إضافة وضع مخصص لكتابة الوصية مع مقدمة وأسئلة إرشادية وتعليمات لإعداد مسودة قابلة للتحرير
• استبدال رمز الدخول إلى كتابة الوصية بالرمز 📜 وإضافة مشاركة نص المحادثة وإنهاء الوضع من قائمة المزيد
• الحفاظ على تحسينات الإصدار السابق، ومنها إزالة الزخارف من فهرس صفحات القرآن والأجزاء"""
        )
        "0.3.69" -> tr(
            """• حذف نشان تزئینی طلایی بالای پنجره‌های «فهرست صفحات قرآن» و «فهرست جزءهای قرآن»
• حفظ عنوان‌ها، رنگ‌بندی و سایر اجزای پنجره‌های انتخاب صفحات و جزءها""",
            """• Removed the decorative gold emblem from the Quran page index and Juz index dialogs
• Preserved the dialog titles, colors, and remaining selection UI""",
            """• إزالة الزخرفة الذهبية أعلى نافذتي فهرس صفحات القرآن وفهرس الأجزاء
• الإبقاء على العناوين والألوان وبقية عناصر واجهة الاختيار"""
        )
        "0.3.68" -> tr(
            """• حذف کامل نمایش تاریخ از صفحهٔ گفت‌وگوی کیهان
• انتقال گزینه‌های گفت‌وگو و دریافت PDF به منوی سه‌نقطه و جایگزینی دکمهٔ + با انتخابگر ایموجی شامل ایموجی‌های درخواستی
• بازگرداندن نوار وضعیت و نوار پیمایش به پس‌زمینهٔ سفید با آیکون‌های تیرهٔ پیش‌فرض""",
            """• Removed the date display from Kihaan chat
• Moved chat actions and PDF export to the overflow menu; replaced the plus button with the requested emoji picker
• Restored white status and navigation bars with default dark system icons""",
            """• إزالة عرض التاريخ من محادثة كيهان
• نقل خيارات المحادثة وتصدير PDF إلى قائمة المزيد واستبدال زر الإضافة بمنتقي الرموز التعبيرية المطلوبة
• إعادة شريطي الحالة والتنقل إلى الخلفية البيضاء مع الأيقونات الداكنة الافتراضية"""
        )
        "0.3.67" -> tr(
            "افزایش جزئی اندازه فونت ساحل در پیام‌های گفت‌وگو و تنظیم اندازه نشانگر وضعیت آنلاین/آفلاین کیهان روی ۹dp با حفظ اندازه متن ۱۲sp.",
            "Slightly increased Sahel chat message text size and refined Kihaan online/offline status indicator to 9dp while keeping its label at 12sp.",
            "زيادة طفيفة لحجم خط ساحل في رسائل المحادثة وضبط مؤشر حالة كيهان إلى 9dp مع الحفاظ على حجم النص 12sp."
        )
        "0.3.66" -> tr(
            """• اصلاح نمایش تاریخ شمسی صفحهٔ گفت‌وگوی کیهان به ترتیب سال/ماه/روز
• تثبیت عنوان پروفایل کیهان به‌صورت «کیهان | دستیار هوشمند» همراه با نشان تأیید آبی""",
            """• Corrected the Persian date in Kihaan chat to display as year/month/day
• Set the Kihaan profile title to “Kihaan | Smart Assistant” with its blue verified badge""",
            """• تصحيح عرض التاريخ الفارسي في محادثة كيهان بترتيب السنة/الشهر/اليوم
• تثبيت عنوان ملف كيهان مع شارة التوثيق الزرقاء"""
        )
        "0.3.65" -> tr(
            """• اصلاح ترتیب نمایش تاریخ شمسی زیر پروفایل کیهان به‌صورت روز/ماه/سال و راست‌به‌چپ
• تبدیل دکمهٔ ارسال پیام در نوار تایپ کیهان از حالت مربع‌مانند به دایرهٔ کامل""",
            """• Corrected the Persian date below Kihaan’s profile to display right-to-left as day/month/year
• Changed Kihaan’s message-send button in the composer from a square-like shape to a perfect circle""",
            """• تصحيح ترتيب عرض التاريخ الفارسي أسفل ملف كيهان ليكون من اليمين إلى اليسار: اليوم/الشهر/السنة
• تحويل زر إرسال الرسائل في شريط الكتابة إلى دائرة كاملة بدلاً من الشكل المربع"""
        )
        "0.3.64" -> tr(
            """• نمایش ساعت ارسال پیام‌های کاربر در صفحهٔ چت کیهان همراه با دو تیک سبز در زیر پیام
• تبدیل دکمهٔ گزینهٔ سند در نوار تایپ کیهان به شکل دایره‌ای
• بهبود چینش و راست‌چین‌سازی عنوان و وضعیت کیهان در نوار پروفایل و نمایش تاریخ روز در کادر مستقل زیر پروفایل""",
            """• Added the sent-message time and two green check marks below user messages in Kihaan chat
• Changed Kihaan’s document-options button in the composer to a circular shape
• Refined the Kihaan profile header alignment and added a separate date display below the profile""",
            """• إضافة وقت إرسال رسائل المستخدم وعلامتي صح خضراوين أسفل الرسائل في محادثة كيهان
• تحويل زر خيارات المستند في شريط الكتابة إلى شكل دائري
• تحسين محاذاة ترويسة ملف كيهان وإضافة عرض مستقل للتاريخ أسفل الملف الشخصي"""
        )
        "0.3.58" -> tr(
            """• بهبود نمایش کامل و خوانای وضعیت آنلاین و آفلاین کیهان در نوار پروفایل""",
            """• Improved the full, readable display of Kihaan’s online and offline status in the profile bar""",
            """• تحسين عرض حالتي الاتصال وغير الاتصال لكيهان بشكل كامل وواضح في شريط الملف الشخصي"""
        )
        "0.3.57" -> tr(
            """• نمایش وضعیت آنلاین یا آفلاین کیهان بر اساس اتصال واقعی اینترنت، از طریق وای‌فای یا دادهٔ همراه
• نمایش پیام خوشامدگویی فقط پس از برقرار شدن اتصال اینترنت
• جلوگیری از ارسال پرسش هنگام قطع بودن اینترنت و به‌روزرسانی خودکار وضعیت با تغییر اتصال""",
            """• Kihaan’s online/offline status now reflects validated internet connectivity over Wi-Fi or mobile data
• The welcome message appears only after an internet connection is established
• Sending is blocked while offline, and the status updates automatically when connectivity changes""",
            """• أصبح عرض حالة كيهان متصلاً أو غير متصل يعتمد على اتصال الإنترنت الفعلي عبر الواي فاي أو بيانات الهاتف
• لا تظهر رسالة الترحيب إلا بعد توفر اتصال بالإنترنت
• منع إرسال الأسئلة عند انقطاع الإنترنت وتحديث الحالة تلقائياً عند تغير الاتصال"""
        )
        "0.3.56" -> tr(
            """• اصلاح جایگاه پیام‌ها: پیام‌های کیهان در سمت چپ و پیام‌های شما در سمت راست
• نمایش وضعیت «در حال تایپ…» در پروفایل کیهان به‌جای پیام جداگانه
• سفید شدن پس‌زمینهٔ گفت‌وگو و نوار نوشتن
• اصلاح نمایش متن خوش‌آمدگویی و بهبود نگارش پاسخ‌ها""",
            """• Corrected chat alignment: Kihaan on the left and user messages on the right
• Moved the typing indicator into Kihaan’s profile
• Set the chat and composer backgrounds to white
• Fixed the welcome message line break and improved answer wording""",
            """• تصحيح مواضع الرسائل: كيهان على اليسار ورسائل المستخدم على اليمين
• نقل مؤشر الكتابة إلى ملف كيهان الشخصي
• جعل خلفية المحادثة وشريط الكتابة باللون الأبيض
• إصلاح فاصل سطر الترحيب وتحسين صياغة الإجابات"""
        )
                "0.3.54" -> tr(
            """• اصلاح نمایش آیات قرآن در کارت «آیه امروز» برای جلوگیری از بریده‌شدن حرکات و نشانه‌های بالای حروف
• حذف قاب دایره‌ای اطراف فلش کارت دستیار هوشمند و چرخاندن فلش به سمت چپ""",
            """• Fixed clipped Arabic diacritics in the home-screen Verse of the Day card
• Removed the circular outline around the Smart Assistant card chevron and rotated the chevron to point left""",
            """• إصلاح عرض الحركات والتشكيل العربي في بطاقة آية اليوم ومنع اقتطاعها
• إزالة الإطار الدائري حول سهم بطاقة المساعد الذكي وتدويره ليشير إلى اليسار"""
        )
"0.3.53" -> tr(
            """• نمایش پیام اطلاع‌رسانی پیش از ورود به آموزش روخوانی و روان‌خوانی؛ یادآوری ضرورت اتصال گوشی به اینترنت برای مشاهده و پخش درس‌ها
• تغییر عنوان بخش «دسترسی سریع» در صفحهٔ اصلی به «گنجینه زادالمعاد»
• بهبود تجربهٔ دورهٔ آموزشی ۱۹ جلسه‌ای: نمایش درس در قاب اختصاصی، دسترسی به جلسهٔ قبل و بعد، و امکان مرور فهرست جلسات
• ذخیرهٔ آخرین جلسهٔ مشاهده‌شده، وضعیت تکمیل هر جلسه و یادداشت اختصاصی جلسات برای مراجعات بعدی
• بهبود نمایش صفحهٔ آموزش با انیمیشن ورود و ظاهر منظم‌تر کارت‌های جلسات
• اصلاح مسیر بازگشت اندروید در بخش آموزش؛ بازگشت از درس به فهرست جلسات و سپس به صفحهٔ قرآن
• بهبود پنل قرآن: عرض ۷۰ درصدی، گوشه‌های راست گرد و امکان بستن پنل با حرکت انگشت از راست به چپ
• ارتقای ظاهر فلش تنظیمات نمایش قرآن و انیمیشن باز و بسته شدن زیرمنو
• بهبود کارت ورود دستیار هوشمند و گسترش فضای صفحهٔ گفت‌وگو برای نمایش تمام‌صفحه""",
            """• Added an internet-connection notice before entering Quran reading and fluency lessons
• Renamed “Quick Access” on the home screen to “ZadAlmaad Treasury”
• Improved the 19-lesson course with a dedicated lesson display, previous/next navigation and an interactive lesson list
• Saved the last viewed lesson, each lesson's completion status and its personal notes
• Refined the learning page with an entrance animation and cleaner lesson cards
• Improved Android back navigation: lesson to lesson list, then to the Quran page
• Refined the Quran drawer with 70% screen width, rounded right corners and right-to-left swipe-to-close
• Polished the Quran display-settings chevron and submenu animation
• Improved the Smart Assistant entry card and expanded the chat screen to a full-screen layout""",
            """• إضافة تنبيه بضرورة الاتصال بالإنترنت قبل الدخول إلى دروس القراءة الصحيحة والطلاقة
• تغيير اسم «الوصول السريع» في الصفحة الرئيسية إلى «كنز زاد المعاد»
• تحسين الدورة التعليمية المكوّنة من ١٩ درساً، مع عرض مخصص للدرس والتنقل بين الدروس السابقة واللاحقة وقائمة تفاعلية
• حفظ آخر درس تمت مشاهدته وحالة إكمال كل درس وملاحظاته الخاصة
• تحسين صفحة التعليم بحركة دخول وبطاقات دروس أكثر ترتيباً
• تحسين زر الرجوع في أندرويد للانتقال من الدرس إلى قائمة الدروس ثم إلى صفحة القرآن
• تحسين لوحة القرآن بعرض ٧٠٪ وزوايا يمنى مستديرة وإمكانية إغلاقها بالسحب من اليمين إلى اليسار
• تحسين سهم إعدادات عرض القرآن وحركة القائمة الفرعية
• تطوير بطاقة المساعد الذكي وتوسيع شاشة المحادثة لتظهر بملء الشاشة"""
        )
        "0.2.94" -> tr(
            "• تغییر جهت حرکت پیوستهٔ آیهٔ روز در صفحهٔ اصلی از چپ به راست",
            "• Changed the continuous daily verse ticker direction to move from left to right on the home screen",
            "• تغيير اتجاه الحركة المستمرة لآية اليوم في الصفحة الرئيسية من اليسار إلى اليمين"
        )
        "0.2.93" -> tr(
            "• بازگرداندن حرکت پیوسته و منظم آیهٔ روز در صفحهٔ اصلی\n• حذف خط‌های رنگی تزئینی از کارت‌های دسترسی سریع\n• افزودن چشمک‌زدن دوره‌ای به نشانگر همراه هوشمند و جایگزینی مثلث دکمه با علامت >",
            "• Restored the steady scrolling daily verse on the home screen\n• Removed decorative colored bars from quick-access cards\n• Added periodic blinking to the AI companion indicator and replaced its triangular action glyph with >",
            "• استعادة الحركة المنتظمة والمستمرة لآية اليوم في الصفحة الرئيسية\n• إزالة الخطوط الملونة الزخرفية من بطاقات الوصول السريع\n• إضافة وميض دوري لمؤشر المرافق الذكي واستبدال رمز المثلث بعلامة >"
        )
        "0.2.92" -> tr(
            "• یکپارچه‌سازی پایهٔ طراحی و هماهنگ‌سازی رنگ‌ها و سطوح صفحات\n• بهبود چیدمان صفحهٔ اصلی و کارت‌های دسترسی سریع\n• بهبود خوانایی قرآن، ادعیه و صفحات تقویم، ذکرشمار، تنظیمات و دربارهٔ برنامه",
            "• Introduced a shared design-system foundation and more consistent colors and surfaces\n• Refined the home layout and quick-access cards\n• Improved readability and visual consistency across Quran, prayers, calendar, dhikr counter, settings, and about screens",
            "• إضافة أساس موحّد لنظام التصميم وتحسين اتساق الألوان والأسطح\n• تحسين تخطيط الصفحة الرئيسية وبطاقات الوصول السريع\n• تحسين سهولة القراءة والاتساق البصري في القرآن والأدعية والتقويم وعداد الذكر والإعدادات وصفحة حول التطبيق"
        )
        "0.2.91" -> tr(
            "• اصلاح نمایش خودکار پنجرهٔ تغییرات پس از نصب نسخهٔ جدید؛ نسخه فقط پس از تأیید کاربر به‌عنوان مشاهده‌شده ثبت می‌شود\\n• ثبت اصلاحات صفحهٔ مراقبه اعمال: حذف توضیح اضافی از کادر آبی مرور صادقانه و کوچک‌سازی عنوان دفترچه برای نمایش در یک سطر\\n• بهبودهای نهایی رابط کاربری و پایداری انتشار",
            "• Fixed automatic release-note display after installing a new version; a version is marked as seen only after user acknowledgement\\n• Documented Muraqabe Amaal refinements: removed extra text from the blue honest-review card and reduced the journal heading to a single line\\n• Final interface and release-stability improvements",
            "• إصلاح عرض ملاحظات الإصدار تلقائياً بعد تثبيت إصدار جديد؛ لا يُسجّل الإصدار كمقروء إلا بعد تأكيد المستخدم\\n• توثيق تحسينات مراقبة الأعمال: إزالة النص الإضافي من البطاقة الزرقاء وتصغير عنوان الدفتر ليظهر في سطر واحد\\n• تحسينات نهائية للواجهة واستقرار الإصدار"
        )
        "0.2.88" -> tr(
            "• بازگردانی خودکار نمونه‌های مراقبه در صورت خالی‌شدن فهرست و نمایش دقیق ۱۰ نمونهٔ ثابت با ضربدر قرمزِ صرفاً تزئینی\\n• بهبود پایداری نمایش نمونه‌ها و حفظ رفتار غیرقابل لمس و غیرقابل حذفِ نشان قرمز",
            "• Automatically restore the reflection prompts if the list is empty and show exactly 10 fixed examples with decorative red crosses\\n• Improve sample-list reliability while keeping the red marker non-interactive and non-removable",
            "• استعادة عبارات التأمل تلقائياً عند فراغ القائمة وعرض ١٠ أمثلة ثابتة مع علامة حمراء زخرفية فقط\\n• تحسين ثبات عرض الأمثلة مع إبقاء العلامة الحمراء غير تفاعلية وغير قابلة للحذف"
        )
        "0.2.87" -> tr(
            "• ارتقای سربرگ آبی مراقبه اعمال و بهبود فاصله‌گذاری فونت SGKara برای جلوگیری از بریدگی نقطه‌ها و حروف\\n• اصلاح راهنمای صفحه به آموزش گام‌به‌گام استفاده از دفترچه و تبدیل ضربدر قرمز به نشان تزئینی غیرقابل لمس\\n• نمایش مقایسه‌های ۲۴ ساعته، ۷ روزه و ۳۰ روزه در یک ردیف همراه با یک درصد تغییر خودکار و طراحی حرفه‌ای کادر ثبت مورد",
            "• Refined the blue Muraqabe Amaal header and SGKara spacing to prevent clipped glyphs\\n• Replaced the guide with step-by-step usage instructions and made red crosses decorative only\\n• Combined 24-hour, 7-day and 30-day comparisons with one automatically calculated percentage and upgraded the entry panel",
            "• تحسين ترويسة مراقبة الأعمال وتباعد خط SGKara لمنع اقتطاع الحروف\\n• تحويل الإرشادات إلى شرح عملي للاستخدام وجعل علامة × للزينة فقط\\n• جمع المقارنات في صف واحد مع نسبة تغير محسوبة تلقائياً وتطوير لوحة التسجيل"
        )
        "0.2.86" -> tr(
            "• بازطراحی حرفه‌ای دفترچه مراقبه اعمال با عنوان «دفترچه مراقبه اعمال شهید علی بلورچی» و سه بخش بازشونده معرفی، وصیت‌نامه و راهنما\n• افزودن ۱۵ نمونه پرسش مراقبه با امکان حذف، ثبت جداگانه موارد شخصی و حذف هر مورد با ضربدر قرمز\n• افزودن تحلیل مقایسه‌ای ۲۴ ساعته، هفتگی و ماهانه با پیام‌های انگیزشی و امکان پاک‌سازی همه داده‌های دفترچه",
            "• Redesigned the Muraqabe Amaal journal with expandable biography, testament summary and usage guide\n• Added 15 editable reflection prompts, personal entries and one-tap deletion\n• Added 24-hour, weekly and monthly comparisons, supportive feedback and a full data reset option",
            "• إعادة تصميم دفتر مراقبة الأعمال مع أقسام قابلة للفتح للسيرة والوصية والإرشادات\n• إضافة ١٥ عبارة للتأمل قابلة للحذف وسجلات شخصية مع حذف كل سجل\n• إضافة مقارنة يومية وأسبوعية وشهرية ورسائل تشجيعية وإمكانية مسح جميع البيانات"
        )
        "0.2.85" -> tr(
            "• افزودن کادر «مراقبه اعمال» در دسترسی‌های سریع، کنار داستان‌های قرآنی\n• طراحی دفترچه خصوصی برای ثبت رفتارهای قابل اصلاح، شناخت موقعیت‌های زمینه‌ساز و انتخاب قدم جایگزین\n• امکان ثبت تلاش‌های مثبت، مرور یادداشت‌ها و حذف آن‌ها؛ نگهداری اطلاعات فقط روی دستگاه",
            "• Added Muraqabe Amaal to Quick Access beside Quranic Stories\n• Added a private journal to record behaviors to improve, recognize triggers and choose practical alternatives\n• Track positive steps, review or delete entries; journal data stays on the device",
            "• إضافة «مراقبة الأعمال» إلى الوصول السريع بجانب القصص القرآني\n• دفتر خاص لتسجيل السلوكيات المراد تحسينها والتعرف على دوافعها واختيار بدائل عملية\n• متابعة الخطوات الإيجابية ومراجعة الملاحظات أو حذفها؛ تبقى البيانات على الجهاز"
        )
        "0.2.84" -> tr(
            "• بازطراحی منوی قرآن با رنگ‌های ملایم، خطوط ظریف و حذف قاب‌های آبی؛ افزودن آموزش روخوانی و روان‌خوانی\n• افزودن زیرمنوی تنظیمات نمایش برای بزرگ‌نمایی و کوچک‌نمایی، ضخیم‌کردن متن و انتخاب قلم قرآن\n• بازطراحی کلاسیک نوار اطلاعات، عنوان سوره با گرادیان ملایم و حذف قاب آبی شماره صفحه",
            "• Redesigned Quran navigation with soft colors, delicate dividers and no blue outlines; added reading and fluent-reading lessons\n• Added a reader settings submenu for text size, bold text and Quran font selection\n• Refined the classic information bar and gentle surah gradient; removed the blue page-number panel",
            "• إعادة تصميم قائمة القرآن بألوان هادئة وخطوط رقيقة وإزالة الإطارات الزرقاء، مع إضافة دروس القراءة والقراءة السلسة\n• إضافة قائمة فرعية لإعدادات العرض لتكبير النص وتصغيره وتغليظه واختيار الخط\n• تحسين الشريط العلوي الكلاسيكي وتدرج عنوان السورة وإزالة إطار رقم الصفحة الأزرق"
        )
        "0.2.82" -> tr(
            "• وسط‌چین شدن بسم‌الله در ابتدای سوره‌ها، به‌جز فاتحه و توبه\n• بازطراحی مرکز اطلاعیه‌ها؛ نمایش متن پیام با لمس عنوان و ثبت خودکار وضعیت خوانده‌شده\n• ارتقای صفحه انتخاب زبان با چینش راست‌چین برای فارسی و عربی و حفظ ساختار چپ‌چین انگلیسی\n• نوسازی ظاهر پنجره تغییرات نسخه و تنظیمات ظاهر اعلان‌ها\n• تبدیل دکمه + کیهان به ابزار خروجی PDF گفتگو با مشخصات کامل برنامه و شماره‌گذاری صفحات",
            "• Centered the basmala at the beginning of each surah except Al-Fatiha and At-Tawbah\n• Refreshed announcements: tap a title to reveal its message and mark it as read\n• Improved language selection with RTL Persian and Arabic rows and an LTR English row\n• Polished release notes and notification appearance settings\n• Replaced Kihaan’s + menu with a PDF chat export tool including app metadata and page numbering",
            "• توسيط البسملة في بداية السور باستثناء الفاتحة والتوبة\n• تطوير الإعلانات: اضغط على العنوان لإظهار الرسالة وتسجيلها كمقروءة\n• تحسين اختيار اللغة مع اتجاه من اليمين لليسار للفارسية والعربية ومن اليسار لليمين للإنجليزية\n• تحسين مظهر ملاحظات الإصدار وإعدادات الإشعارات\n• استبدال قائمة زر + في كيهان بأداة تصدير المحادثة إلى PDF مع بيانات التطبيق وترقيم الصفحات"
        )
        "0.2.74" -> tr(
            "• گسترش فونت SGKara به نوشته‌های نوار پایین، عنوان کارت‌های دسترسی سریع، و عنوان و دکمه بازگشت سربرگ صفحه‌ها؛ به‌جز صفحه خوش‌آمدگویی و عبارت زادالمعاد.\n• بازگرداندن فونت قبلی کادرهای آبی بالای و پایین صفحه درباره ما.",
            "• Extended SGKara to bottom navigation labels, quick-access card titles, and page-header titles and back controls, excluding the welcome screen and the ZadAlmaad wordmark.\n• Restored the original typeface in the top and bottom blue panels on the About page.",
            "• توسيع خط SGKara ليشمل تسميات شريط التنقل السفلي وعناوين بطاقات الوصول السريع وعناوين الصفحات وأزرار الرجوع، باستثناء شاشة الترحيب واسم زادالمعاد.\n• استعادة الخط الأصلي في اللوحتين الزرقاوين أعلى وأسفل صفحة من نحن."
        )
        "0.2.73" -> tr(
            "• اعمال فونت SGKara در تمام متن‌های صفحه درباره ما و مرکز اطلاعیه‌های زنگوله صفحه اصلی؛ سایر بخش‌های برنامه بدون تغییر مانده‌اند.",
            "• Applied the SGKara font family to all text on the About page and the home announcements feed; all other app sections remain unchanged.",
            "• تطبيق عائلة خطوط SGKara على جميع نصوص صفحة من نحن وموجز إعلانات جرس الصفحة الرئيسية؛ مع إبقاء بقية أقسام التطبيق دون تغيير."
        )
        "0.2.65" -> tr(
            "• نمایش مطمئن پیغام تغییرات پس از نصب هر نسخهٔ جدید؛ ثبت نسخه فقط پس از تأیید کاربر\n• بازطراحی صفحهٔ کیهان و پنجرهٔ پیشنهادهای دکمهٔ + با کارت‌های دسته‌بندی‌شده\n• انتخاب زبان با پیش‌نمایش زندهٔ متن و ظاهر هر زبان پیش از اعمال\n• ارتقای صفحه‌های تنظیمات و درباره ما با ردیف‌های کاملاً قابل لمس و چیدمان حرفه‌ای",
            "• Reliable release notes after each new version; a version is marked seen only after acknowledgement\n• Refreshed Kihaan chat and a categorized, premium topic picker for the + button\n• Language selection now includes a live preview before applying\n• Upgraded Settings and About pages with fully tappable rows and polished layouts",
            "• عرض موثوق لملاحظات الإصدار بعد كل تحديث؛ لا يُسجّل الإصدار كمقروء إلا بعد التأكيد\n• تطوير واجهة كيهان ونافذة موضوعات زر + ببطاقات مصنفة\n• معاينة مباشرة للغة قبل تطبيقها\n• تحسين صفحتي الإعدادات ومن نحن مع عناصر قابلة للمس وتنسيق احترافي"
        )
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
        else -> tr("", "", "")
    }

    private fun showReleaseNotes(force: Boolean = false) {
        val version = appVersionName()
        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        if (!force && prefs.getString("last_release_notes_version", "") == version) return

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
            setPadding(dp(10), dp(10), dp(10), dp(12))
        }
        hero.addView(label(tr("به‌روزرسانی زادالمعاد", "Zad Al-Maad update", "تحديث زاد المعاد"), 18f, navy, true).apply {
            typeface = sgKaraSemiBoldTypeface
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
        }, LinearLayout.LayoutParams(-1, -2))
        hero.addView(label(tr("نسخه $version", "Version $version", "الإصدار $version"), 12f, muted).apply {
            typeface = sgKaraRegularTypeface
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        panel.addView(hero, LinearLayout.LayoutParams(-1, -2))

        panel.addView(label(tr("تغییرات این نسخه", "What’s new", "ما الجديد"), 15f, navy, true).apply {
            gravity = Gravity.RIGHT
            typeface = sgKaraSemiBoldTypeface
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
                    setColor(Color.rgb(247, 250, 255))
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), Color.rgb(211, 226, 243))
                }
            }
            item.addView(View(this).apply { background = rounded(gold, 4) },
                LinearLayout.LayoutParams(dp(3), dp(28)).apply { marginEnd = dp(10) })
            item.addView(label(line.removePrefix("• ").trim(), 12f, ink).apply {
                gravity = Gravity.RIGHT
                setLineSpacing(dp(4).toFloat(), 1.06f)
                includeFontPadding = false
                typeface = bodyTypeface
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

        val confirm = label(tr("متوجه شدم", "Got it", "حسناً"), 14f, navy, true).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.createFromAsset(assets, "fonts/Sahel-Regular.ttf")
            background = GradientDrawable().apply {
                setColor(Color.rgb(246, 249, 253))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(211, 190, 145))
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
        val reference = persianDigits(surahName(coords.first) + " • آیه " + coords.second.toString())
        val tickerBuilder = android.text.SpannableStringBuilder()
        tickerBuilder.append(arabic)
        if (translation.isNotBlank()) {
            tickerBuilder.append("     ◈     ")
            val translationStart = tickerBuilder.length
            tickerBuilder.append(translation)
            tickerBuilder.setSpan(
                android.text.style.RelativeSizeSpan(0.78f),
                translationStart, tickerBuilder.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            tickerBuilder.setSpan(
                android.text.style.ForegroundColorSpan(if (isDarkTheme) Color.rgb(210, 218, 229) else Color.rgb(91, 108, 128)),
                translationStart, tickerBuilder.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        if (reference.isNotBlank()) {
            tickerBuilder.append("     ◈     ")
            val referenceStart = tickerBuilder.length
            tickerBuilder.append(reference)
            tickerBuilder.setSpan(
                android.text.style.RelativeSizeSpan(0.68f),
                referenceStart, tickerBuilder.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            tickerBuilder.setSpan(
                android.text.style.ForegroundColorSpan(if (isDarkTheme) Color.rgb(170, 184, 202) else Color.rgb(123, 135, 148)),
                referenceStart, tickerBuilder.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        arabicView.text = tickerBuilder
        arabicView.setHorizontallyScrolling(true)
        arabicView.maxLines = 1
        arabicView.ellipsize = null
        arabicView.includeFontPadding = true
        arabicView.layoutParams = FrameLayout.LayoutParams(
            kotlin.math.ceil(android.text.Layout.getDesiredWidth(arabicView.text, arabicView.paint)).toInt() + dp(32),
            dp(48), Gravity.CENTER_VERTICAL
        )
        arabicView.requestLayout()
        startDailyVerseTicker(arabicView)
        translationView.text = translation
        referenceView.text = reference
        translationView.visibility = View.GONE
    }

    private fun startDailyVerseTicker(tickerView: TextView) {
        var tickerAnimator: ValueAnimator? = null

        fun startAnimation() {
            if (!tickerView.isAttachedToWindow) return
            val track = tickerView.parent as? FrameLayout ?: return
            val travelDistance = track.width + tickerView.width
            if (travelDistance <= track.width || tickerView.width <= 0) return

            tickerAnimator?.cancel()
            tickerView.translationX = 0f
            val pixelsPerSecond = dp(34).toFloat().coerceAtLeast(1f)
            val duration = (travelDistance / pixelsPerSecond * 1000f).toLong().coerceAtLeast(1000L)
            tickerAnimator = ValueAnimator.ofFloat(-tickerView.width.toFloat(), track.width.toFloat()).apply {
                this.duration = duration
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { animation ->
                    tickerView.translationX = animation.animatedValue as Float
                }
                start()
            }
        }

        tickerView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                view.post { startAnimation() }
            }

            override fun onViewDetachedFromWindow(view: View) {
                tickerAnimator?.cancel()
                tickerAnimator = null
            }
        })
        tickerView.post { startAnimation() }
    }

    private fun applySgKaraText(view: View) {
        if (view is TextView) {
            if (view.text?.toString()?.trim() == "زادالمعاد") return
            val sizeSp = view.textSize / resources.displayMetrics.scaledDensity
            view.typeface = when {
                view.typeface?.isBold == true -> sgKaraSemiBoldTypeface
                sizeSp <= 10.5f -> sgKaraLightTypeface
                else -> sgKaraRegularTypeface
            }
        }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) applySgKaraText(view.getChildAt(index))
        }
    }

    private fun tehranJalaliTimestamp(): String {
        val calendar = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Tehran"), java.util.Locale.US)
        val gy = calendar.get(java.util.Calendar.YEAR)
        val gm = calendar.get(java.util.Calendar.MONTH) + 1
        val gd = calendar.get(java.util.Calendar.DAY_OF_MONTH)
        val gDays = intArrayOf(0,31, if (gy % 4 == 0 && (gy % 100 != 0 || gy % 400 == 0)) 29 else 28,31,30,31,30,31,31,30,31,30,31)
        var days = 355666 + 365 * gy + (gy + 3) / 4 - (gy + 99) / 100 + (gy + 399) / 400 + gd
        for (month in 1 until gm) days += gDays[month]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
        val jd = 1 + if (days < 186) days % 31 else (days - 186) % 30
        val hour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        val minute = calendar.get(java.util.Calendar.MINUTE)
        return persianDigits(String.format(java.util.Locale.US, "%04d/%02d/%02d  %02d:%02d", jy, jm, jd, hour, minute))
    }

    private fun removeLeadingBasmala(text: String): String {
        val normalized = StringBuilder()
        val sourceIndexes = ArrayList<Int>()
        var previousWasSpace = true
        for (index in text.indices) {
            val ch = text[index]
            if (ch in '\u064B'..'\u065F' || ch == '\u0670') continue
            if (ch.isWhitespace()) {
                if (!previousWasSpace) {
                    normalized.append(' ')
                    sourceIndexes.add(index)
                    previousWasSpace = true
                }
                continue
            }
            normalized.append(if (ch == 'ٱ') 'ا' else ch)
            sourceIndexes.add(index)
            previousWasSpace = false
        }
        val prefix = "بسم الله الرحمن الرحيم"
        if (!normalized.toString().startsWith(prefix) || sourceIndexes.size < prefix.length) return text
        return text.substring(sourceIndexes[prefix.length - 1] + 1).trimStart()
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
        var selectedCode = language
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(18), dp(18), dp(18), dp(16))
            background = rounded(white, 26, Color.rgb(216, 229, 242))
        }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(5), dp(8), dp(5))
            background = ColorDrawable(Color.TRANSPARENT)
            elevation = 0f
        }
        hero.addView(globeIconView(dp(42)), LinearLayout.LayoutParams(dp(42), dp(42)).apply { gravity = Gravity.CENTER })
        hero.addView(label(tr("تجربه زادالمعاد به زبان شما", "Zad Al-Maad in your language", "زاد المعاد بلغتك"), 17f, navy, true), match())
        hero.addView(label(tr("زبان را انتخاب کنید و پیش‌نمایش را ببینید", "Choose a language and preview it first", "اختر اللغة وشاهد المعاينة أولاً"), 10f, muted), match())
        hero.addView(View(this).apply { background = rounded(gold, 2) }, LinearLayout.LayoutParams(dp(46), dp(2)).apply { topMargin = dp(9) })
        panel.addView(hero, match())
        panel.addView(label(tr("زبان رابط کاربری", "Interface language", "لغة الواجهة"), 13f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(0, dp(15), 0, dp(8))
        }, match())
        val rows = mutableListOf<LinearLayout>()
        lateinit var refreshLanguagePreview: () -> Unit
        codes.forEachIndexed { index, code ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                setPadding(dp(13), dp(10), dp(13), dp(10))
                isClickable = true
                isFocusable = true
            }
            row.layoutDirection = if (code == "en") View.LAYOUT_DIRECTION_LTR else View.LAYOUT_DIRECTION_RTL
            row.addView(label(arrayOf("ف", "A", "ع")[index], 19f, gold, true).apply {
                gravity = Gravity.CENTER
                background = rounded(Color.rgb(235, 244, 253), 13)
            }, LinearLayout.LayoutParams(dp(40), dp(40)))
            row.addView(label(labels[index], 14f, ink, true).apply {
                gravity = Gravity.CENTER_VERTICAL or if (code == "en") Gravity.LEFT else Gravity.RIGHT
                setPadding(if (code == "en") dp(12) else 0, 0, if (code == "en") 0 else dp(12), 0)
            }, LinearLayout.LayoutParams(0, dp(42), 1f))
            row.addView(label("", 18f, blue, true).apply { tag = "language_selected_mark"; gravity = Gravity.CENTER })
            row.setOnClickListener { selectedCode = code; refreshLanguagePreview.invoke() }
            rows.add(row)
            panel.addView(row, LinearLayout.LayoutParams(-1, dp(60)).apply { bottomMargin = dp(6) })
        }
        val preview = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(13), dp(15), dp(13))
            background = rounded(Color.rgb(242, 247, 253), 18, Color.rgb(210, 225, 240))
        }
        preview.addView(label(tr("پیش‌نمایش زنده", "Live preview", "معاينة مباشرة"), 10f, blue, true), match())
        val previewTitle = label("", 18f, navy, true).apply { setPadding(0, dp(7), 0, dp(4)) }
        val previewBody = label("", 11f, ink).apply { setLineSpacing(dp(3).toFloat(), 1.05f) }
        preview.addView(previewTitle, match())
        preview.addView(previewBody, match())
        panel.addView(preview, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) })

        refreshLanguagePreview = {
            rows.forEachIndexed { index, row ->
                val active = codes[index] == selectedCode
                row.background = rounded(if (active) Color.rgb(229, 241, 255) else Color.rgb(249, 251, 254),
                    15, if (active) blue else Color.rgb(228, 235, 243))
                row.findViewWithTag<TextView>("language_selected_mark")?.text = if (active) "✓" else ""
            }
            previewTitle.text = when (selectedCode) { "en" -> "Zad Al-Maad"; "ar" -> "زاد المعاد"; else -> "زادالمعاد" }
            previewBody.text = when (selectedCode) {
                "en" -> "Your spiritual companion\nQuran • Supplications • Calendar • Kihaan"
                "ar" -> "رفيقك الروحي\nالقرآن • الأدعية • التقويم • كيهان"
                else -> "همراه معنوی زندگی\nقرآن • دعاها • تقویم • کیهان"
            }
            preview.layoutDirection = if (selectedCode == "en") View.LAYOUT_DIRECTION_LTR else View.LAYOUT_DIRECTION_RTL
            previewTitle.gravity = if (selectedCode == "en") Gravity.LEFT else Gravity.RIGHT
            previewBody.gravity = if (selectedCode == "en") Gravity.LEFT else Gravity.RIGHT
        }
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER
            setPadding(0, dp(13), 0, 0)
        }
        val dialog = AlertDialog.Builder(this).setView(panel).create()
        val cancel = label(tr("انصراف", "Cancel", "إلغاء"), 12f, muted, true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(240, 244, 249), 14)
            isClickable = true
            setPadding(dp(15), dp(12), dp(15), dp(12))
            setOnClickListener { dialog.dismiss() }
        }
        val apply = label(tr("اعمال زبان", "Apply language", "تطبيق اللغة"), 12f, white, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(14, 91, 174), Color.rgb(29, 137, 207))).apply { cornerRadius = dp(14).toFloat() }
            isClickable = true
            setPadding(dp(17), dp(12), dp(17), dp(12))
            setOnClickListener {
                dialog.dismiss()
                if (selectedCode != language) {
                    language = selectedCode
                    getSharedPreferences("app_settings", MODE_PRIVATE).edit().putString("language", language).apply()
                    recreate()
                }
            }
        }
        actions.addView(cancel, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(6) })
        actions.addView(apply, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(6) })
        panel.addView(actions, match())
        refreshLanguagePreview()
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.90f).toInt(), -2)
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

    private fun showThemeChooser() {
        val dialogContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(20), dp(18), dp(20), dp(8))
            background = GradientDrawable().apply {
                setColor(designPalette.surface)
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), designPalette.outline)
            }
        }

        dialogContent.addView(TextView(this).apply {
            text = tr("انتخاب ظاهر برنامه", "Choose app appearance", "اختر مظهر التطبيق")
            textSize = 18f
            typeface = bodyTypeface
            setTextColor(designPalette.textPrimary)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, -2))

        dialogContent.addView(TextView(this).apply {
            text = tr(
                "نمای زادالمعاد را متناسب با زمان و سلیقه‌تان انتخاب کنید.",
                "Choose the appearance that feels right for you.",
                "اختر المظهر المناسب لوقتك وتفضيلاتك."
            )
            textSize = 12f
            typeface = bodyTypeface
            setTextColor(designPalette.textSecondary)
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, dp(16))
        }, LinearLayout.LayoutParams(-1, -2))

        val dialog = AlertDialog.Builder(this)
            .setView(dialogContent)
            .setNegativeButton(tr("بستن", "Close", "إغلاق"), null)
            .create()

        fun addThemeOption(title: String, description: String, symbol: String, dark: Boolean) {
            val selected = isDarkTheme == dark
            val option = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(13), dp(12), dp(13), dp(12))
                background = GradientDrawable().apply {
                    setColor(if (selected) designPalette.primarySoft else designPalette.surfaceElevated)
                    cornerRadius = dp(15).toFloat()
                    setStroke(dp(if (selected) 2 else 1), if (selected) designPalette.primary else designPalette.outline)
                }
                isClickable = true
                isFocusable = true
            }
            val icon = TextView(this).apply {
                text = symbol
                textSize = 23f
                gravity = Gravity.CENTER
                setTextColor(if (dark) Color.rgb(222, 187, 112) else Color.rgb(205, 145, 35))
                background = GradientDrawable().apply {
                    setColor(if (dark) Color.rgb(43, 52, 68) else Color.rgb(255, 244, 218))
                    cornerRadius = dp(12).toFloat()
                }
            }
            option.addView(icon, LinearLayout.LayoutParams(dp(46), dp(46)))
            val copy = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(8), 0)
            }
            copy.addView(TextView(this).apply {
                text = title
                textSize = 14f
                typeface = bodyTypeface
                setTextColor(designPalette.textPrimary)
            })
            copy.addView(TextView(this).apply {
                text = description
                textSize = 11f
                typeface = bodyTypeface
                setTextColor(designPalette.textSecondary)
                setPadding(0, dp(3), 0, 0)
            })
            option.addView(copy, LinearLayout.LayoutParams(0, -2, 1f))
            option.addView(TextView(this).apply {
                text = if (selected) "✓" else "○"
                textSize = 20f
                gravity = Gravity.CENTER
                setTextColor(if (selected) designPalette.primary else designPalette.textSecondary)
            }, LinearLayout.LayoutParams(dp(28), dp(40)))
            option.setOnClickListener {
                if (dark != isDarkTheme) {
                    isDarkTheme = dark
                    getSharedPreferences("app_settings", MODE_PRIVATE).edit()
                        .putBoolean("dark_theme", isDarkTheme).apply()
                    dialog.dismiss()
                    recreate()
                } else {
                    dialog.dismiss()
                }
            }
            dialogContent.addView(option, LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(10)
            })
        }

        addThemeOption(
            tr("حالت روشن", "Light mode", "الوضع الفاتح"),
            tr("روشن، شفاف و مناسب استفاده روزانه", "Bright and clear for daytime reading", "مشرق وواضح للقراءة نهاراً"),
            "☀", false
        )
        addThemeOption(
            tr("حالت تاریک", "Dark mode", "الوضع الداكن"),
            tr("آرام‌تر برای محیط‌های کم‌نور", "Gentler on the eyes in low light", "أكثر راحة في الإضاءة الخافتة"),
            "☾", true
        )
        dialog.show()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    }

    private fun showSettingsPage() {
        showingQuickAccessPage = true
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), 0)
            setBackgroundColor(designPalette.background)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = centeredPageHeader(tr("تنظیمات", "Settings", "الإعدادات")) {
            showingQuickAccessPage = false
            currentSubPage = ""
            showHome()
        }
        root.addView(top, match())
        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER; clipToPadding = false }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(1), dp(8), dp(1), dp(20)) }
        scroll.addView(content)
        val intro = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(6, 40, 91), Color.rgb(15, 105, 181), Color.rgb(20, 75, 145))).apply {
                cornerRadius = dp(23).toFloat()
                setStroke(dp(1), gold)
            }
            elevation = dp(3).toFloat()
        }
        intro.addView(label(tr("شخصی‌سازی زادالمعاد", "Personalize Zad Al-Maad", "تخصيص زاد المعاد"), 17f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
        }, match())
        intro.addView(label(tr("ظاهر و تجربه برنامه را مطابق سلیقه خود تنظیم کنید.", "Shape the app experience to suit your preferences.", "اضبط مظهر التطبيق وتجربتك حسب تفضيلاتك."), 10f, Color.rgb(220, 237, 255)).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(0, dp(7), 0, dp(12))
        }, match())
        intro.addView(label(tr("نسخه ${appVersionName()}", "Version ${appVersionName()}", "الإصدار ${appVersionName()}"), 9f, Color.rgb(255, 226, 164), true).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            background = rounded(Color.argb(35, 255, 255, 255), 10)
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }, LinearLayout.LayoutParams(-1, -2))
        content.addView(intro, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) })
        content.addView(label(tr("نمایش و شخصی‌سازی", "Display & personalization", "العرض والتخصيص"), 13f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(4), 0, dp(4), dp(9))
        }, match())
        fun addSettingRow(iconRes: Int, title: String, subtitle: String, value: String, onClick: () -> Unit) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(12), dp(11), dp(12), dp(11))
                background = rounded(designPalette.surface, 17, designPalette.outline)
                elevation = dp(2).toFloat()
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
            }
            val iconFrame = FrameLayout(this).apply {
                background = rounded(designPalette.primarySoft, 13)
                contentDescription = title
            }
            iconFrame.addView(ImageView(this).apply {
                setImageResource(iconRes)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(7), dp(7), dp(7), dp(7))
                contentDescription = title
            }, FrameLayout.LayoutParams(-1, -1))
            row.addView(iconFrame, LinearLayout.LayoutParams(dp(43), dp(43)))
            val textBlock = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
            textBlock.addView(label(title, 12.5f, ink, true), match())
            textBlock.addView(label(subtitle, 9f, muted).apply {
                gravity = Gravity.RIGHT
                setPadding(0, dp(3), 0, 0)
            }, match())
            row.addView(textBlock, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(9); marginEnd = dp(8) })
            row.addView(label(value, 9.5f, blue, true).apply {
                gravity = Gravity.CENTER
                background = rounded(designPalette.primarySoft, 10)
                setPadding(dp(8), dp(7), dp(8), dp(7))
            }, LinearLayout.LayoutParams(-2, -2))
            row.addView(label("‹", 22f, muted, true).apply { setPadding(dp(5), 0, 0, 0) })
            content.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
        }
        addSettingRow(R.drawable.setting_theme, tr("حالت روشن و تاریک", "Light and dark mode", "الوضع الفاتح والداكن"),
            tr("پوسته و رنگ‌بندی محیط برنامه", "App theme and color appearance", "سمة التطبيق وألوانه"),
            if (isDarkTheme) tr("تاریک", "Dark", "داكن") else tr("روشن", "Light", "فاتح")) {
            showThemeChooser()
        }
        addSettingRow(R.drawable.setting_language, tr("زبان برنامه", "App language", "لغة التطبيق"),
            tr("فارسی، انگلیسی یا عربی؛ همراه با پیش‌نمایش", "Persian, English or Arabic with preview", "الفارسية أو الإنجليزية أو العربية مع معاينة"),
            when (language) { "en" -> "English"; "ar" -> "العربية"; else -> "فارسی" }) { showLanguagePicker() }
        val calendarNotificationsEnabled = getSharedPreferences("app_settings", MODE_PRIVATE)
            .getBoolean("calendar_notifications_enabled", false)
        addSettingRow(R.drawable.setting_calendar, tr("اعلان تقویم و یادآور", "Calendar and reminder notifications", "إشعارات التقويم والتذكير"),
            tr("فعال‌سازی یا تغییر مجوزهای اعلان و یادآور", "Enable or review notification and reminder permissions", "تفعيل أو مراجعة أذونات الإشعارات والتذكير"),
            if (calendarNotificationsEnabled) tr("فعال", "On", "مفعّل") else tr("فعال‌سازی", "Enable", "تفعيل")) {
            getSharedPreferences("app_settings", MODE_PRIVATE).edit()
                .putBoolean("calendar_permission_prompt_completed", false)
                .putBoolean("calendar_activation_skipped", false).apply()
            showNotificationPermissionScreen()
        }
        addSettingRow(R.drawable.setting_notifications, tr("ظاهر اعلان‌ها", "Notification appearance", "مظهر الإشعارات"),
            tr("فونت، اندازه و رنگ اعلان تقویم و یادآور", "Font, size and colors for calendar and reminder alerts", "الخط والحجم والألوان لإشعارات التقويم والتذكير"),
            tr("تنظیم", "Configure", "ضبط")) { NotificationAppearance.showSettings(this@MainActivity) }
        content.addView(label(tr("اطلاعات برنامه", "About the app", "حول التطبيق"), 13f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(4), dp(8), dp(4), dp(9))
        }, match())
        addSettingRow(R.drawable.setting_whats_new, tr("تغییرات نسخه", "What's new", "ما الجديد"),
            tr("مشاهده امکانات و اصلاحات آخرین نسخه", "Review the latest features and improvements", "استعراض ميزات وتحسينات الإصدار الأخير"),
            appVersionName()) { showReleaseNotes(true) }
        addSettingRow(R.drawable.setting_about, tr("درباره زادالمعاد", "About Zad Al-Maad", "عن زاد المعاد"),
            tr("داستان برنامه، هدف‌ها و اطلاعات سازنده", "The app story, purpose and creator", "قصة التطبيق وأهدافه ومعلومات المطور"),
            tr("مشاهده", "View", "عرض")) { showAboutPage() }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(createBottomNavigation("settings"), LinearLayout.LayoutParams(-1, dp(76)).apply {
            marginStart = -dp(2); marginEnd = -dp(2)
        })
        setContentView(root)
    }

    private fun showAboutPage() {
        showingQuickAccessPage = true
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), 0)
            setBackgroundColor(designPalette.background)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val top = FrameLayout(this)
        val back = standardBackButton { showingQuickAccessPage = false; showHome() }
        top.addView(back, FrameLayout.LayoutParams(-2, dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(label(tr("درباره ما", "About us", "من نحن"), 20f, navy, true), FrameLayout.LayoutParams(-1, dp(44), Gravity.CENTER))
        applySgKaraText(top)
        root.addView(top, match())
        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER; clipToPadding = false }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(9), 0, dp(24)) }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(16), dp(18), dp(15))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(255, 255, 252), Color.rgb(248, 243, 230), Color.rgb(239, 230, 207))
            ).apply {
                cornerRadius = dp(23).toFloat()
                setStroke(dp(1), Color.rgb(196, 158, 82))
            }
            elevation = dp(3).toFloat()
        }
        // Pearl-and-gold styling replaces the former blue banner.
        hero.addView(label("زادالمعاد", 29f, navy, true).apply { typeface = loadLalezar() }, match())
        hero.addView(label(tr("همراه معنوی زندگی", "Your spiritual companion", "رفيقك الروحي"), 14f, blue, true), match())
        hero.addView(label(tr("روایتی از ایمان، اندیشه و همراهی", "A journey of faith, reflection and companionship", "رحلة إيمان وتأمل ورفقة"), 10f, Color.rgb(145, 111, 49)), match())
        content.addView(hero, match())
        val highlights = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            weightSum = 3f
            setPadding(0, dp(12), 0, dp(5))
        }
        fun highlight(value: String, caption: String) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(7), dp(6), dp(7))
                background = rounded(designPalette.surface, 15, designPalette.outline)
            }
            card.addView(label(value, 14f, blue, true).apply {
                gravity = Gravity.CENTER
                includeFontPadding = false
                maxLines = 1
            }, LinearLayout.LayoutParams(-1, dp(24)))
            card.addView(label(caption, 8f, muted).apply {
                gravity = Gravity.CENTER
                includeFontPadding = false
                maxLines = 1
            }, LinearLayout.LayoutParams(-1, dp(18)))
            highlights.addView(card, LinearLayout.LayoutParams(0, dp(68), 1f).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            })
        }
        highlight("3", tr("زبان", "Languages", "لغات"))
        highlight(appVersionName(), tr("نسخه فعلی", "Current version", "الإصدار الحالي"))
        highlight("۱۲ آذر ۱۴۰۵", tr("اولین انتشار", "First release", "الإصدار الأول"))
        content.addView(highlights, match())
        content.addView(label(tr("داستان شکل‌گیری زادالمعاد", "The story of Zad Al-Maad", "قصة زاد المعاد"), 16f, navy, true).apply {
            gravity = Gravity.RIGHT
            setPadding(dp(3), dp(17), dp(3), dp(10))
        }, match())
        val story = listOf(
            "زادالمعاد با یک ایده ساده شکل گرفت: فراهم کردن همراهی معنوی و دسترسی آسان به محتوای ارزشمند دینی در زندگی روزمره.",
            "هدف این بود که قرآن، دعاها، اذکار، مناسبت‌ها و راهنمای عبادات در محیطی منظم و خوش‌ساخت کنار یکدیگر قرار بگیرند.",
            "این برنامه برای کوتاه‌تر کردن فاصله میان علاقه‌مندان به معارف اسلامی و منابع کاربردی و قابل استفاده طراحی شد.",
            "سادگی در دسترسی، خوانایی متن‌ها و آرامش بصری از اصول مهم طراحی زادالمعاد بوده‌اند.",
            "در مسیر ساخت، تلاش شد تجربه‌ای فراهم شود که هم برای استفاده روزانه مناسب باشد و هم مسیر رشد و یادگیری را آسان کند.",
            "تقویم شمسی و قمری، آیه روز و ابزارهای یادآوری، برای پیوند دادن زمان روزمره با لحظه‌های معنوی در نظر گرفته شده‌اند.",
            "پشت این تجربه، ماه‌ها تلاش شبانه‌روزی، آزمون، بازبینی و بهبود مستمر قرار دارد.",
            "این مسیر چندماهه با پیگیری و کوشش سپهر جهانبخش پیش رفته تا ایده اولیه به محصولی قابل استفاده تبدیل شود.",
            "در این مسیر، پیگیری دلسوزانه و تشویق‌های آقای امین قهرمانی و حجت فتحی نیز دلگرمی ارزشمندی بود و کمک کرد این پروژه را مرحله‌به‌مرحله پیش ببرم.",
            "زادالمعاد همچنان با نگاه به بازخورد کاربران و نیازهای واقعی آنان توسعه پیدا می‌کند.",
            "امید ما این است که این برنامه همراهی کوچک اما ماندگار برای لحظه‌های تلاوت، دعا، یاد خدا و آرامش شما باشد."
        )
        story.forEachIndexed { index, paragraph ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(13), dp(13), dp(13), dp(13))
                background = rounded(designPalette.surface, 17, Color.rgb(227, 235, 244))
                elevation = dp(1).toFloat()
            }
            card.addView(label(persianDigits((index + 1).toString()), 13f, gold, true).apply {
                gravity = Gravity.CENTER
                background = rounded(Color.rgb(250, 246, 235), 11)
            }, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) })
            card.addView(label(paragraph, 12.5f, ink).apply {
                gravity = Gravity.RIGHT
                setLineSpacing(dp(4).toFloat(), 1.08f)
                typeface = loadSahel()
                includeFontPadding = true
            }, LinearLayout.LayoutParams(0, -2, 1f))
            content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = ColorDrawable(Color.TRANSPARENT)
        }
        footer.addView(label(tr("با سپاس از همراهی شما", "Thank you for being part of our journey", "شكراً لكونكم جزءاً من رحلتنا"), 12f, navy, true).apply {
            gravity = Gravity.CENTER
            typeface = loadSahel()
            includeFontPadding = true
            setPadding(0, dp(2), 0, dp(2))
        }, match())
        footer.addView(label("سپهر جهانبخش", 17f, blue, true).apply {
            gravity = Gravity.CENTER
            typeface = loadSahel()
            includeFontPadding = true
            setPadding(0, dp(6), 0, dp(2))
        }, match())
        content.addView(footer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        val contactSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(15), dp(15), dp(15))
            background = rounded(designPalette.surface, 18, Color.rgb(224, 233, 243))
        }
        contactSection.addView(label(tr("ارتباط با ما", "Contact us", "تواصل معنا"), 15f, navy, true).apply { gravity = Gravity.RIGHT }, match())
        contactSection.addView(label(tr("بخش ارتباط با کاربران در حال طراحی است و در نسخه‌های آینده تکمیل می‌شود.",
            "A dedicated way to connect with the team is being designed for a future release.",
            "يجري تصميم مساحة مخصصة للتواصل مع المستخدمين وستكتمل في إصدار قادم."), 10.5f, muted).apply {
            gravity = Gravity.RIGHT
            setLineSpacing(dp(3).toFloat(), 1.05f)
            setPadding(0, dp(7), 0, 0)
        }, match())
        content.addView(contactSection, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(createBottomNavigation("about"), LinearLayout.LayoutParams(-1, dp(76)).apply { marginStart = -dp(2); marginEnd = -dp(2) })
        applySgKaraText(top)
        for (index in 1 until content.childCount - 1) applySgKaraText(content.getChildAt(index))
        setContentView(root)
    }

    private fun createCalendarHeader(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(4))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
    }

    private fun createCalendarBody(content: LinearLayout): ScrollView {
        return ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }
    }

    private fun showCalendarPage() {
        showingQuickAccessPage = true
        recordUsage("calendar")
        window.statusBarColor = canvas
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), 0); setBackgroundColor(designPalette.background); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val header = createCalendarHeader()
        root.addView(header, LinearLayout.LayoutParams(-1, -2))
        if (Build.VERSION.SDK_INT < 24) {
            root.addView(label(tr("برای نمایش تقویم ترکیبی، اندروید ۷ یا بالاتر لازم است.", "Android 7 or later is required.", "يلزم أندرويد ٧ أو أحدث."), 14f, ink), match())
            root.addView(createBottomNavigation("calendar"), LinearLayout.LayoutParams(-1, dp(76)))
            setContentView(root); return
        }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(20)) }
        val scroll = createCalendarBody(content)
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
            header.removeAllViews()
            val hero = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(16), dp(14), dp(16), dp(14))
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(55,151,222), Color.rgb(28,119,194), Color.rgb(22,101,174))).apply { cornerRadius = dp(22).toFloat() }
                elevation = dp(2).toFloat()
            }
            hero.addView(label(persianDigits(chosenSolar.get(android.icu.util.Calendar.DAY_OF_MONTH).toString()) + " " + solarNames[chosenSolar.get(android.icu.util.Calendar.MONTH)] + " " + persianDigits(chosenSolar.get(android.icu.util.Calendar.YEAR).toString()), 20f, white, true), match())
            hero.addView(label(persianDigits(chosenLunar.get(android.icu.util.Calendar.DAY_OF_MONTH).toString()) + " " + lunarNames[chosenLunar.get(android.icu.util.Calendar.MONTH).coerceIn(0,11)] + " " + persianDigits(chosenLunar.get(android.icu.util.Calendar.YEAR).toString()) + " هـ", 13f, Color.rgb(235,246,255), true), match())
            header.addView(hero, match())
            val monthBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(0, dp(12), 0, dp(7)) }
            fun arrow(symbol: String, delta: Int) = label(symbol, 24f, navy, true).apply {
                background = rounded(Color.rgb(239,247,254), 13, Color.rgb(218,235,249)); isClickable = true; setPadding(dp(12), dp(5), dp(12), dp(5))
                setOnClickListener { offset[0] += delta; renderMonth() }
            }
            monthBar.addView(arrow("›", 1), LinearLayout.LayoutParams(dp(46), dp(40)))
            monthBar.addView(label(solarNames[month] + " " + persianDigits(year.toString()), 16f, navy, true), LinearLayout.LayoutParams(0, dp(40), 1f))
            monthBar.addView(arrow("‹", -1), LinearLayout.LayoutParams(dp(46), dp(40)))
            content.addView(monthBar, match())
            val weekdays = arrayOf("ش","ی","د","س","چ","پ","ج")
            val weekRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            weekdays.forEachIndexed { index, dayName -> weekRow.addView(label(dayName, 11f, if (index == 6) Color.rgb(203,105,112) else Color.rgb(105,132,155), true), LinearLayout.LayoutParams(0, dp(32), 1f)) }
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
                            isClickable = true
                            val dayNumberGroup = LinearLayout(this@MainActivity).apply {
                                orientation = LinearLayout.VERTICAL
                                gravity = Gravity.CENTER
                                background = if (todayCell) GradientDrawable(
                                    GradientDrawable.Orientation.TL_BR,
                                    intArrayOf(Color.rgb(35,119,190), Color.rgb(24,82,151), Color.rgb(65,145,207))
                                ).apply {
                                    cornerRadius = dp(11).toFloat()
                                    setStroke(dp(1), Color.rgb(112,184,232))
                                } else null
                                if (todayCell) {
                                    elevation = dp(3).toFloat()
                                    clipToOutline = true
                                }
                            }
                            val numberBadge = TextView(this@MainActivity).apply {
                                text = persianDigits(n.toString()); textSize = 13.5f * responsiveScale()
                                gravity = Gravity.CENTER; includeFontPadding = false
                                typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
                                setTextColor(if (todayCell) Color.WHITE else if (isRedDay) Color.rgb(196,91,99) else Color.rgb(42,105,157))
                                if (todayCell) {
                                    setShadowLayer(dp(2).toFloat(), 0f, dp(1).toFloat(), Color.argb(95, 0, 35, 80))
                                } else {
                                    background = GradientDrawable().apply {
                                        shape = GradientDrawable.OVAL
                                        setColor(Color.TRANSPARENT)
                                        if (selected) setStroke(dp(2), Color.rgb(24,105,174))
                                    }
                                }
                            }
                            dayNumberGroup.addView(numberBadge, LinearLayout.LayoutParams(dp(29), dp(27)))
                            dayNumberGroup.addView(
                                label(persianDigits(lunar.get(android.icu.util.Calendar.DAY_OF_MONTH).toString()), 8.5f, if (todayCell) Color.rgb(224,241,255) else Color.rgb(125,145,163)).apply {
                                    gravity = Gravity.CENTER
                                    includeFontPadding = false
                                    if (todayCell) typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
                                },
                                LinearLayout.LayoutParams(-1, dp(9)).apply {
                                    topMargin = -dp(5)
                                }
                            )
                            addView(dayNumberGroup, LinearLayout.LayoutParams(dp(36), dp(35)))
                            if (hasReminder || dayEvents.isNotEmpty()) {
                                val markerColor = when {
                                    hasReminder -> Color.rgb(225,174,75)
                                    isRedDay -> Color.rgb(211,112,119)
                                    else -> Color.rgb(49,143,207)
                                }
                                addView(View(this@MainActivity).apply {
                                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(markerColor) }
                                }, LinearLayout.LayoutParams(dp(5), dp(5)).apply { topMargin = dp(1) })
                            } else addView(View(this@MainActivity), LinearLayout.LayoutParams(dp(5), dp(5)))
                            setOnClickListener {
                                selectedDate = d
                                animate().cancel()
                                scaleX = 0.97f; scaleY = 0.97f
                                animate().scaleX(1f).scaleY(1f).setDuration(130).setInterpolator(DecelerateInterpolator()).start()
                                renderMonth()
                            }
                        }
                    }
                    row.addView(cell, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(2); marginEnd = dp(2); bottomMargin = dp(3) })
                }
                content.addView(row, match())
            }
            content.addView(label(tr("عدد بزرگ: شمسی  •  عدد کوچک: قمری  •  آبی: مناسبت  •  قرمز: تعطیل رسمی  •  طلایی: یادآور", "Large: Solar  •  Small: lunar  •  Blue: occasion  •  Red: holiday  •  Gold: reminder", "الكبير: شمسي  •  الصغير: هجري  •  الأزرق: مناسبة  •  الأحمر: عطلة  •  الذهبي: تذكير"), 9f, muted).apply { gravity = Gravity.CENTER; setPadding(0, dp(7), 0, dp(10)) }, match())
            val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(13), dp(14), dp(13)); background = rounded(Color.WHITE, 18, Color.rgb(211,231,247)); elevation = dp(1).toFloat() }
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
                            intArrayOf(Color.rgb(55,151,222), Color.rgb(22,101,174))).apply {
                            cornerRadius = dp(19).toFloat()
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
                background = rounded(Color.WHITE, 18, Color.rgb(211,231,247))
                elevation = dp(1).toFloat()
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

    // Scale the complete dp-based layout against the usable screen dimensions.
    // Keep the original 360x640dp design at 1.0x, but allow much smaller legacy
    // phones to shrink further instead of clipping fixed-size controls.
    private fun responsiveScale(): Float {
        val widthDp = resources.configuration.screenWidthDp.takeIf { it > 0 } ?: 360
        val heightDp = resources.configuration.screenHeightDp.takeIf { it > 0 } ?: 640
        val widthScale = widthDp / 360f
        val heightScale = heightDp / 640f
        return minOf(1f, maxOf(0.68f, minOf(widthScale, heightScale)))
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density * responsiveScale()).toInt()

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
            textSize = size * responsiveScale()
            setTextColor(color)
            gravity = Gravity.CENTER
            setTypeface(if (bold) Typeface.create(bodyTypeface, Typeface.BOLD) else bodyTypeface)
            includeFontPadding = false
            if (value.trimStart().startsWith("‹") && value.trim().length > 1) {
                gravity = Gravity.CENTER
                setTextColor(if (isDarkTheme) Color.rgb(125, 190, 242) else blue)
                background = rounded(if (isDarkTheme) Color.rgb(37,53,74) else Color.WHITE, 15,
                    if (isDarkTheme) Color.rgb(70,91,118) else Color.rgb(220,231,243))
                minWidth = dp(46)
                minHeight = dp(44)
                setPadding(dp(7), dp(6), dp(7), dp(6))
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

/**
 * Posts one ongoing calendar notification and keeps its daily midnight refresh alarm alive.
 * Notification permission is mandatory; exact-alarm access is optional and an
 * inexact idle-safe fallback is used when Android does not grant it.
 */
// Release build trigger: v0.2.98
internal object CalendarDateNotification {
    private const val CHANNEL_ID = "zad_almaad_daily_calendar"
    private const val NOTIFICATION_ID = 8301
    private const val REMINDER_CHANNEL_ID = "zad_almaad_personal_reminders"
    private const val REQUEST_CODE = 8301
    private const val ACTION_DAILY = "ir.sepehr.zadalmaad.ACTION_DAILY_CALENDAR"

    fun schedule(context: android.content.Context) {
        // A temporary permission/channel state must not explicitly remove a previously
        // posted notification. Android itself suppresses delivery while access is denied.
        if (!notificationsAllowed(context)) return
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
        // Restore the ongoing calendar notification if Android or a vendor removes it.
        scheduleWatchdog(context)
    }

    private fun watchdogPendingIntent(context: android.content.Context): android.app.PendingIntent {
        val intent = android.content.Intent(context, CalendarDateWatchdogReceiver::class.java)
            .setAction("ir.sepehr.zadalmaad.ACTION_CALENDAR_WATCHDOG")
        val flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT or
            (if (android.os.Build.VERSION.SDK_INT >= 23) android.app.PendingIntent.FLAG_IMMUTABLE else 0)
        return android.app.PendingIntent.getBroadcast(context, 8304, intent, flags)
    }

    private fun scheduleWatchdog(context: android.content.Context) {
        val alarmManager = context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
        val pending = watchdogPendingIntent(context)
        val nextCheck = System.currentTimeMillis() + 15 * 60 * 1000L
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            alarmManager.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, nextCheck, pending)
        } else {
            alarmManager.set(android.app.AlarmManager.RTC_WAKEUP, nextCheck, pending)
        }
    }

    internal fun watchdogTick(context: android.content.Context) {
        if (!notificationsAllowed(context)) return
        postToday(context)
        scheduleWatchdog(context)
    }

    fun cancel(context: android.content.Context) {
        val alarmManager = context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
        alarmManager.cancel(alarmPendingIntent(context))
        alarmManager.cancel(watchdogPendingIntent(context))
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
        // Enlarge the white inner notification emblem by 25% while keeping Android's icon canvas fixed.
        iconCanvas.drawCircle(48f, 48f, 50f, circlePaint)
        val appTypeface = try {
            android.graphics.Typeface.createFromAsset(context.assets, "fonts/Shabnam.ttf")
        } catch (_: Exception) {
            android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        }
        val numberPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.FILL
            typeface = android.graphics.Typeface.create(appTypeface, android.graphics.Typeface.BOLD)
            textAlign = android.graphics.Paint.Align.CENTER
            // Use fixed sizes for the day number inside the calendar circle.
            textSize = if (solarDay.length >= 2) 75f else 90f
            isFakeBoldText = false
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

class CalendarDateWatchdogReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: android.content.Intent?) {
        CalendarDateNotification.watchdogTick(context)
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

// Release 0.3.47 build trigger: use the hardened offline Quran data bundling workflow.
// Release 0.3.47 retry trigger after correcting APK filename validation.

// Release 0.3.47 artifact upload retry after correcting workflow path.

// Release 0.3.51 build trigger: rounded Quran drawer corners and removed inner frame.

// Release 0.3.52 build trigger: lesson list spacing, larger titles, and no chevron markers.

// Release 0.3.53 build trigger: Quran course internet notice and home collection heading.
