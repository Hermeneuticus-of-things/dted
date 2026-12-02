"""Teste pentru îmbunătățirile de acuratețe, stabilitate și vocabular (inspirate din VoxScribe)."""

from __future__ import annotations

import uuid
import zipfile
from types import SimpleNamespace

import numpy as np


# --------------------------------------------------------------------------- 1. Anti-halucinație & normalizare audio


def test_liniste_si_fasait_sunt_respinse_dar_vocea_inceta_trece():
    from dictare_transcriere_romana.motor import (
        este_liniste_sau_zgomot,
        normalizeaza_audio_pentru_whisper,
    )

    # Liniște pură
    liniste = np.zeros(16_000, dtype=np.float32)
    assert este_liniste_sau_zgomot(liniste) is True
    _, are_voce = normalizeaza_audio_pentru_whisper(liniste)
    assert are_voce is False

    # Fâșâit constant (zgomot de fond fără vârfuri de voce)
    rng = np.random.default_rng(42)
    fasait = (rng.uniform(-0.01, 0.01, 16_000)).astype(np.float32)
    assert este_liniste_sau_zgomot(fasait) is True

    # Voce curată pe microfon încet (zgomot mic + impulsuri de voce de 0.015)
    voce_inceta = np.full(16_000, 0.0005, dtype=np.float32)
    voce_inceta[4000:8000] = 0.015 * np.sin(np.linspace(0, 200, 4000, dtype=np.float32))
    assert este_liniste_sau_zgomot(voce_inceta) is False
    norm, are_voce = normalizeaza_audio_pentru_whisper(voce_inceta)
    assert are_voce is True
    assert float(np.max(np.abs(norm))) > 0.3  # amplificată curat (cu plafon 25×) pentru Whisper


def test_motor_transcrie_nu_apeleaza_whisper_pe_liniste():
    from dictare_transcriere_romana.motor import MotorWhisper

    apeluri = []

    class ModelFals:
        def transcribe(self, audio, **kwargs):
            apeluri.append(kwargs)
            return iter([]), SimpleNamespace(language="ro")

    m = MotorWhisper()
    m._model = ModelFals()
    rez = m.transcrie(
        np.zeros(16_000, dtype=np.float32),
        limba="ro",
        rapid=True,
        filtreaza_liniste=True,
    )
    assert rez.text == ""
    assert apeluri == []


# --------------------------------------------------------------------------- 2. Microfon implicit WASAPI


def test_dispozitiv_implicit_wasapi_prefera_wasapi():
    from dictare_transcriere_romana.inregistrare import dispozitiv_implicit_wasapi

    class SdFals:
        def query_hostapis(self):
            return [
                {"name": "MME", "default_input_device": 1},
                {"name": "Windows WASAPI", "default_input_device": 4},
            ]

        def query_devices(self, idx):
            return {"name": "Bluetooth Headset", "max_input_channels": 1}

    assert dispozitiv_implicit_wasapi(SdFals()) == 4


# --------------------------------------------------------------------------- 3. Cuvinte nesigure


def test_extrage_cuvinte_nesigure_si_intervale():
    from dictare_transcriere_romana.cuvinte_nesigure import (
        extrage_cuvinte_nesigure,
        intervale_in_text,
    )
    from dictare_transcriere_romana.motor import Cuvant, Segment

    seg = Segment(
        0.0,
        3.0,
        "Pacientul ia lisinopril pentru hipertensiune.",
        cuvinte=[
            Cuvant(0.0, 0.5, "Pacientul", 0.95),
            Cuvant(0.5, 0.7, "ia", 0.30),           # prea scurt (< 3)
            Cuvant(0.7, 1.3, "lisinopril", 0.42),   # nesigur
            Cuvant(1.3, 1.6, "pentru", 0.40),       # cuvânt de legătură ignorat
            Cuvant(1.6, 2.5, "hipertensiune.", 0.55),  # nesigur
        ],
    )
    nesigure = extrage_cuvinte_nesigure([seg])
    assert nesigure == ["hipertensiune", "lisinopril"]

    text = "Pacientul ia lisinopril pentru hipertensiune."
    intervale = intervale_in_text(text, nesigure)
    extrase = [text[s:e] for s, e in intervale]
    assert extrase == ["lisinopril", "hipertensiune"]


def test_editor_marcheaza_si_sare_la_cuvinte_nesigure():
    from PySide6.QtWidgets import QApplication
    from dictare_transcriere_romana import stare as stare_modul
    from dictare_transcriere_romana.ui_qt.ui_editor import Editor

    _app = QApplication.instance() or QApplication([])
    ed = Editor(None, stare_modul.Stare())
    ed.set_text("Aici este lisinopril și apoi hipertensiune.")
    numar = ed.marcheaza_cuvinte_nesigure(["lisinopril", "hipertensiune"])
    assert numar == 2
    assert len(ed._control.extraSelections()) == 2

    # Săritură pe rând la cele două cuvinte nesigure
    cursor = ed._control.textCursor()
    cursor.setPosition(0)
    ed._control.setTextCursor(cursor)
    assert ed.sari_la_urmatorul_nesigur() is True
    assert ed._control.textCursor().selectedText() == "lisinopril"
    assert ed.sari_la_urmatorul_nesigur() is True
    assert ed._control.textCursor().selectedText() == "hipertensiune"


