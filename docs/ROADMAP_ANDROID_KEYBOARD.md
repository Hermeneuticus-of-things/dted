# Roadmap D&Ted Keyboard (Android)

Direcția de dezvoltare pentru **D&Ted Keyboard**: o tastatură Android completă, 100% privată (0% Google, procesare locală), la nivelul SwiftKey / Gboard ca fluiditate, cu avantajul distinctiv al dictării locale D&Ted.

## Nivelul 1 – Tastatură completă & dictare locală solidă (LIVRAT)
- [x] IME Android nativ (`DtedInputMethodService`) cu scriere directă în orice aplicație (WhatsApp, Telegram, SMS, Note).
- [x] Motor local 100% offline (`sherpa-onnx`): **Whisper Turbo RO** (română strictă), **Parakeet TDT v3** (multi-limbă rapid), **Whisper Base RO**.
- [x] Dictare continuă live la pauze + filtru anti-halucinații (respinge click-uri de ecran, taie liniștea, elimină frazele fantomă YouTube și alfabetul chirilic).
- [x] Mod Compact de dictare (~52 dp) + bară minimalistă stil SwiftKey (`RO/FR/EN`, Emoji, Clipboard, Cursor, NumPad, Undo, `⚙ Setări`, buton mic `🎤`, `↵` normal).
- [x] Setări separate (`SettingsActivity`), Temă Sistem / Luminos / Întunecat (Hallmark), protecție câmpuri parolă/PIN, swipe pe `Space` pentru cursor, dublu-spațiu → `. `, long-press diacritice/cifre, rând opțional de cifre.
- [x] Multilingv complet: `RO / FR / EN`, layout-uri `QWERTY`, `AZERTY`, `QWERTZ`, `Colemak`, `Dvorak`, `NumPad` separat.
- [x] Clipboard inteligent local (istoric, fixare/pin, șabloane / text shortcuts) + panou Emoji cu categorii.
- [x] Mod One-Handed (stânga/dreapta), **redimensionare vectorială fluidă (Vector Resizable 80–135%)** și Mod Incognito + ștergere date personale.

## Nivelul 2 – Tastare inteligentă 100% locală (LIVRAT)
- [x] Dicționare locale **RO + FR + EN** (`LocalDictionary`) + import termeni din manuscrise (`.txt` / `.md`).
- [x] Predicții contextuale (bară cu 3 sugestii) + autocorectare locală cu Undo la Backspace.
- [x] **Glide Typing 100% local** (`GlideTypingEngine` + `GlideOverlayView` cu traseu vectorial Hallmark, zero biblioteci proprietare).

## Nivelul 3 – Experiență premium (LIVRAT)
- [x] Panou dedicat Cursor/Editare (`← ↑ ↓ →`, `Select. tot`, `Copiază`, `Taie`, `Lipește`, `Editor`, `A−`/`A+` redimensionare rapidă) + Mod `Split` (degete mari).
- [x] Opțiune accelerare hardware **NNAPI / NPU** cu fallback automat sigur la CPU (6 nuclee pe 8+ cores).


---

## Nivelul 4 — Feedback multi-canal, Adaptare contextuală, Accesibilitate & Confidențialitate extinsă (`v0.6.34`+)

### 1. Confirmarea apăsării (3 sisteme complet independente)
- **Feedback haptic** (`FeedbackManager.HapticLevel`): `Dezactivat`, `Discretă` (10 ms), `Medie` (20 ms), `Puternică` (34 ms), cu reacții distincte pentru tastare, apăsare lungă, selectare diacritică, ștergere și confirmare sugestie (folosind `VibrationEffect.createOneShot` + fallback sistem).
- **Feedback vizual** (`FeedbackManager.VisualStyle`): `Glow`, `Light Flash`, `Border Highlight`, `Ripple`, `Glass`, `Pop-up Preview` și `Dezactivat` — activ inclusiv la selecția diacriticelor (`A → ă/â`, `I → î`, `S → ș`, `T → ț`).
- **Feedback sonor**: activare/dezactivare independentă + volum `0–100%` (`AudioManager.playSoundEffect`).

