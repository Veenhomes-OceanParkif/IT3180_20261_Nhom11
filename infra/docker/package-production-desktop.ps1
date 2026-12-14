$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$desktop = Join-Path $repo 'desktop-client'
$dist = Join-Path $repo 'dist\desktop'
$trustStore = Join-Path $PSScriptRoot 'production-tls\desktop\desktop-truststore.p12'
if (-not (Test-Path -LiteralPath $trustStore -PathType Leaf)) { throw 'Public desktop truststore missing. Complete Step 4 first.' }

$jpackageCommand = Get-Command jpackage.exe -ErrorAction SilentlyContinue
if ($jpackageCommand) { $jpackage = $jpackageCommand.Source }
elseif ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\jpackage.exe'))) { $jpackage = Join-Path $env:JAVA_HOME 'bin\jpackage.exe' }
else { throw 'JDK 21 jpackage not found. Set JAVA_HOME or add JDK bin to PATH.' }
$keytool = Join-Path (Split-Path $jpackage -Parent) 'keytool.exe'
& $jpackage --version
if ($LASTEXITCODE -ne 0) { throw 'jpackage version check failed.' }

# Discover WiX v3 candle/light in PATH or standard installation directories.
if (-not (Get-Command candle.exe -ErrorAction SilentlyContinue) -or -not (Get-Command light.exe -ErrorAction SilentlyContinue)) {
    $roots = @(${env:ProgramFiles(x86)}, $env:ProgramFiles) | Where-Object { $_ -and (Test-Path -LiteralPath $_) }
    foreach ($root in $roots) {
        $candidate = Get-ChildItem -LiteralPath $root -Directory -Filter 'WiX Toolset v3*' -ErrorAction SilentlyContinue |
            ForEach-Object { Join-Path $_.FullName 'bin' } |
            Where-Object { (Test-Path (Join-Path $_ 'candle.exe')) -and (Test-Path (Join-Path $_ 'light.exe')) } |
            Select-Object -First 1
        if ($candidate) { $env:Path = "$candidate;$env:Path"; break }
    }
}
if (-not (Get-Command candle.exe -ErrorAction SilentlyContinue) -or -not (Get-Command light.exe -ErrorAction SilentlyContinue)) {
    throw 'WiX v3.14.1 build tools (candle.exe and light.exe) are required. Install WiX v3 and retry.'
}
New-Item -ItemType Directory -Path $dist -Force | Out-Null
$report = Join-Path $dist 'package-verification.log'
Set-Content -LiteralPath $report -Value "BlueMoon Desktop Packaging Verification $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss zzz')" -Encoding UTF8
function Write-Check([string]$message) {
    Add-Content -LiteralPath $report -Value $message -Encoding UTF8
    Write-Host $message
}
& $keytool -list -keystore $trustStore -storetype PKCS12 -storepass changeit
if ($LASTEXITCODE -ne 0) { throw 'Public truststore verification failed.' }
Write-Check 'PASS: public desktop TLS truststore readable.'

Push-Location $desktop
try {
    & mvn -B -ntp clean package dependency:copy-dependencies "-DincludeScope=runtime" "-DoutputDirectory=target/package-input"
    if ($LASTEXITCODE -ne 0) { throw 'Desktop Maven build failed.' }
    $jarName = 'bluemoon-desktop-1.0.0-SNAPSHOT.jar'
    $jar = Join-Path $desktop "target\$jarName"
    $inputDir = Join-Path $desktop 'target\package-input'
    if (-not (Test-Path -LiteralPath $jar)) { throw 'Desktop JAR missing.' }
    if (-not (Get-ChildItem -LiteralPath $inputDir -Filter 'javafx-graphics-*-win.jar' -File)) { throw 'JavaFX Windows native runtime dependency missing.' }
    Copy-Item -LiteralPath $jar -Destination $inputDir
    Copy-Item -LiteralPath $trustStore -Destination (Join-Path $inputDir 'desktop-truststore.p12')
    Write-Check 'PASS: desktop compiled and Windows JavaFX dependencies collected.'

    $imageDest = Join-Path $desktop 'target\package-image'
    $installerDest = Join-Path $desktop 'target\package-installer'
    New-Item -ItemType Directory -Path $imageDest,$installerDest -Force | Out-Null
    $appImage = Join-Path $imageDest 'BlueMoon'
    $imageArgs = @('--type','app-image','--name','BlueMoon','--app-version','1.0.0','--vendor','BlueMoon-Nhom11',
        '--input',$inputDir,'--main-jar',$jarName,'--main-class','com.bluemoon.desktop.DesktopLauncher',
        '--dest',$imageDest,'--add-modules','java.se,jdk.crypto.ec,jdk.unsupported,jdk.zipfs')
    & $jpackage @imageArgs
    if ($LASTEXITCODE -ne 0) { throw 'jpackage app-image build failed.' }
    if (-not (Test-Path (Join-Path $appImage 'BlueMoon.exe')) -or
        -not (Test-Path (Join-Path $appImage 'runtime\bin\server\jvm.dll')) -or
        -not (Test-Path (Join-Path $appImage 'app\desktop-truststore.p12'))) {
        throw 'App image missing launcher, Java runtime or public truststore.'
    }
    Write-Check "PASS: app-image built with bundled runtime: $appImage"

    $installerArgs = @('--type','exe','--name','BlueMoon','--app-version','1.0.0','--vendor','BlueMoon-Nhom11',
        '--app-image',$appImage,'--dest',$installerDest,'--win-per-user-install',
        '--win-menu','--win-menu-group','BlueMoon','--win-shortcut','--win-dir-chooser',
        '--win-upgrade-uuid','b93acd0b-1c65-4c51-9f46-8da5d3924e54')
    & $jpackage @installerArgs
    if ($LASTEXITCODE -ne 0) { throw 'jpackage EXE installer build failed.' }
    $installers = @(Get-ChildItem -LiteralPath $installerDest -Filter '*.exe' -File)
    if ($installers.Count -ne 1) { throw 'Expected exactly one EXE installer.' }
    $release = Join-Path $dist 'BlueMoon-Desktop-Setup.exe'
    Copy-Item -LiteralPath $installers[0].FullName -Destination $release -Force
    $hash = (Get-FileHash -LiteralPath $release -Algorithm SHA256).Hash
    if ($hash -ne (Get-FileHash -LiteralPath $installers[0].FullName -Algorithm SHA256).Hash) { throw 'Installer copy checksum mismatch.' }
    Set-Content -LiteralPath "$release.sha256" -Value "$hash  BlueMoon-Desktop-Setup.exe" -Encoding Ascii
    Write-Check "PASS: Windows EXE installer saved: $release"
    Write-Check "PASS: SHA256: $hash"
    Write-Check "PASS: size: $((Get-Item -LiteralPath $release).Length) bytes"
    Write-Check 'DESKTOP INSTALLER BUILD PASSED. Install and test login to complete verification.'
} finally { Pop-Location }
