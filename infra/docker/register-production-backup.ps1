param(
    [ValidatePattern('^(?:[01]\d|2[0-3]):[0-5]\d$')]
    [string]$At = '02:00',
    [string]$BackupDirectory = (Join-Path $env:LOCALAPPDATA 'BlueMoon\Backups')
)
$ErrorActionPreference = 'Stop'
$BackupDirectory = [IO.Path]::GetFullPath($BackupDirectory)
$script = Join-Path $PSScriptRoot 'backup-production-mysql.ps1'
if (-not (Test-Path -LiteralPath $script)) { throw 'Backup script missing.' }
$taskName = 'BlueMoon-Production-MySQL-Daily-Backup'
if (Get-ScheduledTask -TaskName $taskName -ErrorAction SilentlyContinue) {
    throw "Task already exists: $taskName. Review it or remove it explicitly before registering again."
}
$identity = [System.Security.Principal.WindowsIdentity]::GetCurrent().Name
$powershell = Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'
$arguments = '-NoProfile -NonInteractive -ExecutionPolicy Bypass -File "' + $script + '" -BackupDirectory "' + $BackupDirectory + '"'
$action = New-ScheduledTaskAction -Execute $powershell -Argument $arguments -WorkingDirectory $PSScriptRoot
$time = [DateTime]::Today.Add([TimeSpan]::ParseExact($At,'hh\:mm',$null))
$trigger = New-ScheduledTaskTrigger -Daily -At $time
$principal = New-ScheduledTaskPrincipal -UserId $identity -LogonType Interactive -RunLevel Limited
$settings = New-ScheduledTaskSettingsSet -StartWhenAvailable -MultipleInstances IgnoreNew -ExecutionTimeLimit (New-TimeSpan -Minutes 60) -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 10) -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries
Register-ScheduledTask -TaskName $taskName -Action $action -Trigger $trigger -Principal $principal -Settings $settings -Description 'BlueMoon daily compressed MySQL backup. Requires Docker Desktop and a running MySQL container.' | Out-Null
Write-Host "PASS: registered $taskName daily at $At (Windows local time)."
Write-Host "Backup directory: $BackupDirectory"
Get-ScheduledTaskInfo -TaskName $taskName | Select-Object LastRunTime,LastTaskResult,NextRunTime
