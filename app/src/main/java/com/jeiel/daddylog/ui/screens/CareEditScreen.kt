package com.jeiel.daddylog.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.jeiel.daddylog.data.Care
import com.jeiel.daddylog.data.CareKind
import com.jeiel.daddylog.domain.DateInput
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.domain.Times
import com.jeiel.daddylog.ui.components.AppIcons
import com.jeiel.daddylog.ui.components.Centered
import com.jeiel.daddylog.ui.components.Choice
import com.jeiel.daddylog.ui.components.Choices
import com.jeiel.daddylog.ui.components.Confirm
import com.jeiel.daddylog.ui.components.DateField
import com.jeiel.daddylog.ui.components.LineField
import com.jeiel.daddylog.ui.components.NumberField
import com.jeiel.daddylog.ui.components.PrimaryButton
import com.jeiel.daddylog.ui.components.SecondaryButton
import com.jeiel.daddylog.ui.components.TopBar
import com.jeiel.daddylog.ui.theme.LocalInk
import com.jeiel.daddylog.viewmodel.LogActions

private enum class Repeat(val label: String) { DAILY("매일"), WEEKDAYS("요일마다"), INTERVAL("며칠마다"), FREE("할 때마다") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CareEditScreen(book: LogBook, actions: LogActions, go: Navigator, id: Long, firstKind: CareKind) {
    val old = book.care(id)
    // 지운 뒤 뒤로 가는 사이에는 그릴 것이 없다.
    if (id != 0L && old == null) return
    var kind by rememberSaveable { mutableStateOf(old?.kind ?: firstKind) }
    var name by rememberSaveable { mutableStateOf(old?.name ?: if (kind == CareKind.PILL || kind == CareKind.TOPICAL || kind == CareKind.OTHER) "" else kind.label) }
    var dose by rememberSaveable { mutableStateOf(old?.dose.orEmpty()) }
    var start by rememberSaveable { mutableStateOf(if (old == null) Days.dotted(book.today) else old.startDate.takeIf { it.isNotEmpty() }?.let(Days::dotted).orEmpty()) }
    var repeat by rememberSaveable {
        mutableStateOf(when { old == null -> if (kind == CareKind.CLINIC) Repeat.FREE else Repeat.DAILY; old.weekdays != 0 -> Repeat.WEEKDAYS; old.everyDays == 0 -> Repeat.FREE; old.everyDays == 1 -> Repeat.DAILY; else -> Repeat.INTERVAL })
    }
    var weekdays by rememberSaveable { mutableIntStateOf(old?.weekdays ?: 0) }
    var every by rememberSaveable { mutableStateOf(old?.everyDays?.takeIf { it > 1 }?.toString() ?: "3") }
    var perDay by rememberSaveable { mutableIntStateOf(old?.perDay ?: 1) }
    var remind by rememberSaveable { mutableStateOf(old?.times?.isNotEmpty() ?: false) }
    var times by rememberSaveable { mutableStateOf(old?.times?.ifEmpty { null } ?: Times.starters(perDay).joinToString(",")) }
    var counting by rememberSaveable { mutableStateOf(old?.stock != null) }
    val leftNow = old?.let { book.left(it)?.count?.toString() }.orEmpty()
    var stock by rememberSaveable { mutableStateOf(leftNow) }
    var perTime by rememberSaveable { mutableStateOf((old?.perTime ?: 1).toString()) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var saving by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableIntStateOf(-1) }

    val startDate = DateInput.parseLoose(start, book.today)
    val interval = every.toIntOrNull()?.takeIf { it in 2..366 }
    val scheduled = repeat != Repeat.FREE
    val valid = name.isNotBlank() && (startDate != null || (start.isBlank() && repeat != Repeat.INTERVAL)) &&
        (repeat != Repeat.WEEKDAYS || weekdays != 0) && (repeat != Repeat.INTERVAL || interval != null) && (!counting || (stock.isNotEmpty() && (perTime.toIntOrNull() ?: 0) in 1..99))

