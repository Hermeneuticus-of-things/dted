# D&TED Android — Raport Final Consolidat (`vivo X200 Ultra`, `v0.6.40`)

**Dispozitiv de referință:** `vivo X200 Ultra` (`V2454DA` / `PD2454`), `Qualcomm Snapdragon 8 Elite (SM8750)`, `Oryon V2` (2×4,32 GHz + 6×3,53 GHz), `Adreno 830`, `Hexagon HTP v79`, **16 GB RAM**, **1 TB UFS 4.1**, **OriginOS 7 / Android 17 (SDK 37)**.  
**APK final livrat:** `DTED-Android-0.6.40.apk`.

---

## 1. Matrice finală de acceptare (status onest per componentă)

| Categorie | Rezultat verificat | Status |
|---|---|---|
| **Profil hardware & OriginOS 7** | Verificat integral prin ADB ([`VIVO_X200_ULTRA_DEVICE_PROFILE.md`](VIVO_X200_ULTRA_DEVICE_PROFILE.md)) | `PASS` |
| **Teste unitare Android (32 teste)** | `gradlew testDebugUnitTest` — 32/32 trecute, 0 eșecuri | `PASS` |
| **Teste lingvistice RO (20 perechi + 14 termeni + 172k Hunspell)** | 0 false pozitive, 0 cedile, 100% NFC, recunoaștere morfologică O(1), precizie autocorectare 100%, Top-3 ≥ 90% | `PASS` |
| **Glide Typing RO** | Top-1 = **96,6%**, Top-3 = **100%**, **3,70 ms/cuvânt** ([`GLIDE_TYPING_BENCHMARK.md`](GLIDE_TYPING_BENCHMARK.md)) | `PASS` |
| **Benchmark ASR real pe vivo X200 Ultra (3 modele × CPU/NNAPI)** | `whisper-turbo` (Locul 1 calitate RO), `parakeet-tdt-v3` (7× mai rapid), `whisper-base` (fallback RAM mic) ([`ROMANIAN_ASR_BENCHMARK.md`](ROMANIAN_ASR_BENCHMARK.md)) | `PASS` |
| **Reparații ASR critice din benchmark** | `maxChunkSec` 25 s → 12 s (elimină halucinația pe clipuri >20 s) + filtru `"nu uitati sa va abonati la canal"` + `RecognizerCacheKey(model, lang, provider)` + 0 text în `logcat` | `PASS` |
| **Accelerare CPU Qualcomm Oryon V2 (6 fire)** | Confirmată stabilă (`RTF 0,041–0,287`), zero throttling (`Thermal Status: 0`) | `PASS` |
| **Accelerare GPU Adreno 830 pentru ASR** | `sherpa-onnx 2.0.3` nu include Vulkan/OpenCL EP | `NOT SUPPORTED` |
| **Accelerare NPU Qualcomm Hexagon HTP v79** | Hardware prezent (`/vendor/lib64/hcnnqnn/libQnnHtpV79Stub.so`), dar APK-ul nu include QNN EP; NNAPI nu accelerează Whisper Turbo (`-5,9%`) | `NOT CONFIRMED` |
| **Tastatură IME în OriginOS 7** | 19/19 teste QA end-to-end PASS, P50=10 ms, P95=18 ms, P99=28 ms, 0 crash/ANR | `PASS` |
| **Panou diagnostic hardware în Setări** | Afișează dispozitiv, RAM, SoC, model activ/fallback, runtime, backend solicitat vs. confirmat, PSS, latență, stare termică | `PASS` |
| **Prototip modele candidate (`eek/whisper-turbo-ro-en` MIT, `SpeD Parakeet 110M` Apache 2.0)** | Licențe auditate (`Jackrabbit 110M` exclus pentru `CC-BY-NC-4.0`); exportul ONNX pentru `sherpa-onnx` urmează în etapa următoare | `NOT RUN` |

---

## 2. Clasament final al motoarelor pe `vivo X200 Ultra`

1. **Cel mai bun model pentru limba română (implicit recomandat):** **`whisper-turbo` pe CPU (6 fire)** — cea mai curată română și diacritice corecte; cu `maxChunkSec = 12 s` evită halucinațiile pe segmente lungi.
2. **Cel mai rapid model / cel mai mic consum pe segmente scurte:** **`parakeet-tdt-v3` pe CPU (6 fire)** — `RTF 0,041` (~24× real-time), `1032 MB` RAM, util când viteza primează, cu acuratețe fonetică RO inferioară lui Whisper Turbo.
3. **Model pentru telefoane cu RAM redus:** **`whisper-base` pe CPU** — doar `608 MB` RAM, calitate RO redusă (păstrat exclusiv ca opțiune ușoară).
4. **Cel mai bun motor de tastare & predicție RO:** **`LocalDictionary` + LibreOffice Hunspell `ro_RO` (172.716 cuvinte NFC) + recunoscător morfologic O(1) + `GlideTypingEngine`** (100% offline, 0% Google).

---

## 3. Index complet al rapoartelor livrate (`android/docs/`)

- [`VIVO_X200_ULTRA_DEVICE_PROFILE.md`](VIVO_X200_ULTRA_DEVICE_PROFILE.md)
- [`VIVO_X200_ULTRA_CPU_BENCHMARK.md`](VIVO_X200_ULTRA_CPU_BENCHMARK.md)
- [`VIVO_X200_ULTRA_GPU_BENCHMARK.md`](VIVO_X200_ULTRA_GPU_BENCHMARK.md)
- [`VIVO_X200_ULTRA_QUALCOMM_QNN_AUDIT.md`](VIVO_X200_ULTRA_QUALCOMM_QNN_AUDIT.md)
- [`VIVO_X200_ULTRA_MEMORY_THERMAL.md`](VIVO_X200_ULTRA_MEMORY_THERMAL.md)
- [`VIVO_X200_ULTRA_ANDROID_IME_TESTS.md`](VIVO_X200_ULTRA_ANDROID_IME_TESTS.md)
- [`ROMANIAN_ASR_BENCHMARK.md`](ROMANIAN_ASR_BENCHMARK.md)
- [`ROMANIAN_SPELLCHECK_AUDIT.md`](ROMANIAN_SPELLCHECK_AUDIT.md)
- [`GLIDE_TYPING_BENCHMARK.md`](GLIDE_TYPING_BENCHMARK.md)
- [`ANDROID_ACCELERATOR_AUDIT.md`](ANDROID_ACCELERATOR_AUDIT.md)
- [`ANDROID_ENGINE_SELECTION.md`](ANDROID_ENGINE_SELECTION.md)
- [`ANDROID_REPAIR_LOG.md`](ANDROID_REPAIR_LOG.md)
