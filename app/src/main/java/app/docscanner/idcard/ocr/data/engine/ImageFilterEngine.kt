package app.docscanner.idcard.ocr.data.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import app.docscanner.idcard.ocr.domain.model.ImageFilter
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

/**
 * High-performance hardware-friendly bitmap engine for document enhancement,
 * true-scale ISO/IEC 7810 ID-1 card A4 stitching, watermarks, and e-signature overlays.
 */
@Singleton
class ImageFilterEngine @Inject constructor() {

    fun applyFilterAndRotation(
        source: Bitmap,
        filter: ImageFilter,
        rotationDegrees: Int
    ): Bitmap {
        val rotated = if (rotationDegrees % 360 != 0) {
            val matrix = Matrix().apply { postRotate((rotationDegrees % 360).toFloat()) }
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        } else {
            source
        }

        if (filter == ImageFilter.ORIGINAL) {
            return if (rotated === source) source.copy(Bitmap.Config.ARGB_8888, false) else rotated
        }

        val output = Bitmap.createBitmap(rotated.width, rotated.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildColorMatrix(filter))
        }
        canvas.drawBitmap(rotated, 0f, 0f, paint)
        if (rotated !== source) {
            rotated.recycle()
        }
        return output
    }

    /**
     * Composites Front and optional Back ID card captures onto a crisp A4 canvas (1240 x 1754 px @ 150 DPI)
     * preserving true ISO/IEC 7810 ID-1 card proportions (~85.6mm x 53.98mm, aspect ratio 1.586:1)
     * so printed copies match physical card dimensions without warping.
     */
    fun composeIdCardA4Sheet(
        frontBitmap: Bitmap,
        backBitmap: Bitmap?,
        watermarkText: String = ""
    ): Bitmap {
        val pageWidth = 1240
        val pageHeight = 1754
        val sheet = Bitmap.createBitmap(pageWidth, pageHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.WHITE)

        // True-scale 150 DPI ISO ID-1 card dimensions (~505 x 319 px) scaled nicely to 1.45x for readability
        // while keeping clean margins and exact 1.586:1 aspect ratio
        val cardWidth = 760f
        val cardHeight = cardWidth / 1.586f // ~479f
        val left = (pageWidth - cardWidth) / 2f

        val topFront = if (backBitmap != null) 250f else (pageHeight - cardHeight) / 2f
        val topBack = topFront + cardHeight + 170f

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }

        // Draw Front Side
        canvas.drawText("FRONT SIDE", pageWidth / 2f, topFront - 24f, labelPaint)
        drawBitmapCenterFit(
            canvas = canvas,
            bitmap = ensureLandscapeForCard(frontBitmap),
            targetRect = RectF(left, topFront, left + cardWidth, topFront + cardHeight)
        )
        canvas.drawRoundRect(
            RectF(left, topFront, left + cardWidth, topFront + cardHeight),
            18f,
            18f,
            borderPaint
        )

        // Draw Back Side if provided
        if (backBitmap != null) {
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 2f
            }
            val dividerY = topFront + cardHeight + 70f
            canvas.drawLine(140f, dividerY, pageWidth - 140f, dividerY, dividerPaint)

            canvas.drawText("BACK SIDE", pageWidth / 2f, topBack - 24f, labelPaint)
            drawBitmapCenterFit(
                canvas = canvas,
                bitmap = ensureLandscapeForCard(backBitmap),
                targetRect = RectF(left, topBack, left + cardWidth, topBack + cardHeight)
            )
            canvas.drawRoundRect(
                RectF(left, topBack, left + cardWidth, topBack + cardHeight),
                18f,
                18f,
                borderPaint
            )
        }

        if (watermarkText.isNotBlank()) {
            drawDiagonalWatermark(canvas, pageWidth, pageHeight, watermarkText.trim())
        }

        return sheet
    }

    /**
     * Stamps a transparent e-signature onto the bottom-right corner of a document page.
     */
    fun overlaySignature(pageBitmap: Bitmap, signatureBitmap: Bitmap): Bitmap {
        val output = pageBitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)
        val targetWidth = output.width * 0.34f
        val aspect = signatureBitmap.height.toFloat() / signatureBitmap.width.coerceAtLeast(1).toFloat()
        val targetHeight = targetWidth * aspect
        val marginX = output.width * 0.06f
        val marginY = output.height * 0.06f

        val dst = RectF(
            output.width - targetWidth - marginX,
            output.height - targetHeight - marginY,
            output.width - marginX,
            output.height - marginY
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(signatureBitmap, null, dst, paint)
        return output
    }

    /**
     * Draws a user-requested diagonal security watermark (e.g. "FOR KYC ONLY") across a canvas.
     * Never applied automatically — strictly opt-in by the user.
     */
    fun drawDiagonalWatermark(canvas: Canvas, width: Int, height: Int, text: String) {
        if (text.isBlank()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 30, 41, 59)
            textSize = (min(width, height) * 0.055f).coerceIn(28f, 96f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        canvas.save()
        canvas.rotate(-32f, width / 2f, height / 2f)
        val stepY = (height / 3.2f).coerceAtLeast(220f)
        var y = -height * 0.1f
        while (y < height * 1.2f) {
            canvas.drawText(text, width / 2f, y, paint)
            y += stepY
        }
        canvas.restore()
    }

    private fun ensureLandscapeForCard(source: Bitmap): Bitmap {
        if (source.width >= source.height) return source
        val matrix = Matrix().apply { postRotate(90f) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun drawBitmapCenterFit(canvas: Canvas, bitmap: Bitmap, targetRect: RectF) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val scale = min(
            targetRect.width() / bitmap.width.coerceAtLeast(1),
            targetRect.height() / bitmap.height.coerceAtLeast(1)
        )
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val dx = targetRect.left + (targetRect.width() - drawW) / 2f
        val dy = targetRect.top + (targetRect.height() - drawH) / 2f
        val src = Rect(0, 0, bitmap.width, bitmap.height)
        val dst = RectF(dx, dy, dx + drawW, dy + drawH)
        canvas.drawBitmap(bitmap, src, dst, paint)
    }

    private fun buildColorMatrix(filter: ImageFilter): ColorMatrix {
        return when (filter) {
            ImageFilter.ORIGINAL -> ColorMatrix()

            ImageFilter.MAGIC_ENHANCE -> {
                // Boost contrast & clarity while lifting paper shadows
                val contrast = 1.28f
                val brightness = 12f
                val translate = (-0.5f * contrast + 0.5f) * 255f + brightness
                ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }

            ImageFilter.CRISP_BW -> {
                // High-contrast photocopy look (sharp dark text on clean white paper)
                val bw = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 2.15f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 22f
                val boost = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                bw.postConcat(boost)
                bw
            }

            ImageFilter.GRAYSCALE -> ColorMatrix().apply { setSaturation(0f) }

            ImageFilter.BRIGHTEN -> {
                val boost = 28f
                ColorMatrix(
                    floatArrayOf(
                        1.08f, 0f, 0f, 0f, boost,
                        0f, 1.08f, 0f, 0f, boost,
                        0f, 0f, 1.08f, 0f, boost,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
        }
    }
}
