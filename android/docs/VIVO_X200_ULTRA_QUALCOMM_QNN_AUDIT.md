# D&TED Android — Audit NPU Qualcomm Hexagon & QNN (`vivo X200 Ultra`)

**Dispozitiv:** `vivo X200 Ultra` (`V2454DA`, `SM8750` Snapdragon 8 Elite, Android 17 / OriginOS 7).  
**Status detectare hardware Hexagon HTP v79:** `PASS`.  
**Status execuție confirmată ASR pe NPU în `v0.6.40`:** `NOT CONFIRMED` (QNN EP nu este inclus în `sherpa-onnx 2.0.3`).

---

## 1. Infrastructură Qualcomm AI Engine / Hexagon detectată pe telefon

Verificat direct pe sistemul de fișiere și serviciile HAL ale **vivo X200 Ultra**:

| Componentă sistem | Locație / Serviciu confirmat | Status |
|---|---|---|
| **FastRPC CDSP** | `/vendor/lib64/libcdsprpc.so` | `PASS` |
| **Qualcomm QNN HTP Runtime** | `/vendor/lib64/hcnnqnn/libQnnHtp.so` | `PASS` |
| **Stub arhitectură NPU** | `/vendor/lib64/hcnnqnn/libQnnHtpV79Stub.so` (**Hexagon HTP v79**) | `PASS` |
| **Serviciu HAL DSP Qualcomm** | `vendor.qti.hardware.dsp.IDspService/default` | `PASS` |
| **Serviciu HAL NPU vivo** | `vendor.vivo.hardware.npu.vvcp.INpuVivoAiVcp/default` | `PASS` |

---

## 2. Audit real: de ce `NNAPI` NU demonstrează execuție pe Hexagon HTP v79

Benchmark direct pe **vivo X200 Ultra** cu aceleași 4 clipuri audio 16 kHz:

| Model | `CPU (6 fire)` Decode P50 | `NNAPI solicitat` Decode P50 | Diferență | Execuție NPU confirmată? |
|---|---:|---:|---:|---|
| **`whisper-turbo`** | `2696 ms` (`RTF 0,287`) | `2778 ms` (`RTF 0,304`) | **-5,9% (mai lent)** | `NOT CONFIRMED` |
| **`parakeet-tdt-v3`** | `362 ms` (`RTF 0,041`) | `316 ms` (`RTF 0,038`) | `+12,7%` (marginal) | `NOT CONFIRMED` |
| **`whisper-base`** | `783 ms` (`RTF 0,095`) | `724 ms` (`RTF 0,090`) | `+7,5%` (marginal) | `NOT CONFIRMED` |

**Analiză tehnică:**
1. `DTED-Android-0.6.40.apk` include doar `libonnxruntime.so` din `sherpa-onnx 2.0.3` — **fără Qualcomm QNN Execution Provider (`libQnnHtp.so` / `onnxruntime-qnn`)**.
2. Pe Android 15–17 (SDK 37), NNAPI este deprecătat; fără QNN EP, graful dinamic auto-regresiv al decoder-ului Whisper nu poate fi delegat eficient pe Hexagon HTP v79.
3. Aplicația D&TED (`SettingsActivity` + `LocalWhisperEngine.AcceleratorTelemetry`) respectă regula de onestitate absolută: **NU afișează niciodată „NPU activ”**, marcând explicit `Accelerator confirmat: CPU (6 fire) · fără QNN EP în APK` / `Neconfirmat (NNAPI delegat OS)`.

---

## 3. Calea tehnică reală pentru prototip QNN HTP v79 (Etapă ulterioară)

Pentru a rula efectiv pe **Hexagon HTP v79** într-o versiune viitoare:
1. Integrare **ONNX Runtime cu Qualcomm QNN Execution Provider** (Qualcomm AI Engine Direct SDK) compilat separat pentru `arm64-v8a`.
2. Export static-shape (`int8` / `w8a16`) pentru **Whisper Encoder** (partea grea compute-bound) sau **SpeD Parakeet 110M Encoder**, păstrând decoder-ul auto-regresiv pe CPU Oryon V2 (execuție hibridă confirmată prin `qnn-profile-viewer`).
3. Validare WER/CER identic cu CPU + confirmare procent operatori delegați pe `HTP`.
