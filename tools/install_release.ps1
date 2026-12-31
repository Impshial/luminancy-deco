[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^[a-fA-F0-9]{64}$')][string]$TestedHash,
    [string]$InstanceDirectory = (Join-Path $env:USERPROFILE 'curseforge\minecraft\Instances\Luminancy'),
    [guid]$QueuedJob
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$instance = (Get-Item -LiteralPath $InstanceDirectory).FullName.TrimEnd('\')
$settings = Get-Content -Raw -LiteralPath (Join-Path $repo 'gradle.properties') | ConvertFrom-StringData
$name = "luminancy_deco-$($settings.mod_version).jar"
$installer = Join-Path $PSScriptRoot 'install_jar.py'
$pattern = [regex]::Escape($instance) + '(?=["\\]|$|\s+--)'

function Test-InstanceRunning {
    foreach ($process in Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'") {
        if (!$process.CommandLine) { throw "Cannot check Java process $($process.ProcessId)." }
        if ($process.CommandLine.Replace('/', '\') -match $pattern) { return $true }
    }
    return $false
}

# Use the same per-instance lock as Luminancy, only while changing the profile.
$sha = [Security.Cryptography.SHA256]::Create()
try {
    $key = [BitConverter]::ToString($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($instance.ToUpperInvariant())))
} finally { $sha.Dispose() }
$queue = Join-Path $repo "run\deco-install-$key"
$latest = Join-Path $queue 'latest.txt'
if ($QueuedJob) {
    $artifact = Join-Path $queue "$QueuedJob\$name"
    while (Test-InstanceRunning) {
        if ((Get-Content -LiteralPath $latest) -ne "$QueuedJob") { return }
        Start-Sleep -Seconds 3
    }
} else {
    $artifact = Join-Path $repo "build\libs\$name"
}

$mutex = [Threading.Mutex]::new($false, "Local\LuminancyInstall-$key")
$locked = $false
try {
    try { $locked = $mutex.WaitOne(30000) }
    catch [Threading.AbandonedMutexException] { $locked = $true }
    if (!$locked) { throw "Another installer is using $instance. Retry after it finishes." }
    if ($QueuedJob -and (Get-Content -LiteralPath $latest) -ne "$QueuedJob") { return }
    $options = @()
    if (Test-InstanceRunning) { $options += '--check-only' }
    & py.exe -3 $installer $instance $artifact $TestedHash @options
    if ($options.Count -and $LASTEXITCODE -eq 3) {
        # Preserve the tested bytes across clean builds. A subsequent release supersedes this job.
        $job = [guid]::NewGuid()
        $dir = (New-Item -ItemType Directory -Path (Join-Path $queue "$job") -Force).FullName
        $snapshot = Join-Path $dir $name
        Copy-Item -LiteralPath $artifact -Destination $snapshot
        if ((Get-FileHash -LiteralPath $snapshot).Hash -ne $TestedHash) { throw 'Queued JAR hash mismatch.' }
        Set-Content -LiteralPath $latest -Value "$job"
        $arguments = @('-NoProfile', '-File', ('"{0}"' -f $PSCommandPath), '-TestedHash', $TestedHash,
            '-InstanceDirectory', ('"{0}"' -f $instance), '-QueuedJob', "$job")
        $worker = @{
            FilePath = (Get-Process -Id $PID).Path
            WindowStyle = 'Hidden'
            ArgumentList = $arguments
            RedirectStandardOutput = "$dir\install.log"
            RedirectStandardError = "$dir\install.err"
        }
        Start-Process @worker
        Write-Output "Pending until Minecraft exits. SHA-256: $TestedHash. Logs: $dir"
        return
    }
    if ($LASTEXITCODE -ne 0) { throw 'Deco installation failed.' }
    if (Test-Path -LiteralPath $latest) { Set-Content -LiteralPath $latest -Value 'installed' }
} finally {
    if ($locked) { $mutex.ReleaseMutex() }
    $mutex.Dispose()
}
