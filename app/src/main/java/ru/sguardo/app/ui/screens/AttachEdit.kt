package ru.sguardo.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.sguardo.app.ui.Ic
import ru.sguardo.app.ui.T
import ru.sguardo.app.ui.theme.Sg
import ru.sguardo.app.ui.theme.body
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Форматы кадра видео: оригинал, квадрат, 9:16, 16:9, 4:5. */
val VIDEO_ASPECTS: List<Pair<String, Float?>> = listOf("Оригинал" to null, "Квадрат" to 1f, "9:16" to 9f / 16f, "16:9" to 16f / 9f, "4:5" to 4f / 5f)
private val RES_STEPS = listOf(240, 360, 480, 720, 1080)
private val RES_BITS = mapOf(1080 to 4_500_000.0, 720 to 2_500_000.0, 480 to 1_200_000.0, 360 to 800_000.0, 240 to 450_000.0)
private val DRAW_COLORS = listOf(Color.White, Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759), Color(0xFF007AFF), Color.Black)

/**
 * Видео в предпросмотре, как в Telegram: просмотр по кругу внутри выбранного отрезка, обрезка по длине (полоска кадров),
 * формат кадра, рисование поверх и стеклянный ползунок разрешения 1080…240 с примерным размером файла.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoEditPane(file: File, edit: VEdit, onEdit: (VEdit) -> Unit, active: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var info by remember(file) { mutableStateOf<Triple<Int, Int, Long>?>(null) }
    LaunchedEffect(file) { info = withContext(Dispatchers.IO) { VideoCompress.info(file) } }
    val player = remember(file) {
        ExoPlayer.Builder(ctx).build().apply { setMediaItem(MediaItem.fromUri(Uri.fromFile(file))); prepare(); volume = 1f }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(active) { player.playWhenReady = active }
    var pos by remember { mutableLongStateOf(0L) }
    val dur = info?.third ?: 0L
    // по кругу внутри отрезка
    LaunchedEffect(player, edit.startMs, edit.endMs, dur) {
        if (edit.startMs > 0) player.seekTo(edit.startMs)
        while (true) {
            val p = player.currentPosition
            val end = edit.endMs ?: dur
            if (dur > 0 && (p >= end - 30 || p < edit.startMs - 200)) player.seekTo(edit.startMs)
            pos = p
            delay(50)
        }
    }
    var drawing by remember { mutableStateOf(false) }
    val w = info?.first ?: 16; val h = info?.second ?: 9
    val ratio = edit.aspect ?: (w.toFloat() / h)

    Column(modifier) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 1f).clip(RoundedCornerShape(4.dp))) {
                AndroidView({ c -> PlayerView(c).apply { useController = false; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM; this.player = player } },
                    Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { if (!drawing) player.playWhenReady = !player.playWhenReady } })
                if (drawing) DrawLayer(onCancel = { drawing = false }) { f -> drawing = false; onEdit(edit.copy(drawing = f)) }
                else edit.drawing?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
            }
        }
        if (!drawing && info != null) {
            Spacer(Modifier.height(10.dp))
            TrimStrip(file, dur, edit.startMs, edit.endMs ?: dur, pos) { s, e -> onEdit(edit.copy(startMs = s, endMs = if (e >= dur - 50) null else e)) }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                var aspectMenu by remember { mutableStateOf(false) }
                Box {
                    GlassChip("crop", VIDEO_ASPECTS.firstOrNull { it.second == edit.aspect }?.first ?: "Формат") { aspectMenu = true }
                    androidx.compose.material3.DropdownMenu(aspectMenu, { aspectMenu = false }) {
                        VIDEO_ASPECTS.forEach { (t, a) ->
                            androidx.compose.material3.DropdownMenuItem(text = { T(if (a == edit.aspect) "✓ $t" else t, body(15f)) },
                                onClick = { aspectMenu = false; onEdit(edit.copy(aspect = a, drawing = null)) })
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                GlassChip("brush", "Рисовать") { player.playWhenReady = false; drawing = true }
                Spacer(Modifier.width(8.dp))
                val short = min(w, h)
                val steps = RES_STEPS.filter { it <= short + 1 }.ifEmpty { listOf(240) }
                ResolutionSliderV(steps, edit.shortSide ?: autoSide(steps, dur), max(500L, (edit.endMs ?: dur) - edit.startMs), Modifier.weight(1f)) { onEdit(edit.copy(shortSide = it)) }
            }
        }
    }
}

/** Без выбора — как при обычной отправке (~720p, длинное меньше). */
private fun autoSide(steps: List<Int>, durMs: Long): Int {
    val fits = 140.0 * 1024 * 1024 * 8 / max(1.0, durMs / 1000.0) - 128_000
    val target = if (fits < 550_000) 360 else if (fits < 1_100_000) 480 else 720
    return steps.lastOrNull { it <= target } ?: steps.first()
}

