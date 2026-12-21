package ru.sguardo.app.ui.screens

import androidx.compose.ui.draw.blur
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.mutableStateListOf
import android.app.DatePickerDialog
import android.app.DownloadManager
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ru.sguardo.app.data.Clock
import ru.sguardo.app.data.Conversation
import ru.sguardo.app.data.Fmt
import ru.sguardo.app.data.Message
import ru.sguardo.app.data.Repo
import ru.sguardo.app.data.parseIso
import ru.sguardo.app.ui.Avatar
import ru.sguardo.app.ui.DialogBtn
import ru.sguardo.app.ui.DialogSpec
import ru.sguardo.app.ui.EaseM3
import ru.sguardo.app.ui.EmptyState
import ru.sguardo.app.ui.IconBtn
import ru.sguardo.app.ui.Ic
import ru.sguardo.app.ui.LocalNav
import ru.sguardo.app.ui.LocalOv
import ru.sguardo.app.ui.LocalPerms
import ru.sguardo.app.ui.LocalRepo
import ru.sguardo.app.ui.Nav
import ru.sguardo.app.ui.Nets
import ru.sguardo.app.ui.Overlays
import ru.sguardo.app.ui.SheetTitle
import ru.sguardo.app.ui.SubTopBar
import ru.sguardo.app.ui.T
import ru.sguardo.app.ui.Tile
import ru.sguardo.app.ui.shadowCompat
import ru.sguardo.app.ui.theme.Sg
import ru.sguardo.app.ui.theme.body
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

private val RX = listOf("👍", "❤️", "🔥", "🙏", "😂", "👌", "🤝")

