package ir.sepehr.zadalmaad.admin

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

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

@Composable
private fun AdminRoot() {
    val auth = remember { FirebaseAuth.getInstance() }
    var user by remember { mutableStateOf(auth.currentUser) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var selectedImage by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var announcements by remember { mutableStateOf<List<Announcement>>(emptyList()) }
    val functions = remember { FirebaseFunctions.getInstance() }
    val storage = remember { FirebaseStorage.getInstance() }
    val firestore = remember { FirebaseFirestore.getInstance() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        selectedImage = it
    }

    DisposableEffect(user?.uid) {
        val current = user
        if (current == null) {
            onDispose { }
        } else {
            val registration = firestore.collection("announcements")
                .whereEqualTo("published", true)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        message = error.localizedMessage ?: "خطا در دریافت اعلان‌ها"
                    } else {
                        announcements = snapshot?.documents.orEmpty().map { doc ->
                            Announcement(
                                id = doc.id,
                                title = doc.getString("title").orEmpty(),
                                body = doc.getString("body").orEmpty(),
                                imageUrl = doc.getString("imageUrl")
                            )
                        }.sortedByDescending { it.id }
                    }
                }
            onDispose { registration.remove() }
        }
    }

    if (user == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("مدیریت زادالمعاد", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(email, { email = it }, label = { Text("ایمیل مدیر") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(password, { password = it }, label = { Text("رمز عبور") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Button(enabled = !busy && email.isNotBlank() && password.isNotBlank(), onClick = {
                busy = true
                auth.signInWithEmailAndPassword(email.trim(), password)
                    .addOnCompleteListener { task ->
                        busy = false
                        if (task.isSuccessful) {
                            user = auth.currentUser
                            password = ""
                            message = "ورود موفق"
                        } else message = task.exception?.localizedMessage ?: "ورود ناموفق بود"
                    }
            }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "در حال ورود…" else "ورود امن مدیر") }
            if (message.isNotBlank()) Text(message, modifier = Modifier.padding(top = 12.dp))
        }
    } else {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("مدیریت اعلان‌ها", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = { auth.signOut(); user = null }) { Text("خروج") }
            }
            OutlinedTextField(title, { title = it }, label = { Text("عنوان اعلان") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(body, { body = it }, label = { Text("متن اعلان") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                Text(if (selectedImage == null) "انتخاب تصویر (اختیاری)" else "تصویر انتخاب شد؛ تغییر تصویر")
            }
            Button(
                enabled = !busy && title.isNotBlank() && body.isNotBlank(),
                onClick = {
                    busy = true
                    message = "در حال انتشار…"
                    val publish: (String?) -> Unit = { imageUrl ->
                        functions.getHttpsCallable("publishAnnouncement")
                            .call(mapOf("title" to title.trim(), "body" to body.trim(), "imageUrl" to imageUrl))
                            .addOnCompleteListener { task ->
                                busy = false
                                if (task.isSuccessful) {
                                    title = ""; body = ""; selectedImage = null
                                    message = "اعلان منتشر شد و ارسال پوش آغاز شد."
                                } else message = task.exception?.localizedMessage ?: "انتشار ناموفق بود"
                            }
                    }
                    val image = selectedImage
                    if (image == null) publish(null) else {
                        val ref = storage.reference.child("announcement-images/${UUID.randomUUID()}")
                        ref.putFile(image)
                            .continueWithTask { task ->
                                if (!task.isSuccessful) throw task.exception ?: IllegalStateException("Upload failed")
                                ref.downloadUrl
                            }
                            .addOnSuccessListener { publish(it.toString()) }
                            .addOnFailureListener {
                                busy = false
                                message = it.localizedMessage ?: "بارگذاری تصویر ناموفق بود"
                            }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) "لطفاً صبر کنید…" else "انتشار اعلان برای کاربران") }
            if (message.isNotBlank()) Text(message, modifier = Modifier.padding(vertical = 8.dp))
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("اعلان‌های منتشرشده", style = MaterialTheme.typography.titleMedium)
            LazyColumn {
                items(announcements, key = { it.id }) { item ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            Text(item.body, maxLines = 3)
                            TextButton(onClick = {
                                functions.getHttpsCallable("deleteAnnouncement")
                                    .call(mapOf("id" to item.id))
                                    .addOnFailureListener { message = it.localizedMessage ?: "حذف ناموفق بود" }
                            }) { Text("حذف اعلان") }
                        }
                    }
                }
            }
        }
    }
}
