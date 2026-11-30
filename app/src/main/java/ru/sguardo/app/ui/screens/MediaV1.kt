package ru.sguardo.app.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import ru.sguardo.app.data.Attachment
import ru.sguardo.app.data.Repo
import ru.sguardo.app.data.await
import ru.sguardo.app.ui.Ic
import ru.sguardo.app.ui.LocalOv
import ru.sguardo.app.ui.LocalRepo
import ru.sguardo.app.ui.T
import ru.sguardo.app.ui.shadowCompat
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

// Внутренние просмотрщики v1: фото и видео (плёнка, зум 2.15×, свой плеер 1× / 1.5× / 2×, горизонтальный режим, «Правка»),
// PDF на PdfRenderer и редактор фото (кисть, овал, мозаика, ластик). Без выкидывания в системные приложения.

data class ViewItem(val msgId: String, val url: String?, val demo: String?, val video: Boolean, val round: Boolean, val name: String)

/** Все фото и видео чата, по порядку; открыть на нужном сообщении. */
fun openChatMedia(ov: ru.sguardo.app.ui.Overlays, repo: Repo, convId: String, msgId: String, index: Int = 0) {
    // каждый кадр альбома — отдельная страница; ключ «id#номер»
    val items = repo.messages(convId).filter { it.kind == "photo" || it.kind == "video" }.flatMap { m ->
        m.attachments.orEmpty().filter { (it.kind == "image" || it.kind == "video") && it.round != true }.mapIndexed { i, a ->
            val url = imageUrl(repo, a)
            val demo = url == null || a.name?.startsWith("demo:") == true
            ViewItem("${m.id}#$i", if (demo) null else url, if (demo) a.name else null, a.kind == "video", false, a.name ?: "")
        }
    }
    val start = items.indexOfFirst { it.msgId == "$msgId#$index" }.coerceAtLeast(0)
    if (items.isEmpty()) return
    ov.layer = { MediaViewerV1(items, start, convId) { ov.layer = null } }
}

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

@Composable
fun MediaViewerV1(items: List<ViewItem>, start: Int, convId: String, close: () -> Unit) {
    val ctx = LocalContext.current
    val repo = LocalRepo.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = close)
    val pager = rememberPagerState(start) { items.size }
    var chrome by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    var landscape by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Bitmap?>(null) }
    val dismiss = remember { Animatable(0f) }
    // горизонтальный режим — по кнопке; при закрытии возвращаем как было
    val activity = remember { ctx.findActivity() }
    DisposableEffect(landscape) {
        activity?.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose { }
    }
    DisposableEffect(Unit) { onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED } }
    val fade = (1f - abs(dismiss.value) / 900f).coerceIn(0f, 1f)
    val cur = items.getOrNull(pager.currentPage)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = fade))) {
        HorizontalPager(pager, Modifier.fillMaxSize().graphicsLayer { translationY = dismiss.value; val s = 1f - (1f - fade) * .12f; scaleX = s; scaleY = s },
            userScrollEnabled = !zoomed, beyondViewportPageCount = 1) { i ->
            val item = items[i]
            if (item.video) VideoPageV1(item, active = pager.currentPage == i, chrome = chrome, onTap = { chrome = !chrome })
            else ZoomPageV1(item, onZoom = { z -> zoomed = z }, onTap = { chrome = !chrome },
                onDismissDrag = { dy -> scope.launch { dismiss.snapTo(dismiss.value + dy) } },
                onDismissEnd = { if (abs(dismiss.value) > 220f) close() else scope.launch { dismiss.animateTo(0f, iosSpring()) } })
        }
        if (chrome) {
            Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                DarkCircle("x", "Закрыть", close)
                Spacer(Modifier.weight(1f))
                if (items.size > 1) T("${pager.currentPage + 1} из ${items.size}", chatFont(14f, FontWeight.SemiBold), Color.White,
                    modifier = Modifier.height(36.dp).background(Color.Black.copy(alpha = .45f), RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 8.dp))
                Spacer(Modifier.weight(1f))
                DarkCircle(if (landscape) "phone" else "flip", if (landscape) "Вертикально" else "Горизонтально") { landscape = !landscape }
            }
            Column(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (items.size > 1 && !landscape) Filmstrip(items, pager.currentPage) { i -> scope.launch { pager.animateScrollToPage(i) } }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DarkPill("Поделиться", "ext") { cur?.let { c -> scope.launch { shareViewItem(ctx, repo, c) } } }
                    if (cur != null && !cur.video && cur.url != null) DarkPill("Правка", "edit") {
                        scope.launch { loadBitmap(ctx, cur.url)?.let { editing = it } ?: repo.toast("Фото ещё не загрузилось") }
                    }
                    DarkPill("Сохранить", "save") { cur?.let { c -> repo.messages(convId).firstOrNull { it.id == c.msgId.substringBefore('#') }?.let { saveAttachment(ctx, repo, it) } } }
                }
            }
        }
        editing?.let { bmp ->
            PhotoEditorV1(bmp, onCancel = { editing = null }) { out ->
                editing = null
                scope.launch {
                    val f = withContext(Dispatchers.IO) { File(ctx.cacheDir, "edit-${System.currentTimeMillis()}.jpg").also { f -> f.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) } } }
                    repo.sendFile(convId, f, f.name, "image/jpeg", "image")
                    close()
                }
            }
        }
    }
}

