package ru.sguardo.app.ui.screens

import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ru.sguardo.app.data.Clock
import ru.sguardo.app.ui.HScroll
import ru.sguardo.app.ui.Ic
import ru.sguardo.app.ui.LocalPerms
import ru.sguardo.app.ui.Permissions
import ru.sguardo.app.ui.Overlays
import ru.sguardo.app.ui.DialogSpec
import ru.sguardo.app.ui.DialogBtn
import ru.sguardo.app.ui.LocalRepo
import ru.sguardo.app.ui.T
import ru.sguardo.app.ui.theme.Sg
import ru.sguardo.app.ui.theme.body
import java.io.File
import kotlin.math.roundToInt

/** Запись голосового: MediaRecorder в AAC (.m4a). */
class VoiceRecorder(private val ctx: Context) {
    private var rec: MediaRecorder? = null
    var file: File? = null; private set
    /** Причина, по которой запись не пошла или не сохранилась (показываем в тосте). */
    var error: String? = null; private set

    /** null — запись пошла, иначе точная причина. */
    fun start(): String? {
        error = null
        if (!ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)) return "на устройстве нет микрофона"
        if (ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return "нет доступа к микрофону: разрешите его в настройках телефона"
        var r: MediaRecorder? = null
        return try {
        val f = File(ctx.cacheDir, "voice-${System.currentTimeMillis()}.m4a")
        r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else @Suppress("DEPRECATION") MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioEncodingBitRate(64_000); r.setAudioSamplingRate(44_100)
        r.setOutputFile(f.absolutePath)
        r.prepare(); r.start()
        rec = r; file = f
        android.util.Log.i("SGVOICE", "запись пошла")
        null
        } catch (e: java.io.IOException) {
            runCatching { r?.release() }; rec = null; "не удалось подготовить запись: ${e.message ?: "ошибка ввода-вывода"}"
        } catch (e: Exception) {
            runCatching { r?.release() }; rec = null; "микрофон занят или не отвечает: ${e.message ?: e.javaClass.simpleName}"
        }
    }
    fun level(): Float = try { (rec?.maxAmplitude ?: 0) / 32767f } catch (_: Exception) { 0f }
    fun pause() { if (Build.VERSION.SDK_INT >= 24) runCatching { rec?.pause() } }
    fun resume() { if (Build.VERSION.SDK_INT >= 24) runCatching { rec?.resume() } }
    fun stop(): File? = try {
        rec?.stop(); rec?.release(); rec = null
        file?.takeIf { it.length() > 0 } ?: run { error = "запись получилась пустой"; null }
    } catch (e: Exception) { runCatching { rec?.release() }; rec = null; error = "запись не сохранилась (${e.message ?: "слишком короткая"})"; null }
    fun cancel() { stop(); file?.delete(); file = null }
}

class RecState(val circle: Boolean, val started: Long) {
    var locked by mutableStateOf(false)
    var dx by mutableFloatStateOf(0f)
    var dy by mutableFloatStateOf(0f)
    var cancelled by mutableStateOf(false)
    var level by mutableFloatStateOf(0f)
    /** последние уровни громкости для живой волны */
    val levels = androidx.compose.runtime.mutableStateListOf<Float>()
    var flash by mutableStateOf(false)
    var back by mutableStateOf(false)
    /** пауза в режиме «без рук», как в Telegram */
    var paused by mutableStateOf(false)
    private var pausedTotal = 0L
    private var pauseAt = 0L
    fun elapsed(now: Long = System.currentTimeMillis()) = now - started - pausedTotal - (if (paused) now - pauseAt else 0L)
    fun togglePause() { val now = System.currentTimeMillis(); if (paused) { pausedTotal += now - pauseAt; paused = false } else { pauseAt = now; paused = true } }
}

