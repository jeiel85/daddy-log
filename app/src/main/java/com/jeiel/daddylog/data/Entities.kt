package com.jeiel.daddylog.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/** 찍는 자리. [overhead]는 휴대폰을 머리 위에 들어 화면을 볼 수 없는 자리다. */
enum class Angle(val label: String, val guide: String, val overhead: Boolean = false) {
    FRONT("이마", "머리를 넘겨 이마 선이 다 보이게 하고, 눈썹을 화면 아래쪽에 맞춰요"),
    CROWN("정수리", "휴대폰을 머리 위에 눕혀 들고 가마가 가운데 오게 해요", overhead = true),
    TOP("윗머리", "고개를 숙이고 가르마가 세로로 오게 해요", overhead = true),
    LEFT("왼쪽", "귀 위에서 관자놀이까지 보이게 해요"),
    RIGHT("오른쪽", "귀 위에서 관자놀이까지 보이게 해요"),

    /** 1.0은 왼쪽과 오른쪽을 나누지 않았다. 옛 사진이 있을 때만 보인다. */
    SIDE("옆", "예전 버전에서 찍은 옆 사진이에요"),
}

/** 찍을 때 휴대폰이 받던 중력의 방향(길이 1). 다음에 같은 기울기로 들게 하는 데 쓴다. */
data class Gravity(val x: Float, val y: Float, val z: Float)

/** 비교할 때 겹치도록 옮긴 정도. 옮긴 거리는 사진 폭에 대한 비율이다. */
data class Fit(val shiftX: Float = 0f, val shiftY: Float = 0f, val scale: Float = 1f, val turn: Float = 0f)

@Entity(tableName = "photos")
data class Photo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val angle: Angle,
    /** 사진 폴더 안의 파일 이름. */
    val file: String,
    val memo: String = "",
    @Embedded(prefix = "g") val gravity: Gravity? = null,
    /** 찍은 곳의 밝기(노출 단계). 1이 늘면 두 배 밝다. 같은 렌즈끼리만 견줄 수 있다. */
    val light: Float? = null,
    val front: Boolean = false,
    @Embedded val fit: Fit = Fit(),
)

enum class CareKind(val label: String, val unit: String) {
    PILL("먹는 약", "알"), TOPICAL("바르는 약", "회분"), SUPPLEMENT("영양제", "알"), SHAMPOO("샴푸", "회분"), MASSAGE("두피 마사지", ""), CLINIC("병원·시술", ""), OTHER("그 밖", "")
}

/**
 * 챙기는 것 하나. [weekdays]가 0이 아니면 그 요일마다(일요일이 1, 토요일이 64), 아니면 [everyDays]일마다 한다.
 * 둘 다 0이면 정해 둔 날 없이 할 때마다 적는다.
 */
@Entity(tableName = "cares")
data class Care(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: CareKind = CareKind.PILL,
    val dose: String = "",
    /** 비어 있으면 언제부터 했는지 모른다. */
    val startDate: String = "",
    /** 그만둔 날(그날까지는 했다). 비어 있으면 하는 중이다. */
    val endDate: String = "",
    val everyDays: Int = 1,
    val weekdays: Int = 0,
    val perDay: Int = 1,
    /** 알릴 시각 "08:00,21:00". 비어 있으면 알리지 않는다. */
    val times: String = "",
    /** [stockDate] 아침에 갖고 있던 양. 세지 않으면 null. */
    val stock: Int? = null,
    val stockDate: String = "",
    val perTime: Int = 1,
) {
    val isActive: Boolean get() = endDate.isEmpty()
    val isScheduled: Boolean get() = weekdays != 0 || everyDays > 0
    val timeList: List<String> get() = times.split(',').filter { it.isNotEmpty() }
}

@Entity(
    tableName = "checks", primaryKeys = ["careId", "date"],
    foreignKeys = [ForeignKey(entity = Care::class, parentColumns = ["id"], childColumns = ["careId"], onDelete = ForeignKey.CASCADE)],
)
data class Check(val careId: Long, val date: String, val count: Int)

enum class Shed(val label: String) { LESS("적었어요"), USUAL("평소만큼"), MORE("많았어요") }

/** 하루 상태. 여러 개를 고르는 칸은 쉼표로 잇는다. */
@Entity(tableName = "notes")
data class Note(
    @PrimaryKey val date: String,
    val scalp: String = "",
    val hair: String = "",
    val shed: Shed? = null,
    val stress: Int? = null,
    val sleep: Double? = null,
    val alcohol: Boolean = false,
    val exercise: Boolean = false,
    val memo: String = "",
) {
    val isBlank: Boolean get() = this == Note(date)
    val scalpList: List<String> get() = scalp.split(',').filter { it.isNotBlank() }
    val hairList: List<String> get() = hair.split(',').filter { it.isNotBlank() }
}

data class LogData(
    val photos: List<Photo> = emptyList(),
    val cares: List<Care> = emptyList(),
    val checks: List<Check> = emptyList(),
    val notes: List<Note> = emptyList(),
) {
    val isEmpty: Boolean get() = photos.isEmpty() && cares.isEmpty() && notes.isEmpty()
}
