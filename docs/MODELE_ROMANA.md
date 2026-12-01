# Modelele de transcriere pentru limba română — măsurători și recomandări

## Audit dictare pe 4 niveluri de dificultate lingvistică (v0.6.16, 01.12.2026)

Benchmark reproductibil pe **238 de cuvinte (134 s audio)** sintetizate cu voce românească clară (`XTTS-v2-romanian-v2`, 16 kHz, CUDA `float16`), împărțite pe 4 niveluri de greutate lingvistică:

- **Nivel 1 — Vorbire curentă** (53 cuvinte): propoziții simple de zi cu zi.
- **Nivel 2 — Proză literară / carte** (63 cuvinte): diacritice dense (`ă, â, î, ș, ț`), cratime (`într-o`, `ne-am`), timpuri compuse.
- **Nivel 3 — Tehnic, juridic și economic** (59 cuvinte): *criptografie, jurisprudență, confidențialitate, amortizare, infrastructură, disponibilitate* + procent (*„treizeci și cinci la sută”* — modelele îl scriu corect `35%`, ceea ce adaugă 5 diferențe de formatare în WER brut, nu erori reale).
- **Nivel 4 — Filozofie, concepte rare și nume proprii** (63 cuvinte): *Hermeneutica, Mircea Eliade, Lucian Blaga, epistemologică, fenomenologică, metafizică, ireductibilă, Aristotel, Constantin Brâncuși, sculpturală, transcendentală*.

### Ce s-a descoperit

1. **Motoarele `whisper-turbo-ro-en-ct2` (eek) și `large-v3-turbo-ct2` (standard) sunt foarte bune în română** pe audio continuu: doar **2/238 erori reale (0,8%)** chiar și incluzând filozofie și nume proprii (0/53 la Nivel 1, 0/63 la Nivel 2, 0/59 reale la Nivel 3, 2/63 la Nivel 4).
2. **`large-v3-turbo-ro-ct2` (TransferRapid / Common Voice)** taie masiv textul lung (**87,8% WER** pe fișier, **73,9%** la dictare) — nu trebuie folosit la dictare de carte.
3. **Cauza ratărilor la dictare (până în v0.6.15)** nu era modelul, ci segmentarea dură la `2,0 s` (care tăia cuvintele lungi la mijloc: *așterneau → aș-/târneau*, *oglindeau → oglin-/iau*, *pachetelor → ketelor*, *epistemologică → epistemologă/logică*), combinată cu `beam_size=1` pe bucata finală și lipsa contextului frazei anterioare.

### Soluția livrată în v0.6.16 (prin `program.zip`, aplicabilă direct pe instalările existente)

- **Segmentare pe pauze naturale (`ui_dictare.py`)**: afișarea provizorie live rămâne rapidă (`1,0 s`, `beam=1`), dar bucata finală așteaptă o pauză naturală (până la `4,5 s` pauză clară, `4,5–7,5 s` micro-pauză între cuvinte, plafon `7,5 s`).
- **Decodare îmbunătățită + context continuu (`motor.py`)**: bucata finală de dictare folosește `beam_size=3`, primește ultimele ~160 de caractere dictate în `initial_prompt` și aplică praguri anti-halucinație (`no_speech_threshold=0.6`, `compression_ratio_threshold=2.2`).

### Rezultate măsurate — ÎNAINTE vs. DUPĂ (cuvinte greșite / total)

| Motor și mod | Nivel 1 (53) | Nivel 2 Literar (63) | Nivel 3 Tehnic (59) | Nivel 4 Filozofie (63) | WER brut | **Erori reale** | Timp calcul |
|---|---|---|---|---|---|---|---|
| **`whisper-turbo-ro-en-ct2`** — Fișier (referință) | 0/53 (0,0%) | 0/63 (0,0%) | 0/59 reale (5/59 `35%`) | 2/63 (3,2%) | 2,9% | **2/238 (0,8%)** | 5,0 s |
| **`whisper-turbo-ro-en-ct2`** — Dictare ÎNAINTE (v0.6.15) | 3/53 (5,7%) | 9/63 (14,3%) | 4/59 reale (9/59 brut) | 6/63 (9,5%) | 11,3% | **22/238 (9,2%)** | 15,0 s |
| **`whisper-turbo-ro-en-ct2`** — **Dictare DUPĂ (v0.6.16)** | **2/53 (3,8%)** | **1/63 (1,6%)** | **1/59 reale** (6/59 brut) | **2/63 (3,2%)** | **4,6%** | **6/238 (2,5%)** | **10,3 s** |
| **`large-v3-turbo-ct2`** — Dictare ÎNAINTE (v0.6.15) | 11/53 (20,8%) | 20/63 (31,7%) | 18/59 reale (23/59 brut) | 94/63 (149,2% haluc.) | 62,2% | **143/238 (60,1%)** | 49,6 s |
| **`large-v3-turbo-ct2`** — **Dictare DUPĂ (v0.6.16)** | **1/53 (1,9%)** | **4/63 (6,3%)** | **0/59 reale** (5/59 brut) | **7/63 (11,1%)** | **7,1%** | **12/238 (5,0%)** | **15,0 s** |
| `large-v3-turbo-ro-ct2` — Fișier / Dictare | 51/53 / 41/53 | 59/63 / 55/63 | 49/59 / 36/59 | 50/63 / 44/63 | 87,8% / 73,9% | inutilizabil pe lung | — |

