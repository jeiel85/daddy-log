package com.jeiel.daddylog.data

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 1.0이 만든 표 그대로에서 시작해, 업데이트한 사용자의 기록이 빠지지 않는지 본다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun version1(fill: SQLiteDatabase.() -> Unit): LogData {
        val file = context.getDatabasePath("old.db").also { it.parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE hair_photo_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, date TEXT NOT NULL, angleType TEXT NOT NULL, imagePath TEXT NOT NULL, memo TEXT NOT NULL)")
            db.execSQL("CREATE TABLE scalp_condition_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, date TEXT NOT NULL, scalpState TEXT NOT NULL, hairState TEXT NOT NULL, stressScore INTEGER NOT NULL, sleepHours REAL NOT NULL, alcohol INTEGER NOT NULL, exercise INTEGER NOT NULL, memo TEXT NOT NULL)")
            db.execSQL("CREATE TABLE hair_care_routines (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, category TEXT NOT NULL, isActive INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE hair_care_checks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, routineId INTEGER NOT NULL, date TEXT NOT NULL, isDone INTEGER NOT NULL)")
            db.fill()
            db.version = 1
        }
        val room = AppDatabase.open(context, "old.db")
        return try { runBlocking { LogRepository(room).snapshot() } } finally { room.close() }
    }

    @Test
    fun keepsPhotosNotesRoutinesAndChecks() {
        val data = version1 {
            execSQL("INSERT INTO hair_photo_records VALUES (4,'2026-06-20','정수리','/data/user/0/com.jeiel.daddylog/files/hair_photos/photo_1_a.jpg','첫 사진')")
            execSQL("INSERT INTO hair_photo_records VALUES (5,'2026-07-20','양쪽 측면','/data/user/0/com.jeiel.daddylog/files/hair_photos/photo_2_b.jpg','')")
            execSQL("INSERT INTO scalp_condition_records VALUES (1,'2026-06-20','건조함,가려움','얇아짐,빠짐 많음',4,6.5,1,0,'메모')")
            execSQL("INSERT INTO hair_care_routines VALUES (1,'약 복용','MEDICATION',1),(2,'샴푸','SHAMPOO',0),(3,'영양제 복용','SUPPLEMENTS',0),(6,'병원 방문','HOSPITAL',1)")
            // 같은 날 두 번 저장된 표시와, 지운 루틴의 표시.
            execSQL("INSERT INTO hair_care_checks VALUES (1,1,'2026-06-21',1),(2,1,'2026-06-20',1),(3,1,'2026-06-20',1),(4,2,'2026-06-25',1),(5,77,'2026-06-25',1)")
        }
        assertEquals(
            listOf(Photo(4, "2026-06-20", Angle.CROWN, "photo_1_a.jpg", "첫 사진"), Photo(5, "2026-07-20", Angle.SIDE, "photo_2_b.jpg")), data.photos,
        )
        assertEquals(listOf(Note("2026-06-20", "건조함,가려움", "얇아짐", Shed.MORE, 4, 6.5, alcohol = true, memo = "메모")), data.notes)
        assertEquals(
            listOf(
                Care(1, "약 복용", CareKind.PILL, startDate = "2026-06-20"),
                Care(2, "샴푸", CareKind.SHAMPOO, startDate = "2026-06-25", endDate = "2026-06-25"),
                Care(6, "병원 방문", CareKind.CLINIC, everyDays = 0),
            ),
            data.cares,
        )
        assertEquals(setOf(Check(1, "2026-06-20", 1), Check(1, "2026-06-21", 1), Check(2, "2026-06-25", 1)), data.checks.toSet())
    }

    @Test
    fun datesInLocalDigitsAreReadable() = assertEquals("2026-06-20", version1 { execSQL("INSERT INTO hair_photo_records VALUES (1,'٢٠٢٦-٠٦-٢٠','정면','a.jpg','')") }.photos.single().date)

    @Test
    fun emptyLogOpens() = assertTrue(version1 { }.isEmpty)

    @Test
    fun plainTextPinIsErasedAndTheAppStaysLocked() {
        val old = context.getSharedPreferences("scalp_care_prefs", Context.MODE_PRIVATE)
        old.edit().putString("app_pin", "1234").commit()
        assertTrue(SettingsStore.open(context).settings.value.appLock)
        assertTrue(old.all.isEmpty())
        // 다음에 열 때도 그대로다.
        assertTrue(SettingsStore.open(context).settings.value.appLock)
    }

    @Test
    fun withoutAPinTheAppStaysOpen() {
        context.getSharedPreferences("scalp_care_prefs", Context.MODE_PRIVATE).edit().putString("app_pin", "").commit()
        assertFalse(SettingsStore.open(context).settings.value.appLock)
    }
}
