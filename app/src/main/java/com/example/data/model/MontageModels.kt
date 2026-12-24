package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.R
import com.squareup.moshi.JsonClass

enum class MontageStyle(
    val id: String,
    val titleAr: String,
    val subtitleAr: String,
    val previewRes: Int,
    val defaultGrade: ColorGradePreset,
    val defaultAspect: AspectRatioPreset,
    val defaultCaptionStyle: CaptionStylePreset,
    val defaultPacing: PacingPreset,
    val promptGuidance: String
) {
    CINEMATIC(
        id = "cinematic",
        titleAr = "سينمائي",
        subtitleAr = "تلوين درامي وإيقاع متزن",
        previewRes = R.drawable.img_style_cinematic,
        defaultGrade = ColorGradePreset.CINEMATIC_TEAL_AMBER,
        defaultAspect = AspectRatioPreset.LANDSCAPE_16_9,
        defaultCaptionStyle = CaptionStylePreset.CINEMA_BOX,
        defaultPacing = PacingPreset.SLOW_CINEMATIC,
        promptGuidance = "Cinematic storytelling with smooth dramatic pacing, moody teal-and-amber tones, deliberate slow-motion highlights (0.8x-1.0x), and poetic minimal Arabic titles."
    ),
    REELS_FAST(
        id = "reels_fast",
        titleAr = "ريلز سريع",
        subtitleAr = "تقطيع حماسي وعناوين بارزة",
        previewRes = R.drawable.img_style_reels,
        defaultGrade = ColorGradePreset.NEON_REELS,
        defaultAspect = AspectRatioPreset.PORTRAIT_9_16,
        defaultCaptionStyle = CaptionStylePreset.NEON_MODERN,
        defaultPacing = PacingPreset.FAST,
        promptGuidance = "High-retention Instagram Reels / YouTube Shorts montage with punchy 1.2-3s cuts, strong opening hook, dynamic zoom punch-ins (1.08-1.18), energetic speed boosts (1.2x-1.5x), and vibrant modern contrast."
    ),
    AESTHETIC_VLOG(
        id = "aesthetic_vlog",
        titleAr = "فلوق دافئ",
        subtitleAr = "لمسة ذهبية ونعومة عصرية",
        previewRes = R.drawable.img_style_vlog,
        defaultGrade = ColorGradePreset.WARM_GOLDEN,
        defaultAspect = AspectRatioPreset.PORTRAIT_9_16,
        defaultCaptionStyle = CaptionStylePreset.MINIMAL_CLEAN,
        defaultPacing = PacingPreset.BALANCED,
        promptGuidance = "Warm aesthetic lifestyle vlog montage with creamy golden-hour color grading, breezy relaxed transitions, cozy Arabic captions, and natural authentic flow."
    ),
    LUXURY_PROMO(
        id = "luxury_promo",
        titleAr = "إعلاني فاخر",
        subtitleAr = "تباين حاد ولقطات مركّزة",
        previewRes = R.drawable.img_style_cinematic,
        defaultGrade = ColorGradePreset.NOIR_LUXE,
        defaultAspect = AspectRatioPreset.SQUARE_1_1,
        defaultCaptionStyle = CaptionStylePreset.BOLD_POP,
        defaultPacing = PacingPreset.BALANCED,
        promptGuidance = "Sleek luxury commercial edit with sharp visual rhythm, high-contrast crisp framing, commanding short Arabic hook lines, and impactful slow-mo hero moments."
    ),
    TIKTOK_TRENDY(
        id = "tiktok_trendy",
        titleAr = "تيك توك ترندي",
        subtitleAr = "سرعات متغيرة وحيوية عالية",
        previewRes = R.drawable.img_style_reels,
        defaultGrade = ColorGradePreset.VIBRANT_POP,
        defaultAspect = AspectRatioPreset.PORTRAIT_9_16,
        defaultCaptionStyle = CaptionStylePreset.BOLD_POP,
        defaultPacing = PacingPreset.FAST,
        promptGuidance = "Trendy viral TikTok montage with rapid rhythmic cuts synced to visual motion peaks, exciting speed ramps (0.75x drop to 1.6x burst), bold punchy Arabic captions, and vivid pop colors."
    );

    companion object {
        fun fromId(id: String): MontageStyle = entries.find { it.id == id } ?: REELS_FAST
    }
}

enum class AspectRatioPreset(
    val id: String,
    val labelAr: String,
    val ratioCode: String,
    val ratioValue: Float?
) {
    PORTRAIT_9_16("9_16", "ريلز", "9:16", 9f / 16f),
    LANDSCAPE_16_9("16_9", "يوتيوب", "16:9", 16f / 9f),
    SQUARE_1_1("1_1", "مربع", "1:1", 1f),
    ORIGINAL("original", "أصلي", "AUTO", null);

    companion object {
        fun fromId(id: String): AspectRatioPreset = entries.find { it.id == id } ?: PORTRAIT_9_16
    }
}

enum class TargetDurationPreset(
    val id: String,
    val labelAr: String,
    val maxSeconds: Int
) {
    SHORT_15S("15s", "15 ثانية", 15),
    MEDIUM_30S("30s", "30 ثانية", 30),
    FULL_VIDEO("full", "ملخص كامل", 90)
}

enum class PacingPreset(
    val id: String,
    val labelAr: String
) {
    FAST("fast", "سريع وحماسي"),
    BALANCED("balanced", "متوازن وعصري"),
    SLOW_CINEMATIC("slow", "هادئ وسينمائي")
}

