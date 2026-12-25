package ru.sguardo.app.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.sguardo.app.R
import ru.sguardo.app.ui.theme.Onest
import ru.sguardo.app.ui.theme.Sg
import ru.sguardo.app.ui.theme.body
import ru.sguardo.app.ui.theme.disp

/** Кликабельность с рябью Material и сменой фигуры для ряби. */
fun Modifier.tap(shape: Shape? = null, enabled: Boolean = true, onClick: () -> Unit): Modifier =
    (if (shape != null) this.clip(shape) else this).clickable(enabled = enabled, onClick = onClick)

@Composable
fun T(text: String, style: TextStyle = body(15f), color: Color = Sg.c.fg, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE, align: TextAlign? = null) {
    Text(text, style = style, color = color, modifier = modifier, maxLines = maxLines, overflow = TextOverflow.Ellipsis, textAlign = align)
}

/** Верхняя панель вкладки (M3 small top app bar): 64dp, заголовок titleLarge 22/28 с 16dp, справа иконки 24dp в зоне 48dp. */
@Composable
fun TopBar(title: String, scrolled: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) {
    val bg by androidx.compose.animation.animateColorAsState(if (scrolled) Sg.c.c else Sg.c.surface, tween(200), label = "tb")
    Row(
        Modifier.fillMaxWidth().background(bg).windowInsetsPadding(WindowInsets.statusBars).height(64.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        T(title, ru.sguardo.app.ui.theme.titleL(), modifier = Modifier.weight(1f), maxLines = 1)
        actions()
    }
}

@Composable
fun SubTopBar(title: String, onBack: () -> Unit, scrolled: Boolean = false, backIcon: String = "arrowL", actions: @Composable RowScope.() -> Unit = {}) {
    val bg by androidx.compose.animation.animateColorAsState(if (scrolled) Sg.c.c else Sg.c.surface, tween(200), label = "stb")
    Row(
        Modifier.fillMaxWidth().background(bg).windowInsetsPadding(WindowInsets.statusBars).height(64.dp).padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBtn(backIcon, onBack, iconSize = 24.dp)
        FitText(title, ru.sguardo.app.ui.theme.titleL(), modifier = Modifier.weight(1f).padding(start = 4.dp))
        actions()
    }
}

/** Подписи кнопок-иконок для TalkBack. */
val ICON_LABELS = mapOf(
    "x" to "Закрыть", "morev" to "Ещё", "edit" to "Изменить", "cal" to "Календарь", "trash" to "Удалить", "sliders" to "Фильтры",
    "search" to "Поиск", "plus" to "Добавить", "pin" to "Закрепить", "folder" to "Папка", "chevR" to "Вперёд", "chevL" to "Назад",
    "chatCheck" to "Выбрать чаты", "bell" to "Уведомления", "arrowL" to "Назад", "archive" to "Архив",
)

@Composable
fun IconBtn(icon: String, onClick: () -> Unit, tint: Color = Sg.c.fg, size: Dp = 48.dp, iconSize: Dp = 24.dp, badge: Int = 0, modifier: Modifier = Modifier) {
    // подпись для TalkBack и автотестов: у кнопок-иконок раньше не было ни одной подписи
    Box(modifier.size(size).clip(CircleShape).clickable(onClick = onClick, onClickLabel = ICON_LABELS[icon])
        .semantics { contentDescription = ICON_LABELS[icon] ?: icon; role = androidx.compose.ui.semantics.Role.Button }, contentAlignment = Alignment.Center) {
        Ic(icon, tint, size = iconSize)
        if (badge > 0) Badge(badge, Modifier.align(Alignment.TopEnd).offset((-8).dp, 8.dp))
    }
}

@Composable
fun Badge(n: Int, modifier: Modifier = Modifier, border: Color? = null) {
    Box(
        modifier.heightIn(min = 16.dp).widthIn(min = 16.dp).let { if (border != null) it.border(1.5.dp, border, RoundedCornerShape(9.dp)) else it }
            .background(Sg.c.red, RoundedCornerShape(9.dp)).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) { Text(n.toString(), color = Color.White, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, fontFamily = ru.sguardo.app.ui.theme.Roboto) }
}

/** Кнопка кабинета в шапке: аватар «В». */
@Composable
fun MeButton(name: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Avatar(name.ifBlank { "В" }, 32.dp, color = Color(0xFFC7E2D3))
    }
}

