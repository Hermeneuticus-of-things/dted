# Benchmark și Inventar Motoare ASR Română (`D&Ted Android`)

## 1. Inventar motoare integrate în `OfflineModelManager.kt`

| Model | Arhitectură | Dimensiune | Limbi | Licență | Latență reală vivo SM8750 (CPU 6 fire) | Observații |
|---|---|---|---|---|---|---|
| **Whisper Turbo RO** *(Recomandat)* | Encoder-Decoder ONNX (`sherpa-onnx`) | 563 MB | RO strict (`language="ro"`) | MIT (Whisper) | ~1.4 – 2.2 s / segment | 0 derivă EN/RU; protejat de `AudioSignalGuard` + filtru halucinații YouTube |
| **Parakeet TDT v3** | NeMo Transducer ONNX (`nemo_transducer`) | 465 MB | 25 limbi (auto-detect) | CC-BY-4.0 (NVIDIA) | ~160 – 280 ms / segment | Ultra-rapid, dar poate deriva în EN/RU pe fraze scurte |
| **Whisper Base RO** | Encoder-Decoder ONNX (`sherpa-onnx`) | 207 MB | RO strict (`language="ro"`) | MIT (Whisper) | ~0.7 – 1.2 s / segment | Compact, pentru telefoane cu RAM redus |

## 2. Candidați noi de evaluat pe același corpus audio (FLEURS RO / Common Voice RO / vorbire reală)

| Candidat | Licență | Compatibilitate comercială | Notă tehnică integrare |
|---|---|---|---|
| **eek/whisper-turbo-ro-en** (v4) | MIT | **Da** | Primul candidat prioritar; necesită export/cuantizare ONNX compatibilă `sherpa-onnx` + benchmark WER/CER pe telefon real |
| **SpeD Parakeet Romanian 110M ONNX** | Apache 2.0 | **Da** | Export CTC pentru `onnx-asr` — compatibilitatea cu `sherpa-onnx` trebuie prototipată, nu presupusă |
| **Surogate Jackrabbit 110M RO** | CC-BY-NC-4.0 | **NU (Necomercial)** | Doar pentru cercetare internă; **interzis** în distribuția comercială fără clarificarea drepturilor |

## 3. Stare benchmark audio
- Timpii de decodare și stabilitatea fără halucinații au fost măsurați live pe vivo V2454DA (`DtedEngine` logcat).
- Evaluarea reproductibilă WER/CER comparativă pe corpus public standardizat (FLEURS RO + Common Voice RO) pentru candidații noi rămâne de executat ca etapă dedicată înainte de a elimina sau înlocui vreun model existent.
