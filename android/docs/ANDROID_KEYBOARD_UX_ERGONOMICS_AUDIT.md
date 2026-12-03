# D&TED Android — Audit UX, Geometrie și Ergonomie Tastatură (`v0.6.46`)

**Dispozitiv fizic măsurat:** `vivo X200 Ultra` (`1080 × 2376 px`, densitate efectivă `450 dpi`, `384 × 845 dp`, Android 17 / OriginOS 7).  
**Dovezi vizuale reale capturate de pe dispozitiv:**
- [03_dted_keyboard_open_portrait.png](evidence/keyboard-ux/03_dted_keyboard_open_portrait.png) — tastatură D&TED deschisă în portret (QWERTY + rând cifre + hint-uri diacritice `ă/ș/ț/î`)
- [04_dted_keyboard_after_typing.png](evidence/keyboard-ux/04_dted_keyboard_after_typing.png) — după tastarea reală `"Salut "` cu auto-majusculă și revenire automată la minuscule
- [05_dted_keyboard_symbols.png](evidence/keyboard-ux/05_dted_keyboard_symbols.png) — pagina de simboluri `123` (geometrie identică, 0 salt vertical)

---

## 1. Geometria efectivă măsurată pe `vivo X200 Ultra` (`384 × 845 dp`)

| Element | Dimensiune reală (`dp`) | Raport față de ecran | Verdict ergonomic |
|---|---:|---:|---|
| Lățime totală tastatură (Mod Normal) | `384 dp` (`1080 px`) | `100%` | `PASS` |
| Înălțime totală tastatură (cu rând cifre, fără bară sugestii/toolbar) | `~245 dp` (`~688 px`) | **`28,9%`** din `2376 px` | `PASS` (lasă `71%` din aplicație vizibil) |
| Înălțime rând litere (`row1–row4`, scale `100%`) | `44 dp` (portret) / **`32 dp` (landscape `0,74×`)** | — | `PASS` (adaptare automată landscape în `v0.6.46`) |
| Înălțime rând cifre / diacritice (`rowNumbers`, `rowDiacritics`) | `34 dp` (portret) / **`25 dp` (landscape)** | — | `PASS` |
| Lățime tastă literă (10 taste pe `row1`) | `~36,8 dp` (margin `2 dp` între taste) | — | `PASS` (fără suprapuneri) |
| Taste de acțiune (`Shift`, `Backspace`, `123`, `Enter`) | `1,45–1,6×` (`53–59 dp` lățime × `44 dp` înălțime) | — | `PASS` |
| Bara `Space` | `4,5×` (`~160 dp` × `44 dp`) | — | `PASS` (cu swipe cursor / limbă configurabil) |
| Zonă de siguranță jos (bara gesturi Android 15–17) | `paddingBottom = 8 dp + nav.bottom` | — | `PASS` (0 coliziuni cu bara de gesturi) |

---

## 2. Moduri ergonomice implementate și verificate

| Mod ergonomic | Implementare în `DtedInputMethodService` / `DtedPrefs` | Status |
|---|---|---|
| **Normal (Complet)** | `ViewMode.FULL`, lățime `100%` | `PASS` |
| **O singură mână (Stânga / Dreapta)** | `ViewMode.ONE_HANDED_LEFT` / `ONE_HANDED_RIGHT` (`82%` lățime, aliniat START/END) + preset rapid „O mână” | `PASS` |
| **Împărțit (Split)** | `ViewMode.SPLIT` (spațiu central `36 dp` între cele două jumătăți pe `row1–row3` și `rowNumbers`) | `PASS` |
| **Landscape** | `applyViewModeAndScale()` + `onConfigurationChanged()` scalează automat înălțimea cu `0,74×` + `onEvaluateFullscreenMode() = false` | `PASS` (`v0.6.46`) |
| **Redimensionare vectorială** | `seekScale` (`80%..135%`) persistent în `DtedPrefs`, aplicat live prin `OnSharedPreferenceChangeListener` | `PASS` |
| **Mod Flotant (drag liber pe ecran)** | Neimplementat încă (necesită fereastră IME flotantă dedicată) | `NOT IMPLEMENTED` (P3 backlog) |
| **4 Preseturi rapide** | `Simplă`, `Completă`, `O mână`, `Compactă` (dictarea `🎤` rămâne permanent accesibilă) | `PASS` |
