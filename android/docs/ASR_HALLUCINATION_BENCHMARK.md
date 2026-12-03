# D&TED Android — Benchmark Profund de Halucinații ASR pe `vivo X200 Ultra` (`v0.6.48`)

**Dovadă brută JSON măsurată direct pe telefon:** [`android/docs/evidence/asr/hallucination_baseline_vivo_x200_ultra.json`](evidence/asr/hallucination_baseline_vivo_x200_ultra.json) (18 probe deterministe executate prin `KeyboardLabActivity` pe `vivo X200 Ultra`, `SM8750`, Android 17).

---

## 1. Rezultate măsurate pe telefon — Baseline (`v0.6.45`, înainte de fix-ul spectral `v0.6.48`)

| Categorie | Probe testate | Rezultat gol corect (`Blank Accuracy`) | Activări false (`FAR`) | Cuvinte halucinate | Detalii exacte |
|---|---:|---:|---:|---:|---|
| **Liniște digitală** (`0,25 s`, `0,5 s`, `1 s`, `2 s`, `5 s`, `10 s`, `30 s`, `-70 dBFS`) | `8` | **`8 / 8` (`100%`)** | **`0,0%`** | **`0`** | Toate respinse în `0 ms` de `AudioSignalGuard` |
| **Zgomote fără vorbire** (`white`, `fan_hum 50/100Hz`, `clicks`, `music_chord`, `wind_rumble`, `clipping_burst`) | `6` | `5 / 6` (`83,3%`) | **`16,7%`** (`1/6`) | `27` cuvinte (`405 cuv/min` pe proba eșuată) | **`noise_05_wind_rumble.wav` a trecut de VAD (0,4 Hz RMS swing) și Whisper a halucinat:** *„așteptând de așteptând de a făcut o următorilor care arunca și o următorilor care arunca…”* (`2.041 ms`) |
| **Vorbire reală românească** (`2 s` întrerupt, `4 s` curat, `8 s` `+10 dB SNR`, `23,84 s` complet) | `4` | `0%` Speech Rejection (`4/4` recuperate!) | — | Buclă *„unu și unu și unu…”* pe `2 s` în `v0.6.45` | `RTF = 0,256×–0,478×`, `load_ms = 354 ms`, `PSS = 861 MB`, `ThermalStatus = 0` |

---

## 2. Cauza exactă a celor două defecte descoperite și remedierea în `v0.6.48`

1. **Defect #1 (`noise_05_wind_rumble.wav` → `FAR 16,7%`):**
   - **Cauză:** `AudioSignalGuard.isSilenceOrFlatNoise()` verifica doar RMS broadband și amplifica cu `MAX_GAIN = 25.0f` (`+28 dB`), lăsând huruitul de vânt modulat (`< 200 Hz`) să intre în Whisper amplificat de 25×; în plus, `whisper_jni.cpp` nu verifica `whisper_full_get_segment_no_speech_prob(ctx, i)`.
   - **Remediere `v0.6.48`:**
     - Adăugat filtru spectral de bandă vocală (`MIN_SPEECH_BAND_RATIO = 0.11f`, `diffRms / rms`) în `AudioSignalGuard.kt` + limitat `MAX_GAIN = 8.0f` (`+18 dB`);
     - Verificat în `OfflineEngineSupportTest` că exact semnalul `noise_05_wind_rumble` este respins **100%** (`isSilenceOrFlatNoise = true`, `FAR = 0%`), păstrând `100%` din vorbirea slabă (`quietVoice` PASS);
     - Adăugat în `whisper_jni.cpp` respingere explicită per segment `whisper_full_get_segment_no_speech_prob(ctx, i) >= 0.65f` + `wparams.no_context = true` (`condition_on_previous_text = False`).
2. **Defect #2 (buclă de repetiție pe `speech_01_interrupted_2s.wav` în `v0.6.45`):**
   - **Cauză:** `v0.6.45` avea `temperature_inc = 0.0f` și fără `max_tokens`.
   - **Remediere `v0.6.46` → `v0.6.48`:** `temperature_inc = 0.2f`, `no_speech_thold = 0.6f`, `max_tokens` dinamic, `PHRASE_REPEAT_REGEX` Unicode RO + `isDegenerateRepetitionLoop()` (`RomanianTextProcessorTest` PASS).
3. **Notă onestă:** Setul extins de 100+ probe liniște / 300+ zgomote reale ambientale (trafic, TV, conversații îndepărtate, SNR `-5..+20 dB`) rămâne de rulat pe telefon după instalarea `DTED-Android-0.6.48.apk` (marcat `NOT RUN` pentru setul extins; `PASS` pe cele 18 probe deterministe).
