# D&TED Android — Identificarea Exactă a Modelului ASR Efectiv Instalat (`v0.6.48`)

| Câmp tehnic | Valoare reală verificată |
|---|---|
| **Model efectiv în APK & telefon** | `IonGrozea/whisper-large-v3-turbo-ro` convertit în GGML `Q4_0` (`ggml-whisper-turbo-ro-q4_0.bin`) |
| **Sursă originală Hugging Face** | `https://huggingface.co/IonGrozea/whisper-large-v3-turbo-ro` (Apache-2.0) |
| **URL distribuție D&TED GitHub** | `https://github.com/Hermeneuticus-of-things/dted/releases/download/models-ro-ggml-v2/ggml-whisper-turbo-ro-q4_0.bin` |
| **SHA-256 weight-uri (`Q4_0`)** | `55ad00eec976a44e52b2fbdb95552373745ddb0a29172f65b1167335db2542ee` (`474 MB`) |
| **Arhitectură** | Whisper Large-v3-Turbo (`809M` parametri, encoder 32 straturi × 1280 dim, decoder 4 straturi, 128 benzi mel, tokenizer BPE 51.866 tokeni) |
| **Runtime nativ Android** | `whisper.cpp` v1.7.5 (`lib/arm64-v8a/libdted_whisper.so`, `2,08 MB`, compilat `-O3 -march=armv8.2-a+fp16+dotprod`) |
| **Backend confirmat pe `vivo X200 Ultra`** | **CPU Qualcomm Oryon V2 (`6` fire ARM64 NEON + FP16 + SDOT `q4_0_4x4`)** — 0% ONNX, 0% `sherpa-onnx`, 0% Google |
| **Fallback / substituire model** | **Nu există** — un singur model în `OfflineModelManager.ALL_MODELS` (`whisper-turbo-ro-q4`), descărcat automat de `AutoModelProvisioner` |
| **Configurație efectivă `whisper_jni.cpp` (`v0.6.48`)** | `language="ro"` (sau `fr`/`en`), `translate=false`, `beam_size=1` (`best_of=1`), `temperature=0.0f`, `temperature_inc=0.2f`, `entropy_thold=2.4f`, `logprob_thold=-1.0f`, `no_speech_thold=0.6f`, **`no_context=true`** (`condition_on_previous_text=False`), **filtrare explicită per segment `whisper_full_get_segment_no_speech_prob(ctx, i) >= 0.65f`**, `audio_ctx` dinamic `[256..1500]`, `max_tokens` dinamic `[32..224]`, `flash_attn=false`, `use_gpu=false` |
| **Memorie reală pe dispozitiv (`PSS`)** | `40 MB` (cold) → **`861 MB`** după încărcare (`load_ms = 354–401 ms`) |
