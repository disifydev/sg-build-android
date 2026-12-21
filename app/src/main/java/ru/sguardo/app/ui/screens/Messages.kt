package ru.sguardo.app.ui.screens

import ru.sguardo.app.ui.GROUP_P
import ru.sguardo.app.ui.klsTitle
import ru.sguardo.app.ui.inKls
import ru.sguardo.app.ui.allGroups
import ru.sguardo.app.ui.allClasses
import android.content.Intent
import android.provider.ContactsContract
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.sguardo.app.data.Conversation
import ru.sguardo.app.data.Fmt
import ru.sguardo.app.data.Load
import ru.sguardo.app.data.Repo
import ru.sguardo.app.data.obj
import ru.sguardo.app.ui.Avatar
import ru.sguardo.app.ui.DialogBtn
import ru.sguardo.app.ui.DialogSpec
import ru.sguardo.app.ui.Dot
import ru.sguardo.app.ui.EaseM3
import ru.sguardo.app.ui.EmptyState
import ru.sguardo.app.ui.ErrorState
import ru.sguardo.app.ui.HScroll
import ru.sguardo.app.ui.Ic
import ru.sguardo.app.ui.LocalNav
import ru.sguardo.app.ui.LocalOv
import ru.sguardo.app.ui.LocalRepo
import ru.sguardo.app.ui.LocalUi
import ru.sguardo.app.ui.Nets
import ru.sguardo.app.ui.OfflineBanner
import ru.sguardo.app.ui.Overlays
import ru.sguardo.app.ui.Seg
import ru.sguardo.app.ui.SkelRows
import ru.sguardo.app.ui.SubTopBar
import ru.sguardo.app.ui.T
import ru.sguardo.app.ui.TopBar
import ru.sguardo.app.ui.IconBtn
import ru.sguardo.app.ui.NetDot
import androidx.compose.animation.togetherWith
import androidx.compose.ui.focus.focusRequester
import ru.sguardo.app.ui.VGap
import ru.sguardo.app.ui.Chip
import ru.sguardo.app.ui.Hint
import ru.sguardo.app.ui.folderDot
import ru.sguardo.app.ui.lastTime
import ru.sguardo.app.ui.shadowCompat
import ru.sguardo.app.ui.theme.Sg
import ru.sguardo.app.ui.theme.body
import kotlin.math.roundToInt

fun lastText(c: Conversation): String {
    val m = c.last ?: return "Нет сообщений"
    return (if (m.isOut) "Вы: " else "") + if (m.kind == "photo" && m.text.isNotBlank()) "Фото, ${m.text}" else m.snippet
}

fun sortConvs(l: List<Conversation>) = l.sortedWith(compareByDescending<Conversation> { it.pinnedAt != null }.thenByDescending { it.pinnedAt ?: "" }.thenByDescending { lastTime(it) })

