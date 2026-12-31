package com.jeiel.daddylog.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings as SystemSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeiel.daddylog.LogApp
import com.jeiel.daddylog.camera.Camera
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.Gravity
import com.jeiel.daddylog.data.Photo
import com.jeiel.daddylog.data.PhotoImages
import com.jeiel.daddylog.domain.AutoShutter
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.domain.Light
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.domain.Tilt
import com.jeiel.daddylog.ui.components.AppIcons
import com.jeiel.daddylog.ui.components.LARGE
import com.jeiel.daddylog.ui.components.PrimaryButton
import com.jeiel.daddylog.ui.components.SecondaryButton
import com.jeiel.daddylog.ui.components.rememberPhoto
import com.jeiel.daddylog.ui.theme.LogTheme
import com.jeiel.daddylog.ui.theme.LocalInk
import com.jeiel.daddylog.viewmodel.LogActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

enum class Shutter(val label: String) { NOW("바로"), TIMER("5초 뒤"), MATCH("각도가 맞으면") }

/** 카메라 화면이 보일 것. 카메라 없이도 그릴 수 있게 모아 둔다. */
data class CameraUi(
    val angle: Angle,
    val angles: List<Angle>,
    val taken: Set<Angle> = emptySet(),
    /** 겹쳐 볼 지난 사진의 날짜. */
    val lastDate: String = "",
    val shutter: Shutter = Shutter.NOW,
    val canMatch: Boolean = false,
    /** 지난번 기울기와의 어긋남(가로, 세로)과 각도. 견줄 것이 없으면 null. */
    val offset: Pair<Float, Float>? = null,
    val degrees: Float = 0f,
    val lightAdvice: String = "",
    /** 찍기를 기다리는 동안의 큰 글. 비어 있으면 기다리지 않는다. */
    val waiting: String = "",
    val busy: Boolean = false,
    val ghost: Float = 0.4f,
)

private fun hasCamera(context: Context) = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

