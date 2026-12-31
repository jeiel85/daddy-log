package com.jeiel.daddylog.data

import android.app.Application
import android.graphics.Bitmap
import android.media.ExifInterface
import androidx.compose.runtime.saveable.SaverScope
import com.jeiel.daddylog.ui.screens.ShotSaver
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class PhotoImagesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun oldPhotoStoredSidewaysIsShownUpright() {
        val file = folder.newFile("old.jpg")
        file.outputStream().use { Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        ExifInterface(file.path).apply { setAttribute(ExifInterface.TAG_ORIENTATION, "${ExifInterface.ORIENTATION_ROTATE_90}"); saveAttributes() }
        val shown = PhotoImages.load(file, 100)!!
        assertEquals(20 to 40, shown.width to shown.height)
    }

    @Test
    fun reviewedShotKeepsItsDateAndAngleWhenTheScreenIsRebuilt() {
        val scope = SaverScope { true }
        listOf(Photo(date = "2026-12-31", angle = Angle.CROWN, file = "", gravity = Gravity(0f, 0.6f, 0.8f), light = 7.5f, front = true), Photo(date = "2026-12-31", angle = Angle.LEFT, file = "")).forEach {
            assertEquals(it, ShotSaver.restore(with(ShotSaver) { scope.save(it) }!!))
        }
    }
}
