package ru.sguardo.app.ui.screens

import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import ru.sguardo.app.ui.groups
import ru.sguardo.app.ui.allGroups
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.using
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ru.sguardo.app.data.Clock
import ru.sguardo.app.data.Fmt
import ru.sguardo.app.data.LinkSuggestion
import ru.sguardo.app.data.Message
import ru.sguardo.app.data.isoOf
import ru.sguardo.app.data.obj
import ru.sguardo.app.ui.Avatar
import ru.sguardo.app.ui.Btn
import ru.sguardo.app.ui.BtnKind
import ru.sguardo.app.ui.CLASS_P
import ru.sguardo.app.ui.Dot
import ru.sguardo.app.ui.EmptyState
import ru.sguardo.app.ui.Gi
import ru.sguardo.app.ui.Grp
import ru.sguardo.app.ui.Hint
import ru.sguardo.app.ui.IconBtn
import ru.sguardo.app.ui.Ic
import ru.sguardo.app.ui.LocalNav
import ru.sguardo.app.ui.LocalOv
import ru.sguardo.app.ui.LocalPerms
import ru.sguardo.app.ui.LocalRepo
import ru.sguardo.app.ui.Nets
import ru.sguardo.app.ui.SgSwitch
import ru.sguardo.app.ui.SubTopBar
import ru.sguardo.app.ui.T
import ru.sguardo.app.ui.VGap
import ru.sguardo.app.ui.allClasses
import ru.sguardo.app.ui.classKey
import ru.sguardo.app.ui.classes
import ru.sguardo.app.ui.folderDot
import ru.sguardo.app.ui.lastTime
import ru.sguardo.app.ui.NetDot
import ru.sguardo.app.ui.DialogSpec
import ru.sguardo.app.ui.DialogBtn
import ru.sguardo.app.data.parseIso
import ru.sguardo.app.ui.theme.Sg
import ru.sguardo.app.ui.theme.body
import ru.sguardo.app.ui.theme.disp

fun copyText(ctx: Context, s: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("text", s))
}

/** Профиль клиента как в Telegram для Android (макет A24): аватар, имя, плитки «Чат / Счёт / Звук / Ещё»,
 *  значения с подписью снизу, заметка, вкладки «Оплаты / Медиа / Файлы / Голосовые», блокировка и удаление. Звонков нет. */
