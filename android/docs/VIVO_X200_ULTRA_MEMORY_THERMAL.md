# D&TED Android — Audit Memorie RAM & Comportament Termic (`vivo X200 Ultra`)

**Dispozitiv:** `vivo X200 Ultra` (`V2454DA`, **16 GB RAM** — `15.513.748 kB` utili, `8,28 GiB` liberi la testare).  
**Status memorie & termic:** `PASS` (fără scurgeri la schimbarea modelelor, zero thermal throttling).

---

## 1. Consum real de memorie per model ASR (PSS măsurat pe dispozitiv)

Măsurat prin `Debug.MemoryInfo.totalPss` în `KeyboardLabActivity` cu eliberare explicită (`SharedRecognizer.release()` + `System.gc()`) între modele:

| Model ASR | Backend | RAM PSS după încărcare + 4 decodări (MB) | Procent din 16 GB RAM | Status |
|---|---|---:|---:|---|
| **`whisper-turbo`** (563 MB) | `cpu` / `nnapi` | `1780` / `1779 MB` | ~11,5% | `PASS` |
| **`parakeet-tdt-v3`** (465 MB) | `cpu` / `nnapi` | `1032` / `1035 MB` | ~6,7% | `PASS` |
| **`whisper-base`** (207 MB) | `cpu` / `nnapi` | `608` / `608 MB` | ~3,9% | `PASS` |

- **Schimbare repetată între modele (`6` tranziții consecutive `whisper-turbo → parakeet → whisper-base` × `CPU/NNAPI`)**: `PASS` — memoria a revenit curat de la `1780 MB` → `1032 MB` → `608 MB`, demonstrând că `SharedRecognizer.release()` eliberează corect instanța nativă ONNX fără scurgeri cumulative.
- **Un singur model activ în RAM** la un moment dat (gardă globală singleton în `LocalWhisperEngine` + invalidare pe `RecognizerCacheKey(modelId, language, provider)`).

---

## 2. Comportament termic măsurat (`dumpsys battery` & `dumpsys thermalservice`)

| Moment măsurare | Temperatură baterie | Temperaturi CPU0–CPU3 | `Thermal Status` Android | Throttling |
|---|---:|---|---|---|
| **Baseline (idle)** | `30,4 °C` | — | `0` (`THERMAL_STATUS_NONE`) | Nu |
| **Imediat după 6 rulări ASR consecutive (24 decodări)** | `31,3 °C` (`+0,9 °C`) | `67,5 °C – 75,3 °C` | `0` (`THERMAL_STATUS_NONE`) | Nu |

---

## 3. Teste extinse rămase neexecutate în această sesiune

- **Sesiune continuă de dictare 30–60 minute cu microfon fizic**: `NOT RUN` (necesită sesiune umană continuă de 30–60 min; pentru sesiunile de benchmark și QA de până la 5 min, temperatura a crescut cu doar `+0,9 °C` și `Thermal Status` a rămas `0`).
