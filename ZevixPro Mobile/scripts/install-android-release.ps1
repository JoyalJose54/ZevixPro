# Builds the signed release APK of ZevixPro and installs it on the connected phone.
# The key password is only kept in memory while this script runs.
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$keyDir = Join-Path $env:USERPROFILE 'ZevixKeys'
$keyFile = Join-Path $keyDir 'zevix-release.jks'
$alias = 'zevix'
$log = Join-Path $root 'app\build\release-build.log'
$apk = Join-Path $root 'app\build\outputs\apk\release\app-release.apk'

function Stop-WithMessage($text) {
    Write-Host ''
    Write-Host $text -ForegroundColor Red
    exit 1
}

function Read-Password($prompt) {
    $secure = Read-Host $prompt -AsSecureString
    return (New-Object System.Management.Automation.PSCredential('x', $secure)).GetNetworkCredential().Password
}

# Java: the same one Android Studio uses for this project
$jdk = $null
$config = Join-Path $root '.gradle\config.properties'
if (Test-Path $config) {
    $line = Get-Content $config | Where-Object { $_ -like 'java.home=*' } | Select-Object -First 1
    if ($line) { $jdk = $line.Substring(10).Replace('\:', ':').Replace('\\', '\') }
}
if (-not $jdk -or -not (Test-Path (Join-Path $jdk 'bin\keytool.exe'))) {
    Stop-WithMessage 'Java was not found. Open the project in Android Studio once, let it sync, then run this again.'
}
$keytool = Join-Path $jdk 'bin\keytool.exe'
$env:JAVA_HOME = $jdk

# Android SDK
$sdk = $null
$local = Join-Path $root 'local.properties'
if (Test-Path $local) {
    $line = Get-Content $local | Where-Object { $_ -like 'sdk.dir=*' } | Select-Object -First 1
    if ($line) { $sdk = $line.Substring(8).Replace('\:', ':').Replace('\\', '\') }
}
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adb = Join-Path $sdk 'platform-tools\adb.exe'
if (-not (Test-Path $adb)) { Stop-WithMessage 'adb was not found in the Android SDK folder.' }

try {
    # 1. Signing key
    if (Test-Path $keyFile) {
        Write-Host "Using your signing key: $keyFile"
        $env:ZEVIX_KEY_PASSWORD = Read-Password 'Key password'
        & $keytool -list -keystore $keyFile -alias $alias -storepass:env ZEVIX_KEY_PASSWORD > $null 2> $null
        if ($LASTEXITCODE -ne 0) { Stop-WithMessage 'That password does not open the key.' }
    } else {
        Write-Host 'No signing key yet, so one will be created now.'
        Write-Host 'Choose a password of at least 6 characters and keep it safe.'
        $first = Read-Password 'New key password'
        if ($first.Length -lt 6) { Stop-WithMessage 'The password must be at least 6 characters.' }
        $second = Read-Password 'Type it again'
        if ($first -cne $second) { Stop-WithMessage 'The two passwords are different. Run this again.' }
        $env:ZEVIX_KEY_PASSWORD = $first
        New-Item -ItemType Directory -Force -Path $keyDir | Out-Null
        & $keytool -genkeypair -keystore $keyFile -storetype PKCS12 -alias $alias -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=ZevixPro' -storepass:env ZEVIX_KEY_PASSWORD
        if ($LASTEXITCODE -ne 0 -or -not (Test-Path $keyFile)) { Stop-WithMessage 'The signing key could not be created.' }
        Write-Host "Key created: $keyFile" -ForegroundColor Green
    }
    $env:ZEVIX_KEY_FILE = $keyFile
    $env:ZEVIX_KEY_ALIAS = $alias

    # 2. Build
    Write-Host ''
    Write-Host 'Building the release version. The first time can take a few minutes...'
    New-Item -ItemType Directory -Force -Path (Split-Path $log) | Out-Null
    cmd /c ".\gradlew.bat :app:assembleRelease --no-daemon --console=plain > ""$log"" 2>&1"
    if ($LASTEXITCODE -ne 0) {
        Get-Content $log -Tail 25
        Stop-WithMessage "The build failed. Full log: $log"
    }
    if (-not (Test-Path $apk)) { Stop-WithMessage 'The build finished but no signed APK was found.' }
    Write-Host "Built: $apk" -ForegroundColor Green
} finally {
    Remove-Item Env:ZEVIX_KEY_PASSWORD -ErrorAction SilentlyContinue
}

# 3. Install
$devices = @(& $adb devices | Where-Object { $_ -match '\tdevice\s*$' })
if ($devices.Count -eq 0) {
    Write-Host ''
    Write-Host 'Connect the phone by USB, unlock it and allow USB debugging.'
    Read-Host 'Press Enter when it is connected' | Out-Null
    $devices = @(& $adb devices | Where-Object { $_ -match '\tdevice\s*$' })
}
if ($devices.Count -eq 0) { Stop-WithMessage 'The phone was not found. The APK is ready, so connect the phone and run this again.' }
$serial = ($devices[0] -split '\t')[0]
Write-Host "Installing on $serial ..."
& $adb -s $serial install -r $apk
if ($LASTEXITCODE -ne 0) {
    Stop-WithMessage 'Install failed. If it says UPDATE_INCOMPATIBLE, a version signed with another key is still on the phone.'
}
Write-Host ''
Write-Host 'The release version of ZevixPro is installed.' -ForegroundColor Green
Write-Host "Back up this file and its password: $keyFile"
exit 0