private sealed class Row2 { data class Day(val label: String, val key: String) : Row2(); data class Msg(val m: Message, val prev: Message?, val next: Message? = null) : Row2() }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(id: String, initialRec: RecState? = null, initialReply: String? = null) {
    val repo = LocalRepo.current; val nav = LocalNav.current; val ov = LocalOv.current; val perms = LocalPerms.current
    val ctx = LocalContext.current
    val st by repo.state.collectAsState()
    val history by repo.history.collectAsState()
    val pendingAll by repo.pending.collectAsState()
    val typingAll by repo.typing.collectAsState()
    val presence by repo.presence.collectAsState()
    val scheduledAll by repo.scheduled.collectAsState()
    val online by repo.online.collectAsState()
    val conv = st.conversations.firstOrNull { it.id == id }
    if (conv == null) {
        Column(Modifier.fillMaxSize().background(Sg.c.surface)) { SubTopBar("Чат", { nav.back() }); EmptyState("chat", "Чат не найден", "Возможно, его удалили или он в корзине") }
        return
    }
    val contact = repo.contact(conv.contactId)
    val msgs = remember(st, history, pendingAll) { repo.messages(id) }
    val text = remember(id) { mutableStateOf(repo.drafts.value[id] ?: "") }
    var reply by remember(id) { mutableStateOf(initialReply) }
    var edit by remember(id) { mutableStateOf<String?>(null) }
    var sel by remember(id) { mutableStateOf<Set<String>?>(null) }
    var tpl by remember(id) { mutableStateOf(false) }
    // медиа под полем ввода на месте клавиатуры
    var mediaPanel by remember(id) { mutableStateOf(false) }
    val kb = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var hidden by remember { mutableStateOf<String?>(null) }
    val rec = remember { mutableStateOf(initialRec) }
    val cam = remember { CircleCam() }
    val voice = remember { VoiceRecorder(ctx.applicationContext) }
    val bounds = remember { mutableStateMapOf<String, Float>() }
    val heights = remember { mutableStateMapOf<String, Float>() }
    var flash by remember(id) { mutableStateOf<String?>(null) }
    var chatToast by remember(id) { mutableStateOf<String?>(null) }
    LaunchedEffect(flash) { if (flash != null) { kotlinx.coroutines.delay(1900); flash = null } }
    LaunchedEffect(chatToast) { if (chatToast != null) { kotlinx.coroutines.delay(2200); chatToast = null } }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val backX = remember { Animatable(0f) }
    val density = LocalDensity.current
    val widthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }

    LaunchedEffect(id) { repo.markRead(id); repo.loadHistory(id); repo.loadScheduled(id) }
    // перевод: клиент пишет не по-русски — один раз спросить согласие на ИИ, затем перевести входящие
    val aiConsent by repo.prefs.aiConsent.collectAsState()
    val trOut by repo.prefs.translateOut.collectAsState()
    val trLang = remember(msgs, st.workspace) { if (st.workspace?.translate != false) repo.foreignLang(id) else null }
    LaunchedEffect(id, trLang, aiConsent) {
        if (trLang == null || repo.demo.value) return@LaunchedEffect
        if (aiConsent == null) ov.confirm(DialogSpec("Перевод переписки", "Клиент пишет на другом языке. Чтобы переводить его сообщения и ваши ответы, текст переписки отправляется в сервис перевода на основе ИИ. Разрешить?",
            buttons = listOf(DialogBtn("Не сейчас") { repo.prefs.setAiConsent(false) }, DialogBtn("Разрешить") { repo.prefs.setAiConsent(true) })))
        else if (aiConsent == true) repo.translateIncoming(id)
    }
    val trActive = trLang != null && aiConsent == true && trOut
    var firstScroll by remember(id) { mutableStateOf(true) }
    LaunchedEffect(msgs.size) {
        // своё новое сообщение — всегда вниз; чужое — если и так были внизу
        if (msgs.isNotEmpty()) { if (firstScroll) list.scrollToItem(0) else if (msgs.last().isOut || list.firstVisibleItemIndex < 3) list.animateScrollToItem(0) }
        firstScroll = false; repo.markRead(id)
    }
    // старые сообщения при прокрутке вверх
    LaunchedEffect(list.firstVisibleItemIndex, msgs.size) {
        val lastVisible = list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (repo.hasMore.value[id] == true && lastVisible >= list.layoutInfo.totalItemsCount - 3) repo.loadHistory(id, older = true)
    }
    // запись голосового
    LaunchedEffect(rec.value) {
        val r = rec.value ?: return@LaunchedEffect
        if (!r.circle && !FAKE_DEVICES) {
            val why = voice.start()
            if (why != null) { repo.toast("Запись не началась: $why"); rec.value = null; return@LaunchedEffect }
            var lp = false
            while (rec.value === r) {
                if (r.paused != lp) { lp = r.paused; if (lp) voice.pause() else voice.resume() }
                r.level = if (r.paused) 0f else voice.level(); r.levels.add(r.level); if (r.levels.size > 40) r.levels.removeAt(0); kotlinx.coroutines.delay(90)
            }
        } else {
            // кружок: пауза записи камеры; волна условная
            var lp = false
            while (rec.value === r) {
                if (r.paused != lp) { lp = r.paused; runCatching { if (lp) cam.recording?.pause() else cam.recording?.resume() } }
                r.level = if (r.paused) 0f else (Math.random() * Math.random() * 1.4).toFloat(); r.levels.add(r.level); if (r.levels.size > 40) r.levels.removeAt(0); kotlinx.coroutines.delay(90)
            }
        }
    }
    val finishRec: (RecState, Boolean) -> Unit = { r, send ->
        rec.value = null
        val secs = r.elapsed() / 1000f
        if (FAKE_DEVICES) {
            if (send && secs >= .5f) repo.sendFile(id, File(""), if (r.circle) "circle.mp4" else "voice.m4a", "", if (r.circle) "video" else "audio", r.circle, secs.roundToInt().coerceAtLeast(1))
            else if (send) repo.toast(if (r.circle) "Удерживайте, чтобы записать кружок" else "Удерживайте, чтобы записать голосовое")
        } else if (r.circle) {
            cam.onDone = { f -> if (send && f != null && secs >= .5f) repo.sendFile(id, f, "Кружок.mp4", "video/mp4", "video", true, secs.roundToInt()) else f?.delete(); cam.recording = null; cam.onDone = null }
            cam.recording?.stop() ?: run { cam.onDone = null }
            cam.torch(false)
        } else {
            if (send && secs >= .5f) {
                val f = voice.stop()
                if (f != null) repo.sendFile(id, f, "Голосовое.m4a", "audio/mp4", "audio", false, secs.roundToInt())
                else repo.toast("Голосовое не отправлено: ${voice.error ?: "запись не сохранилась"}")
            }
            else { voice.cancel(); if (send) repo.toast("Удерживайте, чтобы записать голосовое") }
        }
    }
    val doSend: () -> Unit = {
        val v = text.value.trim()
        if (v.isNotEmpty()) {
            if (edit != null) { repo.editMessage(id, edit!!, v); flash = edit; edit = null }
            else { repo.send(id, v, reply, translate = trActive); reply = null }
            text.value = ""; repo.saveDraft(id, ""); tpl = false
        }
    }
    val rows = remember(msgs) {
        val out = mutableListOf<Row2>()
        var lastDay = ""
        msgs.forEachIndexed { i, m ->
            val d = Fmt.dayChip(m.time)
            if (d != lastDay) { out += Row2.Day(d, "d-$i-$d"); lastDay = d }
            out += Row2.Msg(m, msgs.getOrNull(i - 1), msgs.getOrNull(i + 1))
        }
        out.reversed()
    }
    val k = (backX.value / widthPx * 2.2f).coerceIn(0f, 1f)
    val onBackDrag: (Float) -> Unit = { dx -> scope.launch { backX.snapTo((backX.value + dx).coerceAtLeast(0f)) } }
    val onBackEnd: () -> Unit = {
        if (backX.value > widthPx * .28f) nav.back() else scope.launch { backX.animateTo(0f, tween(300, easing = EaseM3)) }
    }
    if (sel != null) BackHandler { sel = null }

    // сообщения, которые уже были при открытии чата, не анимируем
    val seenIds = remember(id) { msgs.map { it.id }.toHashSet() }
    val hub = remember(id) { PlayerHub() }
    androidx.compose.runtime.CompositionLocalProvider(LocalPlayer provides hub, LocalReadOut provides conv.meta?.get("readOut")?.toLongOrNull()) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .25f * k))) {
        Column(Modifier.fillMaxSize().graphicsLayer { translationX = k * 22 * density.density; scaleX = 1 - .1f * k; scaleY = 1 - .1f * k }
            .clip(RoundedCornerShape((k * 30).dp)).background(Sg.c.surface).imePadding()
            .then(if ((hidden != null || rec.value?.circle == true) && android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur(if (rec.value?.circle == true) 22.dp else 14.dp) else Modifier)) {
            val sch = scheduledAll[id].orEmpty()
            // обои под лентой и полем ввода, как в Telegram (поле «плавает» на обоях, без тёмной плашки)
            Box(Modifier.weight(1f).fillMaxWidth()) {
            ChatWallpaper(Modifier.matchParentSize())
            Column(Modifier.fillMaxSize()) {
            // лента
            Box(Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                detectHorizontalDragGestures(onDragEnd = onBackEnd, onDragCancel = onBackEnd) { ch, dx -> if (dx > 0 || backX.value > 0) { ch.consume(); onBackDrag(dx) } }
            }) {
                val pinnedNow = conv.pins.firstNotNullOfOrNull { pid -> msgs.firstOrNull { it.id == pid } }
                val topPad = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + (if (pinnedNow != null && sel == null) 108.dp else 64.dp)
                LazyColumn(Modifier.fillMaxSize(), state = list, reverseLayout = true, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 10.dp, end = 10.dp, top = topPad, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (typingAll[id] != null) item(key = "typing") { Row(Modifier.fillMaxWidth()) { TypingBubble() } }
                    // отложенные сообщения — внизу ленты, полупрозрачными пузырями
                    items(sch.sortedByDescending { it.sendAt }, key = { "sch-" + it.id }) { s -> ScheduledBubble(s, id) }
                    items(rows, key = { r -> when (r) { is Row2.Day -> r.key; is Row2.Msg -> r.m.id } }) { r ->
                        when (r) {
                            is Row2.Day -> Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                T(r.label, body(12.5f, FontWeight.Medium), if (Sg.c.dark) Sg.c.fg else Color.White,
                                    modifier = Modifier.background(if (Sg.c.dark) Color.White.copy(alpha = .1f) else Color(0xFF6E6457).copy(alpha = .45f), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                            is Row2.Msg -> MsgRow(r.m, r.prev, r.next, conv, sel, hidden == r.m.id, fresh = r.m.id !in seenIds && kotlin.math.abs(Clock.now() - r.m.time) < 60_000, flash = flash == r.m.id,
                                onTap = { if (sel != null) sel = sel!!.let { s -> if (r.m.id in s) s - r.m.id else s + r.m.id } },
                                onLong = {
                                    if (sel == null) {
                                        hidden = r.m.id
                                        ov.layer = { MsgContext(r.m, conv, bounds[r.m.id] ?: 300f, heights[r.m.id] ?: 0f, close = { ov.layer = null; hidden = null },
                                            onReply = { reply = r.m.id; edit = null }, onEdit = { edit = r.m.id; reply = null; text.value = r.m.text }, onSelect = { sel = setOf(r.m.id) }, msgs = msgs,
                                            onToast = { t -> chatToast = t },
                                            onReacted = { if (msgs.lastOrNull()?.id == r.m.id && list.firstVisibleItemIndex <= 2) scope.launch { kotlinx.coroutines.delay(120); list.animateScrollToItem(0) } }) }
                                    }
                                },
                                onReply = { reply = r.m.id; edit = null },
                                onBackDrag = onBackDrag, onBackEnd = onBackEnd,
                                onQuote = { qid -> val idx = rows.indexOfFirst { it is Row2.Msg && it.m.id == qid }; if (idx >= 0) scope.launch { list.animateScrollToItem(idx, -200); flash = qid } else repo.toast("Сообщение удалено") },
                                onBounds = { y, h -> bounds[r.m.id] = y; heights[r.m.id] = h })
                        }
                    }
                    if (!online) item { Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Row(Modifier.background(Sg.c.cHigh, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Ic("wifiOff", Sg.c.muted, size = 13.dp); Spacer(Modifier.width(4.dp)); T("нет сети: показываем сохранённое", body(12f, FontWeight.SemiBold), Sg.c.muted)
                        } } }
                }
            }
            if (sel == null) Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                val barMsg = (edit ?: reply)?.let { mid -> msgs.firstOrNull { it.id == mid } }
                val isEdit = edit != null
                val barC: (@Composable () -> Unit)? = if (barMsg != null) { {
                    CBar(if (isEdit) "edit" else "reply", if (isEdit) "Редактирование" else if (barMsg.isOut) "Ответ на своё сообщение" else repo.nameOf(contact), barMsg.snippet) {
                        if (isEdit) text.value = ""; reply = null; edit = null }
                } } else null
                // «RU → TR» над полем: исходящие уходят клиенту на его языке
                val barAll: (@Composable () -> Unit)? = if (trLang != null && aiConsent == true || barC != null) { {
                    Column {
                        if (trLang != null && aiConsent == true) TranslateChipA(trLang, trOut) { repo.prefs.setTranslateOut(!trOut) }
                        barC?.invoke()
                    }
                } } else null
                Composer(id, text,
                    bar = barAll,
                    showTpl = tpl, onTplToggle = { tpl = !tpl }, onSend = doSend,
                    onAttach = { openAttach(ov, repo, perms, ctx, id, onText = { t -> text.value = t; repo.saveDraft(id, t) }) { tpl = true } },
                    onLater = { if (text.value.isBlank()) repo.toast("Сначала напишите сообщение") else openLater(ov, repo, ctx, id, text.value.trim(), reply) { text.value = ""; repo.saveDraft(id, ""); reply = null } },
                    rec = rec, onRecDone = finishRec, editing = isEdit,
                    onAttachKind = { k -> when (k) {
                        "camera" -> openSgCamera(ov, id) { kb?.hide(); mediaPanel = true }
                        "gallery" -> { kb?.hide(); mediaPanel = true }
                        "later" -> if (text.value.isBlank()) repo.toast("Напишите сообщение, потом выберите, когда отправить") else openLater(ov, repo, ctx, id, text.value.trim(), reply) { text.value = ""; repo.saveDraft(id, ""); reply = null }
                        else -> openAttach(ov, repo, perms, ctx, id, onText = { t -> text.value = t; repo.saveDraft(id, t) }, start = k) { tpl = true }
                    } })
                androidx.compose.animation.AnimatedVisibility(mediaPanel, enter = androidx.compose.animation.expandVertically(tween(260)) + fadeIn(tween(200)),
                    exit = androidx.compose.animation.shrinkVertically(tween(220)) + androidx.compose.animation.fadeOut(tween(160))) {
                    MediaPanel(id, onClose = { mediaPanel = false }, onCamera = { mediaPanel = false; openSgCamera(ov, id) { mediaPanel = true } })
                }
            }
            if (sel != null) SelectionBarV1(sel!!.size, canDelete = true,
                onForward = { openForwardV1(ov, repo, id, sel!!.toList()) { t -> chatToast = t; sel = null } },
                onDelete = { askDeleteMsgs(ov, repo, id, sel!!.toList(), msgs) { sel = null } })
            }
            // плавающая шапка v1: три капсулы над лентой, под ними закреп и тост
            Column(Modifier.fillMaxWidth()) {
                Box {
                    ChatScrimV1(true, WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 70.dp)
                    val tp = typingAll[id]; val pr = presence[id]
                    val bookName = repo.bookName(contact)
                    val status = when {
                        tp != null -> if (tp.first == "recording") "записывает…" else "печатает…"
                        pr?.online == true -> "в сети"
                        bookName != null -> "в контактах"
                        else -> Nets.name(conv.network) + (pr?.lastSeen?.let { " · " + Fmt.lastSeen(parseIso(it)) } ?: "")
                    }
                    ChatHeaderV1(repo.nameOf(contact), status, tp != null || pr?.online == true, conv.network, sel?.size,
                        onBack = { if (sel != null) sel = null else nav.back() }, onTitle = { nav.go("profile/$id") }, onAvatar = { nav.go("profile/$id") },
                        menu = { if (sel == null) ChatMenu(conv, inChat = true, onSelect = { sel = emptySet() }) }, avatar = contact?.avatar)
                }
                val pinned = conv.pins.firstNotNullOfOrNull { pid -> msgs.firstOrNull { it.id == pid } }
                if (pinned != null && sel == null) PinCapsuleV1(pinned.snippet,
                    onOpen = { val idx = rows.indexOfFirst { it is Row2.Msg && it.m.id == pinned.id }; if (idx >= 0) scope.launch { list.animateScrollToItem(idx, -200); flash = pinned.id } },
                    onClose = { repo.pinMessage(id, pinned.id, false) })
                ChatToastV1(chatToast)
            }
            }
        }
        rec.value?.let { r -> if (r.circle) CircleRecorder(r, cam, FAKE_DEVICES, onFail = { why -> repo.toast(why); cam.recording?.stop(); cam.onDone = null; rec.value = null },
            onCancel = { finishRec(r, false) }, onSend = { finishRec(r, true) }) }
    }
    }
}


