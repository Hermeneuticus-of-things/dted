# D&TED Android — Audit Accelerare Hardware (CPU / GPU / NPU)

**Arie:** exclusiv aplicația nativă Android (`LocalWhisperEngine.kt`, `SettingsActivity.kt`, APK `arm64-v8a`).  
**Dispozitiv real auditat:** **vivo V2454DA** (conectat prin USB ADB).  
**Versiune auditată:** D&TED Android `v0.6.40`.

---

## 1. Inventar hardware confirmat pe telefonul real (`vivo V2454DA`)

Date extrase direct prin `adb shell` de pe dispozitiv:

| Proprietate | Valoare reală confirmată |
|---|---|
| **Model dispozitiv** | `vivo V2454DA` |
| **SoC** | `QTI SM8750` (**Qualcomm Snapdragon 8 Elite**, 8 nuclee `arm64-v8a`) |
| **Sistem de operare** | Android 17 (SDK 37) |
| **Ecran** | `1080 × 2376` |
| **Temperatură baterie (idle)** | `30,4 °C` |
| **Servicii NPU/DSP prezente în OS** | `vendor.qti.hardware.dsp.IDspService/default`, `vendor.vivo.hardware.npu.vvcp.INpuVivoAiVcp/default` |
| **Biblioteci Qualcomm QNN prezente în `/vendor/lib64`** | `/vendor/lib64/hcnnqnn/libQnnHtp.so`, `libQnnHtpV79Stub.so` (**Hexagon HTP v79**) |

---

## 2. Inventar biblioteci native efectiv incluse în APK-ul D&TED

Inspecție directă pe `lib/arm64-v8a/` din APK (`DTED-Android-0.6.39.apk` / `0.6.40.apk`):

- `libonnxruntime.so`
- `libsherpa-onnx-c-api.so`
- `libsherpa-onnx-cxx-api.so`
- `libsherpa-onnx-jni.so`

**Constatare critică:**
- APK-ul folosește `sherpa-onnx-2.0.3.aar`, care **NU** include Qualcomm QNN Execution Provider (`libQnnHtp.so` / `onnxruntime-qnn`).
- Pe Android 15+ (inclusiv Android 17 / SDK 37 pe vivo V2454DA), **NNAPI este oficial deprecătat de Android** și nu oferă telemetrie per-operator care să confirme rularea pe Hexagon HTP v79.
- Prin urmare:
  - **CPU (`6` fire pe SoC cu 8 nuclee)** este **singurul backend confirmat** în build-ul actual.
  - **NNAPI** este tratat strict ca **„solicitat / neconfirmat (posibil mixt/CPU)”** cu fallback automat la CPU în caz de eroare la inițializare.
  - **NPU / GPU** sunt marcate onest ca **neconfirmate** — interfața nu mai afișează niciodată „NPU activ” fără dovadă hardware reală.

---

## 3. Remedieri implementate (`v0.6.38` → `v0.6.40`)

1. **Telemetrie onestă (`LocalWhisperEngine.AcceleratorTelemetry`)**:
   - Separă `requestedProvider`, `initializedProvider`, `confirmedExecution`, `didFallbackToCpu`, `fallbackReason`, `threads`, `lastDecodeMs`, `avgDecodeMs`.
2. **Cheie de cache compusă (`RecognizerCacheKey(modelId, language, provider)`)**:
   - Corectat bug-ul din `SharedRecognizer.getOrLoad()` care verifica doar `modelId` — schimbarea limbii (`RO`/`EN`/`FR`) sau a provider-ului (`CPU`/`NNAPI`) invalidează imediat cache-ul și reinițializează recognizer-ul corect.
3. **Panou de diagnostic hardware în `SettingsActivity` (Secțiunea 6.5)**:
   - Afișează direct în aplicație: Motor, Model solicitat vs. activ (cu avertizare de fallback), Runtime (`sherpa-onnx 2.0.3`), Backend solicitat, Hardware detectat (`Build.SOC_MODEL`, nuclee, ABI), Accelerator confirmat, Execuție, Fallback CPU + motiv, Timp decode (ultim / mediu), Memorie proces (PSS MB), Stare termică (`PowerManager.currentThermalStatus`).

---

## 4. Calea reală către accelerare NPU confirmată (Hexagon HTP)

Pentru a activa real NPU-ul Snapdragon 8 Elite (Hexagon HTP v79) pe dispozitive Qualcomm în versiuni viitoare:
1. Compilare `onnxruntime` cu **QNN Execution Provider** (Qualcomm AI Engine Direct SDK) sau migrare parțială pe **LiteRT / Qualcomm AI Hub** pentru modele cuantizate compatibile HTP (`int8` static shapes — Whisper encoder + Parakeet encoder).
2. Validare prin profilare QNN (`qnn-profile-viewer` / telemetrie EP) care confirmă procentul de noduri executate pe `HTP` vs. fallback `CPU`.
3. Până atunci, **CPU (6 fire) pe Snapdragon 8 Elite** rămâne modul implicit recomandat: stabil, determinist, fără degradare de acuratețe și fără overhead de compilare graf NNAPI.
