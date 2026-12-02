# Roadmap D&Ted Keyboard (Android)

Direcția de dezvoltare pentru **D&Ted Keyboard**: o tastatură Android completă, 100% privată (0% Google, procesare locală), la nivelul SwiftKey / Gboard ca fluiditate, cu avantajul distinctiv al dictării locale D&Ted.

## Nivelul 1 – Tastatură completă & dictare locală solidă
- [x] IME Android nativ (`DtedInputMethodService`) cu scriere directă în orice aplicație (WhatsApp, Telegram, SMS, Note).
- [x] Motor local 100% offline (`sherpa-onnx`): **Whisper Turbo RO** (română strictă), **Parakeet TDT v3** (multi-limbă rapid), **Whisper Base RO**.
- [x] Dictare continuă live la pauze + filtru anti-halucinații (respinge click-uri de ecran, taie liniștea, elimină frazele fantomă YouTube și alfabetul chirilic).
- [x] Mod Compact de dictare (~52 dp) + bară minimalistă stil SwiftKey (`RO/EN`, `⚙ Setări`, buton mic `🎤`, `↵` normal).
- [x] Setări separate (`SettingsActivity`), Temă Sistem / Luminos / Întunecat (Hallmark), protecție câmpuri parolă/PIN, swipe pe `Space` pentru cursor, dublu-spațiu → `. `, long-press diacritice/cifre, rând opțional de cifre.
- [ ] Multilingv complet: `RO / FR / EN`, layout-uri `QWERTY`, `AZERTY`, `QWERTZ`, `NumPad` separat.
- [ ] Clipboard inteligent local (istoric, fixare/pin, șabloane / text shortcuts) + panou Emoji & simboluri.
- [ ] Mod One-Handed (stânga/dreapta), **redimensionare vectorială fluidă (Vector Resizable)** și Mod Incognito + ștergere date personale.

## Nivelul 2 – Tastare inteligentă 100% locală
- [ ] Dicționare locale **RO + FR + EN** + import termeni din manuscrise.
- [ ] Predicții contextuale (3 sugestii) + autocorectare locală cu Undo.
- [ ] **Glide Typing** (glisare peste litere, 100% local — motor propriu sau `libswipetype` evaluat).
- [ ] Comutare automată a dicționarului între limbi (RO ↔ FR ↔ EN).

## Nivelul 3 – Experiență premium
- [ ] Editor vizual de layout, Floating & Split/Thumb avansat, layout extins tabletă (`Ctrl`, `Alt`, săgeți).
- [ ] Optimizare NPU (NNAPI / QNN pe Qualcomm Snapdragon) și traducere locală opțională.
