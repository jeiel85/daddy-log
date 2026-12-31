package com.jeiel.daddylog.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import com.jeiel.daddylog.R
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.Photo
import com.jeiel.daddylog.data.Shed
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.domain.scheduleText
import java.io.ByteArrayOutputStream

/** 진료 때 보이는 기록. 첫 쪽에 챙긴 것과 최근 상태, 이어서 자리마다 처음과 마지막 사진을 A4로 만든다. */
object VisitReport {
    const val WIDTH = 595
    const val HEIGHT = 842
    private const val LEFT = 40f
    private const val RIGHT = 555f

    data class CareRow(val name: String, val how: String, val period: String, val rate: String)
    data class Pair(val angle: Angle, val before: Photo, val after: Photo?)

    fun cares(book: LogBook): List<CareRow> = (book.active + book.stopped).map { c ->
        CareRow(
            c.name, listOf(c.dose, c.scheduleText()).filter { it.isNotBlank() }.joinToString(", "),
            (if (c.startDate.isEmpty()) "시작한 날 모름" else Days.dotted(c.startDate)) + " ~ " + if (c.isActive) "" else Days.dotted(c.endDate),
            if (!c.isActive) "그만둠" else book.rate(c)?.let { "${it.done}/${it.total}번 (${it.percent}%)" } ?: "",
        )
    }

    fun pairs(book: LogBook): List<Pair> = book.angles.mapNotNull { a ->
        val photos = book.photos(a)
        photos.firstOrNull()?.let { Pair(a, it, photos.last().takeIf { last -> last.id != it.id }) }
    }

    /** 최근 30일에 적은 상태를 센다. "가려움 4일". 메모는 넣지 않는다. */
    fun symptoms(book: LogBook): List<String> {
        val from = Days.plus(book.today, -29)
        val notes = book.data.notes.filter { it.date in from..book.today }
        val words = notes.flatMap { n -> (n.scalpList + n.hairList).filter { it != "보통" } + listOfNotNull(if (n.shed == Shed.MORE) "머리카락이 많이 빠짐" else null) }
        return words.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { "${it.key} ${it.value}일" }
    }

    fun pdf(context: Context, book: LogBook, load: (Photo) -> Bitmap?): ByteArray {
        val doc = PdfDocument()
        draw(context, book, load) { number, paint ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number).create())
            paint(page.canvas)
            doc.finishPage(page)
        }
        return ByteArrayOutputStream().also { doc.writeTo(it); doc.close() }.toByteArray()
    }

    /** 쪽마다 [page]를 불러 그린다. 시험은 PDF 대신 그림에 그려 모양을 본다. */
    fun draw(context: Context, book: LogBook, load: (Photo) -> Bitmap?, page: (Int, (Canvas) -> Unit) -> Unit) {
        val regular = ResourcesCompat.getFont(context, R.font.sans_regular) ?: Typeface.DEFAULT
        val bold = ResourcesCompat.getFont(context, R.font.sans_bold) ?: Typeface.DEFAULT_BOLD
        val dark = 0xFF1E2022.toInt()
        val gray = 0xFF5B5E61.toInt()
        fun paint(size: Float, face: Typeface = regular, tone: Int = dark) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = face; color = tone }
        val title = paint(20f, bold)
        val section = paint(12f, bold)
        val head = paint(9f, bold, gray)
        val body = paint(10f)
        val strong = paint(10f, bold)
        val small = paint(8.500f, tone = gray)
        val line = Paint().apply { color = 0xFFD2D2D0.toInt(); strokeWidth = 0.7f }
        fun Canvas.cut(text: String, x: Float, y: Float, p: TextPaint, width: Float) = drawText(TextUtils.ellipsize(text, p, width, TextUtils.TruncateAt.END).toString(), x, y, p)
        fun Canvas.foot(number: Int) {
            drawText("본인이 직접 적고 찍은 기록이며 의학적 판단을 담고 있지 않습니다. ${Days.dotted(book.today)}에 만듦", LEFT, HEIGHT - 36f, small)
            drawText("$number", RIGHT - small.measureText("$number"), HEIGHT - 36f, small)
        }

        val rows = cares(book)
        var number = 0
        var index = 0
        do {
            number++
            page(number) { c ->
                var y = 60f
                if (number == 1) {
                    c.drawText("두피·모발 기록", LEFT, y, title)
                    y += 34
                    c.drawText("최근 30일 상태", LEFT, y, section)
                    y += 18
                    c.cut(symptoms(book).joinToString("  ·  ").ifEmpty { "적은 것이 없음" }, LEFT, y, body, RIGHT - LEFT)
                    y += 32
                }
                c.drawText("챙긴 것", LEFT, y, section)
                y += 20
                val columns = floatArrayOf(LEFT, 180f, 330f, 475f)
                listOf("이름", "방법", "기간", "최근 30일").forEachIndexed { i, text -> c.drawText(text, columns[i], y, head) }
                y += 7
                c.drawLine(LEFT, y, RIGHT, y, line)
                while (index < rows.size && y < HEIGHT - 90) {
                    val r = rows[index++]
                    y += 17
                    c.cut(r.name, columns[0], y, strong, 132f)
                    c.cut(r.how, columns[1], y, body, 142f)
                    c.cut(r.period, columns[2], y, body, 138f)
                    c.cut(r.rate, columns[3], y, body, RIGHT - columns[3])
                    y += 8
                    c.drawLine(LEFT, y, RIGHT, y, line)
                }
                c.foot(number)
            }
        } while (index < rows.size)

        // 한 쪽에 두 자리씩. 사진은 3:4다.
        val width = 230f
        val height = width * 4 / 3
        pairs(book).chunked(2).forEach { group ->
            number++
            page(number) { c ->
                var top = 48f
                group.forEach { pair ->
                    c.drawText(pair.angle.label, LEFT, top, section)
                    listOfNotNull(pair.before, pair.after).forEachIndexed { i, photo ->
                        val left = LEFT + i * (width + 16)
                        val box = RectF(left, top + 10, left + width, top + 10 + height)
                        val bitmap = load(photo)
                        if (bitmap == null) c.drawText("사진 파일이 없음", left + 12, top + 40, body)
                        else { PhotoDraw.draw(c, bitmap, box, photo.fit); bitmap.recycle() }
                        c.drawText(Days.dotted(photo.date), left, box.bottom + 14, body)
                    }
                    top += height + 58
                }
                c.foot(number)
            }
        }
    }
}