/** Плашка ответа/правки над полем (.cbar). */
@Composable
fun CBar(kind: String, title: String, text: String, onClose: () -> Unit) {
    val teal = Sg.c.teal
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 0.dp, top = 2.dp, bottom = 0.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(if (kind == "edit") "edit" else "reply", teal, size = 16.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).drawBehind { drawRect(teal, size = Size(3.dp.toPx(), size.height)) }.padding(start = 11.dp)) {
            T(title, body(13f, FontWeight.SemiBold), teal, maxLines = 1)
            T(text, body(13f), Sg.c.muted, maxLines = 1)
        }
        IconBtn("x", onClose, size = 36.dp, iconSize = 16.dp, tint = Sg.c.muted)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MsgRow(m: Message, prev: Message?, next: Message?, conv: Conversation, sel: Set<String>?, hidden: Boolean, fresh: Boolean, flash: Boolean = false, onTap: () -> Unit, onLong: () -> Unit, onReply: () -> Unit,
                   onBackDrag: (Float) -> Unit, onBackEnd: () -> Unit, onQuote: (String) -> Unit, onBounds: (Float, Float) -> Unit) {
    // новое сообщение «прилетает» снизу, как в Telegram (своё — от поля ввода справа, входящее — слева)
    val anim = LocalChatStyle.current.anim
    val enter = remember { Animatable(if (anim && fresh && Arrived.claim(m)) 0f else 1f) }
    LaunchedEffect(Unit) { if (enter.value < 1f) enter.animateTo(1f, spring(dampingRatio = .72f, stiffness = 420f)) }
    val x = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var mode by remember { mutableStateOf<String?>(null) }
    val picked = sel != null && m.id in sel
    Box(Modifier.fillMaxWidth().onGloballyPositioned { onBounds(it.positionInRoot().y, it.size.height.toFloat()) }
        .pointerInput(m.id, sel == null) {
            if (sel != null) return@pointerInput
            var total = 0f
            detectHorizontalDragGestures(
                onDragStart = { total = 0f; mode = null },
                onDragEnd = {
                    if (mode == "reply") { if (x.value < -45 * density.density) onReply(); scope.launch { x.animateTo(0f, spring(dampingRatio = .6f, stiffness = 500f)) } }
                    else if (mode == "back") onBackEnd()
                    mode = null
                },
                onDragCancel = { scope.launch { x.animateTo(0f) }; if (mode == "back") onBackEnd(); mode = null },
            ) { ch, dx ->
                total += dx
                if (mode == null) mode = if (total < 0) "reply" else "back"
                ch.consume()
                if (mode == "reply") {
                    var nx = minOf(0f, x.value + dx); val lim = -60 * density.density
                    if (nx < lim) nx = x.value + dx * .3f
                    scope.launch { x.snapTo(minOf(0f, nx)) }
                } else onBackDrag(dx)
            }
        }
        .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onTap, onLongClick = onLong)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (sel != null) SelectCheckV1(picked)
            Box(Modifier.weight(1f).offset { IntOffset(x.value.roundToInt(), 0) }.graphicsLayer {
                val e = enter.value
                if (e < 1f) {
                    translationY = (1f - e) * 56.dp.toPx(); alpha = e.coerceIn(0f, 1f)
                    scaleX = .86f + .14f * e; scaleY = .86f + .14f * e
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (m.isOut) 1f else 0f, 1f)
                }
            }) { DustBox(Dust.ids[m.id] == true) { Bubble(m, conv, prev, hidden = hidden, next = next, onQuote = onQuote, flash = flash) } }
        }
        val ro = (-x.value / (55 * density.density)).coerceIn(0f, 1f)
        if (ro > 0f) Box(Modifier.align(Alignment.CenterEnd).padding(end = 2.dp).size(32.dp).graphicsLayer { alpha = ro; scaleX = .4f + ro * .6f; scaleY = .4f + ro * .6f }
            .background(Sg.c.cHigh, CircleShape), contentAlignment = Alignment.Center) { Ic("reply", Sg.c.fg, size = 16.dp) }
    }
}