/** Управление кружком из CameraX: превью, запись в файл, вспышка, смена камеры. */
class CircleCam {
    var preview: PreviewView? = null
    /** use case превью: подключаем к PreviewView, как только он создан (порядок может быть любой) */
    var previewUse: androidx.camera.core.Preview? = null
    var live by mutableStateOf(false)
    var capture: VideoCapture<Recorder>? = null
    var recording: Recording? = null
    var camera: androidx.camera.core.Camera? = null
    var file: File? = null
    var onDone: ((File?) -> Unit)? = null
    var both = true
    fun torch(on: Boolean) { try { camera?.cameraControl?.enableTorch(on) } catch (_: Exception) {} }
}

const val TEMPLATE_KEY = "tpl"

/** Нарисованные камера и микрофон только в снимках Robolectric; в приложении (и в демо) всегда настоящие. */
val FAKE_DEVICES: Boolean = Build.FINGERPRINT == "robolectric"

fun hasMedia(circle: Boolean, perms: Permissions) = if (circle) perms.hasCamera() && perms.hasAudio() else perms.hasAudio()

/** Доступ к микрофону (для кружка ещё к камере): объяснение, затем системное окно; если система больше не спрашивает, ведём в настройки. */
fun askMedia(circle: Boolean, perms: Permissions, ov: Overlays, repo: ru.sguardo.app.data.Repo) {
    val what = if (circle) "камере и микрофону" else "микрофону"
    val blocked = { if (circle) perms.cameraBlocked() else perms.audioBlocked() }
    val toSettings = {
        ov.confirm(DialogSpec("Нет доступа к $what",
            "Телефон больше не показывает запрос. Откройте настройки Sguardo, раздел «Разрешения», и включите ${if (circle) "камеру и микрофон" else "микрофон"}.",
            buttons = listOf(DialogBtn("Открыть настройки") { perms.openSettings() })))
    }
    if (blocked()) { toSettings(); return }
    ov.confirm(DialogSpec(if (circle) "Камера и микрофон для кружков" else "Микрофон для голосовых",
        if (circle) "Кружок снимается камерой телефона со звуком, пока вы держите кнопку. Сейчас телефон спросит разрешение."
        else "Голосовое записывается, пока вы держите кнопку. Сейчас телефон спросит разрешение.",
        buttons = listOf(DialogBtn("Продолжить") {
            val done: (Boolean) -> Unit = { ok ->
                when {
                    ok -> repo.toast("Готово. Удерживайте кнопку, чтобы записать")
                    blocked() -> toSettings()
                    else -> repo.toast("Без доступа к $what записать не получится")
                }
            }
            if (circle) perms.camera(done) else perms.audio(done)
        })))
}
fun hasAnyCamera(ctx: Context) = ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

