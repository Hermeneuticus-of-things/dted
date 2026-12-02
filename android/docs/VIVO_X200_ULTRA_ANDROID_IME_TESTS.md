# D&TED Android — Audit Serviciu IME & Tastatură în OriginOS 7 (`vivo X200 Ultra`)

**Dispozitiv:** `vivo X200 Ultra` (`V2454DA`, **OriginOS 7 / Android 17 SDK 37**).  
**Tastatură activă confirmată:** `com.dted.android/.DtedInputMethodService`.  
**Status general IME:** `PASS` (**19/19 teste end-to-end PASS, 0 FAIL, 0 crash/ANR**).

---

## 1. Rezultate suita QA end-to-end pe dispozitiv real (`scripts/dted_qa_suite.py`)

| Zonă verificată pe `vivo X200 Ultra` | Detalii verificate | Rezultat |
|---|---|---|
| **Activare și selecție IME în OriginOS 7** | `default_input_method = com.dted.android/.DtedInputMethodService` | `PASS` |
| **Toate cele 10 tipuri de câmpuri (`KeyboardLabActivity`)** | Text simplu, Multilinie, E-mail (`@`), URL (`/`), Telefon (NumPad), Cifre, Parolă, Căutare (`SEARCH`), Formular (`NEXT`/`DONE`), Mesaj (`SEND`) | `PASS` |
| **Diacritice românești corecte (virgulă dedesubt)** | `ă, â, î, ș (U+0219), ț (U+021B)` prin apăsare lungă + glisare pe `A/I/S/T` și rând dedicat; 0 cedile | `PASS` |
| **Protecție câmpuri sensibile (Parolă / Incognito)** | Dezactivare automată autocorectare, învățare și istoric clipboard pe `TYPE_TEXT_VARIATION_PASSWORD` și Mod Incognito | `PASS` |
| **Preseturi ergonomice & 3 canale feedback** | `Simplă`, `Completă`, `O mână`, `Compactă`, `Personalizată` + Haptic / Vizual / Sonor independente | `PASS` |
| **Latență tastare reală pe OriginOS 7** | **P50 = 10 ms**, **P95 = 18 ms**, **P99 = 28 ms** | `PASS` |
| **Stabilitate / Crash / ANR** | 0 crash-uri, 0 ANR-uri, 0 excepții fatale în `logcat` | `PASS` |
| **Confidențialitate loguri (`Secțiunea 13.1`)** | 0 texte dictate în `logcat` (`AsrCacheAndPrivacyAuditTest` + verificare cod `LocalWhisperEngine.kt`) | `PASS` |

---

## 2. Observații specifice OriginOS 7

- **Instalare APK prin USB (`adb install -r`)**: OriginOS 7 solicită confirmare manuală pe ecran (**Instalează**); dacă ecranul este blocat, `adb install` expiră cu `INSTALL_FAILED_ABORTED`. Copierea APK-ului în `/sdcard/Download/` permite instalare instantanee de pe telefon.
- **Permisiuni runtime**: `RECORD_AUDIO` și `POST_NOTIFICATIONS` sunt acordate și persistente (`granted=true`).
- **Teste de blocare ecran / suspendare prelungită (30 min background)**: `NOT RUN` (rămâne de verificat într-o sesiune de utilizare zilnică cu ecran blocat).