/** Меню чата (⋮): профиль, открыть в сети, закрепить, звук, выбрать, удалить. */
@Composable
fun ChatMenu(conv: Conversation, inChat: Boolean, onSelect: () -> Unit = {}) {
    val repo = LocalRepo.current; val nav = LocalNav.current; val ov = LocalOv.current
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box {
        IconBtn("morev", { open = true })
        DropdownMenu(open, { open = false }, containerColor = Sg.c.c, shape = RoundedCornerShape(4.dp)) {
            MenuItem(if (conv.pinnedAt != null) "Открепить чат" else "Закрепить чат", "pin") { open = false; repo.setConvFlag(conv.id, "pinned", conv.pinnedAt == null, if (conv.pinnedAt == null) "Чат закреплён" else "Чат откреплён") }
            MenuItem(if (conv.muted) "Со звуком" else "Без звука", if (conv.muted) "bell" else "bellOff") {
                open = false; repo.setConvFlag(conv.id, "muted", !conv.muted, if (conv.muted) "Уведомления из чата включены" else "Уведомления из чата выключены")
            }
            MenuItem(if (conv.archived) "Вернуть из архива" else "В архив", "archive") {
                open = false; val was = conv.archived
                repo.setConvFlag(conv.id, "archived", !was, if (!was) "Чат в архиве" else "Чат вернулся из архива", undo = { repo.setConvFlag(conv.id, "archived", was) })
            }
            if (inChat) MenuItem("Выбрать сообщения", "selc") { open = false; onSelect() }
            MenuItem("Открыть в ${Nets.name(conv.network)}", "ext") { open = false; openInNetwork(ctx, repo, conv) }
            androidx.compose.material3.HorizontalDivider(color = Sg.c.ov, modifier = Modifier.padding(vertical = 8.dp))
            MenuItem(if (conv.blocked) "Разблокировать" else "Заблокировать", "block", danger = !conv.blocked) { open = false; askBlock(repo, ov, conv) }
            MenuItem("Удалить чат", "trash", danger = true) { open = false; askDeleteChat(repo, ov, conv.id) { nav.back() } }
        }
    }
}

