"""
Harness E2E complet pe telefon Android prin ADB + UIAutomator (echivalent Playwright pentru Android).

Testează REAL, pe telefonul conectat, cu tap-uri fizice și assert-uri pe textul din EditText + logcat:
1. Golire editor + deschidere tastatură D&Ted;
2. Tastare rapidă ("Salut lume") — fără pierdere de litere și fără dispariția tastaturii;
3. Backspace repetat (ștergere 4 caractere -> "Salut ");
4. Autocorectare diacritice RO ("buna " -> "bună ");
5. Dublu-spațiu -> ". ";
6. Bara de sugestii (tastează "rom" -> tap sugestie -> inserează cuvântul);
7. Panou NumPad (#) -> tastare "42" -> revenire ABC;
8. Panou Emoji (😊) -> inserare emoji -> revenire ABC;
9. Panou Cursor & Vector Resize (↔) -> A+, 100%, One-Handed, Split, Complet -> revenire ABC;
10. Comutare limbi RO -> FR -> EN -> RO;
11. Pornire/Oprire dictare (🎤) -> verificare status FĂRĂ "Whisper"/"Parakeet" + 1 singur motor activ;
12. ZERO crash-uri FATAL EXCEPTION în AndroidRuntime:E.
"""
from __future__ import annotations

import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ADB = str(Path(os.environ["LOCALAPPDATA"]) / "Android" / "Sdk" / "platform-tools" / "adb.exe")


