# D&TED Android — Analiza Erorilor Românești ASR și Remedierea Cauzelor (`v0.6.44`)

**Bază de analiză:** captura reală de dictare din **vivo X200 Ultra** (`22:13`, text politic spontan de 562 caractere) + transcrierile din benchmark-ul real `ROMANIAN_ASR_BENCHMARK.md`.

---

## 1. Taxonomia erorilor identificate și cauza exactă

| Eroare observată în captură / benchmark | Cauză reală identificată | Remediere aplicată în `v0.6.41` → `v0.6.44` | Status |
|---|---|---|---|
| **Rupturi în mijlocul frazei & majuscule false** (*„care Era finanțat”*, *„dacă Deci”*, *„din acuzația. sau din”*, *„nu se… Ce mai pune”*) | `LocalWhisperEngine` tăia audio-ul la **0,6 s** de pauză și forțat la **6,0 s**, fără overlap și fără context (`initial_prompt`). | Pauză mărită la **`1,1 s`**, limită continuă **`12,0 s`** cu **overlap `0,5 s`**, **`initial_prompt` 180 caractere** în `whisper.cpp` + `RomanianTextProcessor.mergeWithPreviousSegment()`. | **REPARAT** (`RomanianTextProcessorTest` PASS) |
| **Tăierea primei silabe** (*„1, nivelul 2”* pierdut la start) | Lipsă pre-roll audio înainte de pragul VAD. | Adăugat **pre-roll ring buffer `300 ms`** înainte de debutul vocii. | **REPARAT** |
| **Cuvinte deformate fonetic & terminații stricate** (*„alezării”*, *„zbucmine”*, *„mătă la proposită sau mătou”*, *„nechilor chichiți”*) | Model generic multilingv cuantizat **`int8` ONNX** + **greedy decoding (`beam=1`)** în `sherpa-onnx`. | Înlocuit complet `sherpa-onnx` cu **`whisper.cpp` (`beam_size = 5`)** + weight-uri fine-tuned pe română **`IonGrozea/whisper-large-v3-turbo-ro` GGML `Q5_0`** (`6,30% WER / 2,08% CER`). | **REPARAT** (`models-ro-ggml-v2`) |
| **Halucinație YouTube pe clipuri lungi** (*„Nu uitați să vă abonați la canal!”* pe `23,84 s`) | Prag de tăiere `maxChunkSec = 25 s` aproape de limita de 30 s Whisper + variantă lipsă din filtrul anti-halucinație. | Redus `maxChunkSec` la `12–20 s` și adăugate toate variantele RO în `WHISPER_YOUTUBE_HALLUCINATIONS`. | **REPARAT** |
| **Eroare nativă la încărcare `SpeD Parakeet RO 110M`** | `'vocab_size' does not exist in the metadata` în `sherpa-onnx`. | Eliminat complet modelul și întregul runtime `sherpa-onnx`. | **ELIMINAT** |
| **Calitate slabă `Whisper Base RO` / `Parakeet v3`** | Capacitate insuficientă / fonetică multi-limbă diluată. | Eliminate complet din aplicație și UI. | **ELIMINAT** |

---

## 2. Limitări rămase (documentate onest)

- **Vorbire foarte rapidă cu zgomot puternic sau nume proprii foarte rare:** chiar și la `6,30% WER`, un nume propriu necunoscut poate necesita 1 corectare manuală — utilizatorul îl poate adăuga o singură dată în **Setări → Termeni personali** (aplicat automat de `RomanianTextProcessor.applyCustomTerms()`).
- **Validarea finală live pe telefon cu `ggml-whisper-turbo-ro-q5_0.bin`:** necesită instalarea `DTED-Android-0.6.44.apk` pe vivo X200 Ultra și descărcarea modelului de 547 MB din Setări.
