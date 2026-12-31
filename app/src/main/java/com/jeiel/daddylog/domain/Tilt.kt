package com.jeiel.daddylog.domain

import com.jeiel.daddylog.data.Gravity
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sqrt

object Tilt {
    /** 이만큼 안이면 같은 기울기로 본다. */
    const val MATCH = 5f

    /** 한 번 맞은 뒤에는 손떨림에 풀리지 않도록 조금 더 봐준다. */
    const val RELEASE = 8f

    fun normalized(x: Float, y: Float, z: Float): Gravity? {
        val length = sqrt(x * x + y * y + z * z)
        return if (length < 1f) null else Gravity(x / length, y / length, z / length)
    }

    /** 두 기울기의 차이(도). */
    fun degrees(a: Gravity, b: Gravity): Float =
        Math.toDegrees(acos((a.x * b.x + a.y * b.y + a.z * b.z).coerceIn(-1f, 1f).toDouble())).toFloat()

    /**
     * 물방울 수평계처럼 보일 어긋남(가로, 세로). 맞으면 (0, 0)이고 1이면 한참 벗어났다.
     * 휴대폰을 세웠을 때 가로는 갸우뚱함, 눕혔을 때 가로는 옆으로 기욺이다.
     */
    fun offset(now: Gravity, target: Gravity): Pair<Float, Float> {
        val foreAft = now.y * target.z - now.z * target.y
        val sideways = if (abs(target.z) > 0.7f) now.z * target.x - now.x * target.z else now.x * target.y - now.y * target.x
        return sideways to foreAft
    }
}

/** 기울기가 맞은 채로 잠깐 머무르면 찍는다. 시각은 밀리초다. */
class AutoShutter(private val startAt: Long, private val target: Gravity) {
    enum class Step { WAIT, SEARCH, HOLD, SHOOT, GIVE_UP }

    private var matchedAt: Long? = null

    fun feed(now: Gravity, time: Long): Step {
        // 단추를 누르고 휴대폰을 머리 위로 옮길 틈을 준다.
        if (time < startAt + SETTLE) return Step.WAIT
        val off = Tilt.degrees(now, target)
        val since = matchedAt
        if (off <= (if (since == null) Tilt.MATCH else Tilt.RELEASE)) {
            if (since == null) matchedAt = time
            else if (time - since >= HOLD) return Step.SHOOT
            return Step.HOLD
        }
        matchedAt = null
        return if (time > startAt + PATIENCE) Step.GIVE_UP else Step.SEARCH
    }

    companion object {
        const val SETTLE = 2_000L
        const val HOLD = 1_500L
        const val PATIENCE = 30_000L
    }
}

object Light {
    /** 한 단계(두 배) 넘게 다르면 머리숱이 달라 보인다. */
    fun advice(now: Float?, before: Float?): String = when {
        now == null || before == null -> ""
        now - before <= -1f -> "지난번보다 어두워요"
        now - before >= 1f -> "지난번보다 밝아요"
        else -> ""
    }

    /** 밝기의 평균([luma], 0~255)과 노출에서 찍는 곳의 밝기를 셈한다. */
    fun of(luma: Float, exposureNanos: Long, iso: Int): Float? {
        if (luma <= 0f || exposureNanos <= 0 || iso <= 0) return null
        return (Math.log(luma / (exposureNanos / 1e9 * iso)) / Math.log(2.0)).toFloat()
    }
}