@Composable
private fun DarkCircle(icon: String, label: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = .45f)).border(.6.dp, Color.White.copy(alpha = .16f), CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) { Ic(icon, Color.White, size = 20.dp) }
}

@Composable
private fun DarkPill(text: String, icon: String, onClick: () -> Unit) {
    Row(Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(Color.Black.copy(alpha = .5f)).border(.6.dp, Color.White.copy(alpha = .16f), RoundedCornerShape(22.dp))
        .clickable(onClick = onClick).padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(icon, Color.White, size = 17.dp); Spacer(Modifier.width(7.dp)); T(text, chatFont(14.5f, FontWeight.SemiBold), Color.White)
    }
}

/** Плёнка миниатюр: текущая шире и в белой рамке. */
@Composable
private fun Filmstrip(items: List<ViewItem>, cur: Int, onPick: (Int) -> Unit) {
    val st = rememberLazyListState()
    LaunchedEffect(cur) { st.animateScrollToItem((cur - 3).coerceAtLeast(0)) }
    LazyRow(state = st, horizontalArrangement = Arrangement.spacedBy(3.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        modifier = Modifier.height(50.dp)) {
        itemsIndexed(items, key = { _, it -> it.msgId }) { i, it ->
            val w by animateDpAsState(if (i == cur) 44.dp else 30.dp, iosSpring(), label = "fw")
            Box(Modifier.size(w, 46.dp).clip(RoundedCornerShape(6.dp)).border(if (i == cur) 2.dp else 0.dp, Color.White, RoundedCornerShape(6.dp))
                .graphicsLayer { alpha = if (i == cur) 1f else .6f }.clickable { onPick(i) }, contentAlignment = Alignment.Center) {
                if (it.url != null && !it.video) AsyncImage(it.url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else if (it.video) { Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = .14f))); Ic("play", Color.White, size = 12.dp) }
                else DemoPhoto(it.demo, Modifier.fillMaxSize())
            }
        }
    }
}

