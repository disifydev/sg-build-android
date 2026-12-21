package ru.sguardo.app.ui.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.sguardo.app.data.Repo
import ru.sguardo.app.ui.Ic
import ru.sguardo.app.ui.LocalOv
import ru.sguardo.app.ui.LocalPerms
import ru.sguardo.app.ui.LocalRepo
import ru.sguardo.app.ui.SheetTitle
import ru.sguardo.app.ui.T
import ru.sguardo.app.ui.theme.Sg
import ru.sguardo.app.ui.theme.body
import java.io.File

/** Фото или видео в сетке вложений; demo — номер картинки в демо. */
data class GItem(val uri: Uri?, val video: Boolean, val dur: Long, val demo: Int? = null) { val key get() = uri?.toString() ?: "demo:$demo" }

/** Альбом галереи: «Недавние», «Избранное», «Видео» или папка телефона (Камера, Скриншоты…). */
data class GAlbum(val title: String, val bucket: String? = null, val videos: Boolean = false, val favorites: Boolean = false)

/** Альбомы как в Telegram — переключаются внутри приложения. */
fun loadAlbums(ctx: Context): List<GAlbum> {
    val out = mutableListOf(GAlbum("Недавние"))
    if (Build.VERSION.SDK_INT >= 30) out += GAlbum("Избранное", favorites = true)
    out += GAlbum("Видео", videos = true)
    try {
        val proj = arrayOf(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        val seen = LinkedHashSet<String>()
        ctx.contentResolver.query(MediaStore.Files.getContentUri("external"), proj,
            "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (${MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE}, ${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO})",
            null, "${MediaStore.Files.FileColumns.DATE_ADDED} DESC")?.use { c ->
            while (c.moveToNext() && seen.size < 30) c.getString(0)?.let { seen += it }
        }
        seen.forEach { b -> out += GAlbum(when (b) { "Camera" -> "Камера"; "Screenshots" -> "Снимки экрана"; "Download" -> "Загрузки"; else -> b }, bucket = b) }
    } catch (_: Exception) {}
    return out
}

/** Последние фото и видео телефона (как лента в «Вложениях» Telegram); album — фильтр по альбому. */
fun loadRecent(ctx: Context, limit: Int = 300, album: GAlbum? = null): List<GItem> = try {
    val base = MediaStore.Files.getContentUri("external")
    val proj = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.MEDIA_TYPE, MediaStore.Video.VideoColumns.DURATION)
    var sel = if (album?.videos == true) "${MediaStore.Files.FileColumns.MEDIA_TYPE} = ${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO}"
        else "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (${MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE}, ${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO})"
    album?.bucket?.let { b -> sel += " AND ${MediaStore.Images.Media.BUCKET_DISPLAY_NAME} = '${b.replace("'", "''")}'" }
    if (album?.favorites == true && Build.VERSION.SDK_INT >= 30) sel += " AND ${MediaStore.MediaColumns.IS_FAVORITE} = 1"
    val order = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
    val cursor = if (Build.VERSION.SDK_INT >= 30) ctx.contentResolver.query(base, proj, Bundle().apply {
        putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, sel)
        putString(android.content.ContentResolver.QUERY_ARG_SQL_SORT_ORDER, order)
        putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, limit)
    }, null) else ctx.contentResolver.query(base, proj, sel, null, "$order LIMIT $limit")
    val out = ArrayList<GItem>()
    cursor?.use { c ->
        while (c.moveToNext()) {
            val id = c.getLong(0); val video = c.getInt(1) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
            val uri = ContentUris.withAppendedId(if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            out += GItem(uri, video, if (video) c.getLong(2) else 0L)
        }
    }
    out
} catch (_: Exception) { emptyList() }

private suspend fun toPrep(ctx: Context, l: List<GItem>): List<PrepItem> = withContext(Dispatchers.IO) {
    l.mapNotNull { g -> if (g.demo != null) PrepItem(null, "demo:${g.demo}", "image/jpeg") else g.uri?.let { u -> copyToCache(ctx, u)?.let { (f, n, m) -> PrepItem(f, n, m) } } }
}

