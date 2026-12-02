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
