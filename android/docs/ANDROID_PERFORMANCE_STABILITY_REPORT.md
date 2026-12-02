# D&TED Android — Raport Performanță, Memorie și Stabilitate pe `vivo X200 Ultra` (`v0.6.45`)

**Dispozitiv:** `vivo X200 Ultra` (`V2454DA`, Snapdragon 8 Elite `SM8750`, 16 GB RAM, OriginOS 7 / Android 17).  
**APK:** `DTED-Android-0.6.45.apk` (`5,97 MB`, `SHA-256 3f398da56a35609ec848616e97a688f6379ca16932195abbc0f943c61165bdec`).

---

## 1. Latențe măsurate pe etape (real, pe dispozitiv)

| Etapă | Valoare măsurată (`vivo X200 Ultra`) | Observații |
|---|---:|---|
| Pornire `MainActivity` (warm) | **`62 ms`** | `WaitTime: 67 ms`, 0 frame drops critice |
| Pornire `SettingsActivity` (warm) | **`292 ms`** | Include checklist live IME + diagnostic hardware + profil OEM |
| Pornire `KeyboardLabActivity` (cold) | **`134 ms`** | `WaitTime: 136 ms` |
| Încărcare model GGML `Q4_0` (`474 MB`) | **`401 ms`** | Reutilizat între sesiuni prin `SharedRecognizer` (0 ms la dictările ulterioare) |
| Inferență segment `4,0 s` (`ro_01_04s.wav`) | **`1.464 ms`** (`RTF 0,366×`) | **15,6× mai rapid** decât `v0.6.44` (`22.898 ms`) |
| Inferență segment `8,0 s` (`ro_02_08s.wav`) | **`2.416 ms`** (`RTF 0,302×`) | **10,7× mai rapid** decât `v0.6.44` (`25.874 ms`) |
| Inferență segment `12,0 s` (`ro_03_12s.wav`) | **`3.626 ms`** (`RTF 0,302×`) | Scalare liniară constantă cu durata audio |
| Inferență clip complet `23,84 s` (`ro_04_24s.wav`) | **`7.486 ms`** (`RTF 0,314×`) | **6,25× mai rapid** decât `v0.6.44` (`46.814 ms`) |

**Statistici RTF pe cele 4 durate măsurate:** Mediana (`P50`) = **`0,308×`**, Min = **`0,302×`**, Max (`P99`) = **`0,366×`** (de ~3× mai rapid decât timpul real).

---

## 2. Memorie, Termic și Stabilitate

| Indicator | Înainte de inferență | După benchmark (4 clipuri / 47,84 s audio) | Status |
|---|---:|---:|---|
| **Memorie proces (`TOTAL PSS`)** | `44 MB` (cold) / `113 MB` (IME idle) | **`855 MB`** (`-40 MB` față de `895 MB` în `v0.6.44`) | `PASS` (5,5% din cei 16 GB RAM) |
| **Stare termică (`PowerManager.ThermalStatus`)** | `0` (Normală) | **`0` (Normală)** | `PASS` (0 thermal throttling) |
| **Temperatură baterie (`dumpsys battery`)** | `37,7°C` (`377`) | **`37,6°C` (`376`)** | `PASS` |
| **Crash-uri (`logcat -b crash`)** | `0` | **`0` (`ZERO_CRASHES_IN_CRASH_BUFFER`)** | `PASS` |
| **Instanțe model active** | `1` (`SharedRecognizer` singleton) | `1` (fără dublare sau leak) | `PASS` |
