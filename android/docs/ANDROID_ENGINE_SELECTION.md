# D&TED Android — Selecția Motorului Vocal Unic & Curățarea Proiectului (`v0.6.43`)

**Dispozitiv de validare:** `vivo X200 Ultra` (`V2454DA`, `SM8750` Snapdragon 8 Elite, 16 GB RAM, OriginOS 7 / Android 17).  
**Regulă finală aplicată:** **un singur motor vocal** în aplicație, fără catalog de modele vechi și fără dependențe ONNX inutile.

---

## 1. Motorul vocal unic ales (păstrat în `v0.6.43`)

| Parametru | Valoare finală confirmată |
|---|---|
| **Motor vocal unic** | **`Whisper Turbo Q5_0`** (`ggml-large-v3-turbo-q5_0.bin`, `547 MB`, licență **MIT**) |
| **Runtime nativ unic** | **`whisper.cpp` v1.7.5** (`lib/arm64-v8a/libdted_whisper.so`, compilat cu `-O3 -march=armv8.2-a+fp16+dotprod`) |
| **Decodare & context** | **`beam_size = 5`** + **context continuu (`initial_prompt`)** din ultimele 180 caractere dictate + `language = "ro"` fixat |
| **Segmentare audio** | Pre-roll `300 ms`, pauză reală `1,1 s`, fereastră `12 s` cu overlap `0,5 s` + `mergeWithPreviousSegment` (fără majuscule/dubluri false) |
| **Backend confirmat** | **CPU Qualcomm Oryon V2 (6 fire ARM64 NEON)** — stabil, determinist, zero fallback NNAPI |
| **Dimensiune APK (înainte → după curățare)** | **`23,25 MB` (`v0.6.42`) → `9,16 MB` (`v0.6.43`) — reducere de 60,6%!** |
| **Biblioteci native incluse în APK** | Exclusiv `lib/arm64-v8a/libdted_whisper.so` (0% Google, 0% ONNX) |

---

## 2. Motoare și dependențe ELIMINATE complet din cod, Gradle, UI și APK

| Element eliminat | Motiv verificat pe `vivo X200 Ultra` |
|---|---|
| **`sherpa-onnx-2.0.3.aar` (`libonnxruntime.so`, `libsherpa-onnx-*.so`)** | +14 MB în APK, doar greedy decoding (`beam=1`), fără `initial_prompt`, cuantizare `int8` cu degradare pe română. |
| **`org.apache.commons:commons-compress`** | Inutilă după eliminarea arhivelor `.tar.bz2`. |
| **`Whisper Turbo ONNX` (`int8`)** | Înlocuit superior de `Whisper Turbo Q5_0` prin `whisper.cpp` (`beam=5` + context). |
| **`Parakeet TDT v3` (`int8` multi-limbă)** | Erori fonetice pe română (*„dispară tată”*, *„disparată astatura”*) și risc de salt în EN. |
| **`Whisper Base RO` (`int8`)** | Calitate inacceptabilă pe română vorbită (*„Nu vă nu vălu 2-3-4… rătcosuri le și rogile sunt resoluvate”*). |
| **`SpeD Parakeet RO 110M ONNX`** | Eroare nativă în `sherpa-onnx` (`'vocab_size' does not exist in the metadata`). |
| **`BuzzASR Romanian Q5_0` (1031 MB)** | Eliminat din UI pentru a păstra un singur model rapid și curat (orice `.bin` GGML rămâne importabil manual prin USB dacă se dorește testare). |
| **Curățare automată pe telefon** | `OfflineModelManager.cleanupLegacyModels()` șterge automat directoarele vechi din `filesDir/models/` la instalarea modelului unic. |
