package com.jeiel.daddylog.ui.screens

import android.graphics.Matrix
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.Care
import com.jeiel.daddylog.data.Fit
import com.jeiel.daddylog.data.Photo
import com.jeiel.daddylog.data.Shed
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.domain.isDueOn
import com.jeiel.daddylog.domain.scheduleText
import com.jeiel.daddylog.report.PhotoDraw
import com.jeiel.daddylog.ui.components.AppIcons
import com.jeiel.daddylog.ui.components.Card
import com.jeiel.daddylog.ui.components.Centered
import com.jeiel.daddylog.ui.components.Choice
import com.jeiel.daddylog.ui.components.Empty
import com.jeiel.daddylog.ui.components.LARGE
import com.jeiel.daddylog.ui.components.Line
import com.jeiel.daddylog.ui.components.PHOTO_HEIGHT
import com.jeiel.daddylog.ui.components.PrimaryButton
import com.jeiel.daddylog.ui.components.SecondaryButton
import com.jeiel.daddylog.ui.components.SectionTitle
import com.jeiel.daddylog.ui.components.Thumb
import com.jeiel.daddylog.ui.components.TopBar
import com.jeiel.daddylog.ui.components.rememberPhoto
import com.jeiel.daddylog.ui.theme.LocalInk
import com.jeiel.daddylog.viewmodel.LogActions

@Composable
fun ChangeScreen(book: LogBook, angle: Angle, onAngle: (Angle) -> Unit, go: Navigator, exportCompare: (Photo, Photo) -> Unit, exportReport: () -> Unit) {
    val photos = book.photos(angle)
    // 고르지 않았으면 처음과 마지막을 견준다. 고른 사진을 지웠거나 자리를 바꾸면 다시 처음과 마지막이다.
    var beforeId by rememberSaveable(angle) { mutableLongStateOf(0) }
    var afterId by rememberSaveable(angle) { mutableLongStateOf(0) }
    val before = photos.firstOrNull { it.id == beforeId } ?: photos.firstOrNull()
    val after = photos.firstOrNull { it.id == afterId } ?: photos.lastOrNull()
    var side by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable(angle) { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TopBar("변화")
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                AngleChoices(book.angles, angle, Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp), onAngle)
                if (before == null || after == null || before.id == after.id) Empty(
                    if (before == null) "${angle.label} 사진이 없어요" else "견줄 사진이 한 장 더 필요해요",
                    if (before == null) "두 장을 찍으면 여기에서 나란히 볼 수 있어요" else "${Days.dotted(before.date)}에 한 장 찍었어요. 머리카락은 천천히 변하므로 한 달 뒤쯤 찍는 것이 좋아요",
                ) { SecondaryButton("사진 찍기", { go.camera(if (angle == Angle.SIDE) Angle.LEFT else angle) }, icon = AppIcons.Camera) }
                else {
                    ComparePane(rememberPhoto(before.file, LARGE)?.image, rememberPhoto(after.file, LARGE)?.image, before.fit, after.fit, side)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        DateButton("앞", before, choosing == 1, Modifier.weight(1f)) { choosing = if (choosing == 1) 0 else 1 }
                        DateButton("뒤", after, choosing == 2, Modifier.weight(1f)) { choosing = if (choosing == 2) 0 else 2 }
                    }
                    if (choosing != 0) LazyRow(Modifier.fillMaxWidth().padding(bottom = 10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(photos, key = { it.id }) { photo ->
                            val chosen = photo.id == (if (choosing == 1) before.id else after.id)
                            Column(Modifier.width(76.dp).clickable { if (choosing == 1) beforeId = photo.id else afterId = photo.id; choosing = 0 }) {
                                Thumb(photo.file, null, Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(4.dp)).border(if (chosen) 3.dp else 0.dp, if (chosen) LocalInk.current.match else Color.Transparent, RoundedCornerShape(4.dp)))
                                Text(Days.dotted(photo.date), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                        }
                    }
                    Text(
                        "두 사진 사이 ${if (before.date <= after.date) Days.span(before.date, after.date) else Days.span(after.date, before.date)}", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.titleMedium,
                    )
                    notes(before, after)?.let { Text(it, Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soon) }
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice("밀어 보기", !side, { side = false })
                        Choice("나란히", side, { side = true })
                    }
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("위치 맞추기", { go.fit(before.id, after.id) }, Modifier.weight(1f))
                        SecondaryButton("그림으로 저장", { exportCompare(before, after) }, Modifier.weight(1f))
                    }
                }
                if (book.data.cares.isNotEmpty()) {
                    SectionTitle("챙긴 것", trailing = "최근 30일")
                    Card(Modifier.padding(horizontal = 16.dp)) { (book.active + book.stopped).forEachIndexed { i, care -> if (i > 0) Line(); CareProgress(book, care) { go.care(care.id) } } }
                }
                Shedding(book)
                if (!book.data.isEmpty) {
                    SectionTitle("병원에 갈 때")
                    Card(Modifier.padding(horizontal = 16.dp)) {
                        Row(Modifier.fillMaxWidth().clickable(onClick = exportReport).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("진료용 PDF 만들기", style = MaterialTheme.typography.bodyLarge)
                                Text("챙긴 것과 기간, 최근 상태, 자리마다 처음과 마지막 사진이 들어가요. 메모는 빼요", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
                            }
                            Icon(AppIcons.Forward, null, tint = LocalInk.current.soft)
                        }
                    }
                }
            }
        }
    }
}

