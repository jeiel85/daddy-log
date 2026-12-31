package com.jeiel.daddylog.domain

import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.Care
import com.jeiel.daddylog.data.LogData
import com.jeiel.daddylog.data.Note
import com.jeiel.daddylog.data.Photo

/** 하루에 [target]번 가운데 [done]번 했다. 정해 둔 날이 없는 것은 [target]이 0이다. */
data class CareDay(val care: Care, val done: Int, val target: Int) {
    val isDone: Boolean get() = done >= maxOf(target, 1)
}

/** 해야 할 [total]번 가운데 [done]번. */
data class Rate(val done: Int, val total: Int) {
    val percent: Int get() = if (total == 0) 0 else done * 100 / total
}

/** 남은 양과, 정한 대로 쓰면 오늘부터 며칠 뒤에 모자라는지. */
data class Left(val count: Int, val days: Int)

/** 이 날이 하기로 한 날인가. */
fun Care.isDueOn(date: String): Boolean = when {
    startDate.isNotEmpty() && date < startDate -> false
    endDate.isNotEmpty() && date > endDate -> false
    weekdays != 0 -> weekdays and (1 shl Days.weekdayIndex(date)) != 0
    everyDays <= 0 -> false
    everyDays == 1 -> true
    startDate.isEmpty() -> false
    else -> Days.between(startDate, date) % everyDays == 0
}

/** 화면이 보는 기록. 저장된 것에서 셈한 것을 모은다. */
class LogBook(val data: LogData, val today: String) {
    private val counts = data.checks.associate { (it.careId to it.date) to it.count }
    private val notes = data.notes.associateBy { it.date }

    val active: List<Care> = data.cares.filter { it.isActive }
    val stopped: List<Care> = data.cares.filter { !it.isActive }.sortedByDescending { it.endDate }

    fun care(id: Long): Care? = data.cares.firstOrNull { it.id == id }
    fun note(date: String): Note? = notes[date]
    fun done(care: Care, date: String): Int = counts[care.id to date] ?: 0

    /** 그날 하기로 한 것과, 정해 두지 않고 적는 것. 그날 이미 표시한 것은 일정을 바꿨어도 보인다. */
    fun day(date: String): List<CareDay> = data.cares.mapNotNull { care ->
        val done = done(care, date)
        when {
            care.isDueOn(date) -> CareDay(care, done, care.perDay)
            done > 0 || (!care.isScheduled && care.isActive && date >= care.startDate) -> CareDay(care, done, 0)
            else -> null
        }
    }

    /** 최근 [days]일 동안 얼마나 했는지. 오늘은 아직 끝나지 않았으므로 다 했을 때만 넣는다. 세어 볼 날이 없으면 null. */
    fun rate(care: Care, days: Int = 30): Rate? {
        val from = maxOf(care.startDate.ifEmpty { firstCheck(care) ?: return null }, Days.plus(today, -days + 1))
        val until = if (done(care, today) >= care.perDay) today else Days.plus(today, -1)
        val to = if (care.endDate.isEmpty()) until else minOf(until, care.endDate)
        val due = Days.range(from, to).filter { care.isDueOn(it) }
        if (due.isEmpty()) return null
        return Rate(due.sumOf { minOf(done(care, it), care.perDay) }, due.size * care.perDay)
    }

    private fun firstCheck(care: Care): String? = data.checks.filter { it.careId == care.id }.minOfOrNull { it.date }

    fun left(care: Care): Left? {
        val stock = care.stock ?: return null
        val used = data.checks.filter { it.careId == care.id && it.date >= care.stockDate }.sumOf { it.count } * care.perTime
        val count = (stock - used).coerceAtLeast(0)
        if (!care.isScheduled || !care.isActive) return Left(count, LONG)
        // 오늘 이미 쓴 것은 빠져 있으므로 오늘은 남은 횟수만 센다.
        var rest = count / care.perTime
        for (i in 0 until LONG) {
            val date = Days.plus(today, i)
            if (!care.isDueOn(date)) continue
            val need = if (i == 0) (care.perDay - done(care, date)).coerceAtLeast(0) else care.perDay
            if (rest < need) return Left(count, i)
            rest -= need
        }
        return Left(count, LONG)
    }

    /** 다 떨어져 가는 것. 약을 타러 갈 시간을 주려고 일주일 전부터 알린다. */
    val runningOut: List<Pair<Care, Left>> get() = active.mapNotNull { c -> left(c)?.takeIf { it.days <= SOON }?.let { c to it } }

    val angles: List<Angle> = Angle.entries.filter { a -> a != Angle.SIDE || data.photos.any { it.angle == a } }
    fun photos(angle: Angle): List<Photo> = data.photos.filter { it.angle == angle }
    fun lastPhoto(angle: Angle): Photo? = photos(angle).lastOrNull()
    val lastPhotoDate: String? = data.photos.maxOfOrNull { it.date }

    /** 다음에 사진을 찍을 날. 한 장도 없으면 null. */
    fun nextPhotoDate(every: Int): String? = lastPhotoDate?.let { Days.plus(it, every) }

    companion object {
        const val SOON = 7
        const val LONG = 400
    }
}
