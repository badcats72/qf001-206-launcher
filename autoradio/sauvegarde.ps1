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

# Système QF (QF001) : lanceur et appli de navigation déclarés, relus par restaurer.ps1
$maps = (Invoke-Shell $s "getprop persist.sys.maps" | Out-String).Trim()
$qfl = (Invoke-Shell $s "getprop persist.sys.qf.launcher" | Out-String).Trim()
if ($maps) { $maps | Out-File -Encoding utf8 "$out\qf_maps.txt" }
if ($qfl) { $qfl | Out-File -Encoding utf8 "$out\qf_launcher.txt" }
$cfg = @()
if ($qfl) { $cfg += "launcher_default_app=$qfl" }
if ($maps) { $cfg += "navi_default_app=$maps" }
if ($cfg) { $cfg | Out-File -Encoding utf8 "$out\qf_config.txt" }
# Toutes les propriétés (dont la couleur des LED : persist.sys.color.light.*)
Invoke-Shell $s "getprop" | Out-File -Encoding utf8 "$out\getprop.txt"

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
