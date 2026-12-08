param(
    [string]$Apk = "app\build\outputs\apk\debug\app-debug.apk",
    [string]$Screenshot = "device-screenshot.png"
)

$adb = Join-Path $env:ANDROID_HOME "platform-tools\adb.exe"
if (-not (Test-Path $adb)) { $adb = "adb" }

Write-Host "== Devices =="
& $adb devices -l
$connected = & $adb devices | Select-String "`tdevice$"
if (-not $connected) { throw "No connected Android device" }

Write-Host "== Install $Apk =="
& $adb install -r $Apk
if ($LASTEXITCODE -ne 0) { throw "Install failed" }

& $adb shell am force-stop by.myscooldiary.app
& $adb logcat -c
Write-Host "== Launch =="
& $adb shell am start -n by.myscooldiary.app/.MainActivity
Start-Sleep -Seconds 6

Write-Host "== Current window =="
& $adb shell dumpsys window | Select-String "mCurrentFocus|mFocusedApp" | Select-Object -First 5

Write-Host "== Errors in logcat =="
& $adb logcat -d -v brief | Select-String "FATAL|AndroidRuntime|E\/by\.myscooldiary|crash" | Select-Object -Last 40

Write-Host "== Screenshot: $Screenshot =="
& $adb exec-out screencap -p > $Screenshot
Write-Host "Done."