@Composable
fun CameraScreen(book: LogBook, actions: LogActions, go: Navigator, first: Angle) = LogTheme(true) {
    CompositionLocalProvider(LocalContentColor provides LocalInk.current.ink) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val context = LocalContext.current
            var allowed by remember { mutableStateOf(hasCamera(context)) }
            var refused by rememberSaveable { mutableStateOf(false) }
            val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it; refused = !it }
            LaunchedEffect(Unit) { if (!allowed) ask.launch(Manifest.permission.CAMERA) }
            // 설정에서 허용하고 돌아오면 바로 이어 간다.
            LifecycleResumeEffect(Unit) { allowed = hasCamera(context); onPauseOrDispose { } }
            if (allowed) LiveCamera(book, actions, go, first)
            else if (refused) Column(Modifier.align(Alignment.Center).padding(32.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("카메라를 쓸 수 없어요", style = MaterialTheme.typography.titleLarge)
                Text("휴대폰 설정에서 카메라를 허용하거나, 갤러리에 있는 사진을 가져와 주세요.", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                PrimaryButton("설정 열기", {
                    runCatching { context.startActivity(Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
                        .onFailure { actions.notify("설정을 열지 못했어요") }
                })
                SecondaryButton("돌아가기", go::back)
            }
        }
    }
}

@Composable
private fun LiveCamera(book: LogBook, actions: LogActions, go: Navigator, first: Angle) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    val files = remember { (context.applicationContext as LogApp).files }
    val camera = remember { Camera(context.applicationContext) }
    val preview = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false; camera.close() }
    }

    var angle by rememberSaveable { mutableStateOf(first) }
    // 견줄 사진은 찍는 동안 바뀌지 않게, 오늘 것이 아닌 마지막 사진으로 한다.
    val last = book.photos(angle).lastOrNull { it.date != book.today } ?: book.lastPhoto(angle)
    // 지난번에 쓴 렌즈를 그대로 쓴다. 처음이면 화면을 볼 수 있는 자리는 앞, 머리 위는 뒤.
    var front by rememberSaveable(angle) { mutableStateOf(last?.front?.takeIf { last.gravity != null } ?: !angle.overhead) }
    val target = last?.gravity
    var shutter by rememberSaveable(angle) { mutableStateOf(if (target != null && angle.overhead) Shutter.MATCH else if (angle.overhead) Shutter.TIMER else Shutter.NOW) }
    var ghost by rememberSaveable { mutableFloatStateOf(0.4f) }
    var waiting by remember { mutableStateOf("") }
    var armed by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var shot by rememberSaveable { mutableStateOf<String?>(null) }
    var shotInfo by rememberSaveable(stateSaver = ShotSaver) { mutableStateOf(Photo(date = book.today, angle = first, file = "")) }

    LaunchedEffect(front) { camera.start(owner, preview, front) }
    val state by camera.state.collectAsStateWithLifecycle()
    val isFront by camera.isFront.collectAsStateWithLifecycle()
    val gravity by camera.gravity.collectAsStateWithLifecycle()
    val light by camera.light.collectAsStateWithLifecycle()

    fun shoot() {
        if (busy) return
        busy = true
        waiting = ""
        val file = files.captureFile()
        val info = Photo(date = book.today, angle = angle, file = "", gravity = camera.gravity.value, light = camera.light.value, front = isFront)
        camera.shoot(file) { ok ->
            if (!ok) { busy = false; actions.notify("찍지 못했어요. 다시 눌러 주세요"); return@shoot }
            buzz(context, 250)
            actions.prepareShot(file) { ready -> busy = false; if (ready) { shotInfo = info; shot = file.path } }
        }
    }

    // 화면을 볼 수 없는 자리에서도 알 수 있게 진동으로 알린다.
    LaunchedEffect(armed) {
        if (armed == 0) return@LaunchedEffect
        if (shutter == Shutter.TIMER || target == null) {
            for (left in 5 downTo 1) { waiting = "$left"; buzz(context, 40); delay(1_000) }
            shoot()
        } else {
            val auto = AutoShutter(SystemClock.elapsedRealtime(), target)
            var held = false
            while (true) {
                val now = camera.gravity.value
                val step = if (now == null) AutoShutter.Step.WAIT else auto.feed(now, SystemClock.elapsedRealtime())
                waiting = when (step) { AutoShutter.Step.WAIT -> "자리를 잡아 주세요"; AutoShutter.Step.HOLD -> "그대로 멈춰 주세요"; else -> "지난번 각도를 찾는 중" }
                if (step == AutoShutter.Step.HOLD && !held) buzz(context, 60)
                held = step == AutoShutter.Step.HOLD
                if (step == AutoShutter.Step.SHOOT) { shoot(); break }
                if (step == AutoShutter.Step.GIVE_UP) { waiting = ""; buzz(context, 60); delay(120); buzz(context, 60); actions.notify("지난번 각도를 찾지 못했어요. '5초 뒤'로 찍어도 돼요"); break }
                delay(50)
            }
        }
        armed = 0
    }

    val path = shot
    if (path != null) {
        fun drop() { File(path).delete(); shot = null }
        BackHandler { drop() }
        ReviewScreen(book, shotInfo, path, last?.takeIf { it.angle == shotInfo.angle }, busy, onRetake = ::drop) { next ->
            busy = true
            actions.savePhoto(File(path), shotInfo, {
                busy = false
                shot = null
                if (next == null) go.back() else angle = next
            }) { busy = false }
        }
        return
    }
    BackHandler(armed != 0) { armed = 0; waiting = "" }
    if (state == Camera.State.FAILED) {
        Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Text("카메라를 켜지 못했어요", style = MaterialTheme.typography.titleLarge)
            Text("다른 앱이 카메라를 쓰고 있을 수 있어요.", style = MaterialTheme.typography.bodyMedium)
            PrimaryButton("다시 켜기", { camera.start(owner, preview, front) })
            SecondaryButton("돌아가기", go::back)
        }
        return
    }
    val sameLens = last?.front == isFront
    CameraView(
        CameraUi(
            angle, Angle.entries - Angle.SIDE, book.data.photos.filter { it.date == book.today }.map { it.angle }.toSet(), last?.date.orEmpty(), shutter, target != null,
            if (target != null) gravity?.let { Tilt.offset(it, target) } else null, if (target != null) gravity?.let { Tilt.degrees(it, target) } ?: 0f else 0f,
            Light.advice(light, last?.light.takeIf { sameLens }), waiting, busy || state != Camera.State.READY, ghost,
        ),
        // 앞 렌즈의 미리 보기는 거울처럼 뒤집혀 보이므로 겹쳐 볼 사진도 뒤집는다.
        last?.let { rememberPhoto(it.file, LARGE)?.image }, isFront,
        onClose = go::back, onAngle = { armed = 0; waiting = ""; angle = it }, onShutter = { shutter = it }, onGhost = { ghost = it }, onFlip = { front = !isFront },
        onShoot = { if (waiting.isNotEmpty()) { armed = 0; waiting = "" } else if (shutter == Shutter.NOW) shoot() else armed++ },
    ) { AndroidView({ preview }, Modifier.fillMaxSize()) }
}