@Composable
fun MessagesScreen() {
    val repo = LocalRepo.current; val ui = LocalUi.current; val nav = LocalNav.current; val ov = LocalOv.current
    val st by repo.state.collectAsState()
    val load by repo.load.collectAsState()
    val online by repo.online.collectAsState()
    val bookV by repo.book.version.collectAsState()
    val namesOn by repo.prefs.namesFromBook.collectAsState()
    val list = rememberLazyListState()
    LaunchedEffect(ui.scrollTopSignal) { if (ui.scrollTopSignal > 0) list.animateScrollToItem(0) }
    val live = st.conversations.filter { !it.archived && !it.trashed }
    val un = live.count { it.unread > 0 }; val wt = live.count { it.last?.isOut == false || it.unread > 0 }
    val arch = st.conversations.filter { it.archived && !it.trashed }
    val q = ui.q.trim().lowercase()
    val shown = remember(st, ui.mf, ui.net, ui.fold, ui.mkls, q, bookV, namesOn) {
        var cs = live
        if (ui.mf == "unread") cs = cs.filter { it.unread > 0 }
        // «Ждут ответа»: последнее слово за клиентом или есть непрочитанные (отдельной вкладки «Непрочитанные» нет)
        if (ui.mf == "wait") cs = cs.filter { it.last?.isOut == false || it.unread > 0 }
        if (ui.net != "all") cs = cs.filter { netMatches(ui.net, it, st.channels) }
        if (ui.fold != "all") cs = cs.filter { repo.contact(it.contactId)?.folderId == ui.fold }
        if (ui.mkls != "all") cs = cs.filter { repo.contact(it.contactId)?.inKls(ui.mkls) == true }
        if (q.isNotEmpty()) cs = cs.filter { (repo.nameOfConv(it) + " " + lastText(it)).lowercase().contains(q) }
        sortConvs(cs)
    }
    var found by remember { mutableStateOf<List<ru.sguardo.app.data.SearchItem>>(emptyList()) }
    LaunchedEffect(q) { if (q.length < 2) { found = emptyList(); return@LaunchedEffect }; kotlinx.coroutines.delay(350); found = repo.search(q) }
    var searchOpen by remember { mutableStateOf(ui.q.isNotEmpty()) }
    val canArch = arch.isNotEmpty() && ui.mf == "all" && q.isEmpty() && ui.net == "all" && ui.fold == "all" && ui.mkls == "all" && !ui.selMode
    val density = LocalDensity.current
    var pull by remember { mutableFloatStateOf(0f) }
    val archMax = with(density) { 76.dp.toPx() }
    val conn = remember(canArch) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!canArch || ui.archShown) return Offset.Zero
                if (available.y > 0 && source == NestedScrollSource.UserInput) { pull = (pull + available.y * .7f).coerceAtMost(archMax); return Offset(0f, available.y) }
                if (available.y < 0 && pull > 0) { val c = maxOf(available.y, -pull); pull += c; return Offset(0f, c) }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pull > 0) { ui.archShown = pull > with(density) { 45.dp.toPx() }; pull = 0f }
                return Velocity.Zero
            }
        }
    }
    LaunchedEffect(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset) {
        if (ui.archShown && (list.firstVisibleItemIndex > 3)) ui.archShown = false
    }
    val scrolled by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 28 } }
    if (ui.selMode) androidx.activity.compose.BackHandler { ui.selMode = false; ui.sel = emptySet() }
    else if (searchOpen) androidx.activity.compose.BackHandler { searchOpen = false; ui.q = "" }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            androidx.compose.animation.AnimatedContent(if (ui.selMode) 2 else if (searchOpen) 1 else 0, transitionSpec = {
                fadeIn(tween(160)) togetherWith androidx.compose.animation.fadeOut(tween(100))
            }, label = "chatsbar") { mode ->
                when (mode) {
                    2 -> SelBar()
                    1 -> SearchBar(ui.q, { ui.q = it }) { searchOpen = false; ui.q = "" }
                    else -> TopBar("Чаты", scrolled) {
                        IconBtn("search", { searchOpen = true })
                        ChatsOverflow()
                    }
                }
            }
            LazyColumn(Modifier.fillMaxSize().nestedScroll(conn), state = list) {
                item(key = "head") {
                    if (!online) OfflineBanner()
                    Column(Modifier.padding(top = 4.dp)) {
                        // «Непрочитанные» убрали: новые и так видны по счётчикам, «Ждут ответа» покрывает их (21.12)
                        Seg(listOf(Triple("all", "Все", 0), Triple("wait", "Ждут ответа", wt)), if (ui.mf == "unread") "all" else ui.mf, { ui.mf = it })
                        Row(Modifier.padding(top = 12.dp, bottom = 8.dp)) { FilterChips() }
                    }
                }
                when {
                    load == Load.Loading -> item { SkelRows(7, 56.dp) }
                    load == Load.Error && st.conversations.isEmpty() -> item { ErrorState({ repo.retry() }) }
                    st.conversations.isEmpty() -> item { EmptyState("inbox", "Чатов пока нет", "Переписки из Telegram, WhatsApp, VK, MAX и других сетей появятся здесь, когда клиенты напишут") }
                    else -> {
                        if (canArch) item(key = "arch") {
                            val target = if (ui.archShown) archMax else pull
                            val h by animateDpAsState(with(density) { target.toDp() }, if (pull > 0) spring(stiffness = 10_000f) else tween(450, easing = EaseM3), label = "arch")
                            Box(Modifier.fillMaxWidth().height(h).graphicsLayer { alpha = (target / archMax).coerceIn(0f, 1f) }) {
                                Row(Modifier.fillMaxWidth().height(76.dp).clickable { nav.go("archive") }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(56.dp).background(Sg.c.cHigh, CircleShape), contentAlignment = Alignment.Center) { Ic("archive", Sg.c.muted, size = 24.dp) }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        T("Архив", body(16.5f, FontWeight.SemiBold))
                                        T(arch.joinToString(", ") { repo.nameOfConv(it) }, body(15f), Sg.c.muted, maxLines = 1)
                                    }
                                }
                            }
                        }
                        if (shown.isEmpty() && found.isEmpty()) item {
                            if (q.isNotEmpty()) EmptyState("search", "Ничего не нашли", "По запросу «${ui.q.trim()}» чатов нет")
                            else EmptyState("chat", "Здесь пока нет чатов", "Снимите фильтр или выберите другую папку")
                        }
                        items(shown, key = { it.id }) { c -> ChatRow(c, archived = false, modifier = Modifier.animateItem()) }
                        if (found.isNotEmpty()) {
                            item { T("В сообщениях", body(14f, FontWeight.Medium), Sg.c.primary, modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp)) }
                            items(found, key = { "s" + it.messageId }) { f ->
                                Row(Modifier.fillMaxWidth().clickable { nav.chat(f.conversationId) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Avatar(f.name, 48.dp, f.network)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row { T(f.name, body(16f, FontWeight.SemiBold), maxLines = 1, modifier = Modifier.weight(1f)); T(Fmt.listTime(ru.sguardo.app.data.parseIso(f.at)), body(13f), Sg.c.muted) }
                                        T((if (f.dir == "out") "Вы: " else "") + f.snippet, body(14.5f), Sg.c.muted, maxLines = 2)
                                    }
                                }
                            }
                        }
                    }
                }
                item { VGap(120.dp) }
            }
        }
        // FAB «Новое сообщение» (M3: 56dp, угол 16dp, primaryContainer); поднимается над снекбаром
        val lift by animateDpAsState(if (ru.sguardo.app.ui.Snack.shown) 64.dp else 0.dp, tween(250, easing = EaseM3), label = "fab")
        androidx.compose.animation.AnimatedVisibility(!ui.selMode && !searchOpen, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 32.dp).offset(y = -lift),
            enter = scaleIn(tween(200)) + fadeIn(tween(200)), exit = androidx.compose.animation.scaleOut(tween(150)) + androidx.compose.animation.fadeOut(tween(150))) {
            Box(Modifier.size(56.dp).shadowCompat(3.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(Sg.c.pc).semantics { contentDescription = "Новое сообщение" }.clickable { ov.openSheet { NewMessageSheet() } },
                contentAlignment = Alignment.Center) { Ic("edit", Sg.c.onPc, size = 24.dp) }
        }
    }
}

