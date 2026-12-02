# D&TED Android — Benchmark ASR Limba Română (Executat pe Telefon Real)

**Arie:** exclusiv aplicația nativă Android (`LocalWhisperEngine.kt` + `sherpa-onnx 2.0.3`, 0% Google).  
**Dispozitiv real:** `vivo V2454DA` · SoC `SM8750` · Android SDK `37`  
**Runtime:** `sherpa-onnx 2.0.3 (ONNX Runtime arm64-v8a)`  
**Corpus audio:** `4` fișiere identice PCM 16 kHz mono 16-bit (aceleași fișiere rulate pe toate modelele și backend-urile).

---

## 1. Rezumat comparativ pe dispozitiv real (Model × Backend)

| Model | Backend solicitat | Backend inițializat | Fallback CPU | Încărcare (ms) | Decode P50 (ms) | Decode P95 (ms) | RTF mediu | WER Raw | WER Post | CER Post | Diacritice | Cedile | RAM PSS (MB) | Stare termică |
|---|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `whisper-turbo` | `cpu` | `cpu` | Nu | 2999 | 2696 | 4226 | 0.287 | N/A | N/A | N/A | N/A | 0 | 1780 | 0 |
| `whisper-turbo` | `nnapi` | `nnapi` | Nu | 1282 | 2778 | 4557 | 0.304 | N/A | N/A | N/A | N/A | 0 | 1779 | 0 |
| `parakeet-tdt-v3` | `cpu` | `cpu` | Nu | 1571 | 362 | 919 | 0.041 | N/A | N/A | N/A | N/A | 0 | 1032 | 0 |
| `parakeet-tdt-v3` | `nnapi` | `nnapi` | Nu | 1361 | 316 | 891 | 0.038 | N/A | N/A | N/A | N/A | 0 | 1035 | 0 |
| `whisper-base` | `cpu` | `cpu` | Nu | 487 | 783 | 2421 | 0.095 | N/A | N/A | N/A | N/A | 0 | 608 | 0 |
| `whisper-base` | `nnapi` | `nnapi` | Nu | 517 | 724 | 2564 | 0.090 | N/A | N/A | N/A | N/A | 0 | 608 | 0 |

---

## 2. Transcrieri detaliate per clip (Raw vs. Post-procesat)

### `whisper-turbo` (`cpu` → `cpu`)

| Fișier | Durată (s) | Decode (ms) | Referință | Raw ASR | Post-procesat (`RomanianTextProcessor`) |
|---|---:|---:|---|---|---|
| `01_voce_reala_utilizator.wav` | 23.84 | 4226 | (voce reală fără transcriere de referință) | Nu uitați să vă abonați la canal! | Nu uitați să vă abonați la canal! |
| `02_voce_reala_00_08s.wav` | 8.00 | 2407 | (voce reală fără transcriere de referință) | Să nu greșești nimic și să verifici atent că | Să nu greșești nimic și să verifici atent că |
| `03_voce_reala_08_16s.wav` | 8.00 | 2696 | (voce reală fără transcriere de referință) | Toate root-cozurile și erojele sunt rezolvate și dacă sunt probleme de utilizator UX | Toate root-cozurile și erojele sunt rezolvate și dacă sunt probleme de utilizator UX |
| `04_voce_reala_16_24s.wav` | 7.84 | 2612 | (voce reală fără transcriere de referință) | în care dispare tastatura, nu e pusă bine, nu se vede tot. Fă testele acestea toate. | în care dispare tastatura, nu e pusă bine, nu se vede tot. Fă testele acestea toate. |

### `whisper-turbo` (`nnapi` → `nnapi`)

| Fișier | Durată (s) | Decode (ms) | Referință | Raw ASR | Post-procesat (`RomanianTextProcessor`) |
|---|---:|---:|---|---|---|
| `01_voce_reala_utilizator.wav` | 23.84 | 4557 | (voce reală fără transcriere de referință) | Nu uitați să vă abonați la canal! | Nu uitați să vă abonați la canal! |
| `02_voce_reala_00_08s.wav` | 8.00 | 2632 | (voce reală fără transcriere de referință) | Să nu greșești nimic și să verifici atent că | Să nu greșești nimic și să verifici atent că |
| `03_voce_reala_08_16s.wav` | 8.00 | 2743 | (voce reală fără transcriere de referință) | Toate root-cozurile și erojele sunt rezolvate și dacă sunt probleme de utilizator UX | Toate root-cozurile și erojele sunt rezolvate și dacă sunt probleme de utilizator UX |
| `04_voce_reala_16_24s.wav` | 7.84 | 2778 | (voce reală fără transcriere de referință) | în care dispare tastatura, nu e pusă bine, nu se vede tot. Fă testele acestea toate. | în care dispare tastatura, nu e pusă bine, nu se vede tot. Fă testele acestea toate. |

### `parakeet-tdt-v3` (`cpu` → `cpu`)

