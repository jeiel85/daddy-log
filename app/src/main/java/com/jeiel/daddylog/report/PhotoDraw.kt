package com.jeiel.daddylog.report

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import com.jeiel.daddylog.data.Fit

/** 사진을 맞춘 대로 그린다. 화면, 비교 그림, PDF가 모두 이것을 써서 같은 모양이 나온다. */
object PhotoDraw {
    /** [box]를 가득 채우도록 가운데를 맞춘 다음 [fit]만큼 옮긴다. [view]는 화면에서 확대한 정도다. */
    fun matrix(width: Int, height: Int, box: RectF, fit: Fit, view: Matrix? = null) = Matrix().apply {
        val cover = maxOf(box.width() / width, box.height() / height)
        setTranslate(-width / 2f, -height / 2f)
        postScale(cover * fit.scale, cover * fit.scale)
        postRotate(fit.turn)
        postTranslate(box.centerX() + fit.shiftX * box.width(), box.centerY() + fit.shiftY * box.width())
        view?.let(::postConcat)
    }

    fun draw(canvas: Canvas, bitmap: Bitmap, box: RectF, fit: Fit, clip: RectF = box, view: Matrix? = null, alpha: Float = 1f, mirror: Boolean = false) {
        canvas.save()
        canvas.clipRect(clip)
        if (mirror) canvas.scale(-1f, 1f, box.centerX(), box.centerY())
        canvas.drawBitmap(bitmap, matrix(bitmap.width, bitmap.height, box, fit, view), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { this.alpha = (alpha * 255).toInt() })
        canvas.restore()
    }
}
