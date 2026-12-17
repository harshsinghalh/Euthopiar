#Requires -Version 7.3
param([Parameter(Mandatory)][string]$RuntimeDirectory, [string]$SigningThumbprint)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location (Join-Path $PSScriptRoot '..')
$runtime = Resolve-Path $RuntimeDirectory
if (!(Test-Path "$runtime/libmpv-2.dll")) { throw 'Supply the audited libmpv runtime directory' }
$env:Path = "$runtime;$env:Path"
& "$PSScriptRoot/run-stress-matrix.ps1"
$stage = Join-Path (Resolve-Path 'desktop/build') ([guid]::NewGuid().ToString())
$dest = Join-Path $stage 'packages'
$null = New-Item -ItemType Directory $dest -Force
Copy-Item 'desktop/build/compose/binaries/main/app/Euthopiar' "$stage/Euthopiar" -Recurse
$app = "$stage/Euthopiar"
Copy-Item "$runtime/*.dll" $app
python scripts/audit-image.py $app
function Set-EuthopiarSignature([string]$FilePath) {
    if ($SigningThumbprint) {
        signtool sign /sha1 $SigningThumbprint /fd SHA256 /tr http://timestamp.digicert.com /td SHA256 $FilePath
        signtool verify /pa $FilePath
    }
}
Set-EuthopiarSignature "$app/Euthopiar.exe"
$jdk = if ($env:EUTHOPIAR_JBR) { $env:EUTHOPIAR_JBR } else { $env:JAVA_HOME }
$description = 'Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user.'
foreach ($type in 'msi','exe') {
    & "$jdk/bin/jpackage.exe" --type $type --app-image $app --name Euthopiar --app-version 1.9.2 --win-per-user-install --win-menu --win-shortcut --win-upgrade-uuid 124b18d4-a44a-4357-bc3b-fdb96a26fc2d --description $description --dest $dest
    Get-ChildItem "$dest/*.$type" | ForEach-Object { Set-EuthopiarSignature $_.FullName }
}
$null = New-Item -ItemType Directory "$app/EuthopiarData"
Set-Content -Path "$app/EuthopiarData/README.txt" -Value "Portable settings, database, cache and offline downloads are stored here. Windows credentials use the current account's DPAPI keys."
Compress-Archive -Path $app -DestinationPath "$dest/Euthopiar-1.9.2-$env:PROCESSOR_ARCHITECTURE-portable.zip"
python scripts/audit-image.py --checksums $dest
Write-Output $dest
