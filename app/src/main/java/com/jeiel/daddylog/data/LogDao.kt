package com.jeiel.daddylog.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LogDao {
    @Query("SELECT * FROM photos ORDER BY date, id") fun photos(): Flow<List<Photo>>
    @Query("SELECT * FROM cares ORDER BY id") fun cares(): Flow<List<Care>>
    @Query("SELECT * FROM checks") fun checks(): Flow<List<Check>>
    @Query("SELECT * FROM notes ORDER BY date") fun notes(): Flow<List<Note>>

    @Query("SELECT * FROM photos ORDER BY date, id") suspend fun photosOnce(): List<Photo>
    @Query("SELECT * FROM cares ORDER BY id") suspend fun caresOnce(): List<Care>
    @Query("SELECT * FROM checks ORDER BY careId, date") suspend fun checksOnce(): List<Check>
    @Query("SELECT * FROM notes ORDER BY date") suspend fun notesOnce(): List<Note>

    @Insert suspend fun insert(photo: Photo): Long
    @Insert suspend fun insertPhotos(photos: List<Photo>)
    @Update suspend fun update(photo: Photo)
    @Delete suspend fun delete(photo: Photo)

    @Insert suspend fun insert(care: Care): Long
    @Insert suspend fun insertCares(cares: List<Care>)
    @Update suspend fun update(care: Care)
    @Delete suspend fun delete(care: Care)

    @Query("SELECT `count` FROM checks WHERE careId = :careId AND date = :date") suspend fun count(careId: Long, date: String): Int?
    @Upsert suspend fun put(check: Check)
    @Insert suspend fun insertChecks(checks: List<Check>)
    @Query("DELETE FROM checks WHERE careId = :careId AND date = :date") suspend fun deleteCheck(careId: Long, date: String)

    @Upsert suspend fun put(note: Note)
    @Insert suspend fun insertNotes(notes: List<Note>)
    @Query("DELETE FROM notes WHERE date = :date") suspend fun deleteNote(date: String)

    @Query("DELETE FROM photos") suspend fun clearPhotos()
    @Query("DELETE FROM cares") suspend fun clearCares()
    @Query("DELETE FROM checks") suspend fun clearChecks()
    @Query("DELETE FROM notes") suspend fun clearNotes()
}
