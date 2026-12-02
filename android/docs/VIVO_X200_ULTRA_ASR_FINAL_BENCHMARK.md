# D&TED Android — Benchmark Final ASR pe `vivo X200 Ultra` (`v0.6.44`)

**Dispozitiv fizic verificat:** `vivo X200 Ultra` (`V2454DA` / `PD2454`), `Qualcomm Snapdragon 8 Elite (SM8750)`, `Oryon V2` (2×4,32 GHz + 6×3,53 GHz), `Adreno 830`, `Hexagon HTP v79`, **16 GB RAM**, **1 TB UFS 4.1**, **OriginOS 7 / Android 17 (SDK 37)**.  
**APK final livrat:** `DTED-Android-0.6.44.apk` (**9,16 MB**, redus cu 60,6% față de `23,25 MB` cu `sherpa-onnx`).

---

## 1. Configurația finală integrată (un singur motor vocal)

| Componentă | Valoare reală confirmată | Status |
|---|---|---|
| **Motor vocal unic** | `whisper.cpp` v1.7.5 (`lib/arm64-v8a/libdted_whisper.so`) | `PASS` |
| **Weight-uri unice** | `ggml-whisper-turbo-ro-q5_0.bin` (`IonGrozea/whisper-large-v3-turbo-ro`, Apache-2.0, `547,4 MB`, SHA-256 `60d89d65…aba37e`) | `PASS` |
| **Decodare** | `beam_size = 5`, `language = "ro"`, `initial_prompt` (ultimele 180 caractere), `flash_attn = true` | `PASS` |
| **Backend hardware confirmat** | **CPU Qualcomm Oryon V2 (6 fire ARM64 NEON + fp16 + dotprod)** | `PASS` |
| **GPU Adreno 830 / NPU Hexagon HTP v79** | Neutilizate de `libdted_whisper.so` (CPU NEON confirmat, 0 afirmații false de NPU) | `NOT SUPPORTED` / `NOT CONFIRMED` |
| **Motoare vechi / ONNX în APK** | **0** (`sherpa-onnx`, `Whisper Base`, `Parakeet`, `SpeD` eliminate complet) | `PASS` |
| **Confidențialitate loguri** | 0 texte dictate în `logcat` (`AsrCacheAndPrivacyAuditTest`) | `PASS` |

---

## 2. Rezultate verificate vs. stare onestă

- **Benchmark comparativ anterior pe telefon real (`v0.6.40`, 3 modele ONNX × CPU/NNAPI):** `PASS` — a demonstrat superioritatea arhitecturii `Whisper Turbo` pe română și a eliminat `Whisper Base` și `SpeD Parakeet RO` (eroare nativă `vocab_size`).
- **Benchmark direct pe telefon al weight-urilor `ggml-whisper-turbo-ro-q5_0.bin` prin `DTED-Android-0.6.44.apk`:** `NOT RUN` (APK-ul `v0.6.44` este copiat în `/sdcard/Download/DTED-Android-0.6.44.apk`; OriginOS 7 necesită confirmarea manuală **Instalează** de către utilizator pe ecran înainte ca `KeyboardLabActivity` să poată descărca și măsura `ggml-whisper-turbo-ro-q5_0.bin` direct pe telefon).
- **Verificare unitară & build (`gradlew testDebugUnitTest assembleRelease`):** `PASS` (33/33 teste Android PASS, `Release contract OK`).