/** «Новое сообщение»: выбрать, кому написать. */
@Composable
fun androidx.compose.foundation.layout.ColumnScope.NewMessageSheet() {
    val repo = LocalRepo.current; val nav = LocalNav.current; val ov = LocalOv.current; val perms = ru.sguardo.app.ui.LocalPerms.current
    val st by repo.state.collectAsState()
    var q by remember { mutableStateOf("") }
    var bookOk by remember { mutableStateOf(repo.book.granted()) }
    var busy by remember { mutableStateOf<String?>(null) }
    val qt = q.trim()
    val digits = qt.filter { it.isDigit() }
    val isPhone = digits.length >= 8 && qt.all { it.isDigit() || it in "+-() " }
    val uname = qt.removePrefix("@").removePrefix("https://t.me/").removePrefix("t.me/")
    val isUser = !isPhone && (qt.startsWith("@") || qt.contains("t.me/") || Regex("^[A-Za-z][A-Za-z0-9_]{3,31}$").matches(qt)) && Regex("^[A-Za-z0-9_]{4,32}$").matches(uname)
    // открыть новый чат: сервер ищет человека в сети и заводит пустой диалог
    val start: (String, String?, String?, String?) -> Unit = { net, user, phone, name ->
        if (busy == null) { busy = net + (user ?: phone ?: ""); repo.scope.launch {
            val id = repo.startChat(net, user, phone, name); busy = null
            if (id != null) { ov.closeSheet(); nav.chat(id) }
        } }
    }
    ru.sguardo.app.ui.SheetTitle("Новое сообщение")
    ru.sguardo.app.ui.SField(q, { q = it }, "Имя, номер или @имя в Telegram", "search")
    VGap(8.dp)
    Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
        if (isUser) StartRow("telegram", "Написать в Telegram", "@$uname", busy == "telegram$uname") { start("telegram", uname, null, null) }
        if (isPhone) {
            StartRow("telegram", "Написать в Telegram", "+$digits", busy == "telegram+$digits" || busy == "telegram$digits") { start("telegram", null, digits, null) }
            StartRow("whatsapp", "Написать в WhatsApp", "+$digits", busy == "whatsapp$digits") { start("whatsapp", null, digits, null) }
        }
        val l = st.conversations.filter { !it.trashed && repo.nameOfConv(it).contains(qt, true) }.sortedBy { repo.nameOfConv(it) }.take(if (qt.isEmpty()) 30 else 15)
        if (l.isNotEmpty()) T("Чаты", body(13f, FontWeight.Medium), Sg.c.muted, modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp))
        l.forEach { c ->
            Row(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(12.dp)).clickable { ov.closeSheet(); nav.chat(c.id) }.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(repo.nameOfConv(c), 44.dp, c.network, ring = Sg.c.cLow, url = repo.contact(c.contactId)?.avatar)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    T(repo.nameOfConv(c), body(16f, FontWeight.Medium), maxLines = 1)
                    T(Nets.name(c.network), body(13f), Sg.c.muted, maxLines = 1)
                }
            }
        }
        // контакты телефона: у каждого кнопки Telegram и WhatsApp, проверка при нажатии
        T("Контакты телефона", body(13f, FontWeight.Medium), Sg.c.muted, modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp))
        if (!bookOk) T("Разрешить доступ к контактам", body(15f, FontWeight.Medium), Sg.c.primary, modifier = Modifier.clip(RoundedCornerShape(12.dp))
            .clickable { perms.contacts { ok -> bookOk = ok || repo.book.granted(); if (bookOk) repo.book.refresh() } }.padding(horizontal = 4.dp, vertical = 10.dp))
        else {
            val book = remember(qt) { repo.book.search(qt, 40) }
            if (book.isEmpty()) T(if (qt.isEmpty()) "В телефоне нет контактов с номерами" else "В контактах телефона не нашли", body(14f), Sg.c.muted, modifier = Modifier.padding(4.dp))
            book.forEach { (name, num) ->
                val d = num.filter { it.isDigit() }.let { if (it.length == 11 && it.startsWith("8")) "7" + it.drop(1) else it }
                Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(name, 40.dp, ring = Sg.c.cLow)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { T(name, body(15.5f, FontWeight.Medium), maxLines = 1); T(num, body(12.5f), Sg.c.muted, maxLines = 1) }
                    NetPick("telegram", busy == "telegram$d") { start("telegram", null, d, name) }
                    Spacer(Modifier.width(8.dp))
                    NetPick("whatsapp", busy == "whatsapp$d") { start("whatsapp", null, d, name) }
                }
            }
        }
        T("Telegram ищет номер, добавляя его в контакты вашего аккаунта. В Instagram первым написать нельзя по правилам Instagram.", body(12f), Sg.c.faint,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 8.dp))
    }
}