/** Фото: щипок и двойной тап 2.15×, сдвиг при зуме, смахнуть вниз — закрыть; без зума листается пейджером. */
@Composable
private fun ZoomPageV1(item: ViewItem, onZoom: (Boolean) -> Unit, onTap: () -> Unit, onDismissDrag: (Float) -> Unit, onDismissEnd: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var off by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(Modifier.fillMaxSize()
        .pointerInput(Unit) {
            detectTapGestures(onTap = { onTap() }, onDoubleTap = { p ->
                if (scale > 1.05f) { scale = 1f; off = Offset.Zero; onZoom(false) }
                else { scale = 2.15f; off = Offset((size.width / 2f - p.x) * 1.15f, (size.height / 2f - p.y) * 1.15f); onZoom(true) }
            })
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                var vertical: Boolean? = null
                var dragging = false
                do {
                    val e = awaitPointerEvent()
                    val zoom = e.calculateZoom(); val pan = e.calculatePan()
                    if (e.changes.size > 1 || scale > 1.02f) {
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        off = if (scale > 1.02f) off + pan else Offset.Zero
                        onZoom(scale > 1.02f)
                        e.changes.forEach { if (it.positionChanged()) it.consume() }
                    } else {
                        if (vertical == null && (abs(pan.x) > 2f || abs(pan.y) > 2f)) vertical = abs(pan.y) > abs(pan.x)
                        if (vertical == true) { dragging = true; onDismissDrag(pan.y); e.changes.forEach { if (it.positionChanged()) it.consume() } }
                    }
                } while (e.changes.any { it.pressed })
                if (dragging) onDismissEnd()
            }
        }, contentAlignment = Alignment.Center) {
        val mod = Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale; translationX = off.x; translationY = off.y }
        if (item.url != null) AsyncImage(item.url, null, mod.fillMaxSize(), contentScale = ContentScale.Fit)
        else DemoPhoto(item.demo, mod.height(340.dp))
    }
}

/** Видео: Media3, свой плеер — пауза, перемотка, 1× / 1.5× / 2×, звук. */
@OptIn(UnstableApi::class)
@Composable
private fun VideoPageV1(item: ViewItem, active: Boolean, chrome: Boolean, onTap: () -> Unit) {
    val ctx = LocalContext.current
    val repo = LocalRepo.current
    val demo = item.url == null || FAKE_DEVICES
    val player = remember(item.msgId) {
        if (demo) null else ExoPlayer.Builder(ctx).setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(repo.api.client))).build().apply {
            setMediaItem(MediaItem.fromUri(item.url!!)); prepare()
        }
    }
    var playing by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var rate by remember { mutableFloatStateOf(1f) }
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var scrub by remember { mutableStateOf<Float?>(null) }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) { player?.pause(); player?.seekTo(0) } }
        }
        player?.addListener(l)
        onDispose { player?.removeListener(l); player?.release() }
    }
    LaunchedEffect(active) { if (active) player?.play() else player?.pause() }
    LaunchedEffect(player) {
        while (player != null) { pos = player.currentPosition; dur = player.duration.coerceAtLeast(0L); delay(250) }
    }
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) }, contentAlignment = Alignment.Center) {
        if (player != null) AndroidView({ c -> PlayerView(c).apply {
            useController = false; this.player = player
            resizeMode = if (item.round) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
        } }, if (item.round) Modifier.size(320.dp).clip(CircleShape) else Modifier.fillMaxSize())
        else DemoPhoto(item.demo, Modifier.fillMaxWidth().height(260.dp))
        if (!playing) Box(Modifier.size(68.dp).clip(CircleShape).background(Color.Black.copy(alpha = .45f)).clickable { player?.play() ?: repo.toast("В демо видео не воспроизводится") },
            contentAlignment = Alignment.Center) { Ic("play", Color.White, size = 28.dp) }
        if (chrome) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 150.dp, start = 14.dp, end = 14.dp).fillMaxWidth().height(46.dp)
            .clip(RoundedCornerShape(23.dp)).background(Color.Black.copy(alpha = .55f)).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(CircleShape).clickable { if (playing) player?.pause() else player?.play() }, contentAlignment = Alignment.Center) {
                Ic(if (playing) "pause" else "play", Color.White, size = 18.dp)
            }
            T(Fmtt(scrub?.let { (it * dur).toLong() } ?: pos), chatFont(12f, FontWeight.Medium), Color.White)
            Slider(scrub ?: if (dur > 0) pos / dur.toFloat() else 0f, { scrub = it }, Modifier.weight(1f).padding(horizontal = 6.dp),
                onValueChangeFinished = { scrub?.let { player?.seekTo((it * dur).toLong()) }; scrub = null },
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = .3f)))
            T(Fmtt(dur), chatFont(12f, FontWeight.Medium), Color.White)
            T(if (rate == 1f) "1×" else if (rate == 1.5f) "1.5×" else "2×", chatFont(12.5f, FontWeight.Bold), Color.White,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { rate = if (rate == 1f) 1.5f else if (rate == 1.5f) 2f else 1f; player?.setPlaybackSpeed(rate) }.padding(horizontal = 8.dp, vertical = 6.dp))
            Box(Modifier.size(32.dp).clip(CircleShape).clickable { muted = !muted; player?.volume = if (muted) 0f else 1f }, contentAlignment = Alignment.Center) {
                Ic(if (muted) "bellOff" else "voice", Color.White, size = 17.dp)
            }
        }
    }
}

