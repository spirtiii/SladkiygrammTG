# Снимки сайта в Edge и Chrome с чистым профилем: не помечен ли он как опасный
New-Item -ItemType Directory check -Force | Out-Null
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
$pf = $env:ProgramFiles; $x86 = ${env:ProgramFiles(x86)}
foreach ($b in @(@('edge', "$x86\Microsoft\Edge\Application\msedge.exe"), @('chrome', "$pf\Google\Chrome\Application\chrome.exe"))) {
  $p = Start-Process $b[1] -PassThru -ArgumentList "--user-data-dir=$env:TEMP\sg-$($b[0])", '--no-first-run', '--no-default-browser-check', '--start-maximized', 'about:blank'
  Start-Sleep 25
  Start-Process $b[1] -ArgumentList "--user-data-dir=$env:TEMP\sg-$($b[0])", 'https://spirtiii.github.io/SladkiygrammTG/'
  Start-Sleep 30
  $r = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds
  $bmp = New-Object System.Drawing.Bitmap $r.Width, $r.Height
  [System.Drawing.Graphics]::FromImage($bmp).CopyFromScreen(0, 0, 0, 0, $bmp.Size)
  $bmp.Save("$pwd\check\$($b[0]).png")
  Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue
}
