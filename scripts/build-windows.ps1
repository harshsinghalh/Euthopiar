#Requires -Version 7.3
param([Parameter(Mandatory)][string]$RuntimeDirectory, [string]$SigningThumbprint, [switch]$Development)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location (Join-Path $PSScriptRoot '..')
$runtime = (Resolve-Path -LiteralPath $RuntimeDirectory).Path
if (!(Test-Path "$runtime/libmpv-2.dll")) { throw 'Supply the audited libmpv runtime directory' }
$env:Path = "$runtime;$env:Path"
$env:EUTHOPIAR_MPV_DIR = $runtime
& "$PSScriptRoot/run-stress-matrix.ps1"
$stage = Join-Path (Resolve-Path 'desktop/build') ([guid]::NewGuid().ToString())
$dest = Join-Path $stage 'packages'
$null = New-Item -ItemType Directory $dest -Force
Copy-Item 'desktop/build/compose/binaries/main/app/Euthopiar' "$stage/Euthopiar" -Recurse
$app = "$stage/Euthopiar"
if ($Development) {
    python scripts/audit-image.py $app --external-mpv "$runtime/libmpv-2.dll"
    Copy-Item 'packaging/windows/DEVELOPMENT.txt' $app
    Copy-Item 'packaging/windows/DEVELOPMENT.txt' $dest
} else {
    if (!(Test-Path "$runtime/LICENSES" -PathType Container)) { throw 'Missing runtime notices' }
    Copy-Item "$runtime/LICENSES" $app -Recurse
    Copy-Item "$runtime/*.dll" $app
    python scripts/audit-image.py $app
    Remove-Item Env:EUTHOPIAR_MPV_DIR
}
$jdk = if ($env:EUTHOPIAR_JBR) { $env:EUTHOPIAR_JBR } else { $env:JAVA_HOME }
# Exercise the staged classpath and report JVM errors before invoking the windowed launcher.
& "$jdk/bin/java.exe" --enable-native-access=ALL-UNNAMED -cp "$app/app/*" com.euthopiar.desktop.MainKt --check-runtime
$probe = Start-Process -FilePath "$app/Euthopiar.exe" -ArgumentList '--check-runtime' -PassThru -RedirectStandardOutput "$stage/stdout.log" -RedirectStandardError "$stage/stderr.log"
if (!$probe.WaitForExit(45000)) { $probe.Kill($true); throw 'Packaged launcher hung during preflight' }
Get-Content "$stage/stdout.log", "$stage/stderr.log"
if ($probe.ExitCode -ne 0) { throw "Packaged runtime probe exited with $($probe.ExitCode)" }
function Set-EuthopiarSignature([string]$FilePath) {
    if ($SigningThumbprint) {
        signtool sign /sha1 $SigningThumbprint /fd SHA256 /tr http://timestamp.digicert.com /td SHA256 $FilePath
        signtool verify /pa $FilePath
    }
}
Set-EuthopiarSignature "$app/Euthopiar.exe"
$description = 'Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user.'
$cpu = [Runtime.InteropServices.RuntimeInformation]::OSArchitecture.ToString().ToLowerInvariant()
$variant = if ($Development) { "development-$cpu" } else { $cpu }
foreach ($type in 'msi','exe') {
    & "$jdk/bin/jpackage.exe" --verbose --type $type --app-image $app --name Euthopiar --app-version 1.9.2 --win-per-user-install --install-dir 'Euthopiar Desktop' --win-menu --win-shortcut --win-upgrade-uuid 124b18d4-a44a-4357-bc3b-fdb96a26fc2d --description $description --dest $dest
    $package = Get-Item "$dest/Euthopiar-1.9.2.$type"
    Set-EuthopiarSignature $package.FullName
    Rename-Item -LiteralPath $package.FullName -NewName "Euthopiar-1.9.2-$variant.$type"
}
$null = New-Item -ItemType Directory "$app/EuthopiarData"
Set-Content -Path "$app/EuthopiarData/README.txt" -Value "Portable settings, database, cache and offline downloads are stored here. Windows credentials use the current account's DPAPI keys."
[IO.Compression.ZipFile]::CreateFromDirectory($app, "$dest/Euthopiar-1.9.2-$variant-portable.zip", [IO.Compression.CompressionLevel]::Optimal, $true)
python scripts/audit-image.py --checksums $dest
Write-Output $dest
