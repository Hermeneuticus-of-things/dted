# D&TED Android — Audit Editare Text, Cursor și `InputConnection` (`v0.6.47`)

**Componentă analizată:** `DtedInputMethodService.kt` + `ClipboardStore.kt` + `RomanianTextProcessor.kt`.

---

## 1. Operații de editare și integrare Android `InputConnection`

| Operație | Implementare verificată | Status |
|---|---|---|
| **Ștergere caracter (`deleteOneChar`) — UTF-16 / Emoji / Diacritice NFD** | **Reparat în `v0.6.47`:** anterior `ic.deleteSurroundingText(1, 0)` tăia emoji-urile surrogate-pair în jumătate; acum calculează lungimea exactă a ultimului grapheme cluster cu `java.text.BreakIterator.getCharacterInstance()` pe `ic.getTextBeforeCursor(16, 0)` (șterge corect `ă/ș/ț`, `😊`, `🇷🇴`, `❤️`, secvențe ZWJ și NFD). Dacă există selecție activă, o înlocuiește prin `ic.commitText("", 1)`. | `PASS` |
| **Ștergere cuvânt (`deletePreviousWord`)** | Accesibilă prin **glisare spre stânga pe `Backspace`** (`dx >= 36 dp`) cu feedback haptic `DELETE`; închide sigur composing-ul activ înainte de `deleteSurroundingText`. | `PASS` |
| **Deplasare cursor pe bara `Space`** | Mod configurabil `CURSOR` / `LANGUAGE` / `OFF`: glisare stânga/dreapta pe Space trimite `KEYCODE_DPAD_LEFT` / `KEYCODE_DPAD_RIGHT` la fiecare `18 dp`, fără pierderea selecției. | `PASS` |
| **Panou Cursor & Editare (`↔`)** | Săgeți direcționale + Select All + Copy + Paste + redimensionare rapidă. | `PASS` |
| **Anulare autocorectare (`↩ original`)** | După orice autocorectare, prima pilulă din bara de sugestii devine `↩ <cuvânt_original>`; o atingere restaurează exact forma introdusă de utilizator. | `PASS` |
| **Anulare ultima frază dictată (`↶`)** | `undoLastPhrase()` verifică exact `lastCommittedPhrase` prin `getTextBeforeCursor()` sau folosește `RomanianTextProcessor.removeLastSentence()`. | `PASS` |
| **Clipboard local (`ClipboardStore`)** | Istoric 100% local cu fixare (pin) și „Curăță istoric”; **dezactivat automat** în câmpurile de parolă și în modul Incognito. | `PASS` |
| **Normalizare diacritice românești (`ș` U+0219 / `ț` U+021B)** | `RomanianTextProcessor.normalizeDiacritics()` convertește NFC și înlocuiește orice sedilă (`ş/ţ`) cu virgulă dedesubt (`ș/ț`). | `PASS` (`RomanianTextProcessorTest`) |
