# D&TED Android — Benchmark și Audit Glide Typing (Scriere prin Glisare)

**Arie:** exclusiv motorul nativ Android (`android/app/src/main/kotlin/com/dted/android/GlideTypingEngine.kt`).  
**Versiune auditată:** D&TED Android `v0.6.40`.

---

## 1. Arhitectura motorului Android

`GlideTypingEngine.kt` este 100% local (zero rețea, zero servicii Google) și funcționează în 4 etape:

1. **Captură traseu**: colectează punctele de atingere `(x, y)` de pe grila tastaturii QWERTY/QWERTZ/AZERTY.
2. **Pre-filtrare geometrică**: identifică literele din vecinătatea punctului de start și final al traseului, filtrând lexiconul românesc (172.716 cuvinte din `dict_ro.txt` + dicționarul personal) prin indecși rapizi.
3. **Scorare traseu (DTW / eșantionare geometrică)**: compară traseul utilizatorului cu traseul ideal dintre centrele tastelor fiecărui candidat, penalizând abaterile spațiale și lungimea nepotrivită.
4. **Restaurare diacritice**: mapează candidatul câștigător pe forma românească cu diacritice corecte (`ș`/`ț`/`ă`/`â`/`î`).

---

## 2. Rezultate măsurate (`GlideTypingAuditTest`)

Test automat executat pe motorul real `GlideTypingEngine` (Gradle `testDebugUnitTest`) pe un set de 29 de cuvinte românești reprezentative (cuvinte uzuale, lungi, cu diacritice, cu litere adiacente și dubluri):

| Metrică | Valoare măsurată | Țintă | Status |
|---|---|---|---|
| **Acuratețe Top-1** | **96,6%** (28 / 29) | ≥ 90% | **PASS** |
| **Acuratețe Top-3** | **100,0%** (29 / 29) | ≥ 98% | **PASS** |
| **Latență medie / cuvânt** | **3,70 ms** | < 15 ms | **PASS** |
| **Diacritice corecte (virgulă dedesubt)** | **100%** (0 cedile) | 100% | **PASS** |
| **Dependențe cloud / Google** | **0** (100% offline) | 0 | **PASS** |

---

## 3. Analiza coliziunilor geometrice observate

- Singurul caz în care cuvântul țintă a apărut pe locul 2 (în Top-3, nu Top-1) provine din coliziuni geometrice naturale pe tastatura QWERTY între cuvinte cu aceleași capete și traseu aproape identic (fără un scor de frecvență a cuvântului în corpus).
- Integrarea frecvențelor de uz real pentru limba română (ponderare frecvență × scor geometric) va împinge candidatul uzual pe poziția Top-1 fără a crește latența peste 5 ms.

---

## 4. Recomandări de îmbunătățire

1. **Adăugare clasament de frecvență (`rank`) în `dict_ro.txt`** pentru departajarea coliziunilor geometrice identice (ex. cuvinte uzuale vs. forme regionale rare).
2. **Integrare bigramă anterioară** din `LocalDictionary` în scorul final al `GlideTypingEngine` pentru dezambiguizare contextuală (ex. *„buna”* vs. *„bună”*, *„care”* vs. *„când”*).
3. **Testare pe dispozitiv real cu trasee cu zgomot (tremur deget / viteze diferite)** în `KeyboardLabActivity` pentru validarea toleranței la imprecizia tactilă.
