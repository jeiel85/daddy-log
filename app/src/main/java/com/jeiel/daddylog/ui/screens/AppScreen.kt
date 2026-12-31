package com.jeiel.daddylog.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jeiel.daddylog.AppLock
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.CareKind
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.ui.components.AppIcons
import com.jeiel.daddylog.ui.components.Confirm
import com.jeiel.daddylog.ui.components.LocalPhotos
import com.jeiel.daddylog.ui.theme.LocalInk
import com.jeiel.daddylog.viewmodel.LogViewModel
import kotlinx.coroutines.flow.collectLatest

private const val MAX_IMPORT = 20

@Composable
fun AppScreen(vm: LogViewModel) = CompositionLocalProvider(LocalPhotos provides vm.photos) {
    val loaded by vm.book.collectAsStateWithLifecycle()
    val book = loaded ?: return@CompositionLocalProvider
    val settings by vm.settings.collectAsStateWithLifecycle()
    val picked by vm.picked.collectAsStateWithLifecycle()
    val restore by vm.restoreRequest.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val go = remember(nav) { Navigator(nav) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    // '사진'과 '변화'는 같은 자리를 이어서 본다. 옛 옆 사진이 모두 사라지면 이마로 돌아간다.
    var chosen by rememberSaveable { mutableStateOf(Angle.FRONT) }
    val angle = chosen.takeIf { it in book.angles } ?: Angle.FRONT
    var beforeId by rememberSaveable { mutableLongStateOf(0) }
    var afterId by rememberSaveable { mutableLongStateOf(0) }

    LaunchedEffect(Unit) {
        // 앞 알림이 끝나기를 기다리지 않고 바로 새 것으로 바꾼다.
        vm.notices.collectLatest { notice ->
            var undone = false
            try {
                val result = snackbar.showSnackbar(notice.text, if (notice.undo == null) null else "되돌리기", duration = if (notice.undo == null) SnackbarDuration.Short else SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) { undone = true; notice.undo?.invoke() }
            } finally {
                if (!undone) notice.gone?.invoke()
            }
        }
    }
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { it?.let(vm::createBackup) }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::openBackup) }
    val exportReport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { it?.let(vm::exportReport) }
    val exportCompare = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
        val before = book.data.photos.firstOrNull { it.id == beforeId }
        val after = book.data.photos.firstOrNull { it.id == afterId }
        if (uri != null && before != null && after != null) vm.exportCompare(uri, before, after)
    }
    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_IMPORT)) { if (it.isNotEmpty()) vm.pickPhotos(it.take(MAX_IMPORT)) }
    fun launch(action: () -> Unit) { runCatching(action).onFailure { vm.notify("파일을 고르는 앱이 없어요") } }
    val pick = { launch { pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
    AskNotifications(book)
    LaunchedEffect(picked != null) { if (picked != null) go.import() }

    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tab = Tab.entries.firstOrNull { it.route == route }
    Scaffold(
        containerColor = LocalInk.current.paper,
        // 적는 화면에서는 맨 아래 '저장' 단추를 가리지 않게 그 위에 띄운다.
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = if (tab == null) 84.dp else 0.dp)) },
        bottomBar = { if (tab != null) Tabs(tab, go::tab) },
        floatingActionButton = { if (tab == Tab.PHOTOS && book.photos(angle).isNotEmpty()) ShootButton { go.camera(if (angle == Angle.SIDE) Angle.LEFT else angle) } },
    ) { padding ->
        NavHost(
            nav, Tab.TODAY.route, Modifier.padding(padding).fillMaxSize(),
            enterTransition = { if (targetState.destination.route in TAB_ROUTES) EnterTransition.None else fadeIn() },
            exitTransition = { if (targetState.destination.route in TAB_ROUTES) ExitTransition.None else fadeOut() },
        ) {
            composable(Tab.TODAY.route) { TodayScreen(book, settings, vm, go, settings.appLock && !AppLock.available(context)) }
            composable(Tab.PHOTOS.route) { PhotosScreen(book, angle, { chosen = it }, go, pick) }
            composable(Tab.CHANGE.route) {
                ChangeScreen(
                    book, angle, { chosen = it }, go,
                    { before, after -> beforeId = before.id; afterId = after.id; launch { exportCompare.launch("${after.angle.label} ${before.date} ${after.date}.jpg") } },
                    { launch { exportReport.launch("두피 기록 ${Days.today()}.pdf") } },
                )
            }
            composable(Tab.MORE.route) { MoreScreen(book, settings, vm, { launch { createBackup.launch("두피케어기록 ${Days.today()}.zip") } }, { launch { openBackup.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) } }) }
            composable("care?id={id}&kind={kind}", listOf(id("id"), navArgument("kind") { defaultValue = CareKind.PILL.name })) {
                CareEditScreen(book, vm, go, it.id("id"), CareKind.valueOf(it.arguments?.getString("kind") ?: CareKind.PILL.name))
            }
            composable("note/{date}") { NoteScreen(book, vm, go, it.arguments?.getString("date") ?: book.today) }
            composable("camera/{angle}") { CameraScreen(book, vm, go, Angle.valueOf(it.arguments?.getString("angle") ?: Angle.FRONT.name)) }
            composable("photo/{id}", listOf(id("id"))) { PhotoScreen(book, vm, go, it.id("id")) }
            composable("fit/{before}/{after}", listOf(id("before"), id("after"))) { FitScreen(book, vm, go, it.id("before"), it.id("after")) }
            composable("import") {
                BackHandler { vm.closeImport(); go.back() }
                picked?.let { list -> ImportScreen(book, list, angle.takeIf { it != Angle.SIDE } ?: Angle.LEFT, vm, go) }
            }
        }
    }

    restore?.let { r ->
        Confirm(
            "이 백업으로 되살릴까요?",
            "${r.name}\n사진 ${r.data.photos.size}장, 챙길 것 ${r.data.cares.size}개, 상태 ${r.data.notes.size}일\n\n" +
                if (book.data.isEmpty) "지금 기록은 비어 있어요." else "지금 있는 사진 ${book.data.photos.size}장과 기록은 사라지고 되돌릴 수 없어요. 남겨 두려면 먼저 백업 파일을 만들어 주세요.",
            "되살리기", vm::confirmRestore, vm::cancelRestore,
        )
    }
}

