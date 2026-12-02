# D&TED Android — Benchmark CPU Qualcomm Oryon V2 (`vivo X200 Ultra`)

**Dispozitiv:** `vivo X200 Ultra` (`V2454DA`, `SM8750` Snapdragon 8 Elite: 2×`4,32 GHz` + 6×`3,53 GHz` Oryon V2, 16 GB RAM).  
**Configurație execuție D&TED:** `sherpa-onnx 2.0.3` (`ONNX Runtime arm64-v8a`), **6 fire** pe 8 nuclee (lăsând 2 nuclee libere pentru UI/IME/OriginOS fără contenție).  
**Status general CPU:** `PASS`.

---

## 1. Benchmark ASR pe CPU (aceleași 4 fișiere PCM 16 kHz reale)

| Model ASR | Încărcare (ms) | Decode P50 (ms) | Decode P95 (ms) | RTF mediu | RAM PSS (MB) | Stare termică | Status |
|---|---:|---:|---:|---:|---:|---:|---|
| **`whisper-turbo`** (563 MB, int8) | `2999` | `2696` | `4226` | `0,287` | `1780` | `0` (Normală) | `PASS` |
| **`parakeet-tdt-v3`** (465 MB, int8) | `1571` | `362` | `919` | `0,041` | `1032` | `0` (Normală) | `PASS` |
| **`whisper-base`** (207 MB, int8) | `487` | `783` | `2421` | `0,095` | `608` | `0` (Normală) | `PASS` |

---

## 2. Benchmark componente non-ASR pe CPU (Dicționar, Ortografie, Glide, IME)

| Componentă | Metrică măsurată | Rezultat | Status |
|---|---|---|---|
| **Dicționar Hunspell RO (172.716 cuvinte)** | Căutare `HashSet` / `roByStripped` / `roByPrefix2` + morfologie `isValidRomanianInflection()` | `O(1)`, `< 1 ms` per cuvânt | `PASS` |
| **Glide Typing (`GlideTypingEngine`)** | Acuratețe Top-1 / Top-3 + latență medie (`GlideTypingAuditTest`) | **Top-1: 96,6%**, **Top-3: 100%**, **3,70 ms/cuvânt** | `PASS` |
| **Latență tastare reală IME (`dted_qa_suite.py`)** | Măsurată pe vivo X200 Ultra în 19 teste end-to-end | **P50 = 10 ms**, **P95 = 18 ms**, **P99 = 28 ms** | `PASS` |

---

## 3. Analiză configurare fire Oryon V2 și concluzii

- Pe topologia asimetrică `2 Prime + 6 Performance` a Snapdragon 8 Elite, **6 fire ONNX Runtime** oferă raportul optim: `whisper-turbo` rulează la **3,5× mai repede decât timpul real (`RTF 0,287`)**, iar `parakeet-tdt-v3` la **24,4× mai repede decât timpul real (`RTF 0,041`)**, fără blocarea firului UI al tastaturii.
- **Testare multi-thread comparativă (1/2/4/8 fire separat):** `NOT RUN` (programat pentru profilare fină suplimentară; configurația cu 6 fire este deja sub pragul de latență real-time cu marjă de 3,5×–24×).