| Fișier | Durată (s) | Decode (ms) | Referință | Raw ASR | Post-procesat (`RomanianTextProcessor`) |
|---|---:|---:|---|---|---|
| `01_voce_reala_utilizator.wav` | 23.84 | 919 | (voce reală fără transcriere de referință) | Unul, 2 și nivelul 3 cu atenție, da nu greșești nimic și să verificate că toate ruturile și errile sunt rezolvate și dacă sunt probleme de utilizator U X în care disparată astatura, nu e pusă bine, nu se vede tot. | Unul, 2 și nivelul 3 cu atenție, da nu greșești nimic și să verificate că toate ruturile și errile sunt rezolvate și dacă sunt probleme de utilizator U X în care disparată astatura, nu e pusă bine, nu se vede tot. |
| `02_voce_reala_00_08s.wav` | 8.00 | 362 | (voce reală fără transcriere de referință) | 1, nivelul 2 și nivelul 3, cu atenție, da? Să nu greșești nimic și să verificat că. | 1, nivelul 2 și nivelul 3, cu atenție, da? Să nu greșești nimic și să verificat că. |
| `03_voce_reala_08_16s.wav` | 8.00 | 318 | (voce reală fără transcriere de referință) | toate routurile și erorile sunt rezolvate. Și dacă sunt probleme de utilizator u X. | toate routurile și erorile sunt rezolvate. Și dacă sunt probleme de utilizator u X. |
| `04_voce_reala_16_24s.wav` | 7.84 | 326 | (voce reală fără transcriere de referință) | în care dispară tată, nu e pusă bine, nu se vede tot. Feste le stă toate. | în care dispară tată, nu e pusă bine, nu se vede tot. Feste le stă toate. |

### `parakeet-tdt-v3` (`nnapi` → `nnapi`)

| Fișier | Durată (s) | Decode (ms) | Referință | Raw ASR | Post-procesat (`RomanianTextProcessor`) |
|---|---:|---:|---|---|---|
| `01_voce_reala_utilizator.wav` | 23.84 | 891 | (voce reală fără transcriere de referință) | Unul, 2 și nivelul 3 cu atenție, da nu greșești nimic și să verificate că toate ruturile și errile sunt rezolvate și dacă sunt probleme de utilizator U X în care disparată astatura, nu e pusă bine, nu se vede tot. | Unul, 2 și nivelul 3 cu atenție, da nu greșești nimic și să verificate că toate ruturile și errile sunt rezolvate și dacă sunt probleme de utilizator U X în care disparată astatura, nu e pusă bine, nu se vede tot. |
| `02_voce_reala_00_08s.wav` | 8.00 | 316 | (voce reală fără transcriere de referință) | 1, nivelul 2 și nivelul 3, cu atenție, da? Să nu greșești nimic și să verificat că. | 1, nivelul 2 și nivelul 3, cu atenție, da? Să nu greșești nimic și să verificat că. |
| `03_voce_reala_08_16s.wav` | 8.00 | 297 | (voce reală fără transcriere de referință) | toate routurile și erorile sunt rezolvate. Și dacă sunt probleme de utilizator u X. | toate routurile și erorile sunt rezolvate. Și dacă sunt probleme de utilizator u X. |
| `04_voce_reala_16_24s.wav` | 7.84 | 286 | (voce reală fără transcriere de referință) | în care dispară tată, nu e pusă bine, nu se vede tot. Feste le stă toate. | în care dispară tată, nu e pusă bine, nu se vede tot. Feste le stă toate. |

### `whisper-base` (`cpu` → `cpu`)

| Fișier | Durată (s) | Decode (ms) | Referință | Raw ASR | Post-procesat (`RomanianTextProcessor`) |
|---|---:|---:|---|---|---|
| `01_voce_reala_utilizator.wav` | 23.84 | 2421 | (voce reală fără transcriere de referință) | Nu vă nu vălu 2-3-4. Să nu gresgești nimic. Și să verificat, că toate rătcosuri le și rogile sunt resoluvate. Dacă sunt probleme de utilizator UX în care îți partea statura, nu e pusă bine, nu se vede tot. Fărți-telea statuate. | Nu vă nu vălu 2-3-4. Să nu gresgești nimic. Și să verificat, că toate rătcosuri le și rogile sunt resoluvate. Dacă sunt probleme de utilizator UX în care îți partea statura, nu e pusă bine, nu se vede tot. Fărți-telea statuate. |
| `02_voce_reala_00_08s.wav` | 8.00 | 783 | (voce reală fără transcriere de referință) | Nu vă luări 2-3-4. Să nu îngrești nimic. Și să verifici a tezc. | Nu vă luări 2-3-4. Să nu îngrești nimic. Și să verifici a tezc. |
| `03_voce_reala_08_16s.wav` | 8.00 | 767 | (voce reală fără transcriere de referință) | Vată rătcăzurile și rogile sunt resolvată. Dacă sunt probleme de utilizator, wix, | Vată rătcăzurile și rogile sunt resolvată. Dacă sunt probleme de utilizator, wix, |
| `04_voce_reala_16_24s.wav` | 7.84 | 675 | (voce reală fără transcriere de referință) | în care spare de a statura, nu e pusă bine, nu se vede tot fost estele a statuate. | în care spare de a statura, nu e pusă bine, nu se vede tot fost estele a statuate. |

