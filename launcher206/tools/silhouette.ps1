# Convertit un dessin de voiture (trait de couleur sur fond transparent) en silhouette pour le
# lanceur : trait BLANC sur fond transparent, recadré, 1100 px de large (marges de 6 px).
# Usage : .\tools\silhouette.ps1 -Source "..\Image\PEUGEOT 206 de profil LOGO.png" -Nom car_outline_206
param([Parameter(Mandatory)][string]$Source, [Parameter(Mandatory)][string]$Nom, [string]$Sortie)
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System; using System.Drawing; using System.Drawing.Imaging; using System.Runtime.InteropServices;
public static class Silhouette {
    // Garde l'opacité du trait, met la couleur en blanc, et renvoie le cadre du dessin.
    public static Rectangle Whiten(Bitmap b) {
        var r = new Rectangle(0, 0, b.Width, b.Height);
        var d = b.LockBits(r, ImageLockMode.ReadWrite, PixelFormat.Format32bppArgb);
        int n = d.Stride * b.Height; var px = new byte[n]; Marshal.Copy(d.Scan0, px, 0, n);
        int minX = b.Width, minY = b.Height, maxX = -1, maxY = -1;
        for (int y = 0; y < b.Height; y++) for (int x = 0; x < b.Width; x++) {
            int i = y * d.Stride + x * 4; byte a = px[i + 3];
            px[i] = 255; px[i + 1] = 255; px[i + 2] = 255;
            if (a > 40) { if (x < minX) minX = x; if (x > maxX) maxX = x; if (y < minY) minY = y; if (y > maxY) maxY = y; }
        }
        Marshal.Copy(px, 0, d.Scan0, n); b.UnlockBits(d);
        return Rectangle.FromLTRB(minX, minY, maxX + 1, maxY + 1);
    }
}
'@
$src = New-Object Drawing.Bitmap (Resolve-Path $Source).Path
$img = $src.Clone([Drawing.Rectangle]::new(0, 0, $src.Width, $src.Height), [Drawing.Imaging.PixelFormat]::Format32bppArgb)
$src.Dispose()
$box = [Silhouette]::Whiten($img)
$W = 1100; $margin = 6
$scale = ($W - 2 * $margin) / $box.Width
$H = [int][math]::Round($box.Height * $scale) + 2 * $margin
$out = New-Object Drawing.Bitmap $W, $H, ([Drawing.Imaging.PixelFormat]::Format32bppArgb)
$g = [Drawing.Graphics]::FromImage($out)
$g.InterpolationMode = 'HighQualityBicubic'; $g.SmoothingMode = 'HighQuality'; $g.PixelOffsetMode = 'HighQuality'; $g.CompositingQuality = 'HighQuality'
$g.Clear([Drawing.Color]::Transparent)
$g.DrawImage($img, [Drawing.Rectangle]::new($margin, $margin, $W - 2 * $margin, $H - 2 * $margin), $box, [Drawing.GraphicsUnit]::Pixel)
$g.Dispose(); $img.Dispose()
if (-not $Sortie) { $Sortie = Join-Path $PSScriptRoot "..\app\src\main\res\drawable-nodpi\$Nom.png" }
$out.Save($Sortie, [Drawing.Imaging.ImageFormat]::Png); $out.Dispose()
Write-Host "$Nom : ${W}x$H (échelle $([math]::Round($scale, 3)))"
