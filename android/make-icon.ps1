# Makes the launcher icons from one square picture:  powershell -File android/make-icon.ps1 <picture>
param([Parameter(Mandatory = $true)][string]$Source)
Add-Type -AssemblyName System.Drawing
$sizes = @{ 'mdpi' = 48; 'hdpi' = 72; 'xhdpi' = 96; 'xxhdpi' = 144; 'xxxhdpi' = 192 }
$img = [System.Drawing.Image]::FromFile((Resolve-Path $Source))
# Centered square crop, in case the picture isn't square.
$side = [Math]::Min($img.Width, $img.Height)
$crop = New-Object System.Drawing.Rectangle(([int](($img.Width - $side) / 2)), ([int](($img.Height - $side) / 2)), $side, $side)
foreach ($d in $sizes.Keys) {
    $px = $sizes[$d]
    $dir = Join-Path $PSScriptRoot "res/mipmap-$d"
    New-Item -ItemType Directory -Force $dir | Out-Null
    $bmp = New-Object System.Drawing.Bitmap($px, $px)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.InterpolationMode = 'HighQualityBicubic'
    $g.DrawImage($img, (New-Object System.Drawing.Rectangle(0, 0, $px, $px)), $crop, 'Pixel')
    $bmp.Save((Join-Path $dir 'ic_launcher.png'), [System.Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $bmp.Dispose()
}
$img.Dispose()
Write-Host 'icons written to android/res'
