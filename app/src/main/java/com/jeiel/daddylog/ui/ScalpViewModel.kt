package com.jeiel.daddylog.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jeiel.daddylog.data.*
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

class ScalpViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = ScalpRepository(database.scalpDao())
    private val photoStore = PhotoFileStore(File(application.filesDir, "hair_photos"))
    // 사진 저장(파일+기록), 삭제, 전체 초기화(DB+파일)가 서로 끼어들지 않게 직렬화한다.
    private val photoMutex = Mutex()

    // === App SharedPreferences Configuration ===
    private val sharedPrefs = application.getSharedPreferences("scalp_care_prefs", Context.MODE_PRIVATE)

    // Current operating date (format: yyyy-MM-dd)
    private val _selectedDate = MutableStateFlow(getTodayString())
    private var lastKnownToday = _selectedDate.value
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    // PIN lock state
    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _isPinSetupRequired = MutableStateFlow(false)
    val isPinSetupRequired: StateFlow<Boolean> = _isPinSetupRequired.asStateFlow()

    // Check if user has notification enabled (Saved offline inside SharedPreferences)
    private val _notificationsEnabled = MutableStateFlow(sharedPrefs.getBoolean("notifications_enabled", true))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    // Base preferred angle configuration ("정면", "위쪽", "양쪽 측면", "정수리")
    private val _defaultAngleType = MutableStateFlow(sharedPrefs.getString("default_angle_type", "정면") ?: "정면")
    val defaultAngleType: StateFlow<String> = _defaultAngleType.asStateFlow()

    // === Database Flow Streams ===
    val allPhotoRecords: StateFlow<List<HairPhotoRecord>> = repository.allPhotoRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allScalpRecords: StateFlow<List<ScalpConditionRecord>> = repository.allScalpRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRoutines: StateFlow<List<HairCareRoutine>> = repository.allRoutinesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeRoutines: StateFlow<List<HairCareRoutine>> = repository.activeRoutinesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Selected date's scalp record
    val currentScalpRecord: StateFlow<ScalpConditionRecord?> = _selectedDate
        .flatMapLatest { date -> repository.getScalpRecordFlowByDate(date) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Selected date's routine checks
    val currentChecks: StateFlow<List<HairCareCheck>> = _selectedDate
        .flatMapLatest { date -> repository.getChecksByDate(date) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // App Lock check on launch
        checkPinStatus()
        viewModelScope.launch(Dispatchers.IO) {
            val removed = photoStore.cleanupTempFiles()
            if (removed > 0) Log.i(TAG, "Removed $removed unfinished photo temp file(s)")
        }
    }

    // === Core Actions ===

    fun selectDate(date: String) {
        _selectedDate.value = date
    }

    fun getTodayString(): String = RecordDates.today()

    /** 앱이 다시 보일 때 호출한다. 자정을 넘겼으면 '오늘'을 보던 화면을 새 날짜로 옮긴다. */
    fun onAppResumed() {
        val today = getTodayString()
        _selectedDate.value = RecordDates.selectedAfterResume(_selectedDate.value, lastKnownToday, today)
        lastKnownToday = today
    }

    // Save/Update Scalp Condition
    fun saveScalpCondition(
        scalpState: List<String>,
        hairState: List<String>,
        stressScore: Int,
        sleepHours: Float,
        alcohol: Boolean,
        exercise: Boolean,
        memo: String
    ) {
        viewModelScope.launch {
            val existing = repository.getScalpRecordByDate(_selectedDate.value)
            val record = ScalpConditionRecord(
                id = existing?.id ?: 0,
                date = _selectedDate.value,
                scalpState = scalpState.joinToString(","),
                hairState = hairState.joinToString(","),
                stressScore = stressScore,
                sleepHours = sleepHours,
                alcohol = alcohol,
                exercise = exercise,
                memo = memo
            )
            repository.insertScalpRecord(record)
        }
    }

    // Toggle Checklist state
    fun toggleRoutineCheck(routineId: Int, isChecked: Boolean) {
        viewModelScope.launch {
            repository.saveCheck(routineId, _selectedDate.value, isChecked)
        }
    }

    // Add Custom Routine
    fun addNewRoutine(title: String, category: String = "OTHER") {
        viewModelScope.launch {
            val routine = HairCareRoutine(
                title = title,
                category = category,
                isActive = true
            )
            repository.insertRoutine(routine)
        }
    }

    // Toggle Routine Active Status
    fun toggleRoutineActive(routine: HairCareRoutine, isActive: Boolean) {
        viewModelScope.launch {
            repository.updateRoutine(routine.copy(isActive = isActive))
        }
    }

    // Delete custom routine entirely
    fun deleteRoutine(routine: HairCareRoutine) {
        viewModelScope.launch {
            repository.deleteRoutine(routine)
        }
    }

    // Save/Add Photo Record from Gallery URI. onResult(true) only after the file and the record are both saved.
    fun savePhotoRecord(angleType: String, imageUri: Uri, memo: String, onResult: (Boolean) -> Unit = {}) {
        val date = _selectedDate.value
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                saveRecordForFile(angleType, date, memo) {
                    val context = getApplication<Application>()
                    val input = context.contentResolver.openInputStream(imageUri)
                        ?: throw IOException("Cannot open selected image")
                    input.use { photoStore.importStream(it) }
                }
            }
            onResult(ok)
        }
    }

    /** 카메라가 보관 폴더에 쓴 촬영 파일을 기록으로 확정한다. */
    fun saveCapturedPhoto(angleType: String, capturedFile: File, memo: String, onResult: (Boolean) -> Unit = {}) {
        val date = _selectedDate.value
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                saveRecordForFile(angleType, date, memo) { photoStore.importFile(capturedFile) }
            }
            onResult(ok)
        }
    }

    /** 카메라 촬영 결과를 쓸 임시 파일(사진 보관 폴더 안). */
    fun newCaptureFile(): File = photoStore.newCaptureFile()

    /** 촬영이 실패했을 때 남은 임시 파일을 지운다. */
    fun discardCaptureFile(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            if (file.exists() && !file.delete()) Log.w(TAG, "Failed to delete capture temp file ${file.name}")
        }
    }

    private suspend fun saveRecordForFile(
        angleType: String,
        date: String,
        memo: String,
        writeFile: () -> File
    ): Boolean = photoMutex.withLock {
        val file = try {
            writeFile()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to store photo file", e)
            return@withLock false
        }
        try {
            repository.insertPhotoRecord(
                HairPhotoRecord(date = date, angleType = angleType, imagePath = file.absolutePath, memo = memo)
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to insert photo record; removing orphan file", e)
            photoStore.deleteOwned(file.absolutePath)
            false
        }
    }

    // Delete photo record first, then its file (only files inside the app photo folder).
    fun deletePhotoRecord(record: HairPhotoRecord) {
        viewModelScope.launch(Dispatchers.IO) {
            photoMutex.withLock {
                repository.deletePhotoRecord(record)
                if (!photoStore.deleteOwned(record.imagePath)) {
                    Log.w(TAG, "Photo file not deleted (missing permission or outside photo folder): ${record.id}")
                }
            }
        }
    }

    // === PIN / Security Functions ===

    private fun checkPinStatus() {
        val savedPin = sharedPrefs.getString("app_pin", "") ?: ""
        if (savedPin.isNotEmpty()) {
            _isAppLocked.value = true
            _isPinSetupRequired.value = false
        } else {
            _isAppLocked.value = false
            _isPinSetupRequired.value = true
        }
    }

    fun setupPin(newPin: String) {
        sharedPrefs.edit().putString("app_pin", newPin).apply()
        _isAppLocked.value = false
        _isPinSetupRequired.value = false
    }

    fun removePin() {
        sharedPrefs.edit().putString("app_pin", "").apply()
        _isAppLocked.value = false
        _isPinSetupRequired.value = true
    }

    fun verifyPin(enteredPin: String): Boolean {
        val savedPin = sharedPrefs.getString("app_pin", "") ?: ""
        val matches = savedPin == enteredPin
        if (matches) {
            _isAppLocked.value = false
        }
        return matches
    }

    fun toggleAppLockDirectly(lock: Boolean) {
        if (!lock) {
            _isAppLocked.value = false
        } else {
            val savedPin = sharedPrefs.getString("app_pin", "") ?: ""
            if (savedPin.isNotEmpty()) {
                _isAppLocked.value = true
            }
        }
    }

    // === Settings Configuration Toggles ===

    fun toggleNotifications(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        sharedPrefs.edit().putBoolean("notifications_enabled", enabled).apply()
    }

    fun setDefaultAngle(angle: String) {
        _defaultAngleType.value = angle
        sharedPrefs.edit().putString("default_angle_type", angle).apply()
    }

    // Wipe all app records: DB first (atomically), then the photo files.
    fun clearDatabaseData() {
        viewModelScope.launch(Dispatchers.IO) {
            photoMutex.withLock {
                database.withTransaction { repository.clearAllData() }
                if (!photoStore.deleteAll()) {
                    Log.w(TAG, "Some photo files could not be deleted during reset")
                }
            }
        }
    }

    private companion object {
        const val TAG = "ScalpViewModel"
    }
}
