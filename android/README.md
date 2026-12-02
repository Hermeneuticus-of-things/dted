# D&TED pentru Android

Varianta nativă Android (Kotlin + Material 3) a aplicației **D&TED — Dictare și transcriere în limba română**.

## Ce face
- **Dictare continuă în limba română (`ro-RO`, offline-first)** cu afișare live a cuvintelor pe măsură ce vorbești.
- **Culori calde Hallmark (Luminos și Întunecat)** aliniate cu D&TED Desktop și Pneuma Soft.
- **Comenzi vocale românești** (`punct`, `virgulă`, `paragraf nou`, `rând nou`, `semn de întrebare`, `ghilimele`, plus comanda izolată `șterge ultima propoziție` / `șterge asta`).
- **Termeni personalizați** și curățare automată a diacriticelor (`ş/ţ` → `ș/ț`) și bâlbâielilor.
- **Bulă flotantă + Serviciu de Accesibilitate** — dictezi în orice aplicație de pe telefon, fără a scrie vreodată în câmpuri de parolă/PIN.

## Compilare locală

```bash
cd android
./gradlew testDebugUnitTest assembleRelease
```

APK-ul rezultat se află în `android/app/build/outputs/apk/release/app-release.apk`.
