# Ставит программу на чистую Windows и проверяет: окно, страница внутри, уход в значок у часов, повторный запуск
$exe = "$env:LOCALAPPDATA\SladkiyGram\SladkiyGram.exe"
New-Item -ItemType Directory check -Force | Out-Null
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
function Shot($name) {
  $b = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds
  $bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
  [System.Drawing.Graphics]::FromImage($bmp).CopyFromScreen(0, 0, 0, 0, $bmp.Size)
  $bmp.Save("$pwd\check\$name.png")
}
function Win { Get-Process SladkiyGram -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowHandle -ne 0 } }
function Fail($why) {
  Shot 'fail'
  "--- процессы"; Get-CimInstance Win32_Process | Where-Object { $_.Name -match 'Sladkiy|msedgewebview2|WerFault' } | ForEach-Object { "$($_.ProcessId) $($_.Name) $($_.CommandLine)" }
  "--- порт"; Get-NetTCPConnection -LocalPort 9222 -ErrorAction SilentlyContinue | Format-Table -AutoSize | Out-String
  "--- вывод"; Get-Content check\err.txt, check\out.txt -ErrorAction SilentlyContinue
  "--- журнал"; Get-ChildItem "$env:LOCALAPPDATA\com.spirtiii.sladkiygram.desktop\logs" -ErrorAction SilentlyContinue | Get-Content -Tail 40
  "--- Windows"; Get-WinEvent -FilterHashtable @{ LogName = 'Application'; Level = 1, 2; StartTime = (Get-Date).AddMinutes(-10) } -ErrorAction SilentlyContinue | Select-Object -First 5 | ForEach-Object { $_.Message }
  throw $why
}

Start-Process SladkiyGram-Setup.exe -ArgumentList '/S' -Wait
if (-not (Test-Path $exe)) { Fail "Не установилось: $exe" }
if (Test-Path 'HKCU:\Software\Classes\tg') { Fail 'Забрали ссылки tg:// у обычного Telegram' }
# переменная среды до WebView2 не доходит, когда программа запущена с правами администратора, а политика доходит
$policy = 'HKLM:\Software\Policies\Microsoft\Edge\WebView2\AdditionalBrowserArguments'
New-Item $policy -Force | Out-Null; Set-ItemProperty $policy 'SladkiyGram.exe' '--remote-debugging-port=9222'
Start-Process $exe -RedirectStandardError check\err.txt -RedirectStandardOutput check\out.txt
Push-Location check
npm init -y | Out-Null; npm install --no-audit --no-fund playwright-core@1.56.1 | Out-Null
Copy-Item ..\web\desktop\check.mjs .
node check.mjs; $page = $LASTEXITCODE
Pop-Location
Shot 'desktop'
if ($page) { Fail 'Проверка страницы не прошла' }
"Заголовок: $((Win).MainWindowTitle)"

(Win).CloseMainWindow() | Out-Null; Start-Sleep 4
if (Win) { Fail 'Окно не спряталось' }
if (-not (Get-Process SladkiyGram -ErrorAction SilentlyContinue)) { Fail 'Программа закрылась целиком' }
Start-Process $exe; Start-Sleep 6
if (-not (Win)) { Fail 'Повторный запуск не показал окно' }
'Спряталось и вернулось'
