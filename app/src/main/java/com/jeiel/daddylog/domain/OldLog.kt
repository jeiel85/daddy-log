package com.jeiel.daddylog.domain

import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.Care
import com.jeiel.daddylog.data.CareKind
import com.jeiel.daddylog.data.Check
import com.jeiel.daddylog.data.LogData
import com.jeiel.daddylog.data.Note
import com.jeiel.daddylog.data.Photo
import com.jeiel.daddylog.data.Shed

class OldPhoto(val id: Long, val date: String, val angle: String, val path: String, val memo: String)
class OldNote(val date: String, val scalp: String, val hair: String, val stress: Int, val sleep: Double, val alcohol: Boolean, val exercise: Boolean, val memo: String)
class OldRoutine(val id: Long, val title: String, val category: String, val active: Boolean)
class OldCheck(val routineId: Long, val date: String)

/** 1.0의 기록을 지금 모양으로 바꾼다. */
class OldLog(private val photos: List<OldPhoto>, private val notes: List<OldNote>, private val routines: List<OldRoutine>, private val checks: List<OldCheck>) {
    fun convert(): LogData {
        val ids = routines.map { it.id }.toSet()
        // 지운 루틴의 표시는 이름을 알 수 없고 1.0에서도 보이지 않았다. 같은 날 두 번 저장된 표시는 하나로 센다.
        val done = checks.filter { it.routineId in ids }.map { Check(it.routineId, date(it.date), 1) }.distinct()
        val byCare = done.groupBy { it.careId }
        return LogData(
            photos.map { Photo(it.id, date(it.date), angle(it.angle), it.path.substringAfterLast('/').substringAfterLast('\\'), it.memo) },
            // 처음부터 들어 있던 루틴 가운데 한 번도 표시하지 않고 끈 것은 옮길 내용이 없다.
            routines.filter { it.active || it.id in byCare }.map { r ->
                val dates = byCare[r.id].orEmpty().map { it.date }.sorted()
                val kind = KINDS[r.category] ?: CareKind.OTHER
                Care(
                    r.id, r.title, kind, startDate = dates.firstOrNull().orEmpty(), endDate = if (r.active) "" else dates.last(),
                    // 병원은 날마다 가는 곳이 아니다. 매일로 두면 안 간 날이 모두 빠뜨린 날이 된다.
                    everyDays = if (kind == CareKind.CLINIC) 0 else 1,
                )
            },
            done,
            notes.associate { n ->
                val hair = n.hair.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                val day = date(n.date)
                day to Note(
                    day, n.scalp, hair.filter { it != MANY }.joinToString(","), if (MANY in hair) Shed.MORE else null,
                    n.stress.takeIf { it in 1..5 }, n.sleep.takeIf { it.isFinite() && it in 0.0..24.0 }, n.alcohol, n.exercise, n.memo,
                )
            }.values.toList(),
        )
    }

    private fun date(raw: String) = asciiDigits(raw)

    private fun angle(old: String) = when (old) { "정면" -> Angle.FRONT; "정수리" -> Angle.CROWN; "위쪽" -> Angle.TOP; else -> Angle.SIDE }

    private companion object {
        const val MANY = "빠짐 많음"
        val KINDS = mapOf(
            "MEDICATION" to CareKind.PILL, "SHAMPOO" to CareKind.SHAMPOO, "TONIC" to CareKind.TOPICAL, "SUPPLEMENTS" to CareKind.SUPPLEMENT,
            "MASSAGE" to CareKind.MASSAGE, "HOSPITAL" to CareKind.CLINIC,
        )
    }
}
