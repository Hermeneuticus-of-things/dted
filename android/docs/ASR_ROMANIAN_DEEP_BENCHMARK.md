# D&TED Android — Benchmark Profund de Limbă Română și Multilingvism (`v0.6.48`)

| Dimensiune evaluată | Rezultat verificat | Metodă / Status |
|---|---|---|
| **WER / CER evaluare model (`IonGrozea/whisper-large-v3-turbo-ro`)** | **`6,30% WER` / `2,08% CER`** (raw `6,59% WER` / `2,14% CER`, 2.000 mostre românești) | Date model card Apache-2.0 (`Q4_0` / `Q5_0` / `Q8_0`) |
| **Diacritice românești (`ă, â, î, ș, ț` NFC)** | Păstrate corect în transcrierea reală pe `vivo X200 Ultra` (*„și”, „atenție”, „să”, „că”, „dacă”, „pusă”, „îngreșești”*); `RomanianTextProcessor.normalizeDiacritics()` convertește orice sedilă `ş/ţ` → `ș/ț` | `PASS` (telefon + `RomanianTextProcessorTest`) |
| **Vorbire spontană rapidă + `+10 dB SNR` (`ro_03_snr10_8s.wav`, `ro_04_24s.wav`)** | Transcrisă fluent (`2.052 ms` / `6.489 ms`), 0 halucinații YouTube; code-switching englez (*„root cause-urile”* → *„rude cozurile”*, *„UI/UX”* → *„cris ux”*) remediabil prin **Setări → Termeni personali** | `PASS` (cu limitare code-switching documentată) |
| **Corectare ortografică & morfologie (`LocalDictionary`)** | 20/20 perechi confuzabile RO (`sa/s-a`, `sau/s-au`, `ia/i-a`, `la/l-a`, `neam/ne-am`, `mai/m-ai`, `cea/ce-a`, `niciun/nici un`, `nicio/nici o`, `odată/o dată`, `copii/copiii`, `fii/fi`) + 14 termeni tehnici protejați (`0` false positives) | `PASS` (`RomanianLinguisticAuditTest`) |
| **Multilingvism (FR / EN)** | Suportat prin arhitectura de bază `whisper-large-v3-turbo` (`language="fr"` / `"en"` sincronizat cu subtipul IME); benchmark WER dedicat FR/EN pe telefon marcat **`NOT RUN`** (prioritatea campaniei a fost RO) | `UNCONFIRMED` pentru WER exact FR/EN după fine-tuning RO |
