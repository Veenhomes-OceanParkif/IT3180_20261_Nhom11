$ErrorActionPreference = 'Stop'
$trustStore = Join-Path $PSScriptRoot 'production-tls\desktop\desktop-truststore.p12'
if (-not (Test-Path -LiteralPath $trustStore)) { throw 'Run init-production-tls.ps1 first.' }
$oldApi = $env:BLUEMOON_API
$oldOpts = $env:JAVA_TOOL_OPTIONS
try {
    $env:BLUEMOON_API = 'https://localhost:8443'
    # This store contains only the public demo CA; changeit is not a private-key password.
    $env:JAVA_TOOL_OPTIONS = '-Djavax.net.ssl.trustStore="' + $trustStore + '" -Djavax.net.ssl.trustStoreType=PKCS12 -Djavax.net.ssl.trustStorePassword=changeit'
    $repo = Split-Path (Split-Path $PSScriptRoot)
    Push-Location (Join-Path $repo 'desktop-client')
    try {
        & mvn javafx:run
        if ($LASTEXITCODE -ne 0) { throw 'Desktop client exited with an error.' }
    } finally { Pop-Location }
} finally {
    $env:BLUEMOON_API = $oldApi
    $env:JAVA_TOOL_OPTIONS = $oldOpts
}
