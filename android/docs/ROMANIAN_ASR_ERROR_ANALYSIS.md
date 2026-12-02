# D&TED Android — Analiza Erorilor Românești ASR și Remedierea Cauzelor (`v0.6.45`)

**Bază de analiză:** logcat real și benchmark pe **vivo X200 Ultra** (`v0.6.40` → `v0.6.44` → `v0.6.45`), inclusiv clipul audio românesc spontan de `23,84 s` (`ro_04_24s.wav`).

---

## 1. Taxonomia erorilor identificate, cauze și remedieri verificate

| Eroare observată pe telefon | Cauză tehnică reală | Remediere aplicată (`v0.6.41` → `v0.6.45`) | Rezultat verificat |
|---|---|---|---|
| **Blocaj / latență extremă (`22,9–25,9 s` pe propoziție, `46,8 s` pe `23,84 s`, `Session id mismatch` în IME)** | 4 cauze cumulative în `v0.6.44`: (1) `audio_ctx=0` coda 30 s fix; (2) `Q5_0` avea `0` kernel-uri ARM64 SDOT GEMM; (3) `beam=5` + `temperature_inc=0.2` + `flash_attn=true` CPU; (4) `interimPreview` bloca coada single-thread. | Trecere la **`Q4_0` (`12` kernel-uri ARM64 `q4_0_4x4` SDOT)**, **`audio_ctx` dinamic**, `flash_attn=false`, `temperature_inc=0.0f`, `beam=1`, eliminare `interimPreview` concurent. | **REPARAT & VALIDAT PE TELEFON:** `46.814 ms` → **`7.486 ms`** (`6,25×`), `4 s` → **`1.464 ms`** (`15,6×`), `RTF = 0,302×–0,366×`. |
| **Halucinație YouTube** (*„Nu uitați să vă abonați la canal!”*) | Model stock multilingv + chunk-uri aproape de limita de 30 s. | Weight-uri fine-tuned RO **`IonGrozea/whisper-large-v3-turbo-ro`** + `WHISPER_YOUTUBE_HALLUCINATIONS`. | **REPARAT & VALIDAT PE TELEFON:** 0 halucinații pe toate cele 4 durate (`4 s / 8 s / 12 s / 23,84 s`). |
| **Rupturi în mijlocul frazei & majuscule false** (*„care Era”*, *„dacă Deci”*) | Segmentare agresivă (`0,6 s`) fără overlap și fără `initial_prompt`. | Pre-roll `300 ms`, pauză `0,9 s`, overlap `0,5 s`, `initial_prompt` 180 caractere, `RomanianTextProcessor.mergeWithPreviousSegment()`. | **REPARAT** (`RomanianTextProcessorTest` PASS). |
| **Eroare `vocab_size` pe `SpeD Parakeet RO` & calitate slabă `Whisper Base` / `Parakeet v3`** | Metadata incompatibilă în `sherpa-onnx` și modele multilingve slabe pe română. | Eliminate complet (`sherpa-onnx`, `Whisper Base`, `Parakeet`, `SpeD`) — un singur motor ASR în APK. | **ELIMINAT** (APK redus de la `23,25 MB` la **`5,97 MB`**). |

---

## 2. Erori reziduale observate în transcrierea live `v0.6.45` (`ro_04_24s.wav`)

Transcrierea reală obținută pe **vivo X200 Ultra** (`7.486 ms`, `RTF 0,314×`):
> *„unu unu nivelul doi și nivelul trei cu atenție da să nu-ngreșești nimic și să verifici atent că toate rude cozurile și eroile sunt rezolvate și dacă sunt probleme de utilizator cvix în care dispareta statura nu e pusă bine nu se vede tot făr de stele statuate”*

Clasificarea erorilor rămase:
1. **Termeni englezești rostiți în flux românesc (code-switching):** *„root cause-urile”* → *„rude cozurile”*, *„UI/UX”* → *„cvix”* — limitare normală a unui model fine-tuned strict pe română; utilizatorul poate adăuga termenii tehnici în **Setări → Termeni personali** (`RomanianTextProcessor.applyCustomTerms()`).
2. **Vorbire foarte rapidă cu eliziuni / fuziune de cuvinte:** *„dispare tastatura”* → *„dispareta statura”*, *„fă testele”* → *„făr de stele”* — cauză fonetică pe segment rostit foarte rapid, ameliorabilă prin articulare normală sau rundă viitoare de LoRA pe corpus privat de vorbire spontană rapidă.
3. **Diacritice românești:** recunoscute consistent corect (*„și”*, *„atenție”*, *„să”*, *„că”*, *„dacă”*, *„pusă”*, *„nu-ngreșești”*).