/** Поле ввода чата (Android): скрепка, текст, шаблоны, «позже»; справа — отправка или микрофон/кружок. */
@Composable
fun Composer(
    convId: String,
    text: MutableState<String>,
    bar: (@Composable () -> Unit)?,
    showTpl: Boolean,
    onTplToggle: () -> Unit,
    onSend: () -> Unit,
    onAttach: () -> Unit,
    onLater: () -> Unit,
    rec: MutableState<RecState?>,
    onRecDone: (RecState, Boolean) -> Unit,
    editing: Boolean = false,
    onAttachKind: (String) -> Unit = { onAttach() },
) {
    val repo = LocalRepo.current
    val perms = LocalPerms.current
    val ov = ru.sguardo.app.ui.LocalOv.current
    val ctxC = LocalContext.current
    var circleMode by remember { mutableStateOf(false) }
    val has = text.value.isNotBlank()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val st = repo.state.value
    // поле как в макете Android: «Шаблоны» слева, скрепка (и часы при тексте) справа, круглая кнопка 48dp рядом
    val fieldBg = if (Sg.c.dark) Sg.c.cHigh else Color(0xFFFCFAF6)
    Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp, top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AnimatedVisibility(showTpl, enter = fadeIn(tween(250)) + slideInVertically(tween(250)) { it / 2 }, exit = fadeOut(tween(180))) {
            Box(Modifier.padding(horizontal = 2.dp)) {
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // шаблоны создаются и правятся прямо здесь: первая плашка открывает список
                    item {
                        Box(Modifier.height(32.dp).clip(RoundedCornerShape(8.dp)).background(fieldBg).clickable { ov.openSheet { TemplatesSheet { t -> text.value = t; repo.saveDraft(convId, t); onTplToggle() } } }
                            .padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            T(if (st.templates.isEmpty()) "+ Создать шаблон" else "Все шаблоны", body(14f, FontWeight.Medium), Sg.c.primary, maxLines = 1)
                        }
                    }
                    items(st.templates.size) { i ->
                        val t = st.templates[i]
                        Box(Modifier.height(32.dp).clip(RoundedCornerShape(8.dp)).background(fieldBg).clickable { text.value = t.text; onTplToggle() }
                            .padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T(t.title.ifBlank { t.text }, body(14f, FontWeight.Medium), maxLines = 1) }
                    }
                }
            }
        }
        // одно цельное поле, как в приложении Claude: скрепка, текст, шаблоны (при тексте «Отложенное»), круглая кнопка голосового внутри поля
        val recNow = rec.value
        val recVoice = recNow != null && !recNow.circle
        var menu by remember { mutableStateOf(false) }
        fun startRec() {
            if (circleMode && !hasAnyCamera(ctxC)) { repo.toast("На этом устройстве нет камеры, кружок записать нельзя"); circleMode = false; return }
            if (!hasMedia(circleMode, perms)) { askMedia(circleMode, perms, ov, repo); return }
            // запись без удержания: нажал и говоришь, пауза, крестик и отправка в поле
            val r = RecState(circleMode, System.currentTimeMillis()); r.locked = true; rec.value = r
        }
        // «Назад» во время записи голосового отменяет запись, а не уходит из чата с включённым микрофоном
        androidx.activity.compose.BackHandler(enabled = recVoice) { recNow?.let { it.cancelled = true; onRecDone(it, false) } }
        // одна высота строки и для подсказки, и для текста; буквы по центру строки, без лишних отступов шрифта
        val fieldStyle = body(17f).copy(lineHeight = 22.sp, lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.None),
            platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false))
        Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(28.dp)).background(fieldBg).animateContentSize(spring(dampingRatio = .85f, stiffness = 500f))) {
            Column {
                if (bar != null && !recVoice) Box(Modifier.padding(start = 8.dp, end = 6.dp, top = 6.dp)) { bar() }
                AnimatedContent(recVoice, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "recBar") { recording ->
                    if (recording && recNow != null) RecBarV2(recNow, onCancel = { recNow.cancelled = true; onRecDone(recNow, false) }, onSend = { onRecDone(recNow, true) })
                    else Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
                        Box {
                            SmallBtn("clip", { menu = true }, "Вложения", tint = if (menu) Sg.c.primary else Sg.c.muted)
                            AttachMenu(menu, { menu = false }) { k -> menu = false; onAttachKind(k) }
                        }
                        Box(Modifier.weight(1f).padding(start = 6.dp, top = 8.dp, bottom = 10.dp)) {
                            if (text.value.isEmpty()) T("Сообщение", fieldStyle, Sg.c.muted.copy(alpha = .75f), maxLines = 1)
                            BasicTextField(text.value, { text.value = it; repo.saveDraft(convId, it) }, textStyle = fieldStyle.copy(color = Sg.c.fg), maxLines = 6,
                                cursorBrush = SolidColor(Sg.c.primary), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth())
                        }
                        if (!editing) AnimatedContent(has, transitionSpec = {
                            (scaleIn(spring(dampingRatio = .6f, stiffness = 500f)) + fadeIn()) togetherWith (scaleOut(tween(120)) + fadeOut(tween(120)))
                        }, label = "tplLater") { typing ->
                            if (typing) SmallBtn("clock", onLater, "Отложенное сообщение")
                            else SmallBtn("quickr", onTplToggle, "Шаблоны", tint = if (showTpl) Sg.c.primary else Sg.c.muted)
                        }
                        Spacer(Modifier.width(4.dp))
                        // голосовое / кружок / отправить: касание пишет или отправляет, долгое нажатие меняет голосовое на кружок
                        Box(Modifier.size(44.dp).clip(CircleShape).background(Sg.c.primary)
                            .semantics { contentDescription = if (has) "Отправить" else if (circleMode) "Записать кружок" else "Записать голосовое" }
                            .pointerInput(has, circleMode) {
                                awaitEachGesture {
                                    awaitFirstDown()
                                    if (has) { if (waitForUpOrCancellation() != null) onSend(); return@awaitEachGesture }
                                    var released = false
                                    val quick = withTimeoutOrNull(450) { released = waitForUpOrCancellation() != null; true }
                                    if (quick == true) { if (released) startRec(); return@awaitEachGesture }
                                    circleMode = !circleMode
                                    repo.toast(if (circleMode) "Кружок: нажмите, чтобы записать" else "Голосовое: нажмите, чтобы записать")
                                    waitForUpOrCancellation()
                                }
                            }, contentAlignment = Alignment.Center) {
                            AnimatedContent(if (has) (if (editing) "check" else "send") else if (circleMode) "vround" else "mic", transitionSpec = {
                                (scaleIn(spring(dampingRatio = .55f, stiffness = 500f)) + fadeIn()) togetherWith (scaleOut(tween(150)) + fadeOut(tween(150)))
                            }, label = "send") { k -> Ic(k, Sg.c.onPrimary, size = 24.dp, stroke = 1.7f) }
                        }
                    }
                }
            }
        }
    }
}

