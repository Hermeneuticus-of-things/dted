# D&TED Android — Audit Captare Audio și VAD (`v0.6.48`)

**Componente auditate:** `LocalWhisperEngine.kt` (`AudioRecord`) + `AudioSignalGuard.kt`.

| Parametru / Verificare | Implementare reală | Constatare & Remediere `v0.6.48` | Status |
|---|---|---|---|
| **Sursă & format `AudioRecord`** | `MediaRecorder.AudioSource.VOICE_RECOGNITION` (fallback `MIC`), `16.000 Hz`, `CHANNEL_IN_MONO`, `ENCODING_PCM_16BIT`, `frameCount = 4096` (verificat în `logcat` vivo X200 Ultra: `return status 0`) | 0 resampling pierzător, 0 erori de inițializare | `PASS` |
| **Garda singleton microfon** | `synchronized(instanceLock)` oprește orice instanță anterioară (`MainActivity` vs `DtedInputMethodService` vs `FloatingBubbleService`) | 0 sesiuni concurente pe microfon | `PASS` |
| **Eliberare resurse audio** | `try/finally` oprește și apelează `recorder.release()` la `stop()` și `onFinishInputView()` (`~AudioRecord mStatus 0` confirmat în logcat) | 0 scurgeri de microfon | `PASS` |
| **Normalizare amplificare (`MAX_GAIN`)** | Redus de la `25,0×` (`+28 dB`) la **`8,0×` (`+18 dB`)** în `v0.6.48` | Nu mai amplifică zgomotul ambiental în halucinații | `PASS` |
| **Filtru VAD spectral (`AudioSignalGuard`)** | `MIN_VOICED_FRAMES = 9` (`>= 180 ms`), `MIN_SPEECH_TO_NOISE = 2,8×`, + nou **`MIN_SPEECH_BAND_RATIO = 0,11f`** (`diffRms / rms`) în `v0.6.48` | Respinge 100% liniștea digitală (`8/8`), click-urile, zgomotul alb, hum-ul 50/100 Hz, acordurile muzicale și huruitul de vânt (`noise_05_wind_rumble`), păstrând 100% vocea slabă (`OfflineEngineSupportTest`) | `PASS` |
| **Bluetooth / Căști cu fir / Apeluri** | `NOT RUN` (fără cască Bluetooth conectată în sesiunea curentă) | De testat fizic cu accesorii audio | `NOT RUN` |
