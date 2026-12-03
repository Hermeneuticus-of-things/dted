# D&TED Android — Raport Final de Acceptare (`v0.6.47`)

**Dispozitiv fizic principal:** `vivo X200 Ultra` (`V2454DA` / `PD2454`, Qualcomm Snapdragon 8 Elite `SM8750`, 16 GB RAM, 1 TB UFS 4.1, OriginOS 7 / Android 17 SDK 37).  
**Motor ASR unic:** `whisper.cpp` v1.7.5 (`libdted_whisper.so` `2,08 MB`, ARM64 NEON + FP16 + DOTPROD).  
**Model vocal unic:** `ggml-whisper-turbo-ro-q4_0.bin` (`IonGrozea/whisper-large-v3-turbo-ro`, Apache-2.0, `474 MB`, SHA-256 `55ad00eec976a44e52b2fbdb95552373745ddb0a29172f65b1167335db2542ee`), descărcat automat de pe GitHub `Hermeneuticus-of-things/dted` (`models-ro-ggml-v2`).  
**Suite automate Android:** **40/40 PASS** (`gradlew testDebugUnitTest`), **6/6** job-uri CI verzi (`ubuntu-latest`, `windows-latest`, `android-build`), `Release contract OK`.

---

## 1. Matricea criteriilor finale de acceptare (Secțiunea 32)

| Categorie | Criteriu | Status onest | Dovadă verificabilă |
|---|---|---|---|
| **32.1 Tastare** | Introducere corectă, 0 pierderi, 0 dublări, diacritice `ă/â/î/ș/ț`, Backspace grapheme-safe (UTF-16/emoji) & swipe cuvânt, Space cursor swipe | **`PASS`** | Capturi reale `03`/`04`/`05` pe vivo X200 Ultra + `KeyboardStateTest` + `deleteOneChar` `BreakIterator` (`v0.6.47`) |
| **32.2 Corectare & Predicție** | Protecția celor 20 perechi confuzabile RO + 14 termeni tehnici, morfologie O(1), undo autocorectare `↩`, dicționar personal | **`PASS`** | `RomanianLinguisticAuditTest` + `SmartKeyboardFeaturesTest` |
| **32.3 Glide Typing** | Recunoaștere locală cu traseu vectorial, fără conflicte cu tastarea normală | **`PASS`** | `GlideTypingAuditTest` + `GLIDE_TYPING_BENCHMARK.md` |
| **32.4 Dictare & Backend** | Motor unic `whisper.cpp` `Q4_0 SDOT`, `load_ms = 401 ms`, `4 s → 1.464 ms` (`15,6×` mai rapid), `23,84 s → 7.486 ms` (`RTF 0,314×`), 0 halucinații YouTube, protecție P0 bucle de repetiție | **`PASS`** | Benchmark JSON real vivo X200 Ultra (`VIVO_X200_ULTRA_ASR_FINAL_BENCHMARK.md`, `ANDROID_BACKEND_EXECUTION_PROOF.md`) |
| **32.4 Accelerare NPU / GPU** | Utilizare demonstrată a NPU Hexagon HTP v79 sau GPU Adreno 830 | **`UNCONFIRMED` / `NOT SUPPORTED`** | `libdted_whisper.so` rulează 100% confirmat pe CPU Oryon V2 (`RTF 0,30–0,37×`); 0 afirmații false de NPU/GPU |
| **32.5 Interfață & Ergonomie** | Lizibilitate, bară sugestii stabilă, moduri Normal / O mână / Split / Landscape (`0,74×`) / Resize `80–135%`, 4 preseturi, activare implicită universală + auto-update GitHub | **`PASS`** | `ANDROID_KEYBOARD_UX_ERGONOMICS_AUDIT.md` + capturi reale `02`–`05` |
| **32.6 Editare & Compatibilitate Android** | 10 tipuri câmpuri Android, `directBootAware`, `isAsciiCapable`, `supportsSwitchingToNextInputMethod`, Edge-to-Edge Android 15–17 | **`PASS`** | `ANDROID_INPUT_COMPATIBILITY_MATRIX.md` + `ANDROID_KEYBOARD_EDITING_AUDIT.md` + `ImeSetupHelperTest` |
| **32.7 Stabilitate & Confidențialitate** | `0` crash-uri (`ZERO_CRASHES_IN_CRASH_BUFFER`), `PSS = 855 MB`, `ThermalStatus = 0` (`37,6°C`), `0` text privat în `logcat`, 100% offline | **`PASS`** | `ANDROID_PERFORMANCE_STABILITY_REPORT.md` + `ANDROID_PRIVACY_SECURITY_AUDIT.md` |
| **32.8 Comparație Gboard / SwiftKey** | Comparație măsurată pe același dispozitiv | **`BLOCKED`** | Gboard și SwiftKey nu sunt instalate pe acest `vivo X200 Ultra` OriginOS 7 (`ime list -s` confirmă doar D&TED și vivo stock IME) |
| **Evaluare umană WPM & TalkBack live** | Sesiune cronometrată de tastare umană 15–30 min + test live TalkBack | **`NOT RUN`** | Necesită utilizator uman pe telefon |

---

## 2. Probleme critice remediate pe parcursul campaniei (`v0.6.40` → `v0.6.47`)
1. **P0 — Latență extremă `22,9–46,8 s` în `v0.6.44`:** reparat prin trecerea la `Q4_0` (`12` kernel-uri ARM64 SDOT vs `0` la `Q5_0`), `audio_ctx` dinamic, `flash_attn=false`, `beam=1`, eliminarea `interimPreview` concurent (`15,6×` mai rapid pe `4 s`).
2. **P0 — Bucle de halucinație Whisper pe microfon (`v0.6.45`):** reparat în `v0.6.46` (`temperature_inc=0.2f`, `no_speech_thold=0.6f`, `max_tokens` dinamic, `PHRASE_REPEAT_REGEX` Unicode RO, protecție `initial_prompt`).
3. **P0 — Ștergere coruptă UTF-16 pentru emoji/surrogate pairs:** reparat în `v0.6.47` cu `BreakIterator.getCharacterInstance()`.
4. **P1 — Motoare vechi/stricate (`sherpa-onnx`, `SpeD Parakeet RO`, `Whisper Base`) & APK `23,25 MB`:** eliminate complet; APK redus la **`5,98 MB`** (`-74%`).
5. **P1 — Compatibilitate universală tastatură implicită Android + descărcare automată model + auto-updater APK:** implementate complet (`ImeSetupHelper`, `AutoModelProvisioner`, `AndroidAppUpdater`, `directBootAware`, `isAsciiCapable`, Edge-to-Edge, Landscape `0,74×`, TalkBack complet).
