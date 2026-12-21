package ru.sguardo.app.ui.screens

import android.annotation.SuppressLint
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import ru.sguardo.app.ui.Ic
import ru.sguardo.app.ui.LocalOv
import ru.sguardo.app.ui.LocalPerms
import ru.sguardo.app.ui.LocalRepo
import ru.sguardo.app.ui.T
import ru.sguardo.app.ui.theme.body
import java.io.File

/** Открыть свою камеру Sguardo: снимок или видео сразу уходят в подготовку к отправке в этот чат. */
fun openSgCamera(ov: ru.sguardo.app.ui.Overlays, convId: String, onGallery: () -> Unit) {
    ov.layer = { SgCamera(convId, onClose = { ov.layer = null }, onGallery = { ov.layer = null; onGallery() }) }
}

/**
 * Камера в стиле приложения: крестик и вспышка сверху, внизу галерея, большой затвор и смена камеры.
 * Касание затвора снимает фото, удержание пишет видео, пока палец на кнопке.
 */
@SuppressLint("MissingPermission")
@Composable
fun SgCamera(convId: String, onClose: () -> Unit, onGallery: () -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val repo = LocalRepo.current
    val ov = LocalOv.current
    val perms = LocalPerms.current
    var back by remember { mutableStateOf(true) }
    var flash by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var recStart by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var busy by remember { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(perms.hasCamera()) }
    val preview = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    val videoCapture = remember { VideoCapture.withOutput(Recorder.Builder().setQualitySelector(QualitySelector.from(Quality.HD, androidx.camera.video.FallbackStrategy.lowerQualityOrHigherThan(Quality.HD))).build()) }
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }

    androidx.activity.compose.BackHandler { recording?.stop(); onClose() }
    LaunchedEffect(Unit) { if (!allowed) perms.camera { ok -> allowed = ok; if (!ok) { repo.toast("Без доступа к камере снимать не получится"); onClose() } } }
    LaunchedEffect(recording) { while (recording != null) { now = System.currentTimeMillis(); delay(200) } }
    if (allowed) DisposableEffect(back) {
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            try {
                val provider = future.get()
                val p = androidx.camera.core.Preview.Builder().build().also { it.setSurfaceProvider(preview.surfaceProvider) }
                provider.unbindAll()
                val sel = if (back && provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                camera = provider.bindToLifecycle(owner, sel, p, imageCapture, videoCapture)
            } catch (e: Exception) { repo.toast("Камера не запустилась"); onClose() }
        }, ContextCompat.getMainExecutor(ctx))
        onDispose { runCatching { ProcessCameraProvider.getInstance(ctx).get().unbindAll() } }
    }
    LaunchedEffect(flash, camera) { imageCapture.flashMode = if (flash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF }

    fun photo() {
        if (busy) return
        busy = true
        val f = File(ctx.cacheDir, "photo-${System.currentTimeMillis()}.jpg")
        imageCapture.takePicture(ImageCapture.OutputFileOptions.Builder(f).build(), ContextCompat.getMainExecutor(ctx), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(r: ImageCapture.OutputFileResults) { busy = false; onClose(); openMediaPrep(ov, convId, listOf(PrepItem(f, f.name, "image/jpeg"))) }
            override fun onError(e: ImageCaptureException) { busy = false; repo.toast("Не получилось сделать снимок") }
        })
    }
    fun startVideo() {
        val f = File(ctx.cacheDir, "video-${System.currentTimeMillis()}.mp4")
        if (flash && back) runCatching { camera?.cameraControl?.enableTorch(true) }
        val pending = videoCapture.output.prepareRecording(ctx, FileOutputOptions.Builder(f).build())
        val withSound = if (perms.hasAudio()) pending.withAudioEnabled() else pending
        recStart = System.currentTimeMillis()
        recording = withSound.start(ContextCompat.getMainExecutor(ctx)) { ev ->
            if (ev is VideoRecordEvent.Finalize) {
                runCatching { camera?.cameraControl?.enableTorch(false) }
                recording = null
                if (ev.hasError() && (!f.exists() || f.length() == 0L)) repo.toast("Видео не записалось")
                else { onClose(); openMediaPrep(ov, convId, listOf(PrepItem(f, f.name, "video/mp4"))) }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (allowed) AndroidView({ preview }, Modifier.fillMaxSize())
        val top = Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(14.dp)
        CamRound("x", "Закрыть камеру", Modifier.align(Alignment.TopStart).then(top)) { recording?.stop(); onClose() }
        if (recording == null) CamRound("bolt", if (flash) "Выключить вспышку" else "Включить вспышку", Modifier.align(Alignment.TopEnd).then(top), on = flash) { flash = !flash }
        else {
            val s = ((now - recStart) / 1000).toInt()
            Box(Modifier.align(Alignment.TopCenter).then(top).clip(RoundedCornerShape(16.dp)).background(Color(0xCCE5484D)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                T("● ${s / 60}:${"%02d".format(s % 60)}", body(14f), Color.White)
            }
        }
        val bottom = Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(start = 22.dp, end = 22.dp, bottom = 26.dp)
        if (recording == null) CamRound("image", "Галерея", Modifier.align(Alignment.BottomStart).then(bottom)) { onGallery() }
        if (recording == null) CamRound("rotate", "Сменить камеру", Modifier.align(Alignment.BottomEnd).then(bottom)) { back = !back }
        // затвор: касание — фото, удержание — видео (кольцо краснеет и растёт)
        val rec = recording != null
        val ring by animateDpAsState(if (rec) 96.dp else 80.dp, spring(dampingRatio = .6f, stiffness = 500f), label = "ring")
        val inner by animateColorAsState(if (rec) Color(0xFFE5484D) else Color.White, tween(200), label = "inner")
        val k by animateFloatAsState(if (rec) .55f else 1f, spring(dampingRatio = .6f, stiffness = 500f), label = "k")
        Box(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 14.dp).size(ring)
            .border(5.dp, Color.White.copy(alpha = .75f), CircleShape)
            .semantics { contentDescription = "Снять: касание — фото, удержание — видео" }
            .pointerInput(allowed) {
                awaitEachGesture {
                    awaitFirstDown()
                    var released = false
                    val quick = withTimeoutOrNull(350) { released = waitForUpOrCancellation() != null; true }
                    if (quick == true) { if (released) photo(); return@awaitEachGesture }
                    startVideo()
                    waitForUpOrCancellation()
                    recording?.stop()
                }
            }, contentAlignment = Alignment.Center) {
            Box(Modifier.size(64.dp).graphicsLayer { scaleX = k; scaleY = k }.clip(if (rec) RoundedCornerShape(14.dp) else CircleShape).background(inner))
        }
        if (recording == null) T("Касание — фото, удержание — видео", body(12.5f), Color.White.copy(alpha = .8f),
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 112.dp))
    }
}

@Composable
private fun CamRound(icon: String, label: String, modifier: Modifier, on: Boolean = false, onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) Color.White else Color(0x99202626), tween(200), label = "cr")
    Box(modifier.size(52.dp).clip(CircleShape).background(bg).semantics { contentDescription = label }.clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Ic(icon, if (on) Color(0xFF111111) else Color.White, size = 24.dp)
    }
}
