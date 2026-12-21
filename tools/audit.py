#!/usr/bin/env python3
"""Аудит debug-сборки на эмуляторе (демо-кабинет): проходит основные экраны, снимает экраны, меряет плавность,
проверяет крупный шрифт, тёмную тему, камеру, запись голосового, переименование папки и падения.
Запуск в CI после установки APK: python3 tools/audit.py <apk> <папка для снимков>. Пишет report.md в папку."""
import os, re, subprocess, sys, time, xml.etree.ElementTree as ET

APK, OUT = sys.argv[1], sys.argv[2]
PKG = "ru.sguardo.app"
os.makedirs(OUT, exist_ok=True)
log = []
W = H = 0


def sh(cmd, timeout=60, check=False):
    r = subprocess.run(cmd, shell=True, capture_output=True, text=True, timeout=timeout)
    if check and r.returncode:
        raise RuntimeError(f"{cmd}: {r.stderr.strip()[:300]}")
    return r.stdout


def adb(cmd, timeout=60):
    return sh(f"adb shell {cmd}", timeout)


def note(line):
    print(line, flush=True)
    log.append(line)


def shot(name):
    sh(f"adb exec-out screencap -p > '{OUT}/{name}.png'", 30)


def dump():
    for _ in range(4):
        adb("uiautomator dump /sdcard/ui.xml", 30)
        x = sh("adb exec-out cat /sdcard/ui.xml", 30)
        if "<hierarchy" in x:
            try:
                root = ET.fromstring(x[x.index("<hierarchy"):])
            except ET.ParseError:
                time.sleep(1)
                continue
            # системное окно эмулятора «Pixel Launcher isn't responding» закрывает экран приложения: жмём «Wait»
            if re.search(r"isn.t responding|не отвечает", x):
                for n in root.iter("node"):
                    if re.match(r"^(Wait|Подождать|Close app|Закрыть приложение)$", n.get("text", "")):
                        b = [int(v) for v in re.findall(r"\d+", n.get("bounds", ""))]
                        if len(b) == 4:
                            adb(f"input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}")
                            time.sleep(1.5)
                            break
                continue
            return root
        time.sleep(1)
    return None


def edit_field():
    root = dump()
    if root is None:
        return None
    for n in root.iter("node"):
        if n.get("class") == "android.widget.EditText":
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                return (x1 + x2) // 2, (y1 + y2) // 2, (x1, y1, x2, y2)
    return None