fun openInNetwork(ctx: Context, repo: Repo, conv: Conversation) {
    val c = repo.contact(conv.contactId)
    val h = c?.handle?.removePrefix("@")
    val digits = c?.phone?.filter { it.isDigit() }
    val url = when (conv.network) {
        "telegram" -> h?.let { "https://t.me/$it" }
        "whatsapp" -> digits?.let { "https://wa.me/$it" }
        "instagram" -> h?.let { "https://instagram.com/$it" }
        "vk" -> h?.let { "https://vk.com/$it" }
        "tiktok" -> h?.let { "https://www.tiktok.com/@$it" }
        "threads" -> h?.let { "https://www.threads.net/@$it" }
        else -> null
    }
    if (url == null) { repo.toast("Откройте приложение ${Nets.name(conv.network)}"); return }
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { repo.toast("Не нашли приложение") }
}

/** Долгое нажатие на сообщение (v1, как в Telegram iOS 26): реакции с ⌄ и «облачком», поднятый пузырь, стеклянное меню. */
@Composable
private fun MsgContext(m: Message, conv: Conversation, topY: Float, bubbleH: Float, close: () -> Unit, onReply: () -> Unit, onEdit: () -> Unit, onSelect: () -> Unit, msgs: List<Message>,
                       onToast: (String) -> Unit, onReacted: () -> Unit) {
    val repo = LocalRepo.current; val ov = LocalOv.current
    val ctx = LocalContext.current
    val reacts = repo.demo.value || conv.network == "telegram" || conv.network == "whatsapp"
    val isPinned = m.id in conv.pins
    val actions = buildList {
        add(MenuActionV1("Ответить", "reply") { onReply() })
        if (m.text.isNotBlank()) add(MenuActionV1("Скопировать", "copy") {
            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("text", m.text)); onToast("Текст скопирован")
        })
        if (m.kind != "text") add(MenuActionV1(when (m.kind) { "photo" -> "Сохранить фото"; "circle", "video" -> "Сохранить видео"; "voice" -> "Сохранить аудио"; else -> "Сохранить файл" }, "save") {
            saveAttachment(ctx, repo, m)
        })
        // «Изменить» — и для текста, и для подписи к фото, видео и альбому
        if (m.isOut && !m.pending && (m.kind == "text" || m.text.isNotBlank()) && (repo.demo.value || conv.network == "telegram" || conv.network == "whatsapp")) add(MenuActionV1("Изменить", "edit") { onEdit() })
        add(MenuActionV1(if (isPinned) "Открепить" else "Закрепить", "pin") {
            if (!isPinned && conv.network == "telegram") ov.confirm(DialogSpec("Закрепить сообщение?", "«У обоих»: закреп увидит и ${repo.nameOfConv(conv)} в Telegram.", buttons = listOf(
                DialogBtn("Только у меня") { repo.pinMessage(conv.id, m.id, true, both = false) },
                DialogBtn("У обоих") { repo.pinMessage(conv.id, m.id, true, both = true) })))
            else repo.pinMessage(conv.id, m.id, !isPinned)
        })
        add(MenuActionV1("Переслать", "fwd") { openForwardV1(ov, repo, conv.id, listOf(m.id)) { t -> onToast(t) } })
        add(MenuActionV1("Удалить", "trash", danger = true) { askDeleteMsgs(ov, repo, conv.id, listOf(m.id), msgs) {} })
        add(MenuActionV1("Выбрать", "selc", dividerBefore = true) { onSelect() })
    }
    val mine = m.reactions.orEmpty().filter { it.mine }.map { it.emoji }.toSet()
    MsgMenuV1(m.isOut, topY, bubbleH, reacts, mine, actions,
        onReact = { e -> close(); repo.react(conv.id, m.id, if (e in mine) null else e); onReacted() },
        onClose = close) { BubbleBody(m, conv, compact = false) }
}

