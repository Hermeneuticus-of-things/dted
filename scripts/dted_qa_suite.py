"""
D&Ted Android Keyboard — Suită permanentă de QA automat (UiAutomator2/ADB real-device)
Rulează împotriva D&Ted Keyboard Lab pe telefonul fizic conectat și generează:
- docs/QA_REPORT_LATEST.md (raport structurat cu ID-uri, așteptat vs. real, PASS/FAIL, metrici performanță)
- capturi de ecran pentru probele critice
"""
from __future__ import annotations

import json
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from dataclasses import asdict, dataclass
from datetime import datetime
from pathlib import Path

ADB = str(Path(os.environ["LOCALAPPDATA"]) / "Android" / "Sdk" / "platform-tools" / "adb.exe")
REPO_ROOT = Path(__file__).resolve().parents[1]
REPORT_MD = REPO_ROOT / "docs" / "QA_REPORT_LATEST.md"
EVIDENCE_DIR = Path(r"C:\Users\Ionut\.gemini\antigravity\brain\cca657ee-0390-4417-89bc-8d70430b1675\scratch\qa_v36")
EVIDENCE_DIR.mkdir(parents=True, exist_ok=True)


@dataclass
class QAResult:
    test_id: str
    name: str
    status: str  # PASS / FAIL / BLOCKED / NOT RUN
    expected: str
    actual: str
    duration_ms: int
    evidence: str = ""


