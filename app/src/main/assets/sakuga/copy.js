// Sakuga Impact Frame Copy Pill: aim brackets pinch → 2-frame B&W inversion flash + hot-pink starburst (カシャッ!)
// → 3D faceted debris cubes + Copied! pop badge → twin hot-pink sparkles
(() => {
function component(fx) {
const { Spring, TAU, rnd, later, at, esc, impactFlash, yutaponCubes, shards, wob, ticks, kira, sfx } = fx;

class SakugaCopy extends fx.Base {
  static delegates = true;
  static observedAttributes = ['value', 'label'];
  static css = `
    :host { display: inline-block; }
    .wrap { position: relative; display: inline-block; user-select: none; -webkit-user-select: none; }
    .pill { position: relative; display: inline-flex; align-items: center; justify-content: space-between; gap: 14px; min-width: 248px; height: 52px; padding: 0 8px 0 18px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 999px; background: var(--sk-card); color: var(--sk-ink); box-shadow: 5px 6px 0 var(--sk-soft); cursor: pointer; touch-action: manipulation; will-change: transform; }
    .pill.inv { background: var(--sk-ink); color: var(--sk-card); }
    .pill.inv .btn { background: var(--sk-card); color: var(--sk-ink); }
    .code { font: 700 14px/1 ui-monospace, SFMono-Regular, Menlo, monospace; letter-spacing: -.01em; white-space: nowrap; }
    .btn-wrap { position: relative; display: inline-flex; align-items: center; justify-content: center; }
    .btn { position: relative; z-index: 2; display: inline-flex; align-items: center; justify-content: center; width: 34px; height: 34px; border-radius: 10px; background: var(--sk-ink); color: var(--sk-card); will-change: transform; }
    .btn svg { width: 17px; height: 17px; fill: none; stroke: currentColor; stroke-width: 2.3; stroke-linecap: round; stroke-linejoin: round; }
    .btn .chk { display: none; stroke: var(--sk-acc); stroke-width: 3.4; }
    .pill.copied .btn .ico { display: none; }
    .pill.copied .btn .chk { display: block; }
    .brackets { position: absolute; inset: -13px; width: calc(100% + 26px); height: calc(100% + 26px); pointer-events: none; z-index: 3; overflow: visible; opacity: 0; transform: scale(1.38); }
    .brackets.show { opacity: 1; }
    .brackets path { fill: none; stroke: var(--sk-acc); stroke-width: 3.6; stroke-linecap: square; }
    .pop-tag { position: absolute; right: -10px; top: -38px; z-index: 5; padding: 5px 10px; border: 2.4px solid var(--sk-ink); border-radius: 9px; background: var(--sk-card); color: var(--sk-ink); font: 800 12px/1 -apple-system, "Segoe UI", system-ui, sans-serif; box-shadow: 3px 3px 0 var(--sk-soft); pointer-events: none; opacity: 0; transform-origin: 60% 100%; }
    .pop-tag.show { opacity: 1; }
    .pop-tag::after { content: ''; position: absolute; right: 20px; bottom: -6px; width: 9px; height: 9px; background: var(--sk-card); border-right: 2.4px solid var(--sk-ink); border-bottom: 2.4px solid var(--sk-ink); transform: rotate(45deg); }
  `;

  get value() { return this.getAttribute('value') || 'npm i sakuga-vfx'; }

  render() {
    const val = esc(this.value);
    return `<div class="wrap">
      <div class="pill" part="pill" role="button" tabindex="0" aria-label="Copy ${val}">
        <span class="code">${val}</span>
        <span class="btn-wrap">
          <svg class="brackets" viewBox="0 0 52 52" aria-hidden="true">
            <path d="M12 4H4v8M40 4h8v8M4 40v8h8M48 40v8h-8"/>
          </svg>
          <span class="pop-tag" aria-hidden="true">Copied!</span>
          <span class="btn" part="button">
            <svg class="ico" viewBox="0 0 20 20" aria-hidden="true"><rect x="7" y="7" width="9" height="10" rx="2"/><path d="M5 13H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h7a2 2 0 0 1 2 2v1"/></svg>
            <svg class="chk" viewBox="0 0 20 20" aria-hidden="true"><path d="M3.5 10.5l4.2 4.2L16.5 5.5"/></svg>
          </span>
        </span>
      </div>
    </div>`;
  }

  setup() {
    this.pill = this.$('.pill');
    this.codeEl = this.$('.code');
    this.btn = this.$('.btn');
    this.brack = this.$('.brackets');
    this.tag = this.$('.pop-tag');
    this.back = this.backLayer();

    this.sy = new Spring(1, 520, 15);
    this.pop = new Spring(1, 360, 13);
    this.btnSc = new Spring(1, 540, 14);
    this.brSc = new Spring(1.38, 600, 18);
    this.tagSc = new Spring(0, 460, 13);
    this.seq = 0;

    this.pill.addEventListener('click', () => this.copy());
    this.pill.addEventListener('keydown', (e) => {
      if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); this.copy(); }
    });
  }

  copy() {
    const n = ++this.seq;
    try { navigator.clipboard?.writeText?.(this.value).catch?.(() => {}); } catch {}

    // Reset state for clean re-trigger
    this.pill.classList.remove('copied', 'inv');
    this.codeEl.textContent = this.value;
    this.tag.classList.remove('show');
    this.tagSc.x = 0; this.tagSc.to = 0;

    // Beat 2: Press anticipation + pink aim brackets pinch tightly around copy button!
    this.btnSc.x = 0.78; this.btnSc.to = 0.88;
    this.sy.x = 0.92; this.sy.to = 0.94;
    this.brack.classList.add('show');
    this.brSc.x = 1.38; this.brSc.to = 0.98;
    const b = at(this.btn);
    wob(b.x - 24, b.y, { dir: -1, r: 9, life: 0.22 });
    wob(b.x + 24, b.y, { dir: 1, r: 9, life: 0.22 });

    // Beat 3: 2-frame B&W IMPACT FRAME flash + bold hot-pink starburst + diagonal slash rays + カシャッ! (clears cleanly before Beat 4!)
    later(95, () => {
      if (n !== this.seq) return;
      this.brack.classList.remove('show');
      this.pill.classList.add('inv');
      this.sy.x = 0.78; this.sy.to = 1;
      this.pop.x = 1.12; this.pop.to = 1;
      this.btnSc.x = 1.18; this.btnSc.to = 1;
      const c = at(this.pill);
      impactFlash(c.x, c.y, { r: 108, life: 0.14, layer: this.back });
      sfx('kasha', c.x - 18, c.y - 82, { size: 138, rot: -0.1, life: 0.14 });
    });

    // Beat 4: Snap back crisp white + 3D cubes & triangular sparks cleanly OUTSIDE "Copied!" bubble + hot-pink checkmark!
    later(240, () => {
      if (n !== this.seq) return;
      this.pill.classList.remove('inv');
      this.pill.classList.add('copied');
      this.sy.x = 1.14; this.sy.to = 1;
      this.tag.classList.add('show');
      this.tagSc.x = 0.2; this.tagSc.to = 1;
      const q = at(this.btn);
      yutaponCubes(q.x - 28, q.y - 38, { n: 3, speed: 160, size: 11.0, life: 0.30, grav: 210, spread: 24, dir: -2.15, arc: 0.9, focal: 185 });
      yutaponCubes(q.x + 6,  q.y + 38, { n: 3, speed: 155, size: 11.0, life: 0.30, grav: 220, spread: 26, dir:  1.45, arc: 1.1, focal: 185 });
      shards(q.x - 22, q.y - 28, { n: 4, speed: 170, size: 4.8, dir: -2.0, arc: 1.2, grav: 190, life: 0.28 });
      shards(q.x + 14, q.y + 30, { n: 4, speed: 170, size: 4.8, dir:  1.2, arc: 1.2, grav: 190, life: 0.28 });
    });

    // Beat 5: Settle inline "Copied!" + twin hot-pink anime sparkles (zero leftover debris!)
    later(580, () => {
      if (n !== this.seq) return;
      this.tag.classList.remove('show');
      this.tagSc.to = 0;
      this.codeEl.textContent = 'Copied!';
      const p = at(this.pill, 1, 0);
      kira(p.x - 2,  p.y - 10, { r: 17, life: 0.85 });
      later(55, () => kira(p.x + 14, p.y + 6,  { r: 10, life: 0.68 }));
    });

    // Calm return to rest after ~2.4s
    later(2400, () => {
      if (n !== this.seq) return;
      this.pill.classList.remove('copied');
      this.codeEl.textContent = this.value;
    });

    this.emit('copy', { value: this.value });
  }

  frame(dt) {
    const y = this.sy.step(dt), p = this.pop.step(dt);
    const bs = this.btnSc.step(dt), br = this.brSc.step(dt), ts = Math.max(0, this.tagSc.step(dt));
    const still = Math.abs(y - 1) < 0.001 && Math.abs(this.sy.v) < 0.01 && Math.abs(p - 1) < 0.001;
    this.pill.style.transform = still ? '' : `scale(${((1 + (1 - y) * 0.22) * p).toFixed(3)}, ${(y * p).toFixed(3)})`;
    this.btn.style.transform = Math.abs(bs - 1) < 0.002 ? '' : `scale(${bs.toFixed(3)})`;
    if (this.brack.classList.contains('show')) this.brack.style.transform = `scale(${br.toFixed(3)})`;
    if (ts > 0.02) this.tag.style.transform = `translateY(${((1 - ts) * 10).toFixed(1)}px) scale(${ts.toFixed(3)})`;
  }
}
fx.define('sakuga-copy', SakugaCopy);
}
component(window.SakugaFX);
})();