private fun Fmtt(ms: Long): String { val s = (ms / 1000).toInt().coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }

suspend fun loadBitmap(ctx: Context, url: String): Bitmap? = try {
    val r = ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(url).allowHardware(false).size(2560).build())
    (r as? SuccessResult)?.drawable?.toBitmap()?.copy(Bitmap.Config.ARGB_8888, false)
} catch (_: Exception) { null }

/** Скачать вложение во временную папку (кука — только своему серверу). */
suspend fun downloadAttachment(ctx: Context, repo: Repo, url: String, name: String): File = withContext(Dispatchers.IO) {
    val client = if (repo.api.isOwn(url)) repo.api.client else repo.api.foreignClient
    client.newCall(Request.Builder().url(url).build()).await().use { r ->
        if (!r.isSuccessful) throw IllegalStateException("Сервер не отдал файл (${r.code})")
        val dir = File(ctx.cacheDir, "open").apply { mkdirs() }
        val out = File(dir, name.replace(Regex("[\\\\/:*?\"<>|]"), "_"))
        r.body!!.byteStream().use { i -> out.outputStream().use { o -> i.copyTo(o) } }
        out
    }
}

private suspend fun shareViewItem(ctx: Context, repo: Repo, it: ViewItem) {
    val url = it.url ?: run { repo.toast("В демо нечем поделиться"); return }
    try {
        val f = downloadAttachment(ctx, repo, url, it.name.ifBlank { if (it.video) "video.mp4" else "photo.jpg" })
        shareFile(ctx, f, if (it.video) "video/*" else "image/*")
    } catch (e: Exception) { repo.toast(ru.sguardo.app.data.friendly(e)) }
}