/** Переключатель (M3 outlined segmented button): 40dp, полное скругление, обводка 1dp outline, сегменты через черту,
 *  выбранный — secondaryContainer; счётчик 20dp. check — галочка у выбранного (период в «Сводке»). Ширина сегментов — по тексту. */
@Composable
fun Seg(options: List<Triple<String, String, Int>>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier, hpad: Dp = 16.dp, check: Boolean = false) {
    // при крупном системном шрифте подписи растут не больше чем на 15%: иначе «Непрочитанные» и «Ждут ответа» обрезаются
    val d = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, minOf(d.fontScale, 1.15f))) {
        SegInner(options, selected, onSelect, modifier, hpad, check)
    }
}

@Composable
private fun SegInner(options: List<Triple<String, String, Int>>, selected: String, onSelect: (String) -> Unit, modifier: Modifier, hpad: Dp, check: Boolean) {
    val shape = RoundedCornerShape(20.dp)
    val weights = options.map { (_, l, n) -> l.length + 6f + (if (n > 0) 3.5f else 0f) + (if (check) 2.5f else 0f) }
    Row(modifier.fillMaxWidth().padding(horizontal = hpad).height(40.dp).clip(shape).border(1.dp, Sg.c.outline, shape)) {
        options.forEachIndexed { i, (k, label, n) ->
            val on = k == selected
            val bg by androidx.compose.animation.animateColorAsState(if (on) Sg.c.sc else Color.Transparent, tween(180), label = "seg")
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Sg.c.outline))
            Row(
                Modifier.weight(weights[i]).fillMaxHeight().background(bg).clickable { onSelect(k) }.padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                if (check) AnimatedVisibility(on, enter = fadeIn(tween(120)) + expandHorizontally(tween(160)), exit = fadeOut(tween(80)) + shrinkHorizontally(tween(120))) {
                    Ic("check", Sg.c.onSc, size = 18.dp, modifier = Modifier.padding(end = 6.dp))
                }
                T(label, body(13.5f, FontWeight.Medium).copy(letterSpacing = .1.sp), if (on) Sg.c.onSc else Sg.c.fg, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                if (n > 0) {
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.height(20.dp).widthIn(min = 20.dp).background(if (on) Sg.c.onSc else Sg.c.muted, RoundedCornerShape(10.dp)).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                        Text(n.toString(), fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = ru.sguardo.app.ui.theme.Roboto, color = if (on) Sg.c.sc else Sg.c.surface)
                    }
                }
            }
        }
    }
}

/** Текст, который уменьшается, если не помещается в строку (крупные суммы в карточках). */
@Composable
fun FitText(text: String, style: TextStyle, color: Color = Sg.c.fg, modifier: Modifier = Modifier) {
    var scale by remember(text) { mutableFloatStateOf(1f) }
    Text(text, style = style.copy(fontSize = style.fontSize * scale), color = color, maxLines = 1, softWrap = false, modifier = modifier,
        onTextLayout = { if (it.hasVisualOverflow && scale > .55f) scale *= .92f })
}

/** Чип фильтра (M3 filter chip): 32dp, угол 8dp, обводка outline 1dp, текст labelLarge 14 onSurfaceVariant;
 *  выбранный — secondaryContainer без обводки (+ галочка 18dp при check). */
