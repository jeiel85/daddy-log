package com.jeiel.daddylog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.CareKind
import com.jeiel.daddylog.data.Note
import com.jeiel.daddylog.data.Settings
import com.jeiel.daddylog.data.Shed
import com.jeiel.daddylog.domain.CareDay
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.domain.dayCount
import com.jeiel.daddylog.domain.scheduleText
import com.jeiel.daddylog.domain.text
import com.jeiel.daddylog.ui.components.AppIcons
import com.jeiel.daddylog.ui.components.Card
import com.jeiel.daddylog.ui.components.Centered
import com.jeiel.daddylog.ui.components.Line
import com.jeiel.daddylog.ui.components.SecondaryButton
import com.jeiel.daddylog.ui.components.TopBar
import com.jeiel.daddylog.ui.theme.LocalInk
import com.jeiel.daddylog.viewmodel.LogActions

val CareKind.icon: ImageVector get() = when (this) {
    CareKind.PILL -> AppIcons.Pill; CareKind.TOPICAL -> AppIcons.Drop; CareKind.SUPPLEMENT -> AppIcons.Pill; CareKind.SHAMPOO -> AppIcons.Bottle
    CareKind.MASSAGE -> AppIcons.Hand; CareKind.CLINIC -> AppIcons.Clinic; CareKind.OTHER -> AppIcons.Check
}

@Composable
fun TodayScreen(book: LogBook, settings: Settings, actions: LogActions, go: Navigator, lockMissing: Boolean = false) {
    var picked by rememberSaveable { mutableStateOf("") }
    // 자정을 넘기면 보던 '오늘'은 새 오늘이 된다. 지난 날을 골라 보고 있었으면 그대로 둔다.
    val date = picked.ifEmpty { book.today }
    val day = book.day(date)
    Column(Modifier.fillMaxSize()) {
        TopBar(if (date == book.today) "오늘" else Days.monthDay(date)) {
            Text(Days.monthDay(date) + " " + Days.weekday(date) + "요일", Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.soft)
        }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Week(book, date) { picked = if (it == book.today) "" else it }
                if (lockMissing) Banner("앱 잠금이 지금 동작하지 않아요", "휴대폰의 화면 잠금(지문·PIN)을 켜면 앱도 함께 잠겨요")
                if (book.data.cares.isEmpty()) Start(go) else if (day.isEmpty()) Card { Text("이날 하기로 한 것이 없어요", Modifier.padding(20.dp), style = MaterialTheme.typography.bodyLarge) }
                else Card { day.forEachIndexed { i, item -> if (i > 0) Line(); CareRow(book, item, date, actions, go) } }
                if (book.data.cares.isNotEmpty()) SecondaryButton("챙길 것 추가", { go.care() }, Modifier.fillMaxWidth(), AppIcons.Plus)
                if (date == book.today) PhotoCard(book, settings, go)
                NoteCard(book.note(date), date, go)
            }
        }
    }
}

/** 지난 엿새와 오늘. 다 한 날은 채운 동그라미, 하다 만 날은 반만 채운다. */
@Composable
private fun Week(book: LogBook, selected: String, onSelect: (String) -> Unit) {
    val ink = LocalInk.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Days.range(Days.plus(book.today, -6), book.today).forEach { date ->
            val due = book.day(date).filter { it.target > 0 }
            val state = when { due.isEmpty() -> "할 것 없음"; due.all { it.isDone } -> "다 했음"; due.any { it.done > 0 } -> "일부 했음"; else -> "안 했음" }
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (date == selected) ink.fill else ink.paper)
                    .selectable(date == selected, role = Role.Tab) { onSelect(date) }.padding(vertical = 8.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "${Days.monthDay(date)} ${Days.weekday(date)}요일"; stateDescription = state },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(if (date == book.today) "오늘" else Days.weekday(date).toString(), Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.labelSmall, color = if (date == selected) ink.ink else ink.soft, maxLines = 1)
                val done = state == "다 했음"
                Box(Modifier.size(26.dp).clip(CircleShape).background(if (done) ink.match else ink.paper).border(1.5.dp, if (done || state == "일부 했음") ink.match else ink.line, CircleShape), contentAlignment = Alignment.Center) {
                    if (done) Icon(AppIcons.Check, null, Modifier.size(16.dp), tint = ink.onInk)
                    else if (state == "일부 했음") Box(Modifier.size(9.dp).clip(CircleShape).background(ink.match))
                }
            }
        }
    }
}

