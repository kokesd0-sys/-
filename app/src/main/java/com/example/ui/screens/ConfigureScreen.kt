package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AspectRatioPreset
import com.example.data.model.MontageStyle
import com.example.data.model.PacingPreset
import com.example.data.model.TargetDurationPreset
import com.example.data.model.VideoMetadata
import com.example.ui.components.StudioChip
import com.example.ui.components.StudioGradientButton
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatFileSize
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber

private val QUICK_PROMPT_SUGGESTIONS = listOf(
    "بداية مشوقة وجذابة",
    "ركّز على لحظات الحركة",
    "طابع سينمائي فخم",
    "إيقاع سريع للريلز"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConfigureScreen(
    videoMetadata: VideoMetadata,
    thumbnail: Bitmap?,
    selectedStyle: MontageStyle,
    selectedAspectRatio: AspectRatioPreset,
    selectedDuration: TargetDurationPreset,
    selectedPacing: PacingPreset,
    selectedMusicName: String?,
    userPrompt: String,
    onBack: () -> Unit,
    onStyleSelected: (MontageStyle) -> Unit,
    onAspectRatioSelected: (AspectRatioPreset) -> Unit,
    onDurationSelected: (TargetDurationPreset) -> Unit,
    onPacingSelected: (PacingPreset) -> Unit,
    onPickMusic: () -> Unit,
    onClearMusic: () -> Unit,
    onUserPromptChanged: (String) -> Unit,
    onStartMontage: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("configure_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "رجوع",
                    tint = TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "إعداد المونتاج الذكي",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        }

        // Scrollable config sections
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item {
                VideoSummaryBanner(
                    metadata = videoMetadata,
                    thumbnail = thumbnail
                )
            }

            item {
                ConfigSection(title = "أسلوب المونتاج") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(MontageStyle.entries) { style ->
                            StudioChip(
                                label = style.titleAr,
                                selected = style == selectedStyle,
                                onClick = { onStyleSelected(style) },
                                testTag = "config_style_${style.id}"
                            )
                        }
                    }
                }
            }

            item {
                ConfigSection(title = "مقاس الفيديو") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AspectRatioPreset.entries.forEach { preset ->
                            StudioChip(
                                label = preset.labelAr,
                                sublabel = preset.ratioCode,
                                selected = preset == selectedAspectRatio,
                                onClick = { onAspectRatioSelected(preset) },
                                modifier = Modifier.weight(1f),
                                testTag = "config_aspect_${preset.id}"
                            )
                        }
                    }
                }
            }

            item {
                ConfigSection(title = "الطول المستهدف") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TargetDurationPreset.entries.forEach { dur ->
                            StudioChip(
                                label = dur.labelAr,
                                selected = dur == selectedDuration,
                                onClick = { onDurationSelected(dur) },
                                modifier = Modifier.weight(1f),
                                testTag = "config_duration_${dur.id}"
                            )
                        }
                    }
                }
            }

            item {
                ConfigSection(title = "إيقاع القص والسرعة") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PacingPreset.entries.forEach { pace ->
                            StudioChip(
                                label = pace.labelAr,
                                selected = pace == selectedPacing,
                                onClick = { onPacingSelected(pace) },
                                modifier = Modifier.weight(1f),
                                testTag = "config_pacing_${pace.id}"
                            )
                        }
                    }
                }
            }

            item {
                ConfigSection(title = "موسيقى خلفية (اختياري)") {
                    Surface(
                        onClick = onPickMusic,
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selectedMusicName != null) ElectricCyan.copy(alpha = 0.7f) else OutlineSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_music_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ElectricCyan.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = selectedMusicName ?: "إضافة مقطع صوتي أو موسيقى",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (selectedMusicName != null) "سيتم دمجها تلقائيًا مع الفيديو" else "أو الاحتفاظ بصوت الفيديو الأصلي",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            if (selectedMusicName != null) {
                                IconButton(
                                    onClick = onClearMusic,
                                    modifier = Modifier.testTag("clear_music_button")
                                ) {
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

            item {
                ConfigSection(title = "توجيه خاص للمخرج الذكي (اختياري)") {
                    OutlinedTextField(
                        value = userPrompt,
                        onValueChange = onUserPromptChanged,
                        placeholder = {
                            Text(
                                text = "مثال: أبرز لحظات الابتسامة واجعل النهاية درامية...",
                                color = TextSecondary
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_prompt_input"),
                        shape = RoundedCornerShape(16.dp),
                        minLines = 2,
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = OutlineSubtle,
                            focusedContainerColor = CardSurface,
                            unfocusedContainerColor = CardSurface,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = ElectricCyan
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QUICK_PROMPT_SUGGESTIONS.forEach { hint ->
                            StudioChip(
                                label = hint,
                                selected = userPrompt.contains(hint),
                                onClick = {
                                    val updated = if (userPrompt.isBlank()) hint else "$userPrompt، $hint"
                                    onUserPromptChanged(updated)
                                }
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        // Bottom CTA
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = StudioSurface,
            border = BorderStroke(1.dp, OutlineSubtle)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                StudioGradientButton(
                    text = "ابدأ المونتاج الذكي",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onStartMontage,
                    modifier = Modifier.widthIn(max = 720.dp),
                    testTag = "start_ai_montage_button"
                )
            }
        }
    }
}

@Composable
private fun VideoSummaryBanner(
    metadata: VideoMetadata,
    thumbnail: Bitmap?
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 86.dp, height = 104.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ElevatedSurface)
                    .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = "معاينة الفيديو",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.85f)))
                        )
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatDurationMs(metadata.durationMs),
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ElectricCyan
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = metadata.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetaTag(
                        text = "${metadata.effectiveWidth}×${metadata.effectiveHeight}",
                        color = ElectricCyan
                    )
                    MetaTag(
                        text = formatFileSize(metadata.fileSizeBytes),
                        color = WarmAmber
                    )
                }
                Text(
                    text = "سيتم تحليل المشاهد واختيار أقوى اللقطات تلقائيًا.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun MetaTag(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ConfigSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        content()
    }
}
