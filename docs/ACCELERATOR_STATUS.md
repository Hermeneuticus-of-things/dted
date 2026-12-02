# Stare Accelerare Hardware — Audit Exclusiv Android (`D&Ted Android v0.6.39`)

## 1. Dovezi hardware reale colectate de pe telefonul fizic (`vivo V2454DA`)
- **Model**: `V2454DA` (`ro.product.model`)
- **SoC**: `QTI SM8750` (Qualcomm Snapdragon 8 Elite, `arm64-v8a`, 8 nuclee CPU)
- **OS**: Android `17` (SDK `37`)
- **Temperatură baterie baseline**: `30.4°C` (`dumpsys battery: temperature=304, voltage=3765 mV`)
- **Servicii hardware NPU/DSP detectate în OS (`service list`)**:
  - `vendor.qti.hardware.dsp.IDspService/default` (Qualcomm Hexagon DSP/HTP)
  - `vendor.vivo.hardware.npu.vvcp.INpuVivoAiVcp/default` (vivo NPU VCP)
- **Biblioteci vendor QNN/DSP pe telefon (`/vendor/lib64/`)**:
  - `/vendor/lib64/hcnnqnn/libQnnHtp.so`, `libQnnHtpV79Stub.so` (**Qualcomm Hexagon HTP v79**), `libQnnSystem.so`
  - `/vendor/lib64/libcdsprpc.so`, `/vendor/lib64/libadsprpc.so`, `/vendor/lib64/libvdnn.so`
  - *Notă*: pe Android 17 / SM8750, NNAPI este depreciat; vendorul expune acceleratorul neuronal prin **Qualcomm QNN HTP v79**.

## 2. Biblioteci native incluse efectiv în `DTED-Android-0.6.39.apk`
Verificat direct din arhiva APK (`zipfile`):
- `lib/arm64-v8a/libonnxruntime.so`
- `lib/arm64-v8a/libsherpa-onnx-c-api.so`
- `lib/arm64-v8a/libsherpa-onnx-cxx-api.so`
- `lib/arm64-v8a/libsherpa-onnx-jni.so`
- `assets/dict_ro.txt` (`172.716` cuvinte românești, normalizate NFC, 0 sedile)

**Constatare tehnică exactă**: pachetul standard `sherpa-onnx-2.0.3.aar` **nu include** provider-ul nativ Qualcomm QNN (`libonnxruntime_providers_qnn.so` / `libQnnHtp.so`).

## 3. Concluzie onestă privind execuția (CPU vs. NPU vs. GPU)
| Backend | Stare în APK `v0.6.39` | Execuție confirmată pe `vivo V2454DA` |
|---|---|---|
| **CPU (6 fire)** | Activ implicit | **CONFIRMAT** (`Whisper Turbo RO`: ~1.4–2.2 s; `Parakeet TDT v3`: ~160–280 ms) |
| **NNAPI** | Opțional în Setări | **NECONFIRMATĂ** (NNAPI depreciat din Android 15; ONNX Runtime face fallback/mixt pe CPU) |
| **NPU Qualcomm (QNN HTP v79)** | Neintegrat în `sherpa-onnx 2.0.3` | **INDISPONIBIL în APK curent** (necesită build dedicat ONNX Runtime cu QNN Execution Provider) |
| **GPU** | Neintegrat | **INDISPONIBIL în APK curent** |

## 4. Reparație UI (`LocalWhisperEngine.AcceleratorTelemetry` + `SettingsActivity`)
- Eticheta ambiguă „NNAPI / NPU” a fost eliminată.
- Interfața afișează distinct providerul solicitat, execuția confirmată (`CPU (6 fire · confirmat)` vs. `neconfirmată (NNAPI solicitat · posibil mixt/CPU)`), fallback-ul CPU și durata ultimului decode (`ms`).
