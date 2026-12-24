package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SpeedChangingAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.model.AspectRatioPreset
import com.example.data.model.ExportState
import com.example.data.model.MontagePlan
import com.example.data.model.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val TAG = "VideoExportEngine"

@OptIn(UnstableApi::class)
class VideoExportEngine(private val context: Context) {

    private val captionRenderer = CaptionBitmapRenderer(context)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null
    private var progressRunnable: Runnable? = null
    private val allocatedBitmaps = mutableListOf<Bitmap>()

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    fun resetState() {
        stopProgressPolling()
        _exportState.value = ExportState.Idle
    }

    fun cancelExport() {
        mainHandler.post {
            stopProgressPolling()
            runCatching { activeTransformer?.cancel() }
            activeTransformer = null
            recycleBitmaps()
            _exportState.value = ExportState.Idle
        }
    }

    fun startExport(
        sourceMetadata: VideoMetadata,
        plan: MontagePlan
    ) {
        mainHandler.post {
            cancelInternal()
            recycleBitmaps()

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "FrameAI_$timestamp.mp4"
            val tempFile = File(exportDir, fileName)
            if (tempFile.exists()) tempFile.delete()

            _exportState.value = ExportState.Exporting(2, "جاري تجهيز المقاطع والمؤثرات...")

            try {
                val (targetW, targetH) = resolveOutputResolution(plan.aspectRatioPreset, sourceMetadata)
                val sourceUri = Uri.parse(sourceMetadata.uriString)
                val grade = plan.colorGrade

                val editedItems = plan.segments.mapIndexed { index, segment ->
                    val clippingConfig = MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(segment.startMs.coerceAtLeast(0L))
                        .setEndPositionMs(segment.endMs.coerceAtLeast(segment.startMs + 400L))
                        .build()

                    val mediaItem = MediaItem.Builder()
                        .setUri(sourceUri)
                        .setClippingConfiguration(clippingConfig)
                        .build()

                    val videoEffects = mutableListOf<Effect>()
                    val audioProcessors = mutableListOf<AudioProcessor>()

                    // Aspect ratio & output framing
                    videoEffects.add(
                        Presentation.createForWidthAndHeight(
                            targetW,
                            targetH,
                            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                        )
                    )

                    // Dynamic punch-in zoom per segment
                    if (segment.scale > 1.01f) {
                        videoEffects.add(
                            ScaleAndRotateTransformation.Builder()
                                .setScale(segment.scale, segment.scale)
                                .build()
                        )
                    }

                    // Color grading
                    if (abs(grade.contrast) > 0.01f) {
                        videoEffects.add(Contrast(grade.contrast.coerceIn(-0.9f, 0.9f)))
                    }
                    if (abs(grade.saturation) > 0.01f || abs(grade.brightness) > 0.01f) {
                        videoEffects.add(
                            HslAdjustment.Builder()
                                .adjustSaturation((grade.saturation * 100f).coerceIn(-100f, 100f))
                                .adjustLightness((grade.brightness * 100f).coerceIn(-50f, 50f))
                                .build()
                        )
                    }
                    if (abs(grade.redScale - 1f) > 0.01f || abs(grade.greenScale - 1f) > 0.01f || abs(grade.blueScale - 1f) > 0.01f) {
                        videoEffects.add(
                            RgbAdjustment.Builder()
                                .setRedScale(grade.redScale.coerceIn(0.6f, 1.4f))
                                .setGreenScale(grade.greenScale.coerceIn(0.6f, 1.4f))
                                .setBlueScale(grade.blueScale.coerceIn(0.6f, 1.4f))
                                .build()
                        )
                    }

                    // Speed ramp
                    val safeSpeed = segment.speed.coerceIn(0.5f, 2.0f)
                    if (abs(safeSpeed - 1f) > 0.04f) {
                        videoEffects.add(SpeedChangeEffect(safeSpeed))
                        if (!plan.muteOriginalAudio) {
                            val constantSpeedProvider = object : SpeedProvider {
                                override fun getSpeed(timeUs: Long): Float = safeSpeed
                                override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
                            }
                            audioProcessors.add(SpeedChangingAudioProcessor(constantSpeedProvider))
                        }
                    }

                    // Baked-in Arabic kinetic captions & opening hook
                    if (plan.showCaptions) {
                        val overlays = mutableListOf<TextureOverlay>()
                        if (index == 0 && plan.hookText.isNotBlank()) {
                            captionRenderer.renderCaptionOverlay(
                                text = plan.hookText,
                                style = plan.captionStylePreset,
                                targetVideoWidth = targetW,
                                isHook = true
                            )?.let { hookBmp ->
                                allocatedBitmaps.add(hookBmp)
                                val hookSettings: StaticOverlaySettings = StaticOverlaySettings.Builder()
                                    .setBackgroundFrameAnchor(0f, 0.56f)
                                    .setOverlayFrameAnchor(0f, 0f)
                                    .build()
                                overlays.add(BitmapOverlay.createStaticBitmapOverlay(hookBmp, hookSettings))
                            }
                        }

                        if (segment.caption.isNotBlank()) {
                            captionRenderer.renderCaptionOverlay(
                                text = segment.caption,
                                style = plan.captionStylePreset,
                                targetVideoWidth = targetW,
                                isHook = false
                            )?.let { capBmp ->
                                allocatedBitmaps.add(capBmp)
                                val capSettings: StaticOverlaySettings = StaticOverlaySettings.Builder()
                                    .setBackgroundFrameAnchor(0f, -0.60f)
                                    .setOverlayFrameAnchor(0f, 0f)
                                    .build()
                                overlays.add(BitmapOverlay.createStaticBitmapOverlay(capBmp, capSettings))
                            }
                        }

                        if (overlays.isNotEmpty()) {
                            videoEffects.add(OverlayEffect(overlays))
                        }
                    }

                    EditedMediaItem.Builder(mediaItem)
                        .setRemoveAudio(plan.muteOriginalAudio)
                        .setEffects(Effects(audioProcessors, videoEffects))
                        .build()
                }

                val sequences = mutableListOf<EditedMediaItemSequence>()
                val videoSequence = if (plan.muteOriginalAudio) {
                    EditedMediaItemSequence.withVideoFrom(editedItems)
                } else {
                    EditedMediaItemSequence.withAudioAndVideoFrom(editedItems)
                }
                sequences.add(videoSequence)

                val musicUri = plan.musicTrackUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                if (musicUri != null) {
                    val audioItem = EditedMediaItem.Builder(MediaItem.fromUri(musicUri)).build()
                    val audioSequence = EditedMediaItemSequence.withAudioFrom(listOf(audioItem))
                        .buildUpon()
                        .setIsLooping(true)
                        .build()
                    sequences.add(audioSequence)
                }

                val composition = Composition.Builder(sequences)
                    .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
                    .build()

                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            stopProgressPolling()
                            activeTransformer = null
                            recycleBitmaps()
                            val savedUri = saveToGalleryOrProvider(tempFile, fileName)
                            _exportState.value = ExportState.Completed(
                                outputUriString = savedUri.toString(),
                                fileName = fileName
                            )
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            stopProgressPolling()
                            activeTransformer = null
                            recycleBitmaps()
                            Log.e(TAG, "Media3 export failed", exportException)
                            _exportState.value = ExportState.Failed(
                                messageAr = "تعذّر تصدير الفيديو: ${exportException.localizedMessage ?: "خطأ غير متوقع"}"
                            )
                        }
                    })
                    .build()

