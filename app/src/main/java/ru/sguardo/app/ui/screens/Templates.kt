package ru.sguardo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import ru.sguardo.app.data.obj
import ru.sguardo.app.ui.Btn
import ru.sguardo.app.ui.BtnKind
import ru.sguardo.app.ui.DialogBtn
import ru.sguardo.app.ui.DialogSpec
import ru.sguardo.app.ui.Ic
import ru.sguardo.app.ui.Lbl
import ru.sguardo.app.ui.LocalOv
import ru.sguardo.app.ui.LocalRepo
import ru.sguardo.app.ui.SField
import ru.sguardo.app.ui.SheetTitle
import ru.sguardo.app.ui.T
import ru.sguardo.app.ui.VGap
import ru.sguardo.app.ui.theme.Sg
import ru.sguardo.app.ui.theme.body

/**
 * Шаблоны ответов прямо в приложении: список, «Новый шаблон», правка и удаление.
 * onUse — вставить текст шаблона в поле ввода (из чата); без него касание открывает правку.
 */
@Composable
fun ColumnScope.TemplatesSheet(onUse: ((String) -> Unit)? = null) {
    val repo = LocalRepo.current; val ov = LocalOv.current
    val st by repo.state.collectAsState()
    SheetTitle("Шаблоны")
    Btn("Новый шаблон", icon = "plus", kind = BtnKind.Tonal, wide = true) { ov.openSheet { TemplateEditSheet(null) { if (onUse != null) ov.openSheet { TemplatesSheet(onUse) } } } }
    VGap(10.dp)
    if (st.templates.isEmpty()) T("Шаблонов пока нет. Сохраните ответы, которые пишете чаще всего, и вставляйте их в одно касание.", body(14f), Sg.c.muted,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp))
    Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        st.templates.forEach { t ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Sg.c.cLow)
                .clickable { if (onUse != null) { ov.closeSheet(); onUse(t.text) } else ov.openSheet { TemplateEditSheet(t.id) {} } }
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (t.title.isNotBlank() && t.title != t.text) T(t.title, body(15f, FontWeight.SemiBold), maxLines = 1)
                    T(t.text, body(14.5f), if (t.title.isNotBlank() && t.title != t.text) Sg.c.muted else Sg.c.fg, maxLines = 3)
                }
                Box(Modifier.padding(start = 4.dp).clip(RoundedCornerShape(20.dp)).clickable { ov.openSheet { TemplateEditSheet(t.id) { if (onUse != null) ov.openSheet { TemplatesSheet(onUse) } } } }.padding(10.dp)) {
                    Ic("edit", Sg.c.faint, size = 18.dp)
                }
            }
        }
    }
    VGap(8.dp)
}

/** Новый шаблон или правка: название (необязательно) и текст. */
@Composable
fun ColumnScope.TemplateEditSheet(id: String?, after: () -> Unit) {
    val repo = LocalRepo.current; val ov = LocalOv.current
    val cur = id?.let { i -> repo.state.value.templates.firstOrNull { it.id == i } }
    var title by remember { mutableStateOf(cur?.title?.takeIf { it != cur.text } ?: "") }
    var text by remember { mutableStateOf(cur?.text ?: "") }
    SheetTitle(if (cur == null) "Новый шаблон" else "Шаблон")
    Lbl("Название, необязательно"); SField(title, { title = it.take(60) }, "Например, Напоминание о занятии", "bolt")
    Lbl("Текст")
    Box(Modifier.fillMaxWidth().heightIn(min = 120.dp).clip(RoundedCornerShape(18.dp)).background(Sg.c.cHigh).padding(14.dp)) {
        if (text.isEmpty()) T("Добрый день! Напоминаю про занятие завтра", body(16f), Sg.c.faint)
        BasicTextField(text, { text = it.take(2000) }, textStyle = body(16f).copy(color = Sg.c.fg), cursorBrush = SolidColor(Sg.c.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth())
    }
    VGap(16.dp)
    Btn("Сохранить", icon = "check", wide = true) {
        val tx = text.trim(); val tt = title.trim().ifBlank { tx.take(40) }
        if (tx.isEmpty()) { repo.toast("Напишите текст шаблона"); return@Btn }
        ov.closeSheet()
        if (cur == null) repo.act(obj("type" to "addTemplate", "title" to tt, "text" to tx), "Шаблон сохранён", after = after)
        else repo.act(obj("type" to "updateTemplate", "id" to cur.id, "title" to tt, "text" to tx), "Шаблон изменён", after = after)
    }
    if (cur != null) {
        VGap(8.dp)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            T("Удалить шаблон", body(15f, FontWeight.Medium), Sg.c.danger, modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable {
                ov.confirm(DialogSpec("Удалить шаблон?", cur.title.ifBlank { cur.text.take(60) }, buttons = listOf(DialogBtn("Удалить", danger = true) {
                    ov.closeSheet(); repo.act(obj("type" to "removeTemplate", "id" to cur.id), "Шаблон удалён")
                })))
            }.padding(horizontal = 16.dp, vertical = 10.dp))
        }
    }
    VGap(6.dp)
}
