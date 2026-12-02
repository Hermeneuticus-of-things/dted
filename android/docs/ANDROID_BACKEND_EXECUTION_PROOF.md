# D&TED Android — Dovada Tehnică a Execuției Backend (CPU / NPU / GPU) (`v0.6.45`)

**Dispozitiv fizic:** `vivo X200 Ultra` (`V2454DA`), `Qualcomm Snapdragon 8 Elite (SM8750)`, `Oryon V2` (8 nuclee: 2×4,32 GHz + 6×3,53 GHz), `Adreno 830`, `Hexagon HTP v79`, Android 17 (SDK 37).

---

## 1. Dovada execuției CPU (`Qualcomm Oryon V2` · ARM64 NEON + FP16 + DOTPROD)

1. **Bibliotecă nativă verificată în APK:** `lib/arm64-v8a/libdted_whisper.so` (`2.178.760 B`, SHA-256 `69fba741192d840d98edd28ddca446866b65f710db75646dab0d7ed5e56d2de0`), compilată cu NDK Release `-O3 -march=armv8.2-a+fp16+dotprod`.
2. **Inspecție simboluri SIMD în binar:**
   - `NEON`, `ARM_FMA`, `FP16_VA`, `DOTPROD`, `MATMUL_INT8` prezente;
   - `ggml_gemv_q4_0` (`6`), `ggml_gemm_q4_0` (`6`), `q4_0_4x4` (`7`) prezente → **utilizate direct** de modelul `ggml-whisper-turbo-ro-q4_0.bin`;
   - `ggml_gemv_q5_0` (`0`) → motivul tehnic demonstrat pentru care `Q5_0` în `v0.6.44` a fost de `6,25×–15,6×` mai lent decât `Q4_0` în `v0.6.45`.
3. **Configurație JNI (`whisper_jni.cpp`):**
   - `cparams.use_gpu = false`, `cparams.flash_attn = false`;
   - `wparams.n_threads = 6`, `wparams.temperature = 0.0f`, `wparams.temperature_inc = 0.0f`;
   - `wparams.audio_ctx` dinamic: `clamp(roundUp64((durationSec + 2.0) * 50), 256, 1500)`.
4. **Log & JSON real de pe telefon (`task-2745`):**
   - `"provider_initialized": "whisper.cpp-neon"`, `"did_fallback_to_cpu": false`, `"load_ms": 401`;
   - `4,0 s` → `1.464 ms` (`RTF 0,366×`); `8,0 s` → `2.416 ms` (`RTF 0,302×`); `12,0 s` → `3.626 ms` (`RTF 0,302×`); `23,84 s` → `7.486 ms` (`RTF 0,314×`).
   - **Concluzie CPU:** **CONFIRMAT 100% PE HARDWARE REAL.**

---

## 2. Evaluare onestă NPU (`Qualcomm Hexagon HTP v79`)

- **Hardware detectat pe telefon:** `libQnnHtp.so`, `libQnnHtpV79Stub.so`, `libcdsprpc.so` prezente în `/vendor/lib64/` (verificate în `VIVO_X200_ULTRA_QUALCOMM_QNN_AUDIT.md`).
- **Stare în `v0.6.45`:** **`NOT SUPPORTED / NOT CONFIRMED`** — `whisper.cpp` v1.7.5 (`libdted_whisper.so`) nu include un backend Qualcomm QNN HTP v79 pentru Android; 100% din operatori rulează pe CPU ARM64 NEON+SDOT.
- **Justificare tehnică:** În benchmark-ul anterior pe același telefon (`v0.6.40`), delegarea NNAPI prin ONNX a fost cu `5,9%` mai lentă decât CPU din cauza operațiilor nedelegate și a copierilor de tensori; iar `whisper.cpp` pe CPU `Q4_0 SDOT` + `audio_ctx` dinamic atinge deja `RTF = 0,30×` (`1,46 s` pe `4 s`), depășind confortabil cerința de dictare în timp real fără riscuri de compatibilitate pe alte telefoane Android.

---

## 3. Evaluare onestă GPU (`Qualcomm Adreno 830`)

- **Hardware detectat:** `Adreno 830` (OpenGL ES 3.2, Vulkan, OpenCL).
- **Stare în `v0.6.45`:** **`NOT SUPPORTED / NOT CONFIRMED`** — `cparams.use_gpu = false`, backend-ul Vulkan/OpenCL nu este compilat în `libdted_whisper.so` pentru a păstra APK-ul la `5,97 MB` și compatibilitate universală pe orice dispozitiv Android (inclusiv telefoane fără drivere Vulkan compute stabile).