@Composable
fun GlassChip(icon: String, title: String, on: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (on) Sg.c.primary else Color.White.copy(alpha = .16f))
        .border(0.5.dp, Color.White.copy(alpha = .28f), RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Ic(icon, if (on) Sg.c.onPrimary else Color.White, size = 16.dp); Spacer(Modifier.width(6.dp))
        T(title, body(13.5f, FontWeight.SemiBold), if (on) Sg.c.onPrimary else Color.White, maxLines = 1)
    }
}

/** Полоска кадров с ручками для обрезки по длине. */
@Composable
private fun TrimStrip(file: File, dur: Long, start: Long, end: Long, pos: Long, onChange: (Long, Long) -> Unit) {
    val frames = remember(file) { mutableStateListOf<ImageBitmap>() }
    LaunchedEffect(file, dur) {
        if (dur <= 0 || frames.isNotEmpty()) return@LaunchedEffect
        val list = withContext(Dispatchers.IO) {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(file.absolutePath)
                (0 until 8).mapNotNull { i -> r.getFrameAtTime(dur * 1000 * (2 * i + 1) / 16, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { b -> Bitmap.createScaledBitmap(b, 120, max(1, 120 * b.height / max(1, b.width)), true).asImageBitmap() } }
            } catch (_: Exception) { emptyList() } finally { try { r.release() } catch (_: Exception) {} }
        }
        frames.addAll(list)
    }
    val density = LocalDensity.current
    // жест живёт дольше одной перерисовки: берём свежие значения, а не те, что были при его запуске
    val startNow by rememberUpdatedState(start)
    val endNow by rememberUpdatedState(end)
    val change by rememberUpdatedState(onChange)
    BoxWithConstraints(Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 12.dp)) {
        val handle = 16.dp
        val wPx = with(density) { (maxWidth - handle * 2).toPx() }
        val hPx = with(density) { handle.toPx() }
        fun x(t: Long) = hPx + wPx * (t.toFloat() / max(1L, dur))
        fun t(x: Float) = (((x - hPx) / wPx) * dur).toLong().coerceIn(0L, dur)
        val minLen = min(1000L, dur)
        Row(Modifier.fillMaxSize().padding(horizontal = handle, vertical = 3.dp).clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = .1f))) {
            frames.forEach { Image(it, null, Modifier.weight(1f).fillMaxHeight(), contentScale = ContentScale.Crop) }
        }
        Canvas(Modifier.fillMaxSize()) {
            val x0 = x(start); val x1 = x(end)
            drawRect(Color.Black.copy(alpha = .6f), Offset(hPx, 3f), Size(max(0f, x0 - hPx), size.height - 6f))
            drawRect(Color.Black.copy(alpha = .6f), Offset(x1, 3f), Size(max(0f, hPx + wPx - x1), size.height - 6f))
            drawRoundRect(Color.White, Offset(x0 - hPx, 0f), Size(x1 - x0 + hPx * 2, size.height), androidx.compose.ui.geometry.CornerRadius(14f), style = Stroke(6f))
            drawRect(Color.White, Offset(x0 - hPx, 0f), Size(hPx, size.height))
            drawRect(Color.White, Offset(x1, 0f), Size(hPx, size.height))
            val px = x(pos.coerceIn(start, end))
            drawRect(Color.White, Offset(px - 2f, 0f), Size(4f, size.height))
        }
        // ручки: ближняя к пальцу двигается
        Box(Modifier.fillMaxSize().pointerInput(dur) {
            var which = 0
            detectHorizontalDragGestures(onDragStart = { o -> which = if (abs(o.x - x(startNow)) < abs(o.x - x(endNow))) 0 else 1 }) { ch, _ ->
                val tt = t(ch.position.x)
                if (which == 0) change(min(tt, endNow - minLen).coerceAtLeast(0L), endNow) else change(startNow, max(tt, startNow + minLen).coerceAtMost(dur))
            }
        })
        T(ru.sguardo.app.data.Fmt.dur(((end - start) / 1000).toInt()), body(11f, FontWeight.SemiBold), Color.White,
            modifier = Modifier.align(Alignment.TopEnd).offset(y = (-18).dp).background(Color.Black.copy(alpha = .5f), RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 1.dp))
    }
}

