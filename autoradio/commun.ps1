# Fonctions partagées par les scripts autoradio
$ErrorActionPreference = "Stop"
$script:ADB = "$env:LOCALAPPDATA\Android\platform-tools\adb.exe"
if (-not (Test-Path $script:ADB)) { throw "ADB introuvable : $script:ADB" }

function Invoke-Adb {
    # Pas de bloc param : tous les arguments (y compris -s) sont transmis tels quels à adb
    & $script:ADB @args
}

function Get-AutoradioSerial {
    $lines = & $script:ADB devices | Select-Object -Skip 1 | Where-Object { $_ -match "\tdevice$" }
    if (-not $lines) { throw "Aucun autoradio connecté. Lance d'abord connecter.ps1" }
    if (@($lines).Count -gt 1) { Write-Warning "Plusieurs appareils connectés, utilisation du premier." }
    return (@($lines)[0] -split "\t")[0]
}

function Invoke-Shell {
    param([string]$Serial, [string]$Cmd)
    & $script:ADB -s $Serial shell $Cmd
}