@Composable
fun ProfileScreen(id: String) {
    val repo = LocalRepo.current; val nav = LocalNav.current; val ov = LocalOv.current
    val ctx = LocalContext.current
    val st by repo.state.collectAsState()
    val sugg by repo.suggestions.collectAsState()
    val conv = st.conversations.firstOrNull { it.id == id }
    if (conv == null) { Column(Modifier.fillMaxSize().background(Sg.c.surface)) { SubTopBar("", { nav.back() }); EmptyState("user", "Клиент не найден", "Возможно, чат удалили") }; return }
    val c = repo.contact(conv.contactId)
    val name = repo.nameOf(c)
    val inBook = repo.bookName(c) != null
    LaunchedEffect(id) { repo.loadSuggestions(); repo.loadHistory(id) }
    var ptab by remember { mutableStateOf("pays") }
    var demoMerged by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val pr = repo.presence.collectAsState().value[id]
    Column(Modifier.fillMaxSize().background(Sg.c.surface)) {
        SubTopBar("", { nav.back() }, scrolled = scroll.value > 28) {
            IconBtn("edit", { nav.go("editc/$id") })
            ChatMenu(conv, inChat = false)
        }
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val s = remember { Animatable(.4f) }
                LaunchedEffect(Unit) { s.animateTo(1f, spring(dampingRatio = .55f, stiffness = 300f)) }
                Avatar(if (!inBook && c?.phone != null && c.name == c.phone) c.phone else name, 104.dp, conv.network, url = c?.avatar, modifier = Modifier.graphicsLayer { scaleX = s.value; scaleY = s.value })
                VGap(14.dp)
                T(name, body(24f, FontWeight.Medium).copy(lineHeight = 32.sp_()), align = TextAlign.Center)
                VGap(2.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NetDot(conv.network, 16.dp); Spacer(Modifier.width(6.dp))
                    val online = pr?.online == true
                    T(Nets.name(conv.network) + " · " + (if (online) "в сети" else pr?.lastSeen?.let { Fmt.lastSeen(parseIso(it)) } ?: "был(а) недавно"),
                        body(14f), if (online) Sg.c.primary else Sg.c.muted, maxLines = 1)
                }
                if (conv.blocked) T("Заблокирован(а)", body(12f, FontWeight.Medium), Sg.c.danger,
                    modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).background(Sg.c.danger.copy(alpha = .12f)).padding(horizontal = 10.dp, vertical = 4.dp))
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PAct("chat", "Чат", Modifier.weight(1f)) { nav.chat(id) }
                PAct("card", "Счёт", Modifier.weight(1f)) { openInvoice(ov, conv.contactId, conv.id) }
                PAct(if (conv.muted) "bellOff" else "bell", "Звук", Modifier.weight(1f)) {
                    repo.setConvFlag(id, "muted", !conv.muted, if (conv.muted) "Уведомления из чата включены" else "Уведомления из чата выключены")
                }
                var more by remember { mutableStateOf(false) }
                Box(Modifier.weight(1f)) {
                    PAct("more", "Ещё", Modifier.fillMaxWidth()) { more = true }
                    DropdownMenu(more, { more = false }, containerColor = Sg.c.c, shape = RoundedCornerShape(4.dp)) {
                        MenuItem("Напомнить завтра в 10:00", "clock") {
                            more = false
                            val at = Clock.at(Clock.today().plusDays(1), 10, 0)
                            repo.act(obj("type" to "remind", "contactId" to conv.contactId, "at" to Clock.isoLocal(at), "text" to "Написать клиенту"), "Напомним завтра в 10:00")
                        }
                        MenuItem("Напомнить в другой день…", "cal") {
                            more = false
                            pickDayTime(ctx) { d, h, m ->
                                val at = Clock.at(d, h, m)
                                if (at <= Clock.now()) repo.toast("Это время уже прошло")
                                else repo.act(obj("type" to "remind", "contactId" to conv.contactId, "at" to Clock.isoLocal(at), "text" to "Написать клиенту"),
                                    "Напомним ${Fmt.dayMonth(d)} в ${"%02d:%02d".format(h, m)}")
                            }
                        }
                        MenuItem("Отметить оплату", "check") { more = false; ov.openSheet { PaySheet(conv.contactId, "paid", lockClient = true) } }
                        MenuItem("Открыть в ${Nets.name(conv.network)}", "ext") { more = false; openInNetwork(ctx, repo, conv) }
                    }
                }
            }
            // значения с подписью снизу, как в Telegram для Android
            IRow("Телефон", c?.phone ?: "Не указан", link = c?.phone != null) { c?.phone?.let { copyText(ctx, it); repo.toast("Номер скопирован") } }
            if (!c?.handle.isNullOrBlank()) IRow("Имя пользователя", c!!.handle!!, link = true) { copyText(ctx, c.handle!!); repo.toast("Скопировано") }
            var fOpen by remember { mutableStateOf(false) }
            val f = repo.folder(c?.folderId)
            Box {
                IRow("Папка", f?.name ?: "Без папки", link = true) { fOpen = true }
                DropdownMenu(fOpen, { fOpen = false }, containerColor = Sg.c.c, shape = RoundedCornerShape(4.dp)) {
                    st.folders.forEach { ff -> MenuItem(ff.name, null, checked = ff.id == c?.folderId, lead = { Ic("folder", folderDot(ff), size = 24.dp) }) {
                        fOpen = false; repo.act(obj("type" to "move", "contactId" to conv.contactId, "folderId" to ff.id), "Перенесли в «${ff.name}»")
                    } }
                }
            }
            // класс и группы (репетиторская функция)
            val tutorP = ru.sguardo.app.ui.tutorOn()
            var kOpen by remember { mutableStateOf(false) }
            val cls = c?.classes()?.firstOrNull()
            if (tutorP) Box {
                IRow("Класс", cls ?: "Не указан", link = true) { kOpen = true }
                DropdownMenu(kOpen, { kOpen = false }, containerColor = Sg.c.c, shape = RoundedCornerShape(4.dp)) {
                    allClasses(repo, st).forEach { k -> MenuItem(k, "book", checked = k == cls) {
                        kOpen = false
                        cls?.let { old -> repo.act(obj("type" to "setCollection", "contactId" to conv.contactId, "kind" to "class", "name" to classKey(old), "on" to false)) }
                        if (k != cls) repo.act(obj("type" to "setCollection", "contactId" to conv.contactId, "kind" to "class", "name" to classKey(k), "on" to true), "Класс: $k")
                    } }
                    // классов ещё нет или нужного нет в списке: создать прямо отсюда
                    MenuItem("Создать класс", "plus") { kOpen = false; ov.openSheet { ListItemSheet("class", null) } }
                }
            }
            var gOpen by remember { mutableStateOf(false) }
            val myGroups = c?.groups().orEmpty()
            val groupsAll = allGroups(repo, st)
            if (tutorP && (groupsAll.isNotEmpty() || myGroups.isNotEmpty())) Box {
                IRow("Группа", myGroups.joinToString(", ").ifBlank { "Не указана" }, link = true) { gOpen = true }
                DropdownMenu(gOpen, { gOpen = false }, containerColor = Sg.c.c, shape = RoundedCornerShape(4.dp)) {
                    groupsAll.forEach { g -> val on = g in myGroups; MenuItem(g, "users", checked = on) {
                        gOpen = false
                        repo.act(obj("type" to "setCollection", "contactId" to conv.contactId, "kind" to "group", "name" to g, "on" to !on), if (on) "Убрали из «$g»" else "Добавили в «$g»")
                    } }
                }
            }
            // «Ответственный» в карточке убрали по просьбе (21.12): назначение осталось в карточке клиента в разделе «Клиенты»
            if (false) {
                var aOpen by remember { mutableStateOf(false) }
                Box {
                    IRow("Ответственный", c?.assignee?.ifBlank { null } ?: "Не назначен", link = true) { aOpen = true }
                    DropdownMenu(aOpen, { aOpen = false }, containerColor = Sg.c.c, shape = RoundedCornerShape(4.dp)) {
                        st.team.forEach { t -> MenuItem(t.name, "user", checked = t.name == c?.assignee) {
                            aOpen = false; repo.act(obj("type" to "setAssignee", "contactId" to conv.contactId, "name" to t.name, "userId" to t.id), "Ответственный: ${t.name}")
                        } }
                    }
                }
            }
            val paidSum = st.deals.filter { it.contactId == conv.contactId && it.status == "paid" }.sumOf { it.amount }
            IRow("Оплачено всего", Fmt.rub(paidSum)) { ptab = "pays" }
            T(if (inBook) "Есть в контактах телефона" else "Добавить в контакты", body(16f), Sg.c.primary, modifier = Modifier.fillMaxWidth()
                .clickable {
                    if (inBook) repo.toast("Уже в контактах")
                    else ov.confirm(DialogSpec("Добавить в контакты?", "$name появится в записной книжке телефона.", icon = "userPlus",
                        buttons = listOf(DialogBtn("Добавить") { addToPhoneBook(ctx, name, c?.phone, c?.handle?.let { "${Nets.name(conv.network)}: $it" }) })))
                }.padding(horizontal = 16.dp, vertical = 14.dp))
            Band()
            // заметка
            var note by remember(c?.id) { mutableStateOf(c?.note ?: "") }
            LaunchedEffect(note) { delay(900); if (note != (c?.note ?: "")) repo.act(obj("type" to "setNote", "contactId" to conv.contactId, "note" to note)) }
            T("Заметка", body(14f, FontWeight.Medium), Sg.c.primary, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp))
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                if (note.isEmpty()) T("Например: удобно по вторникам, готовится к ОГЭ", body(16f).copy(lineHeight = 24.sp_()), Sg.c.faint)
                BasicTextField(note, { note = it }, textStyle = body(16f).copy(color = Sg.c.fg, lineHeight = 24.sp_()), cursorBrush = SolidColor(Sg.c.primary), modifier = Modifier.fillMaxWidth())
            }
            T("Заметку видите только вы.", body(13f), Sg.c.muted, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp))
            // «Похоже, это тот же человек»
            val sg = sugg.firstOrNull { it.aId == conv.contactId || it.bId == conv.contactId }
            val showDemo = repo.demo.value && !demoMerged && conv.network != "whatsapp"
            AnimatedVisibility(sg != null || showDemo, exit = fadeOut() + shrinkVertically()) {
                val other = sg?.let { if (it.aId == conv.contactId) it.bName else it.aName } ?: name
                Column {
                    MergeCard("Похоже, это тот же человек: $name в ${Nets.name(conv.network)} и ${if (sg != null) other else "WhatsApp"}", sg?.reason?.ifBlank { null } ?: "Совпадают имя и фамилия",
                        onMerge = { if (sg != null) repo.merge(sg, conv.contactId) else { demoMerged = true; repo.toast("Объединили: одна карточка, две соцсети") } },
                        onSkip = { if (sg != null) repo.dismissSuggestion(sg) else { demoMerged = true; repo.toast("Поняли, это разные люди") } })
                    VGap(16.dp)
                }
            }
            MTabs(listOf("pays" to "Оплаты", "media" to "Медиа", "files" to "Файлы", "voice" to "Голосовые"), ptab, fill = true) { ptab = it }
            // смена вкладок со сдвигом в сторону выбранной, высота меняется плавно
            val tabOrder = listOf("pays", "media", "files", "voice")
            androidx.compose.animation.AnimatedContent(ptab, transitionSpec = {
                val dir = if (tabOrder.indexOf(targetState) > tabOrder.indexOf(initialState)) 1 else -1
                (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) + androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(240)) { it / 5 * dir }) togetherWith
                    (androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)) + androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(200)) { -it / 5 * dir }) using
                    androidx.compose.animation.SizeTransform(clip = false)
            }, label = "ptab") { t ->
                Column { if (t == "pays") PaysTab(conv.contactId) else MediaTab(t, repo.messages(id), repo.demo.value) }
            }
            Band(Modifier.padding(top = 8.dp))
            DangerRow(if (conv.blocked) "Разблокировать" else "Заблокировать", "block", red = !conv.blocked) { askBlock(repo, ov, conv) }
            DangerRow("Удалить чат", "trash") { askDeleteChat(repo, ov, id) { nav.back(); nav.back() } }
            VGap(40.dp)
        }
    }
}

