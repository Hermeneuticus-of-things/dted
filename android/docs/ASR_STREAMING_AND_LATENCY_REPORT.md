# D&TED Android — Raport Streaming, Segmentare și Latență (`v0.6.48`)

**Măsurători reale pe `vivo X200 Ultra` (`SM8750`, `hallucination_baseline_vivo_x200_ultra.json`):**

| Probă / Etapă | Durată audio | Timp măsurat (`vivo X200 Ultra`) | RTF |
|---|---:|---:|---:|
| Încărcare model GGML `Q4_0` (`474 MB`, cold) | — | **`354–401 ms`** | — |
| `speech_01_interrupted_2s.wav` | `2,00 s` | **`957 ms`** | **`0,478×`** |
| `speech_02_clean_4s.wav` | `4,00 s` | **`1.276 ms`** | **`0,319×`** |
| `speech_03_snr10_8s.wav` | `8,00 s` | **`2.052 ms`** | **`0,256×`** |
| `speech_04_full_24s.wav` | `23,84 s` | **`6.489 ms`** | **`0,272×`** |

- **Segmentare live (`LocalWhisperEngine.kt`):** pre-roll `300 ms` (nu taie prima silabă), pauză naturală `0,9 s`, micro-pauză la `6,0 s`, limită maximă `10,0 s` cu `0,5 s` overlap audio + `RomanianTextProcessor.mergeWithPreviousSegment()` (deduplicare graniță).
- **Decizie anti-coadă:** eliminat `interimPreview` concurent pe single-thread executor (care bloca flush-ul final cu 25 s în `v0.6.44`); dictarea livrează segmente curate la fiecare pauză naturală în **`~1,0–2,0 s`**.
- **Dictare continuă de 3–5 minute live prin microfon:** `NOT RUN` (necesită sesiune umană continuă după instalarea `v0.6.48`).
