# Creates the fixed signing key outside the repository and copies it as Base64 to the clipboard.
# Uses the openssl that ships with Git for Windows.
param([string]$Dir = "$env:USERPROFILE\btc-watch-key")
$ErrorActionPreference = 'Stop'
$openssl = "$env:ProgramFiles\Git\mingw64\bin\openssl.exe"
if (-not (Test-Path $openssl)) { $openssl = "$env:ProgramFiles\Git\usr\bin\openssl.exe" }
$p12 = Join-Path $Dir 'signing.p12'
if (-not (Test-Path $p12)) {
    New-Item -ItemType Directory -Force $Dir | Out-Null
    $key = Join-Path $Dir 'key.pem'
    $cert = Join-Path $Dir 'cert.pem'
    try {
        # openssl reports progress on stderr, so check exit codes only
        $ErrorActionPreference = 'Continue'
        & $openssl req -x509 -newkey rsa:3072 -nodes -days 10000 -subj '/CN=BTC Watch' -keyout $key -out $cert
        if ($LASTEXITCODE -ne 0) { throw 'Schluessel konnte nicht erzeugt werden.' }
        Write-Host 'Neues Passwort ausdenken (mindestens 6 Zeichen, nur Buchstaben und Ziffern):'
        & $openssl pkcs12 -export -name key -inkey $key -in $cert -out $p12
        if ($LASTEXITCODE -ne 0) {
            Remove-Item $p12 -ErrorAction SilentlyContinue
            throw 'Schluesseldatei konnte nicht erzeugt werden.'
        }
    } finally {
        Remove-Item $key, $cert -ErrorAction SilentlyContinue
    }
}
[Convert]::ToBase64String([IO.File]::ReadAllBytes($p12)) | Set-Clipboard
Write-Host "Schluesseldatei: $p12 (bitte sichern)"
Write-Host 'Der Wert fuer das Secret KEYSTORE_BASE64 liegt jetzt in der Zwischenablage.'
