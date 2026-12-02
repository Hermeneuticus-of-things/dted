"""UI pentru modul secundar „Dictare în orice aplicație”:
indicator flotant fără furt de focus + pictogramă în system tray.
"""

from __future__ import annotations

import threading
from pathlib import Path

from PySide6.QtCore import QObject, Qt, QTimer, Signal
from PySide6.QtGui import QAction, QIcon
from PySide6.QtWidgets import QApplication, QLabel, QMenu, QSystemTrayIcon, QVBoxLayout, QWidget

from .. import dictare_globala, inregistrare, jurnal
from .comun import CULORI


class IndicatorFlotant(QWidget):
    """Pastilă mică, mereu deasupra, care NU fură focusul de la aplicația activă."""

    def __init__(self) -> None:
        super().__init__(
            None,
            Qt.WindowType.Tool
            | Qt.WindowType.FramelessWindowHint
            | Qt.WindowType.WindowStaysOnTopHint
            | Qt.WindowType.WindowDoesNotAcceptFocus,
        )
        self.setAttribute(Qt.WidgetAttribute.WA_ShowWithoutActivating, True)
        self.setAttribute(Qt.WidgetAttribute.WA_TranslucentBackground, False)
        layout = QVBoxLayout(self)
        layout.setContentsMargins(16, 8, 16, 8)
        self._eticheta = QLabel("● D&TED ascultă…")
        layout.addWidget(self._eticheta)
        self.actualizeaza_stil("asculta")

    def actualizeaza_stil(self, stare: str) -> None:
        if stare == "asculta":
            bg = CULORI.pericol
            fg = CULORI.pericol_text
            text = "● D&TED ascultă… (eliberează tasta pentru a scrie)"
        else:
            bg = CULORI.principal
            fg = CULORI.principal_text
            text = "D&TED transcrie…"
        self._eticheta.setText(text)
        self.setStyleSheet(
            f"QWidget {{ background-color: {bg}; color: {fg}; border-radius: 14px; }}"
            f"QLabel {{ color: {fg}; font-weight: bold; font-size: 13px; background: transparent; }}"
        )
        self.adjustSize()

    def arata_stare(self, stare: str) -> None:
        self.actualizeaza_stil(stare)
        ecran = QApplication.primaryScreen()
        if ecran is not None:
            geo = ecran.availableGeometry()
            x = geo.x() + (geo.width() - self.width()) // 2
            y = geo.y() + geo.height() - self.height() - 36
            self.move(x, y)
        self.show()


class ControlerDictareGlobala(QObject):
    """Coordonează tasta globală hold-to-talk, microfonul, transcrierea și tray-ul."""

    _stare_ui = Signal(str)  # "asculta", "transcrie", "ascunde"

    def __init__(self, aplicatie) -> None:
        super().__init__(aplicatie)
        self.aplicatie = aplicatie
        self._activ = False
        self._tasta_apasata = False
        self._microfon: inregistrare.Microfon | None = None
        self._indicator = IndicatorFlotant()
        self._stare_ui.connect(self._aplica_stare_ui)

        self._timer_tasta = QTimer(self)
        self._timer_tasta.setInterval(25)
        self._timer_tasta.timeout.connect(self._verifica_tasta)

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

    def aplica_config(self) -> None:
        cfg = self.aplicatie.configurare
        activ = bool(getattr(cfg, "dictare_orice_aplicatie", False))
        tasta = getattr(cfg, "tasta_dictare_globala", dictare_globala.TASTA_IMPLICITA) or dictare_globala.TASTA_IMPLICITA
        self._activ = activ
        if self._actiune_globala is not None:
            self._actiune_globala.setChecked(activ)
            self._actiune_globala.setText(f"Dictare în orice aplicație ({tasta})")
        if activ:
            if not self._timer_tasta.isActive():
                self._timer_tasta.start()
        else:
            self._timer_tasta.stop()
            self._opreste_captura_daca_activa()

    def _aplica_stare_ui(self, stare: str) -> None:
        if stare == "ascunde":
            self._indicator.hide()
        else:
            self._indicator.arata_stare(stare)

    def _verifica_tasta(self) -> None:
        if not self._activ:
            return
        tasta = getattr(self.aplicatie.configurare, "tasta_dictare_globala", dictare_globala.TASTA_IMPLICITA)
        jos = dictare_globala.tasta_este_apasata(tasta)
        if jos and not self._tasta_apasata:
            self._tasta_apasata = True
            self._porneste_captura()
        elif not jos and self._tasta_apasata:
            self._tasta_apasata = False
            self._opreste_si_transcrie()

    def _porneste_captura(self) -> None:
        try:
            mic_pref = getattr(self.aplicatie.configurare, "microfon_preferat", "") or None
            mic = inregistrare.Microfon(dispozitiv=mic_pref)
            mic.porneste()
            self._microfon = mic
            self._stare_ui.emit("asculta")
        except Exception as exc:
            jurnal.atentionare(f"Dictare globală: microfon indisponibil ({exc}).")
            self._tasta_apasata = False

    def _opreste_si_transcrie(self) -> None:
        mic = self._microfon
        self._microfon = None
        if mic is None:
            self._stare_ui.emit("ascunde")
            return
        try:
            inreg = mic.opreste()
        except Exception:
            self._stare_ui.emit("ascunde")
            return
        if inreg.secunde < 0.25:
            self._stare_ui.emit("ascunde")
            return
        self._stare_ui.emit("transcrie")
        audio = inreg.pcm
        cfg = self.aplicatie.configurare
        limba = getattr(cfg, "limba", "ro") or "ro"
        termeni = getattr(cfg, "termeni", "") or ""
        motor_local = getattr(self.aplicatie, "_motor", None)

        def _lucru() -> None:
            try:
                if motor_local is not None:
                    dictare_globala.transcrie_si_injecteaza(
                        audio, motor_local, limba=limba, termeni=termeni
                    )
            except Exception as exc:
                jurnal.atentionare(f"Dictare globală: eroare transcriere ({exc}).")
            finally:
                self._stare_ui.emit("ascunde")

        threading.Thread(target=_lucru, daemon=True).start()

    def _opreste_captura_daca_activa(self) -> None:
        self._tasta_apasata = False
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
