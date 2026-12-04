# Désactive les applis préinstallées inutiles des autoradios QF001 (réversible).
# « Désactiver » = pm disable-user : l'appli reste sur l'autoradio mais ne tourne plus.
# Une appli absente de cet autoradio est simplement ignorée.
# À lancer APRÈS sauvegarde.ps1. Annuler : .\restaurer.ps1 -Dossier .\sauvegarde_...
# Usage : .\menage.ps1            (montre ce qui serait désactivé, sans rien faire)
#         .\menage.ps1 -Appliquer (désactive)
#         .\menage.ps1 -GarderPneus -GarderCamera -Appliquer   (garde l'appli de pression des pneus / la caméra)
param([switch]$Appliquer, [switch]$GarderPneus, [switch]$GarderCamera)
. "$PSScriptRoot\commun.ps1"
$s = Get-AutoradioSerial

# Paquet -> raison. Liste testée sur un Hizpo QF001 (UIS7862s, Android 10).
$liste = [ordered]@{
    "com.txznet.txz"                       = "Assistant vocal TXZ (tourne en permanence, fait chauffer et tourner le ventilateur)"
    "com.txznet.aipal"                     = "Assistant vocal TXZ"
    "com.txznet.trace"                     = "Assistant vocal TXZ (traces)"
    "com.txznet.smartadapter"              = "Assistant vocal TXZ (adaptateur)"
    "com.txznet.debugtool"                 = "Assistant vocal TXZ (outil de débogage)"
    "com.google.android.googlequicksearchbox" = "Appli Google / assistant (lourde, inutile en voiture)"
    "com.google.android.projection.gearhead"  = "Android Auto (inutile : l'autoradio EST l'écran)"
    "com.zjinnova.zlink"                   = "ZLink (CarPlay / Android Auto sans fil pour téléphone) : à garder si tu t'en sers"
    "com.here.app.maps"                    = "HERE Maps (doublon de Waze / Google Maps)"
    "com.fvsm.camera"                      = "Appli caméra (gardez-la avec -GarderCamera si vous avez une caméra)"
    "com.syt.tmps"                         = "Pression des pneus (gardez-la avec -GarderPneus si vous avez des capteurs)"
    "com.google.android.ims"               = "Services d'appel IMS de Google (inutiles sans forfait VoLTE)"
    "com.sprd.powersavemodelauncher"       = "Accueil « économie d'énergie » d'Unisoc"
    "com.qf.weather2"                      = "Météo d'origine (se lance à chaque démarrage)"
    "com.nextdoordeveloper.miperf.miperf"  = "Magic iPerf, test réseau (tourne en fond, ~160 Mo)"
}

# Équipements en option : on garde leurs applis si on les utilise
if ($GarderPneus) { $liste.Remove("com.syt.tmps") }
if ($GarderCamera) { $liste.Remove("com.fvsm.camera") }

$present = (Invoke-Shell $s "pm list packages" | ForEach-Object { $_ -replace "^package:", "" })
$desactives = (Invoke-Shell $s "pm list packages -d" | ForEach-Object { $_ -replace "^package:", "" })
$journal = @()
foreach ($p in $liste.Keys) {
    if ($present -notcontains $p) { Write-Host "absent      $p"; continue }
    if ($desactives -contains $p) { Write-Host "déjà fait   $p"; continue }
    if ($Appliquer) {
        $r = (Invoke-Shell $s "pm disable-user --user 0 $p" | Out-String).Trim()
        Write-Host "désactivé   $p  ($($liste[$p]))  $r"
        Invoke-Shell $s "am force-stop $p" | Out-Null
        $journal += $p
    } else {
        Write-Host "à faire     $p  ($($liste[$p]))"
    }
}
if (-not $Appliquer) { Write-Host "`nRien n'a été modifié. Pour appliquer : .\menage.ps1 -Appliquer" ; return }

# Noter les applis désactivées dans la dernière sauvegarde (restaurer.ps1 les réactive)
$sauv = Get-ChildItem (Join-Path $PSScriptRoot "sauvegarde_2*") -Directory -ErrorAction SilentlyContinue | Sort-Object Name | Select-Object -Last 1
if ($sauv -and $journal) { Add-Content -Path "$($sauv.FullName)\applis_desactivees.txt" -Value $journal -Encoding utf8; Write-Host "Noté dans $($sauv.Name)\applis_desactivees.txt" }
elseif (-not $sauv) { Write-Warning "Aucune sauvegarde trouvée : lance sauvegarde.ps1 avant (restaurer.ps1 en a besoin)." }
