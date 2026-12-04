# Brings the FMAS window to the front (restores it only if it is minimized)
Add-Type -Name W -Namespace N -MemberDefinition '[DllImport("user32.dll")] public static extern bool ShowWindowAsync(IntPtr h, int c); [DllImport("user32.dll")] public static extern bool IsIconic(IntPtr h);'
$p = Get-Process | Where-Object { $_.MainWindowTitle -like 'FMAS - Fleet*' } | Select-Object -First 1
if ($p) {
    if ([N.W]::IsIconic($p.MainWindowHandle)) { [N.W]::ShowWindowAsync($p.MainWindowHandle, 9) | Out-Null }
    (New-Object -ComObject WScript.Shell).AppActivate($p.Id) | Out-Null
}
