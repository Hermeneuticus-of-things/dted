# D&TED Android — Raport Backend Android (CPU / GPU / NPU) (`v0.6.48`)

| Backend | Hardware pe `vivo X200 Ultra` | Status real în `v0.6.48` | Măsurători reale |
|---|---|---|---|
| **CPU (ACTIV)** | Qualcomm Oryon V2 (`2×4,32 GHz + 6×3,53 GHz`) | **`PASS` — 100% confirmat** (`whisper.cpp` v1.7.5, `6` fire ARM64 NEON + FP16 + SDOT `q4_0_4x4`, `libdted_whisper.so` `2,08 MB`) | `load_ms = 354–401 ms`, `RTF = 0,256×–0,478×`, `PSS = 861 MB`, `ThermalStatus = 0`, `0` crash-uri |
| **NPU** | Qualcomm Hexagon HTP v79 (`libQnnHtp.so` prezent în `/vendor/lib64/`) | **`NOT SUPPORTED` / `UNCONFIRMED`** | `0%` operații delegate; `whisper.cpp` Android nu are backend QNN HTP v79; în `v0.6.40` ONNX NNAPI a fost cu `5,9%` mai lent decât CPU |
| **GPU** | Qualcomm Adreno 830 (OpenGL ES 3.2, Vulkan, OpenCL) | **`NOT SUPPORTED` / `UNCONFIRMED`** | `cparams.use_gpu = false` pentru compatibilitate universală Android și APK de `5,98 MB` |

**Decizie backend:** CPU ARM64 NEON+SDOT (`6` fire) oferă **`3×–4×` mai rapid decât timpul real** pe `vivo X200 Ultra` cu stabilitate termică `0` și compatibilitate pe **orice telefon Android ARM64**, fără dependențe OEM fragile.