/** Полоса 8dp между группами (как в Telegram для Android). */
@Composable
fun Band(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(8.dp).background(Sg.c.c))

@Composable
private fun DangerRow(text: String, icon: String, red: Boolean = true, onClick: () -> Unit) {
    val col = if (red) Sg.c.danger else Sg.c.primary
    Row(Modifier.fillMaxWidth().height(56.dp).clickable(onClick = onClick).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(icon, col, size = 24.dp); Spacer(Modifier.width(32.dp)); T(text, body(16f), col)
    }
}

/** Блокировка клиента: действие blockContact; сообщения от него перестают приходить в Sguardo. */
fun askBlock(repo: ru.sguardo.app.data.Repo, ov: ru.sguardo.app.ui.Overlays, conv: ru.sguardo.app.data.Conversation) {
    val name = repo.nameOf(repo.contact(conv.contactId))
    val first = name.split(' ').first()
    if (conv.blocked) { repo.act(obj("type" to "blockContact", "contactId" to conv.contactId, "blocked" to false), "$first разблокирован(а)"); return }
    ov.confirm(DialogSpec("Заблокировать $name?", "Новые сообщения от клиента перестанут приходить в Sguardo. Разблокировать можно в профиле клиента.", icon = "block",
        buttons = listOf(DialogBtn("Заблокировать", danger = true) {
            repo.act(obj("type" to "blockContact", "contactId" to conv.contactId, "blocked" to true), "Клиент заблокирован",
                undo = { repo.act(obj("type" to "blockContact", "contactId" to conv.contactId, "blocked" to false)) })
        })))
}

