"""Integration contracts. Run from the repository root before building or merging."""
import hashlib,json,re,sys
from pathlib import Path
src = Path('app/src/main/java/com/euthopiar')
assets = Path('app/src/main/assets/sakuga')
checks = {
    'ui/player/PlayerScreen.kt': ['AmbientView(ctx, this)', 'glow?.enable(!isInPip','view.player = null'],
    'ui/player/PlayerControls.kt':['SakugaRail(', 'DockGlassIcon(', 'pressState = playPress', 'setProgress {'],
    'ui/player/ambient/AmbientView.kt':['PixelCopy.request', 'Bitmap.Config.RGBA_F16','mask.addRoundRect','drmInitData','cornersOnly','PixelCopy.ERROR_SOURCE_NO_DATA'],
    'ui/player/ambient/EdgeLight.kt':['LightPolicy.predict(', 'const val ZONES = 12'],
    'ui/player/Sakuga.kt':['allowFileAccess = false','allowContentAccess = false', 'shouldInterceptRequest'],
    'ui/settings/pages/PlaybackSettingsPage.kt':['EffectsActivity::class.java'],
    'ui/onboarding/OnboardingScreen.kt':['private fun OnboardingMiniNav','private fun OnboardingPosterRail'],
    'data/update/AppUpdateManager.kt':['GITHUB_OWNER = "harshsinghalh"','EditionRelease.checkBytes','installed.signers() == next.signers()', 'next.code() > installed.code()', 'next.packageName == installed.packageName'],
}
def require(ok,why):
    if not ok: raise SystemExit("Review required. "+why)
for file,markers in checks.items():
    text = (src/file).read_text()
    for marker in markers: require(marker in text,file+" missing "+marker)
manager = (src/'data/update/AppUpdateManager.kt').read_text()
require('TheARCreactorGUY' not in manager and 'FALLBACK' not in manager,'Update feed changed')
gradle=Path('app/build.gradle.kts').read_text()
require('applicationId = "com.euthopiar.sakuga"' in gradle and 'signingConfig = signingConfigs.getByName("debug")' not in gradle,'Build identity changed')
require('surface_type="texture_view"' in Path('app/src/main/res/layout/euthopiar_player_view.xml').read_text(), 'Video surface changed')
for line in Path('edition/assets.sha256').read_text().splitlines():
    expected,name=line.split('  ')
    require(hashlib.sha256((assets/name).read_bytes()).hexdigest()==expected,name+' changed')
registry=json.loads(Path("edition/sakuga.lock").read_text())
require(len(registry)==31,'Sakuga inventory incomplete')
for name in registry:
    if name!='core':
        require("fx.define('sakuga-"+name+"'" in (assets/(name+'.js')).read_text(),name+' unavailable')
ed=dict(line.split('=',1) for line in Path('sakuga.properties').read_text().splitlines())
require(re.fullmatch(r'\d{1,4}\.\d{1,4}\.\d{1,4}',ed['upstreamVersion']) and re.fullmatch(r'[1-9]\d{0,8}',ed['buildNumber']) and ed['channel'] in ('nightly','beta','stable'),'Malformed app version')
tag='v'+ed['upstreamVersion']+'-sakuga.'+ed['buildNumber']+('' if ed['channel']=='stable' else '-'+ed['channel'])
if len(sys.argv)>1: require(tag==sys.argv[1], 'Tag does not match version')
print(tag)
