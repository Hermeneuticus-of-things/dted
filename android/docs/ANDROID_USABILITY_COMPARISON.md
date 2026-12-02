# D&TED Android — Comparație de Utilizabilitate (`vivo X200 Ultra`) (`v0.6.46`)

**Tastaturi instalate efectiv pe dispozitivul fizic (`adb shell ime list -s`):**
1. `com.dted.android/.DtedInputMethodService` (**D&TED Android v0.6.45/0.6.46** — activă implicit)
2. `com.vivo.ai.ime.nex/com.vivo.ai.ime.main.IMEService` (**vivo OriginOS Stock IME**)

> **Transparență obligatorie:** **Gboard** (`com.google.android.inputmethod.latin`) și **Microsoft SwiftKey** (`com.touchtype.swiftkey`) **NU sunt instalate** pe acest `vivo X200 Ultra` (ROM chinezesc OriginOS 7). În conformitate cu regula de onestitate tehnică, coloanele pentru Gboard și SwiftKey sunt marcate explicit **`NOT INSTALLED / BLOCKED`** — nu introducem cifre inventate sau publicitare.

---

## 1. Tabel comparativ pe același telefon (`vivo X200 Ultra`)

| Indicator | **D&TED Android (`v0.6.46`)** | **vivo OriginOS IME (stock)** | **Gboard** | **Microsoft SwiftKey** |
|---|---|---|---|---|
| **Instalat pe telefon** | **DA (`5,97 MB` APK)** | DA (preinstalat OEM) | `NOT INSTALLED` | `NOT INSTALLED` |
| **Dictare română 100% offline, 0% Google/cloud** | **DA (`whisper.cpp` Q4_0 RO, `RTF 0,30–0,37×`)** | NU (orientat CN/EN, cloud vivo) | `BLOCKED (neinstalat)` | `BLOCKED (neinstalat)` |
| **Diacritice românești (`ă, â, î, ș, ț`) native** | **DA** (hint colț pe A/S/T/I + apăsare lungă + rând opțional) | Limitat / fără layout RO dedicat | `BLOCKED (neinstalat)` | `BLOCKED (neinstalat)` |
| **Dicționar românesc + 20 perechi confuzabile + morfologie** | **DA (`172k+` cuvinte, 0% telemetrie)** | NU | `BLOCKED (neinstalat)` | `BLOCKED (neinstalat)` |
| **Glide Typing local** | **DA (100% offline)** | DA (EN/CN) | `BLOCKED (neinstalat)` | `BLOCKED (neinstalat)` |
| **Swipe cursor pe Space & swipe stânga pe Backspace** | **DA** | Parțial | `BLOCKED (neinstalat)` | `BLOCKED (neinstalat)` |
| **Moduri ergonomice (Normal / O mână / Split / Landscape / Resize 80–135%)** | **DA** (fără mod Flotant încă) | DA | `BLOCKED (neinstalat)` | `BLOCKED (neinstalat)` |
| **Auto-update direct din GitHub (fără Play Store)** | **DA (`AndroidAppUpdater`)** | Prin V-Appstore | `BLOCKED (neinstalat)` | `BLOCKED (neinstalat)` |

---

## 2. Prioritizare backlog rămas (P0–P3)

- **P0:** **0 defecte deschise** (bucla de repetiție din `v0.6.45` a fost prinsă în captura reală și reparată în `v0.6.46`).
- **P1:** **0 defecte deschise** (adaptare landscape, TalkBack complet, `audio_ctx` dinamic + `Q4_0 SDOT` validate).
- **P2:** Test comparativ cronometrat (WPM uman + erori) după instalarea manuală a Gboard/SwiftKey din Play Store pe același dispozitiv.
- **P3:** Mod tastatură flotantă (drag liber pe ecran) pentru tablete / ecrane mari.
