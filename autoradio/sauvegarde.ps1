# Sauvegarde de l'état de l'autoradio AVANT toute modification.
# Ne modifie rien sur l'autoradio.
# Usage : .\sauvegarde.ps1            (réglages + liste des applis)
#         .\sauvegarde.ps1 -Apks      (en plus : copie des APK des applis installées)
param([switch]$Apks)
. "$PSScriptRoot\commun.ps1"
$s = Get-AutoradioSerial
$out = Join-Path $PSScriptRoot ("sauvegarde_" + (Get-Date -Format "yyyyMMdd_HHmmss"))
New-Item -ItemType Directory -Force $out | Out-Null
Write-Host "Sauvegarde de $s -> $out"

Invoke-Shell $s "pm list packages -e" | Out-File -Encoding utf8 "$out\paquets_actives.txt"
Invoke-Shell $s "pm list packages -d" | Out-File -Encoding utf8 "$out\paquets_desactives.txt"
foreach ($ns in "global", "system", "secure") {
    Invoke-Shell $s "settings list $ns" | Out-File -Encoding utf8 "$out\settings_$ns.txt"
}
Invoke-Shell $s "wm size" | Out-File -Encoding utf8 "$out\wm_size.txt"
Invoke-Shell $s "wm density" | Out-File -Encoding utf8 "$out\wm_density.txt"
Invoke-Shell $s "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME" |
    Out-File -Encoding utf8 "$out\lanceur.txt"

if ($Apks) {
    New-Item -ItemType Directory -Force "$out\apk" | Out-Null
    foreach ($line in (Invoke-Shell $s "pm list packages -3 -f")) {
        if ($line -match "^package:(.+\.apk)=(.+)$") {
            Write-Host "  APK : $($Matches[2])"
            Invoke-Adb -s $s pull $Matches[1] "$out\apk\$($Matches[2]).apk" | Out-Null
        }
    }
}
Write-Host "Sauvegarde terminée : $out"
