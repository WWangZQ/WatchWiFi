$env:ANDROID_HOME = "D:\willy\android-sdk-tmp"
$sdkmanager = "$env:ANDROID_HOME\cmdline-tools\latest\bin\sdkmanager.bat"

$proc = New-Object System.Diagnostics.Process
$proc.StartInfo.FileName = $sdkmanager
$proc.StartInfo.Arguments = "--sdk_root=$env:ANDROID_HOME --list"
$proc.StartInfo.UseShellExecute = $false
$proc.StartInfo.RedirectStandardOutput = $true
$proc.StartInfo.RedirectStandardError = $true
$proc.Start() | Out-Null
$proc.WaitForExit()

$stdout = $proc.StandardOutput.ReadToEnd()
$lines = $stdout -split "`n"
# Show installed packages
Write-Host "=== Installed ==="
$installed = $lines | Select-String "Installed" -Context 0,50
Write-Host ($installed | Out-String)
# Show platforms section
$platLines = $lines | Select-String "platforms" | Select-Object -First 10
Write-Host "=== Platforms ==="
Write-Host ($platLines | Out-String)
