"""Vocabular local: învățare din manuscrisele autorului și post-corecție de termeni.

1. **Învățare din folder** (100% local, fără internet): scanează fișierele
   `.txt`, `.md`, `.rst` și `.docx` dintr-un folder ales de utilizator (ex.
   capitole anterioare ale cărții) și extrage nume proprii, personaje, locuri,
   acronime și termeni tehnici care apar de cel puțin 2 ori.
2. **Post-corecție de termeni**: pe lângă `hotwords`/`initial_prompt` trimise
   la Whisper, aplică o corecție deterministă asupra textului transcris:
   - fixează scrierea cu majuscule/diacritice a termenilor din listă;
   - lipește termeni lungi (≥ 7 caractere) pe care Whisper i-a despărțit în două;
   - repară fuzzy (cu prag strict ≥ 0.86) doar termenii rari marcați explicit
     cu prefix ``!`` (ex. ``!lisinopril``) sau dați în parametrul ``fuzzy``.
"""

from __future__ import annotations

import difflib
import re
import xml.etree.ElementTree as ET
import zipfile
from collections import Counter
from pathlib import Path

EXTENSII_TEXT = {".txt", ".md", ".rst", ".csv", ".docx"}
MAX_FISIERE = 300
MAX_OCTETI_FISIER = 500_000
MAX_TERMENI = 60
PRAG_APARITII = 2

_FOLDERE_IGNORATE = {".git", "__pycache__", ".venv", "venv", "node_modules", "dist", "build"}

_LITERE_RO = r"A-Za-zĂÂÎȘȚăâîșț"
_CUVANT_RE = re.compile(rf"[{_LITERE_RO}][{_LITERE_RO}0-9_\-]{{2,}}")
_CAMEL_RE = re.compile(r"^[a-z]+(?:[A-Z][a-z0-9]+)+$|^(?:[A-Z][a-z0-9]+){2,}$")
_ACRONIM_RE = re.compile(r"^[A-ZĂÂÎȘȚ]{2,6}[0-9]*$")
_CIFRE_RE = re.compile(rf"^[{_LITERE_RO}]+[0-9]+[{_LITERE_RO}0-9]*$")

#: Cuvinte uzuale (română + engleză) care apar frecvent cu majusculă și nu sunt termeni rari.
_UZUALE_MAJUSCULA = frozenset(
    {
        "Așa", "Aici", "Acolo", "Acum", "Apoi", "Astfel", "Atunci", "Când", "Care",
        "Către", "Chiar", "Cum", "Dacă", "Dar", "Deci", "Deși", "Din", "Doar",
        "După", "El", "Ea", "Ei", "Ele", "Este", "Fără", "Fiecare", "Fiindcă",
        "Însă", "Într", "Între", "La", "Lor", "Lui", "Mai", "Mult", "Nici",
        "Noi", "Nu", "Ori", "Până", "Pentru", "Peste", "Prin", "Sau", "Sunt",
        "Toate", "Tot", "Toți", "Unde", "Uneori", "Voi",
        "Luni", "Marți", "Miercuri", "Joi", "Vineri", "Sâmbătă", "Duminică",
        "Ianuarie", "Februarie", "Martie", "Aprilie", "Mai", "Iunie", "Iulie",
        "August", "Septembrie", "Octombrie", "Noiembrie", "Decembrie",
        "Capitol", "Capitolul", "Secțiunea", "Partea", "Anexa", "Nota", "Notă",
        "The", "This", "That", "There", "When", "Where", "With", "From", "True", "False",
    }
)
_ACRONIME_UZUALE = frozenset({"NU", "DA", "SAU", "DAR", "CA", "PE", "LA", "DE", "CU", "IN", "ÎN", "TODO", "FIXME"})

_MIN_LIPIRE = 7
_MIN_FUZZY = 8
_PRAG_FUZZY = 0.86


def _inceput_propozitie(text: str, index: int) -> bool:
    inainte = text[:index].rstrip(" \t\"'„«(*-#>—–")
    return not inainte or inainte[-1] in ".!?…\n:"


