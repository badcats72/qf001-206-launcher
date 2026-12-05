# Génère app/src/main/res/values/accent_themes.xml : un thème par teinte (36 teintes, 10° d'écart)
# + « Blanc ». L'orange 206 d'origine est le thème de base (AppTheme), défini dans themes.xml.
# Les mêmes formules sont dans Palette.kt (couleurs utilisées dans le code) : les garder identiques.
# Usage : .\tools\generer_couleurs.ps1   (depuis launcher206)

# Saturation / luminosité de chaque couleur, tirées de l'orange 206 d'origine (#FF4A1E = teinte 12°)
$roles = [ordered]@{
    c_accent      = @(0.88, 1.00, 'FF')
    c_accent_dim  = @(0.89, 0.42, 'FF')
    c_accent_soft = @(0.88, 1.00, '66')
    c_accent_dark = @(0.85, 0.66, 'FF')
    c_ghost       = @(0.88, 1.00, '10')
    c_stroke      = @(0.76, 0.18, 'FF')
    c_lcd         = @(0.85, 0.075, 'FF')
    c_text        = @(0.10, 0.95, 'FF')
    c_text_dim    = @(0.30, 0.54, 'FF')
    c_panel       = @(0.36, 0.043, 'FF')
    c_panel_light = @(0.31, 0.09, 'FF')
}

function Convert-Hsv([double]$h, [double]$s, [double]$v) {
    $c = $v * $s; $x = $c * (1 - [math]::Abs((($h / 60) % 2) - 1)); $m = $v - $c
    $r, $g, $b = switch ([math]::Floor($h / 60) % 6) {
        0 { $c, $x, 0 } 1 { $x, $c, 0 } 2 { 0, $c, $x } 3 { 0, $x, $c } 4 { $x, 0, $c } default { $c, 0, $x }
    }
    '{0:X2}{1:X2}{2:X2}' -f [int][math]::Round(($r + $m) * 255), [int][math]::Round(($g + $m) * 255), [int][math]::Round(($b + $m) * 255)
}

function Write-Style([string]$name, [double]$hue, [double]$satFactor) {
    "    <style name=`"$name`" parent=`"AppTheme`">"
    foreach ($k in $roles.Keys) {
        $s, $v, $a = $roles[$k]
        if ($k -eq 'c_accent' -and $satFactor -eq 0) { $v = 0.92 }   # blanc : un peu moins éclatant
        "        <item name=`"$k`">#$a$(Convert-Hsv $hue ([math]::Min(1.0, $s * $satFactor)) $v)</item>"
    }
    "    </style>"
}

$out = @('<?xml version="1.0" encoding="utf-8"?>',
         '<!-- FICHIER GÉNÉRÉ par tools/generer_couleurs.ps1 : ne pas modifier à la main -->',
         '<resources>')
for ($i = 0; $i -lt 36; $i++) { $out += Write-Style ("Accent.H{0:D2}" -f $i) ($i * 10) 1 }
$out += Write-Style "Accent.White" 0 0
# Rouge pur (préréglage « Rouge ») : le rouge 0° habituel contient un peu de vert,
# qui le fait paraître orange sur l'écran de l'autoradio. Saturation poussée à 100 %.
$out += Write-Style "Accent.Red" 0 (1 / 0.88)
# Violet pur (préréglage « Violet ») : même raison, le violet habituel paraît mauve.
$out += Write-Style "Accent.Violet" 280 (1 / 0.88)

# Mode jour : accent plus foncé pour bien ressortir sur le fond blanc (posé par-dessus DayOverlay).
# Teintes claires (jaune, vert, cyan) foncées davantage ; blanc → gris très foncé.
function Get-DayV([double]$hue, [double]$satFactor) {
    if ($satFactor -eq 0) { return 0.22 }
    if ($hue -ge 35 -and $hue -le 200) { return 0.62 }
    return 0.80
}
function Write-DayStyle([string]$name, [double]$hue, [double]$satFactor) {
    $v = Get-DayV $hue $satFactor
    $s = [math]::Min(1.0, 0.88 * $satFactor)
    "    <style name=`"$name`" parent=`"`">"
    "        <item name=`"c_accent`">#FF$(Convert-Hsv $hue $s $v)</item>"
    "        <item name=`"c_accent_soft`">#66$(Convert-Hsv $hue $s $v)</item>"
    "        <item name=`"c_ghost`">#10$(Convert-Hsv $hue $s $v)</item>"
    "        <item name=`"c_accent_dark`">#FF$(Convert-Hsv $hue $s ($v * 0.75))</item>"
    "        <item name=`"c_lcd`">#FF$(Convert-Hsv $hue ($s * 0.085) $(if ($satFactor -eq 0) { 0.965 } else { 1.0 }))</item>"
    "    </style>"
}
$out += Write-DayStyle "DayAccent.Orange" 11.73 1
for ($i = 0; $i -lt 36; $i++) { $out += Write-DayStyle ("DayAccent.H{0:D2}" -f $i) ($i * 10) 1 }
$out += Write-DayStyle "DayAccent.White" 0 0
$out += Write-DayStyle "DayAccent.Red" 0 (1 / 0.88)
$out += Write-DayStyle "DayAccent.Violet" 280 (1 / 0.88)
$out += '</resources>'
$file = Join-Path $PSScriptRoot "..\app\src\main\res\values\accent_themes.xml"
[IO.File]::WriteAllText($file, ($out -join "`n") + "`n", (New-Object Text.UTF8Encoding $false))
Write-Host "Écrit : $file"
