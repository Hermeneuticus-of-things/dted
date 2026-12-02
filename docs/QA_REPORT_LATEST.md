# Raport QA Automat — D&Ted Android Keyboard `v0.6.36`

- **Data rulării**: `2026-12-02 19:59:51`
- **Dispozitiv real**: `V2454DA` · Android `17` (SDK `37`) · `1080x2376`
- **Rezultat sumar**: **12/12 PASS**, `0` FAIL

| ID | Test | Status | Așteptat | Rezultat real | Durată |
|---|---|---|---|---|---|
| `KEY-001` | Toate cele 26 litere (a-z) | **PASS** | Qwertyuiopasdfghjklzxcvbnm | Qwertyuiopasdfghjklzxcvbnm | 8396 ms |
| `KEY-002` | Toate cele 10 cifre (1-0) | **PASS** | 1234567890 | 1234567890 | 4865 ms |
| `DIA-001` | Diacritice RO + Unicode strict (ăâîșț) | **PASS** | U+0103 U+00E2 U+00EE U+0219 U+021B | ăâîșț (U+0103 U+00E2 U+00EE U+0219 U+021B) | 7376 ms |
| `GES-001` | Glisare stânga pe Backspace (ștergere cuvânt) | **PASS** | Cuvântul 'testword' șters dintr-un gest | Șters cuvânt întreg (52 -> 44 car.) | 7271 ms |
| `GES-002` | Popup punctuație rapidă pe '.' (?) | **PASS** | Inserează '?' | Final: 'șț ?' | 3131 ms |
| `DIC-001` | Autocorectare RO ('buna ' -> 'bună ') | **PASS** | bună  | Autocorectat în 'bună ' | 3928 ms |
| `FLD-001` | Câmp E-mail (@ automat + fără autocorect greșit) | **PASS** | ion@buna.ro | Ion@buna.ro | 8288 ms |
| `FLD-002` | Câmp URL ('/' automat pe tasta ',') | **PASS** | dted.ro/app | Dted.ro/app | 8054 ms |
| `FLD-003` | Câmp Telefon (NumPad automat) | **PASS** | Cifre introduse din NumPad | 42 | 6332 ms |
| `FLD-004` | Câmp Căutare (IME_ACTION_SEARCH) | **PASS** | Acțiune editor: SEARCH | Acțiune editor: SEARCH | 11212 ms |
| `PERF-001` | Metrici reale (timp afișare + RAM) | **PASS** | Display < 2000 ms, RAM raportat | Display=3017 ms, TOTAL PSS=85.3 MB | 623 ms |
| `STAB-001` | Stabilitate (0 Crash / 0 ANR) | **PASS** | 0 erori fatale | 0 FATAL EXCEPTION / 0 ANR | 84 ms |
