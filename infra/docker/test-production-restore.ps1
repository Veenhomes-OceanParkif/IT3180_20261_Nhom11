param(
    [string]$BackupDirectory = (Join-Path $env:LOCALAPPDATA 'BlueMoon\Backups'),
    [string]$BackupFile
)
$ErrorActionPreference = 'Stop'
if (-not $BackupFile) {
    $latest = Get-ChildItem -LiteralPath $BackupDirectory -Filter 'bluemoon-*.sql.gz' -File |
        Sort-Object LastWriteTimeUtc -Descending | Select-Object -First 1
    if (-not $latest) { throw 'No BlueMoon SQL.GZ backup found. Run Step 6 first.' }
    $BackupFile = $latest.FullName
}
$BackupFile = (Resolve-Path -LiteralPath $BackupFile).Path
if (-not $BackupFile.EndsWith('.sql.gz', [StringComparison]::OrdinalIgnoreCase)) { throw 'Expected an SQL.GZ backup.' }
$backupFolder = Split-Path -Parent $BackupFile
$checksumFile = "$BackupFile.sha256"
$log = Join-Path $backupFolder 'restore-test.log'
function Write-RestoreLog([string]$message) {
    $line = "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss zzz') $message"
    Add-Content -LiteralPath $log -Value $line -Encoding UTF8
    Write-Host $line
}
if (-not (Test-Path -LiteralPath $checksumFile -PathType Leaf)) { throw 'Backup checksum is missing.' }
$expected = ((Get-Content -LiteralPath $checksumFile -Raw).Trim() -split '\s+')[0]
if ($expected -notmatch '^[0-9A-Fa-f]{64}$') { throw 'Invalid checksum format.' }
if ((Get-FileHash -LiteralPath $BackupFile -Algorithm SHA256).Hash -ne $expected) { throw 'Archive checksum mismatch. Restore aborted.' }
Write-RestoreLog "PASS: backup checksum verified: $([IO.Path]::GetFileName($BackupFile))"