private fun buzz(context: Context, millis: Long) {
    val vibrator = context.getSystemService(Vibrator::class.java) ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) vibrator.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE))
    else @Suppress("DEPRECATION") vibrator.vibrate(millis)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CameraView(
    ui: CameraUi, last: ImageBitmap?, mirror: Boolean, onClose: () -> Unit, onAngle: (Angle) -> Unit, onShutter: (Shutter) -> Unit, onGhost: (Float) -> Unit, onFlip: () -> Unit, onShoot: () -> Unit,
    preview: @Composable BoxScope.() -> Unit,
) = Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
    val ink = LocalInk.current
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClose) { Icon(AppIcons.Close, "닫기") }
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ui.angles.forEach { angle ->
                val on = angle == ui.angle
                Row(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) ink.ink else Color.Transparent).clickable { onAngle(angle) }.heightIn(min = 40.dp).padding(horizontal = 12.dp)
                        .semantics(mergeDescendants = true) { stateDescription = listOfNotNull(if (on) "고름" else null, if (angle in ui.taken) "오늘 찍음" else null).joinToString(", ") },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(angle.label, style = MaterialTheme.typography.titleSmall, color = if (on) ink.onInk else ink.ink)
                    if (angle in ui.taken) Icon(AppIcons.Check, null, Modifier.padding(start = 4.dp).size(16.dp), tint = if (on) ink.onInk else ink.match)
                }
            }
        }
        IconButton(onFlip) { Icon(AppIcons.Flip, "앞뒤 카메라 바꾸기") }
    }
    // 셔터가 언제나 화면 안에 있도록 아래 단추들을 놓고 남는 자리만큼만 크게 한다.
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) { Box(Modifier.aspectRatio(0.75f).background(Color(0xFF111213))) {
        preview()
        if (last != null && ui.ghost > 0f) Image(last, null, Modifier.fillMaxSize().scale(if (mirror) -1f else 1f, 1f), contentScale = ContentScale.Crop, alpha = ui.ghost)
        ui.offset?.let { Level(it, ui.degrees, Modifier.align(Alignment.TopEnd).padding(12.dp)) }
        if (ui.lightAdvice.isNotEmpty()) Label(ui.lightAdvice, Modifier.align(Alignment.TopStart).padding(12.dp))
        if (ui.waiting.isNotEmpty()) Text(
            ui.waiting, Modifier.align(Alignment.Center).clip(RoundedCornerShape(12.dp)).background(Color(0xB3000000)).padding(horizontal = 20.dp, vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Assertive },
            style = if (ui.waiting.length < 3) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge, color = Color.White, textAlign = TextAlign.Center,
        )
        if (ui.busy) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
    } }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (last == null) ui.angle.guide else "${Days.dotted(ui.lastDate)} 사진에 겹치도록 맞춰 주세요", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        if (last != null) Row(Modifier.width(280.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("겹치기", style = MaterialTheme.typography.bodySmall, color = ink.soft)
            Slider(ui.ghost, onGhost, Modifier.weight(1f).padding(start = 12.dp).semantics { contentDescription = "지난 사진 겹쳐 보이는 정도" }, valueRange = 0f..0.8f, colors = SliderDefaults.colors(thumbColor = ink.ink, activeTrackColor = ink.ink, inactiveTrackColor = ink.line))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
            Shutter.entries.filter { it != Shutter.MATCH || ui.canMatch }.forEach { s ->
                val on = s == ui.shutter
                Text(
                    s.label, Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) ink.fill else Color.Transparent).clickable { onShutter(s) }.padding(horizontal = 14.dp, vertical = 11.dp)
                        .semantics { stateDescription = if (on) "고름" else "" },
                    style = MaterialTheme.typography.titleSmall, color = if (on) ink.ink else ink.soft,
                )
            }
        }
        val stop = ui.waiting.isNotEmpty()
        Box(
            Modifier.size(76.dp).border(3.dp, Color.White, CircleShape).padding(7.dp).clip(CircleShape).background(if (ui.busy) ink.line else if (stop) ink.over else Color.White)
                .clickable(enabled = !ui.busy, onClick = onShoot).semantics { contentDescription = if (stop) "그만두기" else "찍기" },
            contentAlignment = Alignment.Center,
        ) { if (stop) Icon(AppIcons.Close, null, tint = ink.onInk) }
    }
}