                activeTransformer = transformer
                transformer.start(composition, tempFile.absolutePath)
                startProgressPolling(transformer)
            } catch (e: Exception) {
                stopProgressPolling()
                recycleBitmaps()
                Log.e(TAG, "Error preparing export", e)
                _exportState.value = ExportState.Failed(
                    messageAr = "حدث خطأ أثناء تجهيز التصدير: ${e.localizedMessage ?: "حاول مجددًا"}"
                )
            }
        }
    }

    private fun startProgressPolling(transformer: Transformer) {
        val progressHolder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                val state = transformer.getProgress(progressHolder)
                val pct = if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    progressHolder.progress.coerceIn(0, 99)
                } else {
                    (_exportState.value as? ExportState.Exporting)?.progressPercent ?: 5
                }
                val stage = when {
                    pct < 30 -> "جاري قصّ المشاهد الذكية..."
                    pct < 65 -> "تطبيق التلوين السينمائي والانتقالات..."
                    pct < 92 -> "دمج النصوص العربية والصوت..."
                    else -> "اللمسات الأخيرة وحفظ الفيديو..."
                }
                _exportState.value = ExportState.Exporting(pct, stage)
                mainHandler.postDelayed(this, 250L)
            }
        }
        progressRunnable = runnable
        mainHandler.postDelayed(runnable, 250L)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun cancelInternal() {
        stopProgressPolling()
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
    }

    private fun recycleBitmaps() {
        allocatedBitmaps.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
        allocatedBitmaps.clear()
    }

    private fun resolveOutputResolution(
        aspectRatio: AspectRatioPreset,
        source: VideoMetadata
    ): Pair<Int, Int> {
        return when (aspectRatio) {
            AspectRatioPreset.PORTRAIT_9_16 -> 720 to 1280
            AspectRatioPreset.LANDSCAPE_16_9 -> 1280 to 720
            AspectRatioPreset.SQUARE_1_1 -> 1080 to 1080
            AspectRatioPreset.ORIGINAL -> {
                val w = source.effectiveWidth.coerceAtLeast(360)
                val h = source.effectiveHeight.coerceAtLeast(360)
                val ratio = w.toFloat() / h.toFloat()
                if (ratio >= 1f) {
                    val outW = 1280
                    val outH = (outW / ratio).toInt().makeEven()
                    outW to outH
                } else {
                    val outH = 1280
                    val outW = (outH * ratio).toInt().makeEven()
                    outW to outH
                }
            }
        }
    }

    private fun Int.makeEven(): Int = if (this % 2 == 0) this else this + 1

    private fun saveToGalleryOrProvider(tempFile: File, fileName: String): Uri {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/FrameAI")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val uri = resolver.insert(collection, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        tempFile.inputStream().use { input ->
                            input.copyTo(out)
                        }
                    }
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return uri
                }
            }.onFailure {
                Log.w(TAG, "MediaStore save failed, falling back to FileProvider", it)
            }
        }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
    }

    suspend fun getExportedSizeLabel(uriString: String): String = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            val bytes = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
            if (bytes > 0) {
                val mb = bytes / (1024.0 * 1024.0)
                String.format(Locale.US, "%.1f MB", mb)
            } else ""
        }.getOrDefault("")
    }
}