# --------------------------------------------------------------------------- 4. Vocabular & post-corecție


def test_vocabular_invata_din_folder_inclusiv_docx(tmp_path):
    from dictare_transcriere_romana.vocabular import imbina_termeni, invata_din_folder

    (tmp_path / "cap1.md").write_text(
        "Astăzi am vorbit cu Hermeneuticus despre CTranslate2 și ANAF.\n"
        "Apoi Hermeneuticus a verificat raportul ANAF în CTranslate2.",
        encoding="utf-8",
    )
    # Creează un .docx minimal valid
    docx_path = tmp_path / "cap2.docx"
    with zipfile.ZipFile(docx_path, "w") as zf:
        zf.writestr(
            "word/document.xml",
            '<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">'
            "<w:body><w:p><w:r><w:t>În capitolul doi apare Transilvania și din nou Transilvania.</w:t></w:r></w:p></w:body>"
            "</w:document>",
        )

    termeni = invata_din_folder(tmp_path)
    assert "Hermeneuticus" in termeni
    assert "CTranslate2" in termeni
    assert "ANAF" in termeni
    assert "Transilvania" in termeni

    combinat = imbina_termeni("ANAF, Cluj-Napoca", termeni)
    assert combinat.lower().count("anaf") == 1
    assert "Cluj-Napoca" in combinat
    assert "Hermeneuticus" in combinat


def test_vocabular_aplica_termeni_majuscule_lipire_si_fuzzy():
    from dictare_transcriere_romana.vocabular import aplica_termeni

    text = "am folosit ctranslate2 la anaf pentru met formin și lisinipril."
    corectat = aplica_termeni(text, "CTranslate2, ANAF, metformin, !lisinopril")
    assert "CTranslate2" in corectat
    assert "ANAF" in corectat
    assert "metformin" in corectat
    assert "lisinopril" in corectat


# --------------------------------------------------------------------------- 5. Comanda vocală de anulare


def test_comanda_anulare_doar_izolata():
    from dictare_transcriere_romana.text_ro import este_comanda_anulare

    assert este_comanda_anulare("Șterge ultima propoziție.") is True
    assert este_comanda_anulare("sterge asta!") is True
    assert este_comanda_anulare("anulează ultima frază") is True
    # Niciodată în mijlocul unei fraze!
    assert este_comanda_anulare("Te rog să nu spui șterge asta în text.") is False
    assert este_comanda_anulare("Bună ziua") is False


# --------------------------------------------------------------------------- 6. Instanță unică QSharedMemory


def test_instanta_unica_qsharedmemory():
    from PySide6.QtWidgets import QApplication
    from dictare_transcriere_romana.ui_qt.principal import achizitioneaza_instanta_unica

    _app = QApplication.instance() or QApplication([])
    cheie = f"DTED_Test_SingleInstance_{uuid.uuid4().hex}"
    prima = achizitioneaza_instanta_unica(cheie)
    assert prima is not None
    try:
        a_doua = achizitioneaza_instanta_unica(cheie)
        assert a_doua is None
    finally:
        prima.detach()

    # După eliberare, o nouă instanță poate porni
    a_treia = achizitioneaza_instanta_unica(cheie)
    assert a_treia is not None
    a_treia.detach()


# --------------------------------------------------------------------------- 7. Regresii audit E2E (v0.6.18)


def test_pornire_citeste_versiunea_baza_si_fara_constante_pe_disc(monkeypatch, tmp_path):
    """În PyInstaller (frozen), constante.py nu e fișier pe disc: _versiune_baza_pachet trebuie să
    întoarcă totuși versiunea reală (nu 0.0.0), ca vechiul override să fie curățat."""
    import pornire

    monkeypatch.setattr(pornire, "RADACINA", tmp_path)
    # _versiune_baza_pachet nu e exportat la nivel modul decât dacă îl verificăm via sursă / import
    # Verificăm direct că pornire.py folosește importul de rezervă din pachetul înghețat:
    sursa = (tmp_path.parent if False else (
        __import__("pathlib").Path(pornire.__file__).read_text(encoding="utf-8")
    ))
    assert "dictare_transcriere_romana.constante as _c_inghetat" in sursa


def test_main_nu_importa_tkinter_la_instanta_dubla():
    """A 2-a instanță pe Windows nu trebuie să mai apeleze ui_comun (Tkinter / fereastră fantomă tk)."""
    import inspect
    from dictare_transcriere_romana import __main__ as main_mod

    sursa = inspect.getsource(main_mod.main)
    assert "ui_comun.anunta" not in sursa
    assert "FindWindowW" in sursa


def test_bara_de_jos_fara_dublura_internet_pornit_si_simbol_curat():
    """btn_retea rămâne ascuns (fără dublură lângă btn_confidentialitate), iar butonul Dictează folosește ●."""
    from PySide6.QtWidgets import QApplication
    from dictare_transcriere_romana.ui_qt import principal

    _app = QApplication.instance() or QApplication([])
    w = principal.Aplicatie()
    try:
        assert w.btn_retea.isHidden() is True
        assert "●" in w.btn_inregistreaza.text()
        assert "⏺" not in w.btn_inregistreaza.text()
    finally:
        w.close()