/** Строка «Написать в …» для номера или @имени. */
@Composable
private fun StartRow(net: String, title: String, sub: String, busy: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = !busy, onClick = onClick).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        ru.sguardo.app.ui.NetDot(net, 40.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) { T(title, body(16f, FontWeight.Medium), Sg.c.primary, maxLines = 1); T(sub, body(13f), Sg.c.muted, maxLines = 1) }
        if (busy) androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), color = Sg.c.primary, strokeWidth = 2.dp)
    }
}

/** Кнопка сети у контакта из телефонной книги. */
@Composable
private fun NetPick(net: String, busy: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(enabled = !busy, onClick = onClick).semantics { contentDescription = "Написать в ${Nets.name(net)}" }, contentAlignment = Alignment.Center) {
        if (busy) androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), color = Sg.c.primary, strokeWidth = 2.dp)
        else ru.sguardo.app.ui.NetDot(net, 30.dp)
    }
}

/** Поиск в верхней панели: стрелка назад и поле (M3 search view во всю ширину). */
@Composable
fun SearchBar(value: String, onChange: (String) -> Unit, placeholder: String = "Поиск", onClose: () -> Unit) {
    val fr = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    Row(Modifier.fillMaxWidth().background(Sg.c.surface).windowInsetsPadding(WindowInsets.statusBars).height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn("arrowL", onClose)
        Box(Modifier.weight(1f).padding(start = 4.dp)) {
            if (value.isEmpty()) T(placeholder, body(16f), Sg.c.muted)
            BasicTextField(value, onChange, singleLine = true, textStyle = body(16f).copy(color = Sg.c.fg), cursorBrush = SolidColor(Sg.c.primary),
                modifier = Modifier.fillMaxWidth().focusRequester(fr))
        }
        if (value.isNotEmpty()) IconBtn("x", { onChange("") }, tint = Sg.c.muted)
    }
}

/** Панель выбора чатов (Android): закрыть, сколько выбрано, прочитать, закрепить, в папку, в архив, удалить. */
@Composable
private fun SelBar() {
    val repo = LocalRepo.current; val ui = LocalUi.current; val ov = LocalOv.current
    val st by repo.state.collectAsState()
    val ids = ui.sel.toList()
    fun done() { ui.selMode = false; ui.sel = emptySet() }
    var fOpen by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().background(Sg.c.sc).windowInsetsPadding(WindowInsets.statusBars).height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn("x", { done() }, tint = Sg.c.onSc)
        T(ids.size.toString(), ru.sguardo.app.ui.theme.titleL(), Sg.c.onSc, modifier = Modifier.padding(start = 8.dp))
        Spacer(Modifier.weight(1f))
        val en = ids.isNotEmpty()
        val tint = if (en) Sg.c.onSc else Sg.c.onSc.copy(alpha = .38f)
        IconBtn("chatCheck", { if (en) { ids.forEach { repo.markRead(it) }; repo.toast(if (ids.size == 1) "Чат прочитан" else "Прочитано: ${ids.size}"); done() } }, tint = tint)
        IconBtn("pin", {
            if (!en) return@IconBtn
            val on = ids.any { repo.conv(it)?.pinnedAt == null }
            ids.forEach { repo.setConvFlag(it, "pinned", on) }
            repo.toast(if (on) (if (ids.size == 1) "Чат закреплён наверху" else "Закреплено: ${ids.size}") else "Откреплено"); done()
        }, tint = tint)
        Box {
            IconBtn("folder", { if (en) fOpen = true }, tint = tint)
            DropdownMenu(fOpen, { fOpen = false }, containerColor = Sg.c.c, shape = RoundedCornerShape(4.dp)) {
                st.folders.forEach { f ->
                    MenuItem(f.name, null, lead = { Ic("folder", folderDot(f), size = 24.dp) }) {
                        fOpen = false
                        ids.forEach { id -> repo.conv(id)?.let { c -> repo.act(obj("type" to "move", "contactId" to c.contactId, "folderId" to f.id)) } }
                        repo.toast("Перенесли в «${f.name}»"); done()
                    }
                }
            }
        }
        IconBtn("archive", {
            if (!en) return@IconBtn
            ids.forEach { repo.setConvFlag(it, "archived", true) }
            repo.toast(if (ids.size == 1) "Чат в архиве" else "В архиве: ${ids.size}", undo = { ids.forEach { repo.setConvFlag(it, "archived", false) } }); done()
        }, tint = tint)
        IconBtn("trash", {
            if (!en) return@IconBtn
            val n = ids.size
            ov.confirm(DialogSpec(if (n == 1) "Удалить чат?" else "Удалить $n ${Fmt.plural(n, "чат", "чата", "чатов")}?",
                "${if (n == 1) "Чат исчезнет" else "Чаты исчезнут"} из Sguardo. У ${if (n == 1) "клиента" else "клиентов"} переписка останется в их мессенджерах.",
                icon = "trash", buttons = listOf(DialogBtn(if (n == 1) "Удалить" else "Удалить $n", danger = true) {
                    val snapshot = repo.state.value
                    ids.forEach { id -> repo.conv(id)?.let { c -> repo.act(obj("type" to "removeContact", "contactId" to c.contactId)) } }
                    repo.toast(if (n == 1) "Чат удалён" else "Удалено: $n", undo = if (repo.demo.value) ({ repo.state.value = snapshot }) else null)
                    done()
                })))
        }, tint = tint)
    }
}

