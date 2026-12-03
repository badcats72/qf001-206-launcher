# Audit en LECTURE SEULE de l'autoradio : ne modifie rien.
# Usage : .\audit.ps1
. "$PSScriptRoot\commun.ps1"
$s = Get-AutoradioSerial
$out = Join-Path $PSScriptRoot ("audit_" + (Get-Date -Format "yyyyMMdd_HHmmss"))
New-Item -ItemType Directory -Force $out | Out-Null

function Save-Shell([string]$name, [string]$cmd) {
    Write-Host "  - $name"
    Invoke-Shell $s $cmd | Out-File -Encoding utf8 (Join-Path $out "$name.txt")
}

Write-Host "Audit de $s -> $out"
Save-Shell "getprop"            "getprop"
Save-Shell "cpuinfo"            "cat /proc/cpuinfo"
Save-Shell "meminfo"            "cat /proc/meminfo"
Save-Shell "stockage"           "df -h"
Save-Shell "ecran"              "wm size; wm density; dumpsys display | grep -i -E 'mBaseDisplayInfo|fps|density' | head -20"
Save-Shell "paquets_tous"       "pm list packages -f -i"
Save-Shell "paquets_systeme"    "pm list packages -s"
Save-Shell "paquets_tiers"      "pm list packages -3"
Save-Shell "paquets_desactives" "pm list packages -d"
Save-Shell "lanceur_actuel"     "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME"
Save-Shell "settings_global"    "settings list global"
Save-Shell "settings_system"    "settings list system"
Save-Shell "settings_secure"    "settings list secure"
Save-Shell "memoire_par_appli"  "dumpsys meminfo"
Save-Shell "processus"          "top -b -n 1 | head -40"
Save-Shell "services_actifs"    "dumpsys activity services | grep -E 'ServiceRecord' | head -150"
Save-Shell "root"               "which su; id"

# Résumé à l'écran
$p = { param($k) (Invoke-Shell $s "getprop $k").Trim() }
Write-Host "`n===== RÉSUMÉ ====="
Write-Host ("Modèle        : " + (& $p ro.product.model) + " / " + (& $p ro.product.manufacturer))
Write-Host ("Plateforme    : " + (& $p ro.board.platform) + " / " + (& $p ro.hardware))
Write-Host ("Android       : " + (& $p ro.build.version.release) + " (SDK " + (& $p ro.build.version.sdk) + ")")
Write-Host ("Build         : " + (& $p ro.build.display.id))
Write-Host ("Écran         : " + ((Invoke-Shell $s "wm size; wm density") -join " | "))
Write-Host ("RAM           : " + ((Invoke-Shell $s "grep MemTotal /proc/meminfo")).Trim())
Write-Host ("Applis tierces: " + @(Invoke-Shell $s "pm list packages -3").Count + " | système : " + @(Invoke-Shell $s "pm list packages -s").Count)
Write-Host "Résultats complets dans : $out"
