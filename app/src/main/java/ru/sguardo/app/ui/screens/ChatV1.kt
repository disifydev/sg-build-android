package ru.sguardo.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.sguardo.app.data.Conversation
import ru.sguardo.app.data.Message
import ru.sguardo.app.data.Repo
import ru.sguardo.app.ui.Avatar
import ru.sguardo.app.ui.Ic
import ru.sguardo.app.ui.LocalRepo
import ru.sguardo.app.ui.Overlays
import ru.sguardo.app.ui.T
import ru.sguardo.app.ui.shadowCompat
import ru.sguardo.app.ui.theme.Onest
import ru.sguardo.app.ui.theme.Sg
import kotlin.math.roundToInt

// Чат v1 (эталон sguardo-messenger, HANDOFF-MOBILE.md): токены 1:1 из tokens.css, стеклянные капсулы,
// меню долгого нажатия как в Telegram iOS 26, пересылка листом, панель выбора, тост под закрепом.

/** Токены экрана чата (светлая / тёмная), как CPal на iOS. */
object CP {
    private val d @Composable get() = Sg.c.dark
    val chatBg @Composable get() = if (d) Color(0xFF0A1112) else Color(0xFFE8E4DC)
    val bubOut @Composable get() = if (d) Color(0xFF1F4A4D) else Color(0xFFD4EFE9)
    val bubOutText @Composable get() = if (d) Color(0xFFEEF8F6) else Color(0xFF0C2528)
    val bubOutMeta @Composable get() = if (d) Color(203, 237, 232).copy(alpha = .68f) else Color(19, 74, 79).copy(alpha = .68f)
    val bubIn @Composable get() = if (d) Color(0xFF182326) else Color(0xFFFFFFFF)
    val bubInText @Composable get() = if (d) Color(0xFFF0ECE4) else Color(0xFF14191A)
    val bubInMeta @Composable get() = bubInText.copy(alpha = .46f)
    val text @Composable get() = if (d) Color(0xFFF0ECE4) else Color(0xFF141717)
    val text2 @Composable get() = if (d) Color(0xFF98A3A1) else Color(0xFF5D6462)
    val text3 @Composable get() = if (d) Color(0xFF677473) else Color(0xFF8A908E)
    val separator @Composable get() = if (d) Color(0xFFEDE5D8).copy(alpha = .10f) else Color(0xFF141414).copy(alpha = .095f)
    val accent @Composable get() = if (d) Color(0xFF8FD3C9) else Color(0xFF134A4F)
    val accentSoft @Composable get() = accent.copy(alpha = if (d) .15f else .11f)
    val input @Composable get() = accent.copy(alpha = if (d) .10f else .08f)
    val scrim @Composable get() = if (d) Color.Black.copy(alpha = .54f) else Color(0xFF0F1C1E).copy(alpha = .28f)
    val glass @Composable get() = if (d) Color(0xFF1C2426).copy(alpha = .80f) else Color.White.copy(alpha = .82f)
    val danger = Color(0xFFFF3B30)
}

/** Текст чата: Onest. */
fun chatFont(size: Float, w: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = Onest, fontWeight = w, fontSize = size.sp)

/** Пружины эталона: stiffness 380–460, dampingRatio 0.85. */
fun <T> iosSpring() = spring<T>(dampingRatio = .86f, stiffness = 420f)
fun <T> bounceSpring() = spring<T>(dampingRatio = .62f, stiffness = 460f)

/** «Жидкое стекло» без размытия подложки: полупрозрачная заливка, тень и тонкая светлая кромка (на API < 31 то же самое). */
@Composable
fun Modifier.glassV1(shape: Shape, tint: Color? = null): Modifier {
    val dark = Sg.c.dark
    val edge = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) .16f else .9f), Color.White.copy(alpha = if (dark) .04f else .25f)))
    return this.shadowCompat(if (dark) 2.dp else 4.dp, shape).clip(shape).background(tint ?: CP.glass).border(.6.dp, edge, shape)
}

/** Прогрессивный скрим сверху: прячет ленту под статус-баром и шапкой. */
@Composable
fun ChatScrimV1(top: Boolean, height: Dp, modifier: Modifier = Modifier) {
    val bg = CP.chatBg
    Box(modifier.fillMaxWidth().height(height).background(Brush.verticalGradient(
        if (top) listOf(bg, bg.copy(alpha = .9f), bg.copy(alpha = 0f)) else listOf(bg.copy(alpha = 0f), bg.copy(alpha = .7f), bg.copy(alpha = .94f)))))
}