@Composable
fun Chip(text: String, on: Boolean = false, leading: (@Composable () -> Unit)? = null, trailingIcon: String? = null, check: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val fg = if (on) Sg.c.onSc else Sg.c.muted
    Row(
        Modifier.height(32.dp).clip(shape).background(if (on) Sg.c.sc else Color.Transparent)
            .border(1.dp, if (on) Color.Transparent else Sg.c.outline, shape).clickable(onClick = onClick)
            .padding(start = if (check && on || leading != null) 8.dp else 12.dp, end = if (trailingIcon != null) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (check && on) Ic("check", Sg.c.onSc, size = 18.dp)
        leading?.invoke()
        T(text, body(14f, FontWeight.Medium).copy(letterSpacing = .1.sp), fg, maxLines = 1)
        if (trailingIcon != null) Ic(trailingIcon, fg, size = 18.dp)
    }
}

@Composable
fun HScroll(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
fun Dot(color: Color, size: Dp = 9.dp, modifier: Modifier = Modifier) { Box(modifier.size(size).background(color, CircleShape)) }

/** Подпись раздела, как в настройках Telegram: мелко, заглавными, над группой. */
@Composable
fun Sect(title: String, small: String? = null, top: Dp = 22.dp) {
    Row(Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = top, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        T(title.uppercase(), body(12.5f, FontWeight.Medium).copy(letterSpacing = .4.sp), Sg.c.muted, modifier = Modifier.weight(1f))
        if (small != null) T(small, body(12.5f, FontWeight.Medium), Sg.c.muted)
    }
}

/** Пустое состояние (.empty) с кругом и вращающейся пунктирной обводкой. */
@Composable
fun EmptyState(icon: String, title: String, text: String, error: Boolean = false, button: String? = null, buttonIcon: String = "plus", onButton: (() -> Unit)? = null) {
    val inf = rememberInfiniteTransition(label = "spin")
    val rot by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "rot")
    val col = if (error) Sg.c.wine else Sg.c.teal
    Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 48.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.size(100.dp)) {
                rotate(rot) {
                    drawCircle(col.copy(alpha = .3f), radius = size.minDimension / 2 - 2f,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))
                }
            }
            Box(Modifier.size(84.dp).background(col.copy(alpha = if (error) .14f else .12f), CircleShape), contentAlignment = Alignment.Center) { Ic(icon, col, size = 28.dp) }
        }
        Spacer(Modifier.height(14.dp))
        T(title, disp(18), align = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        T(text, body(14f).copy(lineHeight = 20.sp), Sg.c.muted, align = TextAlign.Center, modifier = Modifier.widthIn(max = 260.dp))
        if (button != null && onButton != null) {
            Spacer(Modifier.height(20.dp))
            Btn(button, icon = buttonIcon, onClick = onButton)
        }
    }
}

@Composable
fun ErrorState(onRetry: () -> Unit, text: String = "Сервер не ответил. Проверьте связь и попробуйте ещё раз") =
    Column {
        EmptyState("alert", "Не получилось загрузить", text, error = true, button = "Повторить", buttonIcon = "refresh", onButton = onRetry)
        RelayGroup()
    }

/** Переключатель прокси: один и тот же в настройках и там, где кабинет не загрузился. */
@Composable
fun RelayGroup() {
    val repo = LocalRepo.current
    val on by repo.relayOn.collectAsState()
    Grp { Gi("Прокси", icon = "globe", onClick = { repo.setRelay(!on) }) { SgSwitch(on) { repo.setRelay(it) } } }
    Hint("Включите, если Sguardo не загружается или пишет «Сервер долго не отвечает». Связь пойдёт через сервер в Москве, переписка остаётся зашифрованной.")
}

/** Кнопки (.btn): основная, тональная, текстовая, контурная. */
enum class BtnKind { Primary, Tonal, Text, Outline }

