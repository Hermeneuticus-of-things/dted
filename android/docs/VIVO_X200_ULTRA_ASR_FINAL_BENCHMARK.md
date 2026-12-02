# D&TED Android — Benchmark Final ASR pe `vivo X200 Ultra` (`v0.6.45`)

**Dispozitiv fizic verificat prin ADB:** `vivo X200 Ultra` (`V2454DA` / `PD2454`), `Qualcomm Snapdragon 8 Elite (SM8750)`, `Oryon V2` (2×4,32 GHz + 6×3,53 GHz), `Adreno 830`, `Hexagon HTP v79`, **16 GB RAM**, **1 TB UFS 4.1**, **OriginOS 7 / Android 17 (SDK 37)**.  
**APK instalat și testat:** `DTED-Android-0.6.45.apk` (`5,97 MB`, `versionCode=45`, `versionName=0.6.45`, 0% Google, 0% ONNX).

---

## 1. Rezultate reale măsurate pe `vivo X200 Ultra` (`v0.6.44` vs `v0.6.45`)

Test executat direct pe dispozitiv prin `KeyboardLabActivity` (`run_asr_benchmark=true`, `models=whisper-turbo-ro-q4`, `providers=cpu`), fișier audio românesc real (`uploaded_media_1796230500721.wav`, 16 kHz mono PCM) tăiat în 4 durate (`4 s`, `8 s`, `12 s`, `23,84 s`):

| Clip audio românesc | Durată | `v0.6.44` (`Q5_0`, `audio_ctx=0`, `beam=5`) | `v0.6.45` (`Q4_0 SDOT`, `audio_ctx` dinamic, `beam=1`) | Factor timp real (`RTF` v0.6.45) | Accelerație reală |
|---|---:|---:|---:|---:|---:|
| `ro_01_04s.wav` | `4,00 s` | `22.898 ms` *(log live 4,1 s)* | **`1.464 ms`** | **`0,366×`** | **`15,6×` mai rapid** |
| `ro_02_08s.wav` | `8,00 s` | `25.874 ms` *(log live 8,1 s)* | **`2.416 ms`** | **`0,302×`** | **`10,7×` mai rapid** |
| `ro_03_12s.wav` | `12,00 s` | `~25.000 ms` | **`3.626 ms`** | **`0,302×`** | **`~6,9×` mai rapid** |
| `ro_04_24s.wav` | `23,84 s` | `46.814 ms` (`RTF 1,964×`) | **`7.486 ms`** | **`0,314×`** | **`6,25×` mai rapid** |

- **Timp de încărcare model (`load_ms`):** `413 ms` (`v0.6.44`) → **`401 ms`** (`v0.6.45`).
- **Memorie proces (`PSS`):** `44 MB` înainte → **`855 MB`** după inferență (vs. `895 MB` în `v0.6.44`, **-40 MB**).
- **Stare termică (`ThermalStatus`):** **`0` (Normală)** înainte și după test; temperatura bateriei `37,7°C → 37,6°C`.
- **Crash-uri (`logcat -b crash`):** **`0` (`ZERO_CRASHES_IN_CRASH_BUFFER`)**.

---

## 2. Tabel comparativ obligatoriu: CPU vs. NPU vs. GPU

| Indicator | CPU (`Qualcomm Oryon V2` · `whisper.cpp` NEON+SDOT) | NPU (`Qualcomm Hexagon HTP v79`) | GPU (`Qualcomm Adreno 830`) |
|---|---:|---:|---:|
| **Model încărcat corect** | **DA (`PASS`)** | NU (`NOT SUPPORTED` în `libdted_whisper.so`) | NU (`NOT SUPPORTED` — `use_gpu=false`) |
| **Execuție hardware demonstrată** | **DA — 100% confirmată** (`6` fire ARM64 NEON+SDOT) | **NECONFIRMATĂ / NEUTILIZATĂ** | **NECONFIRMATĂ / NEUTILIZATĂ** |
| **Operații delegate** | **100%** (32 straturi encoder + 4 straturi decoder pe CPU ARM64 `q4_0_4x4`) | `0%` (`whisper.cpp` v1.7.5 Android nu are backend QNN HTP v79 nativ) | `0%` (Vulkan/OpenCL necompilat în `libdted_whisper.so`) |
| **Operații rămase pe CPU** | `100%` | `100%` (nu există delegare) | `100%` (nu există delegare) |
| **Timp de încărcare** | **`401 ms`** | `NOT RUN` | `NOT RUN` |
| **Latență inferență (`4 s` / `8 s` / `12 s` / `23,84 s`)** | **`1.464` / `2.416` / `3.626` / `7.486 ms`** (`RTF 0,30–0,37×`) | `NOT RUN` | `NOT RUN` |
| **Latență totală (`load + 4 s`)** | **`1.865 ms` (cold) / `1.464 ms` (warm)** | `NOT RUN` | `NOT RUN` |
| **WER / CER (evaluare model `IonGrozea/whisper-large-v3-turbo-ro`)** | `6,30% WER / 2,08% CER` (2.000 mostre RO); 0 halucinații pe clipul live 23,84 s | `NOT RUN` | `NOT RUN` |
| **Memorie maximă (`PSS`)** | **`855 MB`** (`44 MB` idle → `855 MB` activ) | `NOT RUN` | `NOT RUN` |
| **Consum energetic / Termic** | Baterie `37,6°C`, `ThermalStatus = 0` | `NOT RUN` | `NOT RUN` |
| **Stabilitate** | **PASS (0 crash-uri, 0 ANR)** | `NOT SUPPORTED` | `NOT SUPPORTED` |

> **Notă de onestitate tehnică:** Nu declarăm accelerare NPU sau GPU fără dovadă. Pe `vivo X200 Ultra`, execuția confirmată 100% pe **CPU Qualcomm Oryon V2 (ARM64 NEON + FP16 + DOTPROD `q4_0_4x4`)** atinge deja **`RTF = 0,302×–0,366×`** (**3× mai rapid decât timpul real**, `1,46 s` pentru `4 s` de vorbire) la `ThermalStatus = 0` și `855 MB PSS`, fără riscurile de compatibilitate OEM ale driverelor QNN/NNAPI (care în benchmark-ul anterior `v0.6.40` au fost cu `5,9%` mai lente decât CPU).
