# D&TED Android — Audit GPU Adreno 830 (`vivo X200 Ultra`)

**Dispozitiv:** `vivo X200 Ultra` (`V2454DA`, `SM8750` Snapdragon 8 Elite).  
**Status detectare hardware GPU:** `PASS` · **Status execuție ASR pe GPU în `sherpa-onnx 2.0.3`:** `NOT SUPPORTED`.

---

## 1. Inventar real GPU și drivere pe dispozitiv

Extras direct prin `adb shell` de pe **vivo X200 Ultra**:

| Componentă GPU | Valoare confirmată | Status |
|---|---|---|
| **GPU** | **Qualcomm Adreno (TM) 830** | `PASS` |
| **OpenGL ES** | `OpenGL ES 3.2 V@0800.80.2 (GIT@72c15dcb23, Date: 09/30/26)` | `PASS` |
| **Vulkan** | `/vendor/lib64/hw/vulkan.adreno.so` (driver prezent) | `PASS` |
| **OpenCL** | `/vendor/lib64/libOpenCL.so`, `/vendor/lib64/libOpenCL_adreno.so` (prezent în `/vendor/lib64`) | `PASS` |
| **SurfaceFlinger RenderEngine** | `GLES (Ganesh)` (`vulkan_renderengine: false`) | `PASS` |

---

## 2. Compatibilitate cu runtime-ul ASR (`sherpa-onnx 2.0.3`)

Inspecție pe bibliotecile native efectiv incluse în `DTED-Android-0.6.40.apk` (`lib/arm64-v8a/`):
- `libonnxruntime.so`
- `libsherpa-onnx-c-api.so`
- `libsherpa-onnx-cxx-api.so`
- `libsherpa-onnx-jni.so`

| Backend GPU evaluat | Status în D&TED Android `v0.6.40` | Motiv tehnic |
|---|---|---|
| **ONNX Runtime GPU / Vulkan / OpenCL EP** | `NOT SUPPORTED` | AAR-ul oficial `sherpa-onnx 2.0.3` nu este compilat cu Vulkan/OpenCL/CUDA Execution Provider pentru Android. |
| **Android GPU Delegate (TFLite/LiteRT)** | `NOT SUPPORTED` | Modelele D&TED (`Whisper Turbo`, `Parakeet TDT v3`) sunt în format ONNX (`sherpa-onnx`), nu `.tflite`. |
| **Delegare GPU prin NNAPI** | `NOT CONFIRMED` | Pe Android 17 (SDK 37), NNAPI este deprecătat și nu oferă confirmare că operatorii rulează pe Adreno 830; rezultatele măsurate (`RTF 0,304` NNAPI vs. `0,287` CPU la Whisper Turbo) confirmă lipsa unei accelerări GPU reale. |

---

## 3. Concluzie onestă

Adreno 830 este disponibil și activ pentru randarea UI/tastatură (60/120 Hz lin), dar **NU** execută inferența ASR în `sherpa-onnx 2.0.3`. **CPU Qualcomm Oryon V2 (6 fire)** rămâne backend-ul confirmat și superior pentru ASR.
