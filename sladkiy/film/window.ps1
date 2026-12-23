# окно программы крупно, остальное убрано с экрана
Add-Type 'using System;using System.Runtime.InteropServices;public class W{[DllImport("user32.dll")]public static extern bool MoveWindow(IntPtr h,int x,int y,int w,int e,bool r);[DllImport("user32.dll")]public static extern bool ShowWindow(IntPtr h,int c);[DllImport("user32.dll")]public static extern bool SetForegroundWindow(IntPtr h);[DllImport("user32.dll")]public static extern IntPtr FindWindow(string c,string n);[DllImport("user32.dll")]public static extern IntPtr FindWindowEx(IntPtr p,IntPtr a,string c,string n);}'
(New-Object -ComObject Shell.Application).MinimizeAll(); Start-Sleep 1
$h = (Get-Process SladkiyGram | Where-Object MainWindowHandle -ne 0 | Select-Object -First 1).MainWindowHandle; "окно $h"
[W]::ShowWindow($h, 9) | Out-Null; [W]::MoveWindow($h, 210, 50, 1690, 970, $true) | Out-Null; [W]::SetForegroundWindow($h) | Out-Null