/** Меню скрепки: открывается вплотную над полем, от левого края поля, прямо над скрепкой. */
@Composable
private fun AttachMenu(open: Boolean, onClose: () -> Unit, onPick: (String) -> Unit) {
    val vis = remember { androidx.compose.animation.core.MutableTransitionState(false) }
    vis.targetState = open
    if (!vis.currentState && !vis.targetState) return
    val d = androidx.compose.ui.platform.LocalDensity.current
    // кнопка скрепки стоит в 6dp от левого края поля и в 8dp от верхнего; меню встаёт на 6dp выше поля
    val dx = with(d) { 6.dp.roundToPx() }
    val dy = with(d) { 14.dp.roundToPx() }
    val pos = remember(dx, dy) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(anchorBounds: androidx.compose.ui.unit.IntRect, windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection, popupContentSize: androidx.compose.ui.unit.IntSize): androidx.compose.ui.unit.IntOffset =
                androidx.compose.ui.unit.IntOffset((anchorBounds.left - dx).coerceAtLeast(0), (anchorBounds.top - dy - popupContentSize.height).coerceAtLeast(0))
        }
    }
    androidx.compose.ui.window.Popup(popupPositionProvider = pos, onDismissRequest = onClose,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
        val origin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f)
        androidx.compose.animation.AnimatedVisibility(vis,
            enter = fadeIn(tween(140)) + scaleIn(tween(180), initialScale = .85f, transformOrigin = origin),
            exit = fadeOut(tween(110)) + scaleOut(tween(110), targetScale = .9f, transformOrigin = origin)) {
            androidx.compose.material3.Surface(shape = RoundedCornerShape(20.dp), color = Sg.c.c, shadowElevation = 6.dp,
                modifier = Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max)) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    MenuItem("Камера", "camera") { onPick("camera") }
                    MenuItem("Медиа", "image") { onPick("gallery") }
                    MenuItem("Файлы", "file") { onPick("file") }
                    androidx.compose.material3.HorizontalDivider(color = Sg.c.hair, modifier = Modifier.padding(horizontal = 12.dp))
                    MenuItem("Шаблоны", "quickr") { onPick("tpl") }
                    MenuItem("Отложенное сообщение", "clock") { onPick("later") }
                }
            }
        }
    }
}