/**
 * Лист «Вложения» как в Telegram: сверху сетка — плитка камеры и последние фото и видео с кружками выбора (номер по порядку).
 * Нажатие на фото открывает подготовку, нажатие на кружок выбирает. Когда что-то выбрано, внизу подпись и «Отправить» со счётчиком,
 * иначе круглые кнопки «Галерея», «Файл», «Оплата», «Шаблон».
 */
@Composable
fun ColumnScope.AttachSheet(convId: String, onTemplate: () -> Unit, onText: (String) -> Unit = {}, start: String = "gallery") {
    val repo = LocalRepo.current; val ov = LocalOv.current; val perms = LocalPerms.current; val ctx = LocalContext.current
    val demo = repo.demo.value
    var allowed by remember { mutableStateOf(demo || perms.hasGallery()) }
    var media by remember { mutableStateOf<List<GItem>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    val picked = remember { mutableStateListOf<GItem>() }
    var caption by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(if (start == "camera") "gallery" else start) }
    var albums by remember { mutableStateOf<List<GAlbum>>(emptyList()) }
    var album by remember { mutableStateOf<GAlbum?>(null) }
    var albumMenu by remember { mutableStateOf(false) }
    var camMenu by remember { mutableStateOf(false) }
    var sendMenu by remember { mutableStateOf(false) }
    var opts by remember { mutableStateOf(SendOpts()) }
    val grid = rememberLazyGridState()
    LaunchedEffect(allowed, reload, album) {
        media = if (demo) GAL.indices.map { GItem(null, false, 0, it) } else if (allowed) withContext(Dispatchers.IO) { loadRecent(ctx, album = album) } else emptyList()
        if (allowed && !demo && albums.isEmpty()) albums = withContext(Dispatchers.IO) { loadAlbums(ctx) }
    }
    val openPrep: (List<GItem>, GItem?) -> Unit = { sel, first ->
        val l = if (sel.isEmpty()) listOfNotNull(first) else (listOfNotNull(first?.takeIf { it !in sel }) + sel)
        repo.scope.launch {
            val items = toPrep(ctx, l)
            if (items.isEmpty()) repo.toast("Не получилось прочитать файл") else { ov.closeSheet(); openMediaPrep(ov, convId, items, caption = caption) }
        }
    }
    // шапка как в Telegram: крестик слева, название по центру
    Box(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Sg.c.cHigh).clickable { ov.closeSheet() }, contentAlignment = Alignment.Center) { Ic("x", Sg.c.fg, size = 18.dp) }
        // по центру: альбом (переключается тут же, без системного окна) или «Выбрано: N» — тап открывает выбранное
        Box(Modifier.align(Alignment.Center)) {
            AnimatedContent(when (tab) { "file" -> "Файл"; "tpl" -> "Шаблоны"; "pay" -> "Оплата"; else -> if (picked.isEmpty()) (album?.title ?: "Недавние") + if (albums.size > 1) " ▾" else "" else "Выбрано: ${picked.size} ›" },
                Modifier.clip(RoundedCornerShape(16.dp)).clickable {
                    if (tab != "gallery") return@clickable
                    if (picked.isNotEmpty()) openPrep(picked.toList(), null) else if (albums.size > 1) albumMenu = true
                }.padding(horizontal = 10.dp, vertical = 6.dp), label = "ttl") { t ->
                T(t, body(17f, FontWeight.SemiBold))
            }
            androidx.compose.material3.DropdownMenu(albumMenu, { albumMenu = false }) {
                albums.forEach { a ->
                    androidx.compose.material3.DropdownMenuItem(text = { T(if (a == (album ?: albums.first())) "✓ ${a.title}" else a.title, body(15f)) },
                        onClick = { albumMenu = false; album = a })
                }
            }
        }
    }
    val pickFromPhone: (Boolean) -> Unit = { asFiles ->
        perms.pickImages { uris -> if (uris.isNotEmpty()) { ov.closeSheet(); repo.scope.launch {
            val items = withContext(Dispatchers.IO) { prepFromUris(ctx, uris) }
            if (items.isEmpty()) repo.toast("Не получилось прочитать файл") else openMediaPrep(ov, convId, items, files = asFiles)
        } } }
    }
    val pickDocs: () -> Unit = {
        if (demo) { ov.closeSheet(); openMediaPrep(ov, convId, listOf(PrepItem(null, "Счёт_27_ноября.pdf", "application/pdf")), files = true) }
        else perms.pickFiles { uris -> if (uris.isNotEmpty()) { ov.closeSheet(); repo.scope.launch {
            val items = withContext(Dispatchers.IO) { prepFromUris(ctx, uris) }
            if (items.isEmpty()) repo.toast("Не получилось прочитать файл") else openMediaPrep(ov, convId, items, files = true)
        } } }
    }
    // смена вкладок с анимацией (сдвиг в сторону вкладки и проявление)
    val order = listOf("gallery", "file", "pay", "tpl")
    AnimatedContent(tab, transitionSpec = {
        val dir = if (order.indexOf(targetState) > order.indexOf(initialState)) 1 else -1
        (fadeIn(tween(200)) + androidx.compose.animation.slideInHorizontally(tween(240)) { it / 6 * dir }) togetherWith
            (fadeOut(tween(140)) + androidx.compose.animation.slideOutHorizontally(tween(200)) { -it / 6 * dir })
    }, label = "attTab") { tab ->
    if (tab == "pay") Column(Modifier.fillMaxWidth().height(330.dp).verticalScroll(rememberScrollState())) {
        // оплата внутри листа: вкладки снизу остаются, можно вернуться к галерее или файлам
        val c = repo.conv(convId)
        if (c == null) T("Чат не найден", body(14f), Sg.c.muted) else PaySheet(c.contactId, "paid", title = "Записать оплату", lockClient = true)
    } else if (tab == "file") Column(Modifier.fillMaxWidth().height(330.dp).verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Sg.c.cHigh)) {
            FileRow("image", "Выбрать из галереи", "фото и видео без сжатия") { if (demo) repo.toast("В демо галерея не открывается") else pickFromPhone(true) }
            androidx.compose.material3.HorizontalDivider(color = Sg.c.hair, modifier = Modifier.padding(start = 56.dp))
            FileRow("file", "Выбрать из файлов", "документы, PDF, таблицы") { pickDocs() }
            androidx.compose.material3.HorizontalDivider(color = Sg.c.hair, modifier = Modifier.padding(start = 56.dp))
            FileRow("camera", "Сфотографировать документ", "снимок уйдёт файлом") {
                if (demo) repo.toast("В демо камера не открывается")
                else perms.takePhoto { f -> if (f != null) { ov.closeSheet(); openMediaPrep(ov, convId, listOf(PrepItem(f, f.name, "image/jpeg")), files = true) } }
            }
        }
        // недавно отправленные файлы под рукой: касание отправляет файл ещё раз в этот чат
        val recent = remember { repo.state.value.conversations.flatMap { c -> c.messages.filter { it.isOut }.flatMap { it.attachments.orEmpty() } }
            .filter { it.kind == "file" && it.mediaId != null }.distinctBy { it.name ?: it.mediaId }.take(8) }
        if (recent.isNotEmpty()) {
            T("Недавно отправленные", body(13f, FontWeight.Medium), Sg.c.muted, modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 6.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Sg.c.cHigh)) {
                recent.forEachIndexed { i, a ->
                    if (i > 0) androidx.compose.material3.HorizontalDivider(color = Sg.c.hair, modifier = Modifier.padding(start = 56.dp))
                    FileRow("file", a.name ?: "Файл", "отправить в этот чат") { ov.closeSheet(); repo.send(convId, "", attachments = listOf(a)) }
                }
            }
        }
    } else if (tab == "tpl") Column(Modifier.fillMaxWidth().height(330.dp).clip(RoundedCornerShape(18.dp)).background(Sg.c.cHigh).verticalScroll(rememberScrollState())) {
        val tpls = repo.state.value.templates
        if (tpls.isEmpty()) Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { T("Шаблонов пока нет: их добавляют в кабинете на сайте", body(14f), Sg.c.muted, align = androidx.compose.ui.text.style.TextAlign.Center) }
        tpls.forEachIndexed { i, t ->
            if (i > 0) androidx.compose.material3.HorizontalDivider(color = Sg.c.hair, modifier = Modifier.padding(start = 16.dp))
            Column(Modifier.fillMaxWidth().clickable { ov.closeSheet(); onText(t.text) }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                T(t.text, body(15f), maxLines = 3)
            }
        }
    } else LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxWidth().height(if (allowed && media.isEmpty() && !demo) 130.dp else 330.dp).clip(RoundedCornerShape(16.dp))
        // выбор проведением пальца вбок по сетке, как в Telegram: отмечаем всё от первой клетки до текущей
        .pointerInput(media) {
            var startIdx = -1; var add = true; var base = emptyList<GItem>()
            fun at(p: androidx.compose.ui.geometry.Offset): Int? {
                val hit = grid.layoutInfo.visibleItemsInfo.firstOrNull { i ->
                    p.x >= i.offset.x && p.x < i.offset.x + i.size.width && p.y >= i.offset.y && p.y < i.offset.y + i.size.height
                } ?: return null
                return media.indexOfFirst { it.key == hit.key }.takeIf { it >= 0 }
            }
            detectHorizontalDragGestures(
                onDragStart = { o -> startIdx = at(o) ?: -1; base = picked.toList(); add = startIdx >= 0 && media[startIdx] !in picked },
                onDragEnd = { startIdx = -1 },
            ) { change, _ ->
                if (startIdx < 0) return@detectHorizontalDragGestures
                val cur = at(change.position) ?: return@detectHorizontalDragGestures
                val next = base.toMutableList()
                for (i in minOf(startIdx, cur)..maxOf(startIdx, cur)) {
                    val g = media[i]
                    if (add) { if (g !in next && next.size < 10) next += g } else next.remove(g)
                }
                if (next != picked.toList()) { picked.clear(); picked.addAll(next) }
            }
        },
        state = grid,
        horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        item(key = "cam") {
            // камера первой клеткой: снять фото или видео
            Box(Modifier.aspectRatio(1f).background(Color(0xFF1C2524)).clickable {
                if (demo) { repo.toast("В демо камера для фото не открывается"); return@clickable }
                // своя камера Sguardo: касание фото, удержание видео; кнопка галереи возвращает сюда
                ov.closeSheet(); openSgCamera(ov, convId) { ov.openSheet { AttachSheet(convId, onTemplate, onText) } }
            }, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Ic("camera", Color.White, size = 28.dp); Spacer(Modifier.height(4.dp)); T("Камера", body(12f, FontWeight.Medium), Color.White.copy(alpha = .85f)) }
                androidx.compose.material3.DropdownMenu(camMenu, { camMenu = false }) {
                    androidx.compose.material3.DropdownMenuItem(text = { T("Снять фото", body(15f)) }, onClick = {
                        camMenu = false
                        perms.takePhoto { f -> if (f != null) { ov.closeSheet(); openMediaPrep(ov, convId, listOf(PrepItem(f, f.name, "image/jpeg"))) } }
                    })
                    androidx.compose.material3.DropdownMenuItem(text = { T("Снять видео", body(15f)) }, onClick = {
                        camMenu = false
                        perms.takeVideo { f -> if (f != null) { ov.closeSheet(); openMediaPrep(ov, convId, listOf(PrepItem(f, f.name, "video/mp4"))) } }
                    })
                }
            }
        }
        if (!allowed) item(key = "ask", span = { GridItemSpan(2) }) {
            // с Android 13 доступа ко всем фото нет (правила Google Play): открываем системный выбор фото
            val picker = android.os.Build.VERSION.SDK_INT >= 33
            Box(Modifier.aspectRatio(2f).background(Sg.c.cHigh).clickable {
                if (picker) pickFromPhone(false)
                else perms.gallery { ok -> allowed = ok || perms.hasGallery(); if (!allowed) repo.toast("Без доступа можно выбрать фото кнопкой «Галерея» ниже") }
            }
                .padding(12.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Ic("image", Sg.c.primary, size = 24.dp); Spacer(Modifier.height(6.dp))
                    T(if (picker) "Выбрать фото и видео" else "Показать последние фото", body(13.5f, FontWeight.SemiBold), Sg.c.primary)
                    T(if (picker) "из галереи телефона" else "нужен доступ к фото", body(12f), Sg.c.muted)
                }
            }
        }
        items(media, key = { it.key }) { g ->
            val n = picked.indexOf(g)
            val k by animateFloatAsState(if (n >= 0) 1f else 0f, spring(dampingRatio = .6f, stiffness = 500f), label = "pk")
            Box(Modifier.aspectRatio(1f).clickable { openPrep(picked.toList(), g) }) {
                Box(Modifier.fillMaxSize().graphicsLayer { scaleX = 1f - .1f * k; scaleY = 1f - .1f * k }.clip(RoundedCornerShape((k * 10).dp))) {
                    if (g.demo != null) Box(Modifier.fillMaxSize().background(GAL[g.demo % GAL.size]))
                    else AsyncImage(g.uri, null, Modifier.fillMaxSize().background(Sg.c.hair), contentScale = ContentScale.Crop)
                }
                if (g.video) Row(Modifier.align(Alignment.BottomStart).padding(6.dp).background(Color.Black.copy(alpha = .45f), RoundedCornerShape(8.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Ic("play", Color.White, size = 10.dp); Spacer(Modifier.width(3.dp)); T(ru.sguardo.app.data.Fmt.dur((g.dur / 1000).toInt()), body(11f, FontWeight.Medium), Color.White)
                }
                // кружок выбора: большая зона нажатия в углу
                Box(Modifier.align(Alignment.TopEnd).size(40.dp).clickable { if (n >= 0) picked.remove(g) else picked.add(g) }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(if (n >= 0) Sg.c.teal else Color.Black.copy(alpha = .2f)).border(1.6.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center) { if (n >= 0) T("${n + 1}", body(12f, FontWeight.Bold), Sg.c.onTeal) }
                }
            }
        }
        if (allowed && media.isEmpty() && !demo) item(key = "empty", span = { GridItemSpan(2) }) {
            Box(Modifier.aspectRatio(2f), contentAlignment = Alignment.Center) { T("Фото пока нет", body(13.5f), Sg.c.muted) }
        }
    }
    }
    Spacer(Modifier.height(14.dp))
    AnimatedContent(picked.isNotEmpty(), label = "att") { many ->
        if (many) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(Sg.c.cHigh).padding(horizontal = 18.dp, vertical = 13.dp)) {
                if (caption.isEmpty()) T("Добавить подпись…", body(15f), Sg.c.faint)
                BasicTextField(caption, { caption = it }, textStyle = body(15f).copy(color = Sg.c.fg), maxLines = 4, cursorBrush = SolidColor(Sg.c.primary),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.width(8.dp))
            // как отправить: без сжатия, высокое качество, без группировки (как долгое нажатие в Telegram)
            Box {
                Box(Modifier.size(48.dp).clip(CircleShape).background(Sg.c.cHigh).clickable { sendMenu = true }, contentAlignment = Alignment.Center) {
                    Ic(if (opts.hq || !opts.grouped) "sliders" else "more", if (opts.hq || !opts.grouped) Sg.c.primary else Sg.c.fg)
                }
                androidx.compose.material3.DropdownMenu(sendMenu, { sendMenu = false }) {
                    androidx.compose.material3.DropdownMenuItem(text = { T("Отправить без сжатия (файлом)", body(15f)) }, onClick = {
                        sendMenu = false
                        val sel = picked.toList(); val cap = caption.trim()
                        ov.closeSheet()
                        repo.scope.launch { sendPrepared(repo, ctx, convId, toPrep(ctx, sel), cap, compress = false, files = true, opts = opts.copy(asFiles = true)) }
                    })
                    androidx.compose.material3.DropdownMenuItem(text = { T((if (opts.hq) "✓ " else "") + "Высокое качество", body(15f)) }, onClick = { opts = opts.copy(hq = !opts.hq) })
                    if (picked.size > 1) androidx.compose.material3.DropdownMenuItem(text = { T((if (!opts.grouped) "✓ " else "") + "Без группировки", body(15f)) }, onClick = { opts = opts.copy(grouped = !opts.grouped) })
                }
            }
            Spacer(Modifier.width(8.dp))
            Box {
                Box(Modifier.size(48.dp).clip(CircleShape).background(Sg.c.primary).clickable {
                    val sel = picked.toList(); val cap = caption.trim(); val o = opts
                    ov.closeSheet()
                    repo.scope.launch { sendPrepared(repo, ctx, convId, toPrep(ctx, sel), cap, compress = true, files = false, opts = o) }
                }, contentAlignment = Alignment.Center) { Ic("send", Sg.c.onPrimary) }
                Box(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp).size(22.dp).border(2.dp, Sg.c.c, CircleShape).clip(CircleShape).background(Sg.c.teal), contentAlignment = Alignment.Center) {
                    T(picked.size.toString(), body(11f, FontWeight.Bold), Sg.c.onTeal)
                }
            }
        } else AttachTabs(tab) { k ->
            when (k) {
                else -> { tab = k }
            }
        }
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun FileRow(icon: String, title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(icon, Sg.c.primary, size = 22.dp); Spacer(Modifier.width(18.dp))
        Column { T(title, body(15.5f), Sg.c.primary); T(sub, body(12.5f), Sg.c.muted) }
    }
}

