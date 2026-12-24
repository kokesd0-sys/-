package com.example.ui.screens

import android.content.Intent
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.net.Uri
import android.os.Build
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.AspectRatioPreset
import com.example.data.model.CaptionStylePreset
import com.example.data.model.ColorGradeConfig
import com.example.data.model.ColorGradePreset
import com.example.data.model.EditSegment
import com.example.data.model.ExportState
import com.example.data.model.MontagePlan
import com.example.data.model.VideoMetadata
import com.example.ui.components.KineticCaptionOverlay
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatTimecodeMs
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

@OptIn(UnstableApi::class)
@Composable
fun EditorScreen(
    sourceMetadata: VideoMetadata,
    plan: MontagePlan,
    exportState: ExportState,
    isRefining: Boolean,
    refineError: String?,
    onBack: () -> Unit,
    onUpdateSegment: (EditSegment) -> Unit,
    onDeleteSegment: (Int) -> Unit,
    onSelectColorPreset: (ColorGradePreset) -> Unit,
    onUpdateColorGrade: (ColorGradeConfig) -> Unit,
    onSelectAspectRatio: (AspectRatioPreset) -> Unit,
    onUpdateCaptionSettings: (String, Boolean, CaptionStylePreset) -> Unit,
    onToggleMuteOriginal: (Boolean) -> Unit,
    onPickMusic: () -> Unit,
    onClearMusic: () -> Unit,
    onRefineWithAi: (String) -> Unit,
    onDismissRefineError: () -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onDismissExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        if (exportState !is ExportState.Idle) {
            if (exportState is ExportState.Exporting) onCancelExport() else onDismissExport()
        } else {
            onBack()
        }
    }

    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(EditorTab.CLIPS) }
    var selectedSegmentIndex by remember { mutableIntStateOf(0) }
    var playingSegmentIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var totalPositionMs by remember { mutableLongStateOf(0L) }
    var flashAlpha by remember { mutableStateOf(0f) }

    val safeSelectedIdx = selectedSegmentIndex.coerceIn(0, (plan.segments.size - 1).coerceAtLeast(0))
    val safePlayingIdx = playingSegmentIndex.coerceIn(0, (plan.segments.size - 1).coerceAtLeast(0))
    val activeSegment = plan.segments.getOrNull(safePlayingIdx) ?: plan.segments.first()
    val editingSegment = plan.segments.getOrNull(safeSelectedIdx) ?: plan.segments.first()

    // Real Media3 ExoPlayer playing the AI-edited clipped sequence
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            playWhenReady = true
        }
    }

    // Load clipped segment playlist whenever segments or source URI change
    val segmentsKey = remember(plan.segments, sourceMetadata.uriString) {
        sourceMetadata.uriString + "|" + plan.segments.joinToString(",") { "${it.startMs}-${it.endMs}" }
    }
    LaunchedEffect(segmentsKey) {
        val uri = Uri.parse(sourceMetadata.uriString)
        val items = plan.segments.map { seg ->
            MediaItem.Builder()
                .setUri(uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(seg.startMs.coerceAtLeast(0L))
                        .setEndPositionMs(seg.endMs.coerceAtLeast(seg.startMs + 400L))
                        .build()
                )
                .build()
        }
        val prevIdx = safePlayingIdx
        exoPlayer.setMediaItems(items, prevIdx.coerceIn(0, (items.size - 1).coerceAtLeast(0)), 0L)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = isPlaying
    }

    // Mute/unmute live preview
    LaunchedEffect(plan.muteOriginalAudio) {
        exoPlayer.volume = if (plan.muteOriginalAudio) 0f else 1f
    }

    // Sync playback speed & listener
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val newIdx = exoPlayer.currentMediaItemIndex
                playingSegmentIndex = newIdx
                selectedSegmentIndex = newIdx
                val seg = plan.segments.getOrNull(newIdx)
                if (seg != null && seg.transitionStyle.contains("فلاش")) {
                    flashAlpha = 0.65f
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(activeSegment.speed, activeSegment.id) {
        runCatching { exoPlayer.setPlaybackSpeed(activeSegment.speed.coerceIn(0.5f, 2.0f)) }
    }

    // Poll playhead position & fade transition flash
    LaunchedEffect(exoPlayer, plan.segments) {
        while (true) {
            if (exoPlayer.isPlaying || flashAlpha > 0f) {
                val idx = exoPlayer.currentMediaItemIndex.coerceIn(0, (plan.segments.size - 1).coerceAtLeast(0))
                if (playingSegmentIndex != idx) {
                    playingSegmentIndex = idx
                }
                val elapsedBefore = plan.segments.take(idx).sumOf { it.effectiveDurationMs }
                val currentPosRaw = exoPlayer.currentPosition.coerceAtLeast(0L)
                val speed = plan.segments.getOrNull(idx)?.speed?.coerceIn(0.5f, 2.0f) ?: 1f
                totalPositionMs = (elapsedBefore + (currentPosRaw / speed).toLong())
                    .coerceAtMost(plan.totalEffectiveDurationMs)
                if (flashAlpha > 0f) {
                    flashAlpha = (flashAlpha - 0.16f).coerceAtLeast(0f)
                }
                delay(100L)
            } else {
                delay(250L)
            }
        }
    }

    val animatedScale by animateFloatAsState(
        targetValue = activeSegment.scale.coerceIn(1.0f, 1.25f),
        animationSpec = tween(durationMillis = 360),
        label = "punch_zoom"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            EditorTopBar(
                title = plan.projectTitle,
                onBack = onBack,
                onExport = {
                    exoPlayer.pause()
                    onStartExport()
                }
            )

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 820.dp

                val previewSection: @Composable (Modifier) -> Unit = { mod ->
                    VideoPreviewStage(
                        exoPlayer = exoPlayer,
                        plan = plan,
                        activeSegment = activeSegment,
                        playingSegmentIndex = safePlayingIdx,
                        isPlaying = isPlaying,
                        totalPositionMs = totalPositionMs,
                        animatedScale = animatedScale,
                        flashAlpha = flashAlpha,
                        onTogglePlay = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        modifier = mod
                    )
                }

                val controlsSection: @Composable (Modifier) -> Unit = { mod ->
                    Column(
                        modifier = mod
                            .background(StudioSurface)
                            .navigationBarsPadding()
                    ) {
                        // AI Timeline Strip
                        AiTimelineStrip(
                            segments = plan.segments,
                            selectedIndex = safeSelectedIdx,
                            playingIndex = safePlayingIdx,
                            onSelectSegment = { idx ->
                                selectedSegmentIndex = idx
                                playingSegmentIndex = idx
                                exoPlayer.seekTo(idx, 0L)
                            }
                        )

                        // Tool Tabs
                        EditorTabBar(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it }
                        )

                        // Active Tool Panel
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 12.dp)
                        ) {
                            when (selectedTab) {
                                EditorTab.CLIPS -> ClipsToolPanel(
                                    segment = editingSegment,
                                    canDelete = plan.segments.size > 1,
                                    sourceDurationMs = sourceMetadata.durationMs,
                                    onUpdateSegment = onUpdateSegment,
                                    onDeleteSegment = {
                                        onDeleteSegment(editingSegment.id)
                                        selectedSegmentIndex = (selectedSegmentIndex - 1).coerceAtLeast(0)
                                    }
                                )
                                EditorTab.COLOR -> ColorToolPanel(
                                    currentGrade = plan.colorGrade,
                                    aspectRatio = plan.aspectRatioPreset,
                                    onSelectPreset = onSelectColorPreset,
                                    onUpdateGrade = onUpdateColorGrade,
                                    onSelectAspectRatio = onSelectAspectRatio
                                )
                                EditorTab.TITLES -> TitlesToolPanel(
                                    plan = plan,
                                    onUpdateSettings = onUpdateCaptionSettings
                                )
                                EditorTab.AUDIO -> AudioToolPanel(
                                    plan = plan,
                                    onToggleMute = onToggleMuteOriginal,
                                    onPickMusic = onPickMusic,
                                    onClearMusic = onClearMusic
                                )
                                EditorTab.AI_REFINE -> AiRefineToolPanel(
                                    isRefining = isRefining,
                                    errorMessage = refineError,
                                    onRefine = onRefineWithAi,
                                    onDismissError = onDismissRefineError
                                )
                            }
                        }
                    }
                }

                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        previewSection(Modifier.weight(1.1f).fillMaxHeight().padding(16.dp))
                        controlsSection(Modifier.weight(0.9f).fillMaxHeight())
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        previewSection(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                            color = StudioSurface,
                            border = BorderStroke(1.dp, OutlineSubtle)
                        ) {
                            controlsSection(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }

        // Export Progress / Completion Overlay
        AnimatedVisibility(
            visible = exportState !is ExportState.Idle,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            ExportModalOverlay(
                state = exportState,
                onCancel = onCancelExport,
                onDismiss = onDismissExport,
                onRetry = onStartExport,
                onShare = { uriString ->
                    runCatching {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, Uri.parse(uriString))
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "مشاركة الفيديو المُصدَّر"))
                    }
                }
            )
        }
    }
}

