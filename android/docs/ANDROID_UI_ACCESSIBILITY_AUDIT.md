# D&TED Android — Audit Interfață Vizuală și Accesibilitate (`v0.6.46`)

**Dovezi vizuale reale:** [02_dted_settings_default_ime.png](evidence/keyboard-ux/02_dted_settings_default_ime.png), [03_dted_keyboard_open_portrait.png](evidence/keyboard-ux/03_dted_keyboard_open_portrait.png), [04_dted_keyboard_after_typing.png](evidence/keyboard-ux/04_dted_keyboard_after_typing.png), [05_dted_keyboard_symbols.png](evidence/keyboard-ux/05_dted_keyboard_symbols.png).

---

## 1. Audit vizual și contrast (Temă Hallmark Luminos / Întunecat / Sistem)

| Criteriu | Constatare reală din capturi | Status |
|---|---|---|
| **Lizibilitate litere și diacritice** | Font sans-serif curat pe fundal cald închis (`dted_bg`), taste clar delimitate cu contur subtil; hint-urile diacritice (`ă/ș/ț/î`) în colțul dreapta-sus al tastelor A/S/T/I sunt perfect lizibile fără să încarce tasta. | `PASS` |
| **Diferențiere comenzi principale** | `Shift` activ, `🎤` (dictare vocală) și `Enter/Next` folosesc accent cald auriu (`dted_accent`), ușor de identificat instant. | `PASS` |
| **Stabilitate bară sugestii** | Înălțime fixă `34 dp` când este activă; `0` salturi verticale ale grilei de litere la tastare. | `PASS` |
| **Mod Contrast Ridicat** | Comutator dedicat în Setări (`chkHighContrast`) care adaugă contur accentuat pe toate tastele. | `PASS` |
| **Feedback independent (3 canale)** | Vibrație (`Oprită / Discretă / Medie / Puternică`), Efect vizual (`Fără / Glow / Popup / Ambele`) și Sunet (`0–100%`) complet independente + Mod Economisire Baterie. | `PASS` |

---

## 2. Accesibilitate (TalkBack & Ținte tactile)

- **Etichete TalkBack (`contentDescription`):** acoperite în `v0.6.46` pe toate comenzile esențiale: `keyDtedMic`, `keyRow4Mic`, `keyLang`, `keyEmojiBtn`, `keyClipboardBtn`, `keyCursorBtn`, `keyNumpadBtn`, `keyUndoBtn`, `keySpace`, `keyEnter`, `keyMode` (*„Simboluri și cifre”*), `keyComma` (*„Virgulă, apăsare lungă pentru Setări”*), `keyPeriod` (*„Punct, apăsare lungă pentru punctuație rapidă”*), `keySettings`, `keySwitchIme`, `Backspace` (*„Șterge (glisează spre stânga pentru un cuvânt întreg)”*).
- **Alternative la gesturi:** toate funcțiile accesibile prin gest (cursor swipe pe Space, ștergere cuvânt pe Backspace, diacritice prin apăsare lungă) au alternative directe (panoul Cursor `↔`, rândul separat de diacritice activabil în Setări, butoane dedicate).
- **Testare live cu TalkBack pornit pe telefon:** `NOT RUN` (recomandat test manual cu TalkBack activ în Android Accessibility).