@Composable
private fun CareRow(book: LogBook, item: CareDay, date: String, actions: LogActions, go: Navigator) {
    val ink = LocalInk.current
    val care = item.care
    val left = if (date == book.today) book.left(care) else null
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = if (item.isDone) "표시 지우기" else "했어요") { actions.setCount(care, date, if (item.isDone) 0 else item.done + 1) }
            .heightIn(min = 72.dp).padding(start = 16.dp).semantics { stateDescription = if (item.target > 1) "${item.target}번 중 ${item.done}번 했음" else if (item.isDone) "했음" else "아직" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(if (item.isDone) ink.match else ink.sheet).border(2.dp, if (item.done > 0) ink.match else ink.soft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (item.isDone) Icon(AppIcons.Check, null, Modifier.size(20.dp), tint = ink.onInk)
            else if (item.target > 1) Text("${item.done}/${item.target}", style = MaterialTheme.typography.labelSmall, fontSize = with(LocalDensity.current) { 12.dp.toSp() }, maxLines = 1)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(listOf(care.name, care.dose).filter { it.isNotBlank() }.joinToString(" "), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOf(care.scheduleText(), if (care.isScheduled) care.dayCount(date) else "").filter { it.isNotEmpty() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = ink.soft)
            if (left != null) {
                val soon = left.days <= LogBook.SOON
                Text(left.text(care.kind.unit, book.today), style = if (soon) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall, color = if (soon) ink.soon else ink.soft)
            }
        }
        IconButton({ go.care(care.id) }) { Icon(AppIcons.Edit, "${care.name} 고치기", tint = ink.soft) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Start(go: Navigator) = Card {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("무엇을 챙기고 있나요?", style = MaterialTheme.typography.titleLarge)
        Text("정해 두면 하루에 한 번 눌러 적고, 시간에 맞춰 알림도 받을 수 있어요.", style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.soft)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CareKind.entries.forEach { SecondaryButton(it.label, { go.care(kind = it) }, icon = it.icon) }
        }
    }
}

@Composable
private fun PhotoCard(book: LogBook, settings: Settings, go: Navigator) {
    val ink = LocalInk.current
    val next = book.nextPhotoDate(settings.photoEvery)
    val taken = book.data.photos.filter { it.date == book.today }.map { it.angle }.toSet()
    val last = book.lastPhotoDate
    val (title, detail) = when {
        last == null -> "첫 사진을 찍어 두세요" to "나중에 견줄 기준이 돼요. 갤러리에 있는 옛 사진을 가져와도 돼요"
        taken.isNotEmpty() -> "오늘 ${taken.size}장 찍었어요" to "다음은 ${Days.monthDay(next!!)}"
        next!! <= book.today -> "사진 찍을 때가 됐어요" to "지난 사진은 ${Days.monthDay(last)}, ${Days.between(last, book.today)}일 전이에요"
        else -> "다음 사진은 ${Days.monthDay(next)}" to "${Days.between(book.today, next)}일 남았어요"
    }
    // 지난번에 찍은 자리 가운데 오늘 아직 안 찍은 곳부터 연다.
    val angle = book.angles.firstOrNull { it != Angle.SIDE && it !in taken && (last == null || book.lastPhoto(it) != null) } ?: Angle.FRONT
    Card {
        Row(Modifier.fillMaxWidth().clickable { go.camera(angle) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = ink.soft)
            }
            Box(Modifier.size(48.dp).clip(CircleShape).background(ink.ink), contentAlignment = Alignment.Center) { Icon(AppIcons.Camera, "사진 찍기", tint = ink.onInk) }
        }
    }
}

fun Note.summary(): String = listOfNotNull(
    scalpList.takeIf { it.isNotEmpty() }?.let { "두피 " + it.joinToString("·") },
    hairList.takeIf { it.isNotEmpty() }?.let { "머리카락 " + it.joinToString("·") },
    when (shed) { Shed.LESS -> "적게 빠짐"; Shed.USUAL -> "평소만큼 빠짐"; Shed.MORE -> "많이 빠짐"; null -> null },
    stress?.let { "스트레스 $it/5" }, sleep?.let { "잠 ${sleepText(it)}" }, if (alcohol) "술" else null, if (exercise) "운동" else null, memo.takeIf { it.isNotBlank() },
).joinToString(", ")

fun sleepText(hours: Double): String = (if (hours % 1.0 == 0.0) hours.toInt().toString() else hours.toString()) + "시간"

@Composable
private fun NoteCard(note: Note?, date: String, go: Navigator) = Card {
    Row(Modifier.fillMaxWidth().clickable { go.note(date) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("두피와 머리카락 상태", style = MaterialTheme.typography.titleMedium)
            Text(note?.summary()?.ifEmpty { null } ?: "달라진 것이 있는 날만 적어도 돼요", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Icon(if (note == null) AppIcons.Plus else AppIcons.Edit, if (note == null) "상태 적기" else "상태 고치기", tint = LocalInk.current.soft)
    }
}

@Composable
fun Banner(title: String, detail: String) = Card {
    Column(Modifier.padding(16.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = LocalInk.current.soon)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
    }
}