/** Меню «⋮» в шапке «Чатов». */
@Composable
private fun ChatsOverflow() {
    val repo = LocalRepo.current; val ui = LocalUi.current; val nav = LocalNav.current
    val st by repo.state.collectAsState()
    var open by remember { mutableStateOf(false) }
    Box {
        IconBtn("morev", { open = true })
        DropdownMenu(open, { open = false }, containerColor = Sg.c.c, shape = RoundedCornerShape(4.dp)) {
            MenuItem("Выбрать чаты", "selc") { open = false; ui.selMode = true; ui.sel = emptySet() }
            MenuItem("Изменить папки", "folderEdit") { open = false; nav.go("folders") }
            MenuItem("Архив", "archive") { open = false; nav.go("archive") }
            MenuItem("Прочитать все", "chatCheck") {
                open = false
                val l = st.conversations.filter { it.unread > 0 && !it.trashed }
                l.forEach { repo.markRead(it.id) }
                repo.toast(if (l.isEmpty()) "Непрочитанных нет" else "Все чаты прочитаны")
            }
        }
    }
}

/** «Все аккаунты», «Все папки» и «Все классы» под переключателем (M3 filter chips с меню). */
/** Фильтр списка: сеть (telegram) или один аккаунт «ch:<id>»; отключённый аккаунт не прячет все чаты. */
fun netMatches(net: String, c: ru.sguardo.app.data.Conversation, channels: List<ru.sguardo.app.data.Channel>): Boolean {
    if (net == "all") return true
    if (net.startsWith("ch:")) {
        val id = net.removePrefix("ch:")
        return channels.none { it.id == id } || c.channelId == id
    }
    return c.network == net
}

@Composable
private fun FilterChips() {
    val repo = LocalRepo.current; val ui = LocalUi.current; val nav = LocalNav.current
    val st by repo.state.collectAsState()
    var netOpen by remember { mutableStateOf(false) }
    var foldOpen by remember { mutableStateOf(false) }
    var klsOpen by remember { mutableStateOf(false) }
    val classes = remember(st) { allClasses(repo, st) }
    val groups = remember(st) { allGroups(repo, st) }
    val nets = (Nets.keys + st.conversations.map { it.network }).distinct()
    val fo = st.folders.firstOrNull { it.id == ui.fold }
    HScroll {
        Box {
            // фильтр: сеть или один аккаунт «ch:<id>» (у Ксении два Telegram — переключение между ними)
            val selCh = if (ui.net.startsWith("ch:")) st.channels.firstOrNull { it.id == ui.net.removePrefix("ch:") } else null
            val chipNet = selCh?.type ?: ui.net
            Chip(if (ui.net == "all") "Все аккаунты" else selCh?.name ?: Nets.name(ui.net), on = ui.net != "all", trailingIcon = "chevD",
                leading = if (ui.net != "all") { { NetDot(chipNet, 18.dp) } } else null) { netOpen = true }
            DropdownMenu(netOpen, { netOpen = false }, containerColor = Sg.c.c, shape = RoundedCornerShape(4.dp)) {
                MenuItem("Все аккаунты", "link", checked = ui.net == "all") { ui.net = "all"; netOpen = false }
                HorizontalDivider(color = Sg.c.ov, modifier = Modifier.padding(vertical = 8.dp))
                nets.forEach { n ->
                    val used = st.conversations.filter { it.network == n }.mapNotNull { it.channelId }.toSet()
                    val accs = st.channels.filter { it.id in used }
                    MenuItem(if (accs.size > 1) Nets.name(n) + " · все" else Nets.name(n), null, checked = ui.net == n, lead = { NetDot(n, 24.dp) }) { ui.net = n; netOpen = false }
                    if (accs.size > 1) accs.forEach { ch ->
                        MenuItem(ch.name.ifBlank { Nets.name(n) }, null, checked = ui.net == "ch:${ch.id}", lead = { NetDot(n, 18.dp) }) { ui.net = "ch:${ch.id}"; netOpen = false }
                    }
                }
            }
        }
        Box {
            Chip(fo?.name ?: "Все папки", on = fo != null, trailingIcon = "chevD", leading = if (fo != null) { { Dot(folderDot(fo)) } } else null) { foldOpen = true }
            DropdownMenu(foldOpen, { foldOpen = false }, containerColor = Sg.c.c, shape = RoundedCornerShape(4.dp)) {
                MenuItem("Все папки", "folder", checked = ui.fold == "all") { ui.fold = "all"; foldOpen = false }
                HorizontalDivider(color = Sg.c.ov, modifier = Modifier.padding(vertical = 8.dp))
                st.folders.forEach { f -> MenuItem(f.name, null, checked = ui.fold == f.id, lead = { Ic("folder", folderDot(f), size = 24.dp) }) { ui.fold = f.id; foldOpen = false } }
                HorizontalDivider(color = Sg.c.ov, modifier = Modifier.padding(vertical = 8.dp))
                MenuItem("Настроить папки", "folderEdit") { foldOpen = false; nav.go("folders") }
            }
        }
        if (ru.sguardo.app.ui.tutorOn()) Box {
            Chip(if (ui.mkls == "all") "Все классы" else klsTitle(ui.mkls), on = ui.mkls != "all", trailingIcon = "chevD") { klsOpen = true }
            DropdownMenu(klsOpen, { klsOpen = false }, containerColor = Sg.c.c, shape = RoundedCornerShape(4.dp)) {
                MenuItem("Все классы", "grid", checked = ui.mkls == "all") { ui.mkls = "all"; klsOpen = false }
                if (classes.isNotEmpty()) HorizontalDivider(color = Sg.c.ov, modifier = Modifier.padding(vertical = 8.dp))
                classes.forEach { k -> MenuItem(k, "book", checked = ui.mkls == k) { ui.mkls = k; klsOpen = false } }
                if (groups.isNotEmpty()) {
                    HorizontalDivider(color = Sg.c.ov, modifier = Modifier.padding(vertical = 8.dp))
                    groups.forEach { g -> val key = GROUP_P + g; MenuItem(g, "users", checked = ui.mkls == key) { ui.mkls = key; klsOpen = false } }
                }
                if (classes.isEmpty() && groups.isEmpty()) MenuItem("Классов пока нет", null) { klsOpen = false; nav.go("folders") }
                HorizontalDivider(color = Sg.c.ov, modifier = Modifier.padding(vertical = 8.dp))
                MenuItem("Настроить классы", "tune") { klsOpen = false; nav.go("folders") }
            }
        }
    }
}

