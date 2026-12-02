"""Lansator prietenos: deschide programul sau instalarea, fără consolă.

Este folosit de ``instaleaza.bat`` și de ``porneste.bat``, dar poate fi
rulat și direct: ``python pornire.py``.
"""

from __future__ import annotations

import os
import sys
from pathlib import Path


# Permite rularea din folderul sursă, fără instalare de pachet.
RADACINA = Path(__file__).resolve().parent
if str(RADACINA) not in sys.path:
    sys.path.insert(0, str(RADACINA))

# Dacă utilizatorul a aplicat o actualizare a componentei „program” din GitHub
# (salvată în %LOCALAPPDATA%\Dictare&Transcriere Română\program), aceasta are prioritate
# DOAR dacă versiunea din versiuni.json este strict mai nouă decât cea din pachetul de bază.
try:
    import json as _json
    import re as _re
    import shutil as _shutil

    def _tuplu_v(v: str) -> tuple[int, ...]:
        return tuple(int(x) for x in _re.findall(r"\d+", str(v or "")))

    def _versiune_baza_pachet() -> str:
        """Citește versiunea inclusă în instalare, atât din surse cât și din PyInstaller (frozen)."""
        _const_baza = RADACINA / "dictare_transcriere_romana" / "constante.py"
        if _const_baza.is_file():
            _m = _re.search(
                r'VERSIUNE\s*=\s*["\']([^"\']+)["\']',
                _const_baza.read_text(encoding="utf-8"),
            )
            if _m:
                return _m.group(1)
        # În executabilul construit (PyInstaller), constante.py este în arhiva PYZ,
        # nu ca fișier pe disc: îl importăm din pachetul înghețat înainte de override.
        try:
            import dictare_transcriere_romana.constante as _c_inghetat

            _v = str(getattr(_c_inghetat, "VERSIUNE", "") or "").strip()
            if _v:
                return _v
        except Exception:
            pass
        return "0.0.0"

    _baza_inst = os.environ.get("DICTARE_DIR") or os.path.join(
        os.environ.get("LOCALAPPDATA", ""), "Dictare&Transcriere Română"
    )
    _prog_actualizat = Path(_baza_inst) / "program"
    _fis_vers = Path(_baza_inst) / "versiuni.json"
    if (_prog_actualizat / "dictare_transcriere_romana" / "__init__.py").is_file():
        _v_local = ""
        if _fis_vers.is_file():
            _date_v = _json.loads(_fis_vers.read_text(encoding="utf-8"))
            _v_local = str((_date_v.get("program") or {}).get("versiune", "")).strip()
        _v_baza = _versiune_baza_pachet()
        if _v_local and _tuplu_v(_v_local) > _tuplu_v(_v_baza):
            # Dacă am importat pachetul înghețat ca să-i citim versiunea, îl scoatem
            # curat din sys.modules înainte de a încărca actualizarea mai nouă.
            for _cheie in [
                k for k in list(sys.modules)
                if k == "dictare_transcriere_romana"
                or k.startswith("dictare_transcriere_romana.")
            ]:
                sys.modules.pop(_cheie, None)
            if str(_prog_actualizat) not in sys.path:
                sys.path.insert(0, str(_prog_actualizat))
            # În programul construit (PyInstaller), modulele înghețate au prioritate
            # față de sys.path, deci simpla adăugare de cale nu ajunge: încărcăm
            # explicit pachetul actualizat în sys.modules, ca actualizarea
            # descărcată din program să conteze cu adevărat la repornire.
            try:
                import importlib.util

                _pachet = _prog_actualizat / "dictare_transcriere_romana"
                if "dictare_transcriere_romana" not in sys.modules:
                    _spec = importlib.util.spec_from_file_location(
                        "dictare_transcriere_romana",
                        _pachet / "__init__.py",
                        submodule_search_locations=[str(_pachet)],
                    )
                    if _spec is not None and _spec.loader is not None:
                        _modul = importlib.util.module_from_spec(_spec)
                        sys.modules["dictare_transcriere_romana"] = _modul
                        _spec.loader.exec_module(_modul)
            except Exception:
                pass
        elif not _v_local or _tuplu_v(_v_local) <= _tuplu_v(_v_baza):
            # Instalatorul nou e la zi sau mai nou decât vechea actualizare descărcată:
            # curățăm complet override-ul vechi ca să nu deturneze noua versiune.
            _shutil.rmtree(_prog_actualizat, ignore_errors=True)
            if _fis_vers.is_file() and _v_baza != "0.0.0":
                try:
                    _date_v = _json.loads(_fis_vers.read_text(encoding="utf-8"))
                    if isinstance(_date_v, dict):
                        _date_v["program"] = {"versiune": _v_baza}
                        _fis_vers.write_text(
                            _json.dumps(_date_v, ensure_ascii=False, indent=2),
                            encoding="utf-8",
                        )
                except Exception:
                    pass
except Exception:
    pass

# Pregătește consola pe UTF-8 pentru diacritice corecte în jurnal/err.txt
if os.name == "nt":
    # În programul construit (fără consolă) „chcp” ar deschide o fereastră neagră.
    if not getattr(sys, "frozen", False) and sys.stdout is not None:
        try:
            os.system("chcp 65001 > nul")
        except Exception:
            pass
    for fir in (sys.stdout, sys.stderr):
        try:
            fir.reconfigure(encoding="utf-8", errors="replace")  # type: ignore[union-attr]
        except Exception:
            pass


def main() -> int:
    from dictare_transcriere_romana.__main__ import main as intrare

    return intrare(sys.argv[1:])


if __name__ == "__main__":
    raise SystemExit(main())
