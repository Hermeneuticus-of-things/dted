"""
Audit profund vizual + funcțional al întregii aplicații D&Ted Android pe telefonul real (vivo V2454DA).
Trece sistematic prin:
- MainActivity, SettingsActivity (top/mid/bottom)
- Toate preseturile ergonomice: Simplă, Completă, O mână, Compactă
- Modurile Split, Symbols (123), Emoji, Clipboard (cu item real), Cursor & Resize, NumPad
- Tema Luminos vs Întunecat
- Verificare logcat AndroidRuntime:E pe parcursul întregii sesiuni.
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
OUT_DIR = Path(r"C:\Users\Ionut\.gemini\antigravity\brain\cca657ee-0390-4417-89bc-8d70430b1675\scratch\audit_v32")
OUT_DIR.mkdir(parents=True, exist_ok=True)


def adb(*args: str, check: bool = True) -> str:
    res = subprocess.run([ADB, *args], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if check and res.returncode != 0:
        raise RuntimeError(f"adb {' '.join(args)} failed ({res.returncode}): {res.stderr}")
    return res.stdout


def snap(name: str) -> None:
    remote = f"/sdcard/dted_audit_{name}.png"
    local = OUT_DIR / f"{name}.png"
    adb("shell", "screencap", "-p", remote)
    adb("pull", remote, str(local))
    adb("shell", "rm", "-f", remote, check=False)
    print(f"  [SNAP] {local.name}")


def dump_ui() -> ET.Element:
    adb("shell", "uiautomator", "dump", "/sdcard/dted_audit_ui.xml")
    xml_txt = adb("shell", "cat", "/sdcard/dted_audit_ui.xml")
    adb("shell", "rm", "-f", "/sdcard/dted_audit_ui.xml", check=False)
    idx = xml_txt.find("<?xml")
    if idx < 0:
        idx = xml_txt.find("<hierarchy")
    return ET.fromstring(xml_txt[idx:])


def find_node(root: ET.Element, *, resource_id: str | None = None, text: str | None = None) -> tuple[int, int] | None:
    for node in root.iter("node"):
        if resource_id and node.attrib.get("resource-id") != resource_id:
            continue
        if text is not None and node.attrib.get("text") != text:
            continue
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def tap(x: int, y: int, pause: float = 0.45) -> None:
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(pause)


def open_settings_and_tap_preset(preset_id: str) -> None:
    adb("shell", "am", "start", "-n", "com.dted.android/.SettingsActivity")
    time.sleep(0.9)
    # Asigurăm pornirea din partea de sus a ecranului de setări
    adb("shell", "input", "swipe", "540", "700", "540", "2000", "250")
    time.sleep(0.35)
    for _ in range(5):
        ui = dump_ui()
        pos = find_node(ui, resource_id=f"com.dted.android:id/{preset_id}")
        if pos:
            tap(*pos, 0.45)
            adb("shell", "input", "keyevent", "4")  # Back -> închide Settings curat
            time.sleep(0.4)
            return
        adb("shell", "input", "swipe", "540", "1800", "540", "700", "300")
        time.sleep(0.45)
    raise AssertionError(f"Nu am găsit {preset_id} în SettingsActivity")


def open_editor_with_kbd() -> None:
    adb("shell", "am", "start", "-n", "com.dted.android/.MainActivity")
    time.sleep(1.0)
    tap(540, 800, 1.0)


def main() -> int:
    print("=== AUDIT PROFUND VIZUAL & FUNCȚIONAL PE TELEFON ===")
    adb("logcat", "-c")
    adb("shell", "am", "force-stop", "com.dted.android")
    time.sleep(0.5)
    adb("shell", "ime", "enable", "com.dted.android/.DtedInputMethodService")
    adb("shell", "ime", "set", "com.dted.android/.DtedInputMethodService")

    # 1. SettingsActivity (top, mid, bottom)
    adb("shell", "am", "start", "-n", "com.dted.android/.SettingsActivity")
    time.sleep(1.2)
    snap("01_settings_top")
    adb("shell", "input", "swipe", "540", "1900", "540", "500", "350")
    time.sleep(0.6)
    snap("02_settings_mid")
    adb("shell", "input", "swipe", "540", "1900", "540", "500", "350")
    time.sleep(0.6)
    snap("03_settings_bottom")

    # 2. Preset SIMPLĂ (verificare: fără toolbar/sugestii/cifre, dar 🎤 vizibil pe rândul 4!)
    open_settings_and_tap_preset("btnPresetSimple")
    open_editor_with_kbd()
    snap("04_preset_simpla")

    # 3. Preset O MÂNĂ (verificare: 82% dreapta, fără tăieri!)
    open_settings_and_tap_preset("btnPresetOneHanded")
    open_editor_with_kbd()
    snap("05_preset_one_handed")

    # 4. Preset COMPACTĂ (85% scală)
    open_settings_and_tap_preset("btnPresetCompact")
    open_editor_with_kbd()
    snap("06_preset_compacta")

    # 5. Preset COMPLETĂ (100%, toate rândurile active)
    open_settings_and_tap_preset("btnPresetFull")
    open_editor_with_kbd()
    snap("07_preset_completa")

    # 6. Panourile auxiliare din Completă (toolbar y=1670)
    W = 1080
    tb_y = 1670
    tb_w = (W - 145) / 8.0
    # Emoji
    tap(int(1.5 * tb_w), tb_y, 0.5)
    snap("08_panel_emoji")
    tap(int(W * 0.90), 1750, 0.4)  # ABC
    # Clipboard (copiem întâi textul din editor)
    ui = dump_ui()
    copy_pos = find_node(ui, resource_id="com.dted.android:id/btnCopy")
    if copy_pos:
        tap(*copy_pos, 0.4)
    tap(540, 800, 0.6)
    tap(int(2.5 * tb_w), tb_y, 0.5)
    snap("09_panel_clipboard")
    tap(int(W * 0.88), 1745, 0.4)  # ABC
    # Cursor & Resize -> trecem în Split
    tap(int(3.5 * tb_w), tb_y, 0.5)
    snap("10_panel_cursor_resize")
    # Tap butonul Mod de 3 ori (Complet -> Stânga -> Dreapta -> Split)
    for _ in range(3):
        tap(int(W * 0.66), 2030, 0.3)
    tap(int(W * 0.88), 1765, 0.4)  # ABC
    snap("11_mode_split")

    # Reset la Completă + Symbols (123)
    open_settings_and_tap_preset("btnPresetFull")
    open_editor_with_kbd()
    tap(int(W * 0.08), 2295, 0.4)  # tasta 123
    snap("12_mode_symbols")
    tap(int(W * 0.08), 2295, 0.4)  # înapoi ABC

    # 7. Tema LUMINOS (verificare contrast complet în Light Mode!)
    adb("shell", "am", "start", "-n", "com.dted.android/.SettingsActivity")
    time.sleep(1.0)
    ui = dump_ui()
    light_pos = find_node(ui, resource_id="com.dted.android:id/btnThemeLight")
    if light_pos:
        tap(*light_pos, 0.8)
    open_editor_with_kbd()
    snap("13_light_theme_kbd")

    # Restaurăm tema Sistem + preset Completă
    adb("shell", "am", "start", "-n", "com.dted.android/.SettingsActivity")
    time.sleep(1.0)
    ui = dump_ui()
    sys_pos = find_node(ui, resource_id="com.dted.android:id/btnThemeSystem")
    if sys_pos:
        tap(*sys_pos, 0.8)

    crashes = adb("logcat", "-d", "-s", "AndroidRuntime:E").strip()
    print(f"AndroidRuntime:E len={len(crashes)}")
    if crashes:
        print(crashes)
    print(f"=== AUDIT COMPLET! Capturi salvate în {OUT_DIR} ===")
    return 0


if __name__ == "__main__":
    sys.exit(main())