/** Оплаты клиента в профиле: услуга и дата, справа сумма; у неоплаченных статус. */
@Composable
private fun PaysTab(contactId: String) {
    val repo = LocalRepo.current; val ov = LocalOv.current
    val st by repo.state.collectAsState()
    val ds = st.deals.filter { it.contactId == contactId }.sortedByDescending { parseIso(it.date) }
    if (ds.isEmpty()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Ic("card", Sg.c.faint, size = 32.dp); VGap(8.dp); T("Оплат пока не было", body(14f), Sg.c.muted)
        }
        return
    }
    ds.forEach { d ->
        val pname = st.products.firstOrNull { it.id == d.productId }?.name ?: "Оплата"
        val s = dealState(d)
        val day = Clock.local(parseIso(d.date)).toLocalDate()
        val dl = when (day) { Clock.today() -> "Сегодня"; Clock.today().minusDays(1) -> "Вчера"; else -> Fmt.dayMonth(day) }
        Row(Modifier.fillMaxWidth().clickable { openDeal(ov, repo, d) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T(pname, body(16f), maxLines = 1)
                Row {
                    T(dl, body(13f), Sg.c.muted)
                    if (s != "paid") T(" · " + dealLabel(d), body(13f), if (s == "late") Sg.c.danger else Sg.c.warn)
                }
            }
            T(Fmt.rub(d.amount), body(15f, FontWeight.SemiBold))
        }
    }
}

