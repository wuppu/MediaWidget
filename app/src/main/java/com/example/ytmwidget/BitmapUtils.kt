package com.example.ytmwidget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader

object BitmapUtils {
    private var original: Bitmap? = null
    private var copy: Bitmap? = null
    fun software(art:Bitmap?):Bitmap? {
        if (art == null || art.isRecycled) return null
        if (art.config != Bitmap.Config.HARDWARE) return art
        if (original !== art) {
            copy = runCatching { art.copy(Bitmap.Config.ARGB_8888,false) }.getOrNull()
            original = art
        }
        return copy
    }

    fun centerCrop(src: Bitmap, targetW: Int, targetH: Int, zoom: Float = 1f): Bitmap {
        if (targetW <= 0 || targetH <= 0) return src

        val srcRatio = src.width.toFloat() / src.height
        val dstRatio = targetW.toFloat() / targetH

        var cropRect = if (srcRatio > dstRatio) {
            val newWidth = (src.height * dstRatio).toInt()
            val left = (src.width - newWidth) / 2
            Rect(left, 0, left + newWidth, src.height)
        } else {
            val newHeight = (src.width / dstRatio).toInt()
            val top = (src.height - newHeight) / 2
            Rect(0, top, src.width, top + newHeight)
        }

        // zoom>1 이면 중앙의 더 작은 영역만 잘라 확대(줌인)해서 채움
        if (zoom > 1f) {
            val cx = cropRect.exactCenterX()
            val cy = cropRect.exactCenterY()
            val halfW = cropRect.width() / (2f * zoom)
            val halfH = cropRect.height() / (2f * zoom)
            cropRect = Rect(
                (cx - halfW).toInt(),
                (cy - halfH).toInt(),
                (cx + halfW).toInt(),
                (cy + halfH).toInt()
            )
        }

        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, cropRect, Rect(0, 0, targetW, targetH), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /**
     * 박스(어두운 배경 + 앨범아트 + 스크림)를 하나의 비트맵으로 합성하고,
     * 둥근 모서리 + 전체 투명도(위젯 투명도)를 적용해서 반환.
     * 글자/버튼은 이 위에 별도로 그려지므로 영향받지 않음.
     */
    fun composeBox(
        art: Bitmap?,
        targetW: Int,
        targetH: Int,
        boxColor: Int,
        scrimAlpha255: Int,
        zoom: Float,
        cornerRadiusPx: Float,
        overallAlphaPercent: Int
    ): Bitmap {
        val base = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(base)

        canvas.drawColor(boxColor)

        if (art != null) {
            val cropped = centerCrop(art, targetW, targetH, zoom)
            canvas.drawBitmap(cropped, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        }

        val scrim = scrimAlpha255.coerceIn(0, 255)
        if (scrim > 0) {
            canvas.drawARGB(scrim, 0, 0, 0)
        }

        // 외곽 그림자: 좌우 폭을 지름으로 하는 '원형' 비네트.
        // 박스가 가로로 길면(4x2에 4x4 원) 상하 가장자리는 원 안쪽이라 그림자가 약해짐.
        if (art != null) {
            val cx = targetW / 2f
            val cy = targetH / 2f
            val radius = targetW / 2f // 좌우 폭 기준(세로로 누르지 않음 → 상하 약함)

            val vignette = RadialGradient(
                cx, cy, radius,
                intArrayOf(0x00000000, 0x00000000, 0x54000000),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )

            canvas.drawRect(
                0f, 0f, targetW.toFloat(), targetH.toFloat(),
                Paint().apply { shader = vignette }
            )
        }

        val rounded = round(base, cornerRadiusPx)
        return fade(rounded, overallAlphaPercent)
    }

    fun round(src: Bitmap, radiusPx: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF(0f, 0f, src.width.toFloat(), src.height.toFloat())

        canvas.drawRoundRect(rect, radiusPx, radiusPx, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    fun fade(src: Bitmap, alphaPercent: Int): Bitmap {
        val pct = alphaPercent.coerceIn(0, 100)
        if (pct >= 100) return src

        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = pct * 255 / 100 }
        Canvas(out).drawBitmap(src, 0f, 0f, paint)
        return out
    }
}