/** Запись голосового в поле: крестик, время, живая волна, пауза и продолжение, отправка. */
@Composable
private fun RecBarV2(r: RecState, onCancel: () -> Unit, onSend: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(100) } }
    val inf = rememberInfiniteTransition(label = "blink2")
    val a by inf.animateFloat(1f, .2f, infiniteRepeatable(tween(500), androidx.compose.animation.core.RepeatMode.Reverse), label = "a2")
    val t = r.elapsed(now) / 1000
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        SmallBtn("x", onCancel, "Отменить запись")
        Spacer(Modifier.width(6.dp))
        Box(Modifier.size(9.dp).graphicsLayer { alpha = if (r.paused) 1f else a }.background(if (r.paused) Sg.c.muted else Color(0xFFE5484D), CircleShape))
        Spacer(Modifier.width(8.dp))
        T("${t / 60}:${"%02d".format(t % 60)}", body(15f).copy(fontFeatureSettings = "tnum"), maxLines = 1, modifier = Modifier.widthIn(min = 40.dp))
        Spacer(Modifier.width(8.dp))
        // живая волна по громкости, на паузе замирает
        Row(Modifier.weight(1f).height(26.dp).clipToBounds(), horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            r.levels.takeLast(40).forEach { l -> Box(Modifier.width(3.dp).height((4 + l.coerceIn(0f, 1f) * 22).dp).clip(RoundedCornerShape(2.dp)).background(Sg.c.primary.copy(alpha = .7f))) }
        }
        Spacer(Modifier.width(4.dp))
        SmallBtn(if (r.paused) "mic" else "pause", { r.togglePause() }, if (r.paused) "Продолжить запись" else "Пауза", tint = Sg.c.primary)
        Spacer(Modifier.width(4.dp))
        Box(Modifier.size(44.dp).clip(CircleShape).background(Sg.c.primary).semantics { contentDescription = "Отправить голосовое" }.clickable(onClick = onSend), contentAlignment = Alignment.Center) {
            Ic("send", Sg.c.onPrimary, size = 24.dp, stroke = 1.7f)
        }
    }
}

@Composable
private fun SmallBtn(icon: String, onClick: () -> Unit, label: String, tint: Color = Sg.c.muted) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClickLabel = label, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) { Ic(icon, tint, size = 24.dp, stroke = 1.55f) }
}

/** Полоса записи поверх поля: мигающая точка, время, «Влево — отмена» или «Отмена» на замке. */
@Composable
private fun RecUi(r: RecState, onCancel: () -> Unit) {
    val density = LocalDensity.current.density
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val t0 = r.started
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(50) } }
    val inf = rememberInfiniteTransition(label = "blink")
    val a by inf.animateFloat(1f, .2f, infiniteRepeatable(tween(500), androidx.compose.animation.core.RepeatMode.Reverse), label = "a")
    val sh by inf.animateFloat(0f, -5f, infiniteRepeatable(tween(700), androidx.compose.animation.core.RepeatMode.Reverse), label = "sh")
    val t = r.elapsed(now) / 1000f
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).background(if (Sg.c.dark) Sg.c.cHigh else Color(0xFFFCFAF6)).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (r.cancelled) Ic("trash", Color(0xFFD93A33), size = 16.dp)
        else Box(Modifier.size(10.dp).graphicsLayer { alpha = if (r.paused) 1f else a }.background(if (r.paused) Sg.c.muted else Color(0xFFE5484D), CircleShape))
        Spacer(Modifier.width(10.dp))
        T("${(t / 60).toInt()}:${"%02d".format((t % 60).toInt())},${((t % 1) * 10).toInt()}", body(15f).copy(fontFeatureSettings = "tnum"), maxLines = 1, modifier = Modifier.widthIn(min = 66.dp))
        if (r.locked) T("Отмена", body(15f, FontWeight.SemiBold), Sg.c.primary, modifier = Modifier.weight(1f).padding(end = 30.dp).clickable(onClick = onCancel), align = androidx.compose.ui.text.style.TextAlign.Center)
        else Row(Modifier.weight(1f).padding(end = 30.dp).offset { IntOffset((r.dx * .7f * density).roundToInt(), 0) }.graphicsLayer { alpha = (1 + r.dx / 140).coerceIn(0f, 1f) },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Ic("chevL", Sg.c.muted, size = 14.dp, modifier = Modifier.offset(x = sh.dp)); Spacer(Modifier.width(6.dp)); T("Влево — отмена", body(14f), Sg.c.muted, maxLines = 1)
        }
    }
}

