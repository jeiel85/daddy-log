package com.jeiel.daddylog.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "hair_photo_records")
data class HairPhotoRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: String, // format: yyyy-MM-dd
    val angleType: String, // "정면", "위쪽", "양쪽 측면", "정수리"
    val imagePath: String,
    val memo: String
)

@Entity(tableName = "scalp_condition_records")
data class ScalpConditionRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: String, // format: yyyy-MM-dd (one unique record per day)
    val scalpState: String, // comma-separated, e.g., "건조함,가려움"
    val hairState: String, // comma-separated, e.g., "얇아짐,힘 없음"
    val stressScore: Int, // 1~5
    val sleepHours: Float,
    val alcohol: Boolean,
    val exercise: Boolean,
    val memo: String
)

@Entity(tableName = "hair_care_routines")
data class HairCareRoutine(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val category: String, // "SHAMPOO", "TONIC", "HOSPITAL", "MEDICATION", "SUPPLEMENTS", "MASSAGE", "OTHER"
    val isActive: Boolean = true
) {
    companion object {
        /** 처음 설치할 때와 데이터 초기화 뒤에 채우는 기본 루틴. */
        fun defaults(): List<HairCareRoutine> = listOf(
            HairCareRoutine(title = "약 복용", category = "MEDICATION"),
            HairCareRoutine(title = "샴푸", category = "SHAMPOO"),
            HairCareRoutine(title = "두피 토닉", category = "TONIC"),
            HairCareRoutine(title = "영양제 복용", category = "SUPPLEMENTS"),
            HairCareRoutine(title = "두피 마사지", category = "MASSAGE"),
            HairCareRoutine(title = "병원 방문", category = "HOSPITAL")
        )
    }
}

@Entity(tableName = "hair_care_checks")
data class HairCareCheck(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val routineId: Int,
    val date: String, // format: yyyy-MM-dd
    val isDone: Boolean
)
