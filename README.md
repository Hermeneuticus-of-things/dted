<!-- D&Ted · Dictare, transcriere și tastatură locală în limba română -->

<div align="center">

<img src="docs/img/hero.svg" alt="D&amp;Ted — Vorbești românește. Programul scrie.: dictare live cuvânt cu cuvânt, 5,8% WER pe română vorbită, ~0,25 s pe bucată de 2 s, 100% local" width="100%">

**Dictare, transcriere și tastatură inteligentă în limba română** — pe **Windows**, **Linux** și **Android**,
100% local, fără internet, fără cont, fără cloud și fără servicii Google.

[![Versiune Desktop](https://img.shields.io/github/v/release/Hermeneuticus-of-things/dted?label=desktop&color=2563eb)](https://github.com/Hermeneuticus-of-things/dted/releases/latest)
[![Android APK](https://img.shields.io/badge/android-v0.6.43%20APK-3ddc84?logo=android&logoColor=white)](https://github.com/Hermeneuticus-of-things/dted/releases/tag/android-v0.6.43)
[![Teste](https://img.shields.io/github/actions/workflow/status/Hermeneuticus-of-things/dted/ci.yml?label=CI&logo=github)](https://github.com/Hermeneuticus-of-things/dted/actions)
![Platforme](https://img.shields.io/badge/platforme-Windows%20%C2%B7%20Linux%20%C2%B7%20Android-0078d4)
![100% local](https://img.shields.io/badge/procesare-100%25%20local%C4%83-16a34a)

**[⬇️ Instalare](#instalare)** · [Ce este](#ce-este) · [Pentru cine](#pentru-cine) · [Ce face](#ce-face) · [Cum funcționează](#-cum-funcționează) · [Cum lucrezi](#-cum-lucrezi) · [Android](#-dted-android) · [Roadmap](#ce-s-a-făcut-și-ce-urmează)

</div>

---

## 🔎 Dovada, la prima vedere

<div align="center">
<img src="docs/img/interfata-v064.png" alt="Fereastra D&amp;Ted Desktop: editorul cu textul dictat, bara contextuală de dictare dedesubt — Dictează (F5), Pauză microfon, P alineat, I alineat — și vumetru în dB" width="880">
</div>

Interfața se adaptează contextului: în timpul dictării vezi **doar comenzile de dictare**, iar când asculți o înregistrare **doar comenzile de redare**. Pe **Android**, D&Ted funcționează ca tastatură nativă completă în orice aplicație, cu dictare vocală offline (`0% Google`), dicționar românesc de 172.716 cuvinte și scriere prin glisare (Glide Typing).

<a id="instalare"></a>

## ⬇️ Instalare

### Windows (10/11, x64)

| Vrei… | Alege varianta | Ce faci apoi |
|---|---|---|
| **Cel mai simplu** | **[⬇️ Ultimul instalator](https://github.com/Hermeneuticus-of-things/dted/releases/latest)** | descarci `Setup.DTED-<versiune>.exe`, dublu clic → Next |
| **Fără instalare** | **[⬇️ Arhiva portabilă](https://github.com/Hermeneuticus-of-things/dted/releases/latest)** | dezarhivezi `portabil-DTED-<versiune>.zip` → pornești `DTED.exe` |
| **Totul automat** | PowerShell: `irm https://raw.githubusercontent.com/Hermeneuticus-of-things/dted/main/dted-bootstrap.ps1 \| iex` | detectează automat ultimul release, verifică integritatea și instalează |

### Linux (x86_64)

| Vrei… | Rulează în terminal | Ce face |
|---|---|---|
| **Totul automat (recomandat)** | `curl -fsSL https://raw.githubusercontent.com/Hermeneuticus-of-things/dted/main/dted-bootstrap.sh \| bash` | creează mediu Python izolat, verifică integritatea și instalează comanda `dted` |
| **Manual** | descarcă `dted-<versiune>-linux.tar.gz` din [Releases](https://github.com/Hermeneuticus-of-things/dted/releases/latest), apoi `tar -xzf … && ./install.sh` | instalează `faster-whisper` + `CTranslate2`, intrare în meniu și modelul local (~1,6 GB) |

Necesită Python 3.10–3.12 (`venv`) și `libportaudio2` / `portaudio`. Pentru plăci NVIDIA, bibliotecile CUDA pot fi descărcate opțional din program. Detalii complete: [`LINUX.md`](LINUX.md).

### Android (APK nativ, `arm64-v8a`, Android 8.0+)

| Vrei… | Link direct | Ce primești |
|---|---|---|
| **Tastatură + dictare offline (0% Google)** | **[⬇️ D&Ted Android APK (`android-v0.6.43`)](https://github.com/Hermeneuticus-of-things/dted/releases/tag/android-v0.6.43)** | tastatură nativă completă în română + dictare locală ONNX (`Whisper Turbo RO`, `Parakeet TDT v3` sau `Whisper Base`) |

1. Instalezi fișierul `DTED-Android-<versiune>.apk` din [Releases](https://github.com/Hermeneuticus-of-things/dted/releases).
2. Deschizi **D&Ted → Setări**, descarci (sau imporți prin USB) un model local (recomandat: **Whisper Turbo RO**, 563 MB).
3. Activezi și selectezi **Tastatura D&Ted** din Setările Android — din acel moment dictezi și tastezi 100% offline în orice aplicație.

> **Ai deja D&Ted pe Desktop?** Apasă **📦 Actualizări** din program. Aplicația verifică manifestul stabil `main/versiuni.json`, validează arhiva `program.zip` și păstrează backup pentru revenire ([`docs/ACTUALIZARI.md`](docs/ACTUALIZARI.md)).

### 🗺️ Stare platforme

| Platformă | Stare | Detalii |
|---|---|---|
| **Windows 10/11 (x64)** | **Disponibil (stabil)** | Instalator `.exe`, portabil `.zip`, actualizări din aplicație, dictare globală cu HUD live, criptare locală pe disc |
| **Linux (x86_64)** | **Disponibil** | Instalator `dted-bootstrap.sh` și arhivă `.tar.gz`, aceleași motoare `faster-whisper` / `CTranslate2` ([`LINUX.md`](LINUX.md)) |
| **Android (`arm64-v8a`)** | **Disponibil (APK nativ)** | Tastatură completă + dictare offline `sherpa-onnx` (`0% Google`), dicționar 172.716 cuvinte RO, Glide Typing, auditată pe dispozitiv real |
| **macOS (Apple Silicon / Intel)** | **În plan** | Nucleul Python este cross-platform; urmează pachet `.pkg`/app bundle, roți `arm64` și notarizare |

Cerințe desktop: Windows 10/11 x64 sau Linux x86_64 (Python 3.10–3.12) · 8 GB RAM recomandate · ~4 GB disc (+ ~1,9 GB opțional pentru CUDA pe NVIDIA).

---

## Ce este

**D&Ted** este un sistem complet de **dictare vocală, transcriere și tastare în limba română**, construit pentru lucru serios cu text lung — cărți, lucrări academice, note și mesaje zilnice.

- **Pe Desktop (Windows & Linux):** dictezi capitole întregi non-stop, vezi textul curgând **cuvânt cu cuvânt**, îl asculți cu marcaje `[mm:ss]`, îl dictezi direct în Word/browser prin HUD live și îl exporți în DOCX, ODT, PDF, SRT etc.
- **Pe Android:** tastatură nativă românească completă, rapidă și 100% offline, cu dictare vocală locală, diacritice prin apăsare lungă + glisare, predicție/autocorectare conservatoare și Glide Typing.

Totul rulează **local, pe dispozitivul tău**.

## Pentru cine

Pentru autori de cărți, studenți, cercetători, jurnaliști, persoane pentru care tastarea prelungită este obositoare și pentru oricine vrea ca textele personale să nu plece niciodată în cloud.

## Ce face

| | |
|---|---|
| **Scrie pe măsură ce vorbești** | transcriere live cuvânt cu cuvânt pe desktop și previzualizare live pe Android, fără a aștepta finalul frazei |
| **Respectă limba română (DOOM 3 / NFC)** | diacritice corecte cu virgulă dedesubt (`ș`, `ț`, `ă`, `â`, `î` — zero cedile), comenzi vocale românești și dicționar extins |
| **Funcționează în orice aplicație** | dictare globală cu HUD semitransparent pe Windows și tastatură IME nativă + bulă flotantă pe Android |
| **Ține datele strict locale** | zero conturi, zero servicii Google, zero trimitere de audio sau text pe servere externe |

## ⚙️ Cum funcționează

### Motorul Desktop (Windows & Linux)

- **Runtime:** [faster-whisper](https://github.com/SYSTRAN/faster-whisper) peste [CTranslate2](https://github.com/OpenNMT/CTranslate2), cu selecție automată **NVIDIA CUDA** (float16, ~20× mai repede decât timpul real) sau **CPU** (aceeași calitate).
- **Modele măsurate pe română vorbită reală** (WER = rată de cuvinte greșite; detalii în [`docs/MODELE_ROMANA.md`](docs/MODELE_ROMANA.md)):

| Model Desktop | Carte (30 s) | Total | Viteză (30 s audio) | Mărime |
|---|---|---|---|---|
| **eek whisper-turbo-ro** — implicit ✔ | **5,4%** | **5,8%** | 1,3 s | 800 MB |
| Whisper large-v3-turbo (standard) | 12,2% | 10,9% | 1,6 s | 1,6 GB |
| Fine-tunat RO (TransferRapid) | 47,3% ⚠️ | 37,0% | 0,7 s | 1,6 GB |

<sub>⚠️ Modelele fine-tunate pe clipuri scurte pot tăia frazele lungi. Modelul se schimbă dintr-un clic în Setări → „Cum transcrie”.</sub>

<a id="-dted-android"></a>

### Motorul Android (100% offline, 0% Google)

Pe Android, fiecare componentă lingvistică este separată și auditată independent (rapoarte complete în `android/docs/`):

| Componentă Android | Implementare | Status verificat |
|---|---|---|
| **Recunoaștere vocală (ASR)** | `sherpa-onnx 2.0.3` ONNX: **Whisper Turbo RO** (implicit, 563 MB, blochează `ro`), **Parakeet TDT v3** (465 MB), **Whisper Base** (207 MB) | CPU (6 fire) confirmat stabil; panou onest de diagnostic hardware în Setări ([`ANDROID_ACCELERATOR_AUDIT.md`](android/docs/ANDROID_ACCELERATOR_AUDIT.md)) |
| **Dicționar & Ortografie RO** | `LocalDictionary` + lexicon **LibreOffice Hunspell `ro_RO`** (**172.716 cuvinte** NFC, 0 cedile, încărcat asincron `O(1)`) | Izolat pe limbă, protejează perechile minime (*peste/pește*, *fata/față*, *masa/masă*) și numele proprii ([`ROMANIAN_SPELLCHECK_AUDIT.md`](android/docs/ROMANIAN_SPELLCHECK_AUDIT.md)) |
| **Glide Typing (glisare)** | `GlideTypingEngine` local (scorare geometrică + restaurare diacritice) | **Top-1: 96,6%**, **Top-3: 100%**, **3,70 ms/cuvânt** ([`GLIDE_TYPING_BENCHMARK.md`](android/docs/GLIDE_TYPING_BENCHMARK.md)) |
| **Post-procesare RO** | `RomanianTextProcessor` (normalizare `ș`/`ț`, comenzi vocale RO, filtru anti-halucinații, termeni proprii) | Paritate completă cu desktop; zero conținut dictat în `logcat` |

## 🎙 Cum lucrezi

1. **Pe Desktop:** pornești aplicația → aștepți „modelul e încărcat” → apeși **⏺ Dictează (F5)** și vorbești natural. Folosești **⏎ P alineat (F6)** / **⇥ I alineat (Shift+F6)**, **⏸ Pauză microfon**, **⏱ Semn (Ctrl+B)** pentru `[mm:ss]`, **▶ Ascultă (F9)** și **Ctrl+S** pentru export (cu criptare AES-256 opțională).
2. **În orice aplicație Windows:** activezi modul global din Setări/tray, apeși tasta configurată (implicit `F9`), vorbești cu HUD live semitransparent sus, iar textul intră direct în Word, LibreOffice, browser sau email.
3. **Pe Android:** deschizi orice câmp de text, tastezi cu diacritice prin apăsare lungă pe `A`/`I`/`S`/`T` (sau rând dedicat), glisezi pentru Glide Typing sau apeși **🎤** pentru dictare offline live.

<div align="center">
<img src="docs/img/comenzi.svg" alt="Comenzi vocale românești: punct, virgulă, paragraf nou, ghilimele, paranteze, linie de dialog, procent, slash, ampersand" width="860">
</div>

**Comenzi vocale:** rostite clar cu o scurtă pauză — „punct”, „virgulă”, „punct și virgulă”, „două puncte”, „semnul întrebării”, „semnul exclamării”, „deschide/închide ghilimele”, „deschide/închide paranteză”, „linie de dialog”, „paragraf nou”, „rând nou”, plus comanda de anulare „șterge ultima propoziție” / „șterge asta”. Lista completă este în aplicație (`F1 → Comenzi vocale`).

## Funcțiile, pe rând

### Desktop (Windows & Linux)
- Dictare live pentru text lung + transcriere în lot a fișierelor audio (`MP3`, `WAV`, `M4A`, `OGG`, `FLAC`, `Opus`).
- Modul global „Dictare în orice aplicație” (Windows) cu **HUD live semitransparent (click-through)** și mod Toggle.
- Evidențierea cuvintelor nesigure (`Ctrl+Shift+N`), învățare locală de termeni din manuscrise (`.txt`, `.md`, `.docx`) și curățare automată a repetițiilor.
- Listă „Dictările mele” + Coș de reciclare, marcaje de timp `[mm:ss]` cu redare sincronă, vumetru dB și teme calde Hallmark (Luminos / Întunecat / Sistem).
- Export în **DOCX, ODT, TXT, RTF, HTML, SRT, VTT, PDF** + criptare AES-256 cu parolă și criptare automată pe disc pe Windows.
- Actualizări din aplicație, verificare sistem (CPU/RAM/disc/GPU) și mod serviciu (`--serviciu`).

### Android (Tastatură & Dictare)
- **Experiență completă de tastare** independentă de dictare: Shift inteligent / Caps Lock, 5 profiluri ergonomice (`Simplă`, `Completă`, `O mână`, `Compactă`, `Personalizată`), scalare vectorială, moduri split / o mână, panouri Emoji, Unicode `Ω`, Emoticons `☺`, Clipboard cu șabloane și NumPad.
- **3 sisteme independente de confirmare la apăsare**: haptic (4 niveluri + reacții per eveniment), vizual (6 stiluri: Glow, Light Flash, Border, Ripple, Glass, Pop-up) și sonor (volum reglabil), plus contrast ridicat și TalkBack.
- **Dictare 100% locală** cu egalizator live, previzualizare în timp real, anulare rapidă a autocorectării (`↩ original`), Mod Incognito, Economisire baterie și **panou onest de diagnostic hardware** în Setări.

<div align="center">
<img src="docs/img/taste-rapide-v064.png" alt="Setări → Taste rapide în D&amp;Ted Desktop: configurarea scurtăturilor de la tastatură cu revenire la valorile implicite" width="640">
</div>

## Cum lucrăm împreună

Tu dictezi, tastezi și decizi ce rămâne în document; aplicația îți oferă sugestii transparente și anulează dintr-o atingere orice autocorectare. Textele, înregistrările și dicționarul personal rămân exclusiv pe dispozitivul tău. Rapoartele de eroare sunt opționale și nu conțin niciodată textul tău sau căi personale.

### 🆕 Ce e nou în v0.6.20

- **HUD live semitransparent sus (click-through)** — când dictezi în Word, LibreOffice, Notepad sau browser pe Windows, vezi cuvintele curgând live sus pe ecran, fără să fure focusul sau să blocheze clicurile.
- **Mod Toggle (apasă o dată / oprești o dată) + fallback „Copiat — apasă Ctrl+V”** — nu mai trebuie să ții tasta apăsată la texte lungi, iar pe ferestre cu drepturi de Administrator textul rămâne în siguranță în clipboard.
- **Infrastructură pregătită pentru semnare digitală** ([`docs/CODE_SIGNING.md`](docs/CODE_SIGNING.md)) și **fundație pentru motorul local Android**.

### 📱 Noutăți D&Ted Android (`android-v0.6.43`)

- **Dicționar românesc complet offline (172.716 cuvinte)** din LibreOffice Hunspell `ro_RO` (NFC, zero cedile), izolare strictă pe limbă și protecție pentru perechile minime contextuale și nume proprii.
- **Tastatură matură și configurabilă**: diacritice prin apăsare lungă + glisare pe `A`/`I`/`S`/`T`, 5 preseturi ergonomice, 3 canale independente de feedback (haptic, vizual, sonor), anulare autocorectare (`↩ original`), Glide Typing (`Top-1: 96,6%`, `Top-3: 100%`) și `Keyboard Lab` pentru validare automată pe telefon real.
- **Telemetrie hardware onestă** și respect strict al confidențialității (`0% Google`, zero text dictat în loguri).

<details>
<summary><strong>Istoric versiuni Desktop anterioare (v0.6.6 – v0.6.19)</strong></summary>

- **v0.6.19** — Mod secundar „Dictare în orice aplicație” pe Windows (tastă globală `F9`, restaurare clipboard, protecție câmpuri parolă, indicator flotant discret).
- **v0.6.18** — Pornire curată după actualizare, o singură instanță activă, închidere imediată a microfonului, ieșire vizibilă în consolă pentru `--verifica` / `--transcrie`.
- **v0.6.17** — Temă caldă Hallmark, filtru anti-halucinație, evidențiere cuvinte nesigure (`Ctrl+Shift+N`), învățare termeni din manuscrise, comandă vocală „șterge ultima propoziție”.
- **v0.6.16** — Dictare românească mult mai precisă (până la 4× mai puține cuvinte ratate), context între segmente și compatibilitate directă cu actualizarea din program.
- **v0.6.15** — Comenzi vocale contextuale mai curate (*„un punct de vedere”*, *„o virgulă”* nu mai declanșează punctuație greșită) și selecție stabilă a modelelor locale.
- **v0.6.14** — Criptare automată pe disc pentru texte, dictări și copii de siguranță pe Windows.
- **v0.6.6 – v0.6.10** — Sfaturi contextuale inteligente, formatare predictibilă și actualizări automate din aplicație.

</details>

## Ce s-a făcut și ce urmează

### Deja disponibil

- [x] **Dictare și transcriere locală Windows & Linux** cu `faster-whisper` / `CTranslate2`, GPU NVIDIA CUDA sau CPU.
- [x] **Actualizări verificate din aplicație** din endpoint stabil, cu backup și revenire curată.
- [x] **Textele și dictările salvate, criptate din oficiu** pe disc pe Windows (exporturile DOCX/ODT rămân lizibile normal).
- [x] **Dictare în orice aplicație pe Windows** cu HUD live semitransparent și mod Toggle.
- [x] **Aplicație și tastatură nativă Android (`0% Google`)** — dictare offline ONNX, dicționar românesc de 172.716 cuvinte, autocorectare conservatoare, Glide Typing și suita QA pe dispozitiv real.

### În plan

- [ ] **Aplicație nativă pentru macOS** — pachet `.pkg`/app bundle și optimizare Apple Silicon (`arm64`).
- [ ] **Modele ASR românești de generație nouă pe Android** — evaluare ONNX pentru `eek/whisper-turbo-ro-en` (MIT) și `SpeD Parakeet Romanian 110M` (Apache 2.0), plus accelerare Qualcomm QNN/HTP confirmată pe dispozitive Snapdragon.
- [ ] **Corectare contextuală pe frază (N-gram / DOOM 3)** — dezambiguizare automată în context pentru perechile minime românești.
- [ ] **Suport multilingv extins** (EN, FR, DE cu modele locale dedicate; româna rămâne implicită).
- [ ] **Instalare partajată pe Windows („pentru toți utilizatorii”)**, editare audio directă în înregistrare, comenzi vocale avansate de selecție/formatare și prioritate activă în lista dictărilor.

**Limite oneste:** criptarea automată pe disc este implementată momentan pe Windows (CNG); pe Android, execuția confirmată în `sherpa-onnx 2.0.3` este **CPU** (NNAPI este experimental/neconfirmat fără QNN Execution Provider).

### ❓ Întrebări frecvente

**Primele cuvinte apar mai lent la pornire?** Așteaptă mesajul „modelul e încărcat” în bara de jos — apoi dictarea pornește instant.

**Merge fără placă video dedicată?** Da — rulează pe CPU pe Windows, Linux și Android, cu aceeași calitate lingvistică. Cu placă NVIDIA pe desktop, poți descărca suportul CUDA din Setări.

**Cine vede textul sau vocea mea?** Nimeni. Transcrierea, dicționarul și Glide Typing-ul sunt 100% locale; internetul este folosit doar dacă apeși explicit pe descărcare model, actualizare sau trimitere raport.

### 🐞 Găsești o problemă? Raportează dintr-un clic

La orice eroare pe desktop apare discret „⚠ Trimite raportul?” — fereastra vine completată din jurnalul tehnic, **fără text din document și fără căi personale** (anonimizate automat). Poți deschide direct un tichet pe [GitHub Issues](https://github.com/Hermeneuticus-of-things/dted/issues).

### ⚙️ Detalii tehnice

**Desktop (Python / PySide6):**

```bash
git clone https://github.com/Hermeneuticus-of-things/dted.git
cd dted
python -m venv .venv
.venv\Scripts\python -m pip install -r requirements.txt pytest
.venv\Scripts\python scripts\check_release_contract.py
.venv\Scripts\python -m pytest -q teste
.venv\Scripts\python pornire.py
```

**Android (Kotlin / Gradle / `sherpa-onnx`):**

```bash
cd android
./gradlew testDebugUnitTest assembleRelease
```

Documentație și rapoarte de audit: [`docs/MODELE_ROMANA.md`](docs/MODELE_ROMANA.md) · [`LINUX.md`](LINUX.md) · [`docs/ACTUALIZARI.md`](docs/ACTUALIZARI.md) · [`docs/LICENSES_DICTIONARIES.md`](docs/LICENSES_DICTIONARIES.md) · [`android/docs/ANDROID_ENGINE_SELECTION.md`](android/docs/ANDROID_ENGINE_SELECTION.md) · [`android/docs/ANDROID_ACCELERATOR_AUDIT.md`](android/docs/ANDROID_ACCELERATOR_AUDIT.md) · [`android/docs/ANDROID_REPAIR_LOG.md`](android/docs/ANDROID_REPAIR_LOG.md).

<div align="center">

**[⬇️ Desktop (Windows / Linux)](https://github.com/Hermeneuticus-of-things/dted/releases/latest)** · **[📱 Android APK](https://github.com/Hermeneuticus-of-things/dted/releases/tag/android-v0.6.43)** · **[🐞 Raportează o problemă](https://github.com/Hermeneuticus-of-things/dted/issues)**

Cu 🎙 și 🤍 pentru limba română

<sub>D&amp;Ted v0.6.20 (Desktop) · D&amp;Ted Android v0.6.43 · faster-whisper / CTranslate2 · sherpa-onnx · PySide6 · Kotlin</sub>

</div>
