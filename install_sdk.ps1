$env:ANDROID_HOME = "D:\willy\android-sdk-tmp"
$sdkmanager = "$env:ANDROID_HOME\cmdline-tools\latest\bin\sdkmanager.bat"

$proc = New-Object System.Diagnostics.Process
$proc.StartInfo.FileName = $sdkmanager
$proc.StartInfo.Arguments = "--sdk_root=$env:ANDROID_HOME `"platforms;android-34`" `"build-tools;34.0.0`" `"platform-tools`""
$proc.StartInfo.UseShellExecute = $false
$proc.StartInfo.RedirectStandardInput = $true
$proc.StartInfo.RedirectStandardOutput = $true
$proc.StartInfo.RedirectStandardError = $true
$proc.Start() | Out-Null

$proc.StandardInput.Write("y`ny`ny`n")
$proc.StandardInput.Close()
$proc.WaitForExit()

$stdout = $proc.StandardOutput.ReadToEnd()
$stderr = $proc.StandardError.ReadToEnd()
Write-Host $stdout
if ($stderr) { Write-Host "STDERR: $stderr" }
Write-Host "Exit code: $($proc.ExitCode)"
