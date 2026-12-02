# D&TED pentru Android (Tastatură + Dictare 100% Locală, ZERO Google)

Aplicație nativă Android (Kotlin + Material 3) și **tastatură completă Android (IME)** pentru **D&TED — Dictare și transcriere în limba română**, construită pentru confidențialitate totală:

- **100% local, ZERO Google**: folosește motorul local **`sherpa-onnx` + Whisper ONNX (`language="ro"`)** direct pe procesorul telefonului (`arm64-v8a`). Nu folosește `SpeechRecognizer`, nu necesită Google Play Services și nu trimite niciun octet pe internet.
- **Tastatură completă D&TED (`DtedInputMethodService`)** utilizabilă în **Telegram, WhatsApp, SMS, Note, browser** sau orice altă aplicație:
  - Aspect curat (inspirat din OpenBoard / Simple Keyboard / SwiftKey) pe paleta caldă **Hallmark** (Luminos și Întunecat);
  - Rând dedicat de diacritice românești (`ă â î ș ț „ ”`), `123`/simboluri, Shift / Caps Lock, Backspace cu repetare;
  - **Bară D&TED**: `● D&TED` (dictare vocală locală), mod **`Direct` / `Revizuire`** (poți verifica și modifica textul dictat înainte de inserare), **`Copiază`**, **`Lipește`**, **`Șterge`**, schimbare tastatură (`🌐`);
  - Blochează automat dictarea vocală în câmpurile de parolă / PIN.
- **Descărcare o singură dată sau import USB 100% offline**: alegi **Whisper Base RO (207 MB)**, **Whisper Turbo RO (563 MB)** sau imporți cele 3 fișiere ONNX direct din telefon/USB.

## Instalare pe telefon (inclusiv fără Google)

1. Instalează **`DTED-Android-0.6.20.apk`**.
2. Deschide aplicația **D&TED** și apasă **Descarcă Base (207 MB)** sau **Descarcă Turbo (563 MB)** (sau **Importă model USB/local**).
3. Apasă **1. Activează tastatura** → bifează **Tastatură D&TED (Română local)**.
4. Apasă **2. Alege tastatura D&TED** → selectează **Tastatură D&TED** și acordă permisiunea de microfon.

## Compilare locală

```bash
cd android
mkdir -p app/libs
curl -fsSL -o app/libs/sherpa-onnx-2.0.3.aar \
  https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.3/sherpa-onnx-2.0.3.aar
./gradlew testDebugUnitTest assembleRelease
```

APK-ul rezultat se află în `android/app/build/outputs/apk/release/app-release.apk`.