/** Большой микрофон и замочек (как .bigmic и .lockp). */
@Composable
private fun BigMic(r: RecState, modifier: Modifier, onSend: () -> Unit) {
    val density = LocalDensity.current.density
    val ctx = LocalContext.current
    val lvl = remember { Animatable(0f) }
    LaunchedEffect(r) {
        while (true) { val target = if (r.paused) 0f else if (r.level > 0) r.level else (Math.random() * Math.random() * 1.6).toFloat(); lvl.animateTo(target.coerceAtMost(1f), tween(90)); delay(60) }
    }
    val inf = rememberInfiniteTransition(label = "lock")
    val up by inf.animateFloat(0f, -4f, infiniteRepeatable(tween(600), androidx.compose.animation.core.RepeatMode.Reverse), label = "up")
    // кнопка целиком на экране (раньше вылезала за правый край)
    Box(modifier.offset(6.dp, 16.dp)) {
        // замок над кнопкой; после фиксации на его месте пауза, как в Telegram
        val lockH by animateDpAsState(if (r.locked) 46.dp else 84.dp, label = "lh")
        Column(Modifier.offset(x = 19.dp, y = (-(if (r.locked) 112 else 94)).dp + (r.dy * .75f).coerceAtLeast(-56f).dp).size(46.dp, lockH)
            .clip(RoundedCornerShape(23.dp)).background(Sg.c.cHigh).clickable(enabled = r.locked) { r.togglePause() },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceAround) {
            AnimatedContent(if (!r.locked) "lockO" else if (r.paused) (if (r.circle) "vround" else "mic") else "pause", label = "lk") { k -> Ic(k, Sg.c.fg, size = if (r.locked) 20.dp else 16.dp) }
            if (!r.locked) Ic("chevU", Sg.c.fg, size = 13.dp, modifier = Modifier.offset(y = up.dp))
        }
        Box(Modifier.size(84.dp).offset { IntOffset((r.dx * .55f * density).roundToInt(), (r.dy * .6f * density).roundToInt()) }, contentAlignment = Alignment.Center) {
            Box(Modifier.size(84.dp).graphicsLayer { val k = 1f + lvl.value * .35f; scaleX = k; scaleY = k }.background(Sg.c.teal.copy(alpha = .26f), CircleShape))
            Box(Modifier.size(84.dp).clip(CircleShape).background(Sg.c.primary).clickable(enabled = r.locked, onClick = onSend), contentAlignment = Alignment.Center) {
                Ic(if (r.locked) "send" else if (r.circle) "vround" else "mic", Sg.c.onPrimary, size = 28.dp)
            }
        }
    }
}

