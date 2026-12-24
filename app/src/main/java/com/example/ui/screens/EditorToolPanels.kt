package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AspectRatioPreset
import com.example.data.model.CaptionStylePreset
import com.example.data.model.ColorGradeConfig
import com.example.data.model.ColorGradePreset
import com.example.data.model.EditSegment
import com.example.data.model.MontagePlan
import com.example.ui.components.StudioChip
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import java.util.Locale

enum class EditorTab(val labelAr: String) {
    CLIPS("المقاطع"),
    COLOR("الألوان"),
    TITLES("النصوص"),
    AUDIO("الصوت"),
    AI_REFINE("تحسين AI")
}

@Composable
fun ClipsToolPanel(
    segment: EditSegment,
    canDelete: Boolean,
    sourceDurationMs: Long,
    onUpdateSegment: (EditSegment) -> Unit,
    onDeleteSegment: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "لقطة #${segment.id} • ${segment.transitionStyle}",
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricCyan
                )
                if (segment.reason.isNotBlank()) {
                    Text(
                        text = segment.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = "${formatDurationMs(segment.startMs)} - ${formatDurationMs(segment.endMs)}",
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = WarmAmber
            )
            if (canDelete) {
                IconButton(
                    onClick = onDeleteSegment,
                    modifier = Modifier.testTag("delete_segment_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "حذف المقطع",
                        tint = ErrorCrimson
                    )
                }
            }
        }

        // Speed slider
        SliderControlRow(
            label = "السرعة",
            valueText = String.format(Locale.US, "%.2fx", segment.speed),
            value = segment.speed,
            valueRange = 0.65f..1.85f,
            onValueChange = { onUpdateSegment(segment.copy(speed = it)) }
        )

        // Zoom scale slider
        SliderControlRow(
            label = "تكبير الكادر",
            valueText = String.format(Locale.US, "%d%%", (segment.scale * 100).toInt()),
            value = segment.scale,
            valueRange = 1.0f..1.25f,
            onValueChange = { onUpdateSegment(segment.copy(scale = it)) }
        )

        // Trim end slightly slider
        SliderControlRow(
            label = "نهاية اللقطة",
            valueText = formatDurationMs(segment.endMs),
            value = segment.endMs.toFloat(),
            valueRange = (segment.startMs + 500L).toFloat()..sourceDurationMs.coerceAtLeast(segment.startMs + 600L).toFloat(),
            onValueChange = { onUpdateSegment(segment.copy(endMs = it.toLong())) }
        )

        OutlinedTextField(
            value = segment.caption,
            onValueChange = { onUpdateSegment(segment.copy(caption = it)) },
            label = { Text("عنوان هذا المقطع (اختياري)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("segment_caption_input"),
            colors = studioTextFieldColors()
        )
    }
}

@Composable
fun ColorToolPanel(
    currentGrade: ColorGradeConfig,
    aspectRatio: AspectRatioPreset,
    onSelectPreset: (ColorGradePreset) -> Unit,
    onUpdateGrade: (ColorGradeConfig) -> Unit,
    onSelectAspectRatio: (AspectRatioPreset) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ColorGradePreset.entries) { preset ->
                StudioChip(
                    label = preset.labelAr,
                    selected = currentGrade.name == preset.config.name || currentGrade.name == preset.labelAr,
                    onClick = { onSelectPreset(preset) },
                    testTag = "color_preset_${preset.id}"
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SliderControlRow(
                label = "التباين",
                valueText = String.format(Locale.US, "%+.0f%%", currentGrade.contrast * 100),
                value = currentGrade.contrast,
                valueRange = -0.35f..0.5f,
                onValueChange = { onUpdateGrade(currentGrade.copy(name = "مخصص", contrast = it)) }
            )
            SliderControlRow(
                label = "تشبّع الألوان",
                valueText = String.format(Locale.US, "%+.0f%%", currentGrade.saturation * 100),
                value = currentGrade.saturation,
                valueRange = -1.0f..0.7f,
                onValueChange = { onUpdateGrade(currentGrade.copy(name = "مخصص", saturation = it)) }
            )
            SliderControlRow(
                label = "الدفء اللوني",
                valueText = String.format(Locale.US, "%.2f", currentGrade.redScale),
                value = currentGrade.redScale,
                valueRange = 0.85f..1.20f,
                onValueChange = {
                    val blue = (2.05f - it).coerceIn(0.82f, 1.22f)
                    onUpdateGrade(currentGrade.copy(name = "مخصص", redScale = it, blueScale = blue))
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AspectRatioPreset.entries.forEach { preset ->
                StudioChip(
                    label = preset.ratioCode,
                    selected = preset == aspectRatio,
                    onClick = { onSelectAspectRatio(preset) },
                    modifier = Modifier.weight(1f),
                    testTag = "editor_aspect_${preset.id}"
                )
            }
        }
    }
}

@Composable
fun TitlesToolPanel(
    plan: MontagePlan,
    onUpdateSettings: (hookText: String, showCaptions: Boolean, style: CaptionStylePreset) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "إظهار النصوص والعناوين على الفيديو",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Switch(
                checked = plan.showCaptions,
                onCheckedChange = {
                    onUpdateSettings(plan.hookText, it, plan.captionStylePreset)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBg,
                    checkedTrackColor = ElectricCyan,
                    uncheckedTrackColor = ElevatedSurface
                ),
                modifier = Modifier.testTag("toggle_captions_switch")
            )
        }

        OutlinedTextField(
            value = plan.hookText,
            onValueChange = {
                onUpdateSettings(it, plan.showCaptions, plan.captionStylePreset)
            },
            label = { Text("العنوان الافتتاحي الجذاب (Hook)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hook_text_input"),
            colors = studioTextFieldColors()
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CaptionStylePreset.entries) { style ->
                StudioChip(
                    label = style.labelAr,
                    selected = style == plan.captionStylePreset,
                    onClick = { onUpdateSettings(plan.hookText, plan.showCaptions, style) },
                    testTag = "caption_style_${style.id}"
                )
            }
        }
    }
}