### Comparație cu motoarele locale noi din 2025–2026 (testate real pe aceleași 238 cuvinte)

| Loc | Motor testat real | Dimensiune | Nivel 1 (53) | Nivel 2 (63) | Nivel 3 (59) | Nivel 4 (63) | **Erori reale** | WER brut | Observații din teste reale |
|---|---|---|---|---|---|---|---|---|---|
| 1 | **`whisper-turbo-ro-en-ct2` (implicit D&TED)** | **788 MB** | **0/53** | **0/63** | **0/59 reale** | **2/63** | **2/238 (0,8%)** *(dictare: 6/238)* | **2,9%** *(4,6%)* | **Campion absolut**: cel mai bun vocabular RO, diacritice 100%. |
| 2 | `large-v3-turbo-ct2` (standard D&TED) | 1,6 GB | 0/53 | 0/63 | 0/59 reale | 2/63 | 2/238 (0,8%) *(dictare: 12/238)* | 2,9% *(7,1%)* | Bun pe fișier; la dictare ratează de 2× mai mult decât `eek`. |
| 3 | `NVIDIA Canary-1B-v2` (ONNX, 2025/2026) | ~1,1 GB | 0/53 | 2/63 | 0/59 reale | 2/63 | 4/238 (1,7%) *(dictare: 15/238)* | 3,8% *(8,4%)* | Cel mai bun non-Whisper, dar ratează *oglindau, dialuri, aleia, reului, massa*. |
| 4 | `BuzzASR/romanian` (EMNLP 2026, v3) | ~3,1 GB | 0/53 | 4/63 | 0/59 reale | 4/63 | 8/238 (3,4%) | 5,5% | De 4× mai multe erori reale (*aleia, părintea verea, cuplindă, instantin brâncuș*). |
| 5 | `Systran/faster-whisper-large-v3` (full) | 3,0 GB | 0/53 | 0/63 | 6/59 reale | 2/63 | 8/238 (3,4%) *(dictare: 40/238)* | 5,5% *(18,9%)* | Pierde diacritice pe Nivel 3 și halucinează la dictare (*„următoarea mea rețetă”*). |
| 6 | `NVIDIA Parakeet-TDT-0.6B-v3` (ONNX) | ~650 MB | 1/53 | 6/63 | 0/59 reale | 2/63 | 9/238 (3,8%) *(dictare: 23/238)* | 5,9% *(11,8%)* | Rapid, dar vocabular RO slab (*spredealuri, pămân*) și a schimbat limba în italiană (*buona diminiazza*). |
| 7 | `Qwen/Qwen3-ASR-1.7B` (Alibaba, 2026) | ~3,5 GB | 3/53 | 9/63 | 2/59 reale | 5/63 | 19/238 (8,0%) | 10,1% | Pierde diacritice (*buna, linistită, brancus*) și deformează cuvinte (*amințirile, pacițelor, hermeneeutica*). |

**Concluzie verificată:** niciunul dintre motoarele noi 2025–2026 nu a depășit `whisper-turbo-ro-en-ct2` pe acuratețea cuvintelor în limba română; câștigul real la dictare (−73% erori) a venit din segmentarea pe pauze naturale, `beam=3` și contextul continuu livrate în `v0.6.16`.

## REZULTAT FINAL (24.10.2026): eek câștigă — model implicit din v0.4.0

| Model | Carte (30 s) | Total | Viteză | Dimensiune |
|---|---|---|---|---|
| **eek whisper-turbo-ro-en (ales)** | **5,4%** | **5,8%** | 1,3 s | 788 MB |
| standard large-v3-turbo | 12,2% | 10,9% | 1,6 s | 1,6 GB |
| TransferRapid turbo_ro | 47,3% | 37,0% | 0,7 s | 1,6 GB |

