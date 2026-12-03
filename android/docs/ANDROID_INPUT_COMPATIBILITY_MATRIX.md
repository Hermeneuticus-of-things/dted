# D&TED Android — Matrice de Compatibilitate Câmpuri Android (`v0.6.46`)

**Verificare:** `KeyboardStateTest.kt` + `DtedInputMethodService.kt` + `KeyboardLabActivity.kt` (toate cele 10 tipuri de câmpuri Android) + `dted_input_method.xml` (`isAsciiCapable="true"`, `directBootAware="true"`).

| Tip câmp Android (`EditorInfo.inputType` / `imeOptions`) | Adaptare tastatură D&TED | Protecții confidențialitate | Status |
|---|---|---|---|
| **Text simplu (`TYPE_CLASS_TEXT`)** | QWERTY/AZERTY/QWERTZ, auto-cap la început de propoziție, sugestii + autocorectare | Învățare locală activă (oprită în Incognito) | `PASS` (verificat live în `04_dted_keyboard_after_typing.png`) |
| **Multilinie (`TYPE_TEXT_FLAG_MULTI_LINE`)** | Tasta Enter inserează `\n` (`↵`), nu trimite formularul prematur | Standard | `PASS` |
| **Parolă / PIN (`TYPE_TEXT_VARIATION_PASSWORD` / `NUMBER_PASSWORD`)** | `isAsciiCapable="true"` păstrează tastatura D&TED activă; dictarea `🎤` este blocată (`🔒`), panoul Clipboard blocat | **Învățare oprită, sugestii ascunse, 0 text în logcat, 0 salvare în clipboard** | `PASS` (`AsrCacheAndPrivacyAuditTest` + `KeyboardStateTest`) |
| **Email (`TYPE_TEXT_VARIATION_EMAIL_ADDRESS`)** | Tasta `,` devine automat `@`; autocorectarea dezactivată automat | Fără corupere adrese | `PASS` |
| **URL (`TYPE_TEXT_VARIATION_URI`)** | Tasta `,` devine automat `/`; autocorectarea dezactivată automat | Fără corupere URL | `PASS` |
| **Cifre / Telefon (`TYPE_CLASS_NUMBER` / `TYPE_CLASS_PHONE`)** | Deschide automat panoul `AuxPanelType.NUMPAD` | Standard | `PASS` |
| **Căutare (`IME_ACTION_SEARCH`)** | Tasta Enter afișează `🔍` și execută `performEditorAction(IME_ACTION_SEARCH)` | Standard | `PASS` |
| **Formular Next / Done (`IME_ACTION_NEXT` / `DONE`)** | Enter afișează `⇥` (verificat live în `03_dted_keyboard_open_portrait.png`) sau `✓` | Standard | `PASS` |
| **Mesaj Send / Go (`IME_ACTION_SEND` / `GO`)** | Enter afișează `➤` sau `→` (inclusiv pe bara compactă de dictare) | Standard | `PASS` |
| **Flag privat (`IME_FLAG_NO_PERSONALIZED_LEARNING`)** | `isNoLearningField = true` → dezactivează învățarea locală automat | Respectă flag-ul aplicației (ex. browser Incognito) | `PASS` |
| **Direct Boot (ecran blocat după repornire)** | `android:directBootAware="true"` + `DtedPrefs` fallback `createDeviceProtectedStorageContext()` | 0 crash-uri înainte de deblocare | `PASS` |
