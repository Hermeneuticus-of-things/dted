"""UI pentru modul secundar „Dictare în orice aplicație”:
HUD live semitransparent sus (click-through, fără furt de focus),
mod Toggle sau Hold, fallback „Copiat — apasă Ctrl+V” și system tray.
"""

from __future__ import annotations

import threading
from pathlib import Path

from PySide6.QtCore import QObject, Qt, QTimer, Signal
from PySide6.QtGui import QAction, QCursor, QGuiApplication, QIcon
from PySide6.QtWidgets import QApplication, QLabel, QMenu, QSystemTrayIcon, QVBoxLayout, QWidget

from .. import dictare_globala, inregistrare, jurnal
from .comun import CULORI

#: Lungimea maximă a previzualizării live afișate în HUD (păstrează coada recentă).
MAX_CARACTERE_HUD = 140


def formateaza_previzualizare_hud(text: str, maxim: int = MAX_CARACTERE_HUD) -> str:
    """Curăță spațiile și păstrează ultimele ``maxim`` caractere, fără să taie brusc."""
    curat = " ".join((text or "").split())
    if len(curat) <= maxim:
        return curat
    coada = curat[-(maxim - 1) :].lstrip()
    return "…" + coada


class IndicatorFlotant(QWidget):
    """HUD semitransparent sus-centru: click-through, NU fură focusul, arată textul live."""

    def __init__(self) -> None:
        super().__init__(
            None,
            Qt.WindowType.Tool
            | Qt.WindowType.FramelessWindowHint
            | Qt.WindowType.WindowStaysOnTopHint
            | Qt.WindowType.WindowDoesNotAcceptFocus
            | Qt.WindowType.WindowTransparentForInput,
        )
        self.setAttribute(Qt.WidgetAttribute.WA_ShowWithoutActivating, True)
        self.setAttribute(Qt.WidgetAttribute.WA_TransparentForMouseEvents, True)
        self.setWindowOpacity(0.86)
        self.setMaximumWidth(660)

        layout = QVBoxLayout(self)
        layout.setContentsMargins(18, 10, 18, 10)
        layout.setSpacing(4)

        self._eticheta = QLabel("● D&TED ascultă…")
        self._eticheta.setAlignment(Qt.AlignmentFlag.AlignCenter)
        layout.addWidget(self._eticheta)

        self._previzualizare = QLabel("")
        self._previzualizare.setWordWrap(True)
        self._previzualizare.setAlignment(Qt.AlignmentFlag.AlignCenter)
        self._previzualizare.hide()
        layout.addWidget(self._previzualizare)

        self.actualizeaza_stil("asculta")

    def actualizeaza_stil(
        self,
        stare: str,
        previzualizare: str = "",
        tasta: str = "F9",
        mod: str = "toggle",
    ) -> None:
        if stare == "asculta":
            bg = "#262422"
            border = CULORI.pericol
            fg = "#E9E4DA"
            indiciu = f"apasă {tasta} pentru a opri" if mod == "toggle" else f"eliberează {tasta}"
            text = f"● D&TED ascultă… ({indiciu})"
        elif stare == "copiat":
            bg = "#262422"
            border = CULORI.succes
            fg = "#E9E4DA"
            text = "Copiat în clipboard — apasă Ctrl+V"
        else:
            bg = "#262422"
            border = CULORI.principal
            fg = "#E9E4DA"
            text = "D&TED transcrie…"

        self._eticheta.setText(text)
        prev = formateaza_previzualizare_hud(previzualizare)
        if prev:
            self._previzualizare.setText(prev)
            self._previzualizare.show()
        else:
            self._previzualizare.setText("")
            self._previzualizare.hide()

        self.setStyleSheet(
            f"QWidget {{ background-color: {bg}; color: {fg}; "
            f"border: 2px solid {border}; border-radius: 12px; }}"
            f"QLabel {{ color: {fg}; border: none; background: transparent; }}"
        )
        self._eticheta.setStyleSheet(
            f"color: {fg}; font-weight: bold; font-size: 13px; border: none; background: transparent;"
        )
        self._previzualizare.setStyleSheet(
            "color: #D9A066; font-size: 14px; border: none; background: transparent;"
        )
        self.adjustSize()

    def _pozitioneaza_sus_centru(self) -> None:
        ecran = QGuiApplication.screenAt(QCursor.pos()) or QApplication.primaryScreen()
        if ecran is not None:
            geo = ecran.availableGeometry()
            x = geo.x() + (geo.width() - self.width()) // 2
            y = geo.y() + 18
            self.move(x, y)

    def arata_stare(
        self,
        stare: str,
        previzualizare: str = "",
        tasta: str = "F9",
        mod: str = "toggle",
    ) -> None:
        self.actualizeaza_stil(stare, previzualizare=previzualizare, tasta=tasta, mod=mod)
        self._pozitioneaza_sus_centru()
        self.show()