/** Пункт меню M3: 48dp, иконка 24dp onSurfaceVariant, текст bodyLarge 16, у выбранного галочка справа; опасные — цветом error. */
@Composable
fun MenuItem(text: String, icon: String?, dot: Color? = null, checked: Boolean = false, danger: Boolean = false, lead: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val col = if (danger) Sg.c.danger else Sg.c.fg
    val lead2: (@Composable () -> Unit)? = lead ?: if (dot != null) { { Dot(dot, 12.dp, modifier = Modifier.padding(horizontal = 6.dp)) } } else if (icon != null) { { Ic(icon, if (danger) Sg.c.danger else Sg.c.muted, size = 24.dp) } } else null
    val trail: (@Composable () -> Unit)? = if (checked) { { Ic("check", Sg.c.muted, size = 24.dp) } } else null
    DropdownMenuItem(
        text = { T(text, body(16f), col, maxLines = 1) },
        leadingIcon = lead2,
        trailingIcon = trail,
        onClick = onClick, modifier = Modifier.height(48.dp).widthIn(min = 200.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
    )
}

/** Строка чата (как в Telegram для Android): 76dp, аватар 56dp со значком сети, имя 16.5, время 13, превью 15, счётчик 22dp.
 *  Вправо — закрепить; влево — без звука, в архив, удалить; долгое нажатие — выбор чатов. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatRow(c: Conversation, archived: Boolean, modifier: Modifier = Modifier) {
    val repo = LocalRepo.current; val nav = LocalNav.current; val ov = LocalOv.current; val ui = LocalUi.current
    val contact = repo.contact(c.contactId)
    val name = repo.nameOf(contact)
    val fromBook = repo.bookName(contact) != null
    val density = LocalDensity.current
    val openW = with(density) { 240.dp.toPx() }
    val armW = with(density) { 70.dp.toPx() }
    val x = remember(c.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var base by remember { mutableFloatStateOf(0f) }
    val selected = c.id in ui.sel
    val selBg by androidx.compose.animation.animateColorAsState(if (selected) Sg.c.sc else Sg.c.surface, tween(160), label = "selbg")
    fun toggle() { ui.sel = if (selected) ui.sel - c.id else ui.sel + c.id }
    Box(modifier.fillMaxWidth().height(76.dp)) {
        if (x.value != 0f) Row(Modifier.fillMaxSize()) {
            if (x.value > 0) Box(Modifier.fillMaxHeight().weight(1f).background(Sg.c.primary), contentAlignment = Alignment.CenterStart) {
                val armed = x.value > armW
                Column(Modifier.width(96.dp).graphicsLayer { scaleX = if (armed) 1.15f else 1f; scaleY = if (armed) 1.15f else 1f }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Ic("pin", Sg.c.onPrimary); T(if (c.pinnedAt != null) "Открепить" else "Закрепить", body(12f, FontWeight.Medium), Sg.c.onPrimary)
                }
            } else {
                Spacer(Modifier.weight(1f))
                SwipeBtn(if (c.muted) "bell" else "bellOff", if (c.muted) "Со звуком" else "Без звука", Color(0xFFC27A1A)) {
                    scope.launch { x.animateTo(0f, tween(300, easing = EaseM3)) }; base = 0f
                    repo.setConvFlag(c.id, "muted", !c.muted, if (c.muted) "Уведомления из чата включены" else "Уведомления из чата выключены")
                }
                SwipeBtn("archive", if (archived) "Вернуть" else "В архив", Color(0xFF79746B)) {
                    scope.launch { x.animateTo(0f, tween(300)) }; base = 0f
                    val was = c.archived
                    repo.setConvFlag(c.id, "archived", !was, if (!was) "Чат в архиве" else "Чат вернулся из архива",
                        undo = { repo.setConvFlag(c.id, "archived", was) })
                }
                SwipeBtn("trash", "Удалить", Color(0xFFB3261E)) {
                    scope.launch { x.animateTo(0f, tween(300)) }; base = 0f
                    askDeleteChat(repo, ov, c.id)
                }
            }
        }
        Row(
            Modifier.fillMaxSize().offset { IntOffset(x.value.roundToInt(), 0) }.background(selBg)
                .pointerInput(c.id, ui.selMode) {
                    if (ui.selMode) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val v = x.value
                            val to = if (base == 0f && v > armW) 0f else if (v < -90f * density.density) -openW else 0f
                            scope.launch { x.animateTo(to, tween(320, easing = EaseM3)) }
                            if (base == 0f && v > armW) repo.setConvFlag(c.id, "pinned", c.pinnedAt == null, if (c.pinnedAt == null) "Чат закреплён наверху" else "Чат откреплён")
                            base = to
                        },
                        onDragCancel = { scope.launch { x.animateTo(base, tween(300)) } },
                    ) { ch, dx ->
                        ch.consume()
                        var nx = x.value + dx
                        if (nx > 80 * density.density) nx = x.value + dx * .25f
                        if (nx < -openW) nx = x.value + dx * .25f
                        if (base == -openW && nx > 0) nx = 0f
                        scope.launch { x.snapTo(nx) }
                    }
                }
                .combinedClickable(onClick = {
                    when {
                        ui.selMode -> toggle()
                        base != 0f -> { scope.launch { x.animateTo(0f, tween(300, easing = EaseM3)) }; base = 0f }
                        else -> nav.chat(c.id)
                    }
                }, onLongClick = {
                    if (base != 0f) return@combinedClickable
                    if (!ui.selMode) { ui.selMode = true; ui.sel = setOf(c.id) } else toggle()
                })
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                Avatar(if (contact?.phone != null && !fromBook && name == contact.phone) contact.phone else name, 56.dp, c.network, ring = selBg, url = contact?.avatar)
                // отметка выбранного чата
                androidx.compose.animation.AnimatedVisibility(selected, Modifier.align(Alignment.BottomEnd).offset(3.dp, 3.dp),
                    enter = scaleIn(spring(dampingRatio = .6f, stiffness = 600f)), exit = androidx.compose.animation.scaleOut(tween(120))) {
                    Box(Modifier.size(24.dp).background(selBg, CircleShape).padding(2.dp).background(Sg.c.primary, CircleShape), contentAlignment = Alignment.Center) {
                        Ic("check", Sg.c.onPrimary, size = 14.dp)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        T(name, body(16.5f, FontWeight.SemiBold), maxLines = 1, modifier = Modifier.weight(1f, false))
                        if (fromBook) { Spacer(Modifier.width(5.dp)); Ic("book", Sg.c.primary.copy(alpha = .8f), size = 14.dp) }
                        if (c.muted) { Spacer(Modifier.width(5.dp)); Ic("bellOff", Sg.c.faint, size = 14.dp) }
                    }
                    Spacer(Modifier.width(8.dp))
                    val lm = c.last
                    if (lm != null && lm.isOut) { Ic(if (lm.pending) "clock" else "checks", Sg.c.primary, size = 16.dp); Spacer(Modifier.width(4.dp)) }
                    T(Fmt.listTime(lastTime(c)), body(13f), Sg.c.muted)
                }
                Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    val typing by repo.typing.collectAsState()
                    val tp = typing[c.id]
                    if (tp != null) T(if (tp.first == "recording") "записывает…" else "печатает…", body(15f), Sg.c.primary, modifier = Modifier.weight(1f), maxLines = 1)
                    else {
                        val m = c.last
                        val fg = Sg.c.fg
                        val txt = if (m == null) androidx.compose.ui.text.AnnotatedString("Нет сообщений") else androidx.compose.ui.text.buildAnnotatedString {
                            if (m.isOut) { pushStyle(androidx.compose.ui.text.SpanStyle(color = fg)); append("Вы: "); pop() }
                            append(if (m.kind == "photo" && m.text.isNotBlank()) "Фото, ${m.text}" else m.snippet)
                        }
                        androidx.compose.material3.Text(txt, style = body(15f), color = Sg.c.muted, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    }
                    if (c.unread > 0) {
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.height(22.dp).widthIn(min = 22.dp).background(if (c.muted) Sg.c.faint else Sg.c.primary, RoundedCornerShape(11.dp)).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                            T(c.unread.toString(), body(12.5f, FontWeight.SemiBold), if (c.muted) Sg.c.surface else Sg.c.onPrimary)
                        }
                    } else if (c.pinnedAt != null) { Spacer(Modifier.width(8.dp)); Ic("pin", Sg.c.faint, size = 16.dp) }
                }
            }
        }
    }
}

@Composable
private fun SwipeBtn(icon: String, text: String, bg: Color, onClick: () -> Unit) {
    Column(Modifier.width(80.dp).fillMaxHeight().background(bg).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Ic(icon, Color.White, size = 24.dp); Spacer(Modifier.height(4.dp)); T(text, body(12f, FontWeight.Medium), Color.White, maxLines = 1)
    }
}

/** Удаление чата: диалог Material с галочкой «Также удалить для собеседника в Telegram». */
fun askDeleteChat(repo: Repo, ov: Overlays, convId: String, after: () -> Unit = {}) {
    val c = repo.conv(convId) ?: return
    val name = repo.nameOfConv(c)
    ov.confirm(DialogSpec("Удалить чат?", "Чат с «$name» исчезнет из Sguardo вместе с карточкой клиента. У клиента переписка останется в его мессенджере.", icon = "trash",
        check = if (c.network == "telegram") "Также удалить для собеседника в Telegram" else null,
        buttons = listOf(DialogBtn("Удалить", danger = true) { both ->
            val snapshot = repo.state.value
            repo.act(obj("type" to "removeContact", "contactId" to c.contactId),
                ok = if (both && !repo.demo.value) "Чат удалён. У собеседника он останется: сервер пока не удаляет у обоих" else if (both) "Чат удалён у вас и у собеседника" else "Чат удалён",
                undo = if (repo.demo.value && !both) ({ repo.state.value = snapshot }) else null)
            after()
        })))
}

/** Долгое нажатие на чат: предпросмотр последних сообщений и быстрые действия. */
@Composable
fun ChatPreview(convId: String, close: () -> Unit) {
    val repo = LocalRepo.current; val nav = LocalNav.current; val ov = LocalOv.current
    val ctx = LocalContext.current
    val c = repo.conv(convId) ?: return
    val contact = repo.contact(c.contactId)
    val inBook = repo.bookName(contact) != null
    androidx.activity.compose.BackHandler(onBack = close)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .32f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close)) {
        AnimatedVisibility(true, enter = fadeIn(tween(260)) + scaleIn(spring(dampingRatio = .7f, stiffness = 380f), initialScale = .95f)) {
            Column(Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 16.dp, end = 16.dp, top = 10.dp)) {
                Column(Modifier.fillMaxWidth().height(318.dp).shadowCompat(20.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(Sg.c.surface)
                    .clickable { close(); nav.chat(convId) }) {
                    Row(Modifier.fillMaxWidth().background(Sg.c.c).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(repo.nameOf(contact), 40.dp, c.network, ring = Sg.c.c, url = contact?.avatar)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            T(repo.nameOf(contact), body(15f, FontWeight.SemiBold), maxLines = 1)
                            T(Nets.name(c.network) + (contact?.handle?.let { " · $it" } ?: ""), body(12f), Sg.c.muted, maxLines = 1)
                        }
                    }
                    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom)) {
                        val ms = repo.messages(convId).takeLast(6)
                        ms.forEachIndexed { i, m -> Bubble(m, c, ms.getOrNull(i - 1), compact = true) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max).widthIn(min = 236.dp).shadowCompat(6.dp, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp)).background(Sg.c.c).padding(vertical = 8.dp)) {
                    PvItem(if (inBook) "В контактах телефона" else "Добавить в контакты", if (inBook) "check" else "userPlus") {
                        close(); if (!inBook) addToPhoneBook(ctx, repo.nameOf(contact), contact?.phone)
                    }
                    PvItem(if (c.pinnedAt != null) "Открепить" else "Закрепить", "pin") { close(); repo.setConvFlag(c.id, "pinned", c.pinnedAt == null, if (c.pinnedAt == null) "Чат закреплён наверху" else "Чат откреплён") }
                    PvItem(if (c.muted) "Включить уведомления" else "Выключить уведомления", if (c.muted) "bell" else "bellOff") {
                        close(); repo.setConvFlag(c.id, "muted", !c.muted, if (c.muted) "Уведомления из чата включены" else "Уведомления из чата выключены")
                    }
                    PvItem("Пометить как новое", "chat") { close(); repo.markUnread(c.id) }
                    PvItem("Удалить", "trash", danger = true) { close(); askDeleteChat(repo, ov, c.id) }
                }
            }
        }
    }
}

