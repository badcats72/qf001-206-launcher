# Compile et installe le lanceur « 206 Launcher » sur l'autoradio, puis le configure.
# À lancer APRÈS connecter.ps1 et sauvegarde.ps1.
# Usage :
#   .\deployer.ps1                 compile + installe + autorisations + définit comme écran d'accueil
#   .\deployer.ps1 -Freeform       active en plus les fenêtres libres (Waze dans son cadre) puis redémarre
#   .\deployer.ps1 -SansCompiler   réinstalle l'APK déjà compilé
#   .\deployer.ps1 -Apk .\206-launcher-v1.0.apk -Freeform   installe l'APK téléchargé (Releases), sans compiler
param([switch]$Freeform, [switch]$SansCompiler, [switch]$PasAccueil, [string]$Apk)
. "$PSScriptRoot\commun.ps1"
$s = Get-AutoradioSerial
$pkg = "fr.auto.launcher206"
$proj = Join-Path $PSScriptRoot "..\launcher206"
$apk = if ($Apk) { (Resolve-Path $Apk).Path } else { Join-Path $proj "app\build\outputs\apk\debug\app-debug.apk" }

if (-not $SansCompiler -and -not $Apk) {
    Write-Host "Compilation..."
    $env:JAVA_HOME = "$env:LOCALAPPDATA\Android\jdk"
    Push-Location $proj
    & .\gradlew.bat --console=plain -q assembleDebug
    $code = $LASTEXITCODE
    Pop-Location
    if ($code -ne 0) { throw "La compilation a échoué." }
}
if (-not (Test-Path $apk)) { throw "APK introuvable : $apk" }

Write-Host "Installation sur $s ..."
Invoke-Adb -s $s install -r $apk

Write-Host "Autorisation : lecture de la musique en cours (Spotify)"
Invoke-Shell $s "cmd notification allow_listener $pkg/$pkg.MediaListener"

Write-Host "Autorisation : assistant « Fermer Waze » (accessibilité)"
$svc = "$pkg/$pkg.ForceStopService"
$cur = (Invoke-Shell $s "settings get secure enabled_accessibility_services" | Out-String).Trim()
if ($cur -eq "null" -or -not $cur) { $new = $svc }
elseif ($cur -split ":" -contains $svc) { $new = $cur }
else { $new = "$cur`:$svc" }
Invoke-Shell $s "settings put secure enabled_accessibility_services '$new'"
Invoke-Shell $s "settings put secure accessibility_enabled 1"

Write-Host "ADB en Wi-Fi gardé après un redémarrage (si le firmware le permet)"
Invoke-Shell $s "setprop persist.adb.tcp.port 5555" | Out-Null

Write-Host "Autorisations : réglages système, journal (boutons), GPS, réseau mobile"
foreach ($perm in "WRITE_SECURE_SETTINGS", "READ_LOGS", "ACCESS_FINE_LOCATION", "READ_PHONE_STATE") {
    Invoke-Shell $s "pm grant $pkg android.permission.$perm" | Out-Null
}

if (-not $PasAccueil) {
    Write-Host "Définition comme écran d'accueil"
    Invoke-Shell $s "cmd package set-home-activity $pkg/.MainActivity"
    # Système QF : lanceur et « appli de navigation » (bouton GPS -> Waze dans son cadre)
    Invoke-Shell $s "setprop persist.sys.qf.launcher $pkg"
    Invoke-Shell $s "setprop persist.sys.maps $pkg"
    Invoke-Shell $s "service call config_service 3 s16 launcher_default_app s16 $pkg" | Out-Null
    Invoke-Shell $s "service call config_service 3 s16 navi_default_app s16 $pkg" | Out-Null

    # Réveil (contact remis) : sans ça, l'accueil ne revient pas toujours.
    # 1. Avant chaque veille, l'autoradio arrête de force les applis qui ne sont pas dans ses listes
    #    blanches (/system/config/NotKillAppsBeforeSleep.ini, non modifiable, et /great/sleep/sleep_whitelist).
    #    Le lanceur arrêté = son service d'accessibilité coupé = plus de retour à l'accueil.
    Write-Host "Réveil : le lanceur n'est plus arrêté avant la veille (liste blanche)"
    Invoke-Shell $s "mkdir -p /great/sleep; grep -qx $pkg /great/sleep/sleep_whitelist 2>/dev/null || echo $pkg >> /great/sleep/sleep_whitelist; chown -R system:system /great/sleep; chmod 755 /great/sleep; chmod 644 /great/sleep/sleep_whitelist" | Out-Null
    # 2. « Lancer la navigation au démarrage » : au réveil, l'autoradio ouvre l'appli de navigation
    #    (= le lanceur, qui revient avec Waze dans son cadre).
    Write-Host "Réveil : ouverture de la navigation (= l'accueil) au contact"
    Invoke-Shell $s "setprop persist.sys.navi_boot true" | Out-Null
}

if ($Freeform) {
    Write-Host "Activation des fenêtres libres (Waze dans son cadre)"
    Invoke-Shell $s "settings put global enable_freeform_support 1"
    Invoke-Shell $s "settings put global force_resizable_activities 1"
    Write-Host "Redémarrage de l'autoradio (nécessaire pour les fenêtres libres)..."
    Invoke-Adb -s $s reboot
    Write-Host "Après le redémarrage, relance connecter.ps1 si besoin."
} else {
    Invoke-Shell $s "input keyevent KEYCODE_HOME"
}
Write-Host "Terminé."
