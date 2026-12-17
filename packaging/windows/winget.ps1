#Requires -Version 7.3
# Generate a singleton manifest from a signed, published MSI. Never invent a download URL or digest.
param(
    [Parameter(Mandatory)][string]$Msi,
    [Parameter(Mandatory)][ValidateSet('x64','arm64')][string]$Architecture,
    [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9_.-]+/Euthopiar$')][string]$Repository,
    [Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9_.-]+$')][string]$Tag,
    [Parameter(Mandatory)][ValidatePattern('^[0-9]+\.[0-9]+\.[0-9]+$')][string]$Version,
    [Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9.+-]+$')][string]$License
)
$ErrorActionPreference = 'Stop'
$installer = Get-Item -LiteralPath $Msi
if ($installer.Extension -ne '.msi' -or (Get-AuthenticodeSignature $installer.FullName).Status -ne 'Valid') {
    throw 'A trusted, signed MSI is required.'
}
$sha = (Get-FileHash -Algorithm SHA256 -LiteralPath $installer.FullName).Hash
$release = Invoke-RestMethod "https://api.github.com/repos/$Repository/releases/tags/$Tag"
$asset = @($release.assets | Where-Object { $_.name -eq $installer.Name })
if ($release.draft -or $release.prerelease -or $asset.Count -ne 1 -or $asset[0].digest -ne "sha256:$sha") {
    throw 'The published stable GitHub release must contain an identical MSI and SHA-256 digest.'
}
$url = $asset[0].browser_download_url
if (!$url.StartsWith("https://github.com/$Repository/releases/download/$Tag/")) { throw 'Unexpected release origin' }
$yaml = @"
# yaml-language-server: `$schema=https://aka.ms/winget-manifest.singleton.1.9.0.schema.json
PackageIdentifier: TheARCreactorGUY.Euthopiar
PackageVersion: '$Version'
PackageLocale: en-US
Publisher: TheARCreactorGUY
PackageName: Euthopiar
License: '$License'
ShortDescription: Euthopiar desktop media player
Description: Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user.
InstallerType: msi
Scope: user
Installers:
  - Architecture: $Architecture
    InstallerUrl: $url
    InstallerSha256: $sha
ManifestType: singleton
ManifestVersion: 1.9.0
"@
$manifest = Join-Path $installer.DirectoryName 'TheARCreactorGUY.Euthopiar.yaml'
Set-Content $manifest $yaml -Encoding utf8
winget validate --manifest $manifest
if ($LASTEXITCODE) { throw 'Invalid WinGet manifest' }
