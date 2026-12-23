# Ставит выпущенную программу для Windows, кладёт в неё придуманные чаты и снимает экран
$ErrorActionPreference = 'Continue'; New-Item out -ItemType Directory -Force | Out-Null
try { Set-DisplayResolution -Width 1920 -Height 1080 -Force } catch { "разрешение: $_" }
Invoke-WebRequest https://github.com/spirtiii/SladkiygrammTG/releases/download/windows/SladkiyGram-Setup.exe -OutFile setup.exe
Start-Process setup.exe -ArgumentList '/S' -Wait
$policy = 'HKLM:\Software\Policies\Microsoft\Edge\WebView2\AdditionalBrowserArguments'
New-Item $policy -Force | Out-Null; Set-ItemProperty $policy 'SladkiyGram.exe' '--remote-debugging-port=9222 --lang=ru-RU'
Set-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize' AppsUseLightTheme 0 -ErrorAction SilentlyContinue
Start-Process "$env:LOCALAPPDATA\SladkiyGram\SladkiyGram.exe"
npm install --no-audit --no-fund --no-save playwright-core@1.56.1 | Out-Null
if (-not (Get-Command ffmpeg -ErrorAction SilentlyContinue)) { choco install ffmpeg -y --no-progress | Select-Object -Last 2 }
node sladkiy/film/pc.js
