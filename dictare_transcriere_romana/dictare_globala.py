"""Mod secundar „Dictare în orice aplicație” (hold-to-talk global pe Windows).

Ții apăsat o tastă globală configurabilă (ex. F9, Pause, RightAlt), vorbești
în română, dai drumul, iar textul curățat cu diacritice românești este scris
direct în aplicația activă (Word, browser, email, Notepad, VS Code).

Principii de siguranță:
- folosește Win32 ``GetAsyncKeyState`` (fără hook-uri globale care blochează
  tastatura și fără drepturi de administrator);
- lista de taste permise conține doar taste speciale (niciodată litere);
- verifică dacă fereastra activă este un câmp de parolă (``ES_PASSWORD``) și
  refuză injectarea în câmpuri de parolă;
- injectează prin clipboard temporar + ``Ctrl+V`` (``SendInput``), apoi
  restaurează automat clipboard-ul anterior al utilizatorului.
"""

from __future__ import annotations

import sys
import time
from dataclasses import dataclass
from typing import Callable

from . import inlocuiri, jurnal, text_ro, vocabular


@dataclass
class RezultatInjectare:
    """Rezultatul încercării de a scrie textul dictat în fereastra activă."""

    lipit: bool
    copiat_clipboard: bool = False
    motiv: str = ""

#: Taste globale sigure (nume afișat → cod virtual Win32 VK_*).
TASTE_GLOBALE: dict[str, int] = {
    "F9": 0x78,
    "F8": 0x77,
    "F10": 0x79,
    "F12": 0x7B,
    "Pause": 0x13,
    "ScrollLock": 0x91,
    "RightAlt": 0xA5,
    "RightCtrl": 0xA3,
}

TASTA_IMPLICITA = "F9"


def cod_virtual_tasta(nume: str) -> int:
    """Întoarce codul Win32 VK_* pentru o tastă sigură (fallback: F9)."""
    curat = (nume or TASTA_IMPLICITA).strip()
    return TASTE_GLOBALE.get(curat, TASTE_GLOBALE[TASTA_IMPLICITA])


def tasta_este_apasata(nume: str) -> bool:
    """Adevărat dacă tasta globală este apăsată acum (Windows)."""
    if sys.platform != "win32":
        return False
    try:
        import ctypes

        vk = cod_virtual_tasta(nume)
        return bool(ctypes.windll.user32.GetAsyncKeyState(vk) & 0x8000)
    except Exception:
        return False


def este_camp_parola_activ() -> bool:
    """Verifică dacă controlul cu focus curent pe Windows are stilul ``ES_PASSWORD``."""
    if sys.platform != "win32":
        return False
    try:
        import ctypes
        from ctypes import wintypes

        user32 = ctypes.windll.user32
        hwnd_fg = user32.GetForegroundWindow()
        if not hwnd_fg:
            return False
        tid = user32.GetWindowThreadProcessId(hwnd_fg, None)

        class GUITHREADINFO(ctypes.Structure):
            _fields_ = [
                ("cbSize", wintypes.DWORD),
                ("flags", wintypes.DWORD),
                ("hwndActive", wintypes.HWND),
                ("hwndFocus", wintypes.HWND),
                ("hwndCapture", wintypes.HWND),
                ("hwndMenuOwner", wintypes.HWND),
                ("hwndMoveSize", wintypes.HWND),
                ("hwndCaret", wintypes.HWND),
                ("rcCaret", wintypes.RECT),
            ]

        info = GUITHREADINFO()
        info.cbSize = ctypes.sizeof(GUITHREADINFO)
        if not user32.GetGUIThreadInfo(tid, ctypes.byref(info)):
            return False
        hwnd_focus = info.hwndFocus or hwnd_fg
        # ES_PASSWORD (0x0020) are sens doar pe controale Win32 Edit/RichEdit;
        # alte clase (ex. Chrome_WidgetWin_1) folosesc bitul 0x0020 cu altă semnificație.
        buf = ctypes.create_unicode_buffer(64)
        user32.GetClassNameW(hwnd_focus, buf, 64)
        clasa = buf.value.lower()
        if not (clasa == "edit" or clasa.startswith("richedit")):
            return False
        GWL_STYLE = -16
        ES_PASSWORD = 0x0020
        style = user32.GetWindowLongW(hwnd_focus, GWL_STYLE)
        return bool(style & ES_PASSWORD)
    except Exception:
        return False