$unique = [Guid]::NewGuid().ToString('N')
$containerName = "bluemoon-restore-test-$unique"
$volumeName = "bluemoon-restore-test-data-$unique"
$raw = Join-Path $backupFolder ".$unique.restore.sql.tmp"
$containerId = $null
$volumeCreated = $false
$cleanupFailed = $false
$oldRootPassword = $env:MYSQL_ROOT_PASSWORD
$clock = [Diagnostics.Stopwatch]::StartNew()
function Invoke-Docker([string[]]$arguments) {
    & docker @arguments
    if ($LASTEXITCODE -ne 0) { throw "Docker operation failed with exit code $LASTEXITCODE." }
}
function Invoke-RestoreQuery([string]$sql) {
    if (-not $containerId) { throw 'Isolated restore container not set.' }
    $result = $sql | & docker exec -i $containerId sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql --protocol=socket -uroot -N -B --default-character-set=utf8mb4'
    if ($LASTEXITCODE -ne 0) { throw 'SQL query failed in the isolated restore container.' }
    return $result
}
try {
    # Decompress byte-for-byte into a temporary file in the protected backup directory.
    $source = [IO.File]::OpenRead($BackupFile)
    try {
        $gzip = [IO.Compression.GZipStream]::new($source, [IO.Compression.CompressionMode]::Decompress)
        try {
            $dest = [IO.File]::Create($raw)
            try { $gzip.CopyTo($dest) } finally { $dest.Dispose() }
        } finally { $gzip.Dispose() }
    } finally { $source.Dispose() }
    if (-not ((Get-Content -LiteralPath $raw -Tail 10) -match '^-- Dump completed on ')) { throw 'SQL dump completion marker missing.' }

    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    $env:MYSQL_ROOT_PASSWORD = ([BitConverter]::ToString($bytes)).Replace('-', '')
    Invoke-Docker @('volume','create','--label','bluemoon.purpose=restore-test',$volumeName) | Out-Null
    $volumeCreated = $true
    $containerId = (Invoke-Docker @('run','--detach','--name',$containerName,
        '--network','none','--label','bluemoon.purpose=restore-test',
        '--mount',"type=volume,source=$volumeName,target=/var/lib/mysql",
        '--env','MYSQL_ROOT_PASSWORD','--env','MYSQL_DATABASE=bluemoon_db',
        'mysql:8.0','--require-secure-transport=ON')).Trim()
    if ($containerId -notmatch '^[0-9a-f]{64}$') { throw 'Could not identify isolated restore container.' }
    Write-RestoreLog "PASS: isolated restore container created: $containerName"
    # Confirm final server, rather than the bootstrap MySQL server, is ready.
    $ready = $false
    for ($attempt = 1; $attempt -le 90; $attempt++) {
        try {
            $probe = 'SELECT @@GLOBAL.skip_networking;' |
                & docker exec -i $containerId sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql --protocol=socket -uroot -N -B' 2>$null
            if ($LASTEXITCODE -eq 0 -and "$probe".Trim() -eq '0') { $ready = $true; break }
        } catch { }
        Start-Sleep -Seconds 2
    }
    if (-not $ready) { throw 'Temporary MySQL was not ready within three minutes.' }
    $network = (Invoke-Docker @('inspect','--format','{{.HostConfig.NetworkMode}}',$containerId)).Trim()
    if ($network -ne 'none') { throw 'Restore container is not network-isolated.' }

    Invoke-Docker @('cp',$raw,"${containerId}:/tmp/bluemoon-restore.sql")
    Invoke-Docker @('exec','-i',$containerId,'sh','-c','MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql --protocol=socket -uroot --default-character-set=utf8mb4 < /tmp/bluemoon-restore.sql')
    Write-RestoreLog 'PASS: SQL dump restored successfully into the isolated database.'

    $tables = @(Invoke-RestoreQuery "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA='bluemoon_db' AND TABLE_TYPE='BASE TABLE' ORDER BY TABLE_NAME;")
    $required = @('flyway_schema_history','user_accounts','audit_logs','units','unit_parties','households','residents',
        'household_memberships','household_head_assignments','temporary_residences','temporary_absences','resident_histories',
        'departments','job_positions','employees','fee_types','fee_policies','collection_periods','household_charges',
        'payment_transactions','charge_items','prk_vehicles','prk_vehicle_details_histories','prk_status_histories',
        'prk_vehicle_registrations','prk_parking_cards')
    foreach ($table in $required) {
        if ($table -notin $tables) { throw "Required table missing: $table" }
    }
    Write-RestoreLog "PASS: all $($required.Count) required tables present ($($tables.Count) total)."

    $versions = @(Invoke-RestoreQuery "SELECT version FROM bluemoon_db.flyway_schema_history WHERE success=1 AND version IS NOT NULL ORDER BY installed_rank;")
    foreach ($version in 1..10) {
        if ([string]$version -notin $versions) { throw "Migration V$version missing." }
    }
    $failed = Invoke-RestoreQuery "SELECT COUNT(*) FROM bluemoon_db.flyway_schema_history WHERE success=0;"
    if ([int]$failed -ne 0) { throw 'Failed migrations found.' }
    Write-RestoreLog 'PASS: Flyway V1-V10 history recovered without failed migrations.'

    $admins = Invoke-RestoreQuery "SELECT COUNT(*) FROM bluemoon_db.user_accounts WHERE role='ADMIN';"
    if ([int]$admins -lt 1) { throw 'No administrator account recovered.' }
    $catalog = Invoke-RestoreQuery "SELECT COUNT(*) FROM bluemoon_db.fee_types WHERE code IN ('SVC','MGMT','PRK','DONATE');"
    if ([int]$catalog -ne 4) { throw 'Expected fee catalog incomplete.' }
    Write-RestoreLog "PASS: administrator accounts recovered: $admins; fee types recovered: $catalog."
    foreach ($table in @('user_accounts','audit_logs','units','households','residents','prk_vehicles','household_charges','payment_transactions')) {
        $count = Invoke-RestoreQuery "SELECT COUNT(*) FROM bluemoon_db.$table;"
        Write-RestoreLog "Rows: $table = $count"
    }
    foreach ($table in $required) {
        $results = @(Invoke-RestoreQuery "CHECK TABLE bluemoon_db.$table;")
        $expectedResult = "^bluemoon_db\.$table`tcheck`tstatus`tOK$"
        if (-not ($results -match $expectedResult)) {
            throw "Table integrity check failed: $table"
        }
        Write-RestoreLog "PASS: table integrity verified: $table"
    }
    Write-RestoreLog "PASS: all $($required.Count) table integrity checks completed."
    Write-RestoreLog ('RESTORE CHECKS PASSED in {0:N1} seconds.' -f $clock.Elapsed.TotalSeconds)
} catch {
    Write-RestoreLog "FAIL: $($_.Exception.Message)"
    throw
} finally {
    $env:MYSQL_ROOT_PASSWORD = $oldRootPassword
    if ($containerId -and $containerId -match '^[0-9a-f]{64}$') {
        & docker rm -f $containerId | Out-Null
        if ($LASTEXITCODE -ne 0) { $cleanupFailed = $true; Write-Warning "Restore test container cleanup failed: $containerName" }
    }
    if ($volumeCreated) {
        & docker volume rm $volumeName | Out-Null
        if ($LASTEXITCODE -ne 0) { $cleanupFailed = $true; Write-Warning "Restore test volume cleanup failed: $volumeName" }
    }
    if (Test-Path -LiteralPath $raw) { Remove-Item -LiteralPath $raw -Force }
    if (-not $cleanupFailed) { Write-RestoreLog 'PASS: temporary restore resources cleaned up; production untouched.' }
}
if ($cleanupFailed) { throw 'Restore passed but cleanup requires review.' }
Write-RestoreLog 'RESTORE TEST PASSED.'