/** Нижняя «таблетка» вкладок, как в Telegram: выбранная подсвечена. */
@Composable
private fun AttachTabs(cur: String, onPick: (String) -> Unit) {
    val tabs = listOf(Triple("gallery", "image", "Галерея"), Triple("file", "file", "Файл"), Triple("pay", "card", "Оплата"), Triple("tpl", "bolt", "Шаблон"))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Sg.c.cHigh).padding(5.dp)) {
        tabs.forEach { (k, ic, t) ->
            val on = k == cur
            val a by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = .8f, stiffness = 500f), label = "tab")
            Column(Modifier.weight(1f).clip(RoundedCornerShape(25.dp)).background(Sg.c.primary.copy(alpha = .16f * a)).clickable { onPick(k) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Ic(ic, if (on) Sg.c.primary else Sg.c.fg, size = 22.dp)
                Spacer(Modifier.height(3.dp))
                T(t, body(12f, FontWeight.Medium), if (on) Sg.c.primary else Sg.c.fg)
            }
        }
    }
}

/**
 * Медиа под полем ввода, на месте клавиатуры: сетка фото и видео телефона, крестик, камера и альбомы плавающими кнопками.
 * Касание фото открывает подготовку, кружок в углу выбирает несколько, внизу «Отправить N».
 */