@Composable
fun Btn(text: String, modifier: Modifier = Modifier, icon: String? = null, kind: BtnKind = BtnKind.Primary, small: Boolean = false, wide: Boolean = false, danger: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val h = if (wide) 56.dp else if (small) 36.dp else 44.dp
    val shape = RoundedCornerShape(h / 2)
    val (bg, fg) = when (kind) {
        BtnKind.Primary -> Sg.c.primary to Sg.c.onPrimary
        BtnKind.Tonal -> Sg.c.sc to Sg.c.onSc
        BtnKind.Text -> Color.Transparent to (if (danger) Sg.c.danger else Sg.c.primary)
        BtnKind.Outline -> Color.Transparent to (if (danger) Sg.c.danger else Sg.c.primary)
    }
    Row(
        modifier.height(h).let { if (wide) it.fillMaxWidth() else it }.clip(shape).background(if (enabled) bg else bg.copy(alpha = .5f))
            .let { if (kind == BtnKind.Outline) it.border(1.dp, Sg.c.outline, shape) else it }
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = if (small) 14.dp else 22.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Ic(icon, fg, size = 16.dp); Spacer(Modifier.width(8.dp)) }
        T(text, body(if (wide) 16f else if (small) 13.5f else 15f, FontWeight.SemiBold), fg, maxLines = 1)
    }
}

/** Плашка «Нет интернета» (.offl). */
@Composable
fun OfflineBanner(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp).background(Sg.c.cHigh, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Ic("wifiOff", Sg.c.fg)
        Column {
            T("Нет интернета", body(13.5f, FontWeight.Medium))
            T("Показываем сохранённое. Новое придёт, когда связь вернётся", body(12.5f), Sg.c.muted)
        }
    }
}

/** Мерцающая заглушка загрузки (.skel). */
@Composable
fun Skel(modifier: Modifier, shape: Shape = RoundedCornerShape(10.dp)) {
    val inf = rememberInfiniteTransition(label = "shim")
    val x by inf.animateFloat(-1f, 2f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "x")
    val base = Sg.c.hair
    val hi = Sg.c.fg.copy(alpha = .14f)
    BoxWithConstraints(modifier.clip(shape)) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(base, hi, base), start = Offset(w * x - w, 0f), end = Offset(w * x, 0f))))
    }
}

@Composable
fun SkelRows(n: Int, avatar: Dp = 46.dp) {
    Column {
        repeat(n) { i ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Skel(Modifier.size(avatar), CircleShape)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Skel(Modifier.fillMaxWidth(((55 + (i * 17) % 35) / 100f)).height(12.dp))
                    Skel(Modifier.fillMaxWidth(((70 + (i * 11) % 25) / 100f)).height(10.dp))
                }
            }
        }
    }
}

/** Группа настроек, как в Telegram: карточка со скруглением, строки разделены тонкой линией после значка. */
class GrpCounter { var n = 0 }
val LocalGrp = androidx.compose.runtime.compositionLocalOf<GrpCounter?> { null }

@Composable
fun Grp(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val counter = remember { GrpCounter() }
    Column(modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(24.dp)).background(Sg.c.cLow)) {
        androidx.compose.runtime.CompositionLocalProvider(LocalGrp provides counter) { content() }
    }
}

/** Цвет квадратного значка по имени иконки (палитра настроек Telegram). */
fun tileColor(icon: String): Color = when (icon) {
    "cal", "trash", "alert" -> Color(0xFFF2564B)
    "sliders", "chat", "msgSq" -> Color(0xFF3E8BE8)
    "shield", "lock", "lockO" -> Color(0xFF8E8E93)
    "bell", "bellOff", "hour", "clock" -> Color(0xFFF25F5C)
    "book", "users", "user", "userPlus" -> Color(0xFF3FB15E)
    "image", "moon", "smile" -> Color(0xFF34A9DE)
    "card", "wallet", "trend" -> Color(0xFF3FA45B)
    "mail", "link", "ext" -> Color(0xFF8B6CF0)
    "phone", "laptop" -> Color(0xFFF2A33A)
    "star", "bolt" -> Color(0xFFF2A33A)
    else -> Color(0xFF5E8F86)
}

