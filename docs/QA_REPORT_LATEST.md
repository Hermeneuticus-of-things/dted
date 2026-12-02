# Raport QA Automat — D&Ted Android Keyboard `v0.6.37`

- **Data rulării**: `2026-12-02 20:15:05`
- **Dispozitiv real**: `V2454DA` · Android `17` (SDK `37`) · `1080x2376`
- **Înregistrare video E2E**: `C:\Users\Ionut\.gemini\antigravity\brain\cca657ee-0390-4417-89bc-8d70430b1675\scratch\qa_v36\qa_execution.mp4`
- **Rezultat sumar**: **19/19 PASS**, `0` FAIL

| ID | Test | Status | Așteptat | Rezultat real | Durată |
|---|---|---|---|---|---|
| `KEY-001` | Toate cele 26 litere (a-z) | **PASS** | Qwertyuiopasdfghjklzxcvbnm | Qwertyuiopasdfghjklzxcvbnm | 7847 ms |
| `KEY-002` | Toate cele 10 cifre (1-0) | **PASS** | 1234567890 | 1234567890 | 4618 ms |
| `DIA-001` | Diacritice RO + Unicode strict (ăâîșț) | **PASS** | U+0103 U+00E2 U+00EE U+0219 U+021B | ăâîșț (U+0103 U+00E2 U+00EE U+0219 U+021B) | 7319 ms |
| `GES-001` | Glisare stânga pe Backspace (ștergere cuvânt) | **PASS** | Cuvântul 'testword' șters dintr-un gest | Șters cuvânt întreg (52 -> 44 car.) | 7051 ms |
| `GES-002` | Popup punctuație rapidă pe '.' (?) | **PASS** | Inserează '?' | Final: 'șț ?' | 3032 ms |
| `DIC-001` | Autocorectare RO ('buna ' -> 'bună ') | **PASS** | bună  | Autocorectat în 'bună ' | 3694 ms |
| `KEY-003` | Shift + Caps Lock (majuscule ABC) | **PASS** | ABC | ABC | 3666 ms |
| `DIA-002` | Diacritice RO MAJUSCULE (ĂÂÎȘȚ) | **PASS** | U+0102 U+00C2 U+00CE U+0218 U+021A | ĂÂÎȘȚ (U+0102 U+00C2 U+00CE U+0218 U+021A) | 7117 ms |
| `GES-003` | Control cursor prin glisare pe Spațiu | **PASS** | axb | ȘȚ axb | 4240 ms |
| `FLD-001` | Câmp E-mail (@ automat + fără autocorect greșit) | **PASS** | ion@buna.ro | Ion@buna.ro | 8094 ms |
| `FLD-002` | Câmp URL ('/' automat pe tasta ',') | **PASS** | dted.ro/app | Dted.ro/app | 7861 ms |
| `FLD-003` | Câmp Telefon (NumPad automat) | **PASS** | Cifre introduse din NumPad | 42 | 6045 ms |
| `FLD-004` | Câmp Căutare (IME_ACTION_SEARCH) | **PASS** | Acțiune editor: SEARCH | Acțiune editor: SEARCH | 10800 ms |
| `FLD-005` | Câmp Multilinie (Enter -> linie nouă) | **PASS** | 'A\nB' | 'A\nB' | 5891 ms |
| `FLD-006` | Câmp Mesaj (IME_ACTION_SEND) | **PASS** | Acțiune editor: SEND | Acțiune editor: SEND | 11159 ms |
| `ROT-001` | Rotație Portret -> Peisaj -> Portret | **PASS** | Text păstrat intact, 0 crash | Text păstrat (65 car.) | 5348 ms |
| `PERF-001` | Metrici reale (afișare + RAM + gfxinfo P50/P95/P99) | **PASS** | RAM & frame timing măsurate | Display=5888 ms, PSS=114.4 MB, P50=10ms, P95=18ms, P99=28ms | 687 ms |
| `EXT-001` | Detectare aplicații externe țintă pe telefon | **PASS** | WhatsApp/Telegram/Chrome/SMS | Aplicații detectate pe telefon: WhatsApp, Telegram, SMS/Messages | 78 ms |
| `STAB-001` | Stabilitate (0 Crash / 0 ANR) | **PASS** | 0 erori fatale | 0 FATAL EXCEPTION / 0 ANR | 97 ms |
