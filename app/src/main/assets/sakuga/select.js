// Sakuga Select Dropdown: click slices the seam beneath the trigger with a pink katana crescent (シュパッ!),
// options cascade down on staggered key-animation smear frames (パタパタ), and picking snaps shut with a smoke-ring clap (パチン!).
(() => {
function component(fx) {
const { Spring, later, at, esc, squashy, seamSlash, shards, puff, lines, ticks, ring, donut, sfx, hollow } = fx;

class SakugaSelect extends fx.Base {
  static delegates = true;
  static formAssociated = true;
  static fromChildren = true;
  static observedAttributes = ['value', 'placeholder'];
  static css = `
    :host { display: inline-block; position: relative; min-width: 196px; }
    .sel { position: relative; width: 100%; }
    .trig { position: relative; width: 100%; display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 11px 18px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 999px; background: var(--sk-card); color: var(--sk-ink); font: 800 16px/1.1 -apple-system, "Segoe UI", system-ui, sans-serif; box-shadow: 5px 6px 0 var(--sk-soft); cursor: pointer; user-select: none; will-change: transform; }
    .chev { width: 12px; height: 12px; fill: var(--sk-ink); transition: transform .18s cubic-bezier(.3,1.6,.5,1); }
    .sel.open .chev { transform: rotate(180deg); }
    .menu { position: relative; margin-top: 8px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 14px; background: var(--sk-card); box-shadow: var(--sk-sh); overflow: hidden; transform-origin: 50% 0%; }
    .menu.closed { display: none; }
    .opt { position: relative; display: flex; align-items: center; justify-content: space-between; width: 100%; padding: 11px 16px; border: 0; border-top: 2.2px solid var(--sk-ink); background: var(--sk-card); color: var(--sk-ink); font: 700 16px/1.15 -apple-system, "Segoe UI", system-ui, sans-serif; text-align: left; cursor: pointer; will-change: transform; }
    .opt:first-child { border-top: 0; }
    .opt:hover, .opt:focus-visible { background: #efeeff; outline: none; }
    .opt[aria-selected="true"] { background: var(--sk-soft); color: var(--sk-ink); }
    .chk { width: 20px; height: 15px; fill: none; stroke: var(--sk-acc); stroke-width: 4.2; stroke-linecap: round; stroke-linejoin: round; opacity: 0; transform: scale(.4); transition: transform .16s cubic-bezier(.3,1.8,.5,1), opacity .1s; }
    .opt[aria-selected="true"] .chk { opacity: 1; transform: scale(1); }
  `;

  get value() { return this._val ?? ''; }
  set value(v) { this._val = v; this.syncUI(); }

  render() {
    const opts = [...this.querySelectorAll('option')].map((o) => ({ v: o.value || o.textContent.trim(), t: o.textContent.trim() }));
    if (!opts.length) opts.push(...['Flash', 'Pro', 'Ultra'].map((t) => ({ v: t.toLowerCase(), t })));
    this._opts = opts;
    const ph = esc(this.getAttribute('placeholder') || 'Choose model');
    return `<div class="sel">
      <button type="button" class="trig" aria-haspopup="listbox" aria-expanded="false">
        <span class="lbl">${ph}</span>
        <svg class="chev" viewBox="0 0 12 12" aria-hidden="true"><path d="M2 4l4 5 4-5z"/></svg>
      </button>
      <div class="menu closed" role="listbox">
        ${opts.map((o, i) => `<button type="button" class="opt" role="option" data-v="${esc(o.v)}" data-i="${i}" aria-selected="false"><span>${esc(o.t)}</span><svg class="chk" viewBox="0 0 20 15" aria-hidden="true"><path d="M2.5 7.5l4.8 4.8L17.5 2.5"/></svg></button>`).join('')}
      </div>
    </div>`;
  }

  setup() {
    this.sel = this.$('.sel');
    this.trig = this.$('.trig');
    this.lbl = this.$('.lbl');
    this.menu = this.$('.menu');
    this.opts = this.$$('.opt');
    this.tsq = squashy(this.trig, { low: 0.72, wide: 0.28 });
    this.rowSprings = this.opts.map(() => new Spring(0, 380, 17));
    this.menuSc = new Spring(1, 420, 18);
    this.open = false;
    this.seq = 0;
    this._val = this.getAttribute('value') || '';
    this.syncUI();

    this.trig.addEventListener('click', () => (this.open ? this.close(true) : this.openMenu()));
    this.trig.addEventListener('keydown', (e) => {
      if (e.key === 'ArrowDown' || e.key === 'Enter' || e.key === ' ') { e.preventDefault(); if (!this.open) this.openMenu(); else this.opts[0]?.focus(); }
    });
    this.opts.forEach((btn, i) => {
      btn.addEventListener('click', () => this.pick(btn.dataset.v, i));
      btn.addEventListener('keydown', (e) => {
        if (e.key === 'ArrowDown') { e.preventDefault(); this.opts[(i + 1) % this.opts.length].focus(); }
        else if (e.key === 'ArrowUp') { e.preventDefault(); this.opts[(i - 1 + this.opts.length) % this.opts.length].focus(); }
        else if (e.key === 'Escape') { e.preventDefault(); this.close(true); this.trig.focus(); }
      });
    });
  }

  syncUI() {
    if (!this.opts) return;
    const found = this._opts.find((o) => o.v === this._val);
    this.lbl.textContent = found ? found.t : (this.getAttribute('placeholder') || 'Choose model');
    this.opts.forEach((b) => b.setAttribute('aria-selected', String(b.dataset.v === this._val)));
    this.internals?.setFormValue(this._val);
  }

  // Beat 2 & 3: Katana Seam-Slash (シュパッ!) → Smear-Frame Cascade (パタパタ)
  openMenu() {
    const n = ++this.seq;
    this.open = true;
    this.sel.classList.add('open');
    this.trig.setAttribute('aria-expanded', 'true');
    this.tsq.s.x = 0.72; this.tsq.pop.x = 1.1;

    const c = at(this.trig);
    // Beat 2: Dual-arc Katana Seam-Slash (hot-pink belly crescent + wide sweeping white+lavender+pink blade arc + splinters + シュパッ!)
    seamSlash(c.x, c.y + c.h / 2, c.w, { life: 0.135 });
    shards(c.x - c.w * 0.42, c.y + c.h / 2 + 24, { n: 4, speed: 145, size: 5.2, dir: -2.4, arc: 1.3, life: 0.16 });
    shards(c.x + c.w * 0.48, c.y + c.h / 2 - 4,  { n: 4, speed: 155, size: 5.2, dir: -0.5, arc: 1.3, life: 0.16 });
    sfx('shupa', c.x + c.w * 0.20, c.y + c.h / 2 + 54, { size: 114, rot: -0.14, life: 0.135 });

    // Beat 3: Staggered smear cascade 140ms after the seam slice (clean handoff with zero slash overlap!)
    later(140, () => {
      if (n !== this.seq || !this.open) return;
      this.menu.classList.remove('closed');
      this.menuSc.x = 0.62; this.menuSc.to = 1;
      const mc = at(this.menu);
      puff(mc.x - mc.w / 2 - 18, mc.y - mc.h / 2 - 10, { size: 10, n: 4, vx: -18, vy: -14, life: 0.34 });
      puff(mc.x + mc.w / 2 + 16, mc.y - mc.h / 2 - 10, { size: 8.5, n: 3, vx: 18, vy: -14, life: 0.34 });
      sfx('patapata', mc.x + mc.w / 2 + 54, mc.y + 4, { size: 98, rot: 0.08, life: 0.34, ...hollow() });
      this.rowSprings.forEach((sp, i) => {
        sp.x = -54; sp.v = 0; sp.to = 0;
        later(i * 42, () => {
          if (n !== this.seq || !this.open) return;
          sp.v = 780;
          const rb = at(this.opts[i]);
          lines(rb.x, rb.y - 16, { n: 7, dir: Math.PI / 2, len: 42, spread: rb.w * 0.48, life: 0.19 });
          if (i === this.opts.length - 1) {
            later(55, () => {
              const b = at(this.menu);
              puff(b.x - b.w / 2 - 10, b.y + b.h / 2 + 4, { size: 11, n: 4, vx: -20, vy: 8, life: 0.36 });
              puff(b.x + b.w / 2 + 10, b.y + b.h / 2 + 4, { size: 11, n: 4, vx:  20, vy: 8, life: 0.36 });
            });
          }
        });
      });
    });
  }

  pick(val, idx) {
    const n = ++this.seq;
    this._val = val;
    this.syncUI();
    const rb = at(this.opts[idx]);
    ticks(rb.x + rb.w / 2 + 10, rb.y, { dir: 0, n: 3, r: 4, len: 15, fan: 0.48, life: 0.42 });
    this.emit('change', { value: val });
    later(190, () => { if (n === this.seq) this.close(true); });
  }

  // Beat 4: Smoke-ring snap shut (パチン!)
  close(withFx = true) {
    if (!this.open) return;
    this.open = false;
    this.sel.classList.remove('open');
    this.trig.setAttribute('aria-expanded', 'false');
    if (withFx) {
      const c = at(this.menu), tc = at(this.trig);
      ring(c.x, c.y, { rx: c.w * 0.68, ry: 22, life: 0.44, w: 9 });
      donut(tc.x, tc.y + tc.h / 2 + 18, { r: 34, vx: 0, vy: 12, tilt: 0, life: 0.65 });
      sfx('pachin', tc.x + 12, tc.y + tc.h / 2 + 54, { size: 112, rot: -0.06, life: 0.78 });
      this.tsq.s.x = 0.8; this.tsq.pop.x = 1.1;
    }
    this.menu.classList.add('closed');
  }

  frame(dt) {
    this.tsq.step(dt);
    const ms = this.menuSc.step(dt);
    if (this.open && !this.menu.classList.contains('closed')) {
      this.menu.style.transform = Math.abs(ms - 1) < 0.002 ? '' : `scaleY(${ms.toFixed(3)})`;
      this.rowSprings.forEach((sp, i) => {
        const y = sp.step(dt), st = 1 + Math.min(0.45, Math.abs(sp.v) * 0.00055);
        this.opts[i].style.transform = Math.abs(y) < 0.2 && Math.abs(sp.v) < 2 ? '' : `translateY(${y.toFixed(1)}px) scale(${(1 / Math.sqrt(st)).toFixed(3)}, ${st.toFixed(3)})`;
      });
    }
  }
}
fx.define('sakuga-select', SakugaSelect);
}
component(window.SakugaFX);
})();
