# D&TED Android — Profil Hardware & Firmware Verificat (`vivo X200 Ultra`)

**Status identificare ADB:** `PASS` (dispozitiv fizic conectat direct prin USB ADB, serial `10AF5G1L3A002LD`).  
**Versiune D&TED instalată:** `0.6.40` (`versionCode=40`, `minSdk=26`, `targetSdk=35`).

---

## 1. Identitate dispozitiv și sistem de operare (confirmate prin `getprop` / `uname`)

| Parametru | Valoare confirmată pe dispozitiv | Status |
|---|---|---|
| **Producător / Denumire comercială** | `vivo` · **vivo X200 Ultra** | `PASS` |
| **Model / Cod hardware** | `V2454DA` / `PD2454` | `PASS` |
| **Firmware / OS** | **OriginOS 7** (`ro.vivo.os.version=17.0`, original vivo) | `PASS` |
| **Android / Nivel API** | **Android 17** (`API / SDK 37`) | `PASS` |
| **Kernel** | `Linux 6.6.127-android15-8-gd489d4ad2a70-abogki567717946-4k #1 SMP PREEMPT aarch64` | `PASS` |
| **ABI suportat** | `arm64-v8a` (64-bit exclusiv) | `PASS` |

---

## 2. Platformă Qualcomm Snapdragon 8 Elite (`SM8750`)

| Componentă | Specificație verificată din `/sys`, `SurfaceFlinger`, `/vendor/lib64` | Status |
|---|---|---|
| **SoC** | `QTI SM8750` (**Qualcomm Snapdragon 8 Elite**, 3 nm) | `PASS` |
| **CPU (Qualcomm Oryon V2)** | **8 nuclee**: `cpu0–cpu5` @ `3,5328 GHz` (Performance) + `cpu6–cpu7` @ `4,3200 GHz` (Prime) | `PASS` |
| **GPU** | **Qualcomm Adreno (TM) 830** · `OpenGL ES 3.2 V@0800.80.2` · `vulkan.adreno.so` · `libOpenCL.so` / `libOpenCL_adreno.so` | `PASS` |
| **NPU / DSP (Qualcomm Hexagon)** | `/vendor/lib64/libcdsprpc.so` · `/vendor/lib64/hcnnqnn/libQnnHtp.so` + `libQnnHtpV79Stub.so` (**Hexagon HTP v79**) | `PASS` |
| **Servicii HAL AI/DSP** | `vendor.qti.hardware.dsp.IDspService/default`, `vendor.vivo.hardware.npu.vvcp.INpuVivoAiVcp/default` | `PASS` |
| **Memorie RAM** | **Varianta 16 GB** (`MemTotal: 15.513.748 kB` ≈ 14,80 GiB utili; `MemAvailable: 8.681.068 kB` ≈ 8,28 GiB liberi) | `PASS` |
| **Stocare internă (UFS 4.1)** | **1 TB** (`/data`: `931 GB` total, `268 GB` folosiți, `662 GB` liberi — 29%) | `PASS` |

---

## 3. Stare aplicație D&TED, permisiuni și audio

| Parametru | Valoare verificată | Status |
|---|---|---|
| **Tastatură implicită (`default_input_method`)** | `com.dted.android/.DtedInputMethodService` | `PASS` |
| **Permisiune microfon (`RECORD_AUDIO`)** | `granted=true` | `PASS` |
| **Permisiune notificări (`POST_NOTIFICATIONS`)** | `granted=true` | `PASS` |
| **Captură audio D&TED** | `16.000 Hz`, mono, `ENCODING_PCM_16BIT`, `AudioSource.MIC` (cu fallback `VOICE_RECOGNITION`) | `PASS` |
| **Temperatură baterie (baseline / post-benchmark)** | `30,4 °C` idle · `31,3 °C` după 6 rulări ASR · `Thermal Status: 0` (fără throttling) | `PASS` |
