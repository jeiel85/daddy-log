package com.jeiel.daddylog.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.PhotoImages
import com.jeiel.daddylog.domain.DateInput
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.ui.components.AppIcons
import com.jeiel.daddylog.ui.components.Centered
import com.jeiel.daddylog.ui.components.Choice
import com.jeiel.daddylog.ui.components.Confirm
import com.jeiel.daddylog.ui.components.DateField
import com.jeiel.daddylog.ui.components.Empty
import com.jeiel.daddylog.ui.components.LARGE
import com.jeiel.daddylog.ui.components.LineField
import com.jeiel.daddylog.ui.components.PHOTO_HEIGHT
import com.jeiel.daddylog.ui.components.PrimaryButton
import com.jeiel.daddylog.ui.components.SecondaryButton
import com.jeiel.daddylog.ui.components.Thumb
import com.jeiel.daddylog.ui.components.TopBar
import com.jeiel.daddylog.ui.theme.LocalInk
import com.jeiel.daddylog.viewmodel.LogActions
import com.jeiel.daddylog.viewmodel.Picked
import androidx.compose.foundation.Image
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AngleChoices(angles: List<Angle>, selected: Angle, modifier: Modifier = Modifier, onSelect: (Angle) -> Unit) =
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        angles.forEach { Choice(it.label, it == selected, { onSelect(it) }) }
    }

@Composable
fun PhotosScreen(book: LogBook, angle: Angle, onAngle: (Angle) -> Unit, go: Navigator, pick: () -> Unit) {
    val photos = book.photos(angle).reversed()
    Column(Modifier.fillMaxSize()) {
        TopBar("사진") { IconButton(pick) { Icon(AppIcons.Import, "갤러리에서 가져오기") } }
        Centered { AngleChoices(book.angles, angle, Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp), onAngle) }
        if (photos.isEmpty()) Centered(Modifier.weight(1f)) {
            Empty("${angle.label} 사진이 없어요", angle.guide, Modifier.verticalScroll(rememberScrollState())) {
                PrimaryButton("사진 찍기", { go.camera(angle) }, Modifier.padding(top = 16.dp))
                SecondaryButton("갤러리에서 가져오기", pick)
            }
        } else Centered(Modifier.weight(1f)) {
            LazyVerticalGrid(GridCells.Adaptive(112.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 96.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items(photos, key = { it.id }) { photo ->
                    Column(Modifier.clickable { go.photo(photo.id) }) {
                        Thumb(photo.file, null, Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(4.dp)))
                        Text(Days.dotted(photo.date), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium)
                        val days = Days.between(photo.date, book.today)
                        Text(if (days == 0) "오늘" else if (days < 0) "" else Days.span(photo.date, book.today) + " 전", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
                    }
                }
            }
        }
    }
}

@Composable
fun PhotoScreen(book: LogBook, actions: LogActions, go: Navigator, id: Long) {
    val photo = book.data.photos.firstOrNull { it.id == id } ?: return
    var date by rememberSaveable { mutableStateOf(Days.dotted(photo.date)) }
    var memo by rememberSaveable { mutableStateOf(photo.memo) }
    var angle by rememberSaveable { mutableStateOf(photo.angle) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val parsed = DateInput.parseLoose(date, book.today)?.takeIf { it <= book.today }
    val changed = parsed != null && photo.copy(date = parsed, memo = memo.trim(), angle = angle) != photo
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(Days.dotted(photo.date), go::back) { IconButton({ deleting = true }) { Icon(AppIcons.Trash, "사진 지우기") } }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                Thumb(photo.file, "${photo.angle.label} 사진, ${Days.dotted(photo.date)}", Modifier.align(Alignment.CenterHorizontally).heightIn(max = PHOTO_HEIGHT).aspectRatio(0.75f), LARGE, ContentScale.Fit)
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AngleChoices(book.angles, angle) { angle = it }
                    DateField(date, { date = it }, book.today, label = "찍은 날")
                    LineField(memo, { memo = it.take(300) }, "메모", singleLine = false)
                }
            }
        }
        if (changed) Centered { PrimaryButton("저장", { actions.updatePhoto(photo.copy(date = parsed!!, memo = memo.trim(), angle = angle)); go.back() }, Modifier.fillMaxWidth().padding(16.dp)) }
    }
    if (deleting) Confirm("이 사진을 지울까요?", "${Days.dotted(photo.date)}에 찍은 ${photo.angle.label} 사진이에요.", "지우기", { actions.deletePhoto(photo); go.back() }, { deleting = false })
}

/** 고른 사진의 날짜를 확인하고 자리를 정한다. 사진에 적힌 날이 있으면 채워 둔다. */
@Composable
fun ImportScreen(book: LogBook, picked: List<Picked>, first: Angle, actions: LogActions, go: Navigator) {
    var angle by rememberSaveable { mutableStateOf(first) }
    var dates by rememberSaveable { mutableStateOf(picked.map { if (it.date.isEmpty()) "" else Days.dotted(it.date) }) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var saving by rememberSaveable { mutableStateOf(false) }
    val parsed = dates.map { DateInput.parseLoose(it, book.today)?.takeIf { d -> d <= book.today } }
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar("사진 ${picked.size}장 가져오기", { actions.closeImport(); go.back() }, close = true)
        Centered(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    Text("어느 자리 사진인가요? 여러 자리면 나누어 가져와 주세요.", Modifier.padding(bottom = 10.dp), style = MaterialTheme.typography.bodyMedium)
                    AngleChoices(Angle.entries - Angle.SIDE, angle) { angle = it }
                }
                itemsIndexed(picked) { i, item ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val image by produceState<ImageBitmap?>(null, item.file) { value = withContext(Dispatchers.IO) { PhotoImages.load(item.file, 360)?.asImageBitmap() } }
                        image?.let { Image(it, null, Modifier.width(84.dp).aspectRatio(0.75f).clip(RoundedCornerShape(4.dp)), contentScale = ContentScale.Crop) }
                        DateField(dates[i], { typed -> dates = dates.toMutableList().also { it[i] = typed } }, book.today, Modifier.weight(1f), "찍은 날", showError = tried)
                    }
                }
            }
        }
        val wrong = parsed.count { it == null }
        Centered {
            Column(Modifier.padding(16.dp)) {
                if (tried && wrong > 0) Text("${wrong}장의 찍은 날을 적어 주세요. 오늘보다 뒤일 수는 없어요", Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodySmall, color = LocalInk.current.over)
                PrimaryButton("가져오기", {
                    tried = true
                    if (wrong == 0) { saving = true; actions.importPhotos(angle, parsed.map { it!! }, go::back) { saving = false } }
                }, Modifier.fillMaxWidth(), enabled = !saving)
            }
        }
    }
}
