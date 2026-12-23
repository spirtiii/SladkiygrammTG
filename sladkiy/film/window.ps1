# окно программы крупно и поверх всего, что есть на экране
Add-Type 'using System;using System.Runtime.InteropServices;public class W{[DllImport("user32.dll")]public static extern bool SetWindowPos(IntPtr h,IntPtr a,int x,int y,int w,int e,uint f);[DllImport("user32.dll")]public static extern bool ShowWindow(IntPtr h,int c);[DllImport("user32.dll")]public static extern bool SetForegroundWindow(IntPtr h);[DllImport("user32.dll")]public static extern bool IsIconic(IntPtr h);}'
Get-Process WindowsTerminal, conhost, provisioner -ErrorAction SilentlyContinue | Where-Object MainWindowHandle -ne 0 | ForEach-Object { [W]::ShowWindow($_.MainWindowHandle, 6) | Out-Null }
$h = (Get-Process SladkiyGram | Where-Object MainWindowHandle -ne 0 | Select-Object -First 1).MainWindowHandle
foreach ($i in 1..3) { [W]::ShowWindow($h, 9) | Out-Null; [W]::SetWindowPos($h, [IntPtr](-1), 210, 40, 1700, 980, 0x40) | Out-Null; [W]::SetForegroundWindow($h) | Out-Null; Start-Sleep -Milliseconds 700 }
"window $h iconic $([W]::IsIconic($h))"