@Composable
fun MergeCard(text: String, small: String, onMerge: () -> Unit, onSkip: () -> Unit) {
    val dash = Sg.c.fg.copy(alpha = .25f)
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp).drawBehind {
        drawRoundRect(dash, cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx()),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
    }.padding(horizontal = 14.dp, vertical = 12.dp)) {
        T(text, body(13.5f).copy(lineHeight = 19.sp_()))
        T(small, body(13.5f), Sg.c.muted, modifier = Modifier.padding(top = 2.dp))
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Объединить", small = true, onClick = onMerge)
            Btn("Это разные люди", small = true, kind = BtnKind.Outline, onClick = onSkip)
        }
    }
}

private fun Int.sp_() = androidx.compose.ui.unit.TextUnit(this.toFloat(), androidx.compose.ui.unit.TextUnitType.Sp)

@Composable
private fun PAct(icon: String, text: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.height(64.dp).clip(RoundedCornerShape(12.dp)).background(Sg.c.c).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Ic(icon, Sg.c.fg, size = 24.dp); Spacer(Modifier.height(4.dp)); T(text, body(12f, FontWeight.Medium), Sg.c.fg, maxLines = 1)
    }
}

@Composable
fun IRow(label: String, value: String, link: Boolean = false, onClick: () -> Unit) =
    IRowCustom(label, onClick) { T(value, body(16f).copy(lineHeight = 24.sp_()), if (link) Sg.c.primary else Sg.c.fg) }

/** Строка как в Telegram для Android: сначала значение (16), под ним подпись (13, приглушённая). */
@Composable
fun IRowCustom(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp)) {
        content(); Spacer(Modifier.height(2.dp)); T(label, body(13f).copy(lineHeight = 18.sp_()), Sg.c.muted)
    }
}

/** Вкладки с подчёркиванием (.mtabs). */
@Composable
fun MTabs(tabs: List<Pair<String, String>>, cur: String, counts: Map<String, Int> = emptyMap(), fill: Boolean = false, extra: (@Composable (String) -> Unit)? = null, onSelect: (String) -> Unit) {
    val line = Sg.c.ov
    Row(Modifier.fillMaxWidth().let { if (fill) it else it.horizontalScroll(rememberScrollState()) }.drawBehind { drawRect(line, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx())) }) {
        tabs.forEach { (k, t) ->
            val on = k == cur
            val pc = Sg.c.primary
            Row(Modifier.let { if (fill) it.weight(1f) else it }.height(48.dp).clickable { onSelect(k) }.drawBehind {
                if (on) drawRoundRect(pc, Offset(12.dp.toPx(), size.height - 3.dp.toPx()), Size(size.width - 24.dp.toPx(), 3.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx()))
            }.padding(horizontal = if (fill) 4.dp else 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                extra?.invoke(k)
                T(t, body(14f, FontWeight.Medium), if (on) Sg.c.primary else Sg.c.muted, maxLines = 1)
                counts[k]?.let { n -> Spacer(Modifier.width(6.dp)); T(n.toString(), body(12f), (if (on) Sg.c.primary else Sg.c.muted).copy(alpha = .7f)) }
            }
        }
    }
}

