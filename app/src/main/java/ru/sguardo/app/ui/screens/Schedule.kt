package ru.sguardo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.sguardo.app.data.Clock
import ru.sguardo.app.data.Fmt
import ru.sguardo.app.data.Lesson
import ru.sguardo.app.data.LessonExtra
import ru.sguardo.app.data.parseIso
import ru.sguardo.app.ui.Btn
import ru.sguardo.app.ui.BtnKind
import ru.sguardo.app.ui.DialogBtn
import ru.sguardo.app.ui.DialogSpec
import ru.sguardo.app.ui.EmptyState
import ru.sguardo.app.ui.FChip
import ru.sguardo.app.ui.Fab
import ru.sguardo.app.ui.Lbl
import ru.sguardo.app.ui.LocalNav
import ru.sguardo.app.ui.LocalOv
import ru.sguardo.app.ui.LocalRepo
import ru.sguardo.app.ui.SField
import ru.sguardo.app.ui.Sect
import ru.sguardo.app.ui.SheetTitle
import ru.sguardo.app.ui.SkelRows
import ru.sguardo.app.ui.SubTopBar
import ru.sguardo.app.ui.T
import ru.sguardo.app.ui.VGap
import ru.sguardo.app.ui.hexColor
import ru.sguardo.app.ui.theme.Sg
import ru.sguardo.app.ui.theme.body
import java.time.LocalDate

/** Расписание недели: дни сверху, занятия дня, добавление и правка. */
@Composable
fun ScheduleScreen(tab: Boolean = false) {
    val repo = LocalRepo.current; val nav = LocalNav.current; val ov = LocalOv.current
    var day by remember { mutableStateOf(Clock.today()) }
    val week = Fmt.weekStart(day)
    val lessons by repo.lessons.collectAsState()
    val loading by repo.lessonsLoading.collectAsState()
    val blocked by repo.scheduleBlocked.collectAsState()
    val extras by repo.prefs.lessonExtra.collectAsState()
    val subjects by repo.prefs.subjects.collectAsState()
    LaunchedEffect(week) { repo.loadLessons(week) }
    val scroll = rememberScrollState()
    fun dayOf(l: Lesson) = Clock.local(parseIso(l.startsAt)).toLocalDate()
    Box(Modifier.fillMaxSize().background(Sg.c.surface)) {
        Column(Modifier.fillMaxSize()) {
            if (tab) ru.sguardo.app.ui.TopBar("Расписание", scroll.value > 28) {
                ru.sguardo.app.ui.IconBtn("cal", { day = Clock.today() })
            } else SubTopBar("Расписание", { nav.back() }, scrolled = scroll.value > 28)
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                VGap(8.dp)
                if (blocked) Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp).clip(RoundedCornerShape(20.dp)).background(Sg.c.cLow).padding(16.dp)) {
                    T("Расписание пока не включено", body(15.5f, FontWeight.SemiBold))
                    T("Его включают кабинету в админке Sguardo. Занятия, созданные сейчас, не сохранятся.", body(13.5f), Sg.c.muted, modifier = Modifier.padding(top = 4.dp))
                }
                var drag by remember { mutableStateOf(0f) }
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 14.dp).clip(RoundedCornerShape(20.dp)).background(Sg.c.cLow).padding(6.dp)
                    .pointerInput(Unit) { detectHorizontalDragGestures(onDragEnd = { if (drag < -80) day = day.plusWeeks(1) else if (drag > 80) day = day.minusWeeks(1); drag = 0f }) { _, dx -> drag += dx } },
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0 until 7).forEach { i ->
                        val d = week.plusDays(i.toLong()); val on = d == day
                        val has = lessons.any { dayOf(it) == d && it.status != "cancelled" }
                        Column(Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(18.dp)).background(if (on) Sg.c.primary else Color.Transparent).clickable { day = d },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            T(Fmt.wd(d), body(11f, FontWeight.Medium), if (on) Sg.c.onPrimary else Sg.c.muted)
                            T(d.dayOfMonth.toString(), body(17f, FontWeight.SemiBold), if (on) Sg.c.onPrimary else Sg.c.fg)
                            Box(Modifier.size(4.dp).graphicsLayer { alpha = if (has) .6f else 0f }.background(if (on) Sg.c.onPrimary else Sg.c.muted, CircleShape))
                        }
                    }
                }
                val today = lessons.filter { dayOf(it) == day && it.status != "cancelled" }.sortedBy { it.startsAt }
                Sect(Fmt.dayLabel(day), "${today.size} ${Fmt.plural(today.size, "занятие", "занятия", "занятий")}", top = 6.dp)
                if (loading && today.isEmpty()) SkelRows(3, 40.dp)
                else if (today.isEmpty()) EmptyState("cal", "Свободный день", "Занятий нет. Нажмите «+», чтобы добавить")
                else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    today.forEach { l ->
                        val ex = extras[l.id]
                        val st = parseIso(l.startsAt); val mins = ((parseIso(l.endsAt) - st) / 60_000).toInt()
                        val subj = ex?.subject?.ifBlank { null } ?: "Занятие"
                        val col = hexColor(subjects.firstOrNull { it.name == subj }?.color ?: subjectColor(subj))
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(16.dp)).background(Sg.c.cLow)
                            .clickable { ov.openSheet { LessonSheet(l) } }.padding(12.dp).height(IntrinsicSize.Min)) {
                            Column(Modifier.width(52.dp)) { T(Fmt.hm(st), body(15f, FontWeight.Bold)); T("$mins мин", body(12f, FontWeight.Medium), Sg.c.muted) }
                            Spacer(Modifier.width(12.dp))
                            Box(Modifier.width(3.dp).fillMaxHeight().background(col))
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                T(subj, body(15f, FontWeight.SemiBold), maxLines = 1)
                                T(ex?.who?.ifBlank { null } ?: repo.nameOf(repo.contact(l.contactId)), body(13f), Sg.c.muted, maxLines = 1)
                            }
                        }
                    }
                }
                VGap(120.dp)
            }
        }
        Fab("plus", "Занятие", true, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = if (tab) 32.dp else 36.dp)) { ov.openSheet { LessonEditSheet(day, null, null) } }
    }
}

