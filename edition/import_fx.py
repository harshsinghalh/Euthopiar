"""Generate English paths and deduplicate the exact common Sakuga runtime.
Run from any directory with fonttools installed. Optional arguments are a source tree and Bangers.ttf.
"""
import hashlib, sys, json, re, urllib.request, tempfile, zipfile
from pathlib import Path
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.boundsPen import BoundsPen

REV = '7528b254aad27dbb60273ad37961457139da6680'
root = Path(__file__).resolve().parents[1]
out = root / 'app/src/main/assets/sakuga'
out.mkdir(parents=True,exist_ok=True)
cache = tempfile.TemporaryDirectory()
base = Path(cache.name)
if len(sys.argv) >= 3:
    src, fontfile = map(Path, sys.argv[1:3])
else:
    archive = base / 'source.zip'
    urllib.request.urlretrieve('https://codeload.github.com/finktheartist/sakuga-vfx/zip/' + REV, archive)
    with zipfile.ZipFile(archive) as z:
        assert z.comment.decode() == REV
        z.extractall(base)
    src = base / ('sakuga-vfx-' + REV)
    fontfile = base / 'font.ttf'
    urllib.request.urlretrieve('https://raw.githubusercontent.com/google/fonts/main/ofl/bangers/Bangers-Regular.ttf', fontfile)
assert hashlib.sha256(fontfile.read_bytes()).hexdigest() == '4160a7311de9342674cce9160cde9fcbb30f48190397d86ff1b70b455af65824'
font = TTFont(fontfile)
glyphs = font.getGlyphSet()
cmap = font.getBestCmap()
def trace(label):
    def draw(pen):
        xpos = 0
        for c in label:
            letter = glyphs[cmap[ord(c)]]
            letter.draw(TransformPen(pen, (1,0,0,1,xpos,0)))
            xpos += letter.width + 19
    bounds = BoundsPen(glyphs)
    draw(bounds)
    x,y,X,Y = bounds.bounds
    pen = SVGPathPen(glyphs, ntos=lambda a:str(round(a)))
    sx,sy = 520/(X-x), 222/(Y-y)
    draw(TransformPen(pen, (sx,0,0,-sy,-x*sx,Y*sy)))
    return [520,222,pen.getCommands()]

names = """don gogo kachi pon shu zuza dogon bashi supa bachi shubaba kira shupa patapata pachin basha hyun kacha kasha basa shun kyu katakata doon ka zudon gigigi zubaan shakin kiraan hyururu bon shururu fuwa gachan byun buon dododo""".split()
labels = """BAM! RUMBLE CLICK! POP! SWISH! SKID! BOOM!! WHACK! SLICE! ZAP! ZIP-ZIP GLINT! SLASH! FLAP-FLAP SNAP! SPLASH! WHOOSH! CLACK! CLICK! FLAP! DASH! SQUEAK! TAP-TAP BLAST!! POW! THUD! CREAK CRASH!! SHING! SHINE!! WHIZZ! POP!! WHIRL! FLOAT CLUNK! ZOOM! VROOM!! ROAR!!""".split()
assert len(names) == len(labels) == 38
core = (src/'core.js').read_text()
words = re.search(r'const WORDS = (.*);',core)
assert set(names) == set(json.loads(words[1]))
data = {name:trace(label) for name,label in zip(names,labels)}
eng = core[:words.start(1)] + json.dumps(data,separators=(',',':')) + core[words.end(1):]
(out/'core.js').write_text(eng)
(out/'LICENSE.txt').write_bytes((src/'LICENSE').read_bytes())
(out/'OFL.txt').write_bytes((root/'edition/OFL.txt').read_bytes())
controls = sorted(p for p in src.glob('*/*.js') if p.stem == p.parent.name)
assert len(controls) == 30
for path in controls:
    body = path.read_text()
    start = body.index('// >>> sakuga core')
    end = body.index('// <<< sakuga core')
    assert body[body.index('// <<< words',start):end].strip()==core[core.index('// <<< words'):].strip()
    # The core is already loaded once, and the control itself is left intact.
    (out/path.name).write_text(body[:start]+body[body.index('\n',end)+1:])
manifest = {p.stem:hashlib.sha256(p.read_bytes()).hexdigest() for p in [src/'core.js']+controls}
lock = root/'edition/sakuga.lock'
if lock.exists(): assert json.loads(lock.read_text()) == manifest
else: lock.write_text(json.dumps(manifest,indent=2)+'\n')
print(len(controls),'controls,',len(data),'English captions')
