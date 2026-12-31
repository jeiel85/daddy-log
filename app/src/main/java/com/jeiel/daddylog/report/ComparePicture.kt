package com.jeiel.daddylog.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.jeiel.daddylog.R
import com.jeiel.daddylog.data.Photo
import com.jeiel.daddylog.domain.Days
import java.io.ByteArrayOutputStream
import java.io.IOException

/** 두 사진을 나란히 놓고 날짜를 적은 그림. */
object ComparePicture {
    private const val WIDTH = 900
    private const val HEIGHT = 1200
    private const val GAP = 8
    private const val CAPTION = 110

    fun jpeg(context: Context, before: Photo, after: Photo, load: (Photo) -> Bitmap?): ByteArray {
        val picture = draw(context, before, after, load)
        return ByteArrayOutputStream().also {
            val written = picture.compress(Bitmap.CompressFormat.JPEG, 92, it)
            picture.recycle()
            if (!written) throw IOException("그림을 만들지 못함")
        }.toByteArray()
    }

    fun draw(context: Context, before: Photo, after: Photo, load: (Photo) -> Bitmap?): Bitmap {
        val picture = Bitmap.createBitmap(WIDTH * 2 + GAP, HEIGHT + CAPTION, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture).apply { drawColor(Color.rgb(0x1E, 0x20, 0x22)) }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 44f; typeface = ResourcesCompat.getFont(context, R.font.sans_bold) ?: Typeface.DEFAULT_BOLD }
        listOf(before, after).forEachIndexed { i, photo ->
            val left = i * (WIDTH + GAP).toFloat()
            val bitmap = load(photo) ?: throw IOException("사진 파일이 없음: ${photo.id}")
            PhotoDraw.draw(canvas, bitmap, RectF(left, 0f, left + WIDTH, HEIGHT.toFloat()), photo.fit)
            bitmap.recycle()
            canvas.drawText(Days.dotted(photo.date), left + 32, HEIGHT + 70f, text)
        }
        return picture
    }
}
