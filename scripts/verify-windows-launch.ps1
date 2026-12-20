#Requires -Version 7.3
param([Parameter(Mandatory)][string]$Launcher)
$ErrorActionPreference = 'Stop'
$probeDir = Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString())
$null = New-Item -ItemType Directory $probeDir
# An intermittent native teardown crash once occurred after both engines reported ready.
# Every invocation has to initialize all three libraries and exit successfully.
foreach ($iteration in 1..4) {
    $stdout = Join-Path $probeDir "$iteration.out"
    $stderr = Join-Path $probeDir "$iteration.err"
    $probe = Start-Process -FilePath $Launcher -ArgumentList '--check-runtime' -PassThru -RedirectStandardOutput $stdout -RedirectStandardError $stderr
    try {
        if (!$probe.WaitForExit(45000)) { $probe.Kill($true); throw 'Packaged launcher hung during preflight' }
        $probe.WaitForExit()
        Get-Content $stdout,$stderr
        if ($probe.ExitCode -ne 0) { throw "Runtime probe $iteration exited with $($probe.ExitCode)" }
        foreach ($event in 'sqlite_ready','media_ready','smtc_ready') {
            if (!(Select-String -Path $stdout -SimpleMatch "event=$event" -Quiet)) {
                throw "Missing $event on launch $iteration"
            }
        }
    } finally {
        $probe.Dispose()
    }
}
[IO.Directory]::Delete($probeDir, $true)
