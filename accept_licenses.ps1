$env:ANDROID_HOME = "D:\willy\android-sdk-tmp"
$sdkmanager = "$env:ANDROID_HOME\cmdline-tools\latest\bin\sdkmanager.bat"

# Generate a stream of 'y' answers
$yesStream = ("y`n" * 30)

# Create a process to pipe the answers
$proc = New-Object System.Diagnostics.Process
$proc.StartInfo.FileName = $sdkmanager
$proc.StartInfo.Arguments = "--sdk_root=$env:ANDROID_HOME --licenses"
$proc.StartInfo.UseShellExecute = $false
$proc.StartInfo.RedirectStandardInput = $true
$proc.StartInfo.RedirectStandardOutput = $true
$proc.StartInfo.RedirectStandardError = $true
$proc.Start() | Out-Null

$proc.StandardInput.Write($yesStream)
$proc.StandardInput.Close()
$proc.WaitForExit()

Write-Host $proc.StandardOutput.ReadToEnd()
Write-Host $proc.StandardError.ReadToEnd()
Write-Host "Exit code: $($proc.ExitCode)"