/** 견주기 전에 알아 둘 것. 찍은 조건이 다르면 머리숱이 달라 보일 수 있다. */
private fun notes(a: Photo, b: Photo): String? {
    val dark = a.light != null && b.light != null && a.front == b.front && kotlin.math.abs(a.light - b.light) >= 1f
    return if (dark) "두 사진의 밝기가 달라요. 밝을수록 두피가 더 비쳐 보여요" else null
}

@Composable
private fun DateButton(label: String, photo: Photo, open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ink = LocalInk.current
    Row(
        modifier.clip(RoundedCornerShape(8.dp)).background(ink.sheet).border(1.dp, if (open) ink.ink else ink.line, RoundedCornerShape(8.dp)).clickable(onClickLabel = "$label 사진 고르기", onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodySmall, color = ink.soft)
        Text(Days.dotted(photo.date), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Icon(AppIcons.Down, null, Modifier.size(18.dp), tint = ink.soft)
    }
}

/** 두 사진을 겹쳐 놓고 가운데 손잡이를 밀어 보거나 나란히 본다. 두 손가락으로 벌리면 둘 다 함께 커진다. */
@Composable
fun ComparePane(before: ImageBitmap?, after: ImageBitmap?, fitBefore: Fit, fitAfter: Fit, side: Boolean, firstSplit: Float = 0.5f) {
    var split by rememberSaveable { mutableFloatStateOf(firstSplit) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val gestures = Modifier.pointerInput(side) {
        // 확대한 만큼만 끌 수 있어 사진이 화면 밖으로 사라지지 않는다.
        val width = if (side) size.width / 2f else size.width.toFloat()
        detectTransformGestures { center, move, scale, _ ->
            val next = (zoom * scale).coerceIn(1f, 6f)
            val focus = Offset(center.x % width, center.y)
            val moved = focus - (focus - pan) * (next / zoom) + move
            zoom = next
            pan = Offset(moved.x.coerceIn(width * (1 - next), 0f), moved.y.coerceIn(size.height * (1 - next), 0f))
        }
    }.pointerInput(Unit) { detectTapGestures(onDoubleTap = { if (zoom > 1f) { zoom = 1f; pan = Offset.Zero } else zoom = 2f }) }
    BoxWithConstraints(Modifier.fillMaxWidth().wrapContentWidth().heightIn(max = PHOTO_HEIGHT).aspectRatio(if (side) 1.5f else 0.75f).background(Color(0xFF111213)).then(gestures).semantics { contentDescription = "앞뒤 사진 비교" }) {
        val full = constraints.maxWidth.toFloat()
        Canvas(Modifier.fillMaxSize()) {
            val view = Matrix().apply { setScale(zoom, zoom); postTranslate(pan.x, pan.y) }
            drawIntoCanvas { canvas ->
                val c = canvas.nativeCanvas
                if (side) {
                    val half = size.width / 2
                    val box = RectF(0f, 0f, half - 2, size.height)
                    before?.let { PhotoDraw.draw(c, it.asAndroidBitmap(), box, fitBefore, view = view) }
                    c.save()
                    c.translate(half + 2, 0f)
                    after?.let { PhotoDraw.draw(c, it.asAndroidBitmap(), box, fitAfter, view = view) }
                    c.restore()
                } else {
                    val box = RectF(0f, 0f, size.width, size.height)
                    before?.let { PhotoDraw.draw(c, it.asAndroidBitmap(), box, fitBefore, RectF(0f, 0f, size.width * split, size.height), view) }
                    after?.let { PhotoDraw.draw(c, it.asAndroidBitmap(), box, fitAfter, RectF(size.width * split, 0f, size.width, size.height), view) }
                }
            }
        }
        if (!side) {
            Tag("앞", Modifier.align(Alignment.BottomStart))
            Tag("뒤", Modifier.align(Alignment.BottomEnd))
            Box(
                Modifier.offset(x = maxWidth * split - 24.dp).width(48.dp).fillMaxHeight()
                    .pointerInput(full) { detectHorizontalDragGestures { change, dx -> change.consume(); split = (split + dx / full).coerceIn(0f, 1f) } }
                    .semantics {
                        contentDescription = "앞뒤 경계"
                        progressBarRangeInfo = ProgressBarRangeInfo(split, 0f..1f)
                        setProgress { split = it.coerceIn(0f, 1f); true }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(2.dp).fillMaxHeight().background(Color.White))
                Row(Modifier.size(40.dp).clip(CircleShape).background(Color.White), Arrangement.Center, Alignment.CenterVertically) {
                    Icon(AppIcons.Back, null, Modifier.size(15.dp), tint = Color(0xFF1E2022))
                    Icon(AppIcons.Forward, null, Modifier.size(15.dp), tint = Color(0xFF1E2022))
                }
            }
        } else {
            Tag("앞", Modifier.align(Alignment.BottomStart))
            Tag("뒤", Modifier.align(Alignment.BottomStart).offset(x = maxWidth / 2))
        }
    }
}

@Composable
private fun Tag(text: String, modifier: Modifier) =
    Text(text, modifier.padding(10.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xB3000000)).padding(horizontal = 9.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = Color.White)

/** 최근 30일 가운데 며칠 했는지. 하기로 한 날만 칸이 있다. */
@Composable
private fun CareProgress(book: LogBook, care: Care, onClick: () -> Unit) {
    val ink = LocalInk.current
    val rate = if (care.isActive) book.rate(care) else null
    Column(Modifier.fillMaxWidth().clickable(onClickLabel = "고치기", onClick = onClick).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(care.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(if (!care.isActive) "그만둠" else rate?.let { "${it.total}번 중 ${it.done}번" }.orEmpty(), style = MaterialTheme.typography.titleSmall)
        }
        if (rate != null) Row(Modifier.fillMaxWidth().height(14.dp).semantics { contentDescription = "${rate.percent}% 했어요" }, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Days.range(Days.plus(book.today, -29), book.today).forEach { date ->
                val done = book.done(care, date)
                val color = when { done >= care.perDay -> ink.match; done > 0 -> ink.match.copy(alpha = 0.45f); care.isDueOn(date) -> ink.line; else -> Color.Transparent }
                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(color))
            }
        }
        Text(
            listOf(care.dose, care.scheduleText(), (if (care.startDate.isEmpty()) "" else Days.dotted(care.startDate) + "부터") + if (care.isActive) "" else " " + Days.dotted(care.endDate) + "까지").filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall, color = ink.soft,
        )
    }
}

/** 빠진 정도를 적은 날만 달마다 센다. */
@Composable
private fun Shedding(book: LogBook) {
    val months = book.data.notes.filter { it.shed != null }.groupBy { it.date.take(7) }.entries.sortedByDescending { it.key }.take(6)
    if (months.isEmpty()) return
    SectionTitle("빠진 머리카락")
    Card(Modifier.padding(horizontal = 16.dp)) {
        months.forEachIndexed { i, (month, notes) ->
            if (i > 0) Line()
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("${month.takeLast(2).toInt()}월", Modifier.width(56.dp), style = MaterialTheme.typography.titleSmall)
                Text(
                    listOf(Shed.MORE to "많음", Shed.USUAL to "평소", Shed.LESS to "적음").mapNotNull { (s, label) -> notes.count { it.shed == s }.takeIf { it > 0 }?.let { "$label ${it}일" } }.joinToString("  "),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** 뒤 사진을 손가락으로 옮기고, 벌리고, 돌려 앞 사진에 맞춘다. 원래 사진은 바뀌지 않는다. */
@Composable
fun FitScreen(book: LogBook, actions: LogActions, go: Navigator, beforeId: Long, afterId: Long) {
    val before = book.data.photos.firstOrNull { it.id == beforeId } ?: return
    val after = book.data.photos.firstOrNull { it.id == afterId } ?: return
    var shiftX by rememberSaveable { mutableFloatStateOf(after.fit.shiftX) }
    var shiftY by rememberSaveable { mutableFloatStateOf(after.fit.shiftY) }
    var scale by rememberSaveable { mutableFloatStateOf(after.fit.scale) }
    var turn by rememberSaveable { mutableFloatStateOf(after.fit.turn) }
    val fit = Fit(shiftX, shiftY, scale, turn)
    val under = rememberPhoto(before.file, LARGE)?.image
    val over = rememberPhoto(after.file, LARGE)?.image
    Column(Modifier.fillMaxSize()) {
        TopBar("위치 맞추기", go::back, close = true) {
            if (fit != Fit()) androidx.compose.material3.TextButton({ shiftX = 0f; shiftY = 0f; scale = 1f; turn = 0f }) { Text("처음으로") }
        }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Canvas(
                    Modifier.align(Alignment.CenterHorizontally).heightIn(max = PHOTO_HEIGHT).aspectRatio(0.75f).background(Color(0xFF111213)).semantics { contentDescription = "뒤 사진을 옮겨 앞 사진에 맞추는 곳" }.pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, rotation ->
                            shiftX = (shiftX + pan.x / size.width).coerceIn(-0.6f, 0.6f)
                            shiftY = (shiftY + pan.y / size.width).coerceIn(-0.6f, 0.6f)
                            scale = (scale * zoom).coerceIn(0.5f, 3f)
                            turn = (turn + rotation).coerceIn(-45f, 45f)
                        }
                    },
                ) {
                    drawIntoCanvas {
                        val box = RectF(0f, 0f, size.width, size.height)
                        under?.let { b -> PhotoDraw.draw(it.nativeCanvas, b.asAndroidBitmap(), box, before.fit) }
                        over?.let { b -> PhotoDraw.draw(it.nativeCanvas, b.asAndroidBitmap(), box, fit, alpha = 0.5f) }
                    }
                }
                Text("위에 비치는 ${Days.dotted(after.date)} 사진을 끌고, 벌리고, 돌려서 ${Days.dotted(before.date)} 사진에 겹쳐 주세요. 가마나 점처럼 변하지 않는 곳에 맞추면 쉬워요.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
                Nudge("좌우", { shiftX = (shiftX - 0.005f).coerceAtLeast(-0.6f) }, { shiftX = (shiftX + 0.005f).coerceAtMost(0.6f) }, "왼쪽으로", "오른쪽으로")
                Nudge("위아래", { shiftY = (shiftY - 0.005f).coerceAtLeast(-0.6f) }, { shiftY = (shiftY + 0.005f).coerceAtMost(0.6f) }, "위로", "아래로")
                Nudge("크기", { scale = (scale * 0.99f).coerceAtLeast(0.5f) }, { scale = (scale * 1.01f).coerceAtMost(3f) }, "작게", "크게")
                Nudge("돌리기", { turn = (turn - 0.5f).coerceAtLeast(-45f) }, { turn = (turn + 0.5f).coerceAtMost(45f) }, "왼쪽으로 돌리기", "오른쪽으로 돌리기")
            }
        }
        Centered { PrimaryButton("저장", { actions.updatePhoto(after.copy(fit = fit)); go.back() }, Modifier.fillMaxWidth().padding(16.dp)) }
    }
}

@Composable
private fun Nudge(label: String, less: () -> Unit, more: () -> Unit, lessName: String, moreName: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        IconButton(less) { Icon(AppIcons.Minus, lessName) }
        IconButton(more) { Icon(AppIcons.Plus, moreName) }
    }
}
