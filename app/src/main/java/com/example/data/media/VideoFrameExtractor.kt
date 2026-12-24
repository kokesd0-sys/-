package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.model.StoryboardFrame
import com.example.data.model.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs

private const val TAG = "VideoFrameExtractor"

class VideoFrameExtractor(private val context: Context) {

    suspend fun extractMetadata(uri: Uri): VideoMetadata = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var width = 1080
        var height = 1920
        var rotation = 0

        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1080
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 1920
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
        } catch (e: Exception) {
            Log.e(TAG, "Failed extracting metadata for $uri", e)
        } finally {
            runCatching { retriever.release() }
        }

        val (displayName, sizeBytes) = queryFileInfo(uri)

        VideoMetadata(
            uriString = uri.toString(),
            displayName = displayName,
            durationMs = durationMs.coerceAtLeast(1000L),
            width = width,
            height = height,
            rotationDegrees = rotation,
            fileSizeBytes = sizeBytes
        )
    }

    suspend fun extractStoryboardFrames(
        uri: Uri,
        durationMs: Long,
        targetCount: Int = 10,
        onProgress: (Float) -> Unit = {}
    ): List<StoryboardFrame> = withContext(Dispatchers.IO) {
        val frames = mutableListOf<StoryboardFrame>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val count = when {
                durationMs < 8_000L -> 6
                durationMs < 20_000L -> 8
                else -> targetCount.coerceIn(8, 12)
            }
            val safeDuration = durationMs.coerceAtLeast(1000L)
            var previousSample: IntArray? = null

            for (i in 0 until count) {
                val fraction = if (count == 1) 0f else i.toFloat() / (count - 1).toFloat()
                val timestampMs = (fraction * (safeDuration - 250L).coerceAtLeast(0L)).toLong()
                val rawBitmap = retriever.getFrameAtTime(
                    timestampMs * 1000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: retriever.getFrameAtTime(timestampMs * 1000L)

                if (rawBitmap != null) {
                    val scaled = scaleDownBitmap(rawBitmap, maxDim = 448)
                    val lumaSample = sampleLumaGrid(scaled)
                    val brightness = lumaSample.average().toInt().coerceIn(0, 255)
                    val motion = previousSample?.let { prev ->
                        val avgDiff = lumaSample.indices.sumOf { idx -> abs(lumaSample[idx] - prev[idx]) } / lumaSample.size
                        (avgDiff / 8).coerceIn(1, 10)
                    } ?: 5
                    previousSample = lumaSample

                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
                    val bytes = out.toByteArray()

                    if (scaled !== rawBitmap) scaled.recycle()
                    rawBitmap.recycle()

                    frames.add(
                        StoryboardFrame(
                            index = i,
                            timestampMs = timestampMs,
                            jpegBytes = bytes,
                            motionScore = motion,
                            brightnessScore = brightness
                        )
                    )
                }
                onProgress((i + 1).toFloat() / count.toFloat())
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed extracting storyboard frames", e)
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    suspend fun extractThumbnail(uri: Uri, timeMs: Long = 500L): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val bmp = retriever.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            bmp?.let { scaleDownBitmap(it, maxDim = 720) }
        } catch (e: Exception) {
            Log.e(TAG, "Thumbnail extraction failed", e)
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun queryFileInfo(uri: Uri): Pair<String, Long> {
        var name = "فيديو جديد"
        var size = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx != -1) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                    }
                    if (sizeIdx != -1) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        return name to size
    }

    private fun scaleDownBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        val largest = maxOf(w, h)
        if (largest <= maxDim) return source
        val scale = maxDim.toFloat() / largest.toFloat()
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun sampleLumaGrid(bitmap: Bitmap): IntArray {
        val cols = 8
        val rows = 8
        val sample = IntArray(cols * rows)
        var idx = 0
        for (y in 0 until rows) {
            val py = ((y + 0.5f) / rows * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
            for (x in 0 until cols) {
                val px = ((x + 0.5f) / cols * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
                val color = bitmap.getPixel(px, py)
                sample[idx++] = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)).toInt()
            }
        }
        return sample
    }
}