Accesul la eek (gated) a fost aprobat la 24.10 seara; modelul e instalat în
`%LOCALAPPDATA%\Dictare&Transcriere Română\model\whisper-turbo-ro-en-ct2`
și e **implicit** (config `model_preferat=auto` îl alege primul).

## Măsurătorile inițiale (24.10.2026, pe o placă video NVIDIA cu CUDA, float16)

Mostre: voce românească sintetizată cu [XTTS-v2-romanian-v2](https://huggingface.co/eduardem/xtts-v2-romanian-v2)
(vocile Georgel/Costel, cele mai bune), un pasaj de carte de 30 s + 3 propoziții scurte.
Text cunoscut → WER (rata cuvintelor greșite) calculat cuvânt cu cuvânt.

| Model | WER total | Carte (30 s) | Scurte | Viteză (30 s audio) |
|---|---|---|---|---|
| **Whisper large-v3-turbo (standard)** | **15,0%** | 12,2% | 0–50% | 2,5 s |
| large-v3-turbo_ro (fine-tunat RO, [TransferRapid](https://huggingface.co/TransferRapid/whisper-large-v3-turbo_ro)) | 37,0% | 47,3% | 0–12% | 0,7 s |

Pe fișierul uman curat (18 s, dictare de probă): standard **0%** WER.

## Concluzia (pentru dictare de CARTE)

**Modelul standard (large-v3-turbo) rămâne implicit.** Fine-tunatul
românesc, deși are WER 4,69% pe benchmark-ul Common Voice 20 (clipuri de ~5 s),
**taie textul lung**: oprește generația devreme (antrenat doar pe clipuri scurte)
— inacceptabil pentru dictarea de cărți. E disponibil ca opțiune în
Setări → „Cum transcrie”, pentru clipuri scurte.

Alegerea se face din **Setări → „Cum transcrie” → Modelul de transcriere**;
„Automat” = standardul. Diacriticele cu sedilă (ş/ţ) se repară automat la
afișare (`text_ro.repara_diacritice`).

## Ce am încercat și am reținut

- **[TransferRapid/whisper-large-v3-turbo_ro](https://huggingface.co/TransferRapid/whisper-large-v3-turbo_ro)** — descărcat, convertit CT2 float16, inclus ca opțiune. Licență CC-BY-NC-4.0 (necomercial).
- **[eek/whisper-turbo-ro-en](https://huggingface.co/eek/whisper-turbo-ro-en)** — cel mai bun raportat pe română vorbită (WER 7,9 mediu pe 9 seturi, MIT, conversie CT2 inclusă), dar **cu acces restricționat**: cere „Request access” pe pagina HuggingFace. După aprobare: descarcă folderul `ctranslate2-int8` și copiază-l în `%LOCALAPPDATA%\Dictare&Transcriere Română\model\whisper-turbo-ro-en-ct2` — apare singur ca opțiune (adaugă-l în `MODELE_TRANSCRIBERE`).
- **[Systran/faster-whisper-large-v3](https://huggingface.co/Systran/faster-whisper-large-v3)** — modelul complet large-v3 (nu turbo): potențial mai precis, de ~2–3× mai lent; de testat ca opțiune viitoare.

## Cum îți faci propriul fine-tuning (pentru text lung de carte)

Rețetă (detalii: [ghidul HuggingFace](https://huggingface.co/blog/fine-tune-whisper)):

1. **Date**: [Common Voice română](https://commonvoice.mozilla.org/ro) + texte lungi proprii
   (cel mai important: clipuri **lungi**, ca să nu învețe să taie); sau
   [eduardem/romanian-speech-v2](https://huggingface.co/datasets/eduardem/romanian-speech-v2) (360 h).
2. **Antrenare**: `transformers` + `peft` (LoRA), bază `openai/whisper-large-v3-turbo`,
   2–5 epoci, lr ~1e-5, pe GPU ≥16 GB.
3. **Conversie**: `ct2-transformers-converter --model modelul-ro --output_dir model-ro-ct2 --quantization float16`
   (+ `tokenizer.json`/`preprocessor_config.json` din modelul de bază).
4. **Instalare**: folderul în `%LOCALAPPDATA%\Dictare&Transcriere Română\model\`, apoi apare în Setări.

## Probele de acuratețe (reproductibile)

Mostrele au fost generate local (nu se publică), iar scriptul de WER
compară oricare două foldere de modele. TTS-ul de generat mostre românești:
rulează cu XTTS-v2-romanian-v2 într-un mediu Python local separat.