def _citeste_clipboard_win() -> str | None:
    """Citește textul Unicode curent din clipboard-ul Windows (sau None)."""
    import ctypes

    user32 = ctypes.windll.user32
    kernel32 = ctypes.windll.kernel32
    user32.OpenClipboard.argtypes = [ctypes.c_void_p]
    user32.OpenClipboard.restype = ctypes.c_int
    user32.GetClipboardData.argtypes = [ctypes.c_uint]
    user32.GetClipboardData.restype = ctypes.c_void_p
    kernel32.GlobalLock.argtypes = [ctypes.c_void_p]
    kernel32.GlobalLock.restype = ctypes.c_void_p
    kernel32.GlobalUnlock.argtypes = [ctypes.c_void_p]
    kernel32.GlobalUnlock.restype = ctypes.c_int

    CF_UNICODETEXT = 13
    if not user32.OpenClipboard(None):
        return None
    try:
        if not user32.IsClipboardFormatAvailable(CF_UNICODETEXT):
            return None
        handle = user32.GetClipboardData(CF_UNICODETEXT)
        if not handle:
            return None
        ptr = kernel32.GlobalLock(handle)
        if not ptr:
            return None
        try:
            return ctypes.wstring_at(ptr)
        finally:
            kernel32.GlobalUnlock(handle)
    finally:
        user32.CloseClipboard()


def _scrie_clipboard_win(text: str) -> bool:
    """Scrie un șir Unicode în clipboard-ul Windows (sigur pe x64)."""
    import ctypes

    user32 = ctypes.windll.user32
    kernel32 = ctypes.windll.kernel32
    user32.OpenClipboard.argtypes = [ctypes.c_void_p]
    user32.OpenClipboard.restype = ctypes.c_int
    user32.SetClipboardData.argtypes = [ctypes.c_uint, ctypes.c_void_p]
    user32.SetClipboardData.restype = ctypes.c_void_p
    kernel32.GlobalAlloc.argtypes = [ctypes.c_uint, ctypes.c_size_t]
    kernel32.GlobalAlloc.restype = ctypes.c_void_p
    kernel32.GlobalLock.argtypes = [ctypes.c_void_p]
    kernel32.GlobalLock.restype = ctypes.c_void_p
    kernel32.GlobalUnlock.argtypes = [ctypes.c_void_p]
    kernel32.GlobalUnlock.restype = ctypes.c_int
    kernel32.GlobalFree.argtypes = [ctypes.c_void_p]
    kernel32.GlobalFree.restype = ctypes.c_void_p

    CF_UNICODETEXT = 13
    GMEM_MOVEABLE = 0x0002
    data = (text + "\x00").encode("utf-16-le")
    if not user32.OpenClipboard(None):
        return False
    try:
        user32.EmptyClipboard()
        hglobal = kernel32.GlobalAlloc(GMEM_MOVEABLE, len(data))
        if not hglobal:
            return False
        ptr = kernel32.GlobalLock(hglobal)
        if not ptr:
            kernel32.GlobalFree(hglobal)
            return False
        ctypes.memmove(ptr, data, len(data))
        kernel32.GlobalUnlock(hglobal)
        if not user32.SetClipboardData(CF_UNICODETEXT, hglobal):
            kernel32.GlobalFree(hglobal)
            return False
        return True
    finally:
        user32.CloseClipboard()


def _trimite_ctrl_v() -> bool:
    """Trimite combinația ``Ctrl+V`` către fereastra activă prin Win32 ``SendInput`` (x64-safe)."""
    import ctypes
    from ctypes import wintypes

    INPUT_KEYBOARD = 1
    KEYEVENTF_KEYUP = 0x0002
    VK_CONTROL = 0x11
    VK_V = 0x56
    ULONG_PTR = ctypes.c_uint64 if ctypes.sizeof(ctypes.c_void_p) == 8 else ctypes.c_uint32

    class MOUSEINPUT(ctypes.Structure):
        _fields_ = [
            ("dx", wintypes.LONG),
            ("dy", wintypes.LONG),
            ("mouseData", wintypes.DWORD),
            ("dwFlags", wintypes.DWORD),
            ("time", wintypes.DWORD),
            ("dwExtraInfo", ULONG_PTR),
        ]

    class KEYBDINPUT(ctypes.Structure):
        _fields_ = [
            ("wVk", wintypes.WORD),
            ("wScan", wintypes.WORD),
            ("dwFlags", wintypes.DWORD),
            ("time", wintypes.DWORD),
            ("dwExtraInfo", ULONG_PTR),
        ]

    class HARDWAREINPUT(ctypes.Structure):
        _fields_ = [
            ("uMsg", wintypes.DWORD),
            ("wParamL", wintypes.WORD),
            ("wParamH", wintypes.WORD),
        ]

    class _INPUT_UNION(ctypes.Union):
        _fields_ = [("mi", MOUSEINPUT), ("ki", KEYBDINPUT), ("hi", HARDWAREINPUT)]

    class INPUT(ctypes.Structure):
        _fields_ = [("type", wintypes.DWORD), ("union", _INPUT_UNION)]

    def _ev(vk: int, flags: int = 0) -> INPUT:
        return INPUT(type=INPUT_KEYBOARD, union=_INPUT_UNION(ki=KEYBDINPUT(vk, 0, flags, 0, 0)))

    user32 = ctypes.windll.user32
    user32.SendInput.argtypes = [wintypes.UINT, ctypes.POINTER(INPUT), ctypes.c_int]
    user32.SendInput.restype = wintypes.UINT

    secventa = (INPUT * 4)(
        _ev(VK_CONTROL, 0),
        _ev(VK_V, 0),
        _ev(VK_V, KEYEVENTF_KEYUP),
        _ev(VK_CONTROL, KEYEVENTF_KEYUP),
    )
    trimise = user32.SendInput(4, secventa, ctypes.sizeof(INPUT))
    return trimise == 4