@Composable
private fun MediaTab(tab: String, msgs: List<Message>, demo: Boolean) {
    val repo = LocalRepo.current
    when (tab) {
        "media" -> {
            val own = msgs.filter { it.kind in listOf("photo", "circle", "video") }
            val cells = own.map { it as Any } + if (demo) (0 until 6).map { it as Any } else emptyList()
            if (cells.isEmpty()) { T("Фото и видео из переписки появятся здесь", body(14f), Sg.c.muted, modifier = Modifier.padding(20.dp)); return }
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp).clip(RoundedCornerShape(18.dp)), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                cells.take(12).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        row.forEach { cell ->
                            Box(Modifier.weight(1f).aspectRatio(1f)) {
                                when (cell) {
                                    is Int -> Box(Modifier.fillMaxSize().background(GAL[cell]))
                                    is Message -> if (cell.kind == "circle") Box(Modifier.fillMaxSize().background(Sg.c.fg.copy(alpha = .08f))) {
                                        DemoCam(false, Modifier.fillMaxSize().padding(12.dp).clip(CircleShape))
                                        T(Fmt.dur((cell.att?.duration ?: 0.0).toInt()), body(11f), Color.White, modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).background(Color.Black.copy(alpha = .45f), RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 1.dp))
                                    } else {
                                        val url = repo.api.media(cell.att?.url)
                                        if (url == null || cell.att?.name?.startsWith("demo:") == true) DemoPhoto(cell.att?.name, Modifier.fillMaxSize())
                                        else coil.compose.AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                    }
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        "files" -> {
            val files = msgs.filter { it.kind == "file" }.map { (it.att?.name ?: "Файл") to "${ru.sguardo.app.data.Fixture.sizes[it.att?.name] ?: "файл"} · ${Fmt.dayMonth(it.time)}" } +
                if (demo) listOf("Договор_оферта.pdf" to "340 КБ · 20 нояб", "Расписание_декабрь.xlsx" to "88 КБ · 14 нояб") else emptyList()
            FList(files.map { Triple(null, it.first, it.second) }, "file", "Файлов пока нет")
        }
        "links" -> {
            val re = Regex("https?://[^\\s]+")
            val links = msgs.flatMap { m -> re.findAll(m.text).map { it.value }.toList() }.distinct().map { u -> Triple(u.removePrefix("https://").removePrefix("http://").take(1).uppercase(), u.substringAfter("://").substringBefore('/'), u.substringAfter("://")) } +
                if (demo) listOf(Triple("S", "Ссылка на оплату", "sguardo.ru/pay/7f3a"), Triple("N", "Шаблоны Notion", "notion.so/templates"), Triple("Y", "Разбор задачи 14", "youtube.com/watch")) else emptyList()
            FList(links, null, "Ссылок пока нет", link = true)
        }
        else -> {
            val vs = msgs.filter { it.kind == "voice" }.map { "Голосовое · ${Fmt.dur((it.att?.duration ?: 0.0).toInt())}" to (Fmt.listTime(it.time).let { t -> if (t.contains(':')) "сегодня, $t" else t }) } +
                if (demo) listOf("Голосовое · 0:22" to "24 нояб", "Голосовое · 0:08" to "20 нояб") else emptyList()
            FList(vs.map { Triple(null, it.first, it.second) }, "play", "Голосовых пока нет", round = true)
        }
    }
}

@Composable
private fun FList(items: List<Triple<String?, String, String>>, icon: String?, empty: String, link: Boolean = false, round: Boolean = false) {
    if (items.isEmpty()) { T(empty, body(14f), Sg.c.muted, modifier = Modifier.padding(20.dp)); return }
    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
        items.forEach { (letter, t, s) ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).background(if (letter != null) Sg.c.tBlue else Sg.c.teal, if (round) CircleShape else RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    if (letter != null) T(letter, body(15f, FontWeight.Bold), Color(0xFF14211F)) else Ic(icon ?: "file", Sg.c.onTeal, size = if (round) 16.dp else 22.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column { T(t, body(14.5f, FontWeight.SemiBold), maxLines = 1); T(s, body(12.5f), if (link) Sg.c.primary else Sg.c.muted, maxLines = 1) }
            }
        }
    }
}

/** Правка контакта: имя и фамилия видны только вам; можно сохранить в телефонную книгу. */
@Composable
fun EditContactScreen(id: String) {
    val repo = LocalRepo.current; val nav = LocalNav.current; val ov = LocalOv.current
    val ctx = LocalContext.current
    val conv = repo.conv(id)
    val c = repo.contact(conv?.contactId)
    val parts = (c?.name ?: "").split(" ")
    var first by remember { mutableStateOf(parts.firstOrNull() ?: "") }
    var last by remember { mutableStateOf(parts.drop(1).joinToString(" ")) }
    var note by remember { mutableStateOf(c?.note ?: "") }
    val inBook = repo.bookName(c) != null
    var book by remember { mutableStateOf(inBook) }
    val save = {
        val nn = "$first $last".trim()
        if (c != null && nn.isNotEmpty() && nn != c.name) repo.act(obj("type" to "updateContact", "contactId" to c.id, "name" to nn))
        if (c != null && note.trim() != (c.note ?: "")) repo.act(obj("type" to "setNote", "contactId" to c.id, "note" to note.trim()))
        if (book && !inBook) addToPhoneBook(ctx, nn.ifBlank { c?.name ?: "" }, c?.phone)
        repo.toast(if (book && !inBook) "Сохранили и открыли телефонную книгу" else "Контакт сохранён")
        nav.back()
    }
    // как «Изменить контакт» в Telegram: крестик и галочка, аватар по центру, карточки полей с пояснениями
    Column(Modifier.fillMaxSize().background(Sg.c.surface).windowInsetsPadding(WindowInsets.statusBars).imePadding().padding(start = 12.dp, end = 12.dp, top = 14.dp)) {
        Box(Modifier.fillMaxWidth().height(150.dp)) {
            ru.sguardo.app.ui.FormTop("", { nav.back() }, save)
            Box(Modifier.align(Alignment.BottomCenter)) { Avatar("$first $last".trim().ifBlank { c?.name ?: "" }, 104.dp, ring = Sg.c.surface) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(22.dp))
            ru.sguardo.app.ui.FormCard {
                ru.sguardo.app.ui.FormField(first, { first = it }, "Имя", cap = KeyboardCapitalization.Words)
                ru.sguardo.app.ui.FormField(last, { last = it }, "Фамилия", divider = true, cap = KeyboardCapitalization.Words)
            }
            ru.sguardo.app.ui.FormHint("Это имя видите только вы. Клиент его не узнает.")
            ru.sguardo.app.ui.FormCard { ru.sguardo.app.ui.FormField(note, { note = it }, "Заметка", singleLine = false) }
            ru.sguardo.app.ui.FormHint("Заметку видите только вы и ваши сотрудники.")
            ru.sguardo.app.ui.FormCard {
                Gi("Сохранить в контактах телефона", c?.phone, onClick = { book = !book }) { SgSwitch(book) { book = it } }
            }
            ru.sguardo.app.ui.FormHint(if (c?.phone != null) "Имя и номер появятся в телефонной книге." else "Номера нет: сохраним имя и ссылку на ${Nets.name(conv?.network ?: "")}.")
            ru.sguardo.app.ui.FormCard(Modifier.clickable { askDeleteChat(repo, ov, id) { nav.back(); nav.back(); nav.back() } }) {
                T("Удалить клиента", body(16.5f), Sg.c.danger, modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp))
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
fun MField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, label = { T(label, body(12f)) }, singleLine = true, textStyle = body(16f),
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), shape = RoundedCornerShape(4.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Sg.c.primary, unfocusedBorderColor = Sg.c.outline, focusedLabelColor = Sg.c.primary, unfocusedLabelColor = Sg.c.muted,
            focusedTextColor = Sg.c.fg, unfocusedTextColor = Sg.c.fg, cursorColor = Sg.c.primary))
}

/** Выбор дня и времени системными окнами: сначала день, потом время (по умолчанию 10:00). */
fun pickDayTime(ctx: android.content.Context, onPick: (java.time.LocalDate, Int, Int) -> Unit) {
    val t = Clock.today().plusDays(1)
    android.app.DatePickerDialog(ctx, { _, y, mo, d ->
        val day = java.time.LocalDate.of(y, mo + 1, d)
        android.app.TimePickerDialog(ctx, { _, h, mi -> onPick(day, h, mi) }, 10, 0, true).show()
    }, t.year, t.monthValue - 1, t.dayOfMonth).apply { datePicker.minDate = Clock.startOfDay(Clock.today()) }.show()
}
