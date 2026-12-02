# D&TED Android — Audit Dicționar, Ortografie, Predicție și Autocorectare (Limba Română)

**Arie:** exclusiv aplicația nativă Android (`android/app/src/main/kotlin/com/dted/android/LocalDictionary.kt`, `android/app/src/main/assets/dict_ro.txt`).  
**Versiune auditată:** D&TED Android `v0.6.40`.

---

## 1. Inventarierea componentei înainte de remediere (`v0.6.37`)

Înainte de auditul lingvistic (`v0.6.38`–`v0.6.39`), `LocalDictionary.kt` avea următoarele limitări critice:

1. **Vocabular intern redus** (~320 de cuvinte hardcodate), insuficient pentru flexiunea limbii române (substantive articulate, verbe conjugate, adjective acordate, forme cu cratimă).
2. **Poluare cross-lingvistică**: `suggest()` amesteca dicționarele EN și FR în modul RO, producând sugestii străine la tastarea în română.
3. **Lipsa protecției pentru perechi minime (omografe / omonime cu și fără diacritice)**: distanța Levenshtein-1 putea rescrie cuvinte valide precum *peste* → *pește*, *fata* → *față*, *masa* → *masă*, *cara* → *cară*, *rau* → *rău*, *sara* → *sară*, *pata* → *pată*.
4. **Risc de mutare a numelor proprii și termenilor tehnici/filosofici**: termeni corecți fără intrare în lista scurtă riscau autocorectare agresivă.
5. **Blocare de diacritice prin învățare**: un cuvânt tastat fără diacritice și salvat în dicționarul personal (ex. `buna`) bloca restaurarea ulterioară a diacriticelor (`bună`).

---

## 2. Remedieri implementate (`v0.6.38` → `v0.6.40`)

1. **Dicționar românesc complet offline (`assets/dict_ro.txt`)**:
   - Integrat lexicon complet derivat din **LibreOffice Hunspell `ro_RO`** (`ro_RO.dic`), expandat morfologic și filtrat: **172.716 cuvinte românești curate**.
   - **Normalizare strictă Unicode NFC**, **0 cedile** (`ş`/`ţ` interzise, exclusiv `ș` `U+0219` / `ț` `U+021B` și `Ș` `U+0218` / `Ț` `U+021A`).
   - Cost APK: **+523 KB comprimat**; încărcare asincronă în background cu indecși `O(1)` (`HashSet`, `roByStripped`, `roByPrefix2`).
   - Licențe documentate transparent în [docs/LICENSES_DICTIONARIES.md](../../docs/LICENSES_DICTIONARIES.md) (GPLv2 / LGPLv2.1 / MPL 1.1).
2. **Izolare lingvistică strictă**:
   - În modul `RO`, `suggest()` nu mai amestecă lexiconul EN/FR.
3. **Clasificare lexicală (`WordClass`) și politică conservatoare de autocorectare (`bestAutoCorrection`)**:
   - Protecție explicită pentru toate perechile minime contextuale (`RO_CONTEXTUAL_PROTECTED`: *peste/pește, fata/față, masa/masă, cara/cară, rau/rău, sara/sară, pata/pată, noi/nói, vas/vaș, vara/vară, casa/casă, par/păr, stat/stăt* etc.): se oferă ca sugestii în bară, dar **NU** se rescriu automat fără context.
   - Nume proprii (majusculă inițială), acronime, coduri, URL-uri, adrese e-mail și termeni tehnici/filosofici nu sunt mutați silențios.
   - Învățarea unui cuvânt fără diacritice nu mai blochează restaurarea formei corecte cu diacritice.
   - Anulare instantanee a autocorectării prin pilula `↩ original` din bara de sugestii + `forgetWord()` la apăsare lungă pe sugestie.

---

## 3. Rezultate verificate automat pe Android (`RomanianLinguisticAuditTest`)

Suite executate prin `./gradlew testDebugUnitTest` (100% PASS):

| Categorie testată | Comportament verificat | Rezultat |
|---|---|---|
| Normalizare Unicode NFC (ș/ț cu virgulă dedesubt) | 0 apariții `ş`/`ţ` în `dict_ro.txt` și în ieșirea `LocalDictionary` | **PASS** |
| Izolare RO față de EN/FR | Nicio sugestie EN/FR la prefixe românești în modul RO | **PASS** |
| Perechi minime protejate (ex. *peste*, *fata*, *masa*, *rau*, *sara*) | Autocorectare conservatoare (`null`), sugestie disponibilă în bară | **PASS** |
| Restaurare diacritice obligatorii fără ambiguitate (ex. *buna* → *bună*, *multumesc* → *mulțumesc*, *maine* → *mâine*) | Restaurare exactă cu virgulă dedesubt | **PASS** |
| Nume proprii și termeni tehnici/filosofici | Nepoluat, fără rescriere greșită | **PASS** |
| Gardă e-mail / URL / parole | Autocorectare dezactivată automat pe câmpuri sensibile | **PASS** |
| Predicție cuvânt următor (bigrame locale) | Sugestii coerente + `forgetWord()` funcțional | **PASS** |

---

## 4. Limitări cunoscute și pași următori

- **Dezambiguizare contextuală pe frază** (ex. *„am trecut peste pod”* vs. *„am mâncat pește”*): în prezent perechile minime sunt protejate împotriva modificării greșite (zero stricări de sens), urmând ca un model local ușor de trigram/N-gram românesc (KenLM / ARPA compact) să adauge selectare contextuală fără a sacrifica latența `< 2 ms`.
- **Acord gramatical complex (DOOM 3)** la nivel de propoziție completă necesită fie un model secvențial dedicat (sub 50 MB), fie un verificator morfologic bazat pe reguli + dicționarul Hunspell deja integrat.
