// Sakuga Crater Dropzone: dashed drop box that bows in 3D perspective under drag hover with levitating 3D rocks (ゴゴゴゴ),
// then slams dropped files in with wide-angle perspective Yutapon monolith cubes, Yoshinari crater plumes, impact thrust beams & ドゴォン!!
(() => {
function component(fx) {
const { Spring, clamp, rnd, later, at, esc, burst, puff, ring, yutaponCubes, smokePlume, impactRays, windRibbon, pebble, donut, wob, ticks, kira, sfx } = fx;

class SakugaDropzone extends fx.Base {
  static delegates = true;
  static observedAttributes = ['label', 'accept'];
  static css = `
    :host { display: inline-block; }
    .wrap { position: relative; display: flex; flex-direction: column; align-items: center; gap: 14px; user-select: none; -webkit-user-select: none; perspective: 560px; }
    .demo-pill { display: inline-flex; align-items: center; gap: 7px; padding: 6px 13px; border: 2.6px solid var(--sk-ink); border-radius: 10px; background: var(--sk-card); color: var(--sk-ink); font: 700 13px/1.1 -apple-system, "Segoe UI", system-ui, sans-serif; box-shadow: 3px 4px 0 var(--sk-soft); cursor: grab; touch-action: none; transition: transform .12s; }
    .demo-pill:active { cursor: grabbing; }
    .demo-pill svg { width: 14px; height: 16px; stroke: var(--sk-ink); fill: none; stroke-width: 2.2; stroke-linecap: round; stroke-linejoin: round; }
    .demo-pill.hidden { visibility: hidden; }
    .ghost { position: fixed; z-index: 2147482000; pointer-events: none; display: inline-flex; align-items: center; gap: 7px; padding: 7px 14px; border: 2.8px solid var(--sk-ink); border-radius: 10px; background: var(--sk-card); color: var(--sk-ink); font: 800 13px/1.1 -apple-system, "Segoe UI", system-ui, sans-serif; box-shadow: 4px 5px 0 var(--sk-soft); transform: translate(-50%, -50%) rotate(-4deg) scale(1.06); }
    .zone { position: relative; width: 216px; height: 176px; display: flex; flex-direction: column; align-items: center; justify-content: center; cursor: pointer; touch-action: manipulation; will-change: transform; }
    .zone svg.box { position: absolute; inset: -14px; width: calc(100% + 28px); height: calc(100% + 28px); overflow: visible; pointer-events: none; }
    .zone .sh { fill: var(--sk-soft); stroke: none; }
    .zone .bg { fill: var(--sk-card); stroke: var(--sk-ink); stroke-width: 3.4; stroke-linejoin: round; }
    .zone .dash { fill: none; stroke: var(--sk-ink); stroke-width: 2.1; stroke-dasharray: 7 5; stroke-linecap: round; opacity: .78; }
    .zone.inv .bg { fill: var(--sk-ink); stroke: var(--sk-ink); }
    .zone.inv .lbl, .zone.inv .sub { color: var(--sk-card); }
    .zone.inv .dash { stroke: var(--sk-card); }
    .lbl { position: relative; z-index: 1; font: 800 19px/1.15 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-ink); text-align: center; pointer-events: none; padding: 0 18px; }
    .sub { position: relative; z-index: 1; margin-top: 6px; font: 600 12px/1.2 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-dim); pointer-events: none; }
    .uploaded { position: relative; z-index: 1; display: none; flex-direction: column; align-items: center; gap: 8px; }
    .zone.done .idle-copy, .zone.slammed .idle-copy { display: none; }
    .zone.done .uploaded { display: flex; }
    .zone.done .dash { opacity: 0; }
    .chk { width: 34px; height: 26px; fill: none; stroke: var(--sk-acc); stroke-width: 5; stroke-linecap: round; stroke-linejoin: round; transform: scale(var(--ok, 0)); }
    .fname { font: 800 17px/1.15 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-ink); max-width: 176px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .reset { margin-top: 2px; border: 0; background: none; color: var(--sk-dim); font: 700 12px/1 -apple-system, "Segoe UI", system-ui, sans-serif; text-decoration: underline; cursor: pointer; padding: 4px 8px; }
    .reset:hover { color: var(--sk-ink); }
    .impact-doc { position: absolute; z-index: 4; top: 50%; left: 50%; display: inline-flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; width: 78px; height: 92px; padding: 6px; border: 3px solid var(--sk-ink); border-radius: 9px; background: var(--sk-card); color: var(--sk-ink); font: 800 11px/1.1 -apple-system, "Segoe UI", system-ui, sans-serif; box-shadow: 5px 6px 0 var(--sk-soft); pointer-events: none; opacity: 0; transform: translate(-50%, -50%) rotate(-14deg) scale(0.4); transition: opacity .06s; }
    .impact-doc.show { opacity: 1; }
    .impact-doc span { max-width: 64px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    input[type=file] { position: absolute; width: 1px; height: 1px; opacity: 0; pointer-events: none; }
  `;

  render() {
    const label = esc(this.getAttribute('label') || 'Drop file here');
    return `<div class="wrap">
      <div class="demo-pill" part="demo" role="button" tabindex="0" title="Drag onto dropzone or click to test">
        <svg viewBox="0 0 16 18" aria-hidden="true"><path d="M3 1h7l4 4v12H3z"/><path d="M10 1v4h4"/></svg>
        <span>report.pdf</span>
      </div>
      <div class="zone" part="zone" role="button" tabindex="0" aria-label="${label}">
        <svg class="box" viewBox="-14 -14 244 204" aria-hidden="true">
          <path class="sh" d=""/>
          <path class="bg" d=""/>
          <path class="dash" d=""/>
        </svg>
        <div class="idle-copy">
          <div class="lbl">${label}</div>
          <div class="sub">or drag report.pdf</div>
        </div>
        <div class="uploaded">
          <svg class="chk" viewBox="0 0 34 26" aria-hidden="true"><path d="M4 13.5l8.5 8.5L30 4"/></svg>
          <div class="fname">report.pdf</div>
          <button class="reset" type="button">Reset</button>
        </div>
        <div class="impact-doc" aria-hidden="true"><span>report.pdf</span></div>
        <input type="file" ${this.getAttribute('accept') ? `accept="${esc(this.getAttribute('accept'))}"` : ''}>
      </div>
    </div>`;
  }

  // Bowed rounded-rect SVG path: bow > 0 pulls edges inward (drag anticipation), bow < 0 bulges outward (impact rebound)
  boxPath(x, y, w, h, r, bow) {
    const b = bow, mx = x + w / 2, my = y + h / 2;
    return `M${x + r} ${y} Q${mx} ${y + b} ${x + w - r} ${y} Q${x + w} ${y} ${x + w} ${y + r} ` +
      `Q${x + w - b} ${my} ${x + w} ${y + h - r} Q${x + w} ${y + h} ${x + w - r} ${y + h} ` +
      `Q${mx} ${y + h - b} ${x + r} ${y + h} Q${x} ${y + h} ${x} ${y + h - r} ` +
      `Q${x + b} ${my} ${x} ${y + r} Q${x} ${y} ${x + r} ${y}Z`;
  }

  setup() {
    this.zone = this.$('.zone');
    this.shPath = this.$('.sh');
    this.bgPath = this.$('.bg');
    this.dashPath = this.$('.dash');
    this.fname = this.$('.fname');
    this.impactDoc = this.$('.impact-doc');
    this.fileIn = this.$('input[type=file]');
    this.demo = this.$('.demo-pill');
    this.back = this.backLayer();

    this.bow = new Spring(0, 340, 16);
    this.sy = new Spring(1, 460, 16);
    this.pop = new Spring(1, 320, 13);
    this.tilt = new Spring(0, 260, 11);
    this.rx = new Spring(0, 280, 13);
    this.ry = new Spring(0, 280, 13);
    this.docSc = new Spring(0, 380, 14);
    this.ok = new Spring(0, 420, 13);
    this.hovering = false;
    this.hoverAcc = 0;
    this.hoverSfxT = -9;
    this.t = 0;
    this.seq = 0;
    this.file = null;

    // Click dropzone opens file picker (or if done, ignores reset button handled separately)
    this.zone.addEventListener('click', (e) => {
      if (e.target.closest('.reset')) return;
      this.fileIn.click();
    });
    this.zone.addEventListener('keydown', (e) => {
      if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); this.fileIn.click(); }
    });
    this.$('.reset').addEventListener('click', (e) => {
      e.stopPropagation();
      this.reset();
    });
    this.fileIn.addEventListener('change', () => {
      const f = this.fileIn.files?.[0];
      if (f) this.dropFile(f.name);
      this.fileIn.value = '';
    });

    // Real OS drag & drop
    let dragDepth = 0;
    this.zone.addEventListener('dragenter', (e) => { e.preventDefault(); dragDepth++; this.setHover(true); });
    this.zone.addEventListener('dragover', (e) => { e.preventDefault(); });
    this.zone.addEventListener('dragleave', () => { if (--dragDepth <= 0) { dragDepth = 0; this.setHover(false); } });
    this.zone.addEventListener('drop', (e) => {
      e.preventDefault(); dragDepth = 0; this.setHover(false);
      const f = e.dataTransfer?.files?.[0];
      this.dropFile(f ? f.name : 'dropped-file.png');
    });

    // Built-in pointer-draggable demo file pill (works seamlessly on desktop & touch/iPhone!)
    let ghost = null, moved = false, startX = 0, startY = 0;
    this.demo.addEventListener('pointerdown', (e) => {
      e.preventDefault();
      this.demo.setPointerCapture(e.pointerId);
      startX = e.clientX; startY = e.clientY; moved = false;
      this.demo.classList.add('dragging');
      ghost = document.createElement('div');
      ghost.className = 'ghost';
      ghost.innerHTML = `<svg width="14" height="16" viewBox="0 0 16 18" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 1h7l4 4v12H3z"/><path d="M10 1v4h4"/></svg><span>report.pdf</span>`;
      ghost.style.left = e.clientX + 'px'; ghost.style.top = e.clientY + 'px';
      this.root.append(ghost);
    });
    this.demo.addEventListener('pointermove', (e) => {
      if (!ghost) return;
      if (Math.hypot(e.clientX - startX, e.clientY - startY) > 6) moved = true;
      ghost.style.left = e.clientX + 'px'; ghost.style.top = e.clientY + 'px';
      const r = this.zone.getBoundingClientRect();
      const inside = e.clientX >= r.left - 18 && e.clientX <= r.right + 18 && e.clientY >= r.top - 18 && e.clientY <= r.bottom + 18;
      this.setHover(inside);
    });
    const finishDrag = (e) => {
      if (!ghost) return;
      ghost.remove(); ghost = null;
      this.demo.classList.remove('dragging');
      const wasHover = this.hovering;
      this.setHover(false);
      if (wasHover || !moved) this.dropFile('report.pdf');
    };
    this.demo.addEventListener('pointerup', finishDrag);
    this.demo.addEventListener('pointercancel', () => { if (ghost) { ghost.remove(); ghost = null; } this.demo.classList.remove('dragging'); this.setHover(false); });
    this.demo.addEventListener('keydown', (e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); this.dropFile('report.pdf'); } });
  }

  setHover(on) {
    if (on === this.hovering) return;
    this.hovering = on;
    this.bow.to = on ? 13 : 0;
    this.rx.to = on ? 9 : 0;
    if (on) {
      const c = at(this.zone);
      wob(c.x - c.w / 2 - 10, c.y, { dir: -1, r: 12, life: 0.38 });
      wob(c.x + c.w / 2 + 10, c.y, { dir: 1, r: 12, life: 0.38 });
      for (let i = 0; i < 4; i++) pebble(c.x + rnd(-68, 68), c.y + c.h / 2 + 28, { size: rnd(7.2, 10.5), vy: -rnd(26, 44), life: rnd(0.7, 1.05) });
      if (this.t - this.hoverSfxT > 1.1) {
        this.hoverSfxT = this.t;
        sfx('gogo', c.x + c.w / 2 + 22, c.y - c.h / 2 - 20, { size: 76, rot: -0.1, life: 0.24 });
      }
    }
  }

  dropFile(name = 'report.pdf') {
    const n = ++this.seq;
    this.file = name;
    this.fname.textContent = name;
    this.impactDoc.firstElementChild.textContent = name;
    this.zone.classList.remove('done');
    this.demo.classList.add('hidden');
    this.ok.x = 0; this.ok.to = 0;

    // Beat 3: Wide-angle 3D crater impact!
    const c = at(this.zone);
    this.bow.x = -16; this.bow.to = 0;
    this.sy.x = 0.72; this.sy.to = 1;
    this.pop.x = 1.16; this.pop.to = 1;
    this.tilt.x = -6.5; this.tilt.to = 0;
    this.rx.x = 22; this.rx.to = 0;
    this.ry.x = -12; this.ry.to = 0;
    this.docSc.x = 1.22; this.docSc.to = 1;
    this.impactDoc.classList.add('show');
    this.zone.classList.add('inv', 'slammed');
    later(125, () => this.zone.classList.remove('inv'));
    later(295, () => { if (n === this.seq) { this.impactDoc.classList.remove('show'); this.docSc.to = 0; } });

    // Perspective thrust wedges, hot-pink Promare spikes & starburst behind the crater
    impactRays(c.x, c.y, { innerR: 62, outerR: 196, life: 0.44, layer: this.back });
    burst(c.x, c.y, { r: 122, spikes: 15, life: 0.42, layer: this.back });
    // Tilted perspective shockwave ring
    ring(c.x, c.y, { rx: 98, ry: 84, rot: -0.22, life: 0.48, w: 14 });
    // Dual-layer true-perspective Yutapon monoliths, chiseled slabs & fast Promare shards!
    yutaponCubes(c.x, c.y, { n: 5,  speed: 250, size: 15, life: 0.54, grav: 320, spread: 36, focal: 200, depth: 'back',  layer: this.back });
    yutaponCubes(c.x, c.y, { n: 12, speed: 295, size: 19, life: 0.58, grav: 310, spread: 40, focal: 195, depth: 'front' });
    // Sculpted asymmetric Yoshinari angled crater smoke plumes erupting outward FROM the shockwave rim!
    smokePlume(c.x, c.y, { ang: -0.74, startR: 72, len: 138, headR: 34, life: 0.54 });
    smokePlume(c.x, c.y, { ang:  0.70, startR: 72, len: 134, headR: 32, life: 0.52 });
    smokePlume(c.x, c.y, { ang:  Math.PI - 0.16, startR: 68, len: 118, headR: 26, life: 0.50, layer: this.back });
    sfx('dogon', c.x + 4, c.y - c.h / 2 - 64, { size: 176, rot: -0.09, life: 0.56 });

    // Beat 4: Settle rebound with sweeping anime wind-smoke ribbons & floating smoke rings
    later(195, () => {
      if (n !== this.seq) return;
      this.sy.x = 1.16;
      wob(c.x - c.w / 2 - 12, c.y, { dir: -1, r: 16 });
      wob(c.x + c.w / 2 + 12, c.y, { dir: 1, r: 16 });
      windRibbon(c.x + 74, c.y - 46, { len: 108, ang: -0.45, curl: -0.9, thick: 9.5, life: 0.42 });
      windRibbon(c.x - 76, c.y + 42, { len: 102, ang:  2.72, curl:  0.85, thick: 9.0, life: 0.40, layer: this.back });
      donut(c.x + 54, c.y - c.h / 2 - 18, { r: 22, vx: 26, vy: -42, life: 0.52 });
      later(60, () => donut(c.x - 56, c.y + c.h / 2 - 4, { r: 16, vx: -28, vy: -20, life: 0.48 }));
    });

    // Beat 5: Uploaded file card + pink checkmark + bold top-right sparkles (clean settled state!)
    later(420, () => {
      if (n !== this.seq) return;
      this.zone.classList.add('done');
      this.ok.to = 1;
      const q = at(this.zone, 1, 0);
      kira(q.x + 6,  q.y - 6,  { r: 22, life: 0.95 });
      later(70, () => kira(q.x - 20, q.y - 24, { r: 11, life: 0.78 }));
    });
    this.emit('change', { name });
  }

  reset() {
    this.seq++;
    this.file = null;
    this.zone.classList.remove('done', 'inv', 'slammed');
    this.impactDoc.classList.remove('show');
    this.demo.classList.remove('hidden');
    this.ok.to = 0; this.ok.x = 0; this.docSc.to = 0; this.docSc.x = 0; this.rx.to = 0; this.ry.to = 0;
    this.sy.x = 0.86; this.sy.to = 1;
    const c = at(this.zone);
    puff(c.x - 64, c.y, { size: 8, n: 3, vx: -28, vy: -10, life: 0.5 });
    puff(c.x + 64, c.y, { size: 8, n: 3, vx: 28, vy: -10, life: 0.5 });
  }

  frame(dt) {
    this.t += dt;
    const bow = this.bow.step(dt);
    const y = this.sy.step(dt), p = this.pop.step(dt), r = this.tilt.step(dt);
    const rx = this.rx.step(dt), ry = this.ry.step(dt), dsc = Math.max(0, this.docSc.step(dt));
    const ok = Math.max(0, this.ok.step(dt));
    this.zone.style.setProperty('--ok', ok.toFixed(3));
    if (dsc > 0.04) this.impactDoc.style.transform = `translate(-50%, -50%) rotate(${(-14 + r * 0.6).toFixed(1)}deg) scale(${dsc.toFixed(3)})`;

    const dMain = this.boxPath(0, 0, 216, 176, 18, bow);
    const dSh = this.boxPath(6, 7, 216, 176, 18, bow);
    const dDash = this.boxPath(9, 9, 198, 158, 13, bow * 0.92);
    this.bgPath.setAttribute('d', dMain);
    this.shPath.setAttribute('d', dSh);
    this.dashPath.setAttribute('d', dDash);

    const still = Math.abs(y - 1) < 0.001 && Math.abs(this.sy.v) < 0.01 && Math.abs(p - 1) < 0.001 && Math.abs(r) < 0.02 && Math.abs(rx) < 0.05 && Math.abs(ry) < 0.05;
    this.zone.style.transform = still ? '' : `rotateX(${rx.toFixed(2)}deg) rotateY(${ry.toFixed(2)}deg) rotateZ(${r.toFixed(2)}deg) scale(${((1 + (1 - y) * 0.28) * p).toFixed(3)}, ${(y * p).toFixed(3)})`;

    if (this.hovering) {
      this.hoverAcc += dt * 4.5;
      if (this.hoverAcc >= 1) {
        this.hoverAcc -= 1;
        const c = at(this.zone);
        pebble(c.x + rnd(-70, 70), c.y + c.h / 2 + 18, { size: rnd(6.4, 9.6), vy: -rnd(26, 46), life: 0.78 });
      }
    }
  }
}
fx.define('sakuga-dropzone', SakugaDropzone);
}
component(window.SakugaFX);
})();
