$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location (Join-Path $PSScriptRoot '..')
$null = New-Item -ItemType Directory -Force desktop/build/stress
if (!$env:EUTHOPIAR_TEST_VIDEO) {
    $env:EUTHOPIAR_TEST_VIDEO = Join-Path (Get-Location) 'desktop/build/stress/native-test.mp4'
    ffmpeg -nostdin -y -v error -f lavfi -i testsrc2=duration=5:size=320x180:rate=24 -c:v mpeg4 $env:EUTHOPIAR_TEST_VIDEO
    if ($LASTEXITCODE) { throw 'FFmpeg test video generation failed' }
}
if (!(Test-Path $env:EUTHOPIAR_TEST_VIDEO -PathType Leaf)) { throw 'No native media fixture' }
& .\desktop\gradlew.bat -p desktop test createDistributable --max-workers=2
if ($LASTEXITCODE) { throw 'Desktop build or tests failed' }
python tests/stress/schema.py
if ($LASTEXITCODE) { throw 'Database schema mismatch' }
