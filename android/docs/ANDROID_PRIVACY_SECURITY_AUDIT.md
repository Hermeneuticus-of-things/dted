# D&TED Android — Audit Confidențialitate și Securitate (`v0.6.47`)

**Principiu arhitectural:** 100% procesare locală pe dispozitiv, **0% Google**, **0% telemetrie**, **0% trimitere de text sau audio în cloud**.

---

## 1. Inventar permisiuni `AndroidManifest.xml`

| Permisiune | Scop unic legitim | Justificare audit |
|---|---|---|
| `RECORD_AUDIO` | Captare locală microfon pentru dictarea vocală `whisper.cpp` (exclusiv local) | `PASS` |
| `INTERNET` | Exclusiv: (1) descărcarea unică a modelului GGML de pe GitHub `Hermeneuticus-of-things/dted`, (2) verificarea manuală „Caută actualizări D&Ted” | `PASS` (0 conexiuni la tastare/dictare) |
| `SYSTEM_ALERT_WINDOW` | Opțional, doar dacă utilizatorul pornește Bula flotantă | `PASS` |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MICROPHONE` + `POST_NOTIFICATIONS` | Exclusiv pentru serviciul opțional `FloatingBubbleService` (cerut de Android 14+) | `PASS` |
| `REQUEST_INSTALL_PACKAGES` | Exclusiv pentru auto-actualizarea APK-ului prin `FileProvider` la cererea explicită a utilizatorului | `PASS` |

---

## 2. Protecția datelor private și a logurilor

| Control de securitate | Verificare efectuată | Status |
|---|---|---|
| **0 conținut dictat/tastat în `logcat`** | Verificat static și prin `AsrCacheAndPrivacyAuditTest.kt` + inspecție reală `logcat` pe `vivo X200 Ultra` (`DtedEngine` loghează exclusiv `len`, `elapsedMs`, `modelId`, niciodată textul). | `PASS` |
| **Câmpuri parolă / PIN / `IME_FLAG_NO_PERSONALIZED_LEARNING`** | Dictarea vocală blocată (`🔒`), panoul Clipboard blocat, învățarea în `LocalDictionary` oprită, sugestiile personale ascunse. | `PASS` |
| **Mod Incognito (`chkIncognito`)** | Dezactivează instant învățarea cuvintelor noi și salvarea în `ClipboardStore`. | `PASS` |
| **Ștergere completă date personale** | Buton dedicat în Setări (`btnClearPersonalData` → `DtedPrefs.clearPersonalData()`) șterge draft-ul, termenii personali, cuvintele învățate și istoricul clipboard. | `PASS` |
| **Direct Boot (`directBootAware="true"`)** | Când telefonul e blocat după repornire (`!UserManager.isUserUnlocked`), `DtedPrefs` citește exclusiv din `DeviceProtectedStorage` fără acces la datele criptate ale utilizatorului. | `PASS` |
| **Funcționare 100% offline după pregătirea modelului** | Tastare, predicție, autocorectare, Glide Typing și dictare `whisper.cpp` nu inițiază nicio cerere de rețea. | `PASS` |
