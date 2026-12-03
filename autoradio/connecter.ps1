# Connexion ADB Wi-Fi à l'autoradio
# Usage :
#   .\connecter.ps1 -Ip 192.168.43.120                 (port 5555 par défaut)
#   .\connecter.ps1 -Ip 192.168.43.120 -Port 37215     (port affiché par "Débogage sans fil")
#   .\connecter.ps1 -Ip 192.168.43.120 -PairPort 41234 -Code 123456 -Port 37215
#       (Android 11+ : appairage avec le code de "Associer l'appareil avec un code")
param(
    [Parameter(Mandatory = $true)][string]$Ip,
    [int]$Port = 5555,
    [int]$PairPort = 0,
    [string]$Code = ""
)
. "$PSScriptRoot\commun.ps1"

if ($PairPort -gt 0) {
    if (-not $Code) { throw "Indique -Code (le code à 6 chiffres affiché sur l'autoradio)." }
    Write-Host "Appairage avec ${Ip}:$PairPort ..."
    Invoke-Adb pair "${Ip}:$PairPort" $Code
}

Write-Host "Test réseau vers ${Ip}:$Port ..."
$ok = Test-NetConnection -ComputerName $Ip -Port $Port -InformationLevel Quiet -WarningAction SilentlyContinue
if (-not $ok) {
    Write-Warning "Port $Port fermé ou autoradio injoignable. Vérifie : même Wi-Fi, débogage activé, bon port."
}

Invoke-Adb connect "${Ip}:$Port"
Start-Sleep -Seconds 2
Invoke-Adb devices -l
Write-Host "`nSi l'état est 'unauthorized', accepte la demande 'Autoriser le débogage' sur l'écran de l'autoradio (coche 'Toujours autoriser')."