private fun subjectColor(s: String) = when { s.contains("физ", true) -> "#9CC3D3"; s.contains("проб", true) -> "#E2C06A"; s.contains("разбор", true) || s.contains("консульт", true) -> "#E9A37E"; else -> "#86C7A6" }

/** Лист занятия: когда, длительность, ученик; написать, изменить, перенести на завтра, удалить. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.LessonSheet(l: Lesson) {
    val repo = LocalRepo.current; val nav = LocalNav.current; val ov = LocalOv.current
    val ex = repo.prefs.lessonExtra.collectAsState().value[l.id]
    val st = parseIso(l.startsAt); val mins = ((parseIso(l.endsAt) - st) / 60_000).toInt()
    val d = Clock.local(st).toLocalDate()
    val who = ex?.who?.ifBlank { null } ?: repo.nameOf(repo.contact(l.contactId))
    SheetTitle(ex?.subject?.ifBlank { null } ?: "Занятие")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Sg.c.cHigh)) {
        IRow("когда", "${Fmt.dayLabel(d)}, ${Fmt.hm(st)}") {}
        IRow("длительность", "$mins мин") {}
        IRow("клиент", who) {}
    }
    VGap(16.dp)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (l.conversationId.isNotBlank() && repo.conv(l.conversationId) != null) Btn("Написать", icon = "chat", small = true) { ov.closeSheet(); nav.chat(l.conversationId) }
        Btn("Изменить", icon = "edit", small = true, kind = BtnKind.Outline) { ov.openSheet { LessonEditSheet(d, l, l.conversationId) } }
        Btn("На завтра", icon = "clock", small = true, kind = BtnKind.Outline) {
            ov.closeSheet(); val t = Clock.local(st)
            repo.moveLesson(l, d.plusDays(1), t.hour, t.minute, mins, ex ?: LessonExtra(), Fmt.weekStart(d), "Перенесли на ${Fmt.dayLabel(d.plusDays(1)).lowercase()}")
        }
        Btn("Удалить", icon = "trash", small = true, kind = BtnKind.Outline, danger = true) {
            ov.closeSheet()
            ov.confirm(DialogSpec("Удалить занятие?", "Клиент не получит уведомление об отмене.", check = if (l.seriesId != null) "И все следующие занятия этой серии" else null,
                buttons = listOf(DialogBtn("Удалить занятие", danger = true) { following -> repo.deleteLesson(l, following) })))
        }
    }
}

/** Новое занятие или правка: клиент, время (любое), длительность (любая), тип встречи (настраивается здесь же), повтор. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.LessonEditSheet(day: LocalDate, l: Lesson?, convId: String?) {
    val repo = LocalRepo.current; val ov = LocalOv.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val nav = ru.sguardo.app.ui.LocalNav.current
    val subjects by repo.prefs.subjects.collectAsState()
    val ex = l?.let { repo.prefs.lessonExtra.value[it.id] }
    val st0 = l?.let { Clock.local(parseIso(it.startsAt)) }
    var conv by remember { mutableStateOf(convId?.ifBlank { null }) }
    var who by remember { mutableStateOf(ex?.who?.ifBlank { null } ?: conv?.let { repo.nameOfConv(repo.conv(it)) } ?: "") }
    var time by remember { mutableStateOf(st0?.let { "%02d:%02d".format(it.hour, it.minute) } ?: "18:30") }
    var dur by remember { mutableStateOf(l?.let { "${(parseIso(it.endsAt) - parseIso(it.startsAt)) / 60_000} мин" } ?: "60 мин") }
    var subj by remember { mutableStateOf(ex?.subject?.ifBlank { null } ?: subjects.firstOrNull()?.name ?: "") }
    var rep by remember { mutableStateOf("Нет") }
    var customDur by remember { mutableStateOf(false) }
    var durText by remember { mutableStateOf(dur.filter { it.isDigit() }) }
    SheetTitle(if (l != null) "Изменить занятие" else "Новое занятие")
    Lbl(Fmt.dayLabel(day))
    Lbl("Клиент")
    SField(who, { who = it; conv = null }, "Имя клиента или группа", "user")
    if (conv == null && who.isNotBlank()) {
        val st = repo.state.value
        val found = st.conversations.filter { !it.trashed && repo.nameOfConv(it).contains(who.trim(), true) }.take(4)
        Column(Modifier.padding(top = 4.dp)) {
            found.forEach { c ->
                Row(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).clickable { conv = c.id; who = repo.nameOfConv(c) }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ru.sguardo.app.ui.Avatar(repo.nameOfConv(c), 28.dp, ring = Sg.c.cLow, url = repo.contact(c.contactId)?.avatar); Spacer(Modifier.width(10.dp)); T(repo.nameOfConv(c), body(14.5f), maxLines = 1)
                }
            }
        }
    }
    Lbl("Время")
    val presetsT = listOf("09:00", "10:00", "12:00", "14:00", "16:00", "17:00", "18:30", "19:30")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        (presetsT + listOfNotNull(time.takeIf { it !in presetsT })).forEach { t -> FChip(t, time == t) { time = t } }
        // любое время: системные часы
        FChip("Другое…", false, leading = { ru.sguardo.app.ui.Ic("clock", Sg.c.fg, size = 14.dp) }) {
            val (h0, m0) = time.split(":").map { it.toIntOrNull() ?: 0 }
            android.app.TimePickerDialog(ctx, { _, h, m -> time = "%02d:%02d".format(h, m) }, h0, m0, true).show()
        }
    }
    Lbl("Длительность")
    val presetsD = listOf("15 мин", "30 мин", "45 мин", "60 мин", "90 мин", "120 мин")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        (presetsD + listOfNotNull(dur.takeIf { it !in presetsD && !customDur })).forEach { t -> FChip(t, dur == t && !customDur) { dur = t; customDur = false } }
        FChip("Своя", customDur) { customDur = true; durText = dur.filter { it.isDigit() } }
    }
    if (customDur) {
        VGap(8.dp)
        SField(durText, { v -> durText = v.filter { it.isDigit() }.take(3); durText.toIntOrNull()?.takeIf { it in 5..600 }?.let { dur = "$it мин" } },
            "Сколько минут, например 75", "clock", keyboard = androidx.compose.ui.text.input.KeyboardType.Number)
    }
    Lbl("Тип встречи")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        subjects.forEach { s -> FChip(s.name, subj == s.name, dot = hexColor(s.color)) { subj = s.name } }
        // настройка типов прямо здесь: добавить новый или изменить список
        FChip("Добавить", false, leading = { ru.sguardo.app.ui.Ic("plus", Sg.c.fg, size = 14.dp) }) { ov.openSheet { MeetingTypeSheet { name -> subj = name; ov.openSheet { LessonEditSheet(day, l, conv) } } } }
        if (subjects.isNotEmpty()) FChip("Настроить", false, leading = { ru.sguardo.app.ui.Ic("sliders", Sg.c.fg, size = 14.dp) }) { ov.closeSheet(); nav.go("folders") }
    }
    if (l == null) {
        Lbl("Повторять")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Нет", "4 недели", "8 недель", "16 недель").forEach { t -> FChip(t, rep == t) { rep = t } }
        }
    }
    VGap(18.dp)
    Btn("Сохранить", icon = "check", wide = true) {
        if (who.isBlank()) { repo.toast("Укажите клиента"); return@Btn }
        val (h, m) = time.split(":").map { it.toInt() }
        val minutes = dur.filter { it.isDigit() }.toIntOrNull()?.takeIf { it in 5..600 } ?: run { repo.toast("Укажите длительность от 5 до 600 минут"); return@Btn }
        val extra = LessonExtra(subj, if (conv == null) who.trim() else "")
        val c = conv ?: if (repo.demo.value) "" else null
        if (c == null) { repo.toast("Выберите клиента из списка: занятие привязывается к переписке"); return@Btn }
        ov.closeSheet()
        if (l != null) repo.moveLesson(l, day, h, m, minutes, extra, Fmt.weekStart(day))
        else repo.addLesson(c, day, h, m, minutes, extra, Fmt.weekStart(day), rep.filter { it.isDigit() }.toIntOrNull() ?: 0)
    }
}


/** Новый тип встречи прямо из листа занятия: название и цвет в расписании. */
@Composable
fun ColumnScope.MeetingTypeSheet(onDone: (String) -> Unit) {
    val repo = LocalRepo.current; val ov = LocalOv.current
    var n by remember { mutableStateOf("") }
    var col by remember { mutableStateOf(ru.sguardo.app.ui.PALF[0]) }
    SheetTitle("Новый тип встречи")
    Lbl("Название"); SField(n, { n = it }, "Например, Разбор, Консультация, Урок", "edit")
    Lbl("Цвет в расписании"); Swatches(col) { col = it }
    VGap(18.dp)
    ru.sguardo.app.ui.Btn("Добавить", icon = "check", wide = true) {
        val name = n.trim()
        if (name.isEmpty()) { repo.toast("Введите название"); return@Btn }
        val list = repo.prefs.subjects.value
        if (list.none { it.name.equals(name, true) }) repo.prefs.setSubjects(list + ru.sguardo.app.data.Subject(name, col))
        ov.closeSheet(); onDone(name)
    }
}
