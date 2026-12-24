package com.example.data.ai

import android.util.Log
import com.example.data.model.AspectRatioPreset
import com.example.data.model.ColorGradeConfig
import com.example.data.model.EditSegment
import com.example.data.model.MontagePlan
import com.example.data.model.MontageStyle
import com.example.data.model.PacingPreset
import com.example.data.model.StoryboardFrame
import com.example.data.model.TargetDurationPreset
import com.example.data.model.VideoMetadata
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "VideoAnalysisRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class VideoAnalysisRepository {

    private val montageSchema = Schema.obj(
        properties = mapOf(
            "projectTitle" to Schema.string(description = "Catchy short Arabic title for this edited video montage (2 to 5 words)"),
            "hookText" to Schema.string(description = "Ultra punchy Arabic opening hook overlay (2 to 5 words, modern social media tone)"),
            "summary" to Schema.string(description = "Concise Arabic explanation of the creative montage plan and pacing (1 to 2 sentences)"),
            "suggestedMusicMood" to Schema.string(description = "Short Arabic music recommendation with energy/BPM feel"),
            "colorGrade" to Schema.obj(
                properties = mapOf(
                    "name" to Schema.string(description = "Short Arabic name for the color grade"),
                    "contrast" to Schema.double(description = "Contrast adjustment from -0.25 to 0.45"),
                    "saturation" to Schema.double(description = "Saturation adjustment from -0.8 to 0.55"),
                    "brightness" to Schema.double(description = "Brightness adjustment from -0.12 to 0.12"),
                    "redScale" to Schema.double(description = "Red channel multiplier from 0.85 to 1.18"),
                    "greenScale" to Schema.double(description = "Green channel multiplier from 0.88 to 1.12"),
                    "blueScale" to Schema.double(description = "Blue channel multiplier from 0.82 to 1.20")
                )
            ),
            "segments" to Schema.array(
                description = "Ordered montage cuts using timestamps within [0, videoDurationMs]. Aim for 4 to 8 engaging modern cuts without exceeding target duration.",
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer(description = "Segment start time in milliseconds in the source video"),
                        "endMs" to Schema.integer(description = "Segment end time in milliseconds in the source video, strictly greater than startMs"),
                        "speed" to Schema.double(description = "Playback speed from 0.75 (cinematic slow-mo) to 1.65 (energetic fast cut)"),
                        "scale" to Schema.double(description = "Dynamic framing punch-in zoom from 1.0 to 1.22"),
                        "transitionStyle" to Schema.string(description = "One of: قطع حاد, تكبير ديناميكي, فلاش ضوئي, تلاشي ناعم"),
                        "caption" to Schema.string(description = "Very short catchy Arabic on-screen caption (0 to 5 words) matching what happens in this clip"),
                        "reason" to Schema.string(description = "Brief Arabic reason why this shot was selected"),
                        "energyScore" to Schema.integer(description = "Excitement score from 1 to 10")
                    )
                )
            )
        )
    )

    private fun createConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = montageSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun generateMontagePlan(
        metadata: VideoMetadata,
        frames: List<StoryboardFrame>,
        style: MontageStyle,
        aspectRatio: AspectRatioPreset,
        targetDuration: TargetDurationPreset,
        pacing: PacingPreset,
        userPrompt: String,
        onStreamUpdate: (String) -> Unit = {}
    ): MontagePlan {
        val frameIndexLines = frames.joinToString("\n") { frame ->
            "- Frame #${frame.index + 1}: timestamp=${frame.timestampMs}ms (${formatSec(frame.timestampMs)}), motionEnergy=${frame.motionScore}/10, brightness=${frame.brightnessScore}/255"
        }

        val targetMaxSec = minOf(targetDuration.maxSeconds, ((metadata.durationMs / 1000L).toInt()).coerceAtLeast(3))

        val promptContent = content {
            text(
                """
You are an elite, trendy Arabic AI video director and montage editor creating a complete modern edit plan.
Analyze the attached chronological video storyboard keyframes carefully — observe the actual visual subjects, lighting, action peaks, scene changes, and composition.

VIDEO METADATA:
- Duration: ${metadata.durationMs}ms (${formatSec(metadata.durationMs)})
- Resolution: ${metadata.effectiveWidth}x${metadata.effectiveHeight}
- Frame Timeline & Objective Motion Energy:
$frameIndexLines

USER CREATIVE BRIEF:
- Montage Style: ${style.titleAr} — ${style.promptGuidance}
- Output Aspect Ratio: ${aspectRatio.ratioCode} (${aspectRatio.labelAr})
- Target Final Edited Length: roughly up to ${targetMaxSec} seconds (never exceed source duration ${metadata.durationMs}ms)
- Cut Pacing: ${pacing.labelAr}
- Extra User Direction: ${userPrompt.ifBlank { "اصنع مونتاجًا عصريًا وجذابًا بأفضل اللقطات وأقوى بداية." }}

STRICT EDITING RULES:
1. All strings (titles, hook, summary, captions, reasons, music mood, grade name) MUST be in crisp, modern, natural Arabic.
2. Every segment's startMs and endMs MUST lie strictly within [0, ${metadata.durationMs}].
3. Prefer high-energy, visually interesting moments and eliminate dull pauses. Lead with the strongest hook clip.
4. Vary speed (e.g., 0.8x slow-mo for peak beauty/action, 1.25x-1.5x for energetic B-roll) and framing scale (1.0 to 1.2) to create modern dynamic rhythm.
5. Make captions punchy, short (max 5 words), and directly reflective of what is visually seen in the keyframes.
6. Return 3 to 8 well-paced segments covering the story arc. Do NOT leave segments overlapping identically.
                """.trimIndent()
            )
            frames.forEach { frame ->
                inlineData(frame.jpegBytes, "image/jpeg")
            }
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamUpdate(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("لم يرجع الذكاء الاصطناعي خطة مونتاج. حاول مرة أخرى.")
        }

        return parseAndSanitizePlan(
            jsonString = jsonText,
            sourceDurationMs = metadata.durationMs,
            aspectRatio = aspectRatio,
            style = style
        )
    }

    suspend fun refineMontagePlan(
        currentPlan: MontagePlan,
        sourceDurationMs: Long,
        userInstruction: String,
        onStreamUpdate: (String) -> Unit = {}
    ): MontagePlan {
        val currentSummary = buildString {
            appendLine("Title: ${currentPlan.projectTitle}")
            appendLine("Hook: ${currentPlan.hookText}")
            appendLine("ColorGrade: name=${currentPlan.colorGrade.name}, contrast=${currentPlan.colorGrade.contrast}, saturation=${currentPlan.colorGrade.saturation}, brightness=${currentPlan.colorGrade.brightness}")
            appendLine("Segments (${currentPlan.segments.size}):")
            currentPlan.segments.forEachIndexed { idx, s ->
                appendLine("  ${idx + 1}. ${s.startMs}ms..${s.endMs}ms | speed=${s.speed}x | scale=${s.scale} | transition=${s.transitionStyle} | caption=${s.caption} | energy=${s.energyScore}")
            }
        }

        val prompt = """
You are refining an existing modern Arabic video montage edit plan according to the user's request.
SOURCE VIDEO DURATION: ${sourceDurationMs}ms

CURRENT EDIT PLAN:
$currentSummary

USER REFINEMENT REQUEST (Arabic):
"$userInstruction"

Apply the user's creative direction thoughtfully across pacing, speeds, zoom punch-ins, color grading, hook text, and Arabic captions.
Keep ALL segment timestamps strictly within [0, $sourceDurationMs] and ensure endMs > startMs + 400.
Keep all user-facing text in modern, catchy Arabic.
        """.trimIndent()

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamUpdate(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("لم يرجع الذكاء الاصطناعي تعديلًا. حاول مرة أخرى.")
        }

        val refined = parseAndSanitizePlan(
            jsonString = jsonText,
            sourceDurationMs = sourceDurationMs,
            aspectRatio = currentPlan.aspectRatioPreset,
            style = MontageStyle.REELS_FAST
        )

        return refined.copy(
            captionStyleId = currentPlan.captionStyleId,
            showCaptions = currentPlan.showCaptions,
            muteOriginalAudio = currentPlan.muteOriginalAudio,
            musicTrackUri = currentPlan.musicTrackUri,
            musicTrackName = currentPlan.musicTrackName
        )
    }

    private fun parseAndSanitizePlan(
        jsonString: String,
        sourceDurationMs: Long,
        aspectRatio: AspectRatioPreset,
        style: MontageStyle
    ): MontagePlan {
        val json = JSONObject(jsonString)
        val projectTitle = json.optString("projectTitle").ifBlank { "مونتاج ${style.titleAr}" }
        val hookText = json.optString("hookText").ifBlank { "شاهد للنهاية" }
        val summary = json.optString("summary").ifBlank { "تم اختيار أفضل اللحظات وتنسيقها بإيقاع عصري." }
        val suggestedMusicMood = json.optString("suggestedMusicMood").ifBlank { "إيقاع عصري متوازن" }

        val gradeObj = json.optJSONObject("colorGrade")
        val colorGrade = if (gradeObj != null) {
            ColorGradeConfig(
                name = gradeObj.optString("name").ifBlank { style.defaultGrade.labelAr },
                contrast = gradeObj.optDouble("contrast", 0.18).toFloat().coerceIn(-0.4f, 0.5f),
                saturation = gradeObj.optDouble("saturation", 0.16).toFloat().coerceIn(-1.0f, 0.7f),
                brightness = gradeObj.optDouble("brightness", 0.0).toFloat().coerceIn(-0.2f, 0.2f),
                redScale = gradeObj.optDouble("redScale", 1.03).toFloat().coerceIn(0.8f, 1.25f),
                greenScale = gradeObj.optDouble("greenScale", 1.0).toFloat().coerceIn(0.8f, 1.2f),
                blueScale = gradeObj.optDouble("blueScale", 1.02).toFloat().coerceIn(0.8f, 1.25f)
            )
        } else {
            style.defaultGrade.config
        }

        val segmentsArr = json.optJSONArray("segments")
        val rawSegments = mutableListOf<EditSegment>()
        if (segmentsArr != null) {
            for (i in 0 until segmentsArr.length()) {
                val obj = segmentsArr.optJSONObject(i) ?: continue
                val maxDur = sourceDurationMs.coerceAtLeast(1000L)
                val rawStart = obj.optLong("startMs", 0L).coerceIn(0L, maxDur - 500L)
                val rawEnd = obj.optLong("endMs", rawStart + 2500L).coerceIn(rawStart + 500L, maxDur)
                val speed = obj.optDouble("speed", 1.0).toFloat().coerceIn(0.65f, 1.85f)
                val scale = obj.optDouble("scale", 1.0).toFloat().coerceIn(1.0f, 1.25f)
                val transition = obj.optString("transitionStyle").ifBlank { "قطع حاد" }
                val caption = obj.optString("caption").trim()
                val reason = obj.optString("reason").trim()
                val energy = obj.optInt("energyScore", 7).coerceIn(1, 10)

                rawSegments.add(
                    EditSegment(
                        id = i + 1,
                        startMs = rawStart,
                        endMs = rawEnd,
                        speed = speed,
                        scale = scale,
                        transitionStyle = transition,
                        caption = caption,
                        reason = reason,
                        energyScore = energy
                    )
                )
            }
        }

        val sanitizedSegments = if (rawSegments.isNotEmpty()) {
            rawSegments
        } else {
            listOf(
                EditSegment(
                    id = 1,
                    startMs = 0L,
                    endMs = sourceDurationMs.coerceAtMost(15_000L),
                    speed = 1.0f,
                    scale = 1.05f,
                    transitionStyle = "قطع حاد",
                    caption = hookText,
                    reason = "مقطع أساسي مختار",
                    energyScore = 8
                )
            )
        }

        return MontagePlan(
            projectTitle = projectTitle,
            hookText = hookText,
            summary = summary,
            suggestedMusicMood = suggestedMusicMood,
            colorGrade = colorGrade,
            captionStyleId = style.defaultCaptionStyle.id,
            showCaptions = true,
            muteOriginalAudio = false,
            aspectRatioId = aspectRatio.id,
            segments = sanitizedSegments
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun formatSec(ms: Long): String {
        val totalSec = ms / 1000.0
        return String.format(java.util.Locale.US, "%.1fs", totalSec)
    }
}
