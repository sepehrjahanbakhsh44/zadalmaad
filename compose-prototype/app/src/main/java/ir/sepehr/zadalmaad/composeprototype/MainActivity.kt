package ir.sepehr.zadalmaad.composeprototype

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF092F70)
private val Blue = Color(0xFF176BCB)
private val Gold = Color(0xFFCDA44F)
private val CanvasColor = Color(0xFFF3F7FC)
private val Ink = Color(0xFF26364A)
private val Muted = Color(0xFF718096)
private val Green = Color(0xFF15966A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(9, 47, 112)
        window.navigationBarColor = android.graphics.Color.rgb(243, 247, 252)
        setContent {
            ZadAlMaadTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    var showDhikr by remember { mutableStateOf(false) }
                    if (showDhikr) {
                        DhikrCounterScreen(onBack = { showDhikr = false })
                    } else {
                        HomeScreen(onOpenDhikr = { showDhikr = true })
                    }
                }
            }
        }
    }
}

@Composable
private fun ZadAlMaadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = androidx.compose.material3.lightColorScheme(
            primary = Navy,
            secondary = Gold,
            background = CanvasColor,
            surface = Color.White,
            onPrimary = Color.White,
            onBackground = Ink,
            onSurface = Ink
        ),
        content = content
    )
}

private data class Feature(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val opensDhikr: Boolean = false
)