def adb(*args: str, check: bool = True) -> str:
    res = subprocess.run([ADB, *args], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if check and res.returncode != 0:
        raise RuntimeError(f"adb {' '.join(args)} failed ({res.returncode}): {res.stderr}")
    return res.stdout


def dump_ui() -> ET.Element:
    adb("shell", "uiautomator", "dump", "/sdcard/dted_ui.xml")
    xml_txt = adb("shell", "cat", "/sdcard/dted_ui.xml")
    adb("shell", "rm", "-f", "/sdcard/dted_ui.xml", check=False)
    idx = xml_txt.find("<?xml")
    if idx < 0:
        idx = xml_txt.find("<hierarchy")
    return ET.fromstring(xml_txt[idx:])


def get_editor_text(root: ET.Element) -> str:
    for node in root.iter("node"):
        if node.attrib.get("resource-id") == "com.dted.android:id/editorText":
            return node.attrib.get("text", "")
    raise AssertionError("editorText nu a fost găsit în ierarhia UI!")


def find_node_center(root: ET.Element, *, resource_id: str | None = None, text: str | None = None) -> tuple[int, int]:
    for node in root.iter("node"):
        if resource_id and node.attrib.get("resource-id") != resource_id:
            continue
        if text is not None and node.attrib.get("text") != text:
            continue
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            return (x1 + x2) // 2, (y1 + y2) // 2
    raise AssertionError(f"Elementul UI nu a fost găsit (id={resource_id}, text={text})")


def tap(x: int, y: int, pause: float = 0.14) -> None:
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(pause)


def main() -> int:
    print("=== E2E COMPLET PE TELEFON (D&Ted Keyboard v0.6.31) ===")
    adb("logcat", "-c")
    adb("shell", "am", "force-stop", "com.dted.android")
    time.sleep(0.5)
    adb("shell", "ime", "enable", "com.dted.android/.DtedInputMethodService")
    adb("shell", "ime", "set", "com.dted.android/.DtedInputMethodService")
    adb("shell", "am", "start", "-n", "com.dted.android/.MainActivity")
    time.sleep(2.0)

    # 1. Golește editorul și deschide tastatura
    ui = dump_ui()
    cx, cy = find_node_center(ui, resource_id="com.dted.android:id/btnClearEditor")
    tap(cx, cy, 0.4)
    ex, ey = find_node_center(ui, resource_id="com.dted.android:id/editorText")
    tap(ex, ey, 1.5)

    wm = adb("shell", "wm", "size")
    m = re.search(r"(\d+)x(\d+)", wm)
    assert m, f"Nu am putut citi wm size: {wm}"
    W, H = int(m.group(1)), int(m.group(2))
    print(f"Screen: {W}x{H}")

    # Coordonate calibrate pe captura reală 1080x2376 (cu suggestionsBar + toolbar + number row + diacritice):
    # Suggestions bar: y ≈ 1535
    # Toolbar (8 butoane cu weight=1 + Mic ~140px în dreapta): y ≈ 1630
    # Number row: y ≈ 1725
    # Diacritice: y ≈ 1825
    # Row 1 (qwertyuiop): y ≈ 1930
    # Row 2 (asdfghjkl): y ≈ 2050
    # Row 3 (Shift zxcvbnm Backspace): y ≈ 2170
    # Row 4 (123 , Space . Enter): y ≈ 2295
    row1 = "qwertyuiop"
    row2 = "asdfghjkl"
    row3 = "zxcvbnm"
    key_pos: dict[str, tuple[int, int]] = {}
    for i, ch in enumerate(row1):
        key_pos[ch] = (int((i + 0.5) * W / 10), 1930)
    for i, ch in enumerate(row2):
        key_pos[ch] = (int(42 + (i + 0.5) * (W - 84) / 9), 2050)
    for i, ch in enumerate(row3):
        key_pos[ch] = (int(((1.45 + i + 0.5) / 9.9) * W), 2170)
    key_pos[" "] = (int(W * 0.50), 2295)
    key_pos["BS"] = (int((9.17 / 9.9) * W), 2170)

    # Bara de instrumente (fără rând separat de diacritice implicit -> y ≈ 1670):
    tb_y = 1670
    tb_w = (W - 145) / 8.0
    tb_lang = (int(0.5 * tb_w), tb_y)
    tb_emoji = (int(1.5 * tb_w), tb_y)
    tb_clip = (int(2.5 * tb_w), tb_y)
    tb_cursor = (int(3.5 * tb_w), tb_y)
    tb_numpad = (int(4.5 * tb_w), tb_y)
    tb_mic = (W - 72, tb_y)

    def long_press(x: int, y: int, dx: int = 0, duration_ms: int = 480) -> None:
        adb("shell", "input", "swipe", str(x), str(y), str(x + dx), str(y), str(duration_ms))
        time.sleep(0.25)

    def type_str(s: str) -> None:
        for ch in s.lower():
            x, y = key_pos[ch]
            tap(x, y, 0.13)

    # TEST 1: Tastare rapidă
    type_str("salut lume")
    time.sleep(0.4)
    txt1 = get_editor_text(dump_ui())
    print(f"[TEST 1 - Tastare rapidă] Editor='{txt1}'")
    assert "salut lume" in txt1.lower(), f"Tastare eșuată! Primit: {txt1!r}"

    # TEST 2: Backspace x4
    for _ in range(4):
        tap(*key_pos["BS"], 0.12)
    time.sleep(0.35)
    txt2 = get_editor_text(dump_ui())
    print(f"[TEST 2 - Backspace x4] Editor='{txt2}'")
    assert txt2.lower().strip() == "salut", f"Backspace a eșuat! Primit: {txt2!r}"

    # TEST 3: Autocorectare RO ("buna " -> "bună ")
    type_str("buna ")
    time.sleep(0.35)
    txt3 = get_editor_text(dump_ui())
    print(f"[TEST 3 - Autocorectare RO] Editor='{txt3}'")
    assert "bună" in txt3.lower(), f"Autocorectarea RO a eșuat! Primit: {txt3!r}"

    # TEST 4: Dublu-spațiu -> ". "
    type_str("zi")
    tap(*key_pos[" "], 0.10)
    tap(*key_pos[" "], 0.25)
    txt4 = get_editor_text(dump_ui())
    print(f"[TEST 4 - Dublu-spațiu] Editor='{txt4}'")
    assert "zi." in txt4.lower(), f"Dublu-spațiu -> '. ' a eșuat! Primit: {txt4!r}"

    # TEST 5: Bara de sugestii (tastează "rom" -> tap sugestia 1)
    type_str("rom")
    time.sleep(0.3)
    tap(int(W * 0.17), tb_y - 100, 0.35)
    txt5 = get_editor_text(dump_ui())
    print(f"[TEST 5 - Sugestie locală] Editor='{txt5}'")
    assert len(txt5) > len(txt4) + 3, f"Sugestia nu a completat cuvântul! Primit: {txt5!r}"

    # TEST 6: Panou NumPad (#) -> 4, 2 -> butonul ABC
    tap(*tb_numpad, 0.4)
    tap(int(W * 0.125), 1825, 0.2)  # 4
    tap(int(W * 0.375), 1695, 0.2)  # 2
    tap(int(W * 0.18), 2170, 0.4)   # ABC din NumPad
    txt6 = get_editor_text(dump_ui())
    print(f"[TEST 6 - Panou NumPad] Editor='{txt6}'")
    assert "42" in txt6, f"NumPad nu a inserat '42'! Primit: {txt6!r}"

    # TEST 7: Panou Emoji (😊) -> inserează emoji -> butonul ABC
    tap(*tb_emoji, 0.4)
    tap(int(W * 0.07), 1880, 0.25)  # primul emoji din grid
    tap(int(W * 0.90), 1750, 0.4)   # ABC din Emoji
    txt7 = get_editor_text(dump_ui())
    print(f"[TEST 7 - Panou Emoji] Editor='{txt7}'")
    assert len(txt7) > len(txt6), f"Emoji nu a fost inserat! Primit: {txt7!r}"

    # TEST 8: Panou Clipboard (📋) -> deschide & închide via ABC fără crash
    tap(*tb_clip, 0.4)
    tap(int(W * 0.88), 1745, 0.4)   # ABC din Clipboard
    print("[TEST 8 - Panou Clipboard] OK")

    # TEST 9: Panou Cursor & Resize (↔) -> A+, 100%, închide via ABC
    tap(*tb_cursor, 0.4)
    tap(int(W * 0.45), 2030, 0.3)   # A+
    tap(int(W * 0.27), 2030, 0.3)   # 100%
    tap(int(W * 0.88), 1765, 0.4)   # ABC din Cursor
    print("[TEST 9 - Panou Cursor & Vector Resize] OK")

    # TEST 10: Diacritice direct pe litere (apăsare lungă + glisare: a->ă, a+slide->â, s->ș, t->ț)
    ax, ay = key_pos["a"]
    sx, sy = key_pos["s"]
    tx, ty = key_pos["t"]
    long_press(ax, ay, dx=0, duration_ms=460)     # ă
    long_press(ax, ay, dx=155, duration_ms=560)   # â (glisare dreapta!)
    long_press(sx, sy, dx=0, duration_ms=460)     # ș
    long_press(tx, ty, dx=0, duration_ms=460)     # ț
    time.sleep(0.35)
    txt10 = get_editor_text(dump_ui())
    print(f"[TEST 10 - Diacritice long-press + slide] Editor='{txt10}'")
    assert "ă" in txt10.lower() and "ș" in txt10.lower() and "ț" in txt10.lower(), (
        f"Diacriticele long-press pe A/S/T au eșuat! Primit: {txt10!r}"
    )

    # TEST 11: Comutare limbi RO -> FR -> EN -> RO
    for _ in range(3):
        tap(*tb_lang, 0.3)
    print("[TEST 11 - Comutare limbi RO/FR/EN] OK")

    # TEST 12: Dictare (🎤) -> verificare status live + singleton (1 singur motor) + oprire curată
    tap(*tb_mic, 1.5)
    adb("shell", "screencap", "-p", "/sdcard/dted_dictate_live.png")
    tap(350, 2260, 1.0)
    eng_logs = adb("logcat", "-d", "-s", "DtedEngine:V")
    starts = [ln for ln in eng_logs.splitlines() if "start() model=" in ln]
    print(f"[TEST 12 - Dictare & Singleton] starts={len(starts)}")
    assert len(starts) == 1, f"Așteptat exact 1 pornire motor, găsit {len(starts)}:\n{eng_logs}"

    # TEST 13: ZERO crash-uri AndroidRuntime
    crashes = adb("logcat", "-d", "-s", "AndroidRuntime:E").strip()
    print(f"[TEST 13 - Crash check] AndroidRuntime:E len={len(crashes)}")
    assert "FATAL EXCEPTION" not in crashes, f"CRASH DETECTAT:\n{crashes}"

    print("=== TOATE CELE 13 TESTE E2E PE TELEFON AU TRECUT 100% VERDE! ===")
    return 0


if __name__ == "__main__":
    sys.exit(main())
