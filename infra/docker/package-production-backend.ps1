param([ValidateRange(1024,65535)][int]$SmokePort = 18080)
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$backend = Join-Path $repo 'backend'
$dist = Join-Path $repo 'dist\backend'
$jarName = 'bluemoon-backend-1.0.0-SNAPSHOT.jar'
$artifact = Join-Path $backend "target\$jarName"
$release = Join-Path $dist 'BlueMoon-Backend.jar'
New-Item -ItemType Directory -Path $dist -Force | Out-Null
$report = Join-Path $dist 'package-verification.log'
Set-Content -LiteralPath $report -Value "BlueMoon Backend Packaging Verification $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss zzz')" -Encoding UTF8
function Write-Check([string]$message) {
    Add-Content -LiteralPath $report -Value $message -Encoding UTF8
    Write-Host $message
}
$java = (Get-Command java.exe -ErrorAction Stop).Source

# Confirm that the dedicated smoke-test port is currently free.
$listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $SmokePort)
try { $listener.Start() } catch { throw "Smoke port $SmokePort is unavailable. Use -SmokePort 18081." } finally { $listener.Stop() }

Push-Location $backend
try {
    & mvn -B -ntp clean package
    if ($LASTEXITCODE -ne 0) { throw 'Maven package failed.' }
} finally { Pop-Location }
if (-not (Test-Path -LiteralPath $artifact -PathType Leaf)) { throw "Executable artifact not found: $artifact" }
Write-Check 'PASS: Maven clean package succeeded.'

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::OpenRead($artifact)
try {
    $manifest = $zip.GetEntry('META-INF/MANIFEST.MF')
    if (-not $manifest) { throw 'JAR manifest missing.' }
    $reader = [IO.StreamReader]::new($manifest.Open())
    try { $metadata = $reader.ReadToEnd() } finally { $reader.Dispose() }
    if ($metadata -notmatch '(?m)^Main-Class: org\.springframework\.boot\.loader\.launch\.JarLauncher\s*$' -or
        $metadata -notmatch '(?m)^Start-Class: com\.bluemoon\.BlueMoonApplication\s*$') {
        throw 'JAR does not contain the expected Spring Boot executable entry point.'
    }
    foreach ($entry in @('BOOT-INF/classes/application-production.yml',
            'BOOT-INF/classes/com/bluemoon/aas/security/ProductionSecurityGuard.class',
            'BOOT-INF/classes/db/migration/V10__fin_vehicle_policy_scope.sql')) {
        if (-not $zip.GetEntry($entry)) { throw "Required JAR entry missing: $entry" }
    }
    $deps = @($zip.Entries | Where-Object { $_.FullName -like 'BOOT-INF/lib/*.jar' })
    if ($deps.Count -eq 0) { throw 'Bundled dependencies missing.' }
    $sensitive = @($zip.Entries | Where-Object {
        $_.FullName -match '(?i)(^|/)(\.env\.production\.local|production-tls|[^/]+\.(p12|jks|key|pem))(/|$)'
    })
    if ($sensitive.Count -gt 0) { throw 'Potential deployment secrets or private keys found inside JAR.' }
    Write-Check "PASS: executable Spring Boot manifest and $($deps.Count) bundled dependencies."
    Write-Check 'PASS: production profile, security guard and V10 migration included.'
    Write-Check 'PASS: no deployment environment file or standalone TLS key material in JAR.'
} finally { $zip.Dispose() }

# Execute the actual JAR in an isolated local H2 smoke test, not the production database.
$stdout = Join-Path $dist 'smoke-test.stdout.log'
$stderr = Join-Path $dist 'smoke-test.stderr.log'
$arguments = @('-jar', "target\$jarName",
    '--spring.profiles.active=dev',
    '--server.address=127.0.0.1', "--server.port=$SmokePort", '--server.ssl.enabled=false',
    '--spring.datasource.url=jdbc:h2:mem:bluemoon_package_smoke;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;MODE=MySQL',
    '--spring.datasource.driver-class-name=org.h2.Driver', '--spring.datasource.username=sa',
    '--spring.datasource.password=', '--spring.flyway.enabled=false',
    '--spring.jpa.hibernate.ddl-auto=create-drop', '--app.demo-seed.enabled=false')
$process = $null
try {
    $process = Start-Process -FilePath $java -ArgumentList $arguments -WorkingDirectory $backend -PassThru -RedirectStandardOutput $stdout -RedirectStandardError $stderr
    $healthy = $false
    for ($i = 0; $i -lt 60; $i++) {
        $process.Refresh()
        if ($process.HasExited) { throw "Smoke-test JAR exited early. Inspect $stdout and $stderr." }
        try {
            $health = Invoke-RestMethod -Uri "http://127.0.0.1:$SmokePort/actuator/health" -TimeoutSec 3
            if ($health.status -eq 'UP') { $healthy = $true; break }
        } catch { }
        Start-Sleep -Seconds 2
    }
    if (-not $healthy) { throw "Smoke-test JAR did not become healthy. Inspect $stdout and $stderr." }
    Write-Check "PASS: java -jar started on isolated local port $SmokePort; health UP."
} finally {
    if ($process) {
        $process.Refresh()
        if (-not $process.HasExited) { Stop-Process -Id $process.Id -Force; $process.WaitForExit() }
    }
}
Copy-Item -LiteralPath $artifact -Destination $release -Force
$hash = (Get-FileHash -LiteralPath $release -Algorithm SHA256).Hash
if ($hash -ne (Get-FileHash -LiteralPath $artifact -Algorithm SHA256).Hash) { throw 'Artifact copy checksum mismatch.' }
Set-Content -LiteralPath "$release.sha256" -Value "$hash  BlueMoon-Backend.jar" -Encoding Ascii
Write-Check "PASS: release JAR saved: $release"
Write-Check "PASS: SHA256: $hash"
Write-Check "PASS: size: $((Get-Item -LiteralPath $release).Length) bytes"
Write-Check 'BACKEND PACKAGING PASSED.'
