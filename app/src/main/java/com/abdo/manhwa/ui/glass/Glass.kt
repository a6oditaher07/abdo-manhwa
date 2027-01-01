package com.abdo.manhwa.ui.glass

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** ألوان مأخوذة من صور التصميم */
object G {
    val Bg = Color(0xFF0F1626)
    val Card = Color(0xFF1F2837)
    val Panel = Color(0xFF2C3544)
    val Nav = Color(0xFF384150)
    val Rail = Color(0xFF252E4E)
    val RailOn = Color(0xFF404970)
    val Muted = Color(0xFFA7AEC1)
    val Teal = Color(0xFF72D3D2)
    val Violet = Color(0xFF9A95F5)
    val Ink = Color(0xFF0E1730)
    val Star = Color(0xFFFCC149)
    val Red = Color(0xFFF08078)
    val Amber = Color(0xFFF3D09E)
    val Line = Color(0x24FFFFFF)
    val Accent = Brush.horizontalGradient(listOf(Color(0xFF75E0D1), Color(0xFF89C5E1), Violet))
    val Add = Brush.linearGradient(listOf(Color(0xFF3F6896), Color(0xFF5756B4), Color(0xFF6A52B4)))
}

/** سطح زجاجي: شفافية مع حد فاتح (Compose لا يموّه ما خلف العنصر) */
fun Modifier.glass(shape: Shape = RoundedCornerShape(20.dp), color: Color = G.Panel.copy(alpha = 0.86f)): Modifier =
    this.clip(shape).background(color)
        .background(Brush.verticalGradient(listOf(Color(0x14FFFFFF), Color.Transparent)))
        .border(1.dp, G.Line, shape)

@Composable
fun GlassIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 46.dp, tint: Color = Color.White) {
    Box(modifier.size(size).glass(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = tint)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
}

@Composable
private fun BarItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val tint = if (selected) Color.White else G.Muted
    Column(modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = tint)
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.padding(top = 2.dp).size(6.dp).background(if (selected) Color(0xFFE4F2FF) else Color.Transparent, CircleShape))
    }
}

/** الشريط السفلي: المكتبة، تابع القراءة، وزر الإضافة */
@Composable
fun GlassBottomBar(
    librarySelected: Boolean,
    onLibrary: () -> Unit,
    onContinue: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    addLabel: String = "إضافة مانهوا"
) {
    Row(
        modifier.navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 88.dp).fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(40.dp)).glass(RoundedCornerShape(40.dp), Color(0xF2333A4C))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BarItem(Icons.Outlined.LibraryBooks, "المكتبة", librarySelected, onLibrary, Modifier.weight(1f))
        BarItem(Icons.Outlined.PlayCircle, "تابع القراءة", false, onContinue, Modifier.weight(1f))
        Row(
            Modifier.weight(1.7f).height(52.dp).clip(RoundedCornerShape(30.dp)).background(G.Add)
                .border(1.dp, Color(0xFF8FB4F0), RoundedCornerShape(30.dp)).clickable(onClick = onAdd),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = Color.White)
            Spacer(Modifier.width(6.dp))
            Text(addLabel, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
