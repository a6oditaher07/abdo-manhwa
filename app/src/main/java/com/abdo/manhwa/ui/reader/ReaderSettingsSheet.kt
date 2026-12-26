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
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.roundToInt
import com.abdo.manhwa.ui.common.glass
import com.abdo.manhwa.ui.common.GlassGradient
import com.abdo.manhwa.ui.common.GlassTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SheetBg = Color(0xEB0C1222)
private val Cyan = Color(0xFF8B9CFF)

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
                Text("إعدادات القراءة ✦", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { ReaderPrefs.reset() }) { Text("الافتراضي", color = Cyan) }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White) }
            }

            SettingCard("لون الخلفية") {
                Options(listOf("أسود", "داكن", "رمادي"), settings.background) { v -> ReaderPrefs.update { it.copy(background = v) } }
            }
            SettingCard("المسافة بين الصفحات") {
                Options(listOf("بدون", "صغيرة", "متوسطة"), settings.pageGap) { v -> ReaderPrefs.update { it.copy(pageGap = v) } }
            }
            SettingCard("عرض الصفحة") {
                Options(listOf("كامل", "عريض", "ضيق"), settings.pageWidth) { v -> ReaderPrefs.update { it.copy(pageWidth = v) } }
            }
            SettingCard("خيارات العرض") {
                Row {
                    Toggle("عكس الألوان", settings.invert) { v -> ReaderPrefs.update { it.copy(invert = v) } }
                    Toggle("تدرج رمادي", settings.grayscale) { v -> ReaderPrefs.update { it.copy(grayscale = v) } }
                }
            }
            SettingCard("سرعة التمرير") {
                Slider(
                    value = settings.autoScrollSpeed.toFloat(),
                    onValueChange = { v -> ReaderPrefs.update { it.copy(autoScrollSpeed = v.roundToInt()) } },
                    valueRange = 0f..4f,
                    steps = 3,
                    colors = SliderDefaults.colors(thumbColor = Cyan, activeTrackColor = Cyan)
                )
                Row {
                    listOf("بطيء جداً", "بطيء", "متوسط", "سريع", "سريع جداً").forEachIndexed { i, name ->
                        Text(
                            name,
                            color = if (i == settings.autoScrollSpeed) Color.White else Color.White.copy(alpha = 0.55f),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            SettingCard("إعدادات إضافية") {
                Row {
                    Toggle("إخفاء الأدوات تلقائياً", settings.hideToolsSec > 0) { v -> ReaderPrefs.update { it.copy(hideToolsSec = if (v) 5 else 0) } }
                    Toggle("الساعة والبطارية", settings.showClockBattery) { v -> ReaderPrefs.update { it.copy(showClockBattery = v) } }
                }
                Row { Toggle("إبقاء الشاشة مضاءة", keepScreenOn, onKeepScreenOn) }
                Spacer(Modifier.height(8.dp))
                // 1 عمودي، 0 تلقائي، 2 أفقي
                val orientationIndex = when (orientationLock) { 1 -> 0; 0 -> 1; else -> 2 }
                Options(listOf("عمودي", "تلقائي", "أفقي"), orientationIndex) { v ->
                    onOrientation(when (v) { 0 -> 1; 1 -> 0; else -> 2 })
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier.fillMaxWidth().clip(CircleShape).background(GlassGradient).clickable(onClick = onDismiss).padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("حفظ الإعدادات", color = Color(0xFF0C1222), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun SettingCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(12.dp))
    Column(modifier = Modifier.fillMaxWidth().glass(18.dp).padding(14.dp)) {
        Text(title, color = Cyan, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun Options(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().glass(14.dp).padding(3.dp)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .then(if (on) Modifier.background(GlassGradient) else Modifier)
                    .clickable { onSelect(i) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = if (on) Color.White else Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun RowScope.Toggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = GlassTeal, checkedThumbColor = Color.White))
        Spacer(Modifier.width(6.dp))
        Text(title, color = Color.White, style = MaterialTheme.typography.labelMedium)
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