fun shareFile(ctx: Context, f: File, mime: String) {
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Поделиться")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

// ---------------- PDF ----------------

/** PDF внутри приложения: страницы лентой, щипок — зум, «Страница X из Y», «Поделиться» и «Сохранить». */
fun openPdf(ov: ru.sguardo.app.ui.Overlays, a: Attachment) { ov.layer = { PdfViewerV1(a) { ov.layer = null } } }

fun isPdf(a: Attachment?): Boolean = a != null && (a.mime == "application/pdf" || a.name?.lowercase()?.endsWith(".pdf") == true)

@Composable
fun PdfViewerV1(a: Attachment, close: () -> Unit) {
    val ctx = LocalContext.current
    val repo = LocalRepo.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = close)
    val name = a.name ?: "Документ.pdf"
    val file by produceState<Result<File>?>(null, a.url) {
        value = runCatching {
            val url = repo.api.media(a.url) ?: throw IllegalStateException("Файл недоступен")
            if (url.startsWith("file:")) File(java.net.URI(url)) else downloadAttachment(ctx, repo, url, name)
        }
    }
    val renderer = remember(file) { file?.getOrNull()?.let { f -> runCatching { PdfRenderer(ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)) }.getOrNull() } }
    DisposableEffect(renderer) { onDispose { runCatching { renderer?.close() } } }
    val lock = remember { Mutex() }
    val list = rememberLazyListState()
    var scale by remember { mutableFloatStateOf(1f) }
    var off by remember { mutableStateOf(Offset.Zero) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val f = file?.getOrNull() ?: return@rememberLauncherForActivityResult
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri)?.use { o -> f.inputStream().use { it.copyTo(o) } } } }
                .onSuccess { repo.toast("Документ сохранён") }.onFailure { repo.toast("Не получилось сохранить") }
        }
    }
    Box(Modifier.fillMaxSize().background(CP.chatBg)) {
        when {
            renderer != null -> LazyColumn(state = list, modifier = Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { if (scale > 1.05f) { scale = 1f; off = Offset.Zero } else scale = 2.15f })
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val e = awaitPointerEvent()
                            if (e.changes.size > 1 || scale > 1.02f) {
                                scale = (scale * e.calculateZoom()).coerceIn(1f, 5f)
                                off = if (scale > 1.02f) off + e.calculatePan() else Offset.Zero
                                e.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (e.changes.any { it.pressed })
                    }
                }
                .graphicsLayer { scaleX = scale; scaleY = scale; translationX = off.x; translationY = off.y },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 110.dp, bottom = 96.dp, start = 12.dp, end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(renderer.pageCount) { i -> PdfPage(renderer, i, lock) }
            }
            file?.isFailure == true || (file != null && renderer == null) -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Ic("doc", CP.text3, size = 34.dp); Spacer(Modifier.height(10.dp)); T("Не удалось открыть документ", chatFont(15f, FontWeight.Medium), CP.text2)
            }
            else -> androidx.compose.material3.CircularProgressIndicator(Modifier.align(Alignment.Center), color = CP.text2)
        }
        ChatScrimV1(true, 120.dp)
        Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 6.dp).height(44.dp)) {
            Box(Modifier.align(Alignment.CenterStart).size(44.dp).glassV1(CircleShape).clickable(onClick = close), contentAlignment = Alignment.Center) { Ic("x", CP.text, size = 20.dp) }
            Column(Modifier.align(Alignment.Center).padding(horizontal = 60.dp).widthIn(max = 220.dp).height(44.dp).glassV1(RoundedCornerShape(22.dp)).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                T(name, chatFont(14.5f, FontWeight.SemiBold), CP.text, maxLines = 1)
                if (renderer != null) T("Страница ${list.firstVisibleItemIndex + 1} из ${renderer.pageCount}", chatFont(11.5f), CP.text2)
            }
            Box(Modifier.align(Alignment.CenterEnd).size(44.dp).glassV1(CircleShape).clickable { file?.getOrNull()?.let { shareFile(ctx, it, "application/pdf") } }, contentAlignment = Alignment.Center) {
                Ic("ext", CP.text, size = 19.dp)
            }
        }
        if (file?.isSuccess == true) Row(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 12.dp).height(44.dp)
            .glassV1(RoundedCornerShape(22.dp)).clickable { save.launch(name) }.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Ic("save", CP.accent, size = 18.dp); Spacer(Modifier.width(8.dp)); T("Сохранить", chatFont(15f, FontWeight.SemiBold), CP.accent)
        }
    }
}

@Composable
private fun PdfPage(r: PdfRenderer, i: Int, lock: Mutex) {
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(200)
        val bmp by produceState<ImageBitmap?>(null, i, wPx) {
            value = withContext(Dispatchers.IO) {
                lock.withLock {
                    runCatching {
                        r.openPage(i).use { p ->
                            val k = (wPx * 2f) / p.width
                            val b = Bitmap.createBitmap((p.width * k).roundToInt(), (p.height * k).roundToInt(), Bitmap.Config.ARGB_8888)
                            b.eraseColor(android.graphics.Color.WHITE)
                            p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            b.asImageBitmap()
                        }
                    }.getOrNull()
                }
            }
        }
        val ratio = remember(i) { runCatching { kotlinx.coroutines.runBlocking { lock.withLock { r.openPage(i).use { it.width.toFloat() / it.height } } } }.getOrDefault(.707f) }
        Box(Modifier.fillMaxWidth().aspectRatio(ratio).shadowPage().background(Color.White)) {
            bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
        }
    }
}

