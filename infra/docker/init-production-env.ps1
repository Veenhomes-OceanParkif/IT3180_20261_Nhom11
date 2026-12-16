$ErrorActionPreference = 'Stop'
$envFile = Join-Path $PSScriptRoot '.env.production.local'
if (Test-Path -LiteralPath $envFile) {
    Write-Host 'Existing environment file retained. Do not regenerate keys for an existing database.'
    return
}
function New-Secret([int]$size = 32) {
    $bytes = New-Object byte[] $size
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return ([BitConverter]::ToString($bytes)).Replace('-', '').ToLowerInvariant()
}
$lines = @(
    'MYSQL_ROOT_PASSWORD=' + (New-Secret)
    'DB_PASSWORD=' + (New-Secret)
    'JWT_SECRET=' + (New-Secret 64)
    'BOOTSTRAP_ADMIN_PASSWORD=Aa1!' + (New-Secret 12)
    'NATIONAL_ID_AES_KEY=' + (New-Secret)
    'NATIONAL_ID_HMAC_KEY=' + (New-Secret)
    'SERVER_TLS_KEYSTORE_PASSWORD=' + (New-Secret)
    'DB_TLS_TRUSTSTORE_PASSWORD=' + (New-Secret)
)
# This file is local-only and ignored by Git. Never share its contents.
Set-Content -LiteralPath $envFile -Value $lines -Encoding Ascii
Write-Host 'Local deployment secrets generated. Keep this file private and back it up securely.'
