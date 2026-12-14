param(
    [string]$BackupDirectory = (Join-Path $env:LOCALAPPDATA 'BlueMoon\Backups')
)
$ErrorActionPreference = 'Stop'
$BackupDirectory = [IO.Path]::GetFullPath($BackupDirectory)
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..')).TrimEnd('\') + '\'
if ($BackupDirectory.TrimEnd('\').Equals($repo.TrimEnd('\'), [StringComparison]::OrdinalIgnoreCase) -or
    $BackupDirectory.StartsWith($repo, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Backup directory must be outside the project repository.'
}
if ($BackupDirectory.TrimEnd('\') -eq [IO.Path]::GetPathRoot($BackupDirectory).TrimEnd('\')) {
    throw 'Choose a dedicated backup directory, not a drive root.'
}
if (-not (Test-Path -LiteralPath $BackupDirectory)) {
    New-Item -ItemType Directory -Path $BackupDirectory -Force | Out-Null
}
# Restrict this dedicated backup directory to the current user, SYSTEM and local administrators.
$user = [System.Security.Principal.WindowsIdentity]::GetCurrent().User
$system = [System.Security.Principal.SecurityIdentifier]::new('S-1-5-18')
$admins = [System.Security.Principal.SecurityIdentifier]::new('S-1-5-32-544')
$acl = Get-Acl -LiteralPath $BackupDirectory

if (-not $acl.AreAccessRulesProtected) {
    $acl.SetAccessRuleProtection($true, $false)

    foreach ($rule in @($acl.Access)) {
        $acl.RemoveAccessRuleSpecific($rule)
    }

    foreach ($sid in @($user, $system, $admins)) {
        $rule = [System.Security.AccessControl.FileSystemAccessRule]::new(
            $sid, 'FullControl', 'ContainerInherit,ObjectInherit', 'None', 'Allow'
        )
        $acl.SetAccessRule($rule)
    }

    Set-Acl -LiteralPath $BackupDirectory -AclObject $acl
}

$actual = Get-Acl -LiteralPath $BackupDirectory
$allowed = @($user.Value, $system.Value, $admins.Value)

$unexpected = @($actual.Access | Where-Object {
    $_.IdentityReference.Translate(
        [System.Security.Principal.SecurityIdentifier]
    ).Value -notin $allowed
})

if (-not $actual.AreAccessRulesProtected -or $unexpected.Count -gt 0) {
    throw "Backup directory permissions are not secure."
}

Write-Host "PASS: Backup directory permissions verified."
$log = Join-Path $BackupDirectory 'backup.log'
function Write-BackupLog([string]$message) {
    $line = "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss zzz') $message"
    Add-Content -LiteralPath $log -Value $line -Encoding UTF8
    Write-Host $line
}

$unique = [Guid]::NewGuid().ToString('N')
$stamp = [DateTime]::UtcNow.ToString('yyyyMMdd-HHmmss')
$name = "bluemoon-$stamp-$($unique.Substring(0,8)).sql.gz"
$archive = Join-Path $BackupDirectory $name
$raw = Join-Path $BackupDirectory ".$unique.sql.tmp"
$partial = "$archive.partial"
$hashFile = "$archive.sha256"
$hashPartial = "$hashFile.partial"
$remote = "/tmp/bluemoon-$unique.sql"
$compose = @('compose','--env-file','.env.production.local','-f','compose.production.yml','-f','compose.production.tls.yml')
function Invoke-Docker([string[]]$arguments) {
    & docker @arguments
    if ($LASTEXITCODE -ne 0) { throw "Docker operation failed with exit code $LASTEXITCODE." }
}
Push-Location $PSScriptRoot
try {
    if (-not (Test-Path '.env.production.local')) { throw 'Production environment file missing.' }
    Write-BackupLog 'START: MySQL backup using TLS identity verification.'
    # The application schema currently has no routines. Refuse incomplete future backups if routines are added.
    $routineCount = "SELECT COUNT(*) FROM information_schema.ROUTINES WHERE ROUTINE_SCHEMA=DATABASE();" |
        & docker @compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql --protocol=TCP -h mysql --ssl-mode=VERIFY_IDENTITY --ssl-ca=/var/lib/mysql/bluemoon-ca.pem -u $MYSQL_USER -N -B $MYSQL_DATABASE'
    if ($LASTEXITCODE -ne 0 -or "$routineCount".Trim() -ne '0') {
        throw 'Routine check failed or routines exist. Review backup privileges and include routines before proceeding.'
    }
    # Dump to a private temporary file in the container. Never use PowerShell text redirection for SQL bytes.
    $dump = 'umask 077; MYSQL_PWD=$MYSQL_PASSWORD mysqldump --protocol=TCP -h mysql --ssl-mode=VERIFY_IDENTITY --ssl-ca=/var/lib/mysql/bluemoon-ca.pem -u $MYSQL_USER --single-transaction --quick --skip-lock-tables --no-tablespaces --set-gtid-purged=OFF --default-character-set=utf8mb4 --hex-blob --triggers --events --databases $MYSQL_DATABASE > ' + $remote
    Invoke-Docker ($compose + @('exec','-T','mysql','sh','-c',$dump))
    Invoke-Docker ($compose + @('cp', "mysql:${remote}", $raw))
    if (-not (Test-Path -LiteralPath $raw) -or (Get-Item -LiteralPath $raw).Length -lt 100) {
        throw 'Dump is missing or empty.'
    }
    if (-not ((Get-Content -LiteralPath $raw -Tail 10) -match '^-- Dump completed on ')) {
        throw 'Dump completion marker missing.'
    }
    $inputStream = [IO.File]::OpenRead($raw)
    try {
        $outputStream = [IO.File]::Create($partial)
        try {
            $gzip = [IO.Compression.GZipStream]::new($outputStream, [IO.Compression.CompressionMode]::Compress)
            try { $inputStream.CopyTo($gzip) } finally { $gzip.Dispose() }
        } finally { $outputStream.Dispose() }
    } finally { $inputStream.Dispose() }
    # Round-trip decompression and byte-level hash verification before publishing.
    $expected = (Get-FileHash -LiteralPath $raw -Algorithm SHA256).Hash
    $compressed = [IO.File]::OpenRead($partial)
    try {
        $reader = [IO.Compression.GZipStream]::new($compressed, [IO.Compression.CompressionMode]::Decompress)
        $sha = [Security.Cryptography.SHA256]::Create()
        try { $actual = ([BitConverter]::ToString($sha.ComputeHash($reader))).Replace('-', '') }
        finally { $sha.Dispose(); $reader.Dispose() }
    } finally { $compressed.Dispose() }
    if ($actual -ne $expected) { throw 'GZip round-trip integrity check failed.' }
    $hash = (Get-FileHash -LiteralPath $partial -Algorithm SHA256).Hash
    Set-Content -LiteralPath $hashPartial -Value "$hash  $name" -Encoding Ascii
    Move-Item -LiteralPath $partial -Destination $archive
    Move-Item -LiteralPath $hashPartial -Destination $hashFile
    Write-BackupLog "PASS: backup saved: $archive"
    Write-BackupLog "PASS: SHA256 verified: $hash"
    Write-BackupLog "PASS: compressed bytes: $((Get-Item -LiteralPath $archive).Length)"
} catch {
    Write-BackupLog "FAIL: $($_.Exception.Message)"
    throw
} finally {
    try { & docker @compose exec -T mysql rm -f $remote | Out-Null } catch { Write-Warning 'Container temporary file cleanup needs review.' }
    foreach ($file in @($raw, $partial, $hashPartial)) {
        if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file -Force }
    }
    Pop-Location
}
