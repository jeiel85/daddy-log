package com.jeiel.daddylog.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.jeiel.daddylog.LogApp
import com.jeiel.daddylog.MainActivity
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.Care
import com.jeiel.daddylog.data.Check
import com.jeiel.daddylog.data.Note
import com.jeiel.daddylog.data.LogData
import com.jeiel.daddylog.data.Photo
import com.jeiel.daddylog.data.Shed
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.notification.DoneReceiver
import com.jeiel.daddylog.notification.Reminders
import com.jeiel.daddylog.viewmodel.LogViewModel
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File

/** 진짜 앱을 띄워 사람이 하는 순서대로 누르고, 저장된 기록으로 확인한다. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ko-rKR-w392dp-h820dp-port-notnight-420dpi")
class AppFlowTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app: LogApp = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<out ComponentActivity>? = null
    private val today = Days.today()

    private fun data(): LogData = runBlocking { app.repository.snapshot() }
    private fun shown() = rule.onAllNodes(isRoot()).fetchSemanticsNodes().flatMap { root -> generateSequence(listOf(root)) { level -> level.flatMap { it.children }.takeIf { it.isNotEmpty() } }.flatten() }
        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString(" | ")
    private fun wait(what: String, check: () -> Boolean) = try {
        // 화면의 일은 메인 루퍼에서 이어지므로, 기록만 들여다볼 때도 루퍼를 돌려 준다.
        rule.waitUntil(10_000) { rule.waitForIdle(); check() }
    } catch (e: ComposeTimeoutException) {
        throw AssertionError("$what 기다리다 멈춤. 화면: ${shown()}", e)
    }
    private fun waitFor(text: String) = wait("'$text'") { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun waitUntil(check: (LogData) -> Boolean) = wait("기록이 바뀌기를") { check(data()) }
    private fun tap(text: String) = rule.onAllNodesWithText(text).onFirst().performClick()
    private fun tapIcon(name: String) = rule.onAllNodesWithContentDescription(name).onFirst().performClick()
    private fun type(label: String, text: String) = rule.onAllNodes(hasSetTextAction() and hasText(label, substring = true)).onFirst().performScrollTo().performTextInput(text)
    private fun open() { scenario = ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)) }
    private fun vm(): LogViewModel { lateinit var vm: LogViewModel; scenario!!.onActivity { vm = ViewModelProvider(it)[LogViewModel::class.java] }; return vm }

    private fun jpeg(name: String) = ByteArrayOutputStream().also { Samples.bitmap(name).compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
    private fun addPhoto(date: String, name: String, angle: Angle = Angle.CROWN) = runBlocking { app.repository.addPhoto(Photo(date = date, angle = angle, file = app.store.importStream(jpeg(name).inputStream()).name)) }

    /** 라이브러리가 첫 시험의 앱을 붙들고 있어, 그대로 두면 다음 시험의 뷰모델이 옛 앱의 사진 폴더를 본다. */
    private fun forgetOldApp() = ViewModelProvider.AndroidViewModelFactory::class.java.getDeclaredField("_instance").apply { isAccessible = true }.set(null, null)

    @Before fun empty() = runBlocking {
        forgetOldApp()
        app.repository.replaceAll(LogData()); app.store.deleteAll(); Unit }
    @After fun close() { scenario?.close() }

    @Test
    fun registerAPillCheckItAndUndoStopping() {
        open()
        waitFor("무엇을 챙기고 있나요?")
        tap("먹는 약")
        waitFor("얼마나 자주 하나요")
        tap("저장")
        waitFor("이름을 적어 주세요")
        assertTrue(data().isEmpty)
        type("이름", "피나스테리드")
        rule.onAllNodesWithText("남은 양 세기").onFirst().performScrollTo().performClick()
        waitFor("지금 남은 양")
        type("지금 남은 양", "5")
        tap("저장")
        waitUntil { it.cares.size == 1 }
        val care = data().cares.single()
        assertEquals(listOf("피나스테리드", today, 1, 5), listOf(care.name, care.startDate, care.everyDays, care.stock))

        waitFor("5알 남음, ${Days.monthDay(Days.plus(today, 4))}까지")
        rule.onAllNodesWithText("피나스테리드", substring = true).onFirst().performClick()
        waitUntil { it.checks == listOf(Check(care.id, today, 1)) }
        waitFor("4알 남음, ${Days.monthDay(Days.plus(today, 4))}까지")
        rule.onAllNodesWithText("피나스테리드", substring = true).onFirst().performClick()
        waitUntil { it.checks.isEmpty() }

        tapIcon("피나스테리드 고치기")
        waitFor("이제 그만두기")
        rule.onAllNodesWithText("이제 그만두기").onFirst().performScrollTo().performClick()
        waitUntil { it.cares.single().endDate == today }
        waitFor("되돌리기")
        tap("되돌리기")
        waitUntil { it.cares.single().isActive }
    }

    @Test
    fun editingACareDoesNotLoseTheCountOfWhatIsLeft() {
        runBlocking {
            val id = app.repository.saveCare(Care(name = "약", startDate = Days.plus(today, -9), stock = 30, stockDate = Days.plus(today, -9)))
            Days.range(Days.plus(today, -9), today).forEach { app.repository.setCount(id, it, 1) }
        }
        open()
        waitFor("20알 남음")
        tapIcon("약 고치기")
        waitFor("용량")
        type("용량", "1mg")
        tap("저장")
        waitUntil { it.cares.single().dose == "1mg" }
        assertEquals(30, data().cares.single().stock)
        waitFor("20알 남음")
    }

    @Test
    fun writeHowTheScalpFeels() {
        open()
        waitFor("두피와 머리카락 상태")
        rule.onAllNodesWithText("두피와 머리카락 상태").onFirst().performScrollTo().performClick()
        waitFor("빠진 머리카락")
        tap("많았어요"); tap("건조함"); tap("가려움")
        tap("저장")
        waitUntil { it.notes == listOf(Note(today, "건조함,가려움", shed = Shed.MORE)) }
        waitFor("많이 빠짐")
    }

    @Test
    fun deletedPhotoComesBackWithItsFile() {
        addPhoto("2026-08-01", "crown-0.jpg")
        open()
        waitFor("더보기")
        tap("사진")
        waitFor("이마 사진이 없어요")
        tap("정수리")
        waitFor("2026.8.1")
        tap("2026.8.1")
        waitFor("찍은 날")
        tapIcon("사진 지우기")
        waitFor("이 사진을 지울까요?")
        tap("지우기")
        waitUntil { it.photos.isEmpty() }
        waitFor("되돌리기")
        tap("되돌리기")
        waitUntil { it.photos.size == 1 }
        assertTrue(app.store.file(data().photos.single().file).exists())
    }

    @Test
    fun galleryPhotosAreImportedWithADateAndCompared() {
        val files = listOf("crown-0.jpg", "crown-1.jpg").map { File(app.cacheDir, it).apply { writeBytes(jpeg(name)) } }
        open()
        waitFor("오늘")
        vm().pickPhotos(files.map(Uri::fromFile))
        waitFor("사진 2장 가져오기")
        tap("정수리")
        tap("가져오기")
        waitFor("2장의 찍은 날을 적어 주세요")
        assertTrue(data().photos.isEmpty())
        repeat(2) { i -> rule.onAllNodes(hasSetTextAction())[i].performTextInput(listOf("260801", "260901")[i]) }
        tap("가져오기")
        waitUntil { it.photos.size == 2 }
        assertEquals(listOf("2026-08-01", "2026-09-01"), data().photos.map { it.date })
        assertTrue(data().photos.all { it.angle == Angle.CROWN && app.store.file(it.file).exists() })
        waitFor("변화")
        tap("변화")
        waitFor("정수리")
        tap("정수리")
        waitFor("두 사진 사이 1달")
        // 가져왔다는 알림이 떠 있는 동안은 아래쪽 단추를 가린다.
        wait("알림이 사라지기를") { rule.onAllNodesWithText("넣었어요", substring = true).fetchSemanticsNodes().isEmpty() }
        rule.onAllNodesWithText("진료용 PDF 만들기").onFirst().performScrollTo()
        tap("위치 맞추기")
        waitFor("겹쳐 주세요")
        rule.onAllNodesWithContentDescription("크게").onFirst().performScrollTo().performClick()
        tap("저장")
        waitUntil { it.photos[1].fit.scale > 1f }
        assertEquals(1f, data().photos[0].fit.scale)
    }

    @Test
    fun backupReplacesEverythingAndLeavesNoStrayFiles() {
        addPhoto("2026-08-01", "crown-0.jpg")
        runBlocking { app.repository.saveCare(Care(name = "약", startDate = "2026-08-01")) }
        val saved = data()
        val bytes = app.store.file(saved.photos.single().file).readBytes()
        val backup = Uri.fromFile(File(app.cacheDir, "backup.zip"))
        open()
        waitFor("오늘")
        vm().createBackup(backup)
        waitFor("백업했어요")
        runBlocking { app.repository.replaceAll(LogData()) }
        addPhoto("2026-10-01", "crown-2.jpg")
        vm().openBackup(backup)
        waitFor("이 백업으로 되살릴까요?")
        tap("되살리기")
        waitUntil { it.cares == saved.cares }
        val back = data().photos.single()
        assertEquals(saved.photos.single().copy(file = back.file), back)
        assertTrue(bytes.contentEquals(app.store.file(back.file).readBytes()))
        wait("남은 파일 정리") { File(app.filesDir, "hair_photos").listFiles()!!.size == 1 }
        assertFalse(File(app.cacheDir, "restore").exists())
    }

    @Test
    fun doneOnTheNotificationIsWrittenOnceForItsOwnDay() {
        val id = runBlocking { app.repository.saveCare(Care(name = "약", startDate = "2026-01-01", perDay = 2, times = "08:00,21:00")) }
        val yesterday = Days.plus(today, -1)
        repeat(2) { app.sendBroadcast(Intent(app, DoneReceiver::class.java).putExtra("id", Reminders.code(id, 2)).putExtra("date", yesterday)) }
        open()
        waitUntil { it.checks == listOf(Check(id, yesterday, 2)) }
    }

    /** 되살리기를 누르면 창이 닫히면서 취소도 불린다. 그 취소가 되살리기보다 먼저 돌아도 풀어 둔 파일이 남아 있어야 한다. */
    @Test
    fun closingTheDialogAfterConfirmingKeepsTheUnpackedFiles() {
        addPhoto("2026-10-01", "crown-1.jpg")
        val backup = Uri.fromFile(File(app.cacheDir, "backup.zip"))
        open()
        vm().createBackup(backup)
        waitFor("백업했어요")
        vm().openBackup(backup)
        waitFor("이 백업으로 되살릴까요?")
        val unpacked = File(app.cacheDir, "restore")
        val before = app.scope.coroutineContext.job.children.toSet()
        val vm = vm()
        scenario!!.onActivity { vm.restoreRequest.value = null; vm.cancelRestore() }
        runBlocking { (app.scope.coroutineContext.job.children.toSet() - before).toList().joinAll() }
        assertTrue(unpacked.walk().any { it.isFile })
    }
}