private fun Modifier.shadowPage(): Modifier = this.shadowCompat(3.dp, RoundedCornerShape(4.dp))

// ---------------- редактор фото ----------------

enum class EdTool(val title: String, val icon: String) { Brush("Кисть", "edit"), Oval("Обвести", "vcirc"), Blur("Замазать", "grid"), Eraser("Ластик", "x") }

class EdStroke(val tool: EdTool, val color: Color, val width: Float, val pts: MutableList<Offset> = mutableListOf())

private val ED_COLORS = listOf(Color.White, Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759), Color(0xFF007AFF), Color.Black)
private val ED_WIDTHS = listOf(.008f, .016f, .03f)

/** Редактор: Кисть · Обвести · Замазать (мозаика) · Ластик, 6 цветов, 3 толщины, «Отменить», «Очистить», «Готово». */
@Composable
fun PhotoEditorV1(src: Bitmap, onCancel: () -> Unit, onDone: (Bitmap) -> Unit) {
    BackHandler(onBack = onCancel)
    val img = remember(src) { src.asImageBitmap() }
    val mosaic = remember(src) {
        val k = 28f / maxOf(src.width, src.height)
        Bitmap.createScaledBitmap(src, (src.width * k).roundToInt().coerceAtLeast(1), (src.height * k).roundToInt().coerceAtLeast(1), false).asImageBitmap()
    }
    var tool by remember { mutableStateOf(EdTool.Brush) }
    var color by remember { mutableStateOf(ED_COLORS[1]) }
    var wIdx by remember { mutableStateOf(1) }
    val strokes = remember { mutableStateListOf<EdStroke>() }
    var tick by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            T("Отмена", chatFont(16f, FontWeight.Medium), Color.White, modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onCancel).padding(horizontal = 12.dp, vertical = 10.dp))
            Spacer(Modifier.weight(1f))
            DarkCircle("refresh", "Отменить") { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }
            Spacer(Modifier.width(8.dp))
            T("Очистить", chatFont(15f, FontWeight.Medium), Color.White.copy(alpha = if (strokes.isEmpty()) .45f else 1f),
                modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable { strokes.clear() }.padding(horizontal = 10.dp, vertical = 10.dp))
            Spacer(Modifier.width(6.dp))
            T("Готово", chatFont(16f, FontWeight.SemiBold), Color.White, modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xFF134A4F)).clickable {
                onDone(if (strokes.isEmpty()) src else renderEdited(src, img, mosaic, strokes))
            }.padding(horizontal = 16.dp, vertical = 10.dp))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            val density = LocalDensity.current
            val bw = with(density) { maxWidth.toPx() }; val bh = with(density) { maxHeight.toPx() }
            val k = minOf(bw / src.width, bh / src.height)
            val w = src.width * k; val h = src.height * k
            Canvas(Modifier.size(with(density) { w.toDp() }, with(density) { h.toDp() })
                .pointerInput(tool, color, wIdx) {
                    detectDragGestures(
                        onDragStart = { p -> strokes.add(EdStroke(tool, color, ED_WIDTHS[wIdx], mutableListOf(Offset(p.x / size.width, p.y / size.height)))); tick++ },
                        onDrag = { ch, _ -> strokes.lastOrNull()?.pts?.add(Offset(ch.position.x / size.width, ch.position.y / size.height)); tick++ })
                }
                .pointerInput(tool, color, wIdx) {
                    detectTapGestures { p -> strokes.add(EdStroke(tool, color, ED_WIDTHS[wIdx], mutableListOf(Offset(p.x / size.width, p.y / size.height)))); tick++ }
                }) {
                tick.let { }
                drawEdited(img, mosaic, strokes)
            }
        }
        if (tool == EdTool.Brush || tool == EdTool.Oval) Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.Center) {
            ED_COLORS.forEach { c ->
                Box(Modifier.padding(horizontal = 6.dp).size(34.dp).border(if (c == color) 2.5.dp else 0.dp, Color.White, CircleShape).padding(4.dp).clip(CircleShape).background(c)
                    .border(1.dp, Color.White.copy(alpha = .35f), CircleShape).clickable { color = c })
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.Center) {
            ED_WIDTHS.indices.forEach { i ->
                Box(Modifier.padding(horizontal = 8.dp).size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = if (wIdx == i) .22f else 0f)).clickable { wIdx = i },
                    contentAlignment = Alignment.Center) { Box(Modifier.size((6 + i * 6).dp).clip(CircleShape).background(Color.White)) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp).clip(RoundedCornerShape(30.dp)).background(Color.White.copy(alpha = .12f)).padding(4.dp)) {
            EdTool.values().forEach { t ->
                Column(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(26.dp)).background(if (tool == t) Color.White else Color.Transparent).clickable { tool = t },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Ic(t.icon, if (tool == t) Color(0xFF1C1C1E) else Color.White, size = 18.dp)
                    T(t.title, chatFont(11.5f, FontWeight.Medium), if (tool == t) Color(0xFF1C1C1E) else Color.White)
                }
            }
        }
    }
}