### 2. Adaptare automată la câmpul activ (`EditorInfo`) & Confidențialitate
- **Telefon / Cifre** → deschide automat `NumPad`.
- **E-mail** → tasta `,` devine `@`.
- **URL / Web** → tasta `,` devine `/`.
- **Enter adaptiv**: `🔍` (Search), `➤` (Send), `→` (Go), `⇥` (Next), `✓` (Done), `↵` (Enter).
- **Protecție `IME_FLAG_NO_PERSONALIZED_LEARNING`**: tratează automat câmpurile private/parole ca Incognito (fără învățare, fără captare în clipboard).

### 3. Gesturi de editare & Accesibilitate
- **Glisare spre stânga pe Backspace (`⌫`)**: șterge un cuvânt întreg.
- **Anulare autocorectare (`↩ original`)**: pastilă rapidă în bara de sugestii imediat după o autocorectură.
- **Reglaj durată apăsare prelungită** (`180–500 ms`), **Mod Contrast Ridicat**, etichete **TalkBack** (`contentDescription`).

### 4. Următoarele etape de evaluare (Nivelul 5)
- Evaluare comparativă sistematică vs. SwiftKey / Gboard pe română (viteză, diacritice, glisare cu benchmark dedicat RO, corecții greșite, autonomie).
- Export/import criptat pentru dicționarul personal & preferințe; teme AMOLED + teme personalizate; dezactivare autocorect per limbă & eliminare individuală cuvinte învățate; detecție automată a limbii în timpul tastării.


---

## Arhitectura de Referință pe 3 Niveluri & Criterii de Acceptanță (`v0.6.35`+)

**Principiu fundamental:** D&Ted trebuie să fie o tastatură excelentă chiar și atunci când utilizatorul nu folosește niciodată dictarea vocală; dictarea rămâne permanent accesibilă, dar experiența de tastare este completă prin ea însăși.

### Livrat în `v0.6.35`
- **Shift & punctuație inteligentă**: toggle independent pentru majuscule automate (`ime_auto_cap`) și dublu-spațiu → `. ` (`ime_double_space_period`); popup rapid de punctuație la apăsare lungă pe `.` adaptat limbii (`„ ”` RO, `« »` FR, `" '` EN); protecție anti-autocorect în câmpurile Email și URL.
- **Bara de spațiu configurabilă**: glisare pe Spațiu comutabilă între `Control cursor`, `Schimbă limba (RO/FR/EN)` și `Dezactivat`.
- **Predicție cuvânt următor & control dicționar**: predicții bigrame locale RO/FR/EN după spațiu (`Bună ` → `ziua / seara / dimineața`), plus apăsare lungă pe orice sugestie pentru ștergerea definitivă din cuvintele învățate (`LocalDictionary.forgetWord`).
- **Caractere speciale Unicode & Emoticoane text**: tab-uri `Ω` (mate, monede, săgeți, ghilimele tipografice) și `☺` (emoticoane text & paranteze tehnice) în panoul Emoji/Simboluri.
- **Economisire baterie & Resetare personalizare**: mod `Economisire baterie` (oprește instant vibrațiile și animațiile) + `Resetează personalizarea` fără pierderea modelelor locale descărcate.

### Organizare produs (3 niveluri)
1. **Nivelul 1 · Esențial**: tastare, glisare, diacritice pe A/I/S/T, autocorect + undo, predicție, punctuație, cursor, emoji, adaptare la câmpul activ, dictare permanentă.
2. **Nivelul 2 · Personalizare**: layout-uri, Vector Resize, moduri (Simplă/Completă/O mână/Compactă/Split), feedback 3 canale (haptic, 6 stiluri vizuale, sunet), teme, rânduri și gesturi configurabile.
3. **Nivelul 3 · Avansat**: clipboard extins, șabloane, simboluri Unicode & profil tehnic, economisire baterie, resetare personalizare, backup local criptat & suport tastatură fizică (următoarea etapă).