/** Строка группы (.gi). */
@Composable
fun Gi(title: String, sub: String? = null, icon: String? = null, leading: (@Composable () -> Unit)? = null, titleColor: Color = Sg.c.fg, center: Boolean = false,
       onClick: (() -> Unit)? = null, value: String? = null, trailing: (@Composable () -> Unit)? = null) {
    val grp = LocalGrp.current
    val idx = remember { grp?.let { it.n++ } ?: 0 }
    val inset = if (leading != null || icon != null) 62.dp else 16.dp
    val hair = Sg.c.hair
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .drawBehind { if (idx > 0) drawRect(hair, androidx.compose.ui.geometry.Offset(inset.toPx(), 0f), androidx.compose.ui.geometry.Size(size.width - inset.toPx(), .7.dp.toPx())) }
            .padding(start = 16.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (center) Arrangement.Center else Arrangement.Start,
    ) {
        if (leading != null) { Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) { leading() }; Spacer(Modifier.width(16.dp)) }
        else if (icon != null) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(tileColor(icon)), contentAlignment = Alignment.Center) { Ic(icon, Color.White, size = 17.dp) }
            Spacer(Modifier.width(16.dp))
        }
        Column(if (center) Modifier.padding(vertical = 11.dp) else Modifier.weight(1f).padding(vertical = 11.dp)) {
            T(title, body(16f), titleColor)
            if (sub != null) T(sub, body(12.5f).copy(lineHeight = 17.sp), Sg.c.muted, modifier = Modifier.padding(top = 2.dp))
        }
        if (value != null) T(value, body(15.5f), Sg.c.muted, maxLines = 1, modifier = Modifier.padding(start = 8.dp, end = 6.dp))
        trailing?.invoke()
    }
}

@Composable
fun Chev() = Ic("chevR", Sg.c.faint, size = 16.dp)

@Composable
fun SgSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    Switch(on, onChange, colors = SwitchDefaults.colors(
        checkedThumbColor = Sg.c.onPrimary, checkedTrackColor = Sg.c.primary, checkedBorderColor = Sg.c.primary,
        uncheckedThumbColor = Sg.c.outline, uncheckedTrackColor = Sg.c.cHigh, uncheckedBorderColor = Sg.c.outline,
    ))
}

@Composable
fun Radio(on: Boolean) {
    Box(Modifier.size(22.dp).border(2.dp, if (on) Sg.c.primary else Sg.c.outline, CircleShape), contentAlignment = Alignment.Center) {
        if (on) Box(Modifier.size(11.dp).background(Sg.c.primary, CircleShape))
    }
}

/** Расширенная кнопка действия (.fab): при прокрутке сворачивается до иконки. */
@Composable
fun Fab(icon: String, text: String, expanded: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(56.dp).androidx_shadow().clip(RoundedCornerShape(18.dp)).background(Sg.c.pc).clickable(onClick = onClick)
            .padding(start = 16.dp, end = if (expanded) 20.dp else 16.dp).animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ic(icon, Sg.c.onPc)
        AnimatedVisibility(expanded, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
            T(text, body(15f, FontWeight.SemiBold), Sg.c.onPc, modifier = Modifier.padding(start = 10.dp), maxLines = 1)
        }
    }
}

private fun Modifier.androidx_shadow(): Modifier = this.shadowCompat()

fun Modifier.shadowCompat(elev: Dp = 6.dp, shape: Shape = RoundedCornerShape(18.dp)): Modifier =
    this.shadow(elev, shape, clip = false, ambientColor = Color.Black.copy(alpha = .3f), spotColor = Color.Black.copy(alpha = .3f))

