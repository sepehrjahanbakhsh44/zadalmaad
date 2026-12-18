package ir.sepehr.zadalmaad.setup

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private const val MAIN_PACKAGE = "ir.sepehr.zadalmaad"
private const val ADMIN_PACKAGE = "ir.sepehr.zadalmaad.admin"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = lightColorScheme(
                    primary = androidx.compose.ui.graphics.Color(0xFF174A78),
                    secondary = androidx.compose.ui.graphics.Color(0xFF47799F),
                    background = androidx.compose.ui.graphics.Color(0xFFF4F7FA)
                )) { SetupHome() }
            }
        }
    }
}

@Composable
private fun SetupHome() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("setup_state", Context.MODE_PRIVATE) }
    var projectId by remember { mutableStateOf(prefs.getString("project_id", "") ?: "") }
    var networkStatus by remember { mutableStateOf(checkNetwork(context)) }
    var expandedStep by remember { mutableIntStateOf(0) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("راه‌انداز زادالمعاد", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimary)
                    Text("مرکز راه‌اندازی اعلان‌های آنلاین و اتصال برنامه‌ها", color = MaterialTheme.colorScheme.onPrimary)
                    Text("نسخه ۱٫۰ • ابزار راهنمای نصب و پیکربندی", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
                }
            }

            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("وضعیت اتصال گوشی", style = MaterialTheme.typography.titleMedium)
                    Text(networkStatus)
                    OutlinedButton(onClick = { networkStatus = checkNetwork(context) }) {
                        Text("بررسی دوباره اتصال")
                    }
                }
            }

            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("پروژه Firebase", style = MaterialTheme.typography.titleMedium)
                    Text("شناسه پروژه پس از ساخت در Firebase در این قسمت ذخیره می‌شود.")
                    OutlinedTextField(
                        value = projectId,
                        onValueChange = { projectId = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Project ID") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                    )
                    Button(
                        onClick = { prefs.edit().putString("project_id", projectId.trim()).apply() },
                        enabled = projectId.isBlank() || projectId.trim().matches(Regex("[a-z0-9-]{6,30}")),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("ذخیره شناسه پروژه") }
                    OutlinedButton(onClick = { openUrl(context, "https://console.firebase.google.com/") }, modifier = Modifier.fillMaxWidth()) {
                        Text("باز کردن Firebase Console")
                    }
                    Text("توجه: این برنامه دسترسی حساب Google را دور نمی‌زند. ساخت پروژه باید با تأیید خود صاحب حساب انجام شود.", style = MaterialTheme.typography.bodySmall)
                }
            }

            Text("مراحل راه‌اندازی", style = MaterialTheme.typography.titleLarge)
            SetupStep(1, "ساخت پروژه Firebase", "وارد حساب Google شو، پروژه‌ای با نام ZadAlMaad بساز و شناسه Project ID را در بخش بالا ذخیره کن.", expandedStep == 1, { expandedStep = if (expandedStep == 1) 0 else 1 }) {
                Button(onClick = { openUrl(context, "https://console.firebase.google.com/") }, modifier = Modifier.fillMaxWidth()) { Text("رفتن به Firebase") }
            }
            SetupStep(2, "ثبت اپلیکیشن اصلی", "در تنظیمات پروژه، اپ Android با شناسه زیر ثبت می‌شود: $MAIN_PACKAGE", expandedStep == 2, { expandedStep = if (expandedStep == 2) 0 else 2 })
            SetupStep(3, "ثبت اپ مدیریت اعلان‌ها", "اپ دوم را با شناسه زیر ثبت می‌کنیم: $ADMIN_PACKAGE", expandedStep == 3, { expandedStep = if (expandedStep == 3) 0 else 3 })
            SetupStep(4, "فعال‌سازی سرویس‌ها", "ورود مدیر، پایگاه داده Firestore، فضای ذخیره تصاویر Storage و ارسال اعلان با Firebase Cloud Messaging تنظیم می‌شوند.", expandedStep == 4, { expandedStep = if (expandedStep == 4) 0 else 4 })
            SetupStep(5, "آزمایش و آماده‌سازی", "پس از اتصال تنظیمات Firebase و ساخت نسخه‌ها، ارسال و دریافت اعلان آزمایشی بررسی می‌شود.", expandedStep == 5, { expandedStep = if (expandedStep == 5) 0 else 5 })

            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("اطلاعات فنی برنامه‌ها", style = MaterialTheme.typography.titleMedium)
                    Text("اپ اصلی: $MAIN_PACKAGE")
                    Text("اپ مدیریت: $ADMIN_PACKAGE")
                    Text("شناسه این برنامه: ir.sepehr.zadalmaad.setup")
                }
            }
            Text("این نسخه، ابزار راهنما و ثبت وضعیت راه‌اندازی است. اتصال واقعی سرور و تولید فایل APK برنامه‌های دیگر در مراحل بعد و پس از دریافت تنظیمات مجاز حساب انجام می‌شود.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SetupStep(number: Int, title: String, detail: String, expanded: Boolean, onClick: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Card {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("$number. $title", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    Text(if (expanded) "−" else "+")
                }
            }
            if (expanded) {
                Text(detail)
                action?.invoke()
            }
        }
    }
}

private fun checkNetwork(context: Context): String {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return "اتصال فعال به اینترنت پیدا نشد."
    val capabilities = manager.getNetworkCapabilities(network) ?: return "وضعیت شبکه قابل تشخیص نیست."
    return if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
        "اتصال اینترنت شناسایی شد. دسترسی به Firebase هنوز جداگانه باید آزمایش شود."
    } else {
        "شبکه متصل است، اما دسترسی اینترنت تأیید نشد."
    }
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
