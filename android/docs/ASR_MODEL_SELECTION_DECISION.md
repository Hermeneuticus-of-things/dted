# D&TED Android — Decizia Argumentată de Selecție a Motorului ASR Unic (`v0.6.48`)

## 1. Motorul unic ales pentru distribuția D&TED Android

- **Motor unic:** `whisper.cpp` v1.7.5 (`libdted_whisper.so`, ARM64 NEON + FP16 + DOTPROD, `2,08 MB`).
- **Model unic:** `IonGrozea/whisper-large-v3-turbo-ro` cuantizat GGML `Q4_0` (`ggml-whisper-turbo-ro-q4_0.bin`, `474 MB`, **Apache-2.0**, SHA-256 `55ad00eec976a44e52b2fbdb95552373745ddb0a29172f65b1167335db2542ee`).

## 2. De ce a câștigat față de toți ceilalți candidați (ordinea fidelitate → halucinații → română → Android → licență)

1. **vs. `openai/whisper-large-v3-turbo` (stock):** WER RO aproape înjumătățit (`~11–12%` → `6,30%`), 0 halucinații YouTube pe clipul real de `23,84 s`.
2. **vs. `eek/whisper-turbo-ro-en` (`ft-w12`):** `BLOCKED` de `401 GatedRepoError` pe Hugging Face (date private, fără acces automat reproductibil) + performanță foarte slabă pe franceză.
3. **vs. `surogate/jackrabbit-110m-ro` / `-streaming`:** **RESPINS LEGAL** (`CC BY-NC 4.0`, interzis comercial) + runtime `surogate-speech` / `NeMo-Speech.cpp` fără port Android NDK validat.
4. **vs. `gabrielpirlo/Sped_ParakeetRomanian_110M_TDT-CTC`:** Apache-2.0 excelent pentru română, dar **RO-only** (0 suport FR/EN) și exportul ONNX a eșuat nativ pe telefon (`vocab_size` lipsă în `sherpa-onnx`); rămâne principalul candidat de cercetat într-o etapă viitoare dacă se portează `NeMo-Speech.cpp` pe Android NDK.
5. **vs. `nvidia/parakeet-tdt-0.6b-v3` & `whisper-base`:** testate direct pe `vivo X200 Ultra` în `v0.6.40` și respinse pentru erori fonetice românești (*„dispară tată”*).
6. **vs. `nvidia/nemotron-3.5-asr-streaming-0.6b` & `canary-1b-v2`:** româna la Nemotron este încă doar *broad-coverage* (nu *transcription-ready*), iar Canary `980M` este non-streaming și prea greu pentru telefon; ambele fără runtime Android NDK validat.

## 3. Limitări asumate onest
- **Code-switching englez în vorbire românească rapidă:** se atenuează prin lista **Termeni personali**.
- **WER exact pe FR/EN după fine-tuning RO:** `UNCONFIRMED` (necesită benchmark dedicat FR/EN).
- **Re-testare live pe telefon a `noise_05_wind_rumble.wav` cu `v0.6.48`:** verificată unitar (`OfflineEngineSupportTest` PASS); necesită instalarea `DTED-Android-0.6.48.apk` pe telefon pentru confirmarea finală end-to-end.
