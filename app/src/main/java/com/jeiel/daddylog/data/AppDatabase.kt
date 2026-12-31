package com.jeiel.daddylog.data

import android.content.Context
import android.database.Cursor
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.jeiel.daddylog.domain.OldCheck
import com.jeiel.daddylog.domain.OldLog
import com.jeiel.daddylog.domain.OldNote
import com.jeiel.daddylog.domain.OldPhoto
import com.jeiel.daddylog.domain.OldRoutine

@Database(entities = [Photo::class, Care::class, Check::class, Note::class], version = 2, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): LogDao

    companion object {
        const val NAME = "scalp_care_database"

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: open(context.applicationContext, NAME).also { instance = it }
        }

        // 업그레이드 경로가 빠지면 기록을 비우는 대신 여는 데 실패해야 한다. 그래서 fallbackToDestructiveMigration을 쓰지 않는다.
        fun open(context: Context, name: String): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, name).addMigrations(FROM_1_TO_2).build()

        /** 1.0 기록을 옮긴다. 무엇을 어떻게 바꾸는지는 [OldLog]에 있다. */
        val FROM_1_TO_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val log = OldLog(
                    db.read("SELECT id, date, angleType, imagePath, memo FROM hair_photo_records ORDER BY id") {
                        OldPhoto(it.getLong(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4))
                    },
                    db.read("SELECT date, scalpState, hairState, stressScore, sleepHours, alcohol, exercise, memo FROM scalp_condition_records ORDER BY id") {
                        OldNote(it.getString(0), it.getString(1), it.getString(2), it.getInt(3), it.getDouble(4), it.getInt(5) != 0, it.getInt(6) != 0, it.getString(7))
                    },
                    db.read("SELECT id, title, category, isActive FROM hair_care_routines ORDER BY id") {
                        OldRoutine(it.getLong(0), it.getString(1), it.getString(2), it.getInt(3) != 0)
                    },
                    db.read("SELECT routineId, date FROM hair_care_checks WHERE isDone = 1") { OldCheck(it.getLong(0), it.getString(1)) },
                ).convert()

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `photos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` TEXT NOT NULL, `angle` TEXT NOT NULL, `file` TEXT NOT NULL, `memo` TEXT NOT NULL, " +
                        "`light` REAL, `front` INTEGER NOT NULL, `gx` REAL, `gy` REAL, `gz` REAL, `shiftX` REAL NOT NULL, `shiftY` REAL NOT NULL, `scale` REAL NOT NULL, `turn` REAL NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cares` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, `dose` TEXT NOT NULL, `startDate` TEXT NOT NULL, `endDate` TEXT NOT NULL, " +
                        "`everyDays` INTEGER NOT NULL, `weekdays` INTEGER NOT NULL, `perDay` INTEGER NOT NULL, `times` TEXT NOT NULL, `stock` INTEGER, `stockDate` TEXT NOT NULL, `perTime` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `checks` (`careId` INTEGER NOT NULL, `date` TEXT NOT NULL, `count` INTEGER NOT NULL, PRIMARY KEY(`careId`, `date`), " +
                        "FOREIGN KEY(`careId`) REFERENCES `cares`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `notes` (`date` TEXT NOT NULL, `scalp` TEXT NOT NULL, `hair` TEXT NOT NULL, `shed` TEXT, `stress` INTEGER, `sleep` REAL, " +
                        "`alcohol` INTEGER NOT NULL, `exercise` INTEGER NOT NULL, `memo` TEXT NOT NULL, PRIMARY KEY(`date`))"
                )
                log.photos.forEach {
                    db.execSQL("INSERT INTO photos (id, date, angle, file, memo, front, shiftX, shiftY, scale, turn) VALUES (?,?,?,?,?,0,0,0,1,0)", arrayOf<Any?>(it.id, it.date, it.angle.name, it.file, it.memo))
                }
                log.cares.forEach {
                    db.execSQL(
                        "INSERT INTO cares (id, name, kind, dose, startDate, endDate, everyDays, weekdays, perDay, times, stockDate, perTime) VALUES (?,?,?,'',?,?,?,0,1,'','',1)",
                        arrayOf<Any?>(it.id, it.name, it.kind.name, it.startDate, it.endDate, it.everyDays),
                    )
                }
                log.checks.forEach { db.execSQL("INSERT INTO checks (careId, date, count) VALUES (?,?,?)", arrayOf<Any?>(it.careId, it.date, it.count)) }
                log.notes.forEach {
                    db.execSQL(
                        "INSERT INTO notes (date, scalp, hair, shed, stress, sleep, alcohol, exercise, memo) VALUES (?,?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(it.date, it.scalp, it.hair, it.shed?.name, it.stress, it.sleep, if (it.alcohol) 1 else 0, if (it.exercise) 1 else 0, it.memo),
                    )
                }
                listOf("hair_photo_records", "scalp_condition_records", "hair_care_checks", "hair_care_routines").forEach { db.execSQL("DROP TABLE $it") }
            }
        }

        private fun <T> SupportSQLiteDatabase.read(sql: String, row: (Cursor) -> T): List<T> =
            query(sql).use { c -> buildList { while (c.moveToNext()) add(row(c)) } }
    }
}