def injecteaza_text_cu_stare(text: str, pauza_restaurare: float = 0.14) -> RezultatInjectare:
    """Scrie ``text`` în fereastra activă prin clipboard temporar + ``Ctrl+V``.

    - Dacă fereastra activă este câmp de parolă → refuză (nu atinge clipboard-ul).
    - Dacă ``SendInput`` reușește → restaurează clipboard-ul anterior și întoarce ``lipit=True``.
    - Dacă ``SendInput`` este blocat (ex. fereastră rulată ca Administrator / UIPI) →
      **păstrează textul dictat în clipboard** (fallback sigur) și întoarce
      ``lipit=False, copiat_clipboard=True``, ca HUD-ul să anunțe „Copiat — apasă Ctrl+V”.
    """
    text = (text or "").strip()
    if not text or sys.platform != "win32":
        return RezultatInjectare(lipit=False, copiat_clipboard=False, motiv="gol_sau_nesuportat")
    if este_camp_parola_activ():
        jurnal.info("Dictare globală: câmp de parolă detectat — injectare oprită.")
        return RezultatInjectare(lipit=False, copiat_clipboard=False, motiv="parola")
    vechi = None
    try:
        vechi = _citeste_clipboard_win()
    except Exception:
        vechi = None
    if not _scrie_clipboard_win(text):
        return RezultatInjectare(lipit=False, copiat_clipboard=False, motiv="clipboard_blocat")
    time.sleep(0.03)
    ok = _trimite_ctrl_v()
    if not ok:
        # Fallback sigur: păstrăm textul în clipboard ca utilizatorul să apese Ctrl+V
        jurnal.info("Dictare globală: SendInput blocat (posibil fereastră Admin); text păstrat în clipboard.")
        return RezultatInjectare(lipit=False, copiat_clipboard=True, motiv="copiat_ctrl_v")
    if pauza_restaurare > 0:
        time.sleep(pauza_restaurare)
    if vechi is not None:
        try:
            _scrie_clipboard_win(vechi)
        except Exception:
            pass
    return RezultatInjectare(lipit=True, copiat_clipboard=False, motiv="ok")


def injecteaza_text_activ(text: str, pauza_restaurare: float = 0.14) -> bool:
    """Wrapper compatibil: întoarce ``True`` dacă textul a fost lipit automat."""
    return injecteaza_text_cu_stare(text, pauza_restaurare=pauza_restaurare).lipit


def curata_text_global(fragment: str, termeni: str = "") -> str:
    """Aplică întregul lanț românesc D&Ted pe un fragment dictat global."""
    fragment = (fragment or "").strip()
    if not fragment:
        return ""
    if text_ro.este_comanda_anulare(fragment):
        return ""
    pas1 = inlocuiri.aplica(fragment)
    pas2 = vocabular.aplica_termeni(pas1, termeni)
    pas3 = text_ro.proceseaza_comenzi_vocale(pas2)
    pas4 = text_ro.curata_repetari(pas3)
    return text_ro.marcaje_paragraf(pas4).strip()


def transcrie_si_injecteaza_cu_stare(
    audio,
    motor_whisper,
    limba: str = "ro",
    termeni: str = "",
    injecteaza: Callable[[str], RezultatInjectare] = injecteaza_text_cu_stare,
) -> tuple[str, RezultatInjectare]:
    """Transcrie ``audio`` cu motorul local D&Ted, curăță textul și îl injectează."""
    rezultat = motor_whisper.transcrie(
        audio,
        limba=limba or "ro",
        termeni=termeni or "",
        rapid=True,
        provizoriu=False,
        filtreaza_liniste=True,
    )
    text_final = curata_text_global(rezultat.text, termeni=termeni)
    if not text_final:
        return "", RezultatInjectare(lipit=False, copiat_clipboard=False, motiv="gol")
    stare = injecteaza(text_final)
    return text_final, stare


def transcrie_si_injecteaza(
    audio,
    motor_whisper,
    limba: str = "ro",
    termeni: str = "",
    injecteaza: Callable[[str], bool] = injecteaza_text_activ,
) -> str:
    """Wrapper compatibil care întoarce textul final injectat (sau ``""``)."""
    text_final, _ = transcrie_si_injecteaza_cu_stare(
        audio,
        motor_whisper,
        limba=limba,
        termeni=termeni,
        injecteaza=lambda t: RezultatInjectare(lipit=bool(injecteaza(t)), motiv="ok"),
    )
    return text_final