/** Шапка: три капсулы 44 — назад, имя и статус ровно по центру (maxWidth 204), аватар с логотипом сети. В режиме выбора — «Выбрано: N». */
@Composable
fun ChatHeaderV1(name: String, status: String, statusAccent: Boolean, network: String, selectCount: Int?, onBack: () -> Unit, onTitle: () -> Unit, onAvatar: () -> Unit,
                 menu: @Composable () -> Unit = {}, avatar: String? = null) {
    Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 6.dp).height(44.dp)) {
        Box(Modifier.align(Alignment.CenterStart).size(44.dp).glassV1(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
            Ic(if (selectCount != null) "x" else "chevL", CP.text, size = 22.dp)
        }
        Column(Modifier.align(Alignment.Center).padding(horizontal = 60.dp).widthIn(max = 204.dp).height(44.dp).glassV1(RoundedCornerShape(22.dp))
            .clickable(enabled = selectCount == null, onClick = onTitle).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (selectCount != null) T("Выбрано: $selectCount", chatFont(15f, FontWeight.SemiBold), CP.text, maxLines = 1)
            else {
                T(name, chatFont(15f, FontWeight.SemiBold), CP.text, maxLines = 1)
                T(status, chatFont(11.5f), if (statusAccent) CP.accent else CP.text2, maxLines = 1)
            }
        }
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
            if (selectCount == null) {
                Box(Modifier.size(44.dp).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onAvatar)) { Avatar(name, 44.dp, network, ring = CP.glass, url = avatar) }
            }
            menu()
        }
    }
}

/** Закреп-капсула 38: полоска, «Закреп:», текст, крестик. */
@Composable
fun PinCapsuleV1(text: String, onOpen: () -> Unit, onClose: () -> Unit) {
    val acc = CP.accent
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(38.dp).glassV1(RoundedCornerShape(19.dp)).clickable(onClick = onOpen).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(2.5.dp, 20.dp).background(acc, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(9.dp))
        T("Закреп: ", chatFont(11.5f, FontWeight.Bold), acc)
        T(text, chatFont(12.5f), CP.text, maxLines = 1, modifier = Modifier.weight(1f))
        Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Ic("x", CP.text2, size = 15.dp) }
    }
}

/** Тост чата (под закрепом). */
@Composable
fun ChatToastV1(text: String?) {
    AnimatedVisibility(text != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
            Row(Modifier.height(36.dp).glassV1(RoundedCornerShape(18.dp)).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Ic("check", CP.accent, size = 15.dp); Spacer(Modifier.width(6.dp))
                T(text ?: "", chatFont(13.5f, FontWeight.Medium), CP.text, maxLines = 1)
            }
        }
    }
}

/** Панель выбора внизу: «Переслать» и «Удалить». */
@Composable
fun SelectionBarV1(count: Int, canDelete: Boolean, onForward: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 12.dp, vertical = 8.dp).height(52.dp)
        .glassV1(RoundedCornerShape(26.dp)).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val on = count > 0
        Row(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).clickable(enabled = on && canDelete, onClick = onDelete), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Ic("trash", if (on && canDelete) CP.danger else CP.text3, size = 19.dp); Spacer(Modifier.width(7.dp))
            T("Удалить", chatFont(15f, FontWeight.Medium), if (on && canDelete) CP.danger else CP.text3)
        }
        Box(Modifier.size(1.dp, 24.dp).background(CP.separator))
        Row(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).clickable(enabled = on, onClick = onForward), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Ic("fwd", if (on) CP.accent else CP.text3, size = 19.dp); Spacer(Modifier.width(7.dp))
            T("Переслать", chatFont(15f, FontWeight.Medium), if (on) CP.accent else CP.text3)
        }
    }
}

/** Кружок выбора слева от сообщения. */
@Composable
fun SelectCheckV1(on: Boolean) {
    Box(Modifier.padding(end = 10.dp).size(24.dp).clip(CircleShape).background(if (on) CP.accent else Color.Transparent)
        .border(1.6.dp, if (on) CP.accent else CP.text3, CircleShape), contentAlignment = Alignment.Center) {
        if (on) Ic("check", if (Sg.c.dark) Color.Black else Color.White, size = 13.dp)
    }
}

data class MenuActionV1(val title: String, val icon: String, val danger: Boolean = false, val dividerBefore: Boolean = false, val run: () -> Unit)

val RX_MAIN = listOf("❤️", "👍", "🔥", "🙏", "😂", "👌", "🤝")
val RX_MORE = listOf("👏", "😍", "😮", "😢", "🎉", "💯", "🤔")

