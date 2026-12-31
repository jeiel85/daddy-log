package com.jeiel.daddylog.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 지운 챙기기와 거기 딸린 표시. 되돌릴 때 쓴다. */
data class RemovedCare(val care: Care, val checks: List<Check>)

class LogRepository(private val db: AppDatabase) {
    private val dao = db.dao()

    val data: Flow<LogData> = combine(dao.photos(), dao.cares(), dao.checks(), dao.notes(), ::LogData)

    suspend fun snapshot(): LogData = db.withTransaction { LogData(dao.photosOnce(), dao.caresOnce(), dao.checksOnce(), dao.notesOnce()) }

    suspend fun addPhoto(photo: Photo): Long = dao.insert(photo)
    suspend fun addPhotos(photos: List<Photo>) = db.withTransaction { dao.insertPhotos(photos) }
    suspend fun updatePhoto(photo: Photo) = dao.update(photo)
    suspend fun deletePhoto(photo: Photo) = dao.delete(photo)

    suspend fun saveCare(care: Care): Long = if (care.id == 0L) dao.insert(care) else care.id.also { dao.update(care) }

    suspend fun deleteCare(care: Care): RemovedCare = db.withTransaction {
        val checks = dao.checksOnce().filter { it.careId == care.id }
        dao.delete(care)
        RemovedCare(care, checks)
    }

    suspend fun putBack(removed: RemovedCare) = db.withTransaction { dao.insert(removed.care); dao.insertChecks(removed.checks) }

    /** 그날 한 횟수를 정한다. 0이면 표시를 지운다. */
    suspend fun setCount(careId: Long, date: String, count: Int) =
        if (count <= 0) dao.deleteCheck(careId, date) else dao.put(Check(careId, date, count))

    /** 알림에서 '했어요'를 눌렀을 때. [slot]번째 알림이면 적어도 [slot]번 한 것이 된다. 두 번 눌러도 늘지 않는다. */
    suspend fun reach(careId: Long, date: String, slot: Int) = db.withTransaction {
        if ((dao.count(careId, date) ?: 0) < slot && dao.caresOnce().any { it.id == careId }) dao.put(Check(careId, date, slot))
    }

    suspend fun saveNote(note: Note) = if (note.isBlank) dao.deleteNote(note.date) else dao.put(note)

    suspend fun replaceAll(data: LogData) = db.withTransaction {
        dao.clearPhotos(); dao.clearChecks(); dao.clearCares(); dao.clearNotes()
        dao.insertPhotos(data.photos); dao.insertCares(data.cares); dao.insertChecks(data.checks); dao.insertNotes(data.notes)
    }
}