fun saveAttachment(ctx: Context, repo: Repo, m: Message) {
    val done = when (m.kind) { "photo" -> "Фото сохранено в загрузки"; "circle", "video" -> "Видео сохранено в загрузки"; "voice" -> "Аудио сохранено в загрузки"; else -> "Файл сохранён в загрузки" }
    if (repo.demo.value) { repo.toast(done); return }
    val url = repo.api.media(m.att?.url) ?: run { repo.toast("Файл недоступен"); return }
    try {
        val req = DownloadManager.Request(Uri.parse(url)).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, m.att?.name ?: "sguardo-${m.id}")
        if (repo.api.isOwn(url)) req.addRequestHeader("Cookie", repo.api.cookies.loadForRequest(repo.api.url("/")).joinToString("; ") { "${it.name}=${it.value}" })
        (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
        repo.toast("Сохраняем в загрузки")
    } catch (_: Exception) { repo.toast("Не получилось сохранить") }
}

fun askDeleteMsgs(ov: Overlays, repo: Repo, convId: String, ids: List<String>, msgs: List<Message>, after: () -> Unit) {
    val own = msgs.filter { it.id in ids }.all { it.isOut }
    ov.confirm(DialogSpec(if (ids.size > 1) "Удалить ${ids.size} ${Fmt.plural(ids.size, "сообщение", "сообщения", "сообщений")}?" else "Удалить сообщение?",
        "Сообщение пропадёт из этого чата.", check = if (own) "Удалить и у собеседника" else null,
        buttons = listOf(DialogBtn("Удалить", danger = true) { both -> after(); if (repo.prefs.animations.value) Dust.run(ids) { repo.deleteMessages(convId, ids, both) } else repo.deleteMessages(convId, ids, both) })))
}

fun openForward(ov: Overlays, repo: Repo, fromConv: String, ids: List<String>, after: () -> Unit) {
    ov.openSheet {
        SheetTitle(if (ids.size > 1) "Переслать ${ids.size} ${Fmt.plural(ids.size, "сообщение", "сообщения", "сообщений")}" else "Переслать сообщение")
        val st = repo.state.value
        sortConvs(st.conversations.filter { !it.archived && !it.trashed && it.id != fromConv }).forEach { c ->
            Row(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(18.dp)).clickable { ov.closeSheet(); repo.forward(fromConv, ids, c.id); after() }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Avatar(repo.nameOfConv(c), 36.dp, c.network, ring = Sg.c.cLow, url = repo.contact(c.contactId)?.avatar); Spacer(Modifier.width(12.dp)); T(repo.nameOfConv(c), body(15f), maxLines = 1)
            }
        }
    }
}

/** «Отправить позже» (её слово: «просто календарик с выбором даты и времени»): M3 date picker (docked) и ввод времени M3. */
fun openLater(ov: Overlays, repo: Repo, ctx: Context, convId: String, text: String, replyTo: String?, after: () -> Unit) {
    ov.openSheet { LaterSheet(convId, text, replyTo, after) }
}