def _citeste_docx(cale: Path) -> str:
    """Extrage textul simplu dintr-un .docx fără dependențe externe."""
    try:
        with zipfile.ZipFile(cale, "r") as zf:
            xml_bytes = zf.read("word/document.xml")
        radacina = ET.fromstring(xml_bytes)
        texte = [elem.text for elem in radacina.iter() if elem.tag.endswith("}t") and elem.text]
        return " ".join(texte)
    except Exception:
        return ""


def _citeste_fisier(cale: Path) -> str:
    if cale.suffix.lower() == ".docx":
        return _citeste_docx(cale)
    try:
        with cale.open("r", encoding="utf-8", errors="ignore") as f:
            return f.read(MAX_OCTETI_FISIER)
    except OSError:
        return ""


def extrage_termeni_din_text(text: str) -> Counter[str]:
    """Numără termenii candidați (nume proprii, acronime, identificatori) dintr-un text."""
    numar: Counter[str] = Counter()
    if not text:
        return numar
    for potrivire in _CUVANT_RE.finditer(text):
        cuvant = potrivire.group(0).strip("-_")
        if len(cuvant) < 2:
            continue
        if _CAMEL_RE.match(cuvant):
            numar[cuvant] += 1
        elif _ACRONIM_RE.match(cuvant) and cuvant not in _ACRONIME_UZUALE:
            numar[cuvant] += 1
        elif _CIFRE_RE.match(cuvant):
            numar[cuvant] += 1
        elif (
            len(cuvant) >= 3
            and cuvant[0].isupper()
            and not cuvant.isupper()
            and cuvant not in _UZUALE_MAJUSCULA
            and not _inceput_propozitie(text, potrivire.start())
        ):
            numar[cuvant] += 1
    return numar


def invata_din_folder(folder: str | Path, limita: int = MAX_TERMENI) -> list[str]:
    """Extrage termenii cei mai frecvenți (≥ 2 apariții) din manuscrisele unui folder."""
    radacina = Path(folder)
    if not radacina.is_dir():
        return []
    total: Counter[str] = Counter()
    fisiere_citite = 0
    for cale in radacina.rglob("*"):
        if fisiere_citite >= MAX_FISIERE:
            break
        if any(parte in _FOLDERE_IGNORATE for parte in cale.parts):
            continue
        if cale.is_file() and cale.suffix.lower() in EXTENSII_TEXT:
            fisiere_citite += 1
            total.update(extrage_termeni_din_text(_citeste_fisier(cale)))
    return [termen for termen, aparitii in total.most_common(limita) if aparitii >= PRAG_APARITII]


def parseaza_termeni(termeni: str | list[str]) -> tuple[list[str], set[str]]:
    """Împarte lista de termeni în ``(lista_curata, set_fuzzy)``.

    Termenii prefixați cu ``!`` (ex. ``!lisinopril``) sunt marcați eligibili
    pentru reparație fuzzy.
    """
    brut: list[str]
    if isinstance(termeni, str):
        brut = [p.strip() for p in re.split(r"[,;\r\n]+", termeni) if p.strip()]
    else:
        brut = [str(p).strip() for p in (termeni or []) if str(p).strip()]
    curati: list[str] = []
    fuzzy: set[str] = set()
    vazuti: set[str] = set()
    for element in brut:
        este_fuzzy = element.startswith("!")
        termen = element.lstrip("!").strip()
        if not termen:
            continue
        cheie = termen.lower()
        if este_fuzzy:
            fuzzy.add(termen)
        if cheie not in vazuti:
            vazuti.add(cheie)
            curati.append(termen)
    return curati, fuzzy


def imbina_termeni(existenti: str, invatati: list[str]) -> str:
    """Îmbină termenii noi cu cei existenți din ``config.termeni``, fără duplicate."""
    lista, fuzzy = parseaza_termeni(existenti)
    vazuti = {t.lower() for t in lista}
    rezultat = [f"!{t}" if t in fuzzy else t for t in lista]
    for nou in invatati or []:
        curat = str(nou).strip()
        if curat and curat.lower() not in vazuti:
            vazuti.add(curat.lower())
            rezultat.append(curat)
    return ", ".join(rezultat)