/** Запись кружка: круглое превью камеры, кольцо прогресса до 60 с, вспышка и смена камеры. */
@OptIn(androidx.camera.video.ExperimentalPersistentRecording::class)
@Composable
fun CircleRecorder(r: RecState, cam: CircleCam, demo: Boolean, onFail: (String) -> Unit = {}, onCancel: () -> Unit = {}, onSend: () -> Unit = {}) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val t0 = r.started
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(50) } }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = .7f, stiffness = 300f)) }
    val flip = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val vc = remember { VideoCapture.withOutput(Recorder.Builder().setQualitySelector(QualitySelector.from(Quality.SD, androidx.camera.video.FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))).build()) }
    if (!demo) DisposableEffect(r.back) {
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            try {
                val provider = future.get()
                val preview = androidx.camera.core.Preview.Builder().build().also { p -> cam.previewUse = p; cam.preview?.let { pv -> p.setSurfaceProvider(pv.surfaceProvider) } }
                provider.unbindAll()
                val hasFront = try { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) } catch (_: Exception) { false }
                val hasBack = try { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) } catch (_: Exception) { false }
                cam.both = hasFront && hasBack
                if (!hasFront && !hasBack) { onFail("На устройстве не нашлась камера (в эмуляторе камеру нужно включить в настройках)"); return@addListener }
                // нужной камеры нет — берём ту, что есть
                val useBack = if (r.back) hasBack else !hasFront
                if (useBack != r.back) { r.back = useBack; repoToast(ctx, if (useBack) "Фронтальной камеры нет, снимаем основной" else "Основной камеры нет, снимаем фронтальной"); return@addListener }
                cam.camera = provider.bindToLifecycle(owner, if (r.back) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA, preview, vc)
                cam.capture = vc
                if (cam.recording == null) {
                    val f = File(ctx.cacheDir, "circle-${System.currentTimeMillis()}.mp4"); cam.file = f
                    var pending = vc.output.prepareRecording(ctx, FileOutputOptions.Builder(f).build())
                    if (ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) pending = pending.withAudioEnabled()
                    pending = pending.asPersistentRecording()
                    cam.recording = pending.start(ContextCompat.getMainExecutor(ctx)) { e ->
                        if (e is VideoRecordEvent.Finalize) {
                            if (e.hasError()) repoToast(ctx, "Запись кружка не получилась (код ${e.error}${e.cause?.message?.let { ": $it" } ?: ""})")
                            cam.onDone?.invoke(if (e.hasError()) null else f)
                        }
                    }
                }
                // фонарик — только у основной камеры; у фронтальной светит экран
                cam.torch(r.flash && r.back)
            } catch (e: Exception) { onFail("Камера не запустилась: ${e.message ?: "занята другим приложением"}") }
        }, ContextCompat.getMainExecutor(ctx))
        onDispose { }
    }
    if (!demo) DisposableEffect(Unit) {
        onDispose {
            cam.live = false; cam.preview = null; cam.previewUse = null
            // даём записи завершиться и отпускаем камеру
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                try { ProcessCameraProvider.getInstance(ctx).get().unbindAll() } catch (_: Exception) {}
            }, 1500)
        }
    }
    // фон: размытый чат (Android 12+) под полупрозрачным затемнением; при вспышке — светлый экран, как в Telegram
    val dimA = if (Build.VERSION.SDK_INT >= 31) .55f else .86f
    val screenFlash = r.flash && !r.back
    // вспышка фронтальной: белый экран и полная яркость; перевернули на основную — экран гаснет, светит фонарик
    val act = remember { ctx.findActivity() }
    DisposableEffect(screenFlash) {
        val w = act?.window
        val lp = w?.attributes
        if (lp != null) { lp.screenBrightness = if (screenFlash) 1f else android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE; w.attributes = lp }
        onDispose { val l2 = w?.attributes; if (l2 != null) { l2.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE; w.attributes = l2 } }
    }
    // вспышка появляется плавно: фон перетекает из тёмного в светлый и обратно
    val bg by androidx.compose.animation.animateColorAsState(if (screenFlash) Color(0xF2FFFAF0) else Color(0xFF060C0C).copy(alpha = dimA * appear.value.coerceIn(0f, 1f)),
        androidx.compose.animation.core.tween(320), label = "flashBg")
    Box(Modifier.fillMaxSize().background(bg).clickable(enabled = false) {}) {
        val t = r.elapsed(now) / 1000f
        Column(Modifier.fillMaxWidth().windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.statusBars).padding(top = 70.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(282.dp), contentAlignment = Alignment.Center) {
                // круг вырастает из кнопки записи (справа снизу) в центр
                Box(Modifier.size(282.dp).graphicsLayer {
                    val a = appear.value
                    scaleX = (.12f + .88f * a) * (1 - flip.value); scaleY = .12f + .88f * a
                    translationX = (1 - a) * 150.dp.toPx(); translationY = (1 - a) * 520.dp.toPx(); alpha = a.coerceIn(0f, 1f)
                }
                    .let { if (screenFlash) it.drawBehind { drawCircle(Color.White.copy(alpha = .95f), size.minDimension / 2 + 16.dp.toPx()) } else it }
                    .clip(CircleShape)) {
                    if (demo) DemoCam(r.back, Modifier.fillMaxSize())
                    else {
                        // TextureView (COMPATIBLE): SurfaceView не обрезается кругом и в эмуляторах часто остаётся чёрным
                        AndroidView({ c -> PreviewView(c).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            cam.preview = this
                            cam.previewUse?.setSurfaceProvider(surfaceProvider)
                            previewStreamState.observe(owner) { st -> cam.live = st == PreviewView.StreamState.STREAMING }
                        } }, Modifier.fillMaxSize().background(Color(0xFF0E1615)))
                        if (!cam.live) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            androidx.compose.material3.CircularProgressIndicator(color = Color.White.copy(alpha = .8f), strokeWidth = 2.5.dp, modifier = Modifier.size(34.dp))
                        }
                    }
                }
                // кольцо внутри круга (эталон v1): бледная дорожка 22 % и белый прогресс до 60 с
                Canvas(Modifier.size(282.dp).graphicsLayer { val a = appear.value; scaleX = .12f + .88f * a; scaleY = .12f + .88f * a
                    translationX = (1 - a) * 150.dp.toPx(); translationY = (1 - a) * 520.dp.toPx(); alpha = a.coerceIn(0f, 1f) }) {
                    val sw = 3.5.dp.toPx(); val inset = sw / 2 + 9.dp.toPx()
                    val tl = Offset(inset, inset); val sz = Size(size.width - inset * 2, size.height - inset * 2)
                    drawArc(Color.White.copy(alpha = .22f), 0f, 360f, false, tl, sz, style = Stroke(sw))
                    drawArc(Color.White, -90f, 360f * (t / 60f).coerceIn(0.004f, 1f), false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
                }
            }
            Spacer(Modifier.height(18.dp))
            if (!r.locked) T("Вверх — запись без рук", body(13.5f),
                if (screenFlash) Color(0xFF14211F) else Color.White.copy(alpha = .75f), modifier = Modifier.padding(horizontal = 30.dp), align = androidx.compose.ui.text.style.TextAlign.Center)
        }
        // низ как в Telegram: смена камеры и вспышка слева над полосой, полоса с таймером и «Отмена», большая кнопка справа
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.navigationBars)
            .padding(start = 8.dp, end = 8.dp, bottom = 10.dp)) {
            Column {
                Row(Modifier.padding(start = 8.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CamBtn("flip", false) {
                        if (!cam.both) { repoToast(ctx, "Вторая камера не найдена"); return@CamBtn }
                        scope.launch { flip.animateTo(1f, tween(170)); r.back = !r.back; flip.animateTo(0f, tween(260)) }
                    }
                    CamBtn("bolt", r.flash) { r.flash = !r.flash; cam.torch(r.flash && r.back) }
                }
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(28.dp)).background(Sg.c.cHigh)) { RecUi(r, onCancel) }
                    Spacer(Modifier.size(52.dp))
                }
            }
            BigMic(r, Modifier.align(Alignment.BottomEnd), onSend)
        }
    }
}

@Composable
private fun CamBtn(icon: String, on: Boolean, onClick: () -> Unit) {
    val bgc by androidx.compose.animation.animateColorAsState(if (on) Color.White else Color.White.copy(alpha = .18f), androidx.compose.animation.core.tween(220), label = "camBtn")
    val fgc by androidx.compose.animation.animateColorAsState(if (on) Color(0xFF111111) else Color.White, androidx.compose.animation.core.tween(220), label = "camBtnFg")
    val sc by androidx.compose.animation.core.animateFloatAsState(if (on) 1.08f else 1f, androidx.compose.animation.core.spring(dampingRatio = .5f, stiffness = 600f), label = "camBtnS")
    Box(Modifier.size(46.dp).graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape).background(bgc).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Ic(icon, fgc)
    }
}

private fun repoToast(ctx: Context, text: String) = ru.sguardo.app.data.Repo.get(ctx).toast(text)
