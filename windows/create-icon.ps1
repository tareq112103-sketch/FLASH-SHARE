$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$bmp = New-Object System.Drawing.Bitmap 256, 256
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.Clear([System.Drawing.Color]::Transparent)
$bg = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(18,59,154))
$path = New-Object System.Drawing.Drawing2D.GraphicsPath
$path.AddArc(8,8,48,48,180,90); $path.AddArc(200,8,48,48,270,90)
$path.AddArc(200,200,48,48,0,90); $path.AddArc(8,200,48,48,90,90); $path.CloseFigure()
$g.FillPath($bg,$path)
$bolt = [System.Drawing.Point[]]@(
  (New-Object System.Drawing.Point(145,18)),
  (New-Object System.Drawing.Point(65,137)),
  (New-Object System.Drawing.Point(119,137)),
  (New-Object System.Drawing.Point(103,237)),
  (New-Object System.Drawing.Point(197,105)),
  (New-Object System.Drawing.Point(143,105))
)
$gold = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255,210,31))
$g.FillPolygon($gold,$bolt)
$ms = New-Object System.IO.MemoryStream
$bmp.Save($ms,[System.Drawing.Imaging.ImageFormat]::Png)
$png = $ms.ToArray()
$ico = New-Object System.IO.MemoryStream
$w = New-Object System.IO.BinaryWriter($ico)
$w.Write([UInt16]0); $w.Write([UInt16]1); $w.Write([UInt16]1)
$w.Write([byte]0); $w.Write([byte]0); $w.Write([byte]0); $w.Write([byte]0)
$w.Write([UInt16]1); $w.Write([UInt16]32); $w.Write([UInt32]$png.Length); $w.Write([UInt32]22)
$w.Write($png); $w.Flush()
[System.IO.File]::WriteAllBytes('windows/FLASH-SHARE.Windows/flashshare.ico',$ico.ToArray())
$w.Dispose(); $ico.Dispose(); $ms.Dispose(); $g.Dispose(); $bmp.Dispose()