private val MONTHS_NOM = listOf("Январь", "Февраль", "Март", "Апрель", "Май", "Июнь", "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь")

/** «сегодня в 18:30», «завтра в 10:00», «2 дек в 09:00» */
fun laterLabel(at: Long): String {
    val d = Clock.local(at).toLocalDate(); val t = Clock.today()
    val day = when (d) { t -> "сегодня"; t.plusDays(1) -> "завтра"; else -> Fmt.dayMonth(d) }
    return "$day в ${Fmt.hm(at)}"
}

@Composable
fun androidx.compose.foundation.layout.ColumnScope.LaterSheet(convId: String, text: String, replyTo: String?, after: () -> Unit) {
    val repo = LocalRepo.current; val ov = LocalOv.current
    val today = Clock.today()
    val def = remember { Clock.local(Clock.now()).plusHours(1).withMinute(0) }
    var day by remember { mutableStateOf(def.toLocalDate()) }
    var month by remember { mutableStateOf(def.toLocalDate().withDayOfMonth(1)) }
    var hh by remember { mutableStateOf("%02d".format(def.hour)) }
    var mm by remember { mutableStateOf("00") }
    SheetTitle("Отправить позже")
    Row(Modifier.fillMaxWidth().height(48.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        T("${MONTHS_NOM[month.monthValue - 1]} ${month.year}", body(16f, FontWeight.Medium), modifier = Modifier.weight(1f))
        val canBack = month > today.withDayOfMonth(1)
        IconBtn("chevL", { if (canBack) month = month.minusMonths(1) }, size = 40.dp, tint = if (canBack) Sg.c.muted else Sg.c.muted.copy(alpha = .35f))
        IconBtn("chevR", { month = month.plusMonths(1) }, size = 40.dp, tint = Sg.c.muted)
    }
    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс").forEach { T(it, body(13f, FontWeight.Medium), Sg.c.muted, align = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f)) }
    }
    val offset = month.dayOfWeek.value - 1
    val len = month.lengthOfMonth()
    val rows = (offset + len + 6) / 7
    androidx.compose.animation.AnimatedContent(month, label = "month") { mo ->
        Column {
            for (r in 0 until rows) Row(Modifier.fillMaxWidth()) {
                for (c in 0..6) {
                    val n = r * 7 + c - (mo.dayOfWeek.value - 1) + 1
                    Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                        if (n in 1..mo.lengthOfMonth()) {
                            val d = mo.withDayOfMonth(n)
                            val past = d < today; val sel = d == day; val isToday = d == today
                            Box(Modifier.size(40.dp).clip(CircleShape).background(if (sel) Sg.c.primary else Color.Transparent)
                                .let { if (isToday && !sel) it.border(1.dp, Sg.c.primary, CircleShape) else it }
                                .clickable(enabled = !past) { day = d }, contentAlignment = Alignment.Center) {
                                T(n.toString(), body(14f, if (sel) FontWeight.Medium else FontWeight.Normal),
                                    when { sel -> Sg.c.onPrimary; past -> Sg.c.fg.copy(alpha = .35f); isToday -> Sg.c.primary; else -> Sg.c.fg })
                            }
                        }
                    }
                }
            }
        }
    }
    androidx.compose.material3.HorizontalDivider(color = Sg.c.ov, modifier = Modifier.padding(top = 8.dp))
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        T("Время", body(14f, FontWeight.Medium), Sg.c.muted, modifier = Modifier.weight(1f))
        TimeBox(hh, 23) { hh = it }
        T(":", body(30f), modifier = Modifier.padding(horizontal = 6.dp))
        TimeBox(mm, 59) { mm = it }
    }
    val h = hh.toIntOrNull()?.coerceIn(0, 23) ?: 0; val m = mm.toIntOrNull()?.coerceIn(0, 59) ?: 0
    val at = Clock.at(day, h, m)
    val ok = at > Clock.now()
    ru.sguardo.app.ui.Btn(if (ok) "Отправить: ${laterLabel(at)}" else "Это время уже прошло", wide = true, enabled = ok) {
        ov.closeSheet(); repo.schedule(convId, text, at, laterLabel(at), replyTo); after()
    }
}

/** Поле часов или минут (M3 time input): 72×56dp, угол 8dp, цифры 30; в фокусе secondaryContainer и обводка 2dp primary. */
@Composable
private fun TimeBox(v: String, max: Int, onChange: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(Modifier.size(72.dp, 56.dp).clip(RoundedCornerShape(8.dp)).background(if (focused) Sg.c.sc else Sg.c.cHigh)
        .let { if (focused) it.border(2.dp, Sg.c.primary, RoundedCornerShape(8.dp)) else it }, contentAlignment = Alignment.Center) {
        BasicTextField(v, { s -> val d = s.filter { it.isDigit() }.takeLast(2); if ((d.toIntOrNull() ?: 0) <= max) onChange(d) },
            singleLine = true, textStyle = body(30f).copy(color = if (focused) Sg.c.onSc else Sg.c.fg, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Sg.c.primary),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().onFocusChanged { f -> focused = f.isFocused; if (!f.isFocused && v.length == 1) onChange("0$v") })
    }
}

