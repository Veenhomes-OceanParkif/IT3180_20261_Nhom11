$ErrorActionPreference = 'Stop'
function Invoke-Checked([string]$exe, [string[]]$arguments) {
    & $exe @arguments
    if ($LASTEXITCODE -ne 0) { throw "Command failed: $exe (exit $LASTEXITCODE)" }
}
$opensslCommand = Get-Command openssl.exe -ErrorAction SilentlyContinue
if ($opensslCommand) { $openssl = $opensslCommand.Source }
else {
    $git = Get-Command git.exe -ErrorAction SilentlyContinue
    $candidates = @()
    if ($git) { $candidates += (Join-Path (Split-Path (Split-Path $git.Source)) 'usr\bin\openssl.exe') }
    $candidates += "$env:ProgramFiles\Git\usr\bin\openssl.exe"
    $openssl = $candidates | Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
}
if (-not $openssl) { throw 'OpenSSL not found. Install Git for Windows or use OpenSSL on PATH.' }
$keytoolCommand = Get-Command keytool.exe -ErrorAction SilentlyContinue
if ($keytoolCommand) { $keytool = $keytoolCommand.Source }
elseif ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\keytool.exe'))) { $keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe' }
else { throw 'JDK keytool not found. Set JAVA_HOME or add JDK bin to PATH.' }

