# Licențe și Atribuiri — Dicționare Offline (D&Ted Android)

## Dicționar Român (`android/app/src/main/assets/dict_ro.txt`)
- **Sursă**: LibreOffice Dictionaries — Romanian (`ro_RO.dic`)
- **Repository oficial**: https://github.com/LibreOffice/dictionaries/tree/master/ro
- **Licență**: Triplă licență **GPL-2.0-or-later / LGPL-2.1-or-later / MPL-1.1+** (conform `ro/README_ro_RO.txt` din LibreOffice).
- **Prelucrare efectuată pentru D&Ted**:
  - Extrase `172.716` cuvinte românești curate (fără flag-urile de afixare Hunspell);
  - Normalizare Unicode **NFC**;
  - Conversie strictă a tuturor sedilelor (`ş`/`ţ` `U+015F`/`U+0163`) în caracterele românești corecte cu virgulă dedesubt (`ș`/`ț` `U+0219`/`U+021B`).
- **Utilizare**: 100% offline, local pe dispozitiv, fără servicii externe.
