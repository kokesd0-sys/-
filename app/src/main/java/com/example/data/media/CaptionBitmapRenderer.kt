package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.CaptionStylePreset
import kotlin.math.ceil

class CaptionBitmapRenderer(private val context: Context) {

    private val cairoTypeface: Typeface by lazy {
        ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT_BOLD
    }

    fun renderCaptionOverlay(
        text: String,
        style: CaptionStylePreset,
        targetVideoWidth: Int,
        isHook: Boolean = false
    ): Bitmap? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null

        val maxOverlayWidth = (targetVideoWidth * 0.86f).toInt().coerceIn(320, 1200)
        val horizontalPadding = if (isHook) 40f else 32f
        val verticalPadding = if (isHook) 22f else 18f
        val textSizePx = when {
            isHook -> (targetVideoWidth * 0.056f).coerceIn(28f, 64f)
            style == CaptionStylePreset.BOLD_POP -> (targetVideoWidth * 0.050f).coerceIn(26f, 58f)
            else -> (targetVideoWidth * 0.044f).coerceIn(24f, 50f)
        }

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
            textSize = textSizePx
            color = when (style) {
                CaptionStylePreset.NEON_MODERN -> if (isHook) Color.parseColor("#0B0D14") else Color.WHITE
                CaptionStylePreset.BOLD_POP -> Color.parseColor("#0B0D14")
                CaptionStylePreset.CINEMA_BOX -> Color.parseColor("#F5F7FC")
                CaptionStylePreset.MINIMAL_CLEAN -> Color.WHITE
            }
            if (style == CaptionStylePreset.MINIMAL_CLEAN) {
                setShadowLayer(12f, 0f, 3f, Color.argb(210, 0, 0, 0))
            }
        }

        val innerWidth = (maxOverlayWidth - horizontalPadding * 2).toInt().coerceAtLeast(160)
        val staticLayout = StaticLayout.Builder.obtain(trimmed, 0, trimmed.length, textPaint, innerWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(4f, 1.05f)
            .setIncludePad(true)
            .build()

        var maxLineWidth = 0f
        for (i in 0 until staticLayout.lineCount) {
            maxLineWidth = maxOf(maxLineWidth, staticLayout.getLineWidth(i))
        }

        val boxWidth = (maxLineWidth + horizontalPadding * 2).coerceIn(140f, maxOverlayWidth.toFloat())
        val boxHeight = (staticLayout.height + verticalPadding * 2)
        val shadowMargin = 14f

        val bmpWidth = ceil(boxWidth + shadowMargin * 2).toInt().coerceAtLeast(1)
        val bmpHeight = ceil(boxHeight + shadowMargin * 2).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val rect = RectF(shadowMargin, shadowMargin, shadowMargin + boxWidth, shadowMargin + boxHeight)
        val cornerRadius = when (style) {
            CaptionStylePreset.CINEMA_BOX -> 18f
            CaptionStylePreset.BOLD_POP -> 22f
            else -> 28f
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = 3f
        }

        when (style) {
            CaptionStylePreset.NEON_MODERN -> {
                if (isHook) {
                    bgPaint.shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        Color.parseColor("#00E5FF"),
                        Color.parseColor("#7C4DFF"),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)
                } else {
                    bgPaint.color = Color.argb(205, 11, 13, 20)
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)
                    borderPaint.color = Color.argb(220, 0, 229, 255)
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)
                }
            }
            CaptionStylePreset.CINEMA_BOX -> {
                bgPaint.color = Color.argb(185, 8, 10, 16)
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)
                borderPaint.color = Color.argb(120, 255, 171, 64)
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)
            }
            CaptionStylePreset.BOLD_POP -> {
                bgPaint.color = if (isHook) Color.parseColor("#FFAB40") else Color.parseColor("#00E5FF")
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)
            }
            CaptionStylePreset.MINIMAL_CLEAN -> {
                bgPaint.color = Color.argb(115, 10, 12, 18)
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)
            }
        }

        val textTranslateX = shadowMargin + (boxWidth - innerWidth) / 2f
        val textTranslateY = shadowMargin + verticalPadding
        canvas.save()
        canvas.translate(textTranslateX, textTranslateY)
        staticLayout.draw(canvas)
        canvas.restore()

        return bitmap
    }
}
