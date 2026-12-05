package com.nira.explorer.ui.components

import com.nira.explorer.ui.icons.CoolIcons
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nira.explorer.data.model.FileItem
import kotlin.math.roundToInt

@Composable
fun StorageRing(
    fraction: Float,
    diameter: Dp = 46.dp,
    strokeWidth: Dp = 4.dp,
    modifier: Modifier = Modifier
) {
    val animated = fraction.coerceIn(0f, 1f)
    val trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    val accent = Brush.sweepGradient(
        listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        )
    )

    Box(modifier = modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(diameter)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                brush = accent,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "${(fraction * 100).roundToInt()}%",
            fontSize = (diameter.value * 0.26f).sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun SelectionCircle(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    val scale = if (selected) 1f else 0.92f
    val background = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .background(background)
            .border(
                width = 1.5.dp,
                color = if (selected) Color.Transparent else MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = CoolIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(size * 0.62f)
            )
        }
    }
}

data class FileVisual(val icon: ImageVector, val tint: Color)

val LocalIconPack = androidx.compose.runtime.compositionLocalOf { "coolicons" }

@Composable
fun visualFor(item: FileItem): FileVisual {
    return visualForCool(item)
}

@Composable
fun visualForCool(item: FileItem): FileVisual {
    if (item.isDirectory) {
        return FileVisual(CoolIcons.Folder, MaterialTheme.colorScheme.primary)
    }
    val imageTint = Color(0xFFFF7A59)
    val videoTint = Color(0xFF8B5CF6)
    val audioTint = Color(0xFF2BB673)
    val archiveTint = Color(0xFFF5A623)
    val apkTint = Color(0xFF3DBE64)
    val pdfTint = Color(0xFFE5484D)
    return when (item.extension) {
        "png", "jpg", "jpeg", "gif", "webp", "bmp", "heic", "svg" ->
            FileVisual(CoolIcons.Image, imageTint)
        "mp4", "mkv", "avi", "mov", "webm", "3gp" ->
            FileVisual(CoolIcons.Movie, videoTint)
        "mp3", "flac", "wav", "ogg", "m4a", "aac" ->
            FileVisual(CoolIcons.MusicNote, audioTint)
        "zip", "rar", "7z", "tar", "gz", "xz", "bz2" ->
            FileVisual(CoolIcons.FolderZip, archiveTint)
        "apk", "aab", "apks", "xapk" ->
            FileVisual(CoolIcons.Android, apkTint)
        "pdf" -> FileVisual(CoolIcons.PictureAsPdf, pdfTint)
        "kt", "java", "js", "ts", "py", "rs", "go", "c", "cpp", "h", "json", "xml", "html", "css", "sh" ->
            FileVisual(CoolIcons.Code, MaterialTheme.colorScheme.secondary)
        "txt", "md", "log", "csv", "ini", "conf" ->
            FileVisual(CoolIcons.Description, MaterialTheme.colorScheme.primary)
        else -> FileVisual(CoolIcons.InsertDriveFile, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun FileTypeBadge(item: FileItem, size: Dp = 38.dp) {
    val visual = visualFor(item)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(visual.tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = visual.icon,
            contentDescription = null,
            tint = visual.tint,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

data class ActionSpec(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

@Composable
fun BottomActionBar(
    actions: List<ActionSpec>,
    modifier: Modifier = Modifier
) {
    val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val capsule = RoundedCornerShape(26.dp)
    val fill = if (light) Color.White.copy(alpha = 0.97f) else Color(0xFF1B1E29).copy(alpha = 0.97f)
    val hairline = if (light) {
        Color.Black.copy(alpha = 0.05f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = capsule,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (light) 0.14f else 0.5f),
                spotColor = Color.Black.copy(alpha = if (light) 0.16f else 0.6f)
            )
            .clip(capsule)
            .background(fill)
            .border(1.dp, hairline, capsule)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEachIndexed { index, action ->
            if (index > 0) {
                Box(
                    Modifier
                        .width(1.dp)
                        .height(34.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
            ActionItem(action = action, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ActionItem(action: ActionSpec, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = if (pressed && action.enabled) 0.9f else 1f
    val tint = if (action.enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    }
    val pressFill = if (pressed && action.enabled) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    } else {
        Color.Transparent
    }

    Column(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(pressFill)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = action.enabled,
                onClick = action.onClick
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = action.icon,
            contentDescription = action.label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = action.label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1
        )
    }
}