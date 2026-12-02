# Benchmark Limba Română — Modele LLM Locale (DOOM 3, Diacritice, Gramatică & Hardware)

- **Data rulării**: `2026-12-02 21:28:41`
- **Hardware testat**: `Intel Core Ultra 9 285HX (24 nuclee)` · `NVIDIA RTX PRO 4000 Blackwell` · `Intel AI Boost NPU (prezent, Ollama rulează CUDA GPU / CPU)`
- **Dataset**: `16` teste (`6` Diacritice & DOOM 3, `6` Gramatică/GRILE/BLiMP-RO, `4` Punctuație & Stil)
- **Prag de admitere**: `Diacritice & DOOM 3 >= 80%` ȘI `Gramatică >= 70%` (zero sedile `ş`/`ţ`)

## 1. Clasament comparativ (GPU — RTX PRO 4000 Blackwell)

| Loc | Model | Diacritice & DOOM 3 | Gramatică & GRILE | Punctuație & Stil | **Scor Total** | TTFT mediu | Viteză | Sedile | Verdict |
|---|---|---|---|---|---|---|---|---|---|
| 1 | `richardyoung/qwen3-14b-abliterated:q4_K_M` | 33.3% | 83.3% | 100.0% | **68.8%** | 159.0 ms | 18.0 tok/s | 0 | **ELIMINAT** |
| 2 | `richardyoung-fast:latest` | 33.3% | 83.3% | 100.0% | **68.8%** | 226.6 ms | 9.7 tok/s | 0 | **ELIMINAT** |
| 3 | `qwen2.5-coder:32b-instruct-q4_K_M` | 33.3% | 83.3% | 100.0% | **68.8%** | 630.3 ms | 4.6 tok/s | 0 | **ELIMINAT** |
| 4 | `qwen3:30b-a3b-q4_K_M` | 16.7% | 66.7% | 100.0% | **56.2%** | 210.7 ms | 43.9 tok/s | 0 | **ELIMINAT** |
| 5 | `huihui_ai/qwen3.5-abliterated:9b-Qwopus` | 16.7% | 66.7% | 50.0% | **43.8%** | 103.6 ms | 99.8 tok/s | 0 | **ELIMINAT** |
| 6 | `qwopus-iq4xs:latest` | 0.0% | 0.0% | 0.0% | **0.0%** | 1701.3 ms | 76.4 tok/s | 0 | **ELIMINAT** |
| 7 | `SetneufPT/Qwopus3.5-9B-Coder_Q8_32k_16GB-GPU:latest` | 0.0% | 0.0% | 0.0% | **0.0%** | 2305.8 ms | 55.5 tok/s | 0 | **ELIMINAT** |

## 2. Comparație Hardware: GPU vs. CPU (`qwopus-iq4xs:latest`)

| Backend | Scor Total | TTFT mediu | Viteză (tokens/s) | Observații |
|---|---|---|---|---|
| **GPU (RTX PRO 4000)** | 0.0% | 1701.3 ms | **76.4 tok/s** | Ideal pentru interacțiune în timp real (TTFT mic) |
| **CPU (Core Ultra 9 285HX)** | 0.0% | 16695.1 ms | **7.8 tok/s** | Fallback stabil, fără VRAM |
| **NPU (Intel AI Boost)** | *N/A în Ollama* | *necesită OpenVINO GenAI* | *neexecutat* | Prezent în sistem (`Status=OK`); pentru rulare pe NPU este necesar runtime `openvino-genai` |

## 3. Diagnostic erori per model

- `richardyoung/qwen3-14b-abliterated:q4_K_M` (**ELIMINAT**): teste picate = `DIA-03, DIA-04, DIA-05, DIA-06, GRM-06`
- `richardyoung-fast:latest` (**ELIMINAT**): teste picate = `DIA-03, DIA-04, DIA-05, DIA-06, GRM-06`
- `qwen2.5-coder:32b-instruct-q4_K_M` (**ELIMINAT**): teste picate = `DIA-01, DIA-03, DIA-04, DIA-06, GRM-01`
- `qwen3:30b-a3b-q4_K_M` (**ELIMINAT**): teste picate = `DIA-02, DIA-03, DIA-04, DIA-05, DIA-06, GRM-03, GRM-06`
- `huihui_ai/qwen3.5-abliterated:9b-Qwopus` (**ELIMINAT**): teste picate = `DIA-01, DIA-02, DIA-03, DIA-05, DIA-06, GRM-04, GRM-06, STY-01, STY-03`
- `qwopus-iq4xs:latest` (**ELIMINAT**): teste picate = `DIA-01, DIA-02, DIA-03, DIA-04, DIA-05, DIA-06, GRM-01, GRM-02, GRM-03, GRM-04, GRM-05, GRM-06, STY-01, STY-02, STY-03, STY-04`
- `SetneufPT/Qwopus3.5-9B-Coder_Q8_32k_16GB-GPU:latest` (**ELIMINAT**): teste picate = `DIA-01, DIA-02, DIA-03, DIA-04, DIA-05, DIA-06, GRM-01, GRM-02, GRM-03, GRM-04, GRM-05, GRM-06, STY-01, STY-02, STY-03, STY-04`
