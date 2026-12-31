package com.jeiel.daddylog.domain

import com.jeiel.daddylog.data.Gravity
import com.jeiel.daddylog.domain.AutoShutter.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class TiltTest {
    private fun tilted(degrees: Double) = Math.toRadians(degrees).let { Gravity(0f, cos(it).toFloat(), sin(it).toFloat()) }

    @Test
    fun degreesBetweenTwoTilts() {
        assertEquals(0f, Tilt.degrees(tilted(30.0), tilted(30.0)), 0.1f)
        assertEquals(20f, Tilt.degrees(tilted(30.0), tilted(50.0)), 0.1f)
        assertEquals(180f, Tilt.degrees(Gravity(0f, 0f, 1f), Gravity(0f, 0f, -1f)), 0.1f)
        assertNull(Tilt.normalized(0.1f, 0.1f, 0.1f))
    }

    @Test
    fun theBubbleIsCentredOnlyWhenMatchedAndSwitchesSides() {
        assertEquals(0f, Tilt.offset(tilted(30.0), tilted(30.0)).second, 0.001f)
        val forward = Tilt.offset(tilted(40.0), tilted(30.0)).second
        val back = Tilt.offset(tilted(20.0), tilted(30.0)).second
        assertTrue(forward * back < 0)
        val flat = Gravity(0f, 0f, 1f)
        assertTrue(Tilt.offset(Gravity(0.2f, 0f, 0.98f), flat).first * Tilt.offset(Gravity(-0.2f, 0f, 0.98f), flat).first < 0)
    }

    @Test
    fun shootsOnlyAfterHoldingStillInTheRightTilt() {
        val auto = AutoShutter(0, tilted(80.0))
        // 단추를 막 누른 때는 기울기가 맞아도 찍지 않는다. 화면을 보고 있는 중이다.
        assertEquals(Step.WAIT, auto.feed(tilted(80.0), 1_000))
        assertEquals(Step.SEARCH, auto.feed(tilted(40.0), 2_500))
        assertEquals(Step.HOLD, auto.feed(tilted(77.0), 3_000))
        // 조금 흔들리는 것은 봐주고, 크게 벗어나면 처음부터 다시 센다.
        assertEquals(Step.HOLD, auto.feed(tilted(73.0), 4_000))
        assertEquals(Step.SEARCH, auto.feed(tilted(60.0), 4_400))
        assertEquals(Step.HOLD, auto.feed(tilted(80.0), 5_000))
        assertEquals(Step.HOLD, auto.feed(tilted(80.0), 6_400))
        assertEquals(Step.SHOOT, auto.feed(tilted(80.0), 6_500))
        assertEquals(Step.GIVE_UP, AutoShutter(0, tilted(80.0)).feed(tilted(10.0), 31_000))
    }

    @Test
    fun brightnessIsMeasuredInStops() {
        val bright = Light.of(120f, 10_000_000, 100)!!
        // 화면 밝기는 같아도 감도를 네 배 올려야 했다면 방이 두 단계 어두운 것이다.
        val dark = Light.of(120f, 10_000_000, 400)!!
        assertEquals(2f, bright - dark, 0.001f)
        assertEquals("지난번보다 어두워요", Light.advice(dark, bright))
        assertEquals("지난번보다 밝아요", Light.advice(bright, dark))
        assertEquals("", Light.advice(bright, bright - 0.9f))
        assertEquals("", Light.advice(null, bright))
        assertNull(Light.of(120f, 0, 100))
    }
}
