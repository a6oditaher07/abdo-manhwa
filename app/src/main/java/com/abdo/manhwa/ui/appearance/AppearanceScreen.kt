package com.abdo.manhwa.ui.appearance

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.abdo.manhwa.ui.theme.*

@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Appearance.setVideo(uri.toString())
        }
    }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(20.dp)
    ) {
        TextButton(onClick = onBack) { Text("رجوع") }
        Text("المظهر", style = MaterialTheme.typography.headlineMedium, color = OnBackgroundDark)
        Spacer(Modifier.height(20.dp))
        Text("خلفية الفيديو", style = MaterialTheme.typography.titleMedium, color = OnBackgroundDark)
        Button(onClick = { pickVideo.launch(arrayOf("video/*")) }) { Text("إضافة فيديو") }
        if (Appearance.videoUri != null) {
            TextButton(onClick = { Appearance.setVideo(null) }) { Text("إزالة الفيديو") }
            Choice("طريقة عرض الفيديو", "videoMode", Appearance.videoMode, listOf("زجاج داكن", "زجاج فاتح", "كما هو"))
        }
        Choice("الخلفية", "background2", Appearance.background, listOf("مانغا", "ساكورا", "ليل ونجوم", "شفق", "بدون", "ليل زجاجي"))
        Choice("الألوان", "palette2", Appearance.palette, Palettes.map { it.title })
        Choice("الخط", "font2", Appearance.font, listOf("القاهرة", "تجوال", "المراعي", "خط الهاتف"))
        Choice("الحركة", "motion", Appearance.motion, listOf("متوقفة", "هادئة", "غنية"))
        Choice("شكل البطاقات", "card", Appearance.card, listOf("مستديرة", "حادة كلوحة مانغا", "ناعمة جداً"))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choice(title: String, key: String, selected: Int, options: List<String>) {
    Spacer(Modifier.height(20.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, color = OnBackgroundDark)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label ->
            FilterChip(selected = i == selected, onClick = { Appearance.set(key, i) }, label = { Text(label) })
        }
    }
}
