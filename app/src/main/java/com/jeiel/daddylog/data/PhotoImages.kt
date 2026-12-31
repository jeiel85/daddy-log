package com.jeiel.daddylog.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import com.jeiel.daddylog.domain.DateInput
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** 사진 파일을 읽고 저장할 모양으로 만든다. */
object PhotoImages {
    const val MAX_EDGE = 2400

    /**
     * 방향을 바로 세우고 크기를 줄여 다시 적는다. 새로 적은 파일에는 찍은 곳(GPS) 같은 딸린 정보가 남지 않는다.
     */
    fun clean(bytes: ByteArray): ByteArray {
        val bitmap = decode(MAX_EDGE, rotation(ExifInterface(ByteArrayInputStream(bytes)))) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, it) } ?: throw IOException("사진을 읽을 수 없어요")
        return ByteArrayOutputStream().also {
            val written = bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)
            bitmap.recycle()
            if (!written) throw IOException("사진을 저장할 모양으로 만들지 못했어요")
        }.toByteArray()
    }

    /** 긴 변이 [maxEdge]를 넘지 않게 읽는다. 1.0은 사진을 받은 그대로 두어 방향이 파일에만 적혀 있을 수 있다. 파일이 없거나 깨졌으면 null. */
    fun load(file: File, maxEdge: Int): Bitmap? = decode(maxEdge, runCatching { rotation(ExifInterface(file.path)) }.getOrDefault(Matrix())) { BitmapFactory.decodeFile(file.path, it) }

    /** 갤러리 사진에 적힌 찍은 날. 없으면 null. */
    fun takenOn(bytes: ByteArray): String? = runCatching {
        val exif = ExifInterface(ByteArrayInputStream(bytes))
        (exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: exif.getAttribute(ExifInterface.TAG_DATETIME))
            ?.take(10)?.replace(':', '-')?.takeIf(DateInput::isValid)
    }.getOrNull()

    private fun decode(maxEdge: Int, turn: Matrix, read: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        read(options)
        val edge = maxOf(options.outWidth, options.outHeight)
        if (edge <= 0) return null
        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        while (edge / (options.inSampleSize * 2) >= maxEdge) options.inSampleSize *= 2
        val raw = read(options) ?: return null
        val scale = minOf(1f, maxEdge.toFloat() / maxOf(raw.width, raw.height))
        if (scale == 1f && turn.isIdentity) return raw
        turn.postScale(scale, scale)
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, turn, true).also { if (it !== raw) raw.recycle() }
    }

    private fun rotation(exif: ExifInterface) = Matrix().apply {
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(270f); postScale(-1f, 1f) }
        }
    }
}