/**
 * Меню долгого нажатия как в Telegram iOS 26: размытый чат и скрим, капсула реакций (7 + ⌄ ещё 7) с двумя точками-«облачком»,
 * поднятый настоящий клон пузыря (1.02) и стеклянное меню 248 со строками 44 и одной чертой.
 */
@Composable
fun MsgMenuV1(out: Boolean, topY: Float, bubbleH: Float, canReact: Boolean, myReactions: Set<String>, actions: List<MenuActionV1>,
              onReact: (String) -> Unit, onClose: () -> Unit, lifted: @Composable () -> Unit) {
    BackHandler(onBack = onClose)
    val density = LocalDensity.current
    val screenH = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    var more by remember { mutableStateOf(false) }
    val rxH = with(density) { (if (canReact) 62 else 0).dp.toPx() }
    val menuH = with(density) { (actions.size * 44 + actions.count { it.dividerBefore } * 9 + 12).dp.toPx() }
    val minY = with(density) { 96.dp.toPx() }
    val maxY = screenH - menuH - bubbleH - rxH - with(density) { 40.dp.toPx() }
    val y = (topY - rxH).coerceAtMost(maxY).coerceAtLeast(minY)
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = .82f, stiffness = 420f)) }
    Box(Modifier.fillMaxSize().background(CP.scrim.copy(alpha = CP.scrim.alpha * appear.value))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)) {
        Column(Modifier.fillMaxWidth().offset { IntOffset(0, y.roundToInt()) }.padding(horizontal = 10.dp),
            horizontalAlignment = if (out) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canReact) Box {
                Column(Modifier.graphicsLayer {
                    val s = .6f + .4f * appear.value; scaleX = s; scaleY = s; alpha = appear.value
                    transformOrigin = TransformOrigin(if (out) .85f else .15f, 1f)
                }.glassV1(RoundedCornerShape(26.dp)).padding(horizontal = 5.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RX_MAIN.forEachIndexed { i, e -> RxCell(e, e in myReactions, i) { onReact(e) } }
                        Box(Modifier.size(34.dp).clip(CircleShape).background(CP.input).clickable { more = !more }, contentAlignment = Alignment.Center) {
                            Ic(if (more) "chevU" else "chevD", CP.text2, size = 18.dp)
                        }
                    }
                    AnimatedVisibility(more) {
                        Row(verticalAlignment = Alignment.CenterVertically) { RX_MORE.forEachIndexed { i, e -> RxCell(e, e in myReactions, i) { onReact(e) } } }
                    }
                }
                // «облачко мысли»: две уменьшающиеся точки к пузырю
                Box(Modifier.align(if (out) Alignment.BottomEnd else Alignment.BottomStart).offset(x = if (out) (-26).dp else 26.dp, y = 7.dp).size(11.dp).glassV1(CircleShape))
                Box(Modifier.align(if (out) Alignment.BottomEnd else Alignment.BottomStart).offset(x = if (out) (-20).dp else 20.dp, y = 16.dp).size(6.dp).glassV1(CircleShape))
            }
            Box(Modifier.padding(top = if (canReact) 8.dp else 0.dp).graphicsLayer { val s = 1f + .02f * appear.value; scaleX = s; scaleY = s }) { lifted() }
            Column(Modifier.width(248.dp).graphicsLayer {
                val s = .7f + .3f * appear.value; scaleX = s; scaleY = s; alpha = appear.value
                transformOrigin = TransformOrigin(if (out) 1f else 0f, 0f)
            }.glassV1(RoundedCornerShape(26.dp)).padding(vertical = 6.dp)) {
                actions.forEach { a ->
                    if (a.dividerBefore) Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(CP.separator))
                    Row(Modifier.fillMaxWidth().height(44.dp).clickable { onClose(); a.run() }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        T(a.title, chatFont(15.5f), if (a.danger) CP.danger else CP.text, modifier = Modifier.weight(1f))
                        Ic(a.icon, if (a.danger) CP.danger else CP.text, size = 19.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun RxCell(e: String, mine: Boolean, i: Int, onClick: () -> Unit) {
    val s = remember { Animatable(0f) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(i * 24L); s.animateTo(1f, spring(dampingRatio = .5f, stiffness = Spring.StiffnessMedium)) }
    Box(Modifier.size(38.dp).graphicsLayer { scaleX = s.value; scaleY = s.value }.clip(CircleShape).background(if (mine) CP.accentSoft else Color.Transparent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) { T(e, TextStyle(fontSize = 23.sp)) }
}

/** Пересылка листом: поиск, сетка 3 в ряд с логотипом сети и галочкой, комментарий, отправка. */
fun openForwardV1(ov: Overlays, repo: Repo, fromConv: String, ids: List<String>, onDone: (String) -> Unit) {
    ov.openSheet { ForwardSheetV1(repo, fromConv, ids) { msg -> ov.closeSheet(); onDone(msg) } }
}

@Composable
private fun ColumnScope.ForwardSheetV1(repo: Repo, fromConv: String, ids: List<String>, done: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(listOf<String>()) }
    var comment by remember { mutableStateOf("") }
    val convs = remember(q) {
        sortConvs(repo.state.value.conversations.filter { !it.archived && !it.trashed && it.id != fromConv })
            .filter { q.isBlank() || repo.nameOfConv(it).contains(q.trim(), ignoreCase = true) }
    }
    T(if (ids.size > 1) "Переслать ${ids.size} ${ru.sguardo.app.data.Fmt.plural(ids.size, "сообщение", "сообщения", "сообщений")}" else "Переслать", chatFont(17f, FontWeight.SemiBold), CP.text,
        modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp))
    Row(Modifier.fillMaxWidth().height(40.dp).background(CP.input, RoundedCornerShape(20.dp)).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic("search", CP.text3, size = 17.dp); Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (q.isEmpty()) T("Поиск клиента…", chatFont(15f), CP.text3)
            BasicTextField(q, { q = it }, singleLine = true, textStyle = chatFont(15f).copy(color = CP.text), cursorBrush = SolidColor(CP.accent), modifier = Modifier.fillMaxWidth())
        }
    }
    Spacer(Modifier.height(12.dp))
    Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).androidx_verticalScroll()) {
        convs.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { c ->
                    val on = c.id in picked
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { picked = if (on) picked - c.id else picked + c.id }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Box {
                            Avatar(repo.nameOfConv(c), 60.dp, if (on) null else c.network, ring = Color.Transparent, url = repo.contact(c.contactId)?.avatar)
                            if (on) Box(Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape).background(CP.accent).border(2.dp, CP.glass, CircleShape), contentAlignment = Alignment.Center) {
                                Ic("check", if (Sg.c.dark) Color.Black else Color.White, size = 12.dp)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        T(repo.nameOfConv(c), chatFont(12.5f, if (on) FontWeight.SemiBold else FontWeight.Normal), CP.text, maxLines = 1, align = TextAlign.Center, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (convs.isEmpty()) T("Никого не нашли", chatFont(14f), CP.text2, modifier = Modifier.align(Alignment.CenterHorizontally).padding(24.dp))
    }
    AnimatedVisibility(picked.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).heightIn(min = 44.dp).background(CP.input, RoundedCornerShape(22.dp)).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                if (comment.isEmpty()) T("Добавить комментарий…", chatFont(15f), CP.text3)
                BasicTextField(comment, { comment = it }, textStyle = chatFont(15f).copy(color = CP.text), cursorBrush = SolidColor(CP.accent), modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp))
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(44.dp).clip(CircleShape).background(CP.accent).clickable {
                val c = comment.trim()
                picked.forEach { to -> if (c.isNotEmpty()) repo.send(to, c); repo.forward(fromConv, ids, to) }
                done(if (picked.size == 1) "Переслано: ${repo.nameOfConv(repo.conv(picked[0]))}" else "Переслано в ${picked.size} ${ru.sguardo.app.data.Fmt.plural(picked.size, "чат", "чата", "чатов")}")
            }, contentAlignment = Alignment.Center) { Ic("send", if (Sg.c.dark) Color.Black else Color.White, size = 20.dp) }
        }
    }
}

@Composable
private fun Modifier.androidx_verticalScroll(): Modifier = this.verticalScroll(rememberScrollState())

/** Подсветка только пузыря: мягкое кольцо и свечение (никогда не вся строка и не реакции). */
@Composable
fun Modifier.bubbleHighlight(on: Boolean, shape: Shape): Modifier {
    val a = remember { Animatable(0f) }
    LaunchedEffect(on) { if (on) { a.animateTo(1f, iosSpring()); kotlinx.coroutines.delay(1300); a.animateTo(0f, spring(stiffness = 120f)) } else a.snapTo(0f) }
    if (a.value <= .01f) return this
    val acc = CP.accent
    return this.drawBehind {
        val o = shape.createOutline(size, layoutDirection, this)
        val g = 6.dp.toPx() * a.value
        inset(-g, -g) {
            drawOutline(shape.createOutline(Size(size.width, size.height), layoutDirection, this), acc.copy(alpha = .14f * a.value))
        }
        drawOutline(o, acc.copy(alpha = .55f * a.value), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
    }
}
