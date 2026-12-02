"""Evidențierea cuvintelor nesigure din transcriere (după probabilitatea Whisper).

Whisper raportează încrederea fiecărui cuvânt (``probability`` între 0 și 1).
În texte lungi de carte, sublinierea discretă a cuvintelor cu încredere mică
permite autorului să sară direct la locurile probabile de greșeală, fără a
modifica textul salvat sau exportat.
"""

from __future__ import annotations

import re

#: Sub această probabilitate, cuvântul merită verificat de utilizator.
PRAG_INCREDERE_IMPLICIT = 0.6

#: Lungimea minimă a unui cuvânt candidat (cuvintele de 1–2 litere nu se subliniază).
LUNGIME_MINIMA = 3

#: Caractere de punctuație eliminate de la capetele unui cuvânt.
_MARGINI = " \t\r\n.,;:!?\"'()[]{}„”«»…–—"

#: Cuvinte uzuale de legătură din română care primesc uneori scor mic fără a fi greșite.
_CUVINTE_LEGATURA_RO = frozenset(
    {
        "aici", "acolo", "acum", "apoi", "asupra", "atunci", "avea", "avut",
        "care", "când", "către", "cea", "cei", "cel", "cele", "chiar", "cum",
        "dar", "dacă", "deci", "despre", "din", "dintr", "doar", "după",
        "era", "erau", "este", "fără", "fost", "însă", "într", "între",
        "lor", "lui", "mai", "mea", "meu", "nici", "noi", "nou", "pentru",
        "peste", "până", "prin", "sau", "spre", "sub", "sunt", "tău", "tot",
        "unde", "unei", "unor", "unui",
    }
)

_JETON = re.compile(r"[\wăâîșțĂÂÎȘȚ\-’']+")


def curata_cuvant(cuvant: str) -> str:
    """Curăță punctuația de la capete și trece la litere mici."""
    return (cuvant or "").strip(_MARGINI).lower()


def extrage_cuvinte_nesigure(
    segmente,
    prag: float = PRAG_INCREDERE_IMPLICIT,
) -> list[str]:
    """Extrage cuvintele distincte cu probabilitate sub ``prag`` din segmentele Whisper.

    Returnează cuvintele (litere mici, fără punctuație), ordonate descrescător
    după lungime.
    """
    gasite: set[str] = set()
    for segment in segmente or []:
        for cuvant in getattr(segment, "cuvinte", None) or []:
            prob = getattr(cuvant, "probabilitate", 1.0)
            if prob is None:
                continue
            try:
                prob_f = float(prob)
            except (TypeError, ValueError):
                continue
            if prob_f >= prag:
                continue
            curat = curata_cuvant(getattr(cuvant, "text", ""))
            if len(curat) < LUNGIME_MINIMA or curat in _CUVINTE_LEGATURA_RO:
                continue
            if not any(ch.isalpha() for ch in curat):
                continue
            gasite.add(curat)
    return sorted(gasite, key=lambda c: (-len(c), c))


def intervale_in_text(text: str, cuvinte_nesigure: list[str]) -> list[tuple[int, int]]:
    """Pozițiile ``(start, end)`` ale cuvintelor nesigure în ``text``.

    Potrivirea se face pe cuvinte întregi, insensibil la majuscule/minuscule.
    """
    if not text or not cuvinte_nesigure:
        return []
    tinta = {curata_cuvant(c) for c in cuvinte_nesigure if curata_cuvant(c)}
    if not tinta:
        return []
    rezultate: list[tuple[int, int]] = []
    for potrivire in _JETON.finditer(text):
        jeton = curata_cuvant(potrivire.group(0))
        if jeton in tinta:
            rezultate.append((potrivire.start(), potrivire.end()))
    return rezultate
