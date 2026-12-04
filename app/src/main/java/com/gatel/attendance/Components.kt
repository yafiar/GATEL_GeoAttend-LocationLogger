package com.gatel.attendance

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Colours taken from the Figma file. */
object Gatel {
    val Primary = Color(0xFF005C54)
    val Ink = Color(0xFF1A2025)
    val Muted = Color(0xFF666F74)
    val Surface = Color(0xFFF5F7F7)
    val Line = Color(0xFFE8ECEC)
    val Tint = Color(0xFFF0F7F5)
    val Warn = Color(0xFFFFEDE3)
    val Danger = Color(0xFFB22929)
    val DangerTint = Color(0xFFFEF6F6)
}

private val Rounded = RoundedCornerShape(8.dp)

@Composable
fun GatelTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = lightColorScheme(
        primary = Gatel.Primary, background = Color.White, surface = Color.White,
        onSurface = Gatel.Ink, onBackground = Gatel.Ink,
    ),
    content = content,
)

@Composable
fun BrandHeader(screen: String) {
    Row(Modifier.padding(24.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).background(Gatel.Primary, RoundedCornerShape(6.dp)), Alignment.Center) {
            Icon(Icons.Outlined.VerifiedUser, null, Modifier.size(18.dp), Color.White)
        }
        Column(Modifier.padding(start = 8.dp)) {
            Text("GATEL", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = Gatel.Ink)
            Text(screen, fontSize = 12.sp, lineHeight = 20.sp, color = Gatel.Muted)
        }
    }
}

@Composable
fun Heading(text: String, size: Int = 24, modifier: Modifier = Modifier) =
    Text(text, modifier, fontSize = size.sp, fontWeight = FontWeight.SemiBold, color = Gatel.Ink)

@Composable
fun Badge(text: String, icon: ImageVector, warn: Boolean = false) {
    val content = if (warn) Gatel.Ink else Gatel.Primary
    Row(
        Modifier.background(if (warn) Gatel.Warn else Gatel.Tint, RoundedCornerShape(4.dp)).padding(8.dp, 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, Modifier.size(14.dp), content)
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = content)
    }
}

enum class ButtonKind { PRIMARY, SECONDARY, DANGER }

@Composable
fun ActionButton(
    text: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    kind: ButtonKind = ButtonKind.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val (background, content) = when (kind) {
        ButtonKind.PRIMARY -> Gatel.Primary to Color.White
        ButtonKind.SECONDARY -> Gatel.Surface to Gatel.Ink
        ButtonKind.DANGER -> Gatel.DangerTint to Gatel.Danger
    }
    Button(
        onClick, modifier.heightIn(min = 48.dp), enabled, Rounded,
        ButtonDefaults.buttonColors(containerColor = background, contentColor = content),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SquareButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(Rounded).background(Gatel.Surface).clickable(onClick = onClick),
        Alignment.Center,
    ) { Icon(icon, description, Modifier.size(20.dp), Gatel.Ink) }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(Rounded).background(if (selected) Gatel.Primary else Gatel.Surface)
            .clickable(onClick = onClick).heightIn(min = 40.dp).padding(horizontal = 10.dp),
        Alignment.Center,
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (selected) Color.White else Gatel.Ink)
    }
}

@Composable
fun Field(label: String, value: String, extra: String? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Gatel.Muted)
        Text(value, fontSize = 14.sp, color = Gatel.Ink)
        if (extra != null) Text(extra, fontSize = 12.sp, color = Gatel.Primary)
    }
}

/** A photo from app storage, decoded off the main thread. */
@Composable
fun Photo(file: File?, description: String, modifier: Modifier, corner: Dp = 8.dp, bordered: Boolean = false) {
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            file?.takeIf { it.exists() }?.let { loadUpright(it, 1200)?.asImageBitmap() }
        }
    }
    val shape = RoundedCornerShape(corner)
    var box = modifier.clip(shape).background(Gatel.Surface)
    if (bordered) box = box.border(2.dp, Color.White, shape)
    Box(box, Alignment.Center) {
        val image = bitmap
        if (image == null) Text("No photo", fontSize = 11.sp, color = Gatel.Muted)
        else Image(image, description, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}
