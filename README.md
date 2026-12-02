<!-- D&TED · Dictare și transcriere locală în limba română -->

<div align="center">

<img src="docs/img/hero.svg" alt="D&amp;TED — Vorbești românește. Programul scrie.: dictare live cuvânt cu cuvânt, 5,8% WER pe română vorbită, ~0,25 s pe bucată de 2 s, 100% local" width="100%">

**Dictare și transcriere în limba română** — pentru text lung de carte, pe calculatorul tău,
fără internet, fără cont, fără cloud.

[![Versiune](https://img.shields.io/github/v/release/Hermeneuticus-of-things/dted?include_prereleases&label=versiune&color=2563eb)](https://github.com/Hermeneuticus-of-things/dted/releases)
[![Teste](https://img.shields.io/github/actions/workflow/status/Hermeneuticus-of-things/dted/ci.yml?label=teste&logo=github)](https://github.com/Hermeneuticus-of-things/dted/actions)
![Windows 10/11](https://img.shields.io/badge/platform-Windows%2010%2F11-0078d4?logo=windows11)
![100% local](https://img.shields.io/badge/procesare-100%25%20local%C4%83-16a34a)

**[⬇️ Descarcă](#instalare)** · [Ce este](#ce-este) · [Pentru cine](#pentru-cine) · [Ce face](#ce-face) · [Cum lucrezi](#-cum-lucrezi) · [Ce urmează](#ce-s-a-făcut-și-ce-urmează)

</div>

---

## 🔎 Dovada, pe prima vedere

<div align="center">
<img src="docs/img/interfata-v064.png" alt="Fereastra D&amp;TED: editorul cu textul dictat, bara de dictare dedesubt — Dictează (F5), Pauză microfon, P alineat, I alineat — și vumetru în dB" width="880">
</div>

Bara de jos se schimbă cu contextul: la dictare vezi **doar butoanele de dictare**,
când există o înregistrare **doar butoanele de redare** — nimic care să te încurce.

<a id="instalare"></a>

## ⬇️ Instalare

**Windows (10/11, x64) — alege UNA din variante:**

| Vrei… | Apasă aici | Apoi… |
|---|---|---|
| **Cel mai simplu** | **[⬇️ Ultimul instalator](https://github.com/Hermeneuticus-of-things/dted/releases/latest)** | alege `Setup.DTED-<versiune>.exe`; totul inclus, dublu clic → Next |
| **Fără instalare** | **[⬇️ Ultima versiune portabilă](https://github.com/Hermeneuticus-of-things/dted/releases/latest)** | descarcă arhiva `portabil-DTED-<versiune>.zip`, dezarhivezi → `DTED.exe` |
| **Totul automat** | PowerShell: `irm https://raw.githubusercontent.com/Hermeneuticus-of-things/dted/main/dted-bootstrap.ps1 \| iex` | găsește release-ul „latest”, verifică SHA-256 și instalează |

**Linux (x86_64) — alege UNA din variante, la fel ca la Windows:**

| Vrei… | Rulează în terminal | Apoi… |
|---|---|---|
| **Totul automat (recomandat)** | `curl -fsSL https://raw.githubusercontent.com/Hermeneuticus-of-things/dted/main/dted-bootstrap.sh \| bash` | găsește release-ul „latest”, verifică SHA-256 și instalează tot |
| **Manual** | descarcă `dted-<versiune>-linux.tar.gz` din [Releases](https://github.com/Hermeneuticus-of-things/dted/releases/latest), apoi `tar -xzf …` și `./install.sh` | mediu Python propriu + comanda `dted` + intrare în meniu + modelul |

Instalarea pe Linux în câteva cuvinte: scriptul își face singur un mediu Python
propriu (fără drepturi de administrator și fără să atinge Pythonul sistemului),
instalează bibliotecile de transcriere la versiunile testate (faster-whisper +
CTranslate2, fără PyTorch), copiază programul, pune comanda `dted` și o
scurtătură în meniul de aplicații, apoi descarcă și verifică modelul (~1,6 GB).
Îți cere doar două lucruri: Python 3.10–3.12 cu `venv`, iar la microfon
biblioteca PortAudio — pe care scriptul o poate instala singur, cu acordul tău
(`sudo apt install libportaudio2` / `dnf install portaudio` / `pacman -S portaudio`).
Cu placă NVIDIA, bibliotecile CUDA se descarcă opțional, din program
(Verificare → „Descarcă bibliotecile pentru placa video”). Detalii: [`LINUX.md`](LINUX.md).

**Ai deja D&TED?** → **📦 Actualizări** în program. Aplicația citește manifestul fix
`main/versiuni.json`, verifică SHA-256 și păstrează backup pentru revenire. La fiecare
release, `program.zip` este publicat în aceeași cale stabilă; vezi
[`docs/ACTUALIZARI.md`](docs/ACTUALIZARI.md) pentru procedura de publicare.

### 🗺️ Alte platforme — pe viitor (de nu uitat)

| Platformă | Stare | Ce lipsește pentru lansare |
|---|---|---|
| **macOS** | **nu există încă** — nucleul e Python cross-platform, deci portarea e realistă | instalează `.pkg`/`install.sh` pentru macOS, bibliotecile ARM (CTranslate2 are roți `arm64`), microfon (PortAudio din Homebrew), notarizare/app bundle |
| **Android** | **nu există încă** — necesită efort serios de portare | UI mobil (PySide6 nu merge pe Android; se ia în calcul un frontend separat), motorul prin CTranslate2 Android sau server local, microfon din API-ul Android |

La fiecare pas făcut spre aceste platforme, actualizează acest tabel și
[`LINUX.md`](LINUX.md) (viitor: `MACOS.md` / `ANDROID.md`).

Toate fișierele și sumele SHA-256 sunt în release-ul cel mai nou de pe
[GitHub Releases](https://github.com/Hermeneuticus-of-things/dted/releases/latest).
Cerințe: Windows 10/11 x64 sau Linux x86_64 (Python 3.10–3.12) · 8 GB RAM
recomandate · ~4 GB disc (+ ~1,9 GB în plus dacă vrei CUDA pe NVIDIA).

---

## Ce este

**D&TED e un program de dictare în română**, gândit pentru volume: dictezi capitole
întregi non-stop, textul curge pe ecran **cuvânt cu cuvânt, pe măsură ce vorbești**,
îl asculți și îl corectezi cu semne de timp `[mm:ss]`, apoi îl salvezi ca document
(DOCX, ODT, PDF, TXT…). Transcrie și **fișiere audio** gata înregistrate.
Totul rulează local, pe calculatorul tău.

## Pentru cine

Pentru autori de cărți, studenți și cercetători care scriu lucrări lungi, pentru
cei cărora le este greu să tasteze mult și pentru oricine preferă ca documentele
personale să rămână pe propriul calculator.

## Ce face

| | |
|---|---|
| **Scrie pe măsură ce vorbești** | vezi textul în timp ce dictezi, fără să aștepți terminarea unui capitol |
| **Te ajută să structurezi textul** | comenzile vocale și pauzele pot adăuga semne de punctuație, rânduri noi și alineate |
| **Îți păstrează controlul** | corectezi textul, îl asculți și îl exporți în formatul de care ai nevoie |
| **Ține documentele pe calculatorul tău** | transcrierea se face local, fără cont și fără încărcarea textului în cloud |

## ⚙️ Cum funcționează

- **Recunoașterea vocii**: programul folosește un model de transcriere care rulează
  pe calculatorul tău. Poate folosi o placă video NVIDIA sau procesorul.
- **Motor**: [faster-whisper](https://github.com/SYSTRAN/faster-whisper) peste
  [CTranslate2](https://github.com/OpenNMT/CTranslate2) — pe placă video NVIDIA (CUDA, float16,
  ~20× mai repede decât timpul real) sau pe procesor (CPU, float32, aceeași calitate).
  Programul își alege singur dispozitivul.
- **Modele** — măsurate pe mostre reale de română vorbită (WER = cuvinte greșite):

| Model | Carte (30 s) | Total | Viteză (30 s audio) | Mărime |
|---|---|---|---|---|
| **eek whisper-turbo-ro** — implicit ✔ | **5,4%** | **5,8%** | 1,3 s | 800 MB |
| Whisper large-v3-turbo (standard) | 12,2% | 10,9% | 1,6 s | 1,6 GB |
| Fine-tunat RO (TransferRapid) | 47,3% ⚠️ | 37,0% | 0,7 s | 1,6 GB |

<sub>⚠️ fine-tunatul taie textul lung — bun doar pentru clipuri scurte. Se schimbă din Setări → „Cum transcrie”, unde fiecare model poate fi <b>descărcat cu un buton</b> (sursă fixă + SHA-256).</sub>

- **Live cuvânt cu cuvânt**: bucăți adaptive 0,8–2,0 s tăiate la pauzele naturale; o bucată de 2 s
  se transcrie în ~0,25 s pe GPU; afișarea provizorie arată cuvintele pe măsură ce le rostești,
  apoi bucata finală le confirmă.
- **Măsurătorile complete**: [`docs/MODELE_ROMANA.md`](docs/MODELE_ROMANA.md).

## 🎙 Cum lucrezi

1. Pornești programul — modelul se încarcă singur în fundal (bara de jos anunță „modelul e încărcat”).
2. **⏺ Dictează (F5)** și vorbește non-stop. Nu aștepți după program; el nu așteaptă după tine.
3. Te-ai încurcat? **⏎ P alineat (F6)** / **⇥ I alineat (Shift+F6)**. Vorbește cineva lângă tine?
   **⏸ Pauză microfon** — programul nu aude nimic până la reluare.
4. **⏱ Semn (Ctrl+B)** pune `[mm:ss]` în text; **▶ Ascultă (F9)** redă exact locul respectiv.
5. Corectezi direct în editor — și programul învață corecturile tale.
6. **Ctrl+S** salvezi în formatul vrei, cu parolă AES-256 dacă vrei.

<div align="center">
<img src="docs/img/comenzi.svg" alt="Comenzi vocale: vocea devine text punctuat — punct, virgulă, paragraf nou, ghilimele, paranteze, linie de dialog, procent, slash, ampersand" width="860">
</div>

**Comenzi vocale** — rostite clar, cu o pauză scurtă înainte și după: „punct”, „virgulă”,
„punct și virgulă”, „două puncte”, „semn de întrebare”, „semnul exclamării”, „deschide/închide
ghilimele”, „deschide/închide paranteză”, „cratimă”, „linie de dialog”, „linie de pauză”,
„procent”, „slash”, „ampersand”, „paragraf nou”, „rând nou”. Lista completă e **în program**:
F1 → „Comenzi vocale”, plus „Citește-mă.txt” lângă aplicație.

**Tastele principale** (se schimbă din Setări → „Taste rapide” — merg imediat, iar scurtătura
stă scrisă pe fiecare buton): F5 dictează · F9 ascultă · F7/F8 derulare · F10–F12 viteze ·
F6 P alineat · Shift+F6 I alineat · Ctrl+B semn.

**Sfaturi inteligente în interfață**: bara de jos îți amintește, în funcție de context, ce
comandă îți folosește acum — cu „↻” pentru alt sfat și „×” dacă vrei liniște (revin din
Setări → Aspect).

## Funcțiile, pe rând

- Dictare pentru text de carte · transcriere de fișiere (MP3/WAV/M4A/OGG/FLAC/Opus, în rând)
- Listă „Dictările mele” (Dată, Oră, Durată, Prioritate, Nume, notițe) · Coș de reciclare
- Activare vocală (opțional) · fereastră mică mereu deasupra · comenzi vocale
- Curățenie automată a bâlbâielilor · reglaj automat al microfonului (vumetru în dB)
- Căutare (Ctrl+F) · zoom text · teme Luminos/Întunecat/Ca Windows
- Export DOCX, ODT, TXT, RTF, HTML, SRT, VTT, PDF · criptare AES-256 cu parolă
- Verificare calculator (CPU/RAM/disc/GPU+VRAM) · actualizări din program · mod serviciu (`--serviciu`)

<div align="center">
<img src="docs/img/taste-rapide-v064.png" alt="Setări → Taste rapide: fiecare comandă are un buton în care apeși combinația dorită, cu revenire la valorile din fabrică" width="640">
</div>

## Cum lucrăm împreună

Tu dictezi și decizi ce rămâne în document; programul îți arată textul, comenzile și
corecturile pentru a-l ajuta să se potrivească felului tău de lucru. Textul și corecturile
rămân pe calculatorul tău. Dacă alegi să trimiți un raport de eroare, acesta nu include
textul documentului sau căile personale de pe calculator.

### 🆕 Ce e nou în v0.6.6

- **Sfaturi inteligente în interfață** — o bară contextuală te învață programul în timp real:
  în timpul dictării îți amintește P/I alineat, pauza de microfon și comenzile vocale; după dictare,
  ascultarea și corecturile care se învață; la pornire, primii pași. Cu „↻” alt sfat, „×” liniște,
  și comutator permanent în Setări → Aspect.

### 🆕 Ce e nou în v0.6.9

- **Dictarea și formatarea textului sunt mai previzibile** — comenzile vocale pentru punctuație și alineate se aplică mai bine, iar textul recuperat după o problemă păstrează ce ai scris.
- **Pauzele și sfaturile din program se comportă mai natural**, pentru o experiență mai clară în timpul dictării.

### 🆕 Ce e nou în v0.6.10

- **Actualizările se găsesc din program**, fără să fie nevoie să cauți manual fișierul potrivit.

### 🆕 Ce e nou în v0.6.14

- **Textele și dictările tale, criptate din oficiu** — pe Windows, textele transcrise, dictările audio și copiile de siguranță sunt criptate pe disc; documentele exportate (DOCX/ODT) rămân lizibile normal.

### 🆕 Ce e nou în v0.6.15

- **Scriere mai curată în limba română** — cuvintele obișnuite precum *„un punct de vedere”*, *„o virgulă”*, *„cu cratimă”* sau *„în acest paragraf”* nu mai sunt transformate greșit în semne de punctuație ori rânduri noi, iar punctul de la finalul propoziției se păstrează înainte de *„Paragraf nou”*.
- **Alegerea modelului de transcriere din Setări funcționează și pentru modelele descărcate local**, fără să revină pe modelul implicit.

### 🆕 Ce e nou în v0.6.16

- **Dictare mult mai precisă în limba română (de până la 4× mai puține cuvinte ratate)** — programul nu mai taie bucățile în mijlocul cuvintelor lungi, păstrează contextul ultimelor fraze dictate și folosește o decodare mai atentă pe textul final, păstrând afișarea live rapidă.
- **Compatibil direct cu actualizarea din program** — toate versiunile deja instalate (v0.6.10+) primesc îmbunătățirea direct prin „Caută actualizări”, fără reinstalare. Măsurătorile complete pe 4 niveluri de dificultate lingvistică sunt în [`docs/MODELE_ROMANA.md`](docs/MODELE_ROMANA.md).

### 🆕 Ce e nou în v0.6.17

- **Culori calde Hallmark în toată interfața** — temă luminoasă și temă întunecată calde (hârtie crem, accente ocru-bronz, contrast verificat), aliniate vizual cu Pneuma Soft.
- **Dictare mai curată, cu mai puține greșeli** — filtru anti-halucinație pentru pauze și zgomot de fond, prag adaptiv pentru microfoane și căști Bluetooth și selecție automată pe WASAPI.
- **Evidențierea cuvintelor nesigure** — cuvintele cu încredere mică sunt subliniate discret în editor (fără să modifice textul salvat), cu `Ctrl+Shift+N` pentru a sări direct la următorul.
- **Învățare automată de termeni din manuscrise** — în Setări → *Limbă și termeni*, poți scana local un folder cu capitole (`.txt`, `.md`, `.docx`) ca programul să învețe numele proprii și termenii tăi, plus post-corecție automată la transcriere.
- **Comandă vocală de anulare** — rostită separat, „șterge ultima propoziție” / „șterge asta” șterge fraza curentă fără a deschide paragraf nou.

### 🆕 Ce e nou în v0.6.18

- **Instalare și pornire curată după actualizare** — o versiune nou instalată pornește garantat codul nou și curăță automat vechile pachete descărcate anterior.
- **O singură instanță, fără ferestre blocate** — dacă deschizi D&TED a doua oară, aduce fereastra existentă în față și iese curat.
- **Interfață mai curată** — eliminată dublura „Internet pornit” din bara de jos, butonul roșu „● Dictează (F5)” are simbol alb curat, scala vumetrului dB se afișează complet, iar închiderea aplicației oprește imediat microfonul.
- **Comenzi din linia de comandă vizibile în terminal** — `--verifica` și `--transcrie` afișează ieșirea direct în consolă și pe Windows.

### 🆕 Ce e nou în v0.6.19

- **Mod secundar „Dictare în orice aplicație” (Windows)** — activezi din Setări sau din pictograma din bara de sistem (system tray), ții apăsat tasta aleasă (implicit `F9`), vorbești în română, dai drumul, iar textul cu diacritice este scris direct în aplicația activă (Word, browser, email, Notepad), cu restaurarea automată a clipboard-ului și protecție pentru câmpurile de parolă.
- **Indicator flotant discret** — arată *„● D&TED ascultă…”* / *„D&TED transcrie…”* fără să fure focusul de la fereastra în care scrii.

### 🆕 Ce e nou în v0.6.20

- **HUD live semitransparent sus (click-through)** — când dictezi în Word, LibreOffice, Notepad, Notepad++ sau browser, vezi cuvintele curgând live sus pe ecran, semitransparent, fără să fure focusul sau să blocheze clicurile.
- **Mod Toggle (apasă o dată / oprești o dată) + fallback „Copiat — apasă Ctrl+V”** — nu mai trebuie să ții degetul apăsat pe `F9` la texte lungi, iar pe ferestre cu drepturi de Administrator textul rămâne în siguranță în clipboard.
- **Infrastructură pregătită pentru semnare digitală** ([`docs/CODE_SIGNING.md`](docs/CODE_SIGNING.md)) și **fundație Android pentru motor local independent** (`AudioSignalGuard` + verificare modele offline).

## Ce s-a făcut și ce urmează

### Deja disponibil

- [x] Actualizările se verifică dintr-o adresă stabilă, iar pachetul este verificat înainte de aplicare.
- [x] Pornirea după instalare sau actualizare este reparată.

### În plan

- [ ] **Aplicație pentru macOS** — aceeași experiență de dictare, nativ pe Mac
- [ ] **Aplicație nativă pentru Android OS** — aceeași experiență de dictare, direct pe telefon
- [ ] **Motoare de transcriere mai bune, în mai multe limbi** — pe măsură ce apar modele de calitate superioară, intră ca opțiuni, cu măsurători publicate
- [ ] **Corecția textului, îmbunătățită** — dicționar mai deștept, sugestii în context, corectări în timp real
- [ ] **Textele salvate, criptate din oficiu** — pe disc nu se poate citi nimic din afara aplicației, chiar fără parolă; textul iese doar prin Export sau Salvează
- [ ] **Alte limbi, cu recunoaștere vocală de calitate** — engleza prima, apoi cele cu modele locale bune; româna rămâne implicită și forțată
- [ ] Modelul „pentru toți utilizatorii” — instalare partajată (admin o singură dată)
- [ ] Editare audio — marcarea și ștergerea unor porțiuni din înregistrare
- [ ] Comenzi vocale avansate — selecție, formatare, controlul dictării pe voce
- [ ] Coloana Prioritate reală în lista dictărilor

**Limite oneste:** criptarea fișierelor e doar Windows (CNG); nucleul merge pe Linux, cu
detaliile din [`LINUX.md`](LINUX.md); comenzi vocale avansate — în lucru.

### ❓ Întrebări frecvente

**Primele cuvinte apar greșit la început?** Așteaptă „modelul e încărcat” în bara de jos — după el, dictarea pornește instant.

**Merge fără placă video?** Da — pe procesor, cu aceeași calitate, doar mai încet. Cu NVIDIA, butonul din Setări aduce CUDA (~1,2 GB).

**Cine vede textul meu?** Nimeni. Totul e local; actualizările și rapoartele sunt singurele cu internet, doar când apeși tu.

### 🐞 Găsești o problemă? Raportează dintr-un clic

La orice eroare apare discret „⚠ Trimite raportul?” — fereastra vine **deja completată** din
jurnal; tu adaugi doar ce făceai. Se trimite pe
[GitHub Issues](https://github.com/Hermeneuticus-of-things/dted/issues) — **fără text din carte,
fără căi personale** (anonimizate automat).

### ⚙️ Detalii tehnice

```bash
git clone https://github.com/Hermeneuticus-of-things/dted.git
cd dted
python -m venv .venv
.venv\Scripts\python -m pip install -r requirements.txt pytest
.venv\Scripts\python scripts\check_release_contract.py
.venv\Scripts\python -m pytest -q teste
.venv\Scripts\python pornire.py               # pornește aplicația
```

Testele rulează automat pe Windows și Linux la fiecare commit ·
[`docs/MODELE_ROMANA.md`](docs/MODELE_ROMANA.md) pentru măsurători · [`LINUX.md`](LINUX.md) pentru nucleul pe Linux.

<div align="center">

**[⬇ Toate versiunile](https://github.com/Hermeneuticus-of-things/dted/releases/latest)** · **[🐞 Raportează din program](https://github.com/Hermeneuticus-of-things/dted/issues)**

Cu 🎙 și 🤍 pentru limba română

<sub>D&amp;TED v0.6.20 · Whisper large-v3-turbo (eek, optimizat RO) · CTranslate2 · PySide6 · Inno Setup</sub>

</div>