Push-Location $PSScriptRoot
try {
    $envFile = '.env.production.local'
    if (-not (Test-Path $envFile)) { throw 'Run Step 3 first.' }
    $values = @{}
    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^([A-Z_]+)=(.*)$') { $values[$matches[1]] = $matches[2] }
    }
    foreach ($name in @('SERVER_TLS_KEYSTORE_PASSWORD','DB_TLS_TRUSTSTORE_PASSWORD')) {
        if ([string]::IsNullOrWhiteSpace($values[$name])) { throw "Missing $name" }
    }
    $env:BM_SERVER_STORE_PASS = $values['SERVER_TLS_KEYSTORE_PASSWORD']
    $env:BM_DB_STORE_PASS = $values['DB_TLS_TRUSTSTORE_PASSWORD']
    $required = @('ca.crt','mysql/server.crt','mysql/server.key','backend/backend.p12','backend/mysql-truststore.p12','desktop/desktop-truststore.p12')
    $root = 'production-tls'
    if (Test-Path $root) {
        foreach ($file in $required) {
            if (-not (Test-Path (Join-Path $root $file))) { throw 'Incomplete existing TLS files. Stop and inspect; do not overwrite existing certificates.' }
        }
        Write-Host 'Existing TLS material retained.'
    } else {
        $stage = 'production-tls'
        New-Item -ItemType Directory -Path $stage | Out-Null
        foreach ($dir in @('backend','mysql','desktop','work')) {
            New-Item -ItemType Directory -Path (Join-Path $stage $dir) | Out-Null
        }
        Push-Location $stage
        try {
            @'
[req]
prompt = no
distinguished_name = dn
x509_extensions = ca_ext
[dn]
CN = BlueMoon Local Demo CA
[ca_ext]
basicConstraints = critical, CA:TRUE, pathlen:0
keyUsage = critical, keyCertSign, cRLSign
subjectKeyIdentifier = hash
'@ | Set-Content work/ca.cnf -Encoding Ascii
            @'
[req]
prompt = no
distinguished_name = dn
[dn]
CN = mysql
[server_ext]
basicConstraints = critical, CA:FALSE
keyUsage = critical, digitalSignature, keyEncipherment
extendedKeyUsage = serverAuth
subjectAltName = DNS:mysql
'@ | Set-Content work/mysql.cnf -Encoding Ascii
            @'
[req]
prompt = no
distinguished_name = dn
[dn]
CN = localhost
[server_ext]
basicConstraints = critical, CA:FALSE
keyUsage = critical, digitalSignature, keyEncipherment
extendedKeyUsage = serverAuth
subjectAltName = DNS:localhost,IP:127.0.0.1
'@ | Set-Content work/backend.cnf -Encoding Ascii
            Invoke-Checked $openssl @('req','-new','-x509','-newkey','rsa:3072','-nodes','-sha256','-days','730','-keyout','work/ca.key','-out','ca.crt','-config','work/ca.cnf')
            Invoke-Checked $openssl @('req','-new','-newkey','rsa:2048','-nodes','-keyout','mysql/server.key','-out','work/mysql.csr','-config','work/mysql.cnf')
            Invoke-Checked $openssl @('x509','-req','-in','work/mysql.csr','-CA','ca.crt','-CAkey','work/ca.key','-CAcreateserial','-out','mysql/server.crt','-days','365','-sha256','-extfile','work/mysql.cnf','-extensions','server_ext')
            Invoke-Checked $openssl @('req','-new','-newkey','rsa:2048','-nodes','-keyout','work/backend.key','-out','work/backend.csr','-config','work/backend.cnf')
            Invoke-Checked $openssl @('x509','-req','-in','work/backend.csr','-CA','ca.crt','-CAkey','work/ca.key','-CAcreateserial','-out','work/backend.crt','-days','365','-sha256','-extfile','work/backend.cnf','-extensions','server_ext')
            Invoke-Checked $openssl @('verify','-CAfile','ca.crt','-verify_hostname','mysql','mysql/server.crt')
            Invoke-Checked $openssl @('verify','-CAfile','ca.crt','-verify_hostname','localhost','work/backend.crt')
            Invoke-Checked $openssl @('pkcs12','-export','-inkey','work/backend.key','-in','work/backend.crt','-certfile','ca.crt','-name','bluemoon-backend','-out','backend/backend.p12','-passout','env:BM_SERVER_STORE_PASS')
            Invoke-Checked $keytool @('-importcert','-noprompt','-alias','bluemoon-ca','-file','ca.crt','-keystore','backend/mysql-truststore.p12','-storetype','PKCS12','-storepass:env','BM_DB_STORE_PASS')
            Invoke-Checked $keytool @('-importcert','-noprompt','-alias','bluemoon-ca','-file','ca.crt','-keystore','desktop/desktop-truststore.p12','-storetype','PKCS12','-storepass','changeit')
            # Demo CA signing key is deliberately discarded; renew by issuing a new local CA and replacing all trust material.
        } finally {
            if (Test-Path work) { Remove-Item -LiteralPath work -Recurse -Force }
            if (Test-Path ca.srl) { Remove-Item -LiteralPath ca.srl -Force }
            Pop-Location
        }
    }
    $base = @('compose','--env-file','.env.production.local','-f','compose.production.yml')
    Invoke-Checked 'docker' ($base + @('cp','production-tls/ca.crt','mysql:/var/lib/mysql/bluemoon-ca.pem'))
    Invoke-Checked 'docker' ($base + @('cp','production-tls/mysql/server.crt','mysql:/var/lib/mysql/bluemoon-server-cert.pem'))
    Invoke-Checked 'docker' ($base + @('cp','production-tls/mysql/server.key','mysql:/var/lib/mysql/bluemoon-server-key.pem'))
    Invoke-Checked 'docker' ($base + @('exec','-T','-u','root','mysql','sh','-c','chown mysql:mysql /var/lib/mysql/bluemoon-*.pem && chmod 644 /var/lib/mysql/bluemoon-ca.pem /var/lib/mysql/bluemoon-server-cert.pem && chmod 600 /var/lib/mysql/bluemoon-server-key.pem'))
    Write-Host 'TLS files installed. MySQL data volume preserved. Start using the TLS Compose override next.'
} finally {
    Remove-Item Env:BM_SERVER_STORE_PASS -ErrorAction SilentlyContinue
    Remove-Item Env:BM_DB_STORE_PASS -ErrorAction SilentlyContinue
    Pop-Location
}
