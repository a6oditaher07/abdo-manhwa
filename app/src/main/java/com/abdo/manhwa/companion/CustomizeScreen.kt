package com.abdo.manhwa.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.abdo.manhwa.companion.core.Expression
import com.abdo.manhwa.companion.core.Gesture
import com.abdo.manhwa.companion.core.Options
import com.abdo.manhwa.ui.glass.G
import com.abdo.manhwa.ui.glass.GlassIconButton
import com.abdo.manhwa.ui.theme.Appearance

/** شاشة التخصيص: معاينة فورية للشخصية كاملة في الأعلى، والخيارات في الأسفل */
@Composable
fun CustomizeScreen(viewModel: CompanionViewModel, onBack: () -> Unit) {
    val store = viewModel.store
    val c = store.config
    var name by remember { mutableStateOf(c.name) }
    viewModel.animator.reduceMotion = store.reduceMotion || Appearance.motion == 0

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع", onBack)
            Text("تخصيص ${c.name}", Modifier.padding(horizontal = 12.dp), color = Color.White, style = MaterialTheme.typography.titleLarge)
        }
        CharacterView(c, viewModel.animator, fullBody = true, modifier = Modifier.fillMaxWidth().weight(1f))

        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(24); store.saveConfig(store.config.copy(name = name).sanitized()) },
                label = { Text("الاسم") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Chips("نبرة الكلام", Options.tone, c.tone) { store.saveConfig(c.copy(tone = it)) }
            Swatches("لون البشرة", Options.skin, c.skin) { store.saveConfig(c.copy(skin = it)) }
            Chips("تسريحة الشعر", Options.hairStyle, c.hairStyle) { store.saveConfig(c.copy(hairStyle = it)) }
            Chips("طول الشعر", Options.hairLength, c.hairLength) { store.saveConfig(c.copy(hairLength = it)) }
            Swatches("لون الشعر", Options.hairColor, c.hairColor) { store.saveConfig(c.copy(hairColor = it)) }
            Swatches("لون العينين", Options.eyeColor, c.eyeColor) { store.saveConfig(c.copy(eyeColor = it)) }
            Chips("شكل الوجه", Options.faceShape, c.faceShape) { store.saveConfig(c.copy(faceShape = it)) }
            Chips("الطول", Options.height, c.height) { store.saveConfig(c.copy(height = it)) }
            Chips("شكل الجسم", Options.body, c.body) { store.saveConfig(c.copy(body = it)) }
            Chips("الملابس", Options.outfit, c.outfit) { store.saveConfig(c.copy(outfit = it)) }
            Chips("الجوارب", Options.socks, c.socks) { store.saveConfig(c.copy(socks = it)) }
            Chips("إكسسوار الرأس", Options.headpiece, c.headpiece) { store.saveConfig(c.copy(headpiece = it)) }
            Chips("الأقراط", Options.earrings, c.earrings) { store.saveConfig(c.copy(earrings = it)) }
            Chips("الأجنحة", Options.wings, c.wings) { store.saveConfig(c.copy(wings = it)) }

            val expressions = listOf("هادئة", "فرح", "دهشة", "حزن", "تفكير", "غمزة", "إعجاب", "نعاس", "خجل", "زعل")
            Chips("جرّب التعابير", expressions, -1) { viewModel.animator.expression = Expression.values()[it] }
            val gestures = listOf("تلويح", "تصفيق", "علامة النصر", "ضحكة")
            Chips("جرّب الإيماءات", gestures, -1) { viewModel.animator.play(Gesture.values()[it + 1]) }
            Spacer(Modifier.height(24.dp))
        }
    }

    DisposableEffect(Unit) { onDispose { viewModel.animator.expression = Expression.NEUTRAL } }
}

@Composable
private fun Title(text: String) {
    Text(text, Modifier.padding(top = 14.dp, bottom = 4.dp), color = Color.White, style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun Chips(title: String, options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Title(title)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label ->
            FilterChip(selected = i == selected, onClick = { onPick(i) }, label = { Text(label) })
        }
    }
}

@Composable
private fun Swatches(title: String, colors: List<Long>, selected: Int, onPick: (Int) -> Unit) {
    Title(title)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        colors.forEachIndexed { i, argb ->
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Color(argb.toInt()))
                    .border(if (i == selected) 3.dp else 1.dp, if (i == selected) G.Teal else G.Line, CircleShape)
                    .semantics { contentDescription = "$title ${i + 1}"; this.selected = i == selected }
                    .clickable { onPick(i) }
            )
        }
    }
}
