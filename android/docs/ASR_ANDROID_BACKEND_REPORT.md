# D&TED Android — Raport Backend Android (CPU / GPU / NPU) și Decizie Finală (`v0.6.51`)

## 1. Dovezi hardware & ROM colectate direct prin ADB pe `vivo X200 Ultra`

| Verificare ADB (fără root) | Rezultat real măsurat |
|---|---|
| `ro.soc.model` / `ro.board.platform` | **`SM8750`** (Snapdragon 8 Elite, NU `SM8750P`) / **`sun`** |
| `ro.build.version.release` / `sdk` / `vendor.sdk` | **Android 17** (`SDK 37`) / `vendor SDK 35` |
| `/vendor/lib64/libcdsprpc.so` & `libadsprpc.so` | **Prezente fizic** (`497.600 B` / `497.624 B`) |
| `/vendor/etc/public.libraries.txt` | **Expune explicit** `libcdsprpc.so`, `libadsprpc.so`, `libOpenCL.so` (`/system/etc/public.libraries.txt`: `libvulkan.so`) |
| `/vendor/lib/rfsa/adsp/libQnnHtpV79.so` | **Prezent fizic** (Hexagon HTP V79 confirmat în firmware) |
| Declarație `AndroidManifest.xml` (`v0.6.51`) | `<uses-native-library android:name="libcdsprpc.so" android:required="false" />` inclusă |

---

## 2. Comparație și decizie inginerească finală

| Backend | Status exact în `v0.6.51` | Măsurători reale / Trade-off |
|---|---|---|
| **CPU (`whisper.cpp` v1.7.5 ARM64 NEON + FP16 + SDOT `q4_0_4x4`) — ALES** | **`PASS` (100% confirmat pe hardware real)** | `load_ms = 400 ms`, `4 s → 1.240 ms` (`RTF 0,310×`), `8 s → 2.010 ms` (`0,251×`), `23,84 s → 6.332 ms` (`0,266×` — **3,8× mai rapid decât timpul real**), `PSS = 835 MB`, baterie **`29,8°C`**, `ThermalStatus = 0`, `0` crash-uri, **APK `5,99 MB`**, funcționează identic pe **orice** Android ARM64. |
| **NPU (`Qualcomm Hexagon HTP V79`)** | **`NOT IMPLEMENTED IN whisper.cpp` (Hardware & ROM FastRPC `CONFIRMED AVAILABLE`)** | Necesită revenirea la `sherpa-onnx`/`onnxruntime-qnn` + `40–60 MB` biblioteci QAIRT V79 Stub/Skel + export static INT8/INT16 legat de un singur SoC (`SM8750`), spărgând simplitatea APK-ului de `5,99 MB` și compatibilitatea universală Android. |
| **GPU (`Qualcomm Adreno 830`)** | **`NOT IMPLEMENTED` (`use_gpu=false`, `libOpenCL.so` / `libvulkan.so` disponibile în ROM)** | Neactivat pentru stabilitate cross-OEM și dimensiune minimă APK. |

**Decizie finală:** Păstrăm **`whisper.cpp` CPU ARM64 NEON+SDOT (`Q4_0`)** ca backend unic de producție. Este deja demonstrat **de 3,8× mai rapid decât vorbirea**, rece (`29,8°C`), stabil (`0` crash-uri), mic (`5,99 MB`) și compatibil cu **orice telefon Android ARM64**, fără riscurile de fragmentare QAIRT/SoC.