enum class CaptionStylePreset(
    val id: String,
    val labelAr: String
) {
    NEON_MODERN("neon", "نيون عصري"),
    CINEMA_BOX("cinema", "صندوق سينمائي"),
    MINIMAL_CLEAN("minimal", "بسيط أنيق"),
    BOLD_POP("bold", "بارز ترندي");

    companion object {
        fun fromId(id: String): CaptionStylePreset = entries.find { it.id == id } ?: NEON_MODERN
    }
}

enum class ColorGradePreset(
    val id: String,
    val labelAr: String,
    val config: ColorGradeConfig
) {
    ORIGINAL(
        id = "original",
        labelAr = "أصلي",
        config = ColorGradeConfig("أصلي", contrast = 0f, saturation = 0f, brightness = 0f, redScale = 1f, greenScale = 1f, blueScale = 1f)
    ),
    CINEMATIC_TEAL_AMBER(
        id = "teal_amber",
        labelAr = "سينمائي",
        config = ColorGradeConfig("سينمائي درامي", contrast = 0.22f, saturation = 0.12f, brightness = -0.04f, redScale = 1.07f, greenScale = 0.99f, blueScale = 1.06f)
    ),
    NEON_REELS(
        id = "neon_reels",
        labelAr = "نيون ريلز",
        config = ColorGradeConfig("نيون ريلز", contrast = 0.28f, saturation = 0.34f, brightness = 0.02f, redScale = 1.04f, greenScale = 0.97f, blueScale = 1.12f)
    ),
    WARM_GOLDEN(
        id = "warm_golden",
        labelAr = "ذهبي دافئ",
        config = ColorGradeConfig("ذهبي دافئ", contrast = 0.10f, saturation = 0.16f, brightness = 0.05f, redScale = 1.12f, greenScale = 1.03f, blueScale = 0.88f)
    ),
    NOIR_LUXE(
        id = "noir_luxe",
        labelAr = "أحادي فاخر",
        config = ColorGradeConfig("أحادي فاخر", contrast = 0.38f, saturation = -0.95f, brightness = -0.03f, redScale = 1.02f, greenScale = 1.02f, blueScale = 1.04f)
    ),
    VIBRANT_POP(
        id = "vibrant_pop",
        labelAr = "ألوان حية",
        config = ColorGradeConfig("ألوان حية", contrast = 0.18f, saturation = 0.48f, brightness = 0.03f, redScale = 1.05f, greenScale = 1.02f, blueScale = 1.05f)
    )
}

data class VideoMetadata(
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val fileSizeBytes: Long
) {
    val effectiveWidth: Int get() = if (rotationDegrees == 90 || rotationDegrees == 270) height else width
    val effectiveHeight: Int get() = if (rotationDegrees == 90 || rotationDegrees == 270) width else height
}

data class StoryboardFrame(
    val index: Int,
    val timestampMs: Long,
    val jpegBytes: ByteArray,
    val motionScore: Int,
    val brightnessScore: Int
)

@JsonClass(generateAdapter = true)
data class ColorGradeConfig(
    val name: String = "سينمائي",
    val contrast: Float = 0.18f,
    val saturation: Float = 0.16f,
    val brightness: Float = 0f,
    val redScale: Float = 1.04f,
    val greenScale: Float = 1.0f,
    val blueScale: Float = 1.02f
)

@JsonClass(generateAdapter = true)
data class EditSegment(
    val id: Int,
    val startMs: Long,
    val endMs: Long,
    val speed: Float = 1.0f,
    val scale: Float = 1.0f,
    val transitionStyle: String = "قطع حاد",
    val caption: String = "",
    val reason: String = "",
    val energyScore: Int = 7
) {
    val rawDurationMs: Long get() = (endMs - startMs).coerceAtLeast(300L)
    val effectiveDurationMs: Long get() = (rawDurationMs / speed.coerceIn(0.5f, 2.5f)).toLong().coerceAtLeast(250L)
}

@JsonClass(generateAdapter = true)
data class MontagePlan(
    val projectTitle: String,
    val hookText: String,
    val summary: String,
    val suggestedMusicMood: String,
    val colorGrade: ColorGradeConfig,
    val captionStyleId: String = CaptionStylePreset.NEON_MODERN.id,
    val showCaptions: Boolean = true,
    val muteOriginalAudio: Boolean = false,
    val aspectRatioId: String = AspectRatioPreset.PORTRAIT_9_16.id,
    val musicTrackUri: String? = null,
    val musicTrackName: String? = null,
    val segments: List<EditSegment>
) {
    val totalEffectiveDurationMs: Long get() = segments.sumOf { it.effectiveDurationMs }
    val aspectRatioPreset: AspectRatioPreset get() = AspectRatioPreset.fromId(aspectRatioId)
    val captionStylePreset: CaptionStylePreset get() = CaptionStylePreset.fromId(captionStyleId)
}

@Entity(tableName = "montage_projects")
data class MontageProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val sourceVideoUri: String,
    val sourceVideoName: String,
    val styleId: String,
    val summary: String,
    val planJson: String,
    val originalDurationMs: Long,
    val editedDurationMs: Long,
    val segmentCount: Int,
    val exportedVideoUri: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

sealed interface AiAnalysisState {
    data object Idle : AiAnalysisState
    data class ExtractingFrames(val progress: Float, val messageAr: String) : AiAnalysisState
    data class Thinking(val statusAr: String, val streamedPreview: String) : AiAnalysisState
    data class Error(val messageAr: String) : AiAnalysisState
}

sealed interface ExportState {
    data object Idle : ExportState
    data class Exporting(val progressPercent: Int, val stageAr: String) : ExportState
    data class Completed(val outputUriString: String, val fileName: String) : ExportState
    data class Failed(val messageAr: String) : ExportState
}
