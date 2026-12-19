"""Exercise the actual packaged files in a local Chromium test page. No external network."""
from http.server import ThreadingHTTPServer, SimpleHTTPRequestHandler
import threading, functools, os, shutil
from pathlib import Path
from playwright.sync_api import sync_playwright
root = Path(__file__).resolve().parents[1]
class Quiet(SimpleHTTPRequestHandler):
    def log_message(self, *args): pass
server=ThreadingHTTPServer(('127.0.0.1',0),functools.partial(Quiet,directory=str(root/'app/src/main/assets')))
threading.Thread(target=server.serve_forever,daemon=True).start()
url='http://127.0.0.1:%s/sakuga/' % server.server_port
errors=[]
with sync_playwright() as p:
    browser=p.chromium.launch(executable_path=os.environ.get("CHROME_BIN") or shutil.which("google-chrome"),headless=True)
    page=browser.new_page(viewport={'width':384,'height':820},is_mobile=True,has_touch=True)
    page.on('pageerror',lambda err:errors.append(str(err)))
    page.on('console',lambda msg:print(msg.text[:200]) if msg.type=='error' else None)
    def until(expr):
        for _ in range(120):
            if page.evaluate(expr): return
            page.wait_for_timeout(100)
        raise AssertionError((expr,errors[:4]))
    page.goto(url+'settings.html?strength=49&quality=2')
    until('window.studioReady===true')
    assert page.locator('#strength').evaluate('s=>s.value')=='49'
    assert page.locator('#quality').evaluate('s=>s.value')=='2'
    page.locator('#enabled button').tap()
    page.locator('#radius .cap').last.tap()
    assert page.locator('#radius').evaluate('s=>s.value')==17
    page.locator('#motion .box').tap()
    page.locator('#reset button').tap()
    assert page.locator('#strength').evaluate('s=>s.value')=='68'
    page.wait_for_timeout(450)
    page.evaluate("window.scrollTo(0,0)")
    page.wait_for_timeout(600)
    if os.environ.get("FX_PREVIEW"): page.screenshot(path='effects.png',full_page=True)
    page.locator('#tabs button').last.tap()
    until('window.galleryReady===true')
    names=page.evaluate("Array.from(new Set(Array.from(document.querySelectorAll('*')).filter(e=>e.localName.startsWith('sakuga-') && e.shadowRoot && e.ready).map(e=>e.localName)))")
    print('Mounted',len(names),'controls.')
    assert len(names)==30,(names,errors)
    assert page.evaluate("Object.keys(SakugaFX.words).every(k=>SakugaFX.paint(k).width>0) && Object.keys(SakugaFX.words).length===38")
    print('Rendered 38 English impact captions.')
    page.evaluate("""() => {
      for(const tag of ['dialog','accordion','stepper','segmented','agent-status','pull-refresh','notify-stack','hold-button','dial','swipe-deck','sortable']){
        const el=document.querySelector('sakuga-'+tag);
        if(tag==='dialog'){el.open(); setTimeout(()=>el.close(),480)}
        if(tag==='accordion') el.toggle();
        if(tag==='stepper') el.step(1);
        if(tag==='segmented') el.select(2);
        if(tag==='agent-status') el.runTurn();
        if(tag==='pull-refresh') el.simulatePull();
        if(tag==='notify-stack') el.incoming('New episode');
        if(tag==='hold-button') el.simulateCharge();
        if(tag==='dial') el.simulateOverdrive();
        if(tag==='sortable') el.simulateSwap(0,1);
        if(tag==='swipe-deck') el.shadowRoot.querySelector('button')?.click();
      }
    }""")
    page.wait_for_timeout(1550)
    page.set_viewport_size({'width':760,'height':208})
    page.goto(url+'timeline.html')
    until("typeof seekState==='function'")
    result=page.evaluate("""async () => {
      let count=0;
      const slider=document.querySelector('sakuga-slider');
      slider.addEventListener('change',()=>count++);
      for(let n=0;n<10000;n++)seekState((n*14731)%1000001,900000,n*200,n%5<4);
      seekState(0,950000,0,false);
      await new Promise(a=>setTimeout(a,1200));
      seekState(915000,950000,789000,true);
      await new Promise(a=>setTimeout(a,100));
      const moving=slider.s.v;
      const displayed=slider.val.textContent;
      seekState(915000,950000,789000,false);
      return [count,displayed,moving,slider.box.getBoundingClientRect().y];
    }""")
    print('10000 position changes and fast seek',result)
    if os.environ.get("FX_PREVIEW"): page.screenshot(path='rail.png')
    assert result[0]==2001 and result[1]=='13:09' and result[2]>0 and abs(result[3]-133)<2
    page.wait_for_timeout(650)
    browser.close()
server.shutdown()
assert not errors, errors[:10]
print("OK")
