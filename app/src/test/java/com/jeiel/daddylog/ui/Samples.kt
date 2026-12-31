package com.jeiel.daddylog.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.Care
import com.jeiel.daddylog.data.CareKind
import com.jeiel.daddylog.data.Check
import com.jeiel.daddylog.data.Gravity
import com.jeiel.daddylog.data.LogData
import com.jeiel.daddylog.data.Note
import com.jeiel.daddylog.data.Photo
import com.jeiel.daddylog.data.Shed
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.ui.components.PhotoLoader

/** 화면 그림에 쓰는 기록. 사진은 만들어 낸 가상 인물이고, 날짜마다 구도와 밝기만 조금씩 다르다. 효과가 있는 것처럼 꾸미지 않는다. */
object Samples {
    const val TODAY = "2026-12-31"

    // 시험 목록은 Robolectric이 켜지기 전에 만들어지므로 그림은 처음 그릴 때 읽는다.
    private val originals by lazy { listOf("crown", "front").associateWith { BitmapFactory.decodeStream(checkNotNull(javaClass.classLoader).getResourceAsStream("$it.jpg")).apply { density = Bitmap.DENSITY_NONE } } }

    /** "crown-3.jpg"에서 3은 흔들린 정도다. */
    fun bitmap(file: String): Bitmap {
        val (name, step) = file.removeSuffix(".jpg").split("-")
        val source = originals.getValue(name)
        val n = step.toInt()
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888).apply { density = Bitmap.DENSITY_NONE }
        Canvas(out).apply {
            val zoom = 1.04f + (n % 3) * 0.03f
            translate(source.width / 2f + listOf(0f, 14f, -12f, 8f, -6f)[n % 5], source.height / 2f + listOf(0f, -10f, 12f, 6f, -8f)[n % 5])
            rotate(listOf(0f, 2.5f, -2f, 1f, -1.5f)[n % 5])
            scale(zoom, zoom)
            drawBitmap(source, -source.width / 2f, -source.height / 2f, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return out
    }

    val loader = object : PhotoLoader {
        private val made = mutableMapOf<String, ImageBitmap>()
        override fun ready(name: String, edge: Int) = made.getOrPut(name) { bitmap(name).asImageBitmap() }
        override suspend fun load(name: String, edge: Int) = ready(name, edge)
    }

    private val pill = Care(1, "피나스테리드", CareKind.PILL, "1mg", "2026-08-12", times = "09:00", stock = 90, stockDate = "2026-10-08")
    private val topical = Care(2, "미녹시딜", CareKind.TOPICAL, "5% 1mL", "2026-09-01", perDay = 2, times = "08:00,21:00")
    private val shampoo = Care(3, "약용 샴푸", CareKind.SHAMPOO, startDate = "2026-08-12", everyDays = 0, weekdays = 2 + 8 + 32)
    private val clinic = Care(4, "병원·시술", CareKind.CLINIC, startDate = "2026-08-12", everyDays = 0)
    private val old = Care(5, "비오틴", CareKind.SUPPLEMENT, startDate = "2026-05-01", endDate = "2026-08-10")

    val data = LogData(
        photos = (0..5).flatMap { i ->
            val date = Days.plus("2026-08-12", i * 28)
            listOf(
                Photo(i * 2L + 1, date, Angle.CROWN, "crown-$i.jpg", gravity = Gravity(0f, 0.17f, -0.98f), light = -4f),
                Photo(i * 2L + 2, date, Angle.FRONT, "front-$i.jpg", gravity = Gravity(0f, 0.98f, 0.17f), light = -4f, front = true),
            )
        }.filter { it.date <= TODAY },
        cares = listOf(pill, topical, shampoo, clinic, old),
        checks = Days.range("2026-08-12", TODAY).flatMapIndexed { i, date ->
            listOfNotNull(
                if (i % 13 != 5) Check(1, date, 1) else null,
                if (date >= "2026-09-01" && i % 9 != 4) Check(2, date, if (date == TODAY || i % 5 == 3) 1 else 2) else null,
                if (Days.weekdayIndex(date) in listOf(1, 3, 5)) Check(3, date, 1) else null,
            )
        } + Check(4, "2026-12-10", 1),
        notes = listOf(
            Note("2026-10-03", "가려움", "", Shed.MORE), Note("2026-10-20", "보통", "", Shed.USUAL), Note("2026-11-08", "비듬,가려움", "", Shed.USUAL), Note("2026-11-21", shed = Shed.LESS),
            Note("2026-12-05", "건조함", "", Shed.USUAL), Note("2026-12-14", "가려움,건조함", "힘 없음", Shed.MORE, 4, 5.5, alcohol = true, memo = "비밀 메모"), Note("2026-12-22", "보통", "보통", Shed.LESS, 2, 7.0, exercise = true),
        ),
    )
}
