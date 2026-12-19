'use strict';
addEventListener('DOMContentLoaded', () => {
  const el = id => document.getElementById(id);
  const params = new URLSearchParams(location.search);
  const defaults = {enabled:1,strength:68,diffusion:70,radius:16,quality:1,model:1,motion:1};
  const choices = new Set(['enabled','model','motion']);
  function show() {
    const radius = el('radius').value;
    el('scene').style.setProperty('--intensity',el('enabled').checked ? el('strength').value/100 : 0);
    el('scene').style.setProperty('--blur', (el('diffusion').value/3)+'px');
    el('scene').style.setProperty('--corner',(el('enabled').checked ? radius : 0)+'px');
    el('radiusText').textContent = radius+' dp · 90° arcs';
  }
  function load(useDefaults) {
    Object.entries(defaults).forEach(([key,def])=>{
      const v = useDefaults ? def : +(params.get(key) ?? def);
      if (choices.has(key)) el(key).checked = !!v;
      else el(key).value = key==='quality' ? String(v) : v;
    });
    show();
  }
  const save = () => {
    const q = new URLSearchParams();
    for(const key in defaults) q.set(key, choices.has(key) ? +el(key).checked : el(key).value);
    location.assign('https://appassets.androidplatform.net/settings/?'+q.toString());
  };
  window.onSaved = () => {
    el('save').done();
    el('toast').show('Effects saved');
    el('feedback').textContent='Saved';
  };
  el('settings').addEventListener('input',show);
  el('settings').addEventListener('change',()=>{show(); el('feedback').textContent='Unsaved';});
  el('close').onclick=()=>location.assign('https://appassets.androidplatform.net/close/');
  el('reset').addEventListener('click',()=>{load(true);el('feedback').textContent='Unsaved'});
  el('apply').onclick=save;
  el('save').addEventListener('click',save);
  const more = ['progress','tooltip','radio','segmented','input','copy','rating','star-rating',
    'accordion','pull-refresh','swipe-deck','dialog','popover','hold-button','notify-stack',
    'sortable','dial','command','agent-status','composer','dropzone','otp'];
  const specs = {
    progress:'label="Progress"', tooltip:'text="Hold a player control to see its name." label="Help"',
    segmented:'options="Fit,Fill,Wide"',input:'label="Title" placeholder="Type a film title"',
    copy:'value="Euthopiar Sakuga"',rating:'label="Rating"',accordion:'heading="Details"',
    dialog:'heading="Start playback?"','hold-button':'label="Hold to confirm" done-label="Confirmed"',
    composer:'placeholder="Type a note"'
  };
  function item(name) {
    const box=document.createElement('div');
    const desc=document.createElement('small');
    desc.textContent=name.replaceAll('-',' ');
    box.append(desc);
    const c=document.createElement('sakuga-'+name);
    if(name==='radio') c.innerHTML='<option value="1" selected>Light</option><option value="2">Dark</option>';
    if(name==='tooltip') c.textContent='?';
    if (specs[name]) {
      const t=document.createElement('template');
      t.innerHTML='<span '+specs[name]+'></span>';
      for (const a of t.content.firstChild.attributes) c.setAttribute(a.name,a.value);
    }
    box.append(c);
    if(name==='progress'){
      const run=document.createElement('sakuga-button');
      run.textContent='Play'; run.addEventListener('click',()=>{
        c.reset(); let n=0; clearInterval(c.demo);
        c.demo=setInterval(()=>{ c.set(++n/25); if(n>=25)clearInterval(c.demo); },60);
      });box.append(run);
    }
    return box;
  }
  let built = false;
  async function fill() {
    if(built) return;
    built=true;
    const target=el('fx');
    for(const name of more){
      await new Promise((resolve,reject)=>{
        const script=document.createElement('script');script.src=name+'.js';
        script.onload=resolve;script.onerror=reject;document.head.append(script);
      });
      const box=item(name);
      target.append(box);
      requestAnimationFrame(()=>{
        const child=box.children[1];
        if(child.offsetWidth>target.clientWidth && target.clientWidth>0)
          child.style.zoom=target.clientWidth/child.offsetWidth;
      });
    }
    window.galleryReady=true;
  }
  el('tabs').addEventListener('change',e=>{
    const gallery=e.detail.value==='gallery';
    el('gallery').hidden=!gallery;
    el('settings').hidden=gallery;
    if(gallery) fill();
  });
  load(false);
  window.studioReady=true;
});
