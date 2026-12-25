package com.abdo.manhwa.ui.reader

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SheetBg = Color(0xFF0F1626)
private val CardBg = Color(0xFF151D30)
private val Cyan = Color(0xFF00E5FF)

/** نافذة «إعدادات القراءة»: تُطبَّق التغييرات مباشرة على الصفحة خلفها */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    settings: ReaderSettings,
    orientationLock: Int,
    keepScreenOn: Boolean,
    onOrientation: (Int) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White) }
                TextButton(onClick = { ReaderPrefs.reset() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                    Spacer(Modifier.width(4.dp))
                    Text("الافتراضي", color = Color.White.copy(alpha = 0.7f))
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text("إعدادات القراءة", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "تُطبَّق التغييرات مباشرة على الصفحة خلفك",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Section("الصفحة · الوضع العمودي")
            SettingCard {
                Text("لون الخلفية", color = Color.White, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    listOf("أسود" to Color(0xFF000000), "داكن" to Color(0xFF14141C), "رمادي" to Color(0xFF4A4A4F))
                        .forEachIndexed { i, (name, color) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            BorderStroke(if (settings.background == i) 2.dp else 1.dp, if (settings.background == i) Cyan else Color.White.copy(alpha = 0.25f)),
                                            CircleShape
                                        )
                                        .clickable { ReaderPrefs.update { it.copy(background = i) } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (settings.background == i) Icon(Icons.Rounded.Check, contentDescription = null, tint = Cyan)
                                }
                                Text(name, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                }
                SectionDivider()
                Text("المسافة بين الصفحات", color = Color.White, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Options(listOf("بدون", "صغيرة", "متوسطة"), settings.pageGap) { v -> ReaderPrefs.update { it.copy(pageGap = v) } }
                SectionDivider()
                Text("عرض الصفحة", color = Color.White, style = MaterialTheme.typography.titleSmall)
                Text("مفيد للأجهزة اللوحية والشاشة الأفقية", color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Options(listOf("كامل", "عريض", "ضيق"), settings.pageWidth) { v -> ReaderPrefs.update { it.copy(pageWidth = v) } }
            }

            Section("الألوان")
            SettingCard {
                SwitchRow("تدرج رمادي", "يزيل الألوان؛ مريح للقراءة الطويلة", settings.grayscale) { v ->
                    ReaderPrefs.update { it.copy(grayscale = v) }
                }
                SectionDivider()
                SwitchRow("عكس الألوان", "يحوّل الخلفيات البيضاء إلى داكنة؛ مناسب للمانها ليلاً", settings.invert) { v ->
                    ReaderPrefs.update { it.copy(invert = v) }
                }
            }

            Section("التمرير التلقائي")
            SettingCard {
                Text("السرعة", color = Color.White, style = MaterialTheme.typography.titleSmall)
                Options(listOf("بطيء جداً", "بطيء", "متوسط", "سريع", "سريع جداً"), settings.autoScrollSpeed) { v ->
                    ReaderPrefs.update { it.copy(autoScrollSpeed = v) }
                }
                Spacer(Modifier.height(4.dp))
                Text("شغّله بزر ▶ في شريط القارئ، ويتوقف عند لمس الشاشة.", color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.bodySmall)
            }

            Section("الشاشة والتحكم")
            SettingCard {
                Text("اتجاه الشاشة", color = Color.White, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                // 1 عمودي، 0 تلقائي، 2 أفقي (نفس قيم قفل الاتجاه الحالي)
                val orientationIndex = when (orientationLock) { 1 -> 0; 0 -> 1; else -> 2 }
                Options(listOf("عمودي", "تلقائي", "أفقي"), orientationIndex) { v ->
                    onOrientation(when (v) { 0 -> 1; 1 -> 0; else -> 2 })
                }
                SectionDivider()
                Text("إخفاء الأدوات تلقائياً بعد", color = Color.White, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                val hideOptions = listOf(3, 5, 8, 0)
                Options(listOf("3 ث", "5 ث", "8 ث", "أبداً"), hideOptions.indexOf(settings.hideToolsSec).coerceAtLeast(0)) { v ->
                    ReaderPrefs.update { it.copy(hideToolsSec = hideOptions[v]) }
                }
                SectionDivider()
                SwitchRow("إبقاء الشاشة مضاءة", "تنطفئ حسب إعداد الهاتف إلا أثناء التمرير التلقائي", keepScreenOn, onKeepScreenOn)
                SectionDivider()
                SwitchRow("الساعة والبطارية", "في الشريط العلوي، لأن شريط الهاتف مخفي أثناء القراءة", settings.showClockBattery) { v ->
                    ReaderPrefs.update { it.copy(showClockBattery = v) }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(16.dp))
    Text(title, color = Cyan, style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SettingCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), RoundedCornerShape(16.dp))
            .padding(14.dp),
        content = content
    )
}

@Composable
private fun SectionDivider() {
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun Options(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) Cyan.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.04f))
                    .border(
                        BorderStroke(if (on) 1.5.dp else 1.dp, if (on) Cyan else Color.White.copy(alpha = 0.12f)),
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelect(i) }
                    .padding(vertical = 12.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (on) Cyan else Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(checked = checked, onCheckedChange = onChange)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** الساعة ونسبة البطارية للشريط العلوي في القارئ */
@Composable
fun ReaderClockBattery() {
    val ctx = LocalContext.current
    var time by remember { mutableStateOf("") }
    var battery by remember { mutableStateOf(-1) }
    LaunchedEffect(Unit) {
        while (true) {
            time = SimpleDateFormat("h:mm", Locale.US).format(Date())
            val i: Intent? = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            battery = if (level >= 0 && scale > 0) level * 100 / scale else -1
            delay(20_000)
        }
    }
    Text(
        (if (battery >= 0) "\u2066$battery%\u2069 · " else "") + "\u2066$time\u2069",
        color = Color.White.copy(alpha = 0.85f),
        style = MaterialTheme.typography.labelSmall
    )
}
