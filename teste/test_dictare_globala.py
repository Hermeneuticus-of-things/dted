"""Teste pentru modul secundar „Dictare în orice aplicație” (hold-to-talk global, tray, indicator)."""

from __future__ import annotations

from types import SimpleNamespace


def test_taste_globale_sunt_doar_taste_speciale_si_fallback_f9():
    from dictare_transcriere_romana import dictare_globala

    assert "F9" in dictare_globala.TASTE_GLOBALE
    assert "a" not in dictare_globala.TASTE_GLOBALE
    assert dictare_globala.cod_virtual_tasta("F9") == 0x78
    assert dictare_globala.cod_virtual_tasta("tasta_inexistenta") == 0x78


def test_curata_text_global_aplica_comenzi_termeni_si_blocheaza_anulare():
    from dictare_transcriere_romana import dictare_globala

    out = dictare_globala.curata_text_global(
        "am trimis la anaf virgulă mulțumesc punct", termeni="ANAF"
    )
    assert out == "am trimis la ANAF, mulțumesc."
    # Comanda izolată de anulare nu injectează text literal
    assert dictare_globala.curata_text_global("șterge ultima propoziție") == ""


def test_transcrie_si_injecteaza_apeleaza_injector_cu_text_curatat():
    from dictare_transcriere_romana import dictare_globala

    injectate: list[str] = []

    class MotorFals:
        def transcrie(self, audio, **kwargs):
            assert kwargs.get("filtreaza_liniste") is True
            return SimpleNamespace(text="Bună ziua virgulă România punct")

    rez = dictare_globala.transcrie_si_injecteaza(
        b"audio",
        MotorFals(),
        limba="ro",
        termeni="",
        injecteaza=lambda t: (injectate.append(t), True)[1],
    )
    assert rez == "Bună ziua, România."
    assert injectate == ["Bună ziua, România."]


def test_indicator_flotant_nu_fura_focusul():
    from PySide6.QtCore import Qt
    from PySide6.QtWidgets import QApplication
    from dictare_transcriere_romana.ui_qt.ui_dictare_globala import IndicatorFlotant

    _app = QApplication.instance() or QApplication([])
    ind = IndicatorFlotant()
    try:
        assert bool(ind.windowFlags() & Qt.WindowType.WindowDoesNotAcceptFocus)
        assert bool(ind.windowFlags() & Qt.WindowType.WindowStaysOnTopHint)
        assert ind.testAttribute(Qt.WidgetAttribute.WA_ShowWithoutActivating)
        ind.actualizeaza_stil("asculta")
        assert "ascultă" in ind._eticheta.text().lower()
        ind.actualizeaza_stil("transcrie")
        assert "transcrie" in ind._eticheta.text().lower()
    finally:
        ind.close()


def test_config_are_setari_dictare_globala_oprite_implicit():
    from dictare_transcriere_romana.config import Config

    cfg = Config()
    assert cfg.dictare_orice_aplicatie is False
    assert cfg.mod_dictare_globala == "toggle"
    assert cfg.tasta_dictare_globala == "F9"


# --------------------------------------------------------------------------- teste dure HUD / Toggle / Fallback Admin


def test_hud_click_through_semitransparent_sus_si_trunchiere_text_lung():
    from PySide6.QtCore import Qt
    from PySide6.QtWidgets import QApplication
    from dictare_transcriere_romana.ui_qt.ui_dictare_globala import (
        IndicatorFlotant,
        formateaza_previzualizare_hud,
    )

    _app = QApplication.instance() or QApplication([])
    ind = IndicatorFlotant()
    try:
        flags = ind.windowFlags()
        assert bool(flags & Qt.WindowType.WindowTransparentForInput)
        assert bool(flags & Qt.WindowType.WindowDoesNotAcceptFocus)
        assert bool(flags & Qt.WindowType.WindowStaysOnTopHint)
        assert 0.80 <= ind.windowOpacity() <= 0.90

        text_lung = "cuvânt " * 50
        prev = formateaza_previzualizare_hud(text_lung, maxim=140)
        assert len(prev) <= 140
        assert prev.startswith("…")

        ind.actualizeaza_stil("asculta", previzualizare=text_lung, tasta="F9", mod="toggle")
        assert "apasă F9" in ind._eticheta.text()
        assert ind._previzualizare.text().startswith("…")

        ind.actualizeaza_stil("copiat", previzualizare="Text salvat")
        assert "Ctrl+V" in ind._eticheta.text()
    finally:
        ind.close()


