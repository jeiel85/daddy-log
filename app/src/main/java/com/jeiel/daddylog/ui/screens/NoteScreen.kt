package com.jeiel.daddylog.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jeiel.daddylog.data.Note
import com.jeiel.daddylog.data.Shed
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.ui.components.AppIcons
import com.jeiel.daddylog.ui.components.Centered
import com.jeiel.daddylog.ui.components.Choice
import com.jeiel.daddylog.ui.components.LineField
import com.jeiel.daddylog.ui.components.PrimaryButton
import com.jeiel.daddylog.ui.components.TopBar
import com.jeiel.daddylog.viewmodel.LogActions

private val SCALP = listOf("보통", "건조함", "기름짐", "가려움", "비듬", "따가움", "붉어짐")
private val HAIR = listOf("보통", "얇아짐", "힘 없음", "끊어짐")

@Composable
fun NoteScreen(book: LogBook, actions: LogActions, go: Navigator, date: String) {
    val old = book.note(date) ?: Note(date)
    var scalp by rememberSaveable { mutableStateOf(old.scalp) }
    var hair by rememberSaveable { mutableStateOf(old.hair) }
    var shed by rememberSaveable { mutableStateOf(old.shed) }
    var stress by rememberSaveable { mutableStateOf(old.stress) }
    var sleep by rememberSaveable { mutableStateOf(old.sleep) }
    var alcohol by rememberSaveable { mutableStateOf(old.alcohol) }
    var exercise by rememberSaveable { mutableStateOf(old.exercise) }
    var memo by rememberSaveable { mutableStateOf(old.memo) }
    var saving by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(Days.monthDay(date) + " 상태", go::back, close = true)
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Heading("빠진 머리카락")
                Wrap { Shed.entries.forEach { s -> Choice(s.label, shed == s, { shed = if (shed == s) null else s }, multiple = true) } }
                Heading("두피")
                Tags(SCALP, scalp) { scalp = it }
                Heading("머리카락")
                Tags(HAIR, hair) { hair = it }
                Heading("스트레스")
                Wrap { (1..5).forEach { n -> Choice(when (n) { 1 -> "1 없음"; 5 -> "5 심함"; else -> "$n" }, stress == n, { stress = if (stress == n) null else n }, multiple = true) } }
                Heading("잠")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ sleep = ((sleep ?: 7.5) - 0.5).coerceAtLeast(0.0) }) { Icon(AppIcons.Minus, "30분 줄이기") }
                    Text(sleep?.let(::sleepText) ?: "적지 않음", Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    IconButton({ sleep = ((sleep ?: 6.5) + 0.5).coerceAtMost(24.0) }) { Icon(AppIcons.Plus, "30분 늘리기") }
                    if (sleep != null) IconButton({ sleep = null }) { Icon(AppIcons.Close, "잠 지우기") }
                }
                Heading("그 밖에")
                Wrap {
                    Choice("술 마심", alcohol, { alcohol = !alcohol }, multiple = true)
                    Choice("운동함", exercise, { exercise = !exercise }, multiple = true)
                }
                LineField(memo, { memo = it.take(1000) }, "메모", singleLine = false)
            }
        }
        Centered {
            PrimaryButton("저장", {
                saving = true
                actions.saveNote(Note(date, scalp, hair, shed, stress, sleep, alcohol, exercise, memo.trim()), go::back) { saving = false }
            }, Modifier.fillMaxWidth().padding(16.dp), enabled = !saving)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Wrap(content: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }

/** '보통'은 다른 것과 함께 고를 수 없다. 목록에 없는 옛 말도 함께 보인다. */
@Composable
private fun Tags(options: List<String>, value: String, onChange: (String) -> Unit) {
    val chosen = value.split(',').filter { it.isNotBlank() }
    Wrap {
        (options + chosen.filter { it !in options }).forEach { tag ->
            Choice(tag, tag in chosen, {
                onChange((if (tag in chosen) chosen - tag else if (tag == "보통") listOf(tag) else chosen - "보통" + tag).joinToString(","))
            }, multiple = true)
        }
    }
}