private fun strokePath(pts: List<Offset>, w: Float, h: Float): Path = Path().apply {
    val f = pts.firstOrNull() ?: return@apply
    moveTo(f.x * w, f.y * h)
    if (pts.size == 1) lineTo(f.x * w + .5f, f.y * h)
    pts.drop(1).forEach { lineTo(it.x * w, it.y * h) }
}

/** Рисует фото и все штрихи в текущем размере холста (и на экране, и при экспорте). */
private fun DrawScope.drawEdited(img: ImageBitmap, mosaic: ImageBitmap, strokes: List<EdStroke>) {
    val w = size.width; val h = size.height
    val dst = IntSize(w.roundToInt(), h.roundToInt())
    drawImage(img, dstSize = dst)
    strokes.forEach { s ->
        val lw = maxOf(2f, s.width * w)
        when (s.tool) {
            EdTool.Brush -> drawPath(strokePath(s.pts, w, h), s.color, style = Stroke(lw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            EdTool.Oval -> {
                val a = s.pts.first(); val b = s.pts.last()
                drawOval(s.color, Offset(minOf(a.x, b.x) * w, minOf(a.y, b.y) * h), Size(abs(b.x - a.x) * w, abs(b.y - a.y) * h), style = Stroke(lw, cap = StrokeCap.Round))
            }
            EdTool.Blur, EdTool.Eraser -> drawIntoCanvas { c ->
                // маска штриха, в неё — мозаика (Замазать) или исходное фото (Ластик)
                c.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, w, h), Paint())
                drawPath(strokePath(s.pts, w, h), Color.White, style = Stroke(lw * if (s.tool == EdTool.Blur) 3.2f else 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawImage(if (s.tool == EdTool.Blur) mosaic else img, dstSize = dst, blendMode = BlendMode.SrcIn, filterQuality = if (s.tool == EdTool.Blur) FilterQuality.None else FilterQuality.Low)
                c.restore()
            }
        }
    }
}

private fun renderEdited(src: Bitmap, img: ImageBitmap, mosaic: ImageBitmap, strokes: List<EdStroke>): Bitmap {
    val out = androidx.compose.ui.graphics.ImageBitmap(src.width, src.height)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(out), Size(src.width.toFloat(), src.height.toFloat())) {
        drawEdited(img, mosaic, strokes)
    }
    return out.asAndroidBitmap()
}
