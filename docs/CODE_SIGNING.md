# Politică de semnare digitală (Code Signing) — D&TED

Acest document stabilește politica de semnare digitală a executabilelor Windows ale proiectului **D&TED (Dictate & Transcription Express Digital)**, conform cerințelor programului open-source [SignPath Foundation](https://signpath.org/) (sau unei autorități de certificare echivalente / Microsoft Trusted Signing).

## Scop
- Eliminarea avertizării Windows SmartScreen (*„Unknown publisher”*) la descărcarea și instalarea `Setup.DTED-<versiune>.exe` și la pornirea `DTED.exe`.
- Garantarea integrității binarelor publicate pe [GitHub Releases](https://github.com/Hermeneuticus-of-things/dted/releases).

## Reguli de guvernanță (SignPath Foundation)
1. **Cod sursă public și verificabil**: toate binarele semnate provin exclusiv din commit-uri publice de pe branch-ul protejat `main` al repository-ului `Hermeneuticus-of-things/dted`.
2. **Separarea rolurilor**:
   - *Authors / Committers*: dezvoltatorii care trimit PR-uri către `main`;
   - *Reviewers / Approvers*: titularul repository-ului (`Hermeneuticus-of-things`), care aprobă fiecare PR și fiecare cerere de semnare.
3. **Confidențialitate și zero telemetrie**: aplicația nu colectează, nu transmite și nu vinde date ale utilizatorului. Singurele conexiuni de rețea sunt inițiate explicit de utilizator (verificarea actualizărilor de pe GitHub, descărcarea modelelor locale sau trimiterea unui raport de eroare anonimizat).
4. **Build-uri deterministe și verificare SHA-256**: toate kiturile publicate sunt verificate automat prin `scripts/validate_release_assets.py` și au sume SHA-256 publicate în `SHA256SUMS.txt`.

## Semnare locală / CI
Folosește scriptul [scripts/sign_release.ps1](../scripts/sign_release.ps1) după compilarea `DTED.exe` și `Setup.DTED-<versiune>.exe`:

```powershell
.\scripts\sign_release.ps1 `
  -Files "dist-v0.6.20\DTED\DTED.exe", "output-v0.6.20\Setup.DTED-0.6.20.exe" `
  -CertThumbprint "<THUMBPRINT>"
```

Scriptul aplică semnătura SHA-256 cu marcaj temporal RFC 3161 (`http://timestamp.digicert.com`) și verifică fiecare fișier cu `signtool verify /pa`.
