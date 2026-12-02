# Audit Dicționar, Predicție și Autocorectare (`LocalDictionary.kt`)

## 1. Probleme identificate înainte de reparație (`v0.6.37`)
1. **Poluare cross-lingvistică**: `LocalDictionary.suggest()` concatena `RO_BASE + EN_BASE + FR_BASE` chiar și când limba activă era `RO` → puteau apărea sugestii în engleză (`hello`, `keyboard`) sau franceză (`bonjour`) în timpul tastării românești.
2. **Autocorectare agresivă pe cuvinte necunoscute**: distanța Levenshtein `<= 1` putea modifica automat nume proprii, acronime, forme cu cratimă sau termeni specializați lungi care lipseau din dicționarul de bază.
3. **Lipsa protecției omonimelor contextuale**: perechi precum `fata`/`fața` sau `peste`/`pește` nu erau separate ca forme ambigue.

## 2. Reparații efectuate (`v0.6.38`)
- `suggest()` folosește **exclusiv** `custom + learned + baseWordsFor(lang)` (0 poluare EN/FR în modul RO).
- Introdusă clasificarea explicită `LocalDictionary.WordClass` (`VALID`, `AMBIGUOUS`, `CERTAIN_DIACRITIC_FIX`, `PROBABLE_TYPO`, `UNKNOWN`).
- Introdus setul `RO_CONTEXTUAL_PROTECTED` pentru toate cele 13+ perechi contextuale și omonime.
- `bestAutoCorrection()` aplică reguli strict conservatoare:
  - 0 modificări pe acronime (`ALL CAPS`), cuvinte cu cifre/cratimă/apostrof, nume proprii (majusculă inițială) și cuvinte lungi necunoscute (`>= 7` litere);
  - restaurare diacritice doar când există un **singur** candidat univoc în dicționarul de bază;
  - distanță Levenshtein-1 permisă doar pe cuvinte scurte (3–6 litere) cu **unic** candidat.

## 3. Rezultate Înainte vs. După (`RomanianLinguisticAuditTest`)
| Metrică | Înainte (`v0.6.37`) | După (`v0.6.38`) |
|---|---|---|
| Poluare EN/FR în sugestii RO (`hel`, `bonj`, `keyb`) | Prezentă (FAIL) | **0 (PASS)** |
| Mutații false pe 32 forme contextuale/omonime | Posibile | **0 / 32 (PASS)** |
| Mutații false pe 17 nume proprii & termeni specializați | Posibile | **0 / 17 (PASS)** |
| Restaurare diacritice univoce (`buna`, `multumesc`, `romaneste`, `aplicatie`) | 4 / 4 | **4 / 4 (PASS)** |
| Sedile (`ş`/`ţ`) în dicționarul RO | 0 | **0 (PASS)** |

## 4. Etapă următoare (dicționar extins Hunspell `ro_RO`)
- Evaluare și integrare offline a dicționarului complet Hunspell `ro_RO` (LibreOffice, licență triplă `GPL/LGPL/MPL` — necesită verificare atribuire + compresie DAWG/FST pentru dimensiune APK redusă).
