$ErrorActionPreference = 'Stop'
$file = Join-Path $PSScriptRoot '.env.production.local'
if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { throw 'Missing production environment file.' }
# Restrict the existing credentials file only; never rewrite credentials or the Docker-mounted TLS files.
$user = [System.Security.Principal.WindowsIdentity]::GetCurrent().User
$system = [System.Security.Principal.SecurityIdentifier]::new('S-1-5-18')
$admins = [System.Security.Principal.SecurityIdentifier]::new('S-1-5-32-544')
$acl = Get-Acl -LiteralPath $file
$acl.SetAccessRuleProtection($true, $false)
foreach ($rule in @($acl.Access)) { $acl.RemoveAccessRuleSpecific($rule) }
foreach ($sid in @($user, $system, $admins)) {
    $rule = [System.Security.AccessControl.FileSystemAccessRule]::new($sid, 'FullControl', 'Allow')
    $acl.SetAccessRule($rule)
}
Set-Acl -LiteralPath $file -AclObject $acl
$actual = Get-Acl -LiteralPath $file
if (-not $actual.AreAccessRulesProtected) { throw 'ACL inheritance is still enabled.' }
if (@($actual.Access | Where-Object {
    $_.IdentityReference.Translate([System.Security.Principal.SecurityIdentifier]).Value -notin @($user.Value, $system.Value, $admins.Value)
}).Count -ne 0) { throw 'Unexpected ACL entries remain.' }
Write-Host 'PASS: environment file restricted to current user, SYSTEM and Administrators.'
Push-Location $PSScriptRoot
try {
    & git check-ignore -q -- .env.production.local
    if ($LASTEXITCODE -ne 0) { throw 'Environment file is not ignored by Git.' }
    & git check-ignore -q -- production-tls/backend/backend.p12
    if ($LASTEXITCODE -ne 0) { throw 'TLS keystore is not ignored by Git.' }
    $tracked = & git ls-files -- .env.production.local production-tls backups
    if ($LASTEXITCODE -ne 0) { throw 'Could not inspect Git index.' }
    if ($tracked) { throw 'Sensitive deployment files are tracked by Git. Stop and review the index.' }
    Write-Host 'PASS: credentials and TLS files are ignored and not tracked.'
} finally { Pop-Location }
