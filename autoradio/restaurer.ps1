# Restaure l'état d'une sauvegarde : réactive les applis désactivées depuis,
# remet la densité / taille d'écran et les vitesses d'animation d'origine.
# Usage : .\restaurer.ps1 -Dossier .\sauvegarde_20261202_153000
param([Parameter(Mandatory = $true)][string]$Dossier)
. "$PSScriptRoot\commun.ps1"
$s = Get-AutoradioSerial
if (-not (Test-Path "$Dossier\paquets_actives.txt")) { throw "Dossier de sauvegarde invalide : $Dossier" }

# 1. Réactiver les applis qui étaient actives lors de la sauvegarde
$avant = Get-Content "$Dossier\paquets_actives.txt" | ForEach-Object { $_ -replace "^package:", "" } | Where-Object { $_ }
$desactivesMaintenant = Invoke-Shell $s "pm list packages -d" | ForEach-Object { $_ -replace "^package:", "" }
foreach ($pkg in $desactivesMaintenant) {
    if ($avant -contains $pkg) {
        Write-Host "Réactivation : $pkg"
        Invoke-Shell $s "pm enable $pkg"
    }
}
# Applis désinstallées pour l'utilisateur 0 (pm uninstall --user 0) : on les réinstalle
$installes = Invoke-Shell $s "pm list packages" | ForEach-Object { $_ -replace "^package:", "" }
foreach ($pkg in $avant) {
    if ($installes -notcontains $pkg) {
        Write-Host "Réinstallation (utilisateur 0) : $pkg"
        Invoke-Shell $s "cmd package install-existing $pkg"
    }
}

# 2. Écran
$density = (Get-Content "$Dossier\wm_density.txt") -join " "
if ($density -match "Override density") { $d = [regex]::Match($density, "Override density: (\d+)").Groups[1].Value; Invoke-Shell $s "wm density $d" }
else { Invoke-Shell $s "wm density reset" }
$size = (Get-Content "$Dossier\wm_size.txt") -join " "
if ($size -match "Override size") { $z = [regex]::Match($size, "Override size: (\S+)").Groups[1].Value; Invoke-Shell $s "wm size $z" }
else { Invoke-Shell $s "wm size reset" }

# 3. Animations
$g = Get-Content "$Dossier\settings_global.txt"
foreach ($k in "window_animation_scale", "transition_animation_scale", "animator_duration_scale") {
    $line = $g | Where-Object { $_ -like "$k=*" }
    if ($line) { Invoke-Shell $s "settings put global $k $($line.Split('=')[1])" }
    else { Invoke-Shell $s "settings put global $k 1.0" }
}
# 4. Fenêtres libres et services d'accessibilité
foreach ($k in "enable_freeform_support", "force_resizable_activities") {
    $line = $g | Where-Object { $_ -like "$k=*" }
    if ($line) { Invoke-Shell $s "settings put global $k $($line.Split('=')[1])" }
    else { Invoke-Shell $s "settings delete global $k" }
}
$sec = Get-Content "$Dossier\settings_secure.txt"
$acc = $sec | Where-Object { $_ -like "enabled_accessibility_services=*" }
if ($acc) { Invoke-Shell $s "settings put secure enabled_accessibility_services '$($acc.Substring($acc.IndexOf('=') + 1))'" }
else { Invoke-Shell $s "settings delete secure enabled_accessibility_services" }

# 5. Écran d'accueil d'origine
$accueil = (Get-Content "$Dossier\lanceur.txt" | Where-Object { $_ -match "/" } | Select-Object -Last 1)
if ($accueil) {
    Write-Host "Écran d'accueil d'origine : $accueil"
    Invoke-Shell $s "cmd package set-home-activity $($accueil.Trim())"
}

# 6. Accès ADB Wi-Fi permanent : on le laisse tel quel pour garder la main.
#    Pour le couper : adb shell setprop persist.adb.tcp.port ""  (puis redémarrer)

# 7. Appli de navigation déclarée au système QF (relancée au réveil)
if (Test-Path "$Dossier\qf_maps.txt") {
    $maps = (Get-Content "$Dossier\qf_maps.txt" | Select-Object -First 1).Trim()
    if ($maps) { Invoke-Shell $s "setprop persist.sys.maps $maps" }
}

# 8. Lanceur choisi par le système QF (autoradios QF001)
if (Test-Path "$Dossier\qf_launcher.txt") {
    $qf = (Get-Content "$Dossier\qf_launcher.txt" | Select-Object -First 1).Trim()
    if ($qf) { Invoke-Shell $s "setprop persist.sys.qf.launcher $qf" }
}

# 8 bis. Réveil : liste blanche de veille et « navigation au démarrage »
Invoke-Shell $s "sed -i '/^fr.auto.launcher206$/d' /great/sleep/sleep_whitelist 2>/dev/null" | Out-Null
$nb = "false"
if (Test-Path "$Dossier\getprop.txt") {
    $l = Get-Content "$Dossier\getprop.txt" | Where-Object { $_ -match '^\[persist\.sys\.navi_boot\]: \[(\w+)\]' } | Select-Object -First 1
    if ($l -and $l -match '\[(\w+)\]$') { $nb = $Matches[1] }
}
Invoke-Shell $s "setprop persist.sys.navi_boot $nb" | Out-Null
Write-Host "Navigation au démarrage : $nb"

# 9. Configuration maison QF (relue au démarrage) : lanceur, navigation, volume par défaut
if (Test-Path "$Dossier\qf_config.txt") {
    foreach ($l in Get-Content "$Dossier\qf_config.txt") {
        if ($l -match "^([a-z_]+)=(.+)$") { Invoke-Shell $s "service call config_service 3 s16 $($Matches[1]) s16 $($Matches[2])" | Out-Null; Write-Host "Config QF : $($Matches[1]) = $($Matches[2])" }
    }
}

# 10. Applis désactivées pour l'optimisation : on les réactive
if (Test-Path "$Dossier\applis_desactivees.txt") {
    foreach ($p in Get-Content "$Dossier\applis_desactivees.txt") { if ($p.Trim()) { Invoke-Shell $s "pm enable $($p.Trim())" | Out-Null; Write-Host "Réactivée : $p" } }
}

# 11. Boutons physiques (BAND / MODE / APPEL) : fichiers d'origine de /great/key
$boutons = Get-ChildItem (Join-Path $PSScriptRoot "sauvegarde_boutons_*") -Directory -ErrorAction SilentlyContinue | Sort-Object Name | Select-Object -First 1
if ($boutons) {
    foreach ($f in "panel_study.xml", "panel_study.cfg") {
        if (Test-Path "$($boutons.FullName)\$f") {
            Invoke-Adb -s $s push "$($boutons.FullName)\$f" "/data/local/tmp/$f" | Out-Null
            Invoke-Shell $s "cp /data/local/tmp/$f /great/key/$f" | Out-Null
            Write-Host "Boutons d'origine remis : $f"
        }
    }
    Invoke-Shell $s "am broadcast -a com.qf.action.UPDATE_KEY_STUDY_ACTION" | Out-Null
}

Write-Host "Restauration terminée. Redémarre l'autoradio si besoin : adb reboot"
