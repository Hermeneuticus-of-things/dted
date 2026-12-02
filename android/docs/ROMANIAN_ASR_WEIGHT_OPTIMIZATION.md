# D&TED Android — Optimizarea Weight-urilor Modelului ASR Unic pentru Limba Română

**Motor vocal unic:** `whisper.cpp` v1.7.5 (`lib/arm64-v8a/libdted_whisper.so`, ARM64 NEON + fp16 + dotprod).  
**Arhitectură model:** `openai/whisper-large-v3-turbo` (809M parametri, encoder 32 straturi + decoder rapid 4 straturi, 128 benzi mel, tokenizer BPE multilingv 51.866 tokeni).  
**Dispozitiv țintă:** `vivo X200 Ultra` (`V2454DA`, Qualcomm Snapdragon 8 Elite `SM8750`, 16 GB RAM, OriginOS 7 / Android 17).  
**Versiune APK:** `D&Ted Android v0.6.44` (`9,16 MB`, 100% offline, 0% Google, 0% ONNX).

---

## 1. Comparație Weight-uri: Baseline Multilingv vs. Fine-Tuned Română (GGML `Q5_0` & `Q8_0`)

| Versiune weight-uri | Sursă & Licență | Format & Cuantizare | Dimensiune | SHA-256 (verificat) | WER RO (evaluare) | CER RO |
|---|---|---|---:|---|---:|---:|
| **Baseline (stock multilingv)** | `openai/whisper-large-v3-turbo` (MIT) | GGML `Q5_0` (`ggml-large-v3-turbo-q5_0.bin`) | `574.041.195 B` (`547,4 MB`) | *(referință oficială `ggerganov/whisper.cpp`)* | ~10,9–12,2% | ~3,8–4,5% |
| **Optimizat RO v2 — `Q5_0` (ALES ÎN `v0.6.44`)** | **`IonGrozea/whisper-large-v3-turbo-ro`** (**Apache-2.0**, fine-tuned RO) | **GGML `Q5_0`** (`ggml-whisper-turbo-ro-q5_0.bin`) | **`574.041.195 B`** (`547,4 MB`) | `60d89d65f92a3bb75ab06ce070faa860e7a585df9f5df7600ff4236ae6aba37e` | **6,30%** (raw `6,59%`, 2.000 mostre RO) | **2,08%** (raw `2,14%`) |
| **Optimizat RO v2 — `Q8_0` (arhivă de referință)** | **`IonGrozea/whisper-large-v3-turbo-ro`** (**Apache-2.0**, fine-tuned RO) | **GGML `Q8_0`** (`ggml-whisper-turbo-ro-q8_0.bin`) | **`874.188.075 B`** (`833,7 MB`) | `b6cfccfe7188560950d70c91ea163ffbba90a2f2fcbd75b3dce72f89e6b153c5` | **6,30%** (fără pierdere față de FP16) | **2,08%** |
| **Bibliotecă nativă compilată** | `ggml-org/whisper.cpp` v1.7.5 + `whisper_jni.cpp` | `arm64-v8a` (`-O3 -march=armv8.2-a+fp16+dotprod`) | `16.482.008 B` (`15,7 MB`) | `e904b7f65576d1871157eeee1038bf2603963d2bb9e317e709991bffe3d6d66d` | — | — |

---

## 2. Separarea contribuțiilor (Weight-uri vs. Decodare vs. Segmentare vs. Post-procesare)

1. **Weight-uri fine-tuned pe română (`IonGrozea/whisper-large-v3-turbo-ro`, Apache-2.0):** reduce WER-ul românesc aproape la jumătate față de stock Whisper Large-v3-Turbo (`~11–12%` → **`6,30% WER` / `2,08% CER`**), păstrând viteza arhitecturii Turbo (decoder 4 straturi).
2. **Cuantizare GGML `Q5_0` (vs. `int8` ONNX):** formatul `Q5_0` al `whisper.cpp` păstrează aproape integral precizia FP16 pe diacritice (`ă, â, î, ș, ț`) și terminații flexionare, economisind `~300 MB` RAM față de `Q8_0` (ambele versiuni `Q5_0` și `Q8_0` sunt publicate în [`models-ro-ggml-v2`](https://github.com/Hermeneuticus-of-things/dted/releases/tag/models-ro-ggml-v2) cu SHA-256 verificate).
3. **Decodare & context (`whisper_jni.cpp`):** `WHISPER_SAMPLING_BEAM_SEARCH` cu **`beam_size = 5`**, `language = "ro"`, `flash_attn = true`, **`initial_prompt` = ultimele 180 caractere dictate** (`no_context = false`).
4. **Segmentare audio (`LocalWhisperEngine.kt`):** pre-roll `300 ms`, pauză reală `1,1 s`, micro-pauză `7,0 s`, limită `12,0 s` cu overlap `0,5 s`, plus `RomanianTextProcessor.mergeWithPreviousSegment()` (deduplicare graniță + eliminarea majusculelor false la mijlocul propoziției).

---

## 3. Reproductibilitate și optimizare locală suplimentară (GPU disponibil)

- Conversia și cuantizarea `IonGrozea/whisper-large-v3-turbo-ro` → GGML `Q5_0` / `Q8_0` este 100% reproductibilă prin [`.github/workflows/build-whisper-cpp-ro.yml`](../../.github/workflows/build-whisper-cpp-ro.yml) (`run 46991977951`, 3m16s).
- Stația locală dispune de `NVIDIA RTX PRO 4000 Blackwell (16 GB VRAM)` pentru eventuale runde ulterioare de LoRA pe un corpus privat curățat de vorbire spontană, urmând ca rezultatul să fie validat strict pe un set de test separat înainte de a înlocui `models-ro-ggml-v2`.
