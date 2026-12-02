# D&TED Android — Optimizarea Weight-urilor Modelului ASR Unic pentru Limba Română (`v0.6.45`)

**Motor vocal unic:** `whisper.cpp` v1.7.5 (`lib/arm64-v8a/libdted_whisper.so`, `2,08 MB` strip-uit, ARM64 NEON + fp16 + dotprod).  
**Arhitectură model:** `openai/whisper-large-v3-turbo` (809M parametri, encoder 32 straturi + decoder 4 straturi, 128 benzi mel, tokenizer BPE multilingv 51.866 tokeni).  
**Dispozitiv fizic validat:** `vivo X200 Ultra` (`V2454DA`, Qualcomm Snapdragon 8 Elite `SM8750`, 16 GB RAM, OriginOS 7 / Android 17 SDK 37).  
**APK final:** `DTED-Android-0.6.45.apk` (`5,97 MB` / `6.264.911 B`, SHA-256 `3f398da56a35609ec848616e97a688f6379ca16932195abbc0f943c61165bdec`).

---

## 1. Comparație Weight-uri și Cuantizare (`models-ro-ggml-v2`)

| Versiune weight-uri | Sursă & Licență | Format & Cuantizare | Dimensiune | SHA-256 (verificat) | Kernel-uri ARM64 SDOT GEMM | Latență reală `23,84 s` pe vivo X200 Ultra |
|---|---|---|---:|---|---:|---:|
| **Baseline stock multilingv** | `openai/whisper-large-v3-turbo` (MIT) | ONNX `int8` / GGML `Q5_0` | `547,4 MB` | *(referință `ggerganov/whisper.cpp`)* | 0 (Q5_0) | `46.814 ms` (`RTF 1,964×`) + halucinații YouTube |
| **Optimizat RO v2 — `Q5_0` (`v0.6.44`)** | `IonGrozea/whisper-large-v3-turbo-ro` (**Apache-2.0**, `6,30% WER / 2,08% CER` pe 2.000 mostre RO) | GGML `Q5_0` (`ggml-whisper-turbo-ro-q5_0.bin`) | `574.041.195 B` (`547,4 MB`) | `60d89d65f92a3bb75ab06ce070faa860e7a585df9f5df7600ff4236ae6aba37e` | **0** (`ggml_gemv_q5_0 = 0`) | `46.814 ms` (`RTF 1,964×`) |
| **Optimizat RO v2 — `Q4_0` (ACTIV ÎN `v0.6.45`)** | **`IonGrozea/whisper-large-v3-turbo-ro`** (**Apache-2.0**, fine-tuned RO) | **GGML `Q4_0`** (`ggml-whisper-turbo-ro-q4_0.bin`) | **`474 MB`** | `55ad00eec976a44e52b2fbdb95552373745ddb0a29172f65b1167335db2542ee` | **12** (`6× ggml_gemv_q4_0` + `6× ggml_gemm_q4_0` + `q4_0_4x4`) | **`7.486 ms` (`RTF 0,314×` — 6,25× mai rapid!)** |
| **Optimizat RO v2 — `Q8_0` (arhivă referință)** | `IonGrozea/whisper-large-v3-turbo-ro` (**Apache-2.0**) | GGML `Q8_0` (`ggml-whisper-turbo-ro-q8_0.bin`) | `874.188.075 B` (`833,7 MB`) | `b6cfccfe7188560950d70c91ea163ffbba90a2f2fcbd75b3dce72f89e6b153c5` | 3 (`vec_dot_q8_0`) | *(arhivă referință)* |
| **Bibliotecă nativă `libdted_whisper.so`** | `ggml-org/whisper.cpp` v1.7.5 + `whisper_jni.cpp` | `arm64-v8a` (`-O3 -march=armv8.2-a+fp16+dotprod`, strip-uit `llvm-strip`) | **`2.178.760 B` (`2,08 MB`)** | `69fba741192d840d98edd28ddca446866b65f710db75646dab0d7ed5e56d2de0` | NEON + FP16 + DOTPROD | **`1.464 ms` pe `4,0 s` (`15,6×` mai rapid)** |

---

## 2. Separarea contribuțiilor (măsurate separat)

1. **Weight-uri fine-tuned pe română (`IonGrozea/whisper-large-v3-turbo-ro`, Apache-2.0):** elimină halucinațiile YouTube pe clipul real de `23,84 s` și scade WER-ul românesc de la `~11–12%` (stock) la `6,30% WER / 2,08% CER`.
2. **Cuantizare `Q4_0` (ARM64 `q4_0_4x4` SDOT) + `audio_ctx` dinamic + `flash_attn=false` + `temperature_inc=0` + `beam=1`:** scade timpul de decodare măsurat pe **vivo X200 Ultra** de la **`46.814 ms`** la **`7.486 ms`** (`6,25×` pe 23,84 s) și de la **`22.898 ms`** la **`1.464 ms`** (`15,6×` pe 4,0 s), reducând simultan memoria PSS de la `895 MB` la **`855 MB`**.
3. **Provisionare automată (`AutoModelProvisioner.kt`):** modelul implicit `ggml-whisper-turbo-ro-q4_0.bin` de pe GitHub (`Hermeneuticus-of-things/dted` → `models-ro-ggml-v2`) se descarcă automat la pornire, curăță directoarele vechi și activează modelul fără intervenții manuale repetate.
4. **Reproductibilitate:** pipeline complet în [`.github/workflows/build-whisper-cpp-ro.yml`](../../.github/workflows/build-whisper-cpp-ro.yml) (`run 46995058094`, GREEN).