@Composable
fun AudioToolPanel(
    plan: MontagePlan,
    onToggleMute: (Boolean) -> Unit,
    onPickMusic: () -> Unit,
    onClearMusic: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardSurface,
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (plan.muteOriginalAudio) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = ElectricCyan
                    )
                    Text(
                        text = "كتم صوت الفيديو الأصلي",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                }
                Switch(
                    checked = plan.muteOriginalAudio,
                    onCheckedChange = onToggleMute,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianBg,
                        checkedTrackColor = ElectricCyan,
                        uncheckedTrackColor = ElevatedSurface
                    ),
                    modifier = Modifier.testTag("mute_original_switch")
                )
            }
        }

        Surface(
            onClick = onPickMusic,
            shape = RoundedCornerShape(16.dp),
            color = CardSurface,
            border = BorderStroke(
                1.dp,
                if (plan.musicTrackName != null) ElectricCyan.copy(alpha = 0.7f) else OutlineSubtle
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editor_pick_music_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = WarmAmber
                    )
                    Column {
                        Text(
                            text = plan.musicTrackName ?: "اختيار موسيقى خلفية",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "اقتراح الذكاء الاصطناعي: ${plan.suggestedMusicMood}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (plan.musicTrackName != null) {
                    IconButton(onClick = onClearMusic) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إزالة الموسيقى",
                            tint = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiRefineToolPanel(
    isRefining: Boolean,
    errorMessage: String?,
    onRefine: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    val chips = listOf("اجعل الإيقاع أسرع", "تلوين سينمائي أعمق", "عناوين حماسية", "لقطات أبطأ وأهدأ")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!errorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ErrorCrimson.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorCrimson,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissError) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = ErrorCrimson)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = { Text("اطلب تعديلًا من المخرج الذكي...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_refine_input"),
                colors = studioTextFieldColors()
            )
            Button(
                onClick = {
                    if (prompt.isNotBlank()) {
                        onRefine(prompt)
                        prompt = ""
                    }
                },
                enabled = !isRefining && prompt.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = ObsidianBg,
                    disabledContainerColor = OutlineSubtle
                ),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("ai_refine_send_button")
            ) {
                if (isRefining) {
                    CircularProgressIndicator(
                        color = ObsidianBg,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "تطبيق", modifier = Modifier.size(20.dp))
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            chips.forEach { hint ->
                Surface(
                    onClick = {
                        if (!isRefining) onRefine(hint)
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = StudioViolet.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, StudioViolet.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderControlRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            modifier = Modifier.width(74.dp)
        )
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = ElectricCyan,
                activeTrackColor = ElectricCyan,
                inactiveTrackColor = ElevatedSurface
            ),
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .width(54.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ElevatedSurface)
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = valueText,
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = ElectricCyan
            )
        }
    }
}

@Composable
private fun studioTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ElectricCyan,
    unfocusedBorderColor = OutlineSubtle,
    focusedContainerColor = CardSurface,
    unfocusedContainerColor = CardSurface,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = ElectricCyan,
    unfocusedLabelColor = TextSecondary,
    cursorColor = ElectricCyan
)