/** Отложенное сообщение в ленте: полупрозрачный исходящий пузырь с часами и «отправим …»; нажатие — отменить или отправить сейчас. */
@Composable
fun ScheduledBubble(s: ru.sguardo.app.data.ScheduledMessage, convId: String) {
    val repo = LocalRepo.current; val ov = LocalOv.current
    val at = parseIso(s.sendAt)
    val failed = s.status == "failed"
    val fg = chatOutFg()
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, end = 6.dp), horizontalArrangement = Arrangement.End) {
        Column(Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)).background(chatOut().copy(alpha = .55f))
            .border(1.dp, fg.copy(alpha = .18f), RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
            .clickable {
                ov.confirm(DialogSpec("Отложенное сообщение", if (failed) "Не отправилось: ${s.error ?: "ошибка сети"}." else "Отправим ${laterLabel(at)}.", icon = "clock",
                    buttons = listOf(DialogBtn("Отменить", danger = true) { repo.cancelScheduled(convId, s.id) },
                        DialogBtn("Отправить сейчас") { repo.cancelScheduled(convId, s.id); repo.send(convId, s.text) })))
            }.padding(start = 12.dp, end = 10.dp, top = 7.dp, bottom = 6.dp)) {
            T(s.text.ifBlank { "Вложение" }, body(15f * LocalChatStyle.current.text).copy(lineHeight = (20.4f * LocalChatStyle.current.text).sp), fg.copy(alpha = .85f))
            Row(Modifier.align(Alignment.End).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Ic(if (failed) "alert" else "clock", if (failed) Sg.c.danger else fg.copy(alpha = .7f), size = 13.dp)
                Spacer(Modifier.width(4.dp))
                T(if (failed) "не отправлено" else "отправим ${laterLabel(at)}", body(11.5f), if (failed) Sg.c.danger else fg.copy(alpha = .7f))
            }
        }
    }
}

fun openScheduledList(ov: Overlays, repo: Repo, convId: String) {
    ov.openSheet {
        SheetTitle("Запланировано")
        val items = repo.scheduled.collectAsState().value[convId].orEmpty()
        if (items.isEmpty()) T("Ничего не запланировано", body(14f), Sg.c.muted)
        items.forEach { s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T(s.text.ifBlank { "Вложение" }, body(15f), maxLines = 2)
                    val at = parseIso(s.sendAt)
                    T(if (s.status == "failed") "Не отправлено: ${s.error ?: "ошибка сети"}" else "${Fmt.dayMonth(at)} в ${Fmt.hm(at)}", body(12.5f), if (s.status == "failed") Sg.c.danger else Sg.c.muted)
                }
                T("Отменить", body(14f, FontWeight.SemiBold), Sg.c.danger, modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { repo.cancelScheduled(convId, s.id) }.padding(10.dp))
            }
        }
    }
}

/** Вложения как в Telegram: сетка последних фото с камерой и выбором нескольких, внизу круглые кнопки. */
fun openAttach(ov: Overlays, repo: Repo, perms: ru.sguardo.app.ui.Permissions, ctx: Context, convId: String, onText: (String) -> Unit = {}, start: String = "gallery", onTemplate: () -> Unit) {
    ov.openSheet { AttachSheet(convId, onTemplate, onText, start) }
}

@Composable
fun AttachBtn(icon: String, text: String, color: Color, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by androidx.compose.animation.core.animateFloatAsState(if (pressed) .9f else 1f, spring(dampingRatio = .5f, stiffness = 600f), label = "ab")
    Column(Modifier.width(76.dp).clip(RoundedCornerShape(16.dp)).clickable(interactionSource = src, indication = null, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp).graphicsLayer { scaleX = s; scaleY = s }.clip(CircleShape).background(color), contentAlignment = Alignment.Center) { Ic(icon, Color.White) }
        Spacer(Modifier.height(6.dp))
        T(text, body(13f, FontWeight.Medium), Sg.c.fg)
    }
}

fun copyToCache(ctx: Context, uri: Uri): Triple<File, String, String>? = try {
    var name = "file"
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) name = c.getString(0) ?: name }
    val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
    val f = File(ctx.cacheDir, "up-${System.currentTimeMillis()}-$name")
    ctx.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
    Triple(f, name, mime)
} catch (_: Exception) { null }


/** Предпросмотр фото перед отправкой: тот же экран подготовки, что и для нескольких. */
fun openPhotoPreview(ov: Overlays, repo: Repo, convId: String, file: Triple<File, String, String>?, demoName: String?) {
    openMediaPrep(ov, convId, listOf(if (file != null) PrepItem(file.first, file.second, file.third) else PrepItem(null, demoName ?: "demo:0", "image/jpeg")))
}

/** Переключатель перевода исходящих: «RU → TR» и тумблер. */
@Composable
fun TranslateChipA(lang: String, on: Boolean, onToggle: () -> Unit) {
    val code = lang.take(2).uppercase()
    Row(Modifier.padding(start = 6.dp, top = 2.dp, bottom = 4.dp).height(30.dp).clip(RoundedCornerShape(15.dp)).background(CP.input).clickable(onClick = onToggle).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Ic("globe", if (on) CP.accent else CP.text3, size = 14.dp)
        Spacer(Modifier.width(6.dp))
        T(if (on) "RU → $code" else "без перевода", chatFont(12.5f, FontWeight.Medium), if (on) CP.text else CP.text3)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(26.dp, 15.dp).clip(RoundedCornerShape(8.dp)).background(if (on) CP.accent else CP.text3.copy(alpha = .35f)).padding(2.dp),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) { Box(Modifier.size(11.dp).clip(CircleShape).background(Color.White)) }
    }
}