@Composable
fun MediaPanel(convId: String, onClose: () -> Unit, onCamera: () -> Unit) {
    val repo = LocalRepo.current; val ov = LocalOv.current; val perms = LocalPerms.current; val ctx = LocalContext.current
    val demo = repo.demo.value
    var allowed by remember { mutableStateOf(demo || perms.hasGallery()) }
    var media by remember { mutableStateOf<List<GItem>>(emptyList()) }
    var albums by remember { mutableStateOf<List<GAlbum>>(emptyList()) }
    var album by remember { mutableStateOf<GAlbum?>(null) }
    var albumMenu by remember { mutableStateOf(false) }
    val picked = remember { mutableStateListOf<GItem>() }
    LaunchedEffect(Unit) { if (!allowed) perms.gallery { ok -> allowed = ok || perms.hasGallery() } }
    LaunchedEffect(allowed, album) {
        media = if (demo) GAL.indices.map { GItem(null, false, 0, it) } else if (allowed) withContext(Dispatchers.IO) { loadRecent(ctx, album = album) } else emptyList()
        if (allowed && !demo && albums.isEmpty()) albums = withContext(Dispatchers.IO) { loadAlbums(ctx) }
    }
    androidx.activity.compose.BackHandler(onBack = onClose)
    val send: (List<GItem>) -> Unit = { l -> repo.scope.launch {
        val items = toPrep(ctx, l)
        if (items.isEmpty()) repo.toast("Не получилось прочитать файл") else { onClose(); openMediaPrep(ov, convId, items) }
    } }
    Box(Modifier.fillMaxWidth().height(310.dp).clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(Color(0xFF0E1212))) {
        if (!allowed) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { T("Нет доступа к фото. Нажмите, чтобы разрешить", body(14f), Color.White.copy(alpha = .8f),
            modifier = Modifier.clickable { perms.gallery { ok -> allowed = ok } }) }
        else LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxSize().padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            items(media.size, key = { media[it].key }) { i ->
                val g = media[i]; val n = picked.indexOf(g)
                Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).clickable { if (picked.isNotEmpty()) { if (n >= 0) picked.remove(g) else if (picked.size < 10) picked.add(g) } else send(listOf(g)) }) {
                    if (g.demo != null) Box(Modifier.fillMaxSize().background(GAL[g.demo % GAL.size]))
                    else AsyncImage(g.uri, null, Modifier.fillMaxSize().background(Color(0xFF1C2524)), contentScale = ContentScale.Crop)
                    if (g.video) T(ru.sguardo.app.data.Fmt.dur((g.dur / 1000).toInt()), body(11f, FontWeight.Medium), Color.White,
                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).background(Color.Black.copy(alpha = .45f), RoundedCornerShape(8.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
                    Box(Modifier.align(Alignment.TopEnd).size(40.dp).clickable { if (n >= 0) picked.remove(g) else if (picked.size < 10) picked.add(g) }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(if (n >= 0) Sg.c.teal else Color.Black.copy(alpha = .2f)).border(1.6.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center) { if (n >= 0) T("${n + 1}", body(12f, FontWeight.Bold), Sg.c.onTeal) }
                    }
                }
            }
            item(key = "pad", span = { GridItemSpan(3) }) { Spacer(Modifier.height(70.dp)) }
        }
        PanelRound("x", "Закрыть", Modifier.align(Alignment.TopStart).padding(10.dp)) { onClose() }
        PanelRound("camera", "Камера", Modifier.align(Alignment.BottomStart).padding(14.dp)) { onCamera() }
        Box(Modifier.align(Alignment.BottomEnd).padding(14.dp)) {
            PanelRound("folder", "Альбомы", Modifier) { if (albums.size > 1) albumMenu = true else repo.toast("Других альбомов нет") }
            androidx.compose.material3.DropdownMenu(albumMenu, { albumMenu = false }) {
                albums.forEach { a -> androidx.compose.material3.DropdownMenuItem(text = { T(if (a == (album ?: albums.firstOrNull())) "✓ ${a.title}" else a.title, body(15f)) }, onClick = { albumMenu = false; album = a }) }
            }
        }
        androidx.compose.animation.AnimatedVisibility(picked.isNotEmpty(), Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
            enter = androidx.compose.animation.scaleIn(spring(dampingRatio = .6f, stiffness = 500f)) + fadeIn(), exit = androidx.compose.animation.scaleOut(tween(120)) + fadeOut(tween(120))) {
            Box(Modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(Sg.c.primary).clickable { send(picked.toList()) }.padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
                T("Отправить ${picked.size}", body(15f, FontWeight.SemiBold), Sg.c.onPrimary)
            }
        }
    }
}

@Composable
private fun PanelRound(icon: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.size(52.dp).clip(CircleShape).background(Color(0xCC2A2F2F)).semantics { contentDescription = label }.clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Ic(icon, Color.White, size = 22.dp)
    }
}
