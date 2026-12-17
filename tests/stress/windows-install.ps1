#Requires -Version 7.3
# Installation tests only on a clean GitHub-hosted runner.
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
if ($env:RUNNER_ENVIRONMENT -ne 'github-hosted') { throw 'Use a disposable hosted runner.' }
$msi = @(Get-ChildItem 'desktop/build/*/packages/*.msi')
if ($msi.Count -ne 1) { throw 'Expected one development MSI.' }
$launcher = Join-Path $env:LOCALAPPDATA 'Programs/Euthopiar/Euthopiar.exe'
if (Test-Path (Split-Path $launcher)) { throw 'Runner already has an Euthopiar installation.' }
$env:EUTHOPIAR_MPV_DIR = $env:EUTHOPIAR_MPV_TEST_DIR
function Invoke-EuthopiarMsi([string]$Action) {
    $log = Join-Path $env:RUNNER_TEMP "euthopiar-msi-$Action.log"
    $arguments = "/$Action `"$($msi[0].FullName)`" /qn /norestart /L*v `"$log`""
    $result = Start-Process 'msiexec.exe' -ArgumentList $arguments -Wait -PassThru
    if ($result.ExitCode -ne 0) {
        Select-String -Path $log -Pattern 'Return value 3' -Context 8,1
        throw "MSI $Action exit $($result.ExitCode)"
    }
}
Invoke-EuthopiarMsi 'i'
try {
    $process = Start-Process $launcher -ArgumentList '--check-runtime' -PassThru
    if (!$process.WaitForExit(45000)) { $process.Kill($true); throw 'Installed launcher hung' }
    if ($process.ExitCode -ne 0) { throw "Installed runtime probe failed with $($process.ExitCode)" }
} finally {
    Invoke-EuthopiarMsi 'x'
}
if (Test-Path $launcher) { throw 'Launcher remains after uninstall' }
Write-Output 'PASS per-user MSI installation, native library initialization and uninstallation'
