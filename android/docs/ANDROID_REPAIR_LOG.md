# D&TED Android — Jurnal de Remedieri (Repair Log)

**Arie:** exclusiv aplicația nativă Android (`android/`).  
**Interval acoperit:** `v0.6.31` → `v0.6.40`.

---

## 1. Remedieri critice ASR, cache, confidențialitate și telemetrie (`v0.6.38` → `v0.6.40`)

| ID | Componentă | Problemă identificată în audit | Remediere aplicată | Verificare |
|---|---|---|---|---|
| **ASR-01** | `LocalWhisperEngine.kt` (`SharedRecognizer`) | Cache-ul verifica doar `existingSpec?.id == resolved.spec.id`; schimbarea limbii (`RO`/`EN`/`FR`) sau a provider-ului (`CPU`/`NNAPI`) refolosea un recognizer vechi. | Introdus `RecognizerCacheKey(modelId, language, provider)` cu invalidare automată la orice schimbare. | `AsrCacheAndPrivacyAuditTest` (**PASS**) |
| **ASR-02** | `LocalWhisperEngine.kt` (Secțiunea 13.1) | `Log.i` scria textul dictat complet în `logcat` (`text='$text'`) atât la preview, cât și la decodarea finală. | Eliminat complet conținutul dictat din `logcat`; păstrate exclusiv metadate tehnice (`len`, `elapsed`, `model`, `provider`). | `AsrCacheAndPrivacyAuditTest.localWhisperEngineNeverLogsDictatedTextInLogcat` (**PASS**) |
| **ASR-03** | `LocalWhisperEngine.kt` & `SettingsActivity.kt` | `findAnyInstalled()` putea face fallback silențios la alt model fără notificare în UI; panoul de accelerare nu afișa telemetrie completă. | Adăugat `requestedModelId` / `didModelFallback` în `AcceleratorTelemetry`, avertizare explicită în `SettingsActivity` + panou complet de diagnostic hardware (Secțiunea 6.5: Motor, Model, Runtime, Backend, Hardware, Accelerator confirmat, Execuție, Fallback, Timp decode ultim/mediu, PSS MB, Stare termică). | `testDebugUnitTest` + verificare pe vivo V2454DA |
| **ASR-04** | `LocalWhisperEngine.kt` (`v0.6.31`) | Două instanțe concurente (`MainActivity` + IME) rulau 12 fire simultan și blocau microfonul. | Gardă globală singleton (`instanceLock` / `activeInstance`) + oprire în `MainActivity.onStop()`. | Verificat pe telefon real (`0` zombie engines) |
| **ASR-05** | `KeyboardLabActivity.kt` (`v0.6.40`) | Lipsea un harness reproductibil care să ruleze exact aceleași fișiere audio PCM 16 kHz pe toate cele 3 modele instalate pe telefon. | Adăugat mod benchmark determinist (`--ez run_asr_benchmark true`) care decodează fișiere `.wav` 16 kHz prin `whisper-turbo`, `parakeet-tdt-v3`, `whisper-base` × `CPU`/`NNAPI`, măsurând RAW vs. Post-procesat, `load_ms`, `decode_ms`, `RTF`, `PSS MB` și stare termică. | Executat pe vivo V2454DA (rezultate în `ROMANIAN_ASR_BENCHMARK.md`) |
| **ASR-06** | `LocalWhisperEngine.kt` & `RomanianTextProcessor.kt` (`v0.6.40`) | Benchmark-ul real pe `vivo V2454DA` a surprins o halucinație YouTube pe clipul lung de 23,84 s (`maxChunkSec = 25`) la `whisper-turbo` (*„Nu uitați să vă abonați la canal!”*), absentă pe segmentele de 8 s. | Redus `maxChunkSec` de la `25 s` la `12 s` (`minSearchSec = 8 s`) și adăugate variantele exacte `"nu uitati sa va abonati la canal"` în `WHISPER_YOUTUBE_HALLUCINATIONS`. | `OfflineEngineSupportTest` + `RomanianTextProcessorTest` (**PASS**) |
| **RO-05** | `LocalDictionary.kt` (`v0.6.40`) | Testul de acoperire flexionară pe `dict_ro.txt` a identificat că 9/18 forme flexionate uzuale (*frumoșilor, mergem, mergeau, vorbește, cunoașterii, adevărului, românești*) lipseau ca intrări explicite; `predictNextWord()` avea fallback cross-lingvistic. | Adăugat recunoscător morfologic O(1) `isValidRomanianInflection()` (sufixe nominale/verbale + alternanțe `ș/s`, `ț/t`, `șt/sc`) și eliminat fallback-ul cross-lingvistic din `predictNextWord()`. | `RomanianLinguisticAuditTest` (**PASS**, acoperire flexionară completă) |