/** Стеклянный ползунок разрешения: 1080 / 720 / 480 / 360 / 240 и примерный размер. */
@Composable
private fun ResolutionSliderV(steps: List<Int>, value: Int, durMs: Long, modifier: Modifier, onChange: (Int) -> Unit) {
    val idx = steps.indexOf(value).takeIf { it >= 0 } ?: steps.indexOfLast { it <= value }.coerceAtLeast(0)
    val valueNow by rememberUpdatedState(value)
    val pickNow by rememberUpdatedState(onChange)
    val mb = max(1, (((RES_BITS[steps[idx]] ?: 2_500_000.0) + 128_000) * durMs / 1000.0 / 8 / 1_000_000).roundToInt())
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = .14f)).border(0.5.dp, Color.White.copy(alpha = .28f), RoundedCornerShape(18.dp))
        .padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth()) {
            T("${steps[idx]}p", body(13f, FontWeight.Bold), Color.White); Spacer(Modifier.weight(1f)); T("≈ $mb МБ", body(12f), Color.White.copy(alpha = .7f))
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(28.dp).pointerInput(steps) {
            detectTapGestures { o ->
                val n = max(1, steps.size - 1)
                val i = (((o.x - 14.dp.toPx()) / (size.width - 28.dp.toPx())) * n).roundToInt().coerceIn(0, steps.size - 1)
                if (steps[i] != valueNow) pickNow(steps[i])
            }
        }.pointerInput(steps) {
            detectHorizontalDragGestures { ch, _ ->
                val n = max(1, steps.size - 1)
                val i = (((ch.position.x - 14.dp.toPx()) / (size.width - 28.dp.toPx())) * n).roundToInt().coerceIn(0, steps.size - 1)
                if (steps[i] != valueNow) pickNow(steps[i])
            }
        }) {
            val n = max(1, steps.size - 1)
            val trackW = maxWidth - 28.dp
            Box(Modifier.align(Alignment.CenterStart).padding(horizontal = 14.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = .2f)))
            Box(Modifier.align(Alignment.CenterStart).offset(x = 14.dp).width(trackW * idx / n).height(6.dp).clip(CircleShape).background(Sg.c.primary))
            Box(Modifier.align(Alignment.CenterStart).offset(x = trackW * idx / n).size(28.dp).clip(CircleShape)
                .background(Color.White.copy(alpha = .35f)).border(1.dp, Color.White.copy(alpha = .8f), CircleShape))
        }
    }
}

