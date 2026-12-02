# D&TED Android — Decizia de Selecție a Motoarelor (Română)

**Arie:** exclusiv arhitectura nativă Android (`android/app/src/main/`).  
**Versiune:** D&TED Android `v0.6.40`.

---

## 1. Principiul de separare a motoarelor

Un motor ASR bun **nu** înlocuiește dicționarul, predicția sau Glide Typing-ul. Fiecare componentă are selecție, criterii și licență verificate separat:

| Componentă Android | Motor selectat (implicit) | Alternativă locală | Licență / Status comercial | Motivație |
|---|---|---|---|---|
| **ASR (Recunoaștere vocală)** | **Whisper Turbo RO** (`whisper-turbo`, int8 ONNX, 563 MB) | **Parakeet TDT v3** (465 MB, rapid multi-limbă) · **Whisper Base** (207 MB, ușor) | MIT (`whisper`) / CC-BY-4.0 (`parakeet-tdt-v3`) | Blochează limba `ro` (`language="ro"`), nu sare aleatoriu în EN/RU pe fraze scurte, diacritice solide. |
| **Dicționar & Ortografie** | **LocalDictionary + LibreOffice Hunspell `ro_RO`** (`assets/dict_ro.txt`, 172.716 cuvinte NFC) | Dicționar personal utilizator + import manuscris `.txt/.md` | Tri-licență GPLv2 / LGPLv2.1 / MPL 1.1 (documentată în `docs/LICENSES_DICTIONARIES.md`) | Acoperire flexionară completă RO, 0 cedile, doar +523 KB în APK, 100% offline. |
| **Predicție & Autocorectare** | **LocalDictionary** (izolat pe limbă + `RO_CONTEXTUAL_PROTECTED` + bigrame locale) | Dezactivabil din Setări + anulare instant `↩ original` | Cod propriu D&TED | Protejează perechile minime și numele proprii; zero poluare EN/FR în modul RO. |
| **Glide Typing** | **GlideTypingEngine** (scorare geometrică + restaurare diacritice) | Dezactivabil din Setări | Cod propriu D&TED | `Top-1 = 96,6%`, `Top-3 = 100%`, `3,70 ms/cuvânt`, 0% Google. |
| **Post-procesare RO** | **RomanianTextProcessor** (normalizare NFC `ș`/`ț`, comenzi vocale RO, anti-halucinații YouTube, termeni proprii) | — | Cod propriu D&TED | Elimină cedilele și halucinațiile Whisper pe liniște, aplică punctuația vocală. |
| **Accelerare inferență** | **CPU (6 fire)** prin `sherpa-onnx 2.0.3` | **NNAPI** (opt-in experimental, neconfirmat NPU, cu fallback CPU) | Apache 2.0 (`sherpa-onnx`) / MIT (`onnxruntime`) | Singurul backend confirmat și stabil pe Android 15–17 fără QNN EP. |

---

## 2. Modele ASR candidate evaluate pentru versiuni viitoare (Audit licențe)

| Candidat | Dimensiune estimată | Licență | Verdict includere în D&TED |
|---|---|---|---|
| **`eek/whisper-turbo-ro-en`** (fine-tuned RO/EN) | ~560 MB (int8 ONNX) | **MIT** | **CANDIDAT PUTERNIC** — compatibil comercial, necesită export/conversie ONNX pentru `sherpa-onnx` și benchmark WER pe telefon vs. Whisper Turbo stock. |
| **`SpeD Parakeet Romanian 110M ONNX`** | ~110–150 MB (int8 ONNX) | **Apache 2.0** | **CANDIDAT PUTERNIC** — model dedicat strict limbii române, mult mai mic și mai rapid decât Whisper Turbo; compatibil comercial. |
| **`Jackrabbit 110M Romanian`** | ~110 MB | **`CC-BY-NC-4.0` (Necomercial)** | **EXCLUS** din distribuția comercială / standard din cauza restricției `NC` (NonCommercial). |

---

## 3. Regula de transparență la selecția modelului

- Dacă modelul preferat de utilizator nu este instalat și `OfflineModelManager.findAnyInstalled()` face fallback la alt model local disponibil, interfața (`SettingsActivity` + panoul de diagnostic) **afișează explicit** `FALLBACK de la <solicitat> la <activ>`. Aplicația nu prezintă niciodată un model în UI în timp ce rulează altul.
