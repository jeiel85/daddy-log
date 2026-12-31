package com.jeiel.daddylog.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings as SystemSettings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.jeiel.daddylog.AppLock
import com.jeiel.daddylog.BuildConfig
import com.jeiel.daddylog.data.Settings
import com.jeiel.daddylog.data.ThemeMode
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.ui.components.AppIcons
import com.jeiel.daddylog.ui.components.Card
import com.jeiel.daddylog.ui.components.Centered
import com.jeiel.daddylog.ui.components.Choice
import com.jeiel.daddylog.ui.components.Choices
import com.jeiel.daddylog.ui.components.Confirm
import com.jeiel.daddylog.ui.components.Line
import com.jeiel.daddylog.ui.components.SectionTitle
import com.jeiel.daddylog.ui.components.TopBar
import com.jeiel.daddylog.ui.theme.LocalInk
import com.jeiel.daddylog.viewmodel.LogActions

private val EVERY = listOf(14 to "2주", 30 to "30일", 60 to "60일", 90 to "90일")

@Composable
fun MoreScreen(book: LogBook, settings: Settings, actions: LogActions, createBackup: () -> Unit, openBackup: () -> Unit) {
    val context = LocalContext.current
    var clearing by rememberSaveable { mutableStateOf(false) }
    val notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
    Column(Modifier.fillMaxSize()) {
        TopBar("더보기")
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
                SectionTitle("잠금", Modifier.padding(top = 0.dp))
                Group {
                    Toggle("앱 잠그기", "휴대폰의 지문이나 PIN으로 열어요. 켜면 화면 갈무리도 막아요", settings.appLock, Modifier.padding(horizontal = 16.dp)) { on ->
                        if (on && !AppLock.available(context)) actions.notify("먼저 휴대폰의 화면 잠금을 켜 주세요") else actions.updateSettings { it.copy(appLock = on) }
                    }
                }

                SectionTitle("알림")
                Group {
                    if (!notificationsOn) Item("휴대폰 설정에서 알림이 꺼져 있어요", "눌러서 켜기") {
                        val intent = Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        runCatching { context.startActivity(intent) }.onFailure { actions.notify("설정을 열지 못했어요") }
                    }
                    Toggle("약 이름 숨기기", "알림에 이름 대신 '챙길 시간이에요'라고만 보여요", settings.discreet, Modifier.padding(horizontal = 16.dp)) { on -> actions.updateSettings { it.copy(discreet = on) } }
                    Line()
                    Toggle("사진 찍을 날 알리기", "그날 오전 10시쯤 알려요", settings.photoRemind, Modifier.padding(horizontal = 16.dp)) { on -> actions.updateSettings { it.copy(photoRemind = on) } }
                    Line()
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("사진 찍는 간격", style = MaterialTheme.typography.bodyLarge)
                        Choices(EVERY.map { it.second }, EVERY.firstOrNull { it.first == settings.photoEvery }?.second.orEmpty(), { label -> actions.updateSettings { it.copy(photoEvery = EVERY.first { e -> e.second == label }.first) } })
                    }
                }

                SectionTitle("백업")
                Group {
                    Item("백업 파일 만들기", backupStatus(book, settings), onClick = createBackup)
                    Item("백업 파일로 되살리기", "새 휴대폰으로 옮길 때도 써요", onClick = openBackup)
                }

                SectionTitle("화면")
                Group {
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("밝기", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        listOf(ThemeMode.SYSTEM to "자동", ThemeMode.LIGHT to "밝게", ThemeMode.DARK to "어둡게").forEach { (mode, label) -> Choice(label, settings.theme == mode, { actions.updateSettings { it.copy(theme = mode) } }) }
                    }
                }

                SectionTitle("정보")
                Group {
                    Item("기록과 사진 모두 지우기", "사진 ${book.data.photos.size}장, 챙길 것 ${book.data.cares.size}개") { clearing = true }
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("버전 ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "이 앱은 기록을 돕는 도구이고 의료기기가 아니에요. 진단이나 치료를 대신하지 않으니, 약을 시작하거나 끊거나 양을 바꾸는 일은 의사·약사와 상의해 주세요.\n\n" +
                                "사진과 기록은 이 휴대폰에만 저장되고, 이 앱은 인터넷을 쓰지 않아요. 사진은 갤러리에도 나타나지 않아요. 앱을 지우면 함께 사라지니 백업 파일을 따로 두세요. 백업·PDF·그림 파일에는 암호가 걸려 있지 않아요.\n\n글꼴: Pretendard (SIL Open Font License 1.1)",
                            style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft,
                        )
                    }
                }
            }
        }
    }
    if (clearing) Confirm(
        "모두 지울까요?", "사진 ${book.data.photos.size}장과 그동안의 기록이 이 휴대폰에서 사라지고, 되돌릴 수 없어요. 따로 저장한 백업 파일은 그대로 남아요.", "모두 지우기", actions::clearAll, { clearing = false },
    )
}

private fun backupStatus(book: LogBook, settings: Settings): String {
    if (settings.lastBackupAt == 0L) return "사진까지 파일 하나에 담아요. 아직 만든 적이 없어요"
    val days = Days.between(Days.ofMillis(settings.lastBackupAt), book.today)
    return "마지막 백업 " + (if (days <= 0) "오늘" else "${days}일 전") + if (settings.needsBackup) ". 그 뒤로 바뀐 것이 있어요" else ""
}

@Composable
private fun Group(content: @Composable () -> Unit) = Card(Modifier.padding(horizontal = 16.dp)) { content() }

@Composable
private fun Item(title: String, detail: String, onClick: () -> Unit) {
    val ink = LocalInk.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = ink.soft)
        }
        Icon(AppIcons.Forward, null, tint = ink.soft)
    }
    Line()
}