private val TAB_ROUTES = Tab.entries.map { it.route }
private fun id(name: String) = navArgument(name) { type = NavType.LongType; defaultValue = 0L }
private fun NavBackStackEntry.id(name: String) = arguments?.getLong(name) ?: 0L

@Composable
fun Tabs(selected: Tab, onSelect: (Tab) -> Unit) {
    val ink = LocalInk.current
    Column {
        HorizontalDivider(color = ink.line)
        NavigationBar(containerColor = ink.paper, tonalElevation = 0.dp) {
            Tab.entries.forEach { tab ->
                NavigationBarItem(
                    tab == selected, { onSelect(tab) },
                    icon = { Icon(when (tab) { Tab.TODAY -> AppIcons.Today; Tab.PHOTOS -> AppIcons.Photos; Tab.CHANGE -> AppIcons.Compare; Tab.MORE -> AppIcons.More }, null) },
                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ink.ink, selectedTextColor = ink.ink, indicatorColor = ink.fill, unselectedIconColor = ink.soft, unselectedTextColor = ink.soft,
                    ),
                )
            }
        }
    }
}

/** 이 단추는 [text]를 화면 읽기에 넘기지 않아 아이콘에 이름을 붙인다. */
@Composable
fun ShootButton(onClick: () -> Unit) = ExtendedFloatingActionButton(
    text = { Text("사진 찍기", style = MaterialTheme.typography.labelLarge) }, icon = { Icon(AppIcons.Camera, "사진 찍기") },
    onClick = onClick, shape = RoundedCornerShape(12.dp), containerColor = LocalInk.current.ink, contentColor = LocalInk.current.onInk,
)

/** 알릴 것이 처음 생겼을 때 한 번만 묻는다. 켜자마자 묻지 않는다. */
@Composable
private fun AskNotifications(book: LogBook) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var asked by rememberSaveable { mutableStateOf(false) }
    val needed = book.active.any { it.times.isNotEmpty() }
    LaunchedEffect(needed) {
        // 이미 허용했거나 두 번 거절한 기기에서는 시스템이 창을 띄우지 않고 바로 답한다.
        if (needed && !asked) { asked = true; ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
}
