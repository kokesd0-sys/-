package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CaptionStylePreset
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import java.util.Locale

fun formatDurationMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

fun formatTimecodeMs(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val seconds = (safe / 1000L) % 60L
    val minutes = (safe / 60_000L)
    val tenths = (safe % 1000L) / 100L
    return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "جاهز"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        "${bytes / 1024} KB"
    }
}

@Composable
fun StudioGradientButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String = "studio_primary_button"
) {
    val gradient = if (enabled) {
        Brush.horizontalGradient(listOf(ElectricCyan, StudioViolet))
    } else {
        Brush.horizontalGradient(listOf(OutlineSubtle, OutlineSubtle))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(gradient)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) ObsidianBg else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = if (enabled) ObsidianBg else TextSecondary
            )
        }
    }
}

@Composable
fun StudioChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sublabel: String? = null,
    testTag: String = "studio_chip"
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) ElectricCyan.copy(alpha = 0.16f) else CardSurface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) ElectricCyan else OutlineSubtle
        ),
        modifier = modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) ElectricCyan else TextPrimary
            )
            if (!sublabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = sublabel,
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) ElectricCyan.copy(alpha = 0.9f) else TextSecondary
                )
            }
        }
    }
}

@Composable
fun KineticCaptionOverlay(
    text: String,
    style: CaptionStylePreset,
    isHook: Boolean,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible && text.isNotBlank(),
        enter = fadeIn() + scaleIn(initialScale = 0.88f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier
    ) {
        val bgModifier = when (style) {
            CaptionStylePreset.NEON_MODERN -> if (isHook) {
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(ElectricCyan, StudioViolet)))
            } else {
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBg.copy(alpha = 0.82f))
                    .border(1.5.dp, ElectricCyan.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
            }
            CaptionStylePreset.CINEMA_BOX -> Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianBg.copy(alpha = 0.78f))
                .border(1.dp, WarmAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            CaptionStylePreset.BOLD_POP -> Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(if (isHook) WarmAmber else ElectricCyan)
            CaptionStylePreset.MINIMAL_CLEAN -> Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.45f))
        }

        val textColor = when (style) {
            CaptionStylePreset.NEON_MODERN -> if (isHook) ObsidianBg else TextPrimary
            CaptionStylePreset.BOLD_POP -> ObsidianBg
            CaptionStylePreset.CINEMA_BOX -> TextPrimary
            CaptionStylePreset.MINIMAL_CLEAN -> Color.White
        }

        Box(
            modifier = bgModifier.padding(
                paddingValues = PaddingValues(
                    horizontal = if (isHook) 18.dp else 14.dp,
                    vertical = if (isHook) 9.dp else 7.dp
                )
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontFamily = CairoFontFamily,
                fontWeight = if (isHook || style == CaptionStylePreset.BOLD_POP) FontWeight.ExtraBold else FontWeight.Bold,
                fontSize = if (isHook) 18.sp else 15.sp,
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}
