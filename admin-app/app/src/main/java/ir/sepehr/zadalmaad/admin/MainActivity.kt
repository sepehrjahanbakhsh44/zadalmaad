package ir.sepehr.zadalmaad.admin

import android.net.Uri
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class Announcement(
    val id: String,
    val title: String,
    val body: String,
    val imageUrl: String?
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { AdminRoot() } }
    }
}

private fun callApi(baseUrl: String, token: String, path: String, payload: JSONObject? = null): JSONObject {
    require(baseUrl.trim().startsWith("https://")) { "نشانی Worker باید با HTTPS شروع شود." }
    val connection = (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection)
    connection.connectTimeout = 15000
    connection.readTimeout = 30000
    connection.requestMethod = if (payload == null) "GET" else "POST"
    connection.setRequestProperty("Accept", "application/json")
    if (path.startsWith("/admin/")) connection.setRequestProperty("Authorization", "Bearer $token")
    if (payload != null) {
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
    }
    val status = connection.responseCode
    val stream = if (status in 200..299) connection.inputStream else connection.errorStream
    val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
    connection.disconnect()
    val result = if (raw.isBlank()) JSONObject() else JSONObject(raw)
    if (status !in 200..299) throw IllegalStateException(result.optString("error", "خطای ارتباط با سرور ($status)"))
    return result
}

@Composable
private fun AdminRoot() {
    val context = LocalContext.current
    val prefs = remember {
        val masterKey = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(context, "admin_connection", masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    }
    var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "") ?: "") }
    var token by remember { mutableStateOf(prefs.getString("token", "") ?: "") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var selectedImage by remember { mutableStateOf<Uri?>(null) }
    var imageBase64 by remember { mutableStateOf("") }
    var imageMime by remember { mutableStateOf("image/jpeg") }
    var imagePrompt by remember { mutableStateOf("تصویر را برای اعلان زادالمعاد حرفه‌ای‌تر و خواناتر کن؛ سوژه اصلی و جزئیات مهم را حفظ کن، نور و ترکیب‌بندی را بهتر کن و هیچ نوشته یا نماد تازه‌ای اضافه نکن.") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("نشانی Worker و رمز مدیر را وارد کنید.") }
    var announcements by remember { mutableStateOf<List<Announcement>>(emptyList()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedImage = uri
        imageBase64 = ""
        if (uri != null) {
            try {
                // Decode through Android's image decoder so formats such as HEIC/HEIF
                // supported by the device can be selected and normalized to JPEG.
                val bitmap = if (Build.VERSION.SDK_INT >= 28) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        val maxSide = maxOf(info.size.width, info.size.height)
                        if (maxSide > 2048) {
                            val scale = 2048f / maxSide
                            decoder.setTargetSize(
                                (info.size.width * scale).toInt().coerceAtLeast(1),
                                (info.size.height * scale).toInt().coerceAtLeast(1)
                            )
                        }
                    }
                } else {
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it)
                    } ?: throw IllegalStateException("خواندن تصویر ممکن نشد.")
                } ?: throw IllegalStateException("قالب تصویر در این گوشی قابل خواندن نیست.")

                val output = ByteArrayOutputStream()
                var quality = 88
                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, output)
                while (output.size() > 4 * 1024 * 1024 && quality > 55) {
                    output.reset()
                    quality -= 8
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, output)
                }
                if (output.size() > 4 * 1024 * 1024) {
                    throw IllegalStateException("حجم تصویر پس از فشرده‌سازی هنوز بیش از ۴ مگابایت است.")
                }
                imageBase64 = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                imageMime = "image/jpeg"
                message = "تصویر آماده است (به JPEG تبدیل شد)."
            } catch (error: Exception) {
                selectedImage = null
                imageBase64 = ""
                message = error.localizedMessage ?: "خطا در خواندن تصویر"
            }
        }
    }

    fun refreshFeed() {
        if (endpoint.isBlank()) { message = "ابتدا نشانی Worker را وارد کنید."; return }
        busy = true
        Thread {
            try {
                val result = callApi(endpoint, token, "/announcements")
                val array = result.optJSONArray("announcements")
                val list = mutableListOf<Announcement>()
                if (array != null) for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    if (item.optBoolean("published", true)) list += Announcement(
                        item.optString("id"), item.optString("title"), item.optString("body"),
                        item.optString("imageUrl").takeIf { it.isNotBlank() && it != "null" }
                    )
                }
                announcements = list
                message = "فهرست اعلان‌ها به‌روز شد."
            } catch (error: Exception) {
                message = error.localizedMessage ?: "دریافت اعلان‌ها ناموفق بود."
            } finally { busy = false }
        }.start()
    }

    LaunchedEffect(endpoint) {
        if (endpoint.startsWith("https://")) refreshFeed()
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("مدیریت زادالمعاد", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(endpoint, { endpoint = it }, label = { Text("نشانی Worker (مثلاً https://…workers.dev)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(token, { token = it }, label = { Text("رمز مدیر (ADMIN_API_TOKEN)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                prefs.edit().putString("endpoint", endpoint.trim()).putString("token", token).apply()
                message = "تنظیمات اتصال در حافظه خصوصی برنامه ذخیره شد."
            }, modifier = Modifier.weight(1f)) { Text("ذخیره اتصال") }
            OutlinedButton(onClick = { refreshFeed() }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("به‌روزرسانی فهرست") }
        }
        HorizontalDivider(Modifier.padding(vertical = 10.dp))
        Text("ساخت اعلان", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(title, { title = it }, label = { Text("عنوان اعلان") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(body, { body = it }, label = { Text("متن اعلان") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.weight(1f)) {
                Text(if (selectedImage == null) "انتخاب تصویر" else "تغییر تصویر")
            }
            OutlinedButton(
                enabled = !busy && token.isNotBlank() && endpoint.startsWith("https://") && (title.isNotBlank() || body.isNotBlank()),
                onClick = {
                    busy = true
                    message = "هوش مصنوعی در حال بررسی متن و تصویر است…"
                    Thread {
                        try {
                            val payload = JSONObject().put("title", title).put("body", body)
                            if (imageBase64.isNotBlank()) payload.put("imageDataUrl", "data:$imageMime;base64,$imageBase64")
                            val result = callApi(endpoint, token, "/admin/assist", payload).optJSONObject("suggestion")
                                ?: throw IllegalStateException("پاسخ هوش مصنوعی معتبر نیست.")
                            title = result.optString("title", title)
                            body = result.optString("body", body)
                            message = "پیشنهاد هوش مصنوعی اعمال شد؛ قبل از انتشار متن را بررسی کنید."
                        } catch (error: Exception) {
                            message = error.localizedMessage ?: "تحلیل هوش مصنوعی ناموفق بود."
                        } finally { busy = false }
                    }.start()
                }, modifier = Modifier.weight(1f)
            ) { Text("ویرایش با هوش مصنوعی") }
        }

        if (imageBase64.isNotBlank()) {
            OutlinedTextField(imagePrompt, { imagePrompt = it }, label = { Text("دستور ویرایش تصویر") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            OutlinedButton(
                enabled = !busy && token.isNotBlank() && endpoint.startsWith("https://") && imageBase64.isNotBlank(),
                onClick = {
                    busy = true
                    message = "هوش مصنوعی در حال ویرایش تصویر است…"
                    Thread {
                        try {
                            val payload = JSONObject()
                                .put("imageDataUrl", "data:$imageMime;base64,$imageBase64")
                                .put("prompt", imagePrompt)
                            val result = callApi(endpoint, token, "/admin/image-edit", payload)
                            imageBase64 = result.optString("imageBase64")
                            imageMime = result.optString("imageMimeType", "image/jpeg")
                            selectedImage = null
                            message = "تصویر ویرایش شد؛ پیش‌نمایش را بررسی و سپس منتشر کنید."
                        } catch (error: Exception) {
                            message = error.localizedMessage ?: "ویرایش تصویر ناموفق بود."
                        } finally { busy = false }
                    }.start()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("ویرایش تصویر با هوش مصنوعی") }
            val preview = remember(imageBase64) {
                runCatching {
                    val bytes = Base64.decode(imageBase64, Base64.NO_WRAP)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
            if (preview != null) {
                Image(
                    bitmap = preview,
                    contentDescription = "پیش‌نمایش تصویر اعلان",
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                    contentScale = ContentScale.Fit
                )
            }
        }
        Button(
            enabled = !busy && endpoint.startsWith("https://") && token.isNotBlank() && title.isNotBlank() && body.isNotBlank(),
            onClick = {
                busy = true
                message = "در حال ثبت اعلان در GitHub…"
                Thread {
                    try {
                        val payload = JSONObject().put("title", title.trim()).put("body", body.trim())
                        if (imageBase64.isNotBlank()) payload.put("imageBase64", imageBase64).put("imageMimeType", imageMime)
                        callApi(endpoint, token, "/admin/publish", payload)
                        title = ""; body = ""; selectedImage = null; imageBase64 = ""
                        message = "اعلان در GitHub منتشر شد. با بازکردن اپ اصلی نمایش داده می‌شود."
                        refreshFeed()
                    } catch (error: Exception) {
                        message = error.localizedMessage ?: "انتشار اعلان ناموفق بود."
                        busy = false
                    }
                }.start()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) "لطفاً صبر کنید…" else "انتشار اعلان") }
        Text(message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 8.dp))
        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        Text("اعلان‌های منتشرشده", style = MaterialTheme.typography.titleMedium)
        LazyColumn(Modifier.weight(1f)) {
            items(announcements, key = { it.id }) { item ->
                Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                        Text(item.body, maxLines = 4)
                        item.imageUrl?.let { Text("تصویر پیوست دارد", style = MaterialTheme.typography.labelSmall) }
                        TextButton(enabled = !busy, onClick = {
                            busy = true
                            Thread {
                                try {
                                    callApi(endpoint, token, "/admin/delete", JSONObject().put("id", item.id))
                                    message = "اعلان حذف شد."
                                    refreshFeed()
                                } catch (error: Exception) {
                                    message = error.localizedMessage ?: "حذف ناموفق بود."
                                    busy = false
                                }
                            }.start()
                        }) { Text("حذف اعلان") }
                    }
                }
            }
        }
    }
}
