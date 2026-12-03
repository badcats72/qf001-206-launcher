# Réassocie les boutons physiques MODE / BAND / APPEL de la façade (autoradios QF001)
# à des flèches sans effet sur l'autoradio, que le lanceur « 206 Launcher » détecte :
#   BAND  -> Spotify en plein écran (2e appui : accueil)
#   MODE  -> YouTube -> Twitch -> accueil
#   APPEL -> réinitialisation du GPS
# Sauvegarde d'abord les fichiers d'origine dans autoradio\sauvegarde_boutons_<date>\
# (restaurer.ps1 les remet en place).
# Usage : .\boutons.ps1                   (les trois boutons)
#         .\boutons.ps1 -GarderAppel      (APPEL garde sa fonction d'origine : décrocher / appeler)
#         .\boutons.ps1 -GarderMode -GarderBand
param([switch]$GarderAppel, [switch]$GarderMode, [switch]$GarderBand)
. "$PSScriptRoot\commun.ps1"
$s = Get-AutoradioSerial

$map = @{}
if (-not $GarderBand)  { $map["panel.key.radio"]       = 103 }   # BAND  -> flèche haut (19)
if (-not $GarderAppel) { $map["panel.key.call.accept"] = 108 }   # APPEL -> flèche bas (20)
if (-not $GarderMode)  { $map["panel.key.mode"]        = 105 }   # MODE  -> flèche gauche (21)
if ($map.Count -eq 0) { Write-Host "Aucun bouton à modifier."; return }

$dir = Join-Path $PSScriptRoot ("sauvegarde_boutons_" + (Get-Date -Format "yyyyMMdd_HHmmss"))
New-Item -ItemType Directory -Force $dir | Out-Null
foreach ($f in "panel_study.xml", "panel_study.cfg") { Invoke-Adb -s $s pull "/great/key/$f" "$dir\$f" | Out-Null }
if (-not (Test-Path "$dir\panel_study.xml")) { throw "Fichiers /great/key/panel_study.* introuvables : autoradio non compatible ?" }
Write-Host "Sauvegarde : $dir"

$xml = [IO.File]::ReadAllText("$dir\panel_study.xml")
$cfg = [IO.File]::ReadAllText("$dir\panel_study.cfg")
foreach ($name in $map.Keys) {
    $re = '(<string name="' + [regex]::Escape($name) + '">keycode=)(\d+)(, whereRoad=\d+, adNum=)(\d+)'
    $m = [regex]::Match($xml, $re)
    if (-not $m.Success) { Write-Warning "Bouton $name non appris sur cet autoradio : ignoré"; continue }
    $ad = $m.Groups[4].Value
    $xml = [regex]::Replace($xml, $re, '${1}' + $map[$name] + '${3}${4}')
    $cfg = [regex]::Replace($cfg, '(?m)^keycode=\d+(, whereRoad=\d+, adNum=' + $ad + ',)', 'keycode=' + $map[$name] + '$1')
    Write-Host "$name (adNum=$ad) : $($m.Groups[2].Value) -> $($map[$name])"
}

$enc = New-Object Text.UTF8Encoding $false
foreach ($pair in @(@("panel_study.xml", $xml), @("panel_study.cfg", $cfg))) {
    $tmp = Join-Path $env:TEMP $pair[0]
    [IO.File]::WriteAllText($tmp, $pair[1], $enc)
    Invoke-Adb -s $s push $tmp "/data/local/tmp/$($pair[0])" | Out-Null
    Invoke-Shell $s "cp /data/local/tmp/$($pair[0]) /great/key/$($pair[0])" | Out-Null
}
Invoke-Shell $s "am broadcast -a com.qf.action.UPDATE_KEY_STUDY_ACTION" | Out-Null
Write-Host "Boutons réassociés. Annuler : .\restaurer.ps1 (remet la plus ancienne sauvegarde de boutons)."
