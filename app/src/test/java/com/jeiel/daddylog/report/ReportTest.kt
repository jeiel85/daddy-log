package com.jeiel.daddylog.report

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.jeiel.daddylog.data.Fit
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.ui.Samples
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 앱 밖으로 나가는 그림: 진료용 PDF와 비교 그림. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class ReportTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val book = LogBook(Samples.data, Samples.TODAY)

    private fun save(bitmap: Bitmap, name: String) = File("build/screens").apply { mkdirs() }.let { File(it, "$name.png") }.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test
    fun visitReport() {
        val rows = VisitReport.cares(book)
        assertEquals(book.data.cares.size, rows.size)
        assertEquals("그만둠", rows.last().rate)
        assertTrue(VisitReport.symptoms(book).any { it.startsWith("가려움") })
        assertFalse(VisitReport.symptoms(book).any { "비밀" in it })
        var pages = 0
        VisitReport.draw(context, book, { Samples.bitmap(it.file) }) { number, paint ->
            pages = number
            val picture = Bitmap.createBitmap(VisitReport.WIDTH * 2, VisitReport.HEIGHT * 2, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
            paint(Canvas(picture).apply { scale(2f, 2f) })
            save(picture, "90-report-$number")
        }
        assertEquals(2, pages)
    }

    @Test
    fun comparePicture() {
        val photos = book.photos(com.jeiel.daddylog.data.Angle.CROWN)
        save(ComparePicture.draw(context, photos.first(), photos.last().copy(fit = Fit(0.02f, 0f, 1.05f, 2f))) { Samples.bitmap(it.file) }, "91-compare")
    }
}