@Composable
private fun EditorTopBar(
    title: String,
    onBack: () -> Unit,
    onExport: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("editor_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "رجوع",
                    tint = TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "تم المونتاج بالذكاء الاصطناعي",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricCyan
                )
            }
        }

        Button(
            onClick = onExport,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricCyan,
                contentColor = ObsidianBg
            ),
            modifier = Modifier
                .height(48.dp)
                .testTag("export_video_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("تصدير", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPreviewStage(
    exoPlayer: ExoPlayer,
    plan: MontagePlan,
    activeSegment: EditSegment,
    playingSegmentIndex: Int,
    isPlaying: Boolean,
    totalPositionMs: Long,
    animatedScale: Float,
    flashAlpha: Float,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val frameAspect = plan.aspectRatioPreset.ratioValue ?: (9f / 16f)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .aspectRatio(frameAspect, matchHeightConstraintsFirst = true)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black)
                .border(1.dp, OutlineSubtle, RoundedCornerShape(22.dp))
                .clickable(onClick = onTogglePlay)
                .testTag("video_preview_surface"),
            contentAlignment = Alignment.Center
        ) {
            val grade = plan.colorGrade
            val composeColorEffect = remember(grade) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val hasGrade = abs(grade.contrast) > 0.01f ||
                        abs(grade.saturation) > 0.01f ||
                        abs(grade.brightness) > 0.01f ||
                        abs(grade.redScale - 1f) > 0.01f ||
                        abs(grade.greenScale - 1f) > 0.01f ||
                        abs(grade.blueScale - 1f) > 0.01f
                    if (hasGrade) {
                        val satMatrix = ColorMatrix().apply {
                            setSaturation((1f + grade.saturation).coerceIn(0f, 2f))
                        }
                        val c = (1f + grade.contrast).coerceIn(0.5f, 1.8f)
                        val translate = (-0.5f * c + 0.5f + grade.brightness) * 255f
                        val toneMatrix = ColorMatrix(
                            floatArrayOf(
                                c * grade.redScale, 0f, 0f, 0f, translate,
                                0f, c * grade.greenScale, 0f, 0f, translate,
                                0f, 0f, c * grade.blueScale, 0f, translate,
                                0f, 0f, 0f, 1f, 0f
                            )
                        )
                        satMatrix.postConcat(toneMatrix)
                        RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(satMatrix))
                            .asComposeRenderEffect()
                    } else null
                } else null
            }

            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.view_player_texture, null, false) as PlayerView).apply {
                        player = exoPlayer
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = animatedScale
                        scaleY = animatedScale
                        renderEffect = composeColorEffect
                    }
            )

            // Subtle grade tint fallback for API 24-30 where RenderEffect is unavailable
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                val warmShift = (grade.redScale - grade.blueScale).coerceIn(-0.4f, 0.4f)
                if (abs(warmShift) > 0.04f) {
                    val tintColor = if (warmShift > 0f) WarmAmber else ElectricCyan
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(tintColor.copy(alpha = (abs(warmShift) * 0.25f).coerceAtMost(0.14f)))
                    )
                }
            }

            // Transition light flash
            if (flashAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.White.copy(alpha = flashAlpha))
                )
            }

            // Kinetic opening hook overlay on first segment
            KineticCaptionOverlay(
                text = plan.hookText,
                style = plan.captionStylePreset,
                isHook = true,
                visible = plan.showCaptions && playingSegmentIndex == 0,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp, start = 16.dp, end = 16.dp)
            )

            // Kinetic segment caption overlay
            KineticCaptionOverlay(
                text = activeSegment.caption,
                style = plan.captionStylePreset,
                isHook = false,
                visible = plan.showCaptions && activeSegment.caption.isNotBlank(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp, start = 16.dp, end = 16.dp)
            )

            // Pause badge when paused
            androidx.compose.animation.AnimatedVisibility(visible = !isPlaying, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(ObsidianBg.copy(alpha = 0.72f))
                        .border(1.5.dp, ElectricCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "تشغيل",
                        tint = ElectricCyan,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            // Aspect + speed live pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianBg.copy(alpha = 0.7f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "%s • %.1fx", plan.aspectRatioPreset.ratioCode, activeSegment.speed),
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = ElectricCyan
                )
            }
        }

        // Play & timecode strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.testTag("play_pause_button")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                    tint = ElectricCyan,
                    modifier = Modifier.size(28.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = formatTimecodeMs(totalPositionMs),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = ElectricCyan
                )
                Text("/", color = TextSecondary, fontSize = 12.sp)
                Text(
                    text = formatTimecodeMs(plan.totalEffectiveDurationMs),
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, OutlineSubtle)
            ) {
                Text(
                    text = "لقطة ${playingSegmentIndex + 1}/${plan.segments.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun AiTimelineStrip(
    segments: List<EditSegment>,
    selectedIndex: Int,
    playingIndex: Int,
    onSelectSegment: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(segments) { idx, seg ->
                val isSelected = idx == selectedIndex
                val isCurrent = idx == playingIndex
                val widthDp = (seg.effectiveDurationMs / 35L).toInt().coerceIn(78, 170).dp
                val energyColor = when {
                    seg.energyScore >= 8 -> CoralAccent
                    seg.energyScore >= 6 -> ElectricCyan
                    else -> StudioViolet
                }

                Surface(
                    onClick = { onSelectSegment(idx) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) energyColor.copy(alpha = 0.2f) else CardSurface,
                    border = BorderStroke(
                        width = if (isSelected || isCurrent) 2.dp else 1.dp,
                        color = when {
                            isSelected -> ElectricCyan
                            isCurrent -> WarmAmber
                            else -> OutlineSubtle
                        }
                    ),
                    modifier = Modifier
                        .width(widthDp)
                        .height(56.dp)
                        .testTag("timeline_segment_$idx")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${idx + 1}",
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) ElectricCyan else TextPrimary
                            )
                            Text(
                                text = String.format(Locale.US, "%.1fx", seg.speed),
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 10.sp,
                                color = energyColor
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatDurationMs(seg.effectiveDurationMs),
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 10.sp,
                                color = TextSecondary
                            )
                            if (seg.caption.isNotBlank()) {
                                Icon(
                                    imageVector = Icons.Rounded.Subtitles,
                                    contentDescription = null,
                                    tint = WarmAmber,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorTabBar(
    selectedTab: EditorTab,
    onSelectTab: (EditorTab) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(EditorTab.entries) { _, tab ->
            val selected = tab == selectedTab
            Surface(
                onClick = { onSelectTab(tab) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) ElectricCyan else ElevatedSurface,
                modifier = Modifier.testTag("editor_tab_${tab.name.lowercase()}")
            ) {
                Text(
                    text = tab.labelAr,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) ObsidianBg else TextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun ExportModalOverlay(
    state: ExportState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onShare: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.88f))
            .clickable(enabled = false) {}
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = CardSurface,
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (state) {
                    is ExportState.Exporting -> {
                        Box(
                            modifier = Modifier.size(110.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                progress = { (state.progressPercent / 100f).coerceIn(0.02f, 1f) },
                                modifier = Modifier.fillMaxSize(),
                                color = ElectricCyan,
                                trackColor = ElevatedSurface,
                                strokeWidth = 8.dp
                            )
                            Text(
                                text = "${state.progressPercent}%",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = ElectricCyan
                            )
                        }
                        Text(
                            text = "جاري تصدير الفيديو النهائي",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = state.stageAr,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, OutlineSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("cancel_export_button")
                        ) {
                            Text("إلغاء التصدير", color = TextPrimary)
                        }
                    }

                    is ExportState.Completed -> {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(SuccessEmerald.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "تم التصدير",
                                tint = SuccessEmerald,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        Text(
                            text = "تم حفظ المونتاج بنجاح!",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "حُفظ الفيديو في المعرض (Movies/FrameAI) باسم:\n${state.fileName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = { onShare(state.outputUriString) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("share_exported_video_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("مشاركة الفيديو", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, OutlineSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("dismiss_export_button")
                        ) {
                            Text("متابعة التعديل", color = TextPrimary)
                        }
                    }

                    is ExportState.Failed -> {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(ErrorCrimson.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "خطأ في التصدير",
                                tint = ErrorCrimson,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = "تعذّر تصدير الفيديو",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = state.messageAr,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text("إعادة المحاولة", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("إغلاق", color = TextPrimary)
                        }
                    }

                    ExportState.Idle -> Unit
                }
            }
        }
    }
}