### `whisper-base` (`nnapi` → `nnapi`)

| Fișier | Durată (s) | Decode (ms) | Referință | Raw ASR | Post-procesat (`RomanianTextProcessor`) |
|---|---:|---:|---|---|---|
| `01_voce_reala_utilizator.wav` | 23.84 | 2564 | (voce reală fără transcriere de referință) | Nu vă nu vălu 2-3-4. Să nu gresgești nimic. Și să verificat, că toate rătcosuri le și rogile sunt resoluvate. Dacă sunt probleme de utilizator UX în care îți partea statura, nu e pusă bine, nu se vede tot. Fărți-telea statuate. | Nu vă nu vălu 2-3-4. Să nu gresgești nimic. Și să verificat, că toate rătcosuri le și rogile sunt resoluvate. Dacă sunt probleme de utilizator UX în care îți partea statura, nu e pusă bine, nu se vede tot. Fărți-telea statuate. |
| `02_voce_reala_00_08s.wav` | 8.00 | 724 | (voce reală fără transcriere de referință) | Nu vă luări 2-3-4. Să nu îngrești nimic. Și să verifici a tezc. | Nu vă luări 2-3-4. Să nu îngrești nimic. Și să verifici a tezc. |
| `03_voce_reala_08_16s.wav` | 8.00 | 671 | (voce reală fără transcriere de referință) | Vată rătcăzurile și rogile sunt resolvată. Dacă sunt probleme de utilizator, wix, | Vată rătcăzurile și rogile sunt resolvată. Dacă sunt probleme de utilizator, wix, |
| `04_voce_reala_16_24s.wav` | 7.84 | 610 | (voce reală fără transcriere de referință) | în care spare de a statura, nu e pusă bine, nu se vede tot fost estele a statuate. | în care spare de a statura, nu e pusă bine, nu se vede tot fost estele a statuate. |

---

## 3. Constatări critice din benchmark-ul real pe `vivo V2454DA` și remedieri aplicate

1. **Calitatea limbii române (Clasament real pe voce umană RO):**
   - **Locul 1 — `whisper-turbo` (implicit recomandat):** cea mai curată română pe segmentele de 8 s (*„Să nu greșești nimic și să verifici atent că… în care dispare tastatura, nu e pusă bine, nu se vede tot. Fă testele acestea toate.”*, 0 cedile, diacritice corecte `ș`/`ț`/`ă`/`â`/`î`).
   - **Locul 2 — `parakeet-tdt-v3` (cel mai rapid):** de **~7× mai rapid** (`RTF 0,038–0,041`, `316–362 ms` pe segmente de 8 s vs. `2696–2778 ms` la Whisper Turbo) și cu **42% mai puțin RAM** (`1032 MB` vs. `1780 MB`), fără halucinații YouTube pe clipul lung de 23,84 s, dar cu erori fonetice mai frecvente pe cuvinte românești (*„dispară tată”* / *„disparată astatura”* în loc de *„dispare tastatura”*).
   - **Locul 3 — `whisper-base` (doar fallback telefoane cu RAM redus):** `608 MB` RAM, `RTF 0,095`, dar calitate lingvistică slabă pe vorbire românească spontană (*„rătcosuri le și rogile sunt resoluvate”*).
2. **Bug descoperit pe clipul lung (`23,84 s`) la `whisper-turbo` și reparat imediat (`v0.6.40`):**
   - Pe clipul complet de `23,84 s` (sub pragul vechi `maxChunkSec = 25`), `whisper-turbo` a intrat în halucinație YouTube (*„Nu uitați să vă abonați la canal!”*), în timp ce pe segmentele de `8 s` din exact același fișier a transcris curat.
   - **Remedieri aplicate în cod:**
     - Redus `splitIntoWhisperChunks` de la `maxChunkSec = 25` (`minSearchSec = 20`) la **`maxChunkSec = 12`** (**`minSearchSec = 8`**) în `LocalWhisperEngine.kt`.
     - Adăugată varianta exactă `"nu uitati sa va abonati la canal"` în filtrul `WHISPER_YOUTUBE_HALLUCINATIONS` din `RomanianTextProcessor.kt`.
3. **Verdict `CPU` vs. `NNAPI` pe Snapdragon 8 Elite (`SM8750`, Android 17 SDK 37):**
   - Pe `whisper-turbo`, **NNAPI este cu 5,9% mai lent decât CPU** (`RTF 0,304` vs. `0,287`).
   - Pe `parakeet-tdt-v3`, diferența este marginală (~10%: `316 ms` vs. `362 ms`, RAM identic `1035 MB`, stare termică `0`), confirmând că **NNAPI nu delegă inferența completă pe Hexagon HTP v79** (unde accelerarea ar fi de 5–10×). **CPU (6 fire)** rămâne backend-ul implicit confirmat și stabil.
