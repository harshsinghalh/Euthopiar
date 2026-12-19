// Sakuga Ninja-Scroll Unfurl Popover (<sakuga-popover>):
// Continuous 60fps scroll animation — fluffy ninja smoke poof parts directly into the REAL DOM popover continuously unrolling behind a lockstep 3D spinning scroll roller + twin curling wind ribbons;
// closing continuously rolls the real popover UP from bottom to top into a thickening 3D cylinder that pops into a hollow O-ring smoke cloud (trigger button never blinks away!)
(() => {
function component(fx) {
const { Spring, clamp, back, inn, later, at, esc, add, P, puff, scrollUnfurl, scrollRollShut, kira, sfx } = fx;

class SakugaPopover extends fx.Base {
  static delegates = true;
  static observedAttributes = ['label'];
  static css = `
    :host { display: inline-block; width: 176px; }
    .wrap { position: relative; display: flex; flex-direction: column; align-items: center; user-select: none; -webkit-user-select: none; }
    .trig { position: relative; z-index: 4; display: inline-flex; align-items: center; gap: 8px; padding: 10px 18px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 999px; background: var(--sk-card); color: var(--sk-ink); font: 800 15px/1 -apple-system, "Segoe UI", system-ui, sans-serif; box-shadow: 4px 5px 0 var(--sk-soft); cursor: pointer; touch-action: manipulation; will-change: transform; }
    .pop { position: relative; z-index: 3; width: 164px; margin-top: 12px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 14px; background: var(--sk-card); box-shadow: 5px 6px 0 var(--sk-soft); padding: 6px 0; opacity: 0; pointer-events: none; will-change: clip-path, transform; }
    .pop.vis { opacity: 1; }
    .pop.ready { pointer-events: auto; }
    .pop::before { content: ''; position: absolute; left: 50%; top: -8px; width: 12px; height: 12px; margin-left: -6px; background: var(--sk-card); border-left: var(--sk-bw) solid var(--sk-ink); border-top: var(--sk-bw) solid var(--sk-ink); transform: rotate(45deg); }
    .item { position: relative; width: 100%; padding: 9px 14px; border: 0; background: transparent; color: var(--sk-ink); text-align: left; font: 700 14px/1.2 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: pointer; display: flex; align-items: center; justify-content: space-between; }
    .item:hover, .item.active { background: #e8e5ff; }
    .item:hover::before, .item.active::before { content: ''; position: absolute; left: 0; top: 3px; bottom: 3px; width: 4.5px; border-radius: 0 4px 4px 0; background: var(--sk-acc); }
  `;

  render() {
    const label = esc(this.getAttribute('label') || 'Actions');
    return `<div class="wrap">
      <button class="trig" part="trigger" type="button" aria-expanded="false"><span>${label}</span><span>▾</span></button>
      <div class="pop" part="popover" role="menu">
        <button class="item active" type="button" role="menuitem">Duplicate</button>
        <button class="item" type="button" role="menuitem">Share link</button>
        <button class="item" type="button" role="menuitem">Archive</button>
      </div>
    </div>`;
  }

  setup() {
    this.trig = this.$('.trig');
    this.pop = this.$('.pop');
    this.items = this.$$('.item');
    this.back = this.backLayer();
    this._open = false;
    this._p = 0;
    this.seq = 0;
    this.tsy = new Spring(1, 520, 16);

    this.trig.addEventListener('click', () => (this._open ? this.close() : this.open()));
    this.items.forEach((it) => {
      it.addEventListener('click', () => {
        this.items.forEach((x) => x.classList.remove('active'));
        it.classList.add('active');
        this.emit('action', { action: it.textContent.trim() });
        this.close();
      });
    });
  }

  setClip(p) {
    this._p = clamp(p);
    if (this._p >= 0.996) {
      this.pop.style.clipPath = '';
    } else if (this._p <= 0.008) {
      this.pop.style.clipPath = 'inset(0px -14px 100% -14px)';
    } else {
      const top = (-12 * clamp(this._p / 0.14)).toFixed(1);
      const botPct = ((1 - this._p) * 100).toFixed(2);
      const shReveal = (this._p > 0.84 ? ((this._p - 0.84) / 0.16) * 14 : 0).toFixed(1);
      this.pop.style.clipPath = `inset(${top}px -14px calc(${botPct}% - ${shReveal}px) -14px)`;
    }
  }

  open() {
    if (this._open) return;
    const n = ++this.seq;
    this._open = true;
    this.trig.setAttribute('aria-expanded', 'true');
    this.tsy.x = 0.86; this.tsy.to = 1;

    const t = at(this.trig);
    // Outward-parting ninja seam smoke puffs positioned cleanly below & outside the trigger flanks (never covering Actions or menu text!)
    puff(t.x - 56, t.y + 38, { size: 13, n: 4, vx: -62, vy: 8, life: 0.18 });
    puff(t.x + 56, t.y + 38, { size: 13, n: 4, vx:  62, vy: 8, life: 0.18 });
    add(0.16, (k, tm) => {
      const s = back(clamp(tm / 0.04)) * (1 - inn(clamp((k - 0.48) / 0.52)));
      if (s < 0.08) return;
      const g = fx.g;
      for (const [ox, oy, ang, len, w] of [
        [-64, -18, -2.35, 28, 9.5], [56, -20, -1.05, 30, 9.0],
        [68,  20,  0.18, 26, 8.5], [-64, 42,  2.55, 24, 7.5],
      ]) {
        const ca = Math.cos(ang), sa = Math.sin(ang), nx = -sa, ny = ca;
        const x0 = t.x + ox, y0 = t.y + oy, x1 = x0 + ca * len * s, y1 = y0 + sa * len * s;
        g.beginPath(); g.moveTo(x0, y0); g.lineTo(x1 + nx * w * 0.5 * s, y1 + ny * w * 0.5 * s); g.lineTo(x1 - nx * w * 0.5 * s, y1 - ny * w * 0.5 * s);
        g.closePath(); g.fillStyle = P.accent; g.fill();
      }
    });
    sfx('pon', t.x + 98, t.y - 16, { size: 74, rot: -0.10, life: 0.11 });

    // INSTANT continuous 60fps scroll unfurl: real DOM .pop unrolls smoothly from 0 → 1 in exact lockstep behind the spinning 3D scroll roller!
    this.pop.classList.add('vis');
    this.setClip(this._p);
    const pr = at(this.pop);
    const topY = pr.y - pr.h * 0.5;
    scrollUnfurl(pr.x, topY, pr.w, pr.h, {
      life: 0.34,
      startP: this._p,
      isAlive: () => n === this.seq,
      onStep: (p) => { if (n === this.seq) this.setClip(p); },
      onDone: () => {
        if (n !== this.seq || !this._open) return;
        this.setClip(1);
        this.pop.classList.add('ready');
        const tr = at(this.trig, 1, 0), bl = at(this.pop, 0, 1);
        kira(tr.x + 8, tr.y - 10, { r: 14, life: 0.30 });
        kira(bl.x - 10, bl.y + 6, { r: 11, life: 0.28 });
      },
    });
    later(125, () => {
      if (n !== this.seq || !this._open) return;
      sfx('shururu', pr.x, topY + pr.h + 36, { size: 96, rot: -0.06, life: 0.24 });
    });

    this.emit('toggle', { open: true });
  }

  close() {
    if (!this._open) return;
    const n = ++this.seq;
    this._open = false;
    this.trig.setAttribute('aria-expanded', 'false');
    this.pop.classList.remove('ready');
    this.tsy.x = 0.90; this.tsy.to = 1;

    const pr = at(this.pop);
    const topY = pr.y - pr.h * 0.5;
    // INSTANT continuous S-curve scroll roll-up: rolls real DOM .pop smoothly upward into thickening 3D cylinder that pops briskly into an expanding hollow O-ring cloud (trigger NEVER blinks!)
    scrollRollShut(pr.x, topY, pr.w, pr.h, {
      life: 0.40,
      startP: this._p,
      isAlive: () => n === this.seq,
      onStep: (p) => {
        if (n !== this.seq) return;
        this.setClip(p);
        if (p <= 0.015) this.pop.classList.remove('vis');
      },
      onDone: () => {
        if (n !== this.seq || this._open) return;
        this.setClip(0);
        this.pop.classList.remove('vis');
      },
    });
    later(150, () => {
      if (n !== this.seq) return;
      sfx('shu', pr.x, topY + 102, { size: 96, rot: -0.07, life: 0.24 });
    });

    this.emit('toggle', { open: false });
  }

  frame(dt) {
    const ty = this.tsy.step(dt);
    const tStill = Math.abs(ty - 1) < 0.001 && Math.abs(this.tsy.v) < 0.01;
    this.trig.style.transform = tStill ? '' : `scale(${(1 + (1 - ty) * 0.2).toFixed(3)}, ${ty.toFixed(3)})`;
  }
}
fx.define('sakuga-popover', SakugaPopover);
}
component(window.SakugaFX);
})();
