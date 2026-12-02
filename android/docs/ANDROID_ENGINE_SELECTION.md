# D&TED Android — Decizia de Selecție și Eliminare a Motoarelor (`v0.6.42`)

**Dispozitiv de validare:** `vivo X200 Ultra` (`V2454DA`, `SM8750` Snapdragon 8 Elite, 16 GB RAM, OriginOS 7 / Android 17).  
**Regulă aplicată:** rămân în aplicație **exclusiv motoarele verificate, stabile și cu calitate bună în limba română**. Motoarele cu erori native sau calitate slabă pe română au fost **eliminate complet** din cod și UI.

---

## 1. Motoare păstrate în `v0.6.42`

| Motor | Runtime nativ | Mărime | Licență | Rol în D&TED Android |
|---|---|---:|---|---|
| **1. `Whisper Turbo Q5_0`** (`whisper-turbo-cpp-q5`) | **`whisper.cpp` ARM64 NEON+fp16+dotprod** (`libdted_whisper.so`) | `547 MB` | **MIT** | **Recomandat (implicit):** `beam_size=5` + context continuu (`initial_prompt`) între segmente, fără degradarea `int8` din ONNX. |
| **2. `BuzzASR Romanian Q5_0`** (`buzzasr-romanian-q5`) | **`whisper.cpp` ARM64 NEON+fp16+dotprod** (`libdted_whisper.so`) | `1031 MB` | Open-source (EMNLP 2026) | **Precizie maximă română:** Whisper Large-v3 fine-tuned dedicat pe română (3,12% CER), `beam_size=5` + `initial_prompt`. |
| **3. `Whisper Turbo ONNX`** (`whisper-turbo`) | `sherpa-onnx 2.0.3` | `563 MB` | **MIT** | Fallback stabil `sherpa-onnx` cu `maxChunkSec=12 s` + pre-roll 300 ms + overlap 0,5 s. |
| **4. `Parakeet TDT v3`** (`parakeet-tdt-v3`) | `sherpa-onnx 2.0.3` | `465 MB` | **CC-BY-4.0** | Ultra-rapid (~7× mai rapid, `RTF 0,041`), fără halucinații YouTube. |

---

## 2. Motoare ELIMINATE din aplicație (cu dovezi reale de pe `vivo X200 Ultra`)

| Motor eliminat | Motiv verificat pe telefon real | Status |
|---|---|---|
| **`SpeD Parakeet RO 110M ONNX`** (`AlinClaudiu/SpeD-ParakeetRo-110M-onnx`) | Eroare nativă confirmată în `logcat` pe vivo X200 Ultra: `offline-nemo-enc-dec-ctc-model.cc:Init:122 — 'vocab_size' does not exist in the metadata` (model exportat pentru `onnx-asr`, incompatibil cu `sherpa-onnx 2.0.3`). | **ELIMINAT complet** din `OfflineModelManager`, `LocalWhisperEngine`, `SettingsActivity` și UI. |
| **`Whisper Base RO`** (`sherpa-onnx-whisper-base`, int8) | Calitate inacceptabilă în limba română în benchmark-ul real pe vivo X200 Ultra (*„Nu vă nu vălu 2-3-4... rătcosuri le și rogile sunt resoluvate... Fărți-telea statuate”*). | **ELIMINAT complet** din `OfflineModelManager`, `SettingsActivity` și UI. |
| **`Jackrabbit 110M Romanian`** | Licență necomercială `CC-BY-NC-4.0`. | **EXCLUS** (neintegrat). |
| **`eek/whisper-turbo-ro-en`** (conversie automată CI) | Repo restricționat (`401 GatedRepoError` pe HuggingFace fără token de autentificare). | **EXCLUS din descărcarea automată** (poate fi importat local prin USB ca `.bin` GGML). |