---

## 2. Remedieri lingvistice: Dicționar, Ortografie, Predicție, Glide (`v0.6.34` → `v0.6.39`)

| ID | Componentă | Problemă identificată | Remediere aplicată | Verificare |
|---|---|---|---|---|
| **RO-01** | `LocalDictionary.kt` | Vocabular RO minuscul (~320 cuvinte). | Integrat `assets/dict_ro.txt` cu **172.716 cuvinte românești** (LibreOffice Hunspell `ro_RO`, NFC, 0 cedile, +523 KB comprimat, indecși `O(1)` încărcați asincron). | `RomanianLinguisticAuditTest` (**PASS**) |
| **RO-02** | `LocalDictionary.kt` | Poluare cu sugestii EN/FR în modul RO. | Izolare strictă pe limbă în `suggest()`. | `RomanianLinguisticAuditTest` (**PASS**) |
| **RO-03** | `LocalDictionary.kt` | Autocorectare agresivă pe perechi minime (*peste/pește*, *fata/față*, *masa/masă* etc.) și nume proprii. | Introdus `WordClass` + `RO_CONTEXTUAL_PROTECTED` + politică conservatoare `bestAutoCorrection()` + anulare `↩ original`. | `RomanianLinguisticAuditTest` (**PASS**) |
| **RO-04** | `LocalDictionary.kt` | Cuvintele învățate fără diacritice blocau forma cu diacritice. | Prioritizare formă corectă cu diacritice + `forgetWord()` la apăsare lungă pe sugestie. | `RomanianLinguisticAuditTest` (**PASS**) |
| **GL-01** | `GlideTypingEngine.kt` | Lipsă benchmark automat de acuratețe și latență pe română. | Adăugat `GlideTypingAuditTest`: **Top-1 = 96,6%** (28/29), **Top-3 = 100%**, **3,70 ms/cuvânt**. | `GlideTypingAuditTest` (**PASS**) |

---

## 3. Remedieri UI/UX și QA Android (`v0.6.32` → `v0.6.37`)

- **Diacritice rapide pe apăsare lungă + glisare** pe `A` (`ă, â`), `I` (`î`), `S` (`ș`), `T` (`ț`) + 5 preseturi ergonomice (`Simplă`, `Completă`, `O mână`, `Compactă`, `Personalizată`).
- **3 canale independente de feedback** (`FeedbackManager.kt`): Haptic (4 niveluri), Vizual (6 stiluri), Sonor (volum reglabil).
- **6 bug-uri UX remediate după auditul vizual pe 13 ecrane** (`v0.6.33`): iconițe status bar în Light Mode, insets `SettingsActivity`, aliniere bară acțiuni `MainActivity`, sub-opțiuni toolbar dezactivate vizual, acces rapid Setări în `Simplă`, spațiere Split pe rândul de cifre.
- **Suita QA end-to-end pe telefon real** (`scripts/dted_qa_suite.py` + `KeyboardLabActivity`): **19/19 PASS, 0 FAIL, 0 crash/ANR**, `P50 = 10 ms, P95 = 18 ms, P99 = 28 ms`.