@Composable
private fun Label(text: String, modifier: Modifier) = Text(text, modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xB3000000)).padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium, color = LocalInk.current.soon)

/** 물방울 수평계. 점이 가운데 원에 들어오면 지난번과 같은 기울기다. */
@Composable
private fun Level(offset: Pair<Float, Float>, degrees: Float, modifier: Modifier) {
    val ink = LocalInk.current
    val ok = degrees <= Tilt.MATCH
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xB3000000)).padding(8.dp).semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(56.dp)) {
            val r = size.minDimension / 2
            val color = if (ok) ink.match else Color.White
            drawCircle(Color.White.copy(alpha = 0.35f), r - 2, style = Stroke(2f))
            drawCircle(color, r * 0.36f, style = Stroke(3f))
            // 30도쯤 벗어나면 가장자리에 닿는다.
            val dx = (offset.first * 2).coerceIn(-1f, 1f)
            val dy = (offset.second * 2).coerceIn(-1f, 1f)
            drawCircle(color, r * 0.22f, center + Offset(dx * r * 0.75f, dy * r * 0.75f))
        }
        Text(if (ok) "각도 맞음" else "${degrees.toInt()}° 다름", style = MaterialTheme.typography.labelSmall, color = if (ok) ink.match else Color.White)
    }
}

/** 찍은 것을 보고 저장하거나 다시 찍는다. 저장하면서 다음 자리로 넘어갈 수 있다. */
@Composable
private fun ReviewScreen(book: LogBook, info: Photo, path: String, last: Photo?, busy: Boolean, onRetake: () -> Unit, onSave: (Angle?) -> Unit) {
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) { image = withContext(Dispatchers.IO) { PhotoImages.load(File(path), LARGE)?.asImageBitmap() } }
    val taken = book.data.photos.filter { it.date == book.today }.map { it.angle }.toSet() + info.angle
    // 전에 찍던 자리만 이어서 권한다. 처음 찍는 날에는 이마 다음 정수리까지만.
    val usual = (Angle.entries - Angle.SIDE).filter { a -> book.lastPhoto(a) != null }.ifEmpty { listOf(Angle.FRONT, Angle.CROWN) }
    ReviewView(info, image, last?.let { rememberPhoto(it.file, LARGE)?.image }, last?.date.orEmpty(), usual.firstOrNull { it !in taken }, busy, onRetake, onSave)
}

@Composable
fun ReviewView(info: Photo, image: ImageBitmap?, last: ImageBitmap?, lastDate: String, next: Angle?, busy: Boolean, onRetake: () -> Unit, onSave: (Angle?) -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${info.angle.label} 사진", Modifier.padding(16.dp), style = MaterialTheme.typography.titleLarge)
        Row(Modifier.heightIn(max = 520.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOfNotNull(last?.let { it to Days.dotted(lastDate) }, (image to "방금")).forEach { (picture, label) ->
                Box(Modifier.weight(1f, fill = false).aspectRatio(0.75f).background(Color(0xFF111213))) {
                    if (picture != null) Image(picture, label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Text(label, Modifier.align(Alignment.BottomStart).padding(8.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xB3000000)).padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
        }
        Column(Modifier.width(400.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (next != null) PrimaryButton("저장하고 ${next.label} 찍기", { onSave(next) }, Modifier.fillMaxWidth(), !busy)
            if (next != null) SecondaryButton("저장하고 끝내기", { if (!busy) onSave(null) }, Modifier.fillMaxWidth()) else PrimaryButton("저장", { onSave(null) }, Modifier.fillMaxWidth(), !busy)
            SecondaryButton("다시 찍기", { if (!busy) onRetake() }, Modifier.fillMaxWidth())
        }
    }

/** 찍고 나서 살펴보는 동안 화면이 다시 만들어져도 찍은 날·자리·기울기를 잃지 않게 한다. */
val ShotSaver = listSaver<Photo, Any?>(
    save = { listOf(it.date, it.angle.name, it.gravity?.x, it.gravity?.y, it.gravity?.z, it.light, it.front) },
    restore = { v ->
        val x = v[2] as Float?
        Photo(date = v[0] as String, angle = Angle.valueOf(v[1] as String), file = "", gravity = x?.let { Gravity(it, v[3] as Float, v[4] as Float) }, light = v[5] as Float?, front = v[6] as Boolean)
    },
)
