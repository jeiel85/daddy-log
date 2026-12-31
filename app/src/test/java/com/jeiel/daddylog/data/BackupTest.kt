package com.jeiel.daddylog.data

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import com.jeiel.daddylog.domain.BackupFormatException
import com.jeiel.daddylog.domain.BackupJson
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class BackupTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var store: PhotoFileStore
    private lateinit var data: LogData

    @Before
    fun fill() {
        store = PhotoFileStore(File(tmp.root, "photos"))
        val a = store.importStream(ByteArrayInputStream(byteArrayOf(1, 2, 3))).name
        val b = store.importStream(ByteArrayInputStream(ByteArray(50_000) { it.toByte() })).name
        data = LogData(
            listOf(Photo(1, "2026-10-01", Angle.CROWN, a, "메모, \"따옴표\"", Gravity(0.1f, 0.2f, 0.97f), -3.5f, true, Fit(0.1f, -0.2f, 1.2f, 3f)), Photo(2, "2026-11-01", Angle.SIDE, b)),
            listOf(Care(1, "약", dose = "1mg", startDate = "2026-01-01", perDay = 2, times = "08:00,21:00", stock = 30, stockDate = "2026-10-01"), Care(2, "병원", CareKind.CLINIC, everyDays = 0)),
            listOf(Check(1, "2026-10-01", 2)),
            listOf(Note("2026-10-01", "가려움", "", Shed.LESS, 3, 6.5, alcohol = true), Note("2026-10-02", memo = "메모만")),
        )
    }

    private fun zip() = ByteArrayOutputStream().also { BackupZip.write(it, data, store, 0) }.toByteArray()
    private fun read(bytes: ByteArray) = BackupZip.read(ByteArrayInputStream(bytes), tmp.newFolder())

    @Test
    fun everythingComesBack() {
        val folder = tmp.newFolder()
        assertEquals(data, BackupZip.read(ByteArrayInputStream(zip()), folder))
        data.photos.forEach { assertArrayEquals(store.file(it.file).readBytes(), File(folder, it.file).readBytes()) }
    }

    @Test
    fun aPhotoWhoseFileIsGoneIsLeftOutAndCounted() {
        store.file(data.photos[0].file).delete()
        val out = ByteArrayOutputStream()
        assertEquals(1, BackupZip.write(out, data, store, 0))
        assertEquals(listOf(2L), read(out.toByteArray()).photos.map { it.id })
    }

    @Test
    fun brokenOrForeignFilesAreRefused() {
        val good = zip()
        assertThrows(BackupFormatException::class.java) { read(byteArrayOf(1, 2, 3)) }
        assertThrows(BackupFormatException::class.java) { read(good.copyOf(good.size / 2)) }
        fun entries(vararg items: Pair<String, ByteArray>) = ByteArrayOutputStream().also { out -> ZipOutputStream(out).use { z -> items.forEach { z.putNextEntry(ZipEntry(it.first)); z.write(it.second) } } }.toByteArray()
        assertThrows(BackupFormatException::class.java) { read(entries("other.json" to "{}".toByteArray())) }
        // 사진 폴더 밖을 가리키는 이름.
        val evil = BackupJson.write(data.copy(photos = listOf(Photo(1, "2026-10-01", Angle.CROWN, "../evil.jpg"))), 0)
        assertThrows(BackupFormatException::class.java) { read(entries("log.json" to evil.toByteArray(), "photos/../evil.jpg" to byteArrayOf(1))) }
        // 기록에는 있는데 사진이 빠진 파일.
        assertThrows(BackupFormatException::class.java) { read(entries("log.json" to BackupJson.write(data, 0).toByteArray())) }
    }

    @Test
    fun impossibleValuesAreRefused() {
        fun refuse(bad: LogData) = assertThrows(BackupFormatException::class.java) { BackupJson.read(BackupJson.write(bad, 0)) }
        refuse(data.copy(photos = data.photos.map { it.copy(id = 1) }))
        refuse(data.copy(checks = listOf(Check(9, "2026-10-01", 1))))
        refuse(data.copy(cares = data.cares.map { it.copy(times = "25:00") }))
        refuse(data.copy(notes = listOf(Note("2026-13-01"))))
    }

    @Test
    fun savedPhotosAreUprightSmallerAndHaveNoLocation() {
        val file = tmp.newFile("camera.jpg")
        // 왼쪽 절반이 빨간 가로 사진을, 세워서 보라는 표시와 함께 둔다.
        val wide = Bitmap.createBitmap(3000, 2000, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE); setPixels(IntArray(1500 * 2000) { Color.RED }, 0, 1500, 0, 0, 1500, 2000) }
        file.outputStream().use { wide.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        ExifInterface(file.path).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:03:15 10:20:30")
            setAttribute(ExifInterface.TAG_GPS_LATITUDE, "37/1,30/1,0/1")
            setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "N")
            saveAttributes()
        }
        assertEquals("2026-03-15", PhotoImages.takenOn(file.readBytes()))
        val clean = PhotoImages.clean(file.readBytes())
        val picture = BitmapFactory.decodeByteArray(clean, 0, clean.size)
        assertEquals(1600 to 2400, picture.width to picture.height)
        // 시계 방향으로 돌렸으므로 왼쪽 절반이 위로 온다.
        assertTrue(Color.red(picture.getPixel(800, 300)) > 200)
        assertTrue(Color.blue(picture.getPixel(800, 2100)) > 200)
        assertNull(ExifInterface(ByteArrayInputStream(clean)).getAttribute(ExifInterface.TAG_GPS_LATITUDE))
        assertNull(PhotoImages.takenOn(clean))
    }

    @Test
    fun onlyUnusedPhotosAreSweptAway() {
        assertEquals(1, store.deleteUnused(setOf(data.photos[0].file)))
        assertTrue(store.file(data.photos[0].file).exists())
    }
}
