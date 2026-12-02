<#
.SYNOPSIS
    Semnează digital executabilele Windows ale D&TED (DTED.exe, Setup.DTED-*.exe)
    cu timestamp RFC 3161 și verifică semnătura prin signtool.

.EXAMPLE
    .\scripts\sign_release.ps1 -Files "dist-v0.6.20\DTED\DTED.exe","output-v0.6.20\Setup.DTED-0.6.20.exe" -CertThumbprint "ABCD..."

.EXAMPLE
    .\scripts\sign_release.ps1 -Files "output-v0.6.20\Setup.DTED-0.6.20.exe" -PfxPath "cert.pfx" -PfxPassword $env:DTED_PFX_PASSWORD
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string[]]$Files,

    [string]$CertThumbprint = $env:DTED_CERT_THUMBPRINT,
    [string]$PfxPath = $env:DTED_PFX_PATH,
    [string]$PfxPassword = $env:DTED_PFX_PASSWORD,
    [string]$TimestampUrl = "http://timestamp.digicert.com"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

function Resolve-SignTool {
    $cmd = Get-Command "signtool.exe" -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $kits = Get-ChildItem "C:\Program Files (x86)\Windows Kits\10\bin\*\x64\signtool.exe" -ErrorAction SilentlyContinue |
        Sort-Object FullName -Descending | Select-Object -First 1
    if ($kits) { return $kits.FullName }
    throw "signtool.exe nu a fost găsit. Instalează Windows SDK Signing Tools."
}

if (-not $CertThumbprint -and -not $PfxPath) {
    throw "Specifică -CertThumbprint (sau env DTED_CERT_THUMBPRINT) ori -PfxPath (sau env DTED_PFX_PATH)."
}

$signtool = Resolve-SignTool

foreach ($file in $Files) {
    if (-not (Test-Path -LiteralPath $file)) {
        throw "Fișierul de semnat nu există: $file"
    }
    $argsList = @("sign", "/fd", "SHA256", "/tr", $TimestampUrl, "/td", "SHA256")
    if ($CertThumbprint) {
        $argsList += @("/sha1", $CertThumbprint)
    } else {
        $argsList += @("/f", $PfxPath)
        if ($PfxPassword) {
            $argsList += @("/p", $PfxPassword)
        }
    }
    $argsList += $file

    Write-Host "Semnez: $file"
    & $signtool @argsList
    if ($LASTEXITCODE -ne 0) {
        throw "Semnarea a eșuat pentru $file (cod $LASTEXITCODE)."
    }

    & $signtool verify /pa /v $file | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw "Verificarea semnăturii a eșuat pentru $file."
    }
    Write-Host "OK semnat și verificat: $file"
}