/** Рисование поверх кадра: цвета, «Очистить», «Готово» → прозрачный PNG в размере кадра. */
@Composable
private fun DrawLayer(onCancel: () -> Unit, onDone: (File?) -> Unit) {
    val ctx = LocalContext.current
    val strokes = remember { mutableStateListOf<Pair<Color, List<Offset>>>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var color by remember { mutableStateOf(DRAW_COLORS[1]) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize().onSizeChanged { box = it }) {
        Canvas(Modifier.fillMaxSize().pointerInput(color) {
            detectDragGestures(onDragStart = { current = listOf(it) }, onDragEnd = { strokes += color to current; current = emptyList() }) { change, _ -> current = current + change.position }
        }) {
            fun path(pts: List<Offset>) = Path().apply { pts.firstOrNull()?.let { moveTo(it.x, it.y) }; pts.drop(1).forEach { lineTo(it.x, it.y) } }
            strokes.forEach { (c, pts) -> drawPath(path(pts), c, style = Stroke(12f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
            if (current.isNotEmpty()) drawPath(path(current), color, style = Stroke(12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DRAW_COLORS.forEach { c ->
                    Box(Modifier.size(26.dp).clip(CircleShape).background(c).border(if (c == color) 3.dp else 1.dp, Color.White, CircleShape).clickable { color = c })
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip("x", "Отмена", onClick = onCancel)
                GlassChip("refresh", "Очистить") { strokes.clear() }
                GlassChip("check", "Готово", on = true) {
                    val list = strokes.toList(); val size = box
                    scope.launch {
                        val f = withContext(Dispatchers.IO) {
                            if (list.isEmpty() || size.width <= 0 || size.height <= 0) null else {
                                val bmp = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
                                val cv = android.graphics.Canvas(bmp)
                                list.forEach { (c, pts) ->
                                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = c.toArgb(); style = Paint.Style.STROKE; strokeWidth = 12f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                                    val path = android.graphics.Path(); pts.firstOrNull()?.let { path.moveTo(it.x, it.y) }; pts.drop(1).forEach { path.lineTo(it.x, it.y) }
                                    cv.drawPath(path, p)
                                }
                                File(ctx.cacheDir, "draw-${System.nanoTime()}.png").also { out -> out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
                            }
                        }
                        onDone(f)
                    }
                }
            }
        }
    }
}

/** Обрезка фото: рамка с ручками по углам, форматы и поворот на 90°. */
@Composable
fun CropEditorV(src: Bitmap, onCancel: () -> Unit, onDone: (Bitmap) -> Unit) {
    var bmp by remember { mutableStateOf(src) }
    var r by remember { mutableStateOf(Rect(0f, 0f, 1f, 1f)) }
    var aspect by remember { mutableStateOf<Float?>(null) }
    val presets = listOf<Pair<String, Float?>>("Свободно" to null, "Оригинал" to -1f, "1:1" to 1f, "4:3" to 4f / 3f, "3:4" to 3f / 4f, "16:9" to 16f / 9f, "9:16" to 9f / 16f)
    fun real(a: Float) = if (a == -1f) bmp.width.toFloat() / bmp.height else a
    fun applyAspect(a: Float?) {
        aspect = a
        if (a == null) return
        val ratio = real(a) * bmp.height / bmp.width // ширина/высота в долях
        var w = 1f; var h = w / ratio
        if (h > 1f) { h = 1f; w = ratio }
        r = Rect((1 - w) / 2, (1 - h) / 2, (1 + w) / 2, (1 + h) / 2)
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Отмена", body(16f, FontWeight.SemiBold), Color.White, modifier = Modifier.clickable(onClick = onCancel).padding(8.dp))
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = .16f)).clickable {
                    bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(-90f) }, true)
                    r = Rect(0f, 0f, 1f, 1f); aspect?.let { applyAspect(it) }
                }, contentAlignment = Alignment.Center) { Ic("rotate", Color.White, size = 20.dp) }
                Spacer(Modifier.weight(1f))
                T("Готово", body(16f, FontWeight.Bold), Sg.c.primary, modifier = Modifier.clickable {
                    val x = (r.left * bmp.width).roundToInt().coerceIn(0, bmp.width - 1); val y = (r.top * bmp.height).roundToInt().coerceIn(0, bmp.height - 1)
                    val w = (r.width * bmp.width).roundToInt().coerceIn(1, bmp.width - x); val h = (r.height * bmp.height).roundToInt().coerceIn(1, bmp.height - y)
                    onDone(Bitmap.createBitmap(bmp, x, y, w, h))
                }.padding(8.dp))
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(20.dp)) {
                val density = LocalDensity.current
                val cw = with(density) { maxWidth.toPx() }; val ch = with(density) { maxHeight.toPx() }
                val k = min(cw / bmp.width, ch / bmp.height)
                val fw = bmp.width * k; val fh = bmp.height * k
                val fx = (cw - fw) / 2; val fy = (ch - fh) / 2
                val img = remember(bmp) { bmp.asImageBitmap() }
                Canvas(Modifier.fillMaxSize().pointerInput(bmp, aspect) {
                    var mode = -1 // 0..3 угол, 4 — двигаем рамку
                    var start = r
                    var startPt = Offset.Zero
                    detectDragGestures(onDragStart = { o ->
                        start = r; startPt = o
                        val corners = listOf(Offset(fx + r.left * fw, fy + r.top * fh), Offset(fx + r.right * fw, fy + r.top * fh), Offset(fx + r.left * fw, fy + r.bottom * fh), Offset(fx + r.right * fw, fy + r.bottom * fh))
                        val near = corners.indexOfFirst { (it - o).getDistance() < 60f }
                        mode = if (near >= 0) near else 4
                    }) { change, _ ->
                        val p = change.position
                        val nx = ((p.x - fx) / fw).coerceIn(0f, 1f); val ny = ((p.y - fy) / fh).coerceIn(0f, 1f)
                        if (mode == 4) {
                            val dx = (p.x - startPt.x) / fw; val dy = (p.y - startPt.y) / fh
                            val l = (start.left + dx).coerceIn(0f, 1f - start.width); val t = (start.top + dy).coerceIn(0f, 1f - start.height)
                            r = Rect(l, t, l + start.width, t + start.height)
                        } else {
                            val fixX = if (mode % 2 == 0) start.right else start.left
                            val fixY = if (mode < 2) start.bottom else start.top
                            var w = max(0.08f, abs(nx - fixX)); var h = max(0.08f, abs(ny - fixY))
                            aspect?.let { a ->
                                val ratio = real(a) * bmp.height / bmp.width
                                h = w / ratio
                                val maxH = if (mode < 2) fixY else 1f - fixY
                                if (h > maxH) { h = maxH; w = h * ratio }
                            }
                            val l = if (mode % 2 == 0) fixX - w else fixX
                            val t = if (mode < 2) fixY - h else fixY
                            r = Rect(l.coerceAtLeast(0f), t.coerceAtLeast(0f), (l + w).coerceAtMost(1f), (t + h).coerceAtMost(1f))
                        }
                    }
                }) {
                    drawImage(img, dstOffset = IntOffset(fx.toInt(), fy.toInt()), dstSize = IntSize(fw.toInt(), fh.toInt()))
                    val box = Rect(fx + r.left * fw, fy + r.top * fh, fx + r.right * fw, fy + r.bottom * fh)
                    val dim = Path().apply { fillType = PathFillType.EvenOdd; addRect(Rect(0f, 0f, size.width, size.height)); addRect(box) }
                    drawPath(dim, Color.Black.copy(alpha = .55f))
                    for (i in 1..2) {
                        val gx = box.left + box.width * i / 3; val gy = box.top + box.height * i / 3
                        drawLine(Color.White.copy(alpha = .45f), Offset(gx, box.top), Offset(gx, box.bottom), 1.5f)
                        drawLine(Color.White.copy(alpha = .45f), Offset(box.left, gy), Offset(box.right, gy), 1.5f)
                    }
                    drawRect(Color.White, box.topLeft, box.size, style = Stroke(3f))
                    listOf(box.topLeft, box.topRight, box.bottomLeft, box.bottomRight).forEach { drawCircle(Color.White, 14f, it) }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { (t, a) -> GlassChip("crop", t, on = aspect == a) { applyAspect(a) } }
            }
        }
    }
}
