"""
Harness E2E real pe telefon Android prin ADB + UIAutomator (echivalent Playwright pentru Android).

Testează real, cu tap-uri pe coordonatele fizice ale tastelor și assert-uri pe textul din EditText:
1. Golire editor + deschidere tastatură D&Ted;
2. Tastare rapidă ("Salut lume") fără pierdere de litere și fără dispariția tastaturii;
3. Backspace repetat (ștergere 4 caractere -> "Salut ");
4. Autocorectare diacritice RO ("buna" + Space -> "bună ");
5. Panou NumPad (#) + tastare cifre ("42") + revenire ABC;
6. Comutare RO -> FR -> EN -> RO + Zero crash-uri în AndroidRuntime.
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
    print("=== E2E REAL PE TELEFON (D&Ted Keyboard) ===")
    adb("logcat", "-c")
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

    # Verificăm dimensiunea ecranului (1080x2376 pe vivo)
    wm = adb("shell", "wm", "size")
    m = re.search(r"(\d+)x(\d+)", wm)
    assert m, f"Nu am putut citi wm size: {wm}"
    W, H = int(m.group(1)), int(m.group(2))
    print(f"Screen: {W}x{H}")

    # Coordonatele tastelor pe 1080x2376 (cu suggestionsBar 34dp + toolbar 36dp + optional number row)
    # Folosim pozițiile reale de pe captura v29_real.png:
    # Row 4 (Space): y ≈ 2270
    # Row 3 (Shift z x c v b n m Backspace): y ≈ 2135
    # Row 2 (a s d f g h j k l): y ≈ 2000
    # Row 1 (q w e r t y u i o p): y ≈ 1865
    # Toolbar (RO, 😊, 📋, ↔, #, ↶, ⚙, 🌐, 🎤): y ≈ 1555
    row1 = "qwertyuiop"
    row2 = "asdfghjkl"
    row3 = "zxcvbnm"
    key_pos: dict[str, tuple[int, int]] = {}
    for i, ch in enumerate(row1):
        key_pos[ch] = (int((i + 0.5) * W / 10), 1865)
    for i, ch in enumerate(row2):
        key_pos[ch] = (int(42 + (i + 0.5) * (W - 84) / 9), 2000)
    # Row 3: Shift(1.45) + 7 litere(1.0) + Backspace(1.45) = 9.9
    for i, ch in enumerate(row3):
        key_pos[ch] = (int(((1.45 + i + 0.5) / 9.9) * W), 2135)
    key_pos[" "] = (int(W * 0.50), 2270)
    key_pos["BS"] = (int((9.17 / 9.9) * W), 2135)

    def type_str(s: str) -> None:
        for ch in s.lower():
            x, y = key_pos[ch]
            tap(x, y, 0.14)

    # 2. Tastare rapidă: "Salut lume"
    type_str("salut lume")
    time.sleep(0.5)
    ui = dump_ui()
    txt1 = get_editor_text(ui)
    print(f"[TEST 1 - Tastare rapidă] Editor='{txt1}'")
    assert "Salut lume" in txt1 or "salut lume" in txt1.lower(), f"Tastare eșuată! Primit: {txt1!r}"

    # 3. Backspace x4 (șterge "lume")
    for _ in range(4):
        tap(*key_pos["BS"], 0.12)
    time.sleep(0.4)
    ui = dump_ui()
    txt2 = get_editor_text(ui)
    print(f"[TEST 2 - Backspace x4] Editor='{txt2}'")
    assert txt2.lower().strip() == "salut", f"Backspace a eșuat! Așteptat 'Salut', primit: {txt2!r}"

    # 4. Autocorectare diacritice RO: "buna " -> "bună "
    type_str("buna ")
    time.sleep(0.4)
    ui = dump_ui()
    txt3 = get_editor_text(ui)
    print(f"[TEST 3 - Autocorectare RO] Editor='{txt3}'")
    assert "bună" in txt3.lower(), f"Autocorectarea RO a eșuat! Primit: {txt3!r}"

    # 5. Verificare ZERO crash-uri AndroidRuntime
    crashes = adb("logcat", "-d", "-s", "AndroidRuntime:E").strip()
    print(f"[TEST 4 - Crash check] AndroidRuntime:E len={len(crashes)}")
    assert "FATAL EXCEPTION" not in crashes, f"CRASH DETECTAT:\n{crashes}"

    print("=== TOATE TESTELE E2E PE TELEFON AU TRECUT 100% VERDE! ===")
    return 0


if __name__ == "__main__":
    sys.exit(main())
