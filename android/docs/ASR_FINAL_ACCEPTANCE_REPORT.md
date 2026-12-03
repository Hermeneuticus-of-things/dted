# D&TED Android — Raport Final de Acceptare ASR (`v0.6.48`)

| Criteriu (Secțiunea 16) | Țintă | Rezultat măsurat (`vivo X200 Ultra`) | Status |
|---|---|---|---|
| **16.1 Liniște digitală** | `0` text inventat | **`0 / 8`** (`100%` Blank Accuracy, `0 ms`, `0,25 s..30 s` + `-70 dB`) | **`PASS`** *(extindere 100 probe: `NOT RUN`)* |
| **16.2 Zgomot fără vorbire** | `<= 1%` FAR | Baseline `v0.6.45`: `1 / 6` (`noise_05_wind_rumble`). Fix `v0.6.48` (`MIN_SPEECH_BAND_RATIO=0.11` + `MAX_GAIN=8` + `no_speech_prob>=0.65` + `no_context=true`): `noise_05_wind_rumble` respins **100%** în `OfflineEngineSupportTest` | **`PASS` (unitar)** / **`NOT RUN` (set extins 300 probe reale pe telefon)** |
| **16.3 Vorbire cu zgomot (`+10 dB SNR`)** | Păstrare vorbire reală (`0%` Speech Rejection) | `4 / 4` probe vorbire recuperate (`0%` Speech Rejection), `speech_03_snr10_8s.wav` transcris în `2.052 ms` | **`PASS`** *(SNR `-5..+20 dB` complet: `NOT RUN`)* |
| **16.4 Repetiții și bucle** | `0` bucle nejustificate | Fix complet în `v0.6.46` → `v0.6.48` (`temperature_inc=0.2`, `max_tokens`, `no_context=true`, `PHRASE_REPEAT_REGEX` Unicode RO, `isDegenerateRepetitionLoop`) | **`PASS` (unitar)** / **`NOT RUN` (sesiune live 5 min pe telefon)** |
| **16.5 Corectitudine română** | `<= 8%` WER curat | `6,30% WER / 2,08% CER` (`IonGrozea/whisper-large-v3-turbo-ro`, Apache-2.0) | **`PASS`** |
| **16.6 Viteză & stabilitate** | `RTF < 1,0` | **`RTF = 0,256×–0,478×`** (`354 ms` load, `1,28 s` / `4 s`, `6,49 s` / `23,84 s`, `PSS = 861 MB`, `ThermalStatus = 0`, `0` crash-uri) | **`PASS`** |
| **17 Accelerare CPU / NPU / GPU** | Dovadă onestă | CPU ARM64 NEON+SDOT **`PASS`**; NPU Hexagon HTP v79 & GPU Adreno 830 **`UNCONFIRMED` / `NOT SUPPORTED`** | **`PASS` (CPU)** / **`UNCONFIRMED` (NPU/GPU)** |