def aplica_termeni(
    text: str,
    termeni: str | list[str],
    fuzzy_extra: set[str] | None = None,
) -> str:
    """Corectează post-transcriere termenii cunoscuți în ``text``.

    1. Fixează majusculele/diacriticele exacte ale termenilor din listă.
    2. Lipește termeni lungi (≥ 7 caractere) despărțiți accidental în două cuvinte.
    3. Repară fuzzy (prag ≥ 0.86) doar termenii rari (≥ 8 caractere) marcați explicit.
    """
    if not text or not termeni:
        return text
    lista, fuzzy = parseaza_termeni(termeni)
    if fuzzy_extra:
        fuzzy |= {t.strip() for t in fuzzy_extra if t and t.strip()}
    if not lista:
        return text

    # 1. Termenii mai lungi primii (ca să nu rupem expresii compuse).
    for termen in sorted(lista, key=len, reverse=True):
        sablon = rf"(?<![{_LITERE_RO}0-9]){re.escape(termen)}(?![{_LITERE_RO}0-9])"
        text = re.sub(sablon, lambda _m, _t=termen: _t, text, flags=re.IGNORECASE)

    # 2. Lipire cuvinte despărțite greșit (ex. „met formin” → „metformin”).
    # Parcurgem toate perechile adiacente de cuvinte (inclusiv suprapuse) ca să nu
    # ratăm perechea „met formin” din „pentru met formin”.
    termeni_lungi = {t.lower(): t for t in lista if " " not in t and len(t) >= _MIN_LIPIRE}
    if termeni_lungi:
        jeton_re = re.compile(rf"[{_LITERE_RO}]+")
        jetoane = list(jeton_re.finditer(text))
        inlocuiri_lipire: list[tuple[int, int, str]] = []
        i = 0
        while i + 1 < len(jetoane):
            m1, m2 = jetoane[i], jetoane[i + 1]
            intre = text[m1.end() : m2.start()]
            if intre and intre.isspace() and "\n" not in intre:
                lipit = (m1.group(0) + m2.group(0)).lower()
                if lipit in termeni_lungi:
                    inlocuiri_lipire.append((m1.start(), m2.end(), termeni_lungi[lipit]))
                    i += 2
                    continue
            i += 1
        if inlocuiri_lipire:
            parti: list[str] = []
            ultima = 0
            for start, sfarsit, inloc in inlocuiri_lipire:
                parti.append(text[ultima:start])
                parti.append(inloc)
                ultima = sfarsit
            parti.append(text[ultima:])
            text = "".join(parti)

    # 3. Reparație fuzzy strictă doar pentru termenii rari marcați explicit.
    tinte_fuzzy = [t for t in fuzzy if " " not in t and len(t) >= _MIN_FUZZY]
    if tinte_fuzzy:
        cuvant_re = re.compile(rf"\b[{_LITERE_RO}]{{{_MIN_FUZZY - 1},}}\b")

        def _repara_fuzzy(m: re.Match[str]) -> str:
            gasit = m.group(0)
            gasit_mic = gasit.lower()
            cel_mai_bun = None
            scor_max = 0.0
            for tinta in tinte_fuzzy:
                tinta_mic = tinta.lower()
                if gasit_mic == tinta_mic:
                    return tinta
                if abs(len(gasit_mic) - len(tinta_mic)) > 2:
                    continue
                if gasit_mic[0] != tinta_mic[0]:
                    continue
                scor = difflib.SequenceMatcher(None, gasit_mic, tinta_mic).ratio()
                if scor > scor_max:
                    scor_max = scor
                    cel_mai_bun = tinta
            if cel_mai_bun is not None and scor_max >= _PRAG_FUZZY:
                return cel_mai_bun
            return gasit

        text = cuvant_re.sub(_repara_fuzzy, text)

    return text
