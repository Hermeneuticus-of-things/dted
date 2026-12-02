# Audit & QA Lingvistic — Limba Română (D&Ted Android)

## 1. Separarea componentelor auditate
Evaluarea nu amestecă motoarele între ele:
1. **ASR (Recunoaștere vocală)** — `docs/ASR_ENGINE_BENCHMARK.md`
2. **Dicționar, predicție & autocorectare** — `docs/ROMANIAN_CORRECTION_AUDIT.md`
3. **Accelerare hardware (CPU / NPU / GPU)** — `docs/ACCELERATOR_STATUS.md`
4. **QA E2E tastatură nativă** — `docs/QA_REPORT_LATEST.md`

## 2. Reguli de normalizare și Unicode
- Caractere românești obligatorii cu **virgulă dedesubt**: `ă` (`U+0103`), `â` (`U+00E2`), `î` (`U+00EE`), `ș` (`U+0219`), `ț` (`U+021B`), `Ă` (`U+0102`), `Â` (`U+00C2`), `Î` (`U+00CE`), `Ș` (`U+0218`), `Ț` (`U+021A`).
- Varianta cu sedilă (`ş` `U+015F`, `ţ` `U+0163`) este respinsă explicit prin teste automate (`KeyboardStateTest`, `RomanianLinguisticAuditTest`, `dted_qa_suite.py`).

## 3. Corpus de probe obligatorii (verificat automat în `RomanianLinguisticAuditTest`)
- **Omonime & forme contextuale (100% protejate — 0 mutații automate)**: `sa`/`s-a`, `sau`/`s-au`, `ia`/`i-a`, `la`/`l-a`, `neam`/`ne-am`, `mai`/`m-ai`/`măi`, `nai`/`n-ai`, `cea`/`ce-a`, `cel`/`ce-l`, `niciun`, `nicio`, `odată`/`odata`, `demult`, `fata`/`fața`, `peste`/`pește`, `copii`/`copiii`, `fi`/`fii`.
- **Probe negative (termeni filozofici, tehnici, nume proprii — 0 mutații automate)**: `hermeneutică`, `epistemologie`, `fenomenologie`, `transcendental`, `ireductibilitate`, `Brâncuși`, `Eminescu`, `Cluj-Napoca`, `ANAF`, `ONNX`, `Snapdragon`, `heideggerian`.
- **Diacritice univoce restaurate**: `buna` → `bună`, `multumesc` → `mulțumesc`, `romaneste` → `românește`, `aplicatie` → `aplicație`.