    fun save() {
        tried = true
        if (!valid || saving) return
        saving = true
        // 남은 양을 고치지 않았으면 센 날도 그대로 둔다. 오늘 이미 쓴 만큼은 다시 빠지지 않게 더해 둔다.
        val unchanged = old?.stock != null && stock == leftNow && perTime.toInt() == old.perTime
        val usedToday = old?.let { book.done(it, book.today) } ?: 0
        actions.saveCare(
            Care(
                id, name.trim(), kind, dose.trim(), startDate.orEmpty(), old?.endDate.orEmpty(),
                when (repeat) { Repeat.DAILY -> 1; Repeat.INTERVAL -> interval!!; else -> 0 }, if (repeat == Repeat.WEEKDAYS) weekdays else 0, if (scheduled) perDay else 1,
                if (scheduled && remind) times else "",
                if (!counting) null else if (unchanged) old!!.stock else stock.toInt() + usedToday * perTime.toInt(),
                if (!counting) "" else if (unchanged) old!!.stockDate else book.today,
                perTime.toIntOrNull()?.coerceIn(1, 99) ?: 1,
            ),
            go::back,
        ) { saving = false }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(if (id == 0L) "챙길 것 추가" else "챙길 것 고치기", go::back, close = true) {
            if (old != null) IconButton({ deleting = true }) { Icon(AppIcons.Trash, "지우기") }
        }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Choices(CareKind.entries.map { it.label }, kind.label, { label ->
                    val next = CareKind.entries.first { it.label == label }
                    if (name.isBlank() || name == kind.label) name = if (next in listOf(CareKind.PILL, CareKind.TOPICAL, CareKind.OTHER)) "" else next.label
                    kind = next
                })
                LineField(name, { name = it.take(40) }, "이름", placeholder = when (kind) { CareKind.PILL -> "예: 피나스테리드"; CareKind.TOPICAL -> "예: 미녹시딜"; else -> "" }, error = if (tried && name.isBlank()) "이름을 적어 주세요" else "")
                LineField(dose, { dose = it.take(30) }, "용량 (적지 않아도 돼요)", placeholder = "예: 1mg, 5% 1mL")
                DateField(start, { start = it }, book.today, label = "시작한 날", optional = repeat != Repeat.INTERVAL, showError = tried)

                Heading("얼마나 자주 하나요")
                Choices(Repeat.entries.map { it.label }, repeat.label, { label -> repeat = Repeat.entries.first { it.label == label } })
                if (repeat == Repeat.WEEKDAYS) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        "일월화수목금토".forEachIndexed { i, c -> Choice(c.toString(), weekdays and (1 shl i) != 0, { weekdays = weekdays xor (1 shl i) }, Modifier.semantics { contentDescription = "${c}요일" }, multiple = true) }
                    }
                    if (tried && weekdays == 0) Text("요일을 골라 주세요", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.over)
                }
                if (repeat == Repeat.INTERVAL) NumberField(every, { every = it }, "간격", "일마다", max = 3, error = if (tried && interval == null) "2일부터 366일까지 적을 수 있어요" else "")
                if (scheduled) {
                    Heading("하는 날에 몇 번")
                    Choices(listOf("1번", "2번", "3번"), "${perDay}번", { label ->
                        perDay = label.first().digitToInt()
                        if (times.split(',').size != perDay) times = Times.starters(perDay).joinToString(",")
                    })
                    Toggle("시간에 맞춰 알리기", "알림에서 바로 '했어요'를 누를 수 있어요", remind) { remind = it }
                    if (remind) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        times.split(',').forEachIndexed { i, time -> SecondaryButton(Days.clock(time), { picking = i }) }
                    }
                }
                if (kind.unit.isNotEmpty()) {
                    Toggle("남은 양 세기", "다 떨어지기 일주일 전부터 알려 드려요", counting) { counting = it }
                    if (counting) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumberField(stock, { stock = it }, "지금 남은 양", kind.unit, Modifier.weight(1f), max = 5, error = if (tried && stock.isEmpty()) "남은 양을 적어 주세요" else "")
                        NumberField(perTime, { perTime = it }, "한 번에", kind.unit, Modifier.weight(1f), max = 2, error = if (tried && perTime.isEmpty()) "적어 주세요" else "")
                    }
                }
                if (old != null) {
                    if (old.isActive) SecondaryButton("이제 그만두기", { actions.stopCare(old); go.back() }, Modifier.fillMaxWidth())
                    else SecondaryButton("다시 시작하기", { actions.saveCare(old.copy(endDate = ""), go::back) {} }, Modifier.fillMaxWidth())
                }
            }
        }
        Centered { PrimaryButton("저장", ::save, Modifier.fillMaxWidth().padding(16.dp), enabled = !saving) }
    }
    if (deleting && old != null) Confirm(
        "${old.name}을(를) 지울까요?", "그동안 표시한 기록도 함께 사라져요. 하던 것을 멈춘 것이라면 '이제 그만두기'가 기록을 남겨요.", "지우기", { actions.deleteCare(old); go.back() }, { deleting = false },
    )
    if (picking >= 0) TimeDialog(times.split(',')[picking], { time ->
        times = times.split(',').toMutableList().also { it[picking] = time }.sorted().joinToString(",")
        picking = -1
    }) { picking = -1 }
}

@Composable
fun Heading(text: String) = Text(text, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)

@Composable
fun Toggle(title: String, detail: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) = Row(
    modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 56.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(end = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
    }
    Switch(on, null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(time: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val (h, m) = time.split(":").map { it.toInt() }
    val state = rememberTimePickerState(h, m, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("알릴 시각", style = MaterialTheme.typography.titleLarge) },
        text = { TimeInput(state) },
        confirmButton = { TextButton({ onPick(Times.format(state.hour, state.minute)) }) { Text("고르기") } },
        dismissButton = { TextButton(onDismiss) { Text("취소") } },
    )
}
