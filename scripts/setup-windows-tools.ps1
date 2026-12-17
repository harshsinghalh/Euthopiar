#Requires -Version 7.3
# Run only on a disposable, native Windows CI host.
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$toolRoot = Join-Path $env:RUNNER_TEMP 'wix314'
$archive = "$toolRoot.zip"
Invoke-WebRequest 'https://github.com/wixtoolset/wix3/releases/download/wix3141rtm/wix314-binaries.zip' -OutFile $archive
if ((Get-FileHash $archive -Algorithm SHA256).Hash -ne '6ac824e1642d6f7277d0ed7ea09411a508f6116ba6fae0aa5f2c7daa2ff43d31') {
    throw 'WiX toolchain checksum mismatch'
}
Expand-Archive $archive -DestinationPath $toolRoot
$vswhere = "${env:ProgramFiles(x86)}\Microsoft Visual Studio\Installer\vswhere.exe"
$visualStudio = & $vswhere -latest -products '*' -property installationPath
if (!$visualStudio) { throw 'Visual Studio with native C++ tools is required.' }
$hostArch = if ($env:RUNNER_ARCH -eq 'ARM64') { 'arm64' } else { 'x64' }
$dumpbin = Get-ChildItem "$visualStudio\VC\Tools\MSVC\*\bin\Host$hostArch\$hostArch\dumpbin.exe" |
    Sort-Object FullName -Descending | Select-Object -First 1
if (!$dumpbin) {
    $dumpbin = Get-ChildItem "$visualStudio\VC\Tools\MSVC\*\bin\Hostx64\x64\dumpbin.exe" |
        Sort-Object FullName -Descending | Select-Object -First 1
}
if (!$dumpbin) { throw 'dumpbin.exe is required to inspect native dependencies.' }
$toolRoot, $dumpbin.DirectoryName | Out-File -FilePath $env:GITHUB_PATH -Encoding utf8 -Append
