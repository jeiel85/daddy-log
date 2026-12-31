package com.jeiel.daddylog.ui

import android.app.Application
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.CareKind
import com.jeiel.daddylog.data.LogData
import com.jeiel.daddylog.data.Photo
import com.jeiel.daddylog.data.Settings
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.ui.components.LocalPhotos
import com.jeiel.daddylog.ui.screens.*
import com.jeiel.daddylog.ui.theme.LocalInk
import com.jeiel.daddylog.ui.theme.LogTheme
import com.jeiel.daddylog.viewmodel.LogActions
import com.jeiel.daddylog.viewmodel.Picked
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.lang.reflect.Proxy

/** 모든 화면을 app/build/screens에 그린다. 그리다 멈추면 시험이 깨지고, 모양은 그림으로 본다. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class ScreensTest(private val shot: Shot) {
    @get:Rule val rule = createComposeRule()

    class Shot(val name: String, val device: String = PHONE, val dark: Boolean = false, val font: Float = 1f, val tab: Tab? = null, val content: @Composable () -> Unit) {
        override fun toString() = name
    }

    @Test
    fun draw() {
        RuntimeEnvironment.setQualifiers(shot.device)
        RuntimeEnvironment.setFontScale(shot.font)
        rule.setContent {
            LogTheme(shot.dark) {
                CompositionLocalProvider(LocalContentColor provides LocalInk.current.ink, LocalPhotos provides Samples.loader) {
                    Column(Modifier.fillMaxSize().background(LocalInk.current.paper)) {
                        Box(Modifier.weight(1f)) {
                            shot.content()
                            if (shot.tab == Tab.PHOTOS && "empty" !in shot.name) Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) { ShootButton { } }
                        }
                        shot.tab?.let { Tabs(it) {} }
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("build/screens/${shot.name}.png")
    }

    companion object {
        private const val PHONE = "ko-rKR-w392dp-h780dp-port-notnight-420dpi"
        private const val TALL = "ko-rKR-w392dp-h1500dp-port-notnight-420dpi"
        private const val SMALL = "ko-rKR-w340dp-h680dp-port-notnight-320dpi"
        private const val TABLET = "ko-rKR-w900dp-h1280dp-port-notnight-240dpi"

        private val go = Navigator(null)
        private val actions = Proxy.newProxyInstance(LogActions::class.java.classLoader, arrayOf(LogActions::class.java)) { self, method, args -> if (method.name == "equals") self === args[0] else if (method.name == "hashCode") 0 else null } as LogActions
        private val book = LogBook(Samples.data, Samples.TODAY)
        private val empty = LogBook(LogData(), Samples.TODAY)
        private val settings = Settings(lastBackupAt = Days.at("2026-12-01", "10:00"), lastChangeAt = Days.at("2026-12-30", "10:00"))

        private fun today(b: LogBook = book, s: Settings = settings, warn: Boolean = false) = @Composable { TodayScreen(b, s, actions, go, warn) }
        private fun change(angle: Angle = Angle.CROWN, b: LogBook = book) = @Composable { ChangeScreen(b, angle, {}, go, { _, _ -> }) {} }

        private fun camera(ui: CameraUi, last: String?, live: String) = @Composable {
            LogTheme(true) {
                CompositionLocalProvider(LocalContentColor provides LocalInk.current.ink) {
                    Box(Modifier.fillMaxSize().background(Color.Black)) {
                        CameraView(ui, last?.let { Samples.loader.ready(it, 0) }, false, {}, {}, {}, {}, {}, {}) { Image(Samples.bitmap(live).asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                }
            }
        }
        private val angles = Angle.entries - Angle.SIDE
        private val matching = CameraUi(Angle.CROWN, angles, setOf(Angle.FRONT), "2026-12-02", Shutter.MATCH, true, 0.02f to 0.03f, 2f, waiting = "그대로 멈춰 주세요")

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun shots() = listOf(
            Shot("01-today", tab = Tab.TODAY, content = today()),
            Shot("02-today-dark", dark = true, tab = Tab.TODAY, content = today()),
            Shot("03-today-big-font", SMALL, font = 1.6f, tab = Tab.TODAY, content = today()),
            Shot("04-today-tablet", TABLET, tab = Tab.TODAY, content = today()),
            Shot("05-first-run", tab = Tab.TODAY, content = today(empty)),
            Shot("06-today-photo-due", tab = Tab.TODAY, content = today(s = settings.copy(photoEvery = 1), warn = true)),
            Shot("07-photos", tab = Tab.PHOTOS) { PhotosScreen(book, Angle.CROWN, {}, go) {} },
            Shot("08-photos-front-dark", dark = true, tab = Tab.PHOTOS) { PhotosScreen(book, Angle.FRONT, {}, go) {} },
            Shot("09-photos-empty", tab = Tab.PHOTOS) { PhotosScreen(book, Angle.LEFT, {}, go) {} },
            Shot("10-photos-tablet", TABLET, tab = Tab.PHOTOS) { PhotosScreen(book, Angle.CROWN, {}, go) {} },
            Shot("11-photo", TALL) { PhotoScreen(book, actions, go, 1) },
            Shot("12-camera-first", content = camera(CameraUi(Angle.FRONT, angles), null, "front-0.jpg")),
            Shot("13-camera-ghost", content = camera(CameraUi(Angle.CROWN, angles, setOf(Angle.FRONT), "2026-12-02", Shutter.MATCH, true, 0.25f to -0.2f, 18f, "지난번보다 어두워요"), "crown-4.jpg", "crown-1.jpg")),
            Shot("14-camera-matching", content = camera(matching, "crown-4.jpg", "crown-4.jpg")),
            Shot("15-camera-big-font", SMALL, font = 1.6f, content = camera(matching.copy(waiting = "5"), "crown-4.jpg", "crown-1.jpg")),
            Shot("16-camera-tablet", TABLET, content = camera(matching, "crown-4.jpg", "crown-4.jpg")),
            Shot("17-review", dark = true) { ReviewView(Photo(date = Samples.TODAY, angle = Angle.FRONT, file = ""), Samples.loader.ready("front-1.jpg", 0), Samples.loader.ready("front-4.jpg", 0), "2026-12-02", Angle.CROWN, false, {}) {} },
            Shot("18-import", content = { ImportScreen(book, listOf("2026-05-02", "", "2026-03-15").map { Picked(File("없음"), it) }, Angle.CROWN, actions, go) }),
            Shot("20-change", TALL, tab = Tab.CHANGE, content = change()),
            Shot("21-change-dark", dark = true, tab = Tab.CHANGE, content = change(Angle.FRONT)),
            Shot("22-change-big-font", SMALL, font = 1.6f, tab = Tab.CHANGE, content = change()),
            Shot("23-change-tablet", TABLET, tab = Tab.CHANGE, content = change()),
            Shot("24-change-empty", tab = Tab.CHANGE, content = change(b = empty)),
            Shot("25-change-side") { val (a, b) = book.photos(Angle.CROWN).let { it.first() to it.last() }; ComparePane(Samples.loader.ready(a.file, 0), Samples.loader.ready(b.file, 0), a.fit, b.fit, true) },
            Shot("26-fit") { FitScreen(book, actions, go, 1, 9) },
            Shot("30-care-new", TALL) { CareEditScreen(empty, actions, go, 0, CareKind.PILL) },
            Shot("31-care-edit", TALL) { CareEditScreen(book, actions, go, 2, CareKind.PILL) },
            Shot("32-care-weekdays", TALL) { CareEditScreen(book, actions, go, 3, CareKind.PILL) },
            Shot("33-care-big-font", SMALL, font = 1.6f) { CareEditScreen(book, actions, go, 1, CareKind.PILL) },
            Shot("34-note", TALL) { NoteScreen(book, actions, go, "2026-12-14") },
            Shot("35-more", TALL, tab = Tab.MORE) { MoreScreen(book, settings, actions, {}) {} },
            Shot("36-more-big-font", SMALL, font = 1.6f, dark = true, tab = Tab.MORE) { MoreScreen(book, Settings(), actions, {}) {} },
        )
    }
}
