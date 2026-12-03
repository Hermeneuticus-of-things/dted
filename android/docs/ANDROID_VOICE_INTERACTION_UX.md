# D&TED Android — Experiența de Interacțiune Vocală (Voice UX) (`v0.6.46`)

**Motor unic:** `whisper.cpp` v1.7.5 (`ggml-whisper-turbo-ro-q4_0.bin`, 100% offline, 0% Google, descărcare automată de pe GitHub).

---

## 1. Flux vizual și control al dictării

| Aspect Voice UX | Comportament implementat în `v0.6.46` | Status |
|---|---|---|
| **Acces permanent la dictare (`🎤`)** | Buton auriu `🎤` în dreapta barei superioare; când bara superioară e ascunsă (ex. profil Simplă), `keyRow4Mic` apare automat pe rândul 4 (verificat vizual în [03_dted_keyboard_open_portrait.png](evidence/keyboard-ux/03_dted_keyboard_open_portrait.png)). | `PASS` |
| **Bara compactă de dictare** | Opțională (`chkCompactOnDictate`), pliază tastatura la `52 dp` cu `■ Oprește 0:00`, `⌨` (extinde tastatura fără a pierde textul), `⌫` (șterge ultima frază), `↵` (trimite), `🌐` (schimbă IME). | `PASS` |
| **Stare live fără jargon** | Egalizator vizual live (*„Vorbește…”* / *„Te aud…”* / *„✎ Scriu…”*) — nu afișează niciodată „Whisper”/„Parakeet” în UI (`OfflineEngineSupportTest`). | `PASS` |
| **Protecție P0 împotriva buclelor de halucinație** | Reparat în `v0.6.46` după captura reală [01_dted_keyboard_portrait.png](evidence/keyboard-ux/01_dted_keyboard_portrait.png) (*„de sr-o.numpe de sr-o.numpe…”*): `temperature_inc = 0.2f`, `no_speech_thold = 0.6f`, `max_tokens` proporțional cu durata, plus `RomanianTextProcessor.isDegenerateRepetitionLoop()` care respinge buclele și împiedică otrăvirea `initial_prompt`. | `PASS` (`RomanianTextProcessorTest` PASS) |
| **Comenzi vocale de punctuație în română** | Suport complet în `RomanianTextProcessor.applyVoiceCommands()`: `punct`, `virgulă`, `semnul întrebării`, `semnul exclamării`, `două puncte`, `punct și virgulă`, `rând nou`, `paragraf nou`, `deschide/închide ghilimele`, plus `șterge ultima propoziție` / `șterge asta`. | `PASS` (`RomanianTextProcessorTest`) |
| **Recuperare 1-tap permisiune microfon** | Dacă `RECORD_AUDIO` lipsește la atingerea `🎤` din tastatură, deschide automat `SettingsActivity` cu `EXTRA_REQUEST_MIC = true` (prompt Android instant). | `PASS` |
| **Viteză percepută** | `4 s` vorbire → **`1,46 s`** (`RTF 0,366×`); `8 s` → **`2,42 s`** (`RTF 0,302×`) pe `vivo X200 Ultra`. | `PASS` |
