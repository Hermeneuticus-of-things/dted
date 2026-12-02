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
    assert cfg.tasta_dictare_globala == "F9"