/** Поле ввода в листе (.field.sf): иконка слева, скругление 24. */
@Composable
fun SField(value: String, onChange: (String) -> Unit, placeholder: String, icon: String? = null, modifier: Modifier = Modifier, height: Dp = 48.dp,
           keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, bg: Color = Sg.c.cHigh, password: Boolean = false) {
    Row(modifier.fillMaxWidth().heightIn(min = height).background(bg, RoundedCornerShape(height / 2)).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Ic(icon, Sg.c.muted, size = 16.dp); Spacer(Modifier.width(8.dp)) }
        Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
            if (value.isEmpty()) T(placeholder, body(15f), Sg.c.faint, maxLines = 1)
            BasicTextField(value, onChange, textStyle = body(15f).copy(color = Sg.c.fg), singleLine = singleLine, cursorBrush = SolidColor(Sg.c.primary),
                keyboardOptions = KeyboardOptions(keyboardType = keyboard),
                visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Подпись над полем в листе (.lbl2). */
@Composable
fun Lbl(text: String) = T(text, body(12.5f, FontWeight.Medium), Sg.c.muted, modifier = Modifier.padding(start = 2.dp, top = 12.dp, bottom = 7.dp))

/** Чип выбора в листе (.fchip на Android). */
@Composable
fun FChip(text: String, on: Boolean, dot: Color? = null, leading: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Row(Modifier.height(34.dp).clip(shape).background(if (on) Sg.c.sc else Color.Transparent).border(1.dp, if (on) Color.Transparent else Sg.c.outline, shape)
        .clickable(onClick = onClick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        if (dot != null) Dot(dot)
        leading?.invoke()
        T(text, body(13.5f, FontWeight.Medium), if (on) Sg.c.onSc else Sg.c.fg, maxLines = 1)
    }
}

/** Строка выбора товара/роли (.prod). */
@Composable
fun ProdRow(title: String, right: String, on: Boolean, rightSmall: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(Modifier.fillMaxWidth().height(50.dp).clip(shape).background(if (on) Sg.c.sc else Color.Transparent).border(1.dp, if (on) Color.Transparent else Sg.c.ov, shape)
        .clickable(onClick = onClick).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        T(title, body(14.5f), if (on) Sg.c.onSc else Sg.c.fg, modifier = Modifier.weight(1f), maxLines = 1)
        T(right, if (rightSmall) body(12f) else body(14.5f, FontWeight.Bold), if (rightSmall) Sg.c.muted else (if (on) Sg.c.onSc else Sg.c.fg))
    }
}

/** Заголовок листа (.sh-title на Android: слева). */
@Composable
fun SheetTitle(text: String) = T(text, disp(19), modifier = Modifier.padding(top = 2.dp, bottom = 14.dp))

/** Логотип-глаз (светлый/тёмный по теме). */
@Composable
fun EyeLogo(size: Dp, modifier: Modifier = Modifier, shape: Shape = CircleShape) {
    Image(painterResource(R.drawable.eye_logo), null, modifier.size(size).clip(shape), contentScale = ContentScale.Crop)
}

@Composable
fun EyeSmall(size: Dp, modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.eye_small), null, modifier.size(size).clip(RoundedCornerShape(size * 0.225f)), contentScale = ContentScale.Crop)
}

/** Карточка-плитка (.tilea). */
@Composable
fun Tile(icon: String, text: String, primary: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.height(72.dp).clip(RoundedCornerShape(16.dp)).background(if (primary) Sg.c.pc else Sg.c.cHigh).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Ic(icon, if (primary) Sg.c.onPc else Sg.c.fg)
        Spacer(Modifier.height(5.dp))
        T(text, body(12f, FontWeight.SemiBold), if (primary) Sg.c.onPc else Sg.c.fg, maxLines = 1)
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) =
    T(text, body(12.5f).copy(lineHeight = 17.5.sp), Sg.c.muted, modifier = modifier.padding(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 16.dp))

@Composable
fun Tag(text: String, bg: Color = Sg.c.fg.copy(alpha = .08f), fg: Color = Sg.c.fg, icon: String? = null) {
    Row(Modifier.height(22.dp).background(bg, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Ic(icon, fg, size = 12.dp); Spacer(Modifier.width(4.dp)) }
        T(text, body(11.5f, FontWeight.SemiBold), fg, maxLines = 1)
    }
}

@Composable
fun Pressable(modifier: Modifier = Modifier, pressed: Boolean, content: @Composable () -> Unit) {
    Box(modifier.scale(if (pressed) .95f else 1f)) { content() }
}

val NoPad = PaddingValues(0.dp)
@Composable fun VGap(h: Dp) = Spacer(Modifier.height(h))
@Composable fun HGap(w: Dp) = Spacer(Modifier.width(w))
@Composable fun RowScope.Fill() = Spacer(Modifier.weight(1f))
@Composable fun FullH(modifier: Modifier = Modifier) = Spacer(modifier.fillMaxHeight())