@Composable
private fun HomeScreen(onOpenDhikr: () -> Unit) {
    val features = listOf(
        Feature("قرآن کریم", "تلاوت، ترجمه و ادامه مطالعه", Icons.Default.MenuBook),
        Feature("ادعیه و زیارات", "دعاها و زیارت‌های منتخب", Icons.Default.SelfImprovement),
        Feature("ذکرشمار هوشمند", "شمارش لمسی با حلقه پیشرفت زنده", Icons.Default.Mosque, true),
        Feature("تقویم و مناسبت‌ها", "روزهای مهم و مناسبت‌های اسلامی", Icons.Default.CalendarMonth)
    )

    Surface(modifier = Modifier.fillMaxSize(), color = CanvasColor) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Header() }
            item { DailyReminder(Modifier.padding(horizontal = 18.dp)) }
            item {
                Text(
                    text = "دسترسی سریع",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Start
                )
            }
            items(features) { feature ->
                FeatureCard(
                    feature = feature,
                    modifier = Modifier.padding(horizontal = 18.dp),
                    onClick = if (feature.opensDhikr) onOpenDhikr else null
                )
            }
            item {
                Text(
                    text = "نسخه آزمایشی Compose — ذکرشمار در این نسخه تعاملی است.",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun Header() {
    Box(
        modifier = Modifier.fillMaxWidth().height(190.dp).background(
            brush = Brush.linearGradient(listOf(Color(0xFF061E5B), Blue, Color(0xFF287DD5))),
            shape = RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp)
        ).padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Icon(Icons.Default.Settings, contentDescription = "تنظیمات", tint = Color.White, modifier = Modifier.size(23.dp))
            Icon(Icons.Default.NotificationsNone, contentDescription = "اعلان‌ها", tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("زادالمعاد", color = Color.White, fontSize = 31.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text("همراه معنوی زندگی", color = Color(0xFFE7F0FF), fontSize = 14.sp)
            Spacer(Modifier.height(14.dp))
            Text("به یاد خدا، آرامش دل", color = Color(0xFFFFE6A8), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun DailyReminder(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("یادآوری امروز", color = Blue, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            Text("«أَلا بِذِکرِ اللَّهِ تَطمَئِنُّ القُلوبُ»", color = Navy, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Start)
            Spacer(Modifier.height(6.dp))
            Text("آگاه باشید که با یاد خدا دل‌ها آرام می‌گیرد. — رعد، ۲۸", color = Muted, fontSize = 13.sp, lineHeight = 21.sp)
        }
    }
}

@Composable
private fun FeatureCard(feature: Feature, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Card(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(48.dp).background(Color(0xFFEAF2FF), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(feature.icon, contentDescription = null, tint = Blue, modifier = Modifier.size(25.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(feature.title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(feature.subtitle, color = Muted, fontSize = 12.sp)
            }
            Text("‹", color = Gold, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DhikrCounterScreen(onBack: () -> Unit) {
    var count by remember { mutableIntStateOf(0) }
    var target by remember { mutableIntStateOf(33) }
    var selectedDhikr by remember { mutableStateOf("سُبْحَانَ اللَّهِ") }
    val haptics = LocalHapticFeedback.current
    val progress by animateFloatAsState(
        targetValue = (count.toFloat() / target).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 220f),
        label = "dhikr-progress"
    )
    val pulse by animateFloatAsState(
        targetValue = if (count > 0 && count % 10 == 0) 1.045f else 1f,
        animationSpec = spring(dampingRatio = 0.35f, stiffness = 380f),
        label = "dhikr-pulse"
    )
    val completed = count >= target

    Surface(modifier = Modifier.fillMaxSize(), color = CanvasColor) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.ArrowBack, contentDescription = "بازگشت",
                    tint = Navy, modifier = Modifier.size(26.dp).clickable(onClick = onBack)
                )
                Text(
                    "ذکرشمار هوشمند", modifier = Modifier.weight(1f).padding(end = 8.dp),
                    color = Navy, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Icon(
                    Icons.Default.Refresh, contentDescription = "شروع مجدد",
                    tint = Muted, modifier = Modifier.size(24.dp).clickable {
                        count = 0
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                )
            }

            Spacer(Modifier.height(24.dp))
            Text("ذکر مورد نظر", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("سُبْحَانَ اللَّهِ", "الْحَمْدُ لِلَّهِ", "اللَّهُ أَکْبَرُ").forEach { phrase ->
                    val active = selectedDhikr == phrase
                    Text(
                        phrase,
                        modifier = Modifier
                            .background(if (active) Navy else Color.White, RoundedCornerShape(14.dp))
                            .clickable { selectedDhikr = phrase; count = 0 }
                            .padding(horizontal = 11.dp, vertical = 10.dp),
                        color = if (active) Color.White else Ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(30.dp))
            Box(
                modifier = Modifier.size(270.dp).scale(pulse),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 17.dp.toPx()
                    drawArc(
                        color = Color(0xFFE0E9F4),
                        startAngle = -90f, sweepAngle = 360f, useCenter = false,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(Blue, Color(0xFF28B6A5), Gold, Blue)),
                        startAngle = -90f, sweepAngle = 360f * progress, useCenter = false,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        count.toString(), color = Navy, fontSize = 58.sp,
                        fontWeight = FontWeight.ExtraBold, lineHeight = 66.sp
                    )
                    Text("از $target", color = Muted, fontSize = 15.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(if (completed) "ذکر کامل شد ✨" else "برای شمارش لمس کن", color = if (completed) Green else Muted, fontSize = 13.sp)
                }
            }

            Spacer(Modifier.height(26.dp))
            Text(selectedDhikr, color = Navy, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                if (completed) "آفرین! یک دور ذکر با موفقیت کامل شد." else "با هر لمس، یک ذکر به شمارنده اضافه می‌شود.",
                color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("هدف:", color = Muted, fontSize = 13.sp)
                listOf(33, 99, 100).forEach { value ->
                    val active = target == value
                    OutlinedButton(
                        onClick = { target = value; count = 0 },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (active) Color(0xFFE7F0FF) else Color.Transparent,
                            contentColor = if (active) Navy else Muted
                        )
                    ) { Text(value.toString(), fontWeight = FontWeight.Bold) }
                }
            }

            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    if (count < target) {
                        count += 1
                        haptics.performHapticFeedback(
                            if (count == target) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
                        )
                    } else {
                        count = 0
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(64.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (completed) Green else Navy)
            ) {
                Text(if (completed) "شروع دور بعدی" else "＋  ثبت یک ذکر", fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            Text("برای بازنشانی، دکمه ↻ بالای صفحه را بزنید.", color = Muted, fontSize = 11.sp)
        }
    }
}
