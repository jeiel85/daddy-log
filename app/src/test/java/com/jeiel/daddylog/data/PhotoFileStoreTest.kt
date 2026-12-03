package com.jeiel.daddylog.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

class PhotoFileStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var photoDir: File
    private lateinit var store: PhotoFileStore

    @Before
    fun setUp() {
        photoDir = File(tmp.root, "hair_photos")
        store = PhotoFileStore(photoDir)
    }

    private fun visibleFiles(): List<File> = photoDir.listFiles()?.toList().orEmpty()

    @Test
    fun importStream_writesCompleteFileInsidePhotoDir() {
        val bytes = ByteArray(10_000) { (it % 251).toByte() }
        val saved = store.importStream(ByteArrayInputStream(bytes))

        assertTrue(store.isOwned(saved))
        assertArrayEquals(bytes, saved.readBytes())
        assertEquals(listOf(saved.canonicalFile), visibleFiles().map { it.canonicalFile })
    }

    @Test
    fun importStream_failureMidCopy_leavesNoTruncatedFile() {
        val failing = object : InputStream() {
            var count = 0
            override fun read(): Int {
                if (count++ > 100) throw IOException("stream broken")
                return 1
            }
        }
        try {
            store.importStream(failing)
            fail("expected IOException")
        } catch (expected: IOException) {
        }
        assertTrue("no partial file should remain", visibleFiles().isEmpty())
    }

    @Test
    fun importStream_emptyInput_isRejected() {
        try {
            store.importStream(ByteArrayInputStream(ByteArray(0)))
            fail("expected IOException")
        } catch (expected: IOException) {
        }
        assertTrue(visibleFiles().isEmpty())
    }

    @Test
    fun importFile_movesCaptureFileAndRemovesTemp() {
        val capture = store.newCaptureFile()
        capture.writeBytes(byteArrayOf(1, 2, 3))

        val saved = store.importFile(capture)

        assertFalse(capture.exists())
        assertArrayEquals(byteArrayOf(1, 2, 3), saved.readBytes())
        assertEquals(listOf(saved.canonicalFile), visibleFiles().map { it.canonicalFile })
    }

    @Test
    fun importFile_fromOtherDirectory_copiesAndDeletesSource() {
        val outside = tmp.newFile("camera.jpg").apply { writeBytes(byteArrayOf(9, 8, 7)) }

        val saved = store.importFile(outside)

        assertFalse(outside.exists())
        assertTrue(store.isOwned(saved))
        assertArrayEquals(byteArrayOf(9, 8, 7), saved.readBytes())
    }

    @Test
    fun importFile_missingOrEmptyCapture_throwsAndCleansUp() {
        val empty = store.newCaptureFile().apply { createNewFile() }
        try {
            store.importFile(empty)
            fail("expected IOException")
        } catch (expected: IOException) {
        }
        assertFalse(empty.exists())

        try {
            store.importFile(File(photoDir, "does-not-exist.jpg"))
            fail("expected IOException")
        } catch (expected: IOException) {
        }
        assertTrue(visibleFiles().isEmpty())
    }

    @Test
    fun savedNames_areUniqueEvenWithinSameMillisecond() {
        val a = store.importStream(ByteArrayInputStream(byteArrayOf(1)))
        val b = store.importStream(ByteArrayInputStream(byteArrayOf(2)))
        assertNotEquals(a.name, b.name)
        assertEquals(2, visibleFiles().size)
    }

    @Test
    fun deleteOwned_refusesFilesOutsidePhotoDir() {
        val outside = tmp.newFile("unrelated.jpg")
        val traversal = File(photoDir, "../unrelated.jpg").path

        assertFalse(store.deleteOwned(outside.absolutePath))
        assertFalse(store.deleteOwned(traversal))
        assertTrue(outside.exists())
    }

    @Test
    fun deleteOwned_deletesOwnFileAndToleratesMissing() {
        val saved = store.importStream(ByteArrayInputStream(byteArrayOf(1)))
        assertTrue(store.deleteOwned(saved.absolutePath))
        assertFalse(saved.exists())
        assertTrue(store.deleteOwned(saved.absolutePath))
    }

    @Test
    fun cleanupTempFiles_removesOnlyPendingFiles() {
        val kept = store.importStream(ByteArrayInputStream(byteArrayOf(1)))
        store.newCaptureFile().writeBytes(byteArrayOf(5))
        store.newCaptureFile().writeBytes(byteArrayOf(6))

        assertEquals(2, store.cleanupTempFiles())
        assertEquals(listOf(kept.canonicalFile), visibleFiles().map { it.canonicalFile })
    }

    @Test
    fun deleteAll_removesEverything() {
        store.importStream(ByteArrayInputStream(byteArrayOf(1)))
        assertTrue(store.deleteAll())
        assertFalse(photoDir.exists())
        assertTrue(store.deleteAll())
    }
}
