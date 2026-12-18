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
    var workerUrl by remember { mutableStateOf(prefs.getString("worker_url", "") ?: "") }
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
                    Text("مرکز راه‌اندازی سامانه اعلان GitHub و اتصال برنامه‌ها", color = MaterialTheme.colorScheme.onPrimary)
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
                    Text("اتصال سامانه اعلان", style = MaterialTheme.typography.titleMedium)
                    Text("نشانی عمومی Cloudflare Worker را پس از استقرار وارد و ذخیره کنید. رمز مدیر را فقط در اپ مدیریت وارد کنید.")
                    OutlinedTextField(
                        value = workerUrl,
                        onValueChange = { workerUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Worker URL") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                    )
                    Button(
                        onClick = { prefs.edit().putString("worker_url", workerUrl.trim().trimEnd('/')).apply() },
                        enabled = workerUrl.isBlank() || workerUrl.trim().startsWith("https://"),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("ذخیره نشانی Worker") }
                    OutlinedButton(onClick = { openUrl(context, "https://dash.cloudflare.com/") }, modifier = Modifier.fillMaxWidth()) {
                        Text("باز کردن Cloudflare")
                    }
                    OutlinedButton(onClick = { openUrl(context, "https://github.com/sepehrjahanbakhsh44/zadalmaad") }, modifier = Modifier.fillMaxWidth()) {
                        Text("باز کردن مخزن GitHub")
                    }
                }
            }

            Text("مراحل راه‌اندازی", style = MaterialTheme.typography.titleLarge)
            SetupStep(1, "استقرار سرویس اعلان", "Worker پروژه را در Cloudflare مستقر کنید و نشانی HTTPS آن را در بخش بالا ذخیره کنید.", expandedStep == 1, { expandedStep = if (expandedStep == 1) 0 else 1 }) {
                Button(onClick = { openUrl(context, "https://dash.cloudflare.com/") }, modifier = Modifier.fillMaxWidth()) { Text("ورود به Cloudflare") }
            }
            SetupStep(2, "تنظیم کلیدهای امن", "در بخش Variables and Secrets مربوط به Worker، سه Secret با نام‌های GITHUB_TOKEN، OPENAI_API_KEY و ADMIN_API_TOKEN ثبت می‌شوند. این مقادیر را در مخزن یا APK قرار ندهید.", expandedStep == 2, { expandedStep = if (expandedStep == 2) 0 else 2 })
            SetupStep(3, "اتصال اپ مدیریت", "اپ مدیریت را باز کنید، نشانی Worker و رمز ADMIN_API_TOKEN را وارد و اتصال را ذخیره کنید.", expandedStep == 3, { expandedStep = if (expandedStep == 3) 0 else 3 })
            SetupStep(4, "انتشار و دریافت اعلان", "مدیر اعلان را با متن و تصویر آماده می‌کند، پیشنهاد هوش مصنوعی را بازبینی و منتشر می‌کند. اپ اصلی هنگام بازشدن فایل اعلان‌ها را از GitHub می‌خواند.", expandedStep == 4, { expandedStep = if (expandedStep == 4) 0 else 4 })
            SetupStep(5, "آزمایش و آماده‌سازی", "نشانی Worker را با مسیر /health بررسی کنید؛ سپس یک اعلان آزمایشی منتشر و نمایش آن را پس از بازکردن اپ اصلی بررسی کنید. این معماری پوش ندارد.", expandedStep == 5, { expandedStep = if (expandedStep == 5) 0 else 5 })

            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("اطلاعات فنی برنامه‌ها", style = MaterialTheme.typography.titleMedium)
                    Text("اپ اصلی: $MAIN_PACKAGE")
                    Text("اپ مدیریت: $ADMIN_PACKAGE")
                    Text("شناسه این برنامه: ir.sepehr.zadalmaad.setup")
                }
            }
            Text("این برنامه راهنمای راه‌اندازی است و به‌تنهایی Worker یا APK برنامه‌های دیگر را مستقر نمی‌کند. کلیدهای محرمانه را فقط در بخش Secrets سرویس Cloudflare وارد کنید.", style = MaterialTheme.typography.bodySmall)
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
        "اتصال اینترنت شناسایی شد. دسترسی به Worker باید جداگانه آزمایش شود."
    } else {
        "شبکه متصل است، اما دسترسی اینترنت تأیید نشد."
    }
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