class ControlerDictareGlobala(QObject):
    """Coordonează tasta globală (Toggle sau Hold), HUD-ul live, transcrierea și tray-ul."""

    _stare_ui = Signal(str, str)  # (stare, text_previzualizare)

    def __init__(self, aplicatie) -> None:
        super().__init__(aplicatie)
        self.aplicatie = aplicatie
        self._activ = False
        self._tasta_anterioara = False
        self._inregistreaza = False
        self._sesiune_id = 0
        self._provizoriu_in_curs = False
        self._microfon: inregistrare.Microfon | None = None
        self._indicator = IndicatorFlotant()
        self._stare_ui.connect(self._aplica_stare_ui)

        self._timer_tasta = QTimer(self)
        self._timer_tasta.setInterval(25)
        self._timer_tasta.timeout.connect(self._verifica_tasta)

        self._timer_provizoriu = QTimer(self)
        self._timer_provizoriu.setInterval(900)
        self._timer_provizoriu.timeout.connect(self._actualizeaza_provizoriu)

        self._timer_ascunde_copiat = QTimer(self)
        self._timer_ascunde_copiat.setSingleShot(True)
        self._timer_ascunde_copiat.setInterval(2500)
        self._timer_ascunde_copiat.timeout.connect(self._indicator.hide)

        self._tray: QSystemTrayIcon | None = None
        self._actiune_globala: QAction | None = None
        self._pregateste_tray()
        self.aplica_config()

    def _pregateste_tray(self) -> None:
        if not QSystemTrayIcon.isSystemTrayAvailable():
            return
        ico_cale = Path(__file__).parent.parent / "iconita_dictare.ico"
        ico = QIcon(str(ico_cale)) if ico_cale.exists() else self.aplicatie.windowIcon()
        self._tray = QSystemTrayIcon(ico, self)
        self._tray.setToolTip("D&TED — Dictare și transcriere în limba română")
        meniu = QMenu()
        act_arata = meniu.addAction("Deschide D&TED")
        act_arata.triggered.connect(self._arata_fereastra)
        self._actiune_globala = meniu.addAction("Dictare în orice aplicație")
        self._actiune_globala.setCheckable(True)
        self._actiune_globala.triggered.connect(self._comuta_din_tray)
        meniu.addSeparator()
        act_iesi = meniu.addAction("Ieșire")
        act_iesi.triggered.connect(self.aplicatie.close)
        self._tray.setContextMenu(meniu)
        self._tray.activated.connect(
            lambda motiv: self._arata_fereastra()
            if motiv == QSystemTrayIcon.ActivationReason.DoubleClick
            else None
        )
        self._tray.show()

    def _arata_fereastra(self) -> None:
        self.aplicatie.showNormal()
        self.aplicatie.raise_()
        self.aplicatie.activateWindow()

    def _comuta_din_tray(self, bifat: bool) -> None:
        from .. import config as config_modul

        self.aplicatie.configurare.dictare_orice_aplicatie = bool(bifat)
        config_modul.salveaza(self.aplicatie.configurare)
        self.aplica_config()

    def _mod_curent(self) -> str:
        mod = (getattr(self.aplicatie.configurare, "mod_dictare_globala", "toggle") or "toggle").lower()
        return "hold" if mod == "hold" else "toggle"

    def _tasta_curenta(self) -> str:
        return (
            getattr(self.aplicatie.configurare, "tasta_dictare_globala", dictare_globala.TASTA_IMPLICITA)
            or dictare_globala.TASTA_IMPLICITA
        )

    def aplica_config(self) -> None:
        cfg = self.aplicatie.configurare
        activ = bool(getattr(cfg, "dictare_orice_aplicatie", False))
        tasta = self._tasta_curenta()
        mod_eticheta = "apasă" if self._mod_curent() == "toggle" else "ține apăsat"
        self._activ = activ
        if self._actiune_globala is not None:
            self._actiune_globala.setChecked(activ)
            self._actiune_globala.setText(f"Dictare în orice aplicație ({tasta}, {mod_eticheta})")
        if activ:
            if not self._timer_tasta.isActive():
                self._timer_tasta.start()
        else:
            self._timer_tasta.stop()
            self._opreste_captura_daca_activa()

    def _aplica_stare_ui(self, stare: str, previzualizare: str) -> None:
        self._timer_ascunde_copiat.stop()
        if stare == "ascunde":
            self._indicator.hide()
            return
        self._indicator.arata_stare(
            stare,
            previzualizare=previzualizare,
            tasta=self._tasta_curenta(),
            mod=self._mod_curent(),
        )
        if stare == "copiat":
            self._timer_ascunde_copiat.start()

    def _proceseaza_stare_tasta(self, jos: bool) -> None:
        """Logica pură de tranziție Toggle / Hold (testabilă direct fără hardware)."""
        mod = self._mod_curent()
        if mod == "toggle":
            if jos and not self._tasta_anterioara:
                if not self._inregistreaza:
                    self._porneste_captura()
                else:
                    self._opreste_si_transcrie()
            self._tasta_anterioara = jos
        else:
            if jos and not self._tasta_anterioara:
                self._porneste_captura()
            elif not jos and self._tasta_anterioara and self._inregistreaza:
                self._opreste_si_transcrie()
            self._tasta_anterioara = jos

    def _verifica_tasta(self) -> None:
        if not self._activ:
            return
        jos = dictare_globala.tasta_este_apasata(self._tasta_curenta())
        self._proceseaza_stare_tasta(jos)

    def _porneste_captura(self) -> None:
        try:
            mic_pref = getattr(self.aplicatie.configurare, "microfon_preferat", "") or None
            mic = inregistrare.Microfon(dispozitiv=mic_pref)
            mic.porneste()
            self._microfon = mic
            self._inregistreaza = True
            self._sesiune_id += 1
            self._timer_provizoriu.start()
            self._stare_ui.emit("asculta", "")
        except Exception as exc:
            jurnal.atentionare(f"Dictare globală: microfon indisponibil ({exc}).")
            self._inregistreaza = False

    def _actualizeaza_provizoriu(self) -> None:
        """Transcrie fereastra curentă rapid în fundal pentru previzualizarea live din HUD."""
        if not self._inregistreaza or self._provizoriu_in_curs or self._microfon is None:
            return
        motor_local = getattr(self.aplicatie, "_motor", None)
        if motor_local is None or not getattr(motor_local, "incarcat", False):
            return
        try:
            audio = self._microfon.fereastra_curenta()
        except Exception:
            return
        if len(audio) < 12_800:  # < 0,8 s
            return
        sesiune = self._sesiune_id
        self._provizoriu_in_curs = True
        cfg = self.aplicatie.configurare
        limba = getattr(cfg, "limba", "ro") or "ro"
        termeni = getattr(cfg, "termeni", "") or ""

        def _prev() -> None:
            try:
                rez = motor_local.transcrie(
                    audio,
                    limba=limba,
                    termeni=termeni,
                    rapid=True,
                    provizoriu=True,
                    filtreaza_liniste=True,
                )
                text_prev = dictare_globala.curata_text_global(rez.text, termeni=termeni)
                if self._inregistreaza and sesiune == self._sesiune_id and text_prev:
                    self._stare_ui.emit("asculta", text_prev)
            except Exception:
                pass
            finally:
                self._provizoriu_in_curs = False

        threading.Thread(target=_prev, daemon=True).start()

    def _opreste_si_transcrie(self) -> None:
        self._timer_provizoriu.stop()
        self._inregistreaza = False
        self._sesiune_id += 1
        sesiune_curenta = self._sesiune_id
        mic = self._microfon
        self._microfon = None
        if mic is None:
            self._stare_ui.emit("ascunde", "")
            return
        try:
            inreg = mic.opreste()
        except Exception:
            self._stare_ui.emit("ascunde", "")
            return
        if inreg.secunde < 0.25:
            self._stare_ui.emit("ascunde", "")
            return
        self._stare_ui.emit("transcrie", "")
        audio = inreg.pcm
        cfg = self.aplicatie.configurare
        limba = getattr(cfg, "limba", "ro") or "ro"
        termeni = getattr(cfg, "termeni", "") or ""
        motor_local = getattr(self.aplicatie, "_motor", None)

        def _lucru() -> None:
            stare_finala = "ascunde"
            text_afisat = ""
            try:
                if motor_local is not None:
                    text_final, rez = dictare_globala.transcrie_si_injecteaza_cu_stare(
                        audio, motor_local, limba=limba, termeni=termeni
                    )
                    if text_final and not rez.lipit and rez.copiat_clipboard:
                        stare_finala = "copiat"
                        text_afisat = text_final
            except Exception as exc:
                jurnal.atentionare(f"Dictare globală: eroare transcriere ({exc}).")
            finally:
                if sesiune_curenta == self._sesiune_id:
                    self._stare_ui.emit(stare_finala, text_afisat)

        threading.Thread(target=_lucru, daemon=True).start()

    def _opreste_captura_daca_activa(self) -> None:
        self._timer_provizoriu.stop()
        self._timer_ascunde_copiat.stop()
        self._tasta_anterioara = False
        self._inregistreaza = False
        self._sesiune_id += 1
        if self._microfon is not None:
            try:
                self._microfon.opreste()
            except Exception:
                pass
            self._microfon = None
        self._indicator.hide()

    def opreste(self) -> None:
        self._timer_tasta.stop()
        self._opreste_captura_daca_activa()
        if self._tray is not None:
            try:
                self._tray.hide()
            except Exception:
                pass