def test_fallback_admin_pastreaza_textul_in_clipboard_cand_sendinput_e_blocat(monkeypatch):
    """Dacă SendInput e refuzat (ex. fereastră Admin / UIPI), textul dictat RĂMÂNE în
    clipboard (nu se suprascrie cu vechiul clipboard) și întoarce copiat_clipboard=True."""
    from dictare_transcriere_romana import dictare_globala

    clipboard = {"val": "CLIPBOARD_VECHI"}
    monkeypatch.setattr(dictare_globala.sys, "platform", "win32")
    monkeypatch.setattr(dictare_globala, "este_camp_parola_activ", lambda: False)
    monkeypatch.setattr(dictare_globala, "_citeste_clipboard_win", lambda: clipboard["val"])
    monkeypatch.setattr(dictare_globala, "_scrie_clipboard_win", lambda t: (clipboard.__setitem__("val", t), True)[1])
    monkeypatch.setattr(dictare_globala, "_trimite_ctrl_v", lambda: False)

    rez = dictare_globala.injecteaza_text_cu_stare("Text important dictat", pauza_restaurare=0.0)
    assert rez.lipit is False
    assert rez.copiat_clipboard is True
    assert clipboard["val"] == "Text important dictat"

    # Când SendInput reușește, clipboard-ul vechi SE RESTAUREAZĂ:
    clipboard["val"] = "CLIPBOARD_VECHI"
    monkeypatch.setattr(dictare_globala, "_trimite_ctrl_v", lambda: True)
    rez_ok = dictare_globala.injecteaza_text_cu_stare("Alt text", pauza_restaurare=0.0)
    assert rez_ok.lipit is True
    assert rez_ok.copiat_clipboard is False
    assert clipboard["val"] == "CLIPBOARD_VECHI"


def test_toggle_mode_debounce_si_hold_mode_fara_declansari_multiple():
    """În mod Toggle, ținerea tastei apăsate 5 tick-uri pornește O SINGURĂ DATĂ;
    abia a doua apăsare oprește. În mod Hold, eliberarea oprește imediat."""
    from PySide6.QtWidgets import QApplication
    from dictare_transcriere_romana.config import Config
    from dictare_transcriere_romana.ui_qt.ui_dictare_globala import ControlerDictareGlobala

    _app = QApplication.instance() or QApplication([])
    evenimente: list[str] = []

    class DummyApp(SimpleNamespace):
        def windowIcon(self):
            from PySide6.QtGui import QIcon
            return QIcon()
        def close(self):
            pass

    app_stub = DummyApp(configurare=Config(dictare_orice_aplicatie=False, mod_dictare_globala="toggle"))
    ctrl = ControlerDictareGlobala.__new__(ControlerDictareGlobala)
    from PySide6.QtCore import QObject
    QObject.__init__(ctrl)
    ctrl.aplicatie = app_stub
    ctrl._activ = True
    ctrl._tasta_anterioara = False
    ctrl._inregistreaza = False
    ctrl._porneste_captura = lambda: (setattr(ctrl, "_inregistreaza", True), evenimente.append("start"))
    ctrl._opreste_si_transcrie = lambda: (setattr(ctrl, "_inregistreaza", False), evenimente.append("stop"))

    # Mod Toggle: 5 tick-uri apăsat = 1 singur start; eliberat = nimic; a 2-a apăsare = 1 singur stop
    for _ in range(5):
        ctrl._proceseaza_stare_tasta(True)
    ctrl._proceseaza_stare_tasta(False)
    ctrl._proceseaza_stare_tasta(False)
    for _ in range(3):
        ctrl._proceseaza_stare_tasta(True)
    ctrl._proceseaza_stare_tasta(False)
    assert evenimente == ["start", "stop"]

    # Mod Hold: apăsat = start, eliberat = stop
    evenimente.clear()
    app_stub.configurare.mod_dictare_globala = "hold"
    ctrl._proceseaza_stare_tasta(True)
    ctrl._proceseaza_stare_tasta(True)
    ctrl._proceseaza_stare_tasta(False)
    assert evenimente == ["start", "stop"]


def test_camp_parola_blocheaza_injectarea_si_nu_atinge_clipboard(monkeypatch):
    from dictare_transcriere_romana import dictare_globala

    clipboard = {"val": "SECRET_VECHI"}
    monkeypatch.setattr(dictare_globala.sys, "platform", "win32")
    monkeypatch.setattr(dictare_globala, "este_camp_parola_activ", lambda: True)
    monkeypatch.setattr(dictare_globala, "_scrie_clipboard_win", lambda t: (clipboard.__setitem__("val", t), True)[1])

    rez = dictare_globala.injecteaza_text_cu_stare("nu scrie in parola")
    assert rez.lipit is False
    assert rez.copiat_clipboard is False
    assert rez.motiv == "parola"
    assert clipboard["val"] == "SECRET_VECHI"