def keyboard_check(name):
    """Поле ввода должно оставаться над клавиатурой."""
    ime = adb("dumpsys input_method | grep -m1 mInputShown")
    f = edit_field()
    win = adb("dumpsys window InputMethod | grep -m1 -E 'mFrame=|frame='")
    m = re.search(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", win)
    kb_top = int(m.group(2)) if m else None
    # Android 9: окно клавиатуры на весь экран, её верх = верх окна + mGivenContentInsets
    ins = re.search(r"mGivenContentInsets=\[\d+,(\d+)\]", adb("dumpsys window InputMethod"))
    if kb_top is not None and ins:
        kb_top += int(ins.group(1))
    if kb_top is not None and kb_top < H * 0.3:
        kb_top = None  # не поняли, где клавиатура
    note(f"  {name}: клавиатура {'открыта' if 'true' in ime else 'не открылась'}, поле ввода y={f[2][1] if f else '?'}..{f[2][3] if f else '?'}, верх клавиатуры y={kb_top}")
    if f and kb_top and f[2][3] > kb_top + 2:
        note(f"  ! {name}: поле ввода уходит под клавиатуру")


def nodes(pattern, attrs=("text", "content-desc")):
    root = dump()
    if root is None:
        return []
    rx = re.compile(pattern, re.I)
    out = []
    for n in root.iter("node"):
        if any(rx.search(n.get(a) or "") for a in attrs):
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                out.append(((x1 + x2) // 2, (y1 + y2) // 2, n.get("text") or n.get("content-desc"), (x1, y1, x2, y2)))
    return out


def tap(x, y, wait=1.2):
    adb(f"input tap {x} {y}")
    time.sleep(wait)


def tap_text(pattern, wait=1.5, last=False):
    found = nodes(pattern)
    if not found:
        note(f"  · не нашла на экране: {pattern}")
        return False
    x, y, _, _ = found[-1] if last else found[0]
    tap(x, y, wait)
    return True


def back(wait=1.2):
    adb("input keyevent KEYCODE_BACK")
    time.sleep(wait)


def swipe(x1, y1, x2, y2, ms=300, wait=0.8):
    adb(f"input swipe {x1} {y1} {x2} {y2} {ms}")
    time.sleep(wait)


def crashed():
    lc = sh("adb logcat -d -b crash", 30)
    return [l for l in lc.splitlines() if PKG in l or "FATAL" in l]


def overflow_check(name):
    """Текст, который упирается в край экрана или вылезает за него (признак «уехало за экран»)."""
    root = dump()
    if root is None:
        return
    bad = []
    for n in root.iter("node"):
        t = (n.get("text") or "").strip()
        m = re.match(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", n.get("bounds", ""))
        if not t or not m:
            continue
        x1, y1, x2, y2 = map(int, m.groups())
        if x1 < 0 or x2 > W + 1:
            bad.append(f"«{t[:40]}» {x1}..{x2}")
    if bad:
        note(f"  ! {name}: текст за краем экрана: " + "; ".join(bad[:6]))


def jank(label, action):
    adb(f"dumpsys gfxinfo {PKG} reset")
    action()
    g = adb(f"dumpsys gfxinfo {PKG}")
    tot = re.search(r"Total frames rendered: (\d+)", g)
    jk = re.search(r"Janky frames: (\d+) \(([\d.]+)%\)", g)
    p90 = re.search(r"90th percentile: (\d+)ms", g)
    p99 = re.search(r"99th percentile: (\d+)ms", g)
    note(f"  плавность «{label}»: кадров {tot.group(1) if tot else '?'}, рывков {jk.group(2) + '%' if jk else '?'}, "
         f"90% кадров ≤ {p90.group(1) if p90 else '?'} мс, 99% ≤ {p99.group(1) if p99 else '?'} мс")


def launch(demo=True):
    adb(f"am force-stop {PKG}")
    time.sleep(1)
    adb(f"am start -W -n {PKG}/.MainActivity" + (" --ez sg_demo true" if demo else ""), 60)
    time.sleep(6)


TABS = ["Сводка", "Чаты", "Расписа", "Оплаты", "Ещё"]


def nav(i, wait=2):
    """Нижняя панель приложения: 0 Сводка, 1 Чаты, 2 Расписание, 3 Оплаты, 4 Ещё (по подписи, не по координатам:
    внизу экрана бывает системная панель «назад / домой»)."""
    found = [n for n in nodes(f"^{TABS[i]}") if n[1] > H * 0.75]
    if found:
        tap(found[-1][0], found[-1][1] - 40, wait)
    else:
        # подписи вкладок Compose отдаёт не всегда: жмём по месту, над системной панелью «назад / домой»
        bottom = app_bottom()
        x, y = int(W * (i + 0.5) / 5), bottom - int(H * 0.035)
        note(f"  · вкладка {TABS[i]}: по месту ({x},{y})")
        tap(x, y, wait)


def app_bottom():
    """Нижний край окна приложения (на Android 9 под ним системная панель «назад / домой»)."""
    root = dump()
    best = H
    if root is not None:
        ys = []
        for n in root.iter("node"):
            if n.get("package") == PKG:
                m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
                if m:
                    ys.append(int(m.group(4)))
        if ys:
            best = max(ys)
    return best


def composer():
    """Где в переписке скрепка и микрофон: по полю ввода (по координатам экрана промахивались на маленьком телефоне)."""
    f = edit_field()
    if not f:
        return None, None
    _, cy, (x1, y1, x2, y2) = f
    clip = (x2 + (W * 28) // 1080 * 2, cy)  # скрепка сразу правее текстового поля
    mic = ((x2 + W) // 2, cy)
    return clip, mic


def open_chat(name="Анна Соколова"):
    for _ in range(3):
        time.sleep(1.2)
        if tap_text(f"^{name}$", 2.5) and not nodes(r"^Все аккаунты$"):
            return True
    return False


def step(title, fn):
    note(f"\n## {title}")
    t = time.time()
    try:
        fn()
    except Exception as e:  # noqa: BLE001
        note(f"  ! шаг сломался: {e}")
    c = crashed()
    if c:
        note("  !!! ПАДЕНИЕ: " + " | ".join(c[:5]))
        sh("adb logcat -b crash -c")
    note(f"  ({time.time() - t:.0f} с)")


# ---------- подготовка ----------
size = adb("wm size")
m = re.search(r"(\d+)x(\d+)", size)
W, H = (int(m.group(1)), int(m.group(2))) if m else (1080, 2400)
note(f"# Аудит Sguardo Android (демо-кабинет)\nЭкран эмулятора {W}x{H}, Android {adb('getprop ro.build.version.release').strip()}")
sh(f"adb install -r -g '{APK}'", 180, check=True)
for p in ["POST_NOTIFICATIONS", "CAMERA", "RECORD_AUDIO", "READ_CONTACTS"]:
    adb(f"pm grant {PKG} android.permission.{p}")
adb("settings put global hide_error_dialogs 1")
sh("adb logcat -c; adb logcat -b crash -c")


def first_run():
    adb(f"am start -W -n {PKG}/.MainActivity", 60)
    time.sleep(8)
    shot("00_first_run")
    note("  первый запуск без демо снят: 00_first_run")
    launch(demo=True)
    shot("01_demo_home")
    overflow_check("Сводка")


step("Первый запуск и вход в демо", first_run)


def chats():
    nav(1)
    shot("02_chats")
    overflow_check("Чаты")
    jank("листание чатов", lambda: [swipe(W // 2, int(H * .8), W // 2, int(H * .25), 120, 0.5) for _ in range(6)] + [swipe(W // 2, int(H * .25), W // 2, int(H * .85), 120, 0.5) for _ in range(6)])
    for f in ["Непрочитанные", "Ждут ответа", "Все"]:
        if tap_text(f"^{f}", 1.2):
            shot(f"02b_filter_{f[:6]}")
    if tap_text(r"Все папки", 1.2):
        shot("02c_folders_menu")
        back()


step("Чаты: список, фильтры, плавность", chats)


def chat():
    nav(1)
    note(f"  переписка открылась: {'да' if open_chat() else 'НЕТ'}")
    shot("03_chat")
    overflow_check("Переписка")
    jank("листание переписки", lambda: [swipe(W // 2, int(H * .3), W // 2, int(H * .8), 150, 0.4) for _ in range(5)] + [swipe(W // 2, int(H * .8), W // 2, int(H * .3), 150, 0.4) for _ in range(5)])
    # длинный текст в поле ввода: не должен вылезать за экран
    f = edit_field()
    if f:
        tap(f[0], f[1], 2)
        shot("03a_keyboard")
        keyboard_check("Переписка")
        adb("input text " + "Proverka_dlinnogo_soobshcheniya_bez_probelov_" * 3, 30)
        time.sleep(1)
        shot("03b_long_input")
        overflow_check("Поле ввода с длинным текстом")
        for _ in range(140):
            adb("input keyevent KEYCODE_DEL")
        back(0.8)


step("Переписка: листание, длинный текст", chat)


def voice():
    mic = nodes(r"микрофон|голос|запис|mic", ("content-desc",))
    _, by_field = composer()
    x, y = (mic[0][0], mic[0][1]) if mic else by_field if by_field else (int(W * .91), int(H * .955))
    note(f"  кнопка записи: {'найдена по подписи' if mic else 'рядом с полем ввода' if by_field else 'по координатам'} ({x},{y})")
    # с 21.12 запись без удержания: касание пишет, в поле пауза, крестик и «Отправить»
    tap(x, y, 2.2)
    shot("04_voice_recording")
    pz = nodes(r"^Пауза$", ("content-desc",))
    note(f"  пауза в поле: {'есть' if pz else 'НЕТ'}")
    if pz:
        tap(pz[0][0], pz[0][1], 1.2)
        shot("04a_voice_paused")
        go = nodes(r"^Продолжить запись$", ("content-desc",))
        if go:
            tap(go[0][0], go[0][1], 1.5)
    snd = nodes(r"^Отправить голосовое$", ("content-desc",))
    note(f"  отправка голосового: {'есть' if snd else 'НЕТ'}")
    if snd:
        tap(snd[0][0], snd[0][1], 2)
    shot("04b_voice_after")
    errs = sh(f"adb logcat -d | grep -iE 'MediaRecorder|AudioRecord|SGREC' | tail -8", 30)
    if errs.strip():
        note("  лог записи:\n    " + "\n    ".join(errs.strip().splitlines()[-6:]))


step("Запись голосового (удержание кнопки)", voice)


def attach_camera():
    clip = nodes(r"^Вложения$|скрепк|attach|прикреп", ("content-desc",))
    by_field, _ = composer()
    x, y = (clip[0][0], clip[0][1]) if clip else by_field if by_field else (int(W * .75), int(H * .955))
    tap(x, y, 1.5)
    shot("05_attach_menu")
    tap_text(r"^Медиа$", 2)
    shot("05_attach_sheet")
    overflow_check("Лист вложений")
    if tap_text(r"^Камера$", 3):
        shot("05b_camera_menu")
        if tap_text(r"Фото|Снять фото|Сфотографировать", 5):
            shot("05c_camera_app")
            # системная камера эмулятора: затвор
            adb("input keyevent KEYCODE_CAMERA")
            time.sleep(3)
            shot("05d_camera_after_shutter")
            tap_text(r"Done|Готово|OK|ОК|✓", 3)
            shot("05e_after_camera")
    for _ in range(3):
        back(1)
    launch(demo=True)


step("Вложения и камера", attach_camera)


def folders():
    nav(4)
    shot("06_more")
    overflow_check("Ещё")
    tap_text(r"Папки и классы", 2)
    shot("07_folders")
    overflow_check("Папки и классы")
    if tap_text(r"^Новые$", 1.5):
        shot("07b_folder_sheet")
        f = nodes(r"^Новые$")
        if f:
            tap(f[0][0], f[0][1], 0.8)
            adb("input keyevent KEYCODE_MOVE_END")
            for _ in range(10):
                adb("input keyevent KEYCODE_DEL")
            adb("input text Pervyy_urok")
            time.sleep(0.8)
            shot("07c_folder_typed")
            tap_text(r"^Сохранить$", 2)
            shot("07d_folder_saved")
            ok = nodes(r"Pervyy_urok")
            note(f"  переименование папки: {'новое имя видно в списке' if ok else 'НОВОЕ ИМЯ НЕ ПОЯВИЛОСЬ'}")
    # классы
    swipe(W // 2, int(H * .8), W // 2, int(H * .3), 300, 1)
    shot("07e_classes")
    for _ in range(2):
        back(1)


step("Папки: переименование, классы", folders)


def tabs():
    launch(demo=True)
    for i, t in [(0, "Сводка"), (2, "Расписание"), (3, "Оплаты")]:
        nav(i)
        shot(f"08_{t}")
        overflow_check(t)
        swipe(W // 2, int(H * .8), W // 2, int(H * .3), 300, 1)
        shot(f"08_{t}_низ")


step("Сводка, Расписание, Оплаты", tabs)


def big_font():
    adb("settings put system font_scale 1.3")
    launch(demo=True)
    shot("09_big_home")
    overflow_check("Сводка, шрифт 130%")
    nav(1)
    shot("09b_big_chats")
    overflow_check("Чаты, шрифт 130%")
    open_chat()
    shot("09c_big_chat")
    f = edit_field()
    if f:
        tap(f[0], f[1], 2)
        adb("input text Proverka_bolshogo_shrifta_" * 4, 30)
        time.sleep(1)
        shot("09c2_big_keyboard")
        keyboard_check("Переписка, шрифт 130%")
    back(0.8)
    overflow_check("Переписка, шрифт 130%")
    back()
    back()
    nav(4)
    shot("09d_big_more")
    overflow_check("Ещё, шрифт 130%")
    tap_text(r"Папки и классы", 2)
    shot("09e_big_folders")
    overflow_check("Папки, шрифт 130%")
    adb("settings put system font_scale 1.0")


step("Крупный шрифт 130% (как у людей 55+)", big_font)


def dark():
    adb("cmd uimode night yes")
    launch(demo=True)
    shot("10_dark_home")
    nav(1)
    shot("10b_dark_chats")
    open_chat()
    shot("10c_dark_chat")
    back()
    nav(4)
    shot("10d_dark_more")
    nav(3)
    shot("10e_dark_pays")
    adb("cmd uimode night no")


step("Тёмная тема", dark)


def message_menu():
    launch(demo=True)
    nav(1)
    open_chat()
    # долгое нажатие на последнее входящее сообщение
    m = nodes(r"когда можно начать")
    if m:
        adb(f"input swipe {m[-1][0]} {m[-1][1]} {m[-1][0]} {m[-1][1]} 900")
        time.sleep(1.5)
        shot("11_message_menu")
        overflow_check("Меню сообщения")
        if tap_text(r"^Ответить$", 1.5):
            shot("11b_reply")
        back(0.8)
    # карточка клиента из шапки
    if tap_text(r"^Анна Соколова$", 2):
        shot("12_client_card")
        overflow_check("Карточка клиента")
        swipe(W // 2, int(H * .8), W // 2, int(H * .3), 300, 1)
        shot("12b_client_card_low")
        back()
    for _ in range(2):
        back(0.8)


step("Меню сообщения, ответ, карточка клиента", message_menu)


def search_new():
    launch(demo=True)
    nav(1)
    s_ = nodes(r"поиск|search", ("content-desc", "text"))
    tap(*(s_[0][:2] if s_ else (int(W * .86), int(H * .045))), 1.5)
    adb("input text Anna")
    time.sleep(1.2)
    shot("13_search")
    back(0.8)
    if not nodes(r"^Все аккаунты$"):
        back(0.8)
    # новая переписка / клиент (карандаш над нижней панелью)
    fab = nodes(r"^Новое сообщение$", ("content-desc",))
    note(f"  карандаш: {'найден' if fab else 'НЕ НАЙДЕН'}")
    tap(fab[0][0], fab[0][1], 2.5) if fab else tap(int(W * .9), int(H * .82), 2.5)
    note(f"  карандаш открыл «Новое сообщение»: {'да' if nodes(r'Имя клиента|Новое сообщение$', ('text',)) else 'НЕТ'}")
    shot("14_new_chat")
    overflow_check("Новый клиент")
    back(0.8)


step("Поиск и новый клиент", search_new)


def offline():
    launch(demo=True)
    adb("svc wifi disable")
    adb("svc data disable")
    time.sleep(4)
    nav(1)
    shot("15_offline")
    adb("svc wifi enable")
    adb("svc data enable")
    time.sleep(4)
    shot("15b_online_again")


step("Без интернета и обратно", offline)


def rotate():
    launch(demo=True)
    adb("settings put system accelerometer_rotation 0")
    adb("settings put system user_rotation 1")
    time.sleep(3)
    nav(1)
    shot("16_landscape")
    adb("settings put system user_rotation 0")
    time.sleep(2)


step("Поворот экрана", rotate)


def cold_start():
    adb(f"am force-stop {PKG}")
    out = adb(f"am start -W -n {PKG}/.MainActivity --ez sg_demo true", 60)
    tt = re.search(r"TotalTime: (\d+)", out)
    note(f"  холодный запуск: {tt.group(1) + ' мс' if tt else '?'}")
    mem = adb(f"dumpsys meminfo {PKG} | grep -E 'TOTAL PSS|TOTAL:'")
    note(f"  память: {' '.join(mem.split())[:120]}")


step("Скорость запуска и память", cold_start)

anr = sh("adb logcat -d | grep -E 'ANR in ru.sguardo|FATAL EXCEPTION' | head -5", 30)
note("\n## Итог по падениям\n  " + (anr.strip() or "падений и зависаний (ANR) в журнале нет"))
sh(f"adb logcat -d > '{OUT}/logcat.txt'", 60)
open(os.path.join(OUT, "report.md"), "w", encoding="utf-8").write("\n".join(log) + "\n")
print("готово")
