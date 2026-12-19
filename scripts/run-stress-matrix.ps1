$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location (Join-Path $PSScriptRoot '..')
if (!$env:EUTHOPIAR_TEST_VIDEO -or !$env:EUTHOPIAR_TEST_SEGMENTS) {
    python tests/stress/generate_media.py
    if ($LASTEXITCODE) { throw 'FFmpeg test video generation failed' }
    if (!$env:EUTHOPIAR_TEST_VIDEO) {
        $env:EUTHOPIAR_TEST_VIDEO = Join-Path (Get-Location) 'desktop/build/stress/native-test.mp4'
    }
    if (!$env:EUTHOPIAR_TEST_SEGMENTS) {
        $env:EUTHOPIAR_TEST_SEGMENTS = Join-Path (Get-Location) 'desktop/build/stress/adaptive'
    }
}
if (!(Test-Path $env:EUTHOPIAR_TEST_VIDEO -PathType Leaf)) { throw 'No native media fixture' }
foreach ($manifest in 'stream.m3u8', 'stream.mpd') {
    if (!(Test-Path -LiteralPath (Join-Path $env:EUTHOPIAR_TEST_SEGMENTS $manifest) -PathType Leaf)) {
        throw "No generated manifest $manifest"
    }
}
& .\desktop\gradlew.bat -p desktop test --rerun createDistributable --max-workers=2
if ($LASTEXITCODE) { throw 'Desktop build or tests failed' }
python tests/stress/schema.py
if ($LASTEXITCODE) { throw 'Database schema mismatch' }
