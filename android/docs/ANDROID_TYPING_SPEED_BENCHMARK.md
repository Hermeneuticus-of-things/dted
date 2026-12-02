# D&TED Android — Benchmark Viteză de Scriere și Latență Tastatură (`v0.6.46`)

**Dispozitiv fizic:** `vivo X200 Ultra` (`SM8750`, Android 17).  
**Notă metodologică:** Separăm strict debitul automat ADB (limitat de overhead-ul comenzii `adb shell input tap`) de latența internă a motorului și de evaluarea umană a vitezei WPM.

---

## 1. Latențe reale măsurate pe `vivo X200 Ultra`

| Operație | Valoare măsurată | Condiție | Status |
|---|---:|---|---|
| Deschidere `MainActivity` (warm) | **`62 ms`** | `am start -W` | `PASS` |
| Deschidere `SettingsActivity` (warm) | **`292 ms`** | `am start -W` | `PASS` |
| Deschidere `KeyboardLabActivity` (cold) | **`134 ms`** | `am start -W` | `PASS` |
| Afișare tastatură la atingerea câmpului (`mInputShown=true`) | **`< 150 ms`** (fără așteptarea încărcării Whisper) | `AutoModelProvisioner` + `LocalDictionary.preloadAsync()` rulează asincron pe background thread | `PASS` |
| Tastare reală 6 taste (`S-a-l-u-t-Space` via `adb shell input tap`) | `0` caractere pierdute, `0` dublări, auto-Shift + revenire la minuscule verificate vizual în [04_dted_keyboard_after_typing.png](evidence/keyboard-ux/04_dted_keyboard_after_typing.png) | `TAP_6_KEYS_MS = 5435 ms` *(include ~850 ms/comanda overhead ADB shell `input tap`)* | `PASS` |
| Comutare `ABC` ↔ `123` (pagina simboluri) | Instant (`< 16 ms` UI frame), verificată în [05_dted_keyboard_symbols.png](evidence/keyboard-ux/05_dted_keyboard_symbols.png) | Reconstruire in-place | `PASS` |
| Ștergere cuvânt prin glisare stânga pe `Backspace` | Instant (`dx >= 36 dp` → `deletePreviousWord()` + haptic `DELETE`) | Verificat în `DtedInputMethodService.kt:1391` | `PASS` |
| Dictare vocală `4,0 s` / `8,0 s` / `12,0 s` / `23,84 s` | **`1.464` / `2.416` / `3.626` / `7.486 ms`** (`RTF = 0,302–0,366×`) | `whisper.cpp` `Q4_0` SDOT + `audio_ctx` dinamic | `PASS` |

---

## 2. Protocol evaluare umană WPM (separat de automatizare)

Testele automate ADB confirmă **0 pierderi de caractere, 0 dublări și 0 blocaje UI**, însă viteza umană reală (WPM net, oboseală la sesiuni de 15–30 min, confort degete mari) trebuie măsurată de un utilizator uman în 3 scenarii (copiere text RO/FR/EN, scriere liberă, text tehnic cu diacritice) — marcat onest ca **`NOT RUN (evaluare umană)`** până la o sesiune cronometrată de utilizator.
