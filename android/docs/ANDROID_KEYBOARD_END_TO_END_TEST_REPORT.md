# D&TED Android — Raport Testare End-to-End Tastatură și Integrare Android (`v0.6.45`)

**Dispozitiv fizic testat:** `vivo X200 Ultra` (`V2454DA`, OriginOS 7 / Android 17 SDK 37).  
**APK validat:** `DTED-Android-0.6.45.apk` (`5,97 MB`, `versionCode=45`, `versionName=0.6.45`).  
**Suite unitare JVM:** **39/39 PASS** (`gradlew testDebugUnitTest`).

---

## 1. Compatibilitate universală Android (API 26–37, orice producător)

| Cerință Android IME & Sistem | Implementare în `v0.6.45` | Status verificare |
|---|---|---|
| **Direct Boot (ecran blocat / repornire)** | `android:directBootAware="true"` pe `DtedInputMethodService` + fallback `createDeviceProtectedStorageContext()` în `DtedPrefs.kt` când `!UserManager.isUserUnlocked`. | `PASS` (manifest + cod + build) |
| **Compatibilitate câmpuri parolă / email / URL / sistem** | `android:isAsciiCapable="true"` și `android:supportsSwitchingToNextInputMethod="true"` + `languageTag` BCP-47 (`ro-RO`, `fr-FR`, `en-US`) și `subtypeId` stabile în `dted_input_method.xml`. | `PASS` (verificat pe `vivo X200 Ultra` `dumpsys input_method`) |
| **Android 15–17 Edge-to-Edge (bara de gesturi / 3 butoane)** | `ViewCompat.setOnApplyWindowInsetsListener` în `DtedInputMethodService.onCreateInputView()` pentru `navigationBars() or displayCutout()` + `onEvaluateFullscreenMode() = false`. | `PASS` |
| **Sincronizare subtipuri limbă sistem** | `onCurrentInputMethodSubtypeChanged()` mapează `ro/fr/en` prin `ImeSetupHelper.subtypeLocaleToLangCode()`. | `PASS` (`ImeSetupHelperTest`) |
| **Activare și setare implicită (default) pe orice OEM** | `ImeSetupHelper.kt` detectează live `enabled` și `default` (API 26–33 `Settings.Secure` + API 34+ `currentInputMethodInfo`), cu profiluri dedicate Samsung One UI, Xiaomi HyperOS/MIUI, vivo OriginOS, OPPO/OnePlus ColorOS, Huawei/Honor, Pixel și AOSP, plus fallback-uri sigure la toate Intent-urile `Settings.ACTION_*`. | `PASS` (`ImeSetupHelperTest` + verificat pe vivo X200 Ultra: `DEFAULT = com.dted.android/.DtedInputMethodService`) |
| **Descărcare 100% automată model implicit de pe GitHub** | `AutoModelProvisioner.kt` pornește automat la deschiderea `MainActivity`, `SettingsActivity` și `DtedInputMethodService`, descarcă `ggml-whisper-turbo-ro-q4_0.bin` din `Hermeneuticus-of-things/dted` (`models-ro-ggml-v2`) și curăță modelele vechi. | `PASS` (verificat pe vivo X200 Ultra: model descărcat și activat automat fără intervenție manuală) |
| **Auto-actualizare APK din aplicație** | `AndroidAppUpdater.kt` + `FileProvider` (`file_paths.xml`, `REQUEST_INSTALL_PACKAGES`) — verifică release-urile `android-v*` de pe GitHub și pornește instalatorul nativ Android. | `PASS` (`AndroidAppUpdaterTest` + integrat în `SettingsActivity`) |

---

## 2. Verificări funcționale executate pe dispozitivul fizic (`vivo X200 Ultra`)

| Verificare pe telefon real | Rezultat măsurat | Status |
|---|---|---|
| Instalare și versiune (`dumpsys package com.dted.android`) | `versionCode=45`, `versionName=0.6.45`, `RECORD_AUDIO: granted=true` | `PASS` |
| Activare & Tastatură implicită (`settings get secure`) | `default_input_method = com.dted.android/.DtedInputMethodService`, `imeToken` activ în `dumpsys input_method` | `PASS` |
| Pornire `MainActivity` (`am start -W`) | `LaunchState: WARM`, `TotalTime: 62 ms`, 0 erori | `PASS` |
| Pornire `SettingsActivity` (`am start -W`) | `LaunchState: WARM`, `TotalTime: 292 ms`, 0 erori | `PASS` |
| Pornire `KeyboardLabActivity` (`am start -W`) | `LaunchState: COLD`, `TotalTime: 134 ms`, benchmark 4 clipuri finalizat | `PASS` |
| Stabilitate & Crash-uri (`logcat -b crash -d`) | `ZERO_CRASHES_IN_CRASH_BUFFER` | `PASS` |
| Teste lingvistice, predicție, autocorectare, Glide Typing, confidențialitate | **39/39** teste unitare (`RomanianLinguisticAuditTest`, `RomanianTextProcessorTest`, `GlideTypingAuditTest`, `KeyboardStateTest`, `SmartKeyboardFeaturesTest`, `AsrCacheAndPrivacyAuditTest`, `OfflineEngineSupportTest`, `ImeSetupHelperTest`, `AndroidAppUpdaterTest`) | `PASS` |