@Composable
fun PvItem(text: String, icon: String, danger: Boolean = false, onClick: () -> Unit) {
    val col = if (danger) Sg.c.danger else Sg.c.fg
    Row(Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onClick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(icon, if (danger) Sg.c.danger else Sg.c.muted, size = 24.dp); Spacer(Modifier.width(12.dp)); T(text, body(16f), col, maxLines = 1, modifier = Modifier.padding(end = 12.dp))
    }
}

/** «Добавить в контакты»: системная вставка контакта с именем и номером. */
fun addToPhoneBook(ctx: android.content.Context, name: String, phone: String?, note: String? = null) {
    val i = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
        putExtra(ContactsContract.Intents.Insert.NAME, name)
        if (!phone.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, phone)
        if (!note.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.NOTES, note)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try { ctx.startActivity(i) } catch (_: Exception) {}
}

@Composable
fun ArchiveScreen() {
    val repo = LocalRepo.current; val nav = LocalNav.current
    val st by repo.state.collectAsState()
    val a = sortConvs(st.conversations.filter { it.archived && !it.trashed })
    Column(Modifier.fillMaxSize().background(Sg.c.surface)) {
        SubTopBar("Архив", { nav.back() })
        if (a.isEmpty()) EmptyState("archive", "Архив пуст", "Смахните чат влево и нажмите «В архив»")
        else LazyColumn {
            item { Hint("Сюда попадают чаты, которые вы убрали из списка. Новые сообщения в них приходят без звука.", Modifier.padding(top = 0.dp)) }
            items(a, key = { it.id }) { ChatRow(it, archived = true, modifier = Modifier.animateItem()) }
        }
    }
}