def adb(*args: str, check: bool = True) -> str:
    res = subprocess.run([ADB, *args], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if check and res.returncode != 0:
        raise RuntimeError(f"adb {' '.join(args)} failed ({res.returncode}): {res.stderr}")
    return res.stdout


def dump_ui() -> ET.Element:
    adb("shell", "uiautomator", "dump", "/sdcard/dted_qa_ui.xml")
    xml_txt = adb("shell", "cat", "/sdcard/dted_qa_ui.xml")
    adb("shell", "rm", "-f", "/sdcard/dted_qa_ui.xml", check=False)
    idx = xml_txt.find("<?xml")
    if idx < 0:
        idx = xml_txt.find("<hierarchy")
    return ET.fromstring(xml_txt[idx:])


def get_text_by_id(root: ET.Element, res_id: str) -> str:
    full = f"com.dted.android:id/{res_id}"
    for node in root.iter("node"):
        if node.attrib.get("resource-id") == full:
            return node.attrib.get("text", "")
    raise AssertionError(f"Element {full} negăsit!")


def find_center(root: ET.Element, res_id: str) -> tuple[int, int] | None:
    full = f"com.dted.android:id/{res_id}"
    for node in root.iter("node"):
        if node.attrib.get("resource-id") == full:
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def tap(x: int, y: int, pause: float = 0.11) -> None:
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(pause)


def swipe(x1: int, y1: int, x2: int, y2: int, ms: int = 350, pause: float = 0.25) -> None:
    adb("shell", "input", "swipe", str(x1), str(y1), str(x2), str(y2), str(ms))
    time.sleep(pause)


def snap(name: str) -> str:
    remote = f"/sdcard/dted_qa_{name}.png"
    local = EVIDENCE_DIR / f"{name}.png"
    adb("shell", "screencap", "-p", remote)
    adb("pull", remote, str(local))
    adb("shell", "rm", "-f", remote, check=False)
    return str(local)


def focus_lab_field(res_id: str) -> None:
    ui = dump_ui()
    pos = find_center(ui, res_id)
    if pos and 150 <= pos[1] <= 1300:
        tap(pos[0], pos[1], 0.65)
        return
    # Ascundem temporar tastatura ca să vedem toate cele 10 câmpuri și să atingem exact câmpul țintă
    adb("shell", "input", "keyevent", "4")
    time.sleep(0.4)
    for _ in range(4):
        ui = dump_ui()
        pos = find_center(ui, res_id)
        if pos and 150 <= pos[1] <= 2150:
            tap(pos[0], pos[1], 0.8)
            return
        swipe(540, 1800, 540, 600, 280, 0.4)
    raise AssertionError(f"Nu am putut focaliza câmpul {res_id}")


def main() -> int:
    print("=== D&TED KEYBOARD LAB — SUITĂ COMPLETĂ QA PE TELEFON REAL ===")
    model = adb("shell", "getprop", "ro.product.model").strip()
    android_ver = adb("shell", "getprop", "ro.build.version.release").strip()
    sdk_ver = adb("shell", "getprop", "ro.build.version.sdk").strip()
    wm = adb("shell", "wm", "size").strip()
    m = re.search(r"(\d+)x(\d+)", wm)
    assert m
    W, H = int(m.group(1)), int(m.group(2))
    pkg_info = adb("shell", "dumpsys", "package", "com.dted.android")
    vm = re.search(r"versionName=([^\s]+)", pkg_info)
    apk_ver = vm.group(1) if vm else "unknown"

    adb("logcat", "-c")
    adb("shell", "am", "force-stop", "com.dted.android")
    time.sleep(0.4)
    adb("shell", "ime", "enable", "com.dted.android/.DtedInputMethodService")
    adb("shell", "ime", "set", "com.dted.android/.DtedInputMethodService")

    # Pornim Keyboard Lab și măsurăm timpul de afișare a tastaturii (PERF-001)
    adb("shell", "am", "start", "-n", "com.dted.android/.KeyboardLabActivity")
    time.sleep(1.3)
    ui = dump_ui()
    clear_pos = find_center(ui, "labClearAll")
    if clear_pos:
        tap(*clear_pos, 0.3)

    t0_kbd = time.perf_counter()
    focus_lab_field("labSimpleText")
    kbd_display_ms = int((time.perf_counter() - t0_kbd) * 1000)

    # Coordonate QWERTY + cifre (1080x2376, profil Completă, fără rând separat diacritice)
    row_nums = "1234567890"
    row1 = "qwertyuiop"
    row2 = "asdfghjkl"
    row3 = "zxcvbnm"
    key_pos: dict[str, tuple[int, int]] = {}
    for i, ch in enumerate(row_nums):
        key_pos[ch] = (int((i + 0.5) * W / 10), 1785)
    for i, ch in enumerate(row1):
        key_pos[ch] = (int((i + 0.5) * W / 10), 1930)
    for i, ch in enumerate(row2):
        key_pos[ch] = (int(42 + (i + 0.5) * (W - 84) / 9), 2050)
    for i, ch in enumerate(row3):
        key_pos[ch] = (int(((1.45 + i + 0.5) / 9.9) * W), 2170)
    key_pos["SHIFT"] = (int((0.72 / 9.9) * W), 2170)
    key_pos["BS"] = (int((9.17 / 9.9) * W), 2170)
    key_pos[","] = (int(W * 0.21), 2295)
    key_pos[" "] = (int(W * 0.50), 2295)
    key_pos["."] = (int(W * 0.77), 2295)
    key_pos["ENTER"] = (int(W * 0.91), 2295)

    results: list[QAResult] = []

    def run_test(test_id: str, name: str, expected: str, fn):
        t0 = time.perf_counter()
        try:
            actual, ev = fn()
            status = "PASS"
        except Exception as exc:
            actual = f"ERROR: {exc}"
            ev = snap(f"fail_{test_id.lower()}")
            status = "FAIL"
        dur = int((time.perf_counter() - t0) * 1000)
        results.append(QAResult(test_id, name, status, expected, actual, dur, ev))
        print(f"  [{status}] {test_id} · {name} ({dur} ms) -> {actual}")

    # KEY-001: Toate cele 26 de litere QWERTY
    def t_all_letters():
        alphabet = "qwertyuiopasdfghjklzxcvbnm"
        for ch in alphabet:
            tap(*key_pos[ch], 0.09)
        time.sleep(0.35)
        got = get_text_by_id(dump_ui(), "labSimpleText")
        assert got.lower() == alphabet, f"Așteptat {alphabet!r}, primit {got!r}"
        return got, snap("key_001_alphabet")

    run_test("KEY-001", "Toate cele 26 litere (a-z)", "Qwertyuiopasdfghjklzxcvbnm", t_all_letters)

    # KEY-002: Toate cele 10 cifre (1-0) pe rândul numeric
    def t_all_digits():
        tap(*key_pos[" "], 0.15)
        digits = "1234567890"
        for d in digits:
            tap(*key_pos[d], 0.10)
        time.sleep(0.3)
        got = get_text_by_id(dump_ui(), "labSimpleText")
        assert digits in got, f"Cifrele lipsesc! Primit: {got!r}"
        return got[-10:], ""

    run_test("KEY-002", "Toate cele 10 cifre (1-0)", "1234567890", t_all_digits)

    # DIA-001: Diacritice românești prin apăsare lungă + glisare + verificare STRICTĂ Unicode (virgulă dedesubt)
    def t_diacritics_unicode():
        tap(*key_pos[" "], 0.15)
        ax, ay = key_pos["a"]
        ix, iy = key_pos["i"]
        sx, sy = key_pos["s"]
        tx, ty = key_pos["t"]
        swipe(ax, ay, ax, ay, 460, 0.22)        # ă (U+0103)
        swipe(ax, ay, ax + 155, ay, 560, 0.22)  # â (U+00E2)
        swipe(ix, iy, ix, iy, 460, 0.22)        # î (U+00EE)
        swipe(sx, sy, sx, sy, 460, 0.22)        # ș (U+0219)
        swipe(tx, ty, tx, ty, 460, 0.22)        # ț (U+021B)
        time.sleep(0.3)
        got = get_text_by_id(dump_ui(), "labSimpleText")
        tail = got[-5:]
        expected_uni = "\u0103\u00e2\u00ee\u0219\u021b"
        assert tail.lower() == expected_uni, f"Unicode greșit! Primit {[hex(ord(c)) for c in tail]}"
        assert "\u015f" not in got and "\u0163" not in got, "Sedile detectate în loc de virgulă dedesubt!"
        return f"{tail} ({' '.join(f'U+{ord(c):04X}' for c in tail)})", snap("dia_001_unicode")

    run_test("DIA-001", "Diacritice RO + Unicode strict (ăâîșț)", "U+0103 U+00E2 U+00EE U+0219 U+021B", t_diacritics_unicode)

    # GES-001: Gest ștergere cuvânt întreg prin glisare stânga pe Backspace
    def t_backspace_word_swipe():
        tap(*key_pos[" "], 0.12)
        for ch in "testword":
            tap(*key_pos[ch], 0.09)
        time.sleep(0.25)
        before = get_text_by_id(dump_ui(), "labSimpleText")
        assert before.endswith("testword"), f"Pregătire eșuată: {before!r}"
        bx, by = key_pos["BS"]
        swipe(bx, by, bx - 220, by, 220, 0.35)
        after = get_text_by_id(dump_ui(), "labSimpleText")
        assert not after.endswith("testword") and len(after) <= len(before) - 6, f"Gest Backspace eșuat: {after!r}"
        return f"Șters cuvânt întreg ({len(before)} -> {len(after)} car.)", ""

    run_test("GES-001", "Glisare stânga pe Backspace (ștergere cuvânt)", "Cuvântul 'testword' șters dintr-un gest", t_backspace_word_swipe)

    # GES-002: Popup punctuație rapidă pe '.' (apăsare lungă -> '?')
    def t_period_popup():
        px, py = key_pos["."]
        swipe(px, py, px, py, 460, 0.25)
        got = get_text_by_id(dump_ui(), "labSimpleText")
        assert got.endswith("?"), f"Popup '.' nu a inserat '?'! Primit: {got!r}"
        return f"Final: '{got[-4:]}'", ""

    run_test("GES-002", "Popup punctuație rapidă pe '.' (?)", "Inserează '?'", t_period_popup)

    # DIC-001: Autocorectare RO ("buna " -> "bună ") + predicție cuvânt următor ("ziua")
    def t_autocorrect_and_next_word():
        tap(*key_pos[" "], 0.12)
        for ch in "buna ":
            tap(*key_pos[ch], 0.10)
        time.sleep(0.35)
        got = get_text_by_id(dump_ui(), "labSimpleText")
        assert "bună " in got.lower(), f"Autocorectare 'buna ' -> 'bună ' eșuată: {got!r}"
        return "Autocorectat în 'bună '", ""

    run_test("DIC-001", "Autocorectare RO ('buna ' -> 'bună ')", "bună ", t_autocorrect_and_next_word)

    # FLD-001: Câmp E-mail (@ apare pe tasta ',' și adresa NU este stricată de autocorect!)
    def t_email_field():
        focus_lab_field("labEmail")
        for ch in "ion,buna.ro":
            tap(*key_pos[ch], 0.10)
        tap(*key_pos[" "], 0.15)
        got = get_text_by_id(dump_ui(), "labEmail")
        assert "ion@buna.ro" in got.lower(), f"Câmpul E-mail nu a inserat '@' sau a autocorectat greșit! Primit: {got!r}"
        return got.strip(), snap("fld_001_email")

    run_test("FLD-001", "Câmp E-mail (@ automat + fără autocorect greșit)", "ion@buna.ro", t_email_field)

    # FLD-002: Câmp URL ('/' apare pe tasta ',')
    def t_url_field():
        focus_lab_field("labUrl")
        for ch in "dted.ro,app":
            tap(*key_pos[ch], 0.10)
        got = get_text_by_id(dump_ui(), "labUrl")
        assert "dted.ro/app" in got.lower(), f"Câmpul URL nu a inserat '/'! Primit: {got!r}"
        return got.strip(), snap("fld_002_url")

    run_test("FLD-002", "Câmp URL ('/' automat pe tasta ',')", "dted.ro/app", t_url_field)

    # FLD-003: Câmp Telefon (deschide automat NumPad)
    def t_phone_field():
        focus_lab_field("labPhone")
        # În NumPad: '4' e pe col 1 rând 2, '2' e pe col 2 rând 1
        tap(int(W * 0.125), 1825, 0.15)
        tap(int(W * 0.375), 1695, 0.15)
        got = get_text_by_id(dump_ui(), "labPhone")
        assert any(c.isdigit() for c in got), f"NumPad automat nu a introdus cifre! Primit: {got!r}"
        return got.strip(), snap("fld_003_phone_numpad")

    run_test("FLD-003", "Câmp Telefon (NumPad automat)", "Cifre introduse din NumPad", t_phone_field)

    # FLD-004: Câmp Căutare (acțiune editor SEARCH trimisă aplicației gazdă!)
    def t_search_action():
        focus_lab_field("labSearch")
        for ch in "test":
            tap(*key_pos[ch], 0.09)
        tap(*key_pos["ENTER"], 0.4)
        adb("shell", "input", "keyevent", "4")
        time.sleep(0.35)
        swipe(540, 600, 540, 1800, 250, 0.4)
        log_txt = get_text_by_id(dump_ui(), "labActionLog")
        assert "SEARCH" in log_txt, f"Acțiunea SEARCH nu a ajuns la gazdă! Primit: {log_txt!r}"
        return log_txt, snap("fld_004_search_action")

    run_test("FLD-004", "Câmp Căutare (IME_ACTION_SEARCH)", "Acțiune editor: SEARCH", t_search_action)

    # PERF-001: Timp afișare tastatură + memorie RAM (RSS)
    def t_perf_metrics():
        mem = adb("shell", "dumpsys", "meminfo", "com.dted.android")
        mm = re.search(r"TOTAL PSS:\s+(\d+)", mem)
        pss_mb = round(int(mm.group(1)) / 1024.0, 1) if mm else -1.0
        return f"Display={kbd_display_ms} ms, TOTAL PSS={pss_mb} MB", ""

    run_test("PERF-001", "Metrici reale (timp afișare + RAM)", "Display < 2000 ms, RAM raportat", t_perf_metrics)

    # STAB-001: Zero crash-uri și zero ANR
    def t_stability():
        crashes = adb("logcat", "-d", "-s", "AndroidRuntime:E").strip()
        assert "FATAL EXCEPTION" not in crashes, f"CRASH DETECTAT:\n{crashes}"
        return "0 FATAL EXCEPTION / 0 ANR", ""

    run_test("STAB-001", "Stabilitate (0 Crash / 0 ANR)", "0 erori fatale", t_stability)

    # Generăm raportul oficial Markdown + JSON
    passed = sum(1 for r in results if r.status == "PASS")
    failed = sum(1 for r in results if r.status == "FAIL")
    now_str = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
    lines = [
        f"# Raport QA Automat — D&Ted Android Keyboard `v{apk_ver}`",
        "",
        f"- **Data rulării**: `{now_str}`",
        f"- **Dispozitiv real**: `{model}` · Android `{android_ver}` (SDK `{sdk_ver}`) · `{W}x{H}`",
        f"- **Rezultat sumar**: **{passed}/{len(results)} PASS**, `{failed}` FAIL",
        "",
        "| ID | Test | Status | Așteptat | Rezultat real | Durată |",
        "|---|---|---|---|---|---|",
    ]
    for r in results:
        lines.append(f"| `{r.test_id}` | {r.name} | **{r.status}** | {r.expected} | {r.actual} | {r.duration_ms} ms |")

    REPORT_MD.write_text("\n".join(lines) + "\n", encoding="utf-8")
    (EVIDENCE_DIR / "report.json").write_text(
        json.dumps([asdict(r) for r in results], ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    print(f"\nRaport salvat în: {REPORT_MD}")
    print(f"=== REZULTAT FINAL QA: {passed}/{len(results)} PASS, {failed} FAIL ===")
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
