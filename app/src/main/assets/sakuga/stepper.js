// Sakuga Kinetic Stepper: pressing − or + squashes the cap with pink wedges & bezel dust,
// and launches the digit vertically on crisp multi-image key-animation afterimage echoes + カチャッ!
(() => {
function component(fx) {
const { Spring, clamp, back, inn, at, esc, add, P, afterimageRoll, puff, sfx } = fx;

class SakugaStepper extends fx.Base {
  static delegates = true;
  static formAssociated = true;
  static observedAttributes = ['value', 'min', 'max'];
  static css = `
    :host { display: inline-block; }
    .pill { position: relative; display: inline-flex; align-items: center; gap: 6px; padding: 6px 8px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 999px; background: var(--sk-card); color: var(--sk-ink); box-shadow: 5px 6px 0 var(--sk-soft); user-select: none; -webkit-user-select: none; will-change: transform; }
    .cap { position: relative; width: 42px; height: 42px; border: 0; border-radius: 50%; background: transparent; color: var(--sk-ink); font: 900 24px/1 -apple-system, "Segoe UI", system-ui, sans-serif; display: flex; align-items: center; justify-content: center; cursor: pointer; touch-action: manipulation; will-change: transform; transition: background .12s; }
    .cap:hover { background: #efeeff; }
    .cap.hit { background: var(--sk-soft); }
    .cap:disabled { opacity: .35; cursor: not-allowed; }
    .readout { display: inline-flex; align-items: center; justify-content: center; gap: 6px; min-width: 78px; font: 900 26px/1 -apple-system, "Segoe UI", system-ui, sans-serif; font-variant-numeric: tabular-nums; color: var(--sk-ink); }
    .br { color: var(--sk-ink); font-weight: 800; opacity: .82; font-size: 23px; }
    .num { display: inline-block; min-width: 34px; text-align: center; will-change: transform; }
  `;

  get min() { return +(this.getAttribute('min') ?? 0); }
  get max() { return +(this.getAttribute('max') ?? 99); }
  get value() { return this._v ?? +(this.getAttribute('value') ?? 4); }
  set value(v) { this._v = clamp(Math.round(+v || 0), this.min, this.max); this.sync(); }

  render() {
    const v = String(this.value).padStart(2, '0');
    return `<div class="pill" part="stepper" role="spinbutton" tabindex="0" aria-valuemin="${this.min}" aria-valuemax="${this.max}" aria-valuenow="${this.value}">
      <button type="button" class="cap dec" aria-label="Decrease">−</button>
      <div class="readout"><span class="br">[</span><span class="num">${esc(v)}</span><span class="br">]</span></div>
      <button type="button" class="cap inc" aria-label="Increase">+</button>
    </div>`;
  }

  setup() {
    this.pill = this.$('.pill');
    this.bDec = this.$('.dec');
    this.bInc = this.$('.inc');
    this.numEl = this.$('.num');
    this._v = +(this.getAttribute('value') ?? 4);
    this.ps = new Spring(1, 480, 16);
    this.ptilt = new Spring(0, 300, 12);
    this.ny = new Spring(0, 520, 18);
    this.sync();

    this.bDec.addEventListener('click', () => this.step(-1));
    this.bInc.addEventListener('click', () => this.step(1));
    this.pill.addEventListener('keydown', (e) => {
      if (e.key === 'ArrowUp' || e.key === 'ArrowRight') { e.preventDefault(); this.step(1); }
      else if (e.key === 'ArrowDown' || e.key === 'ArrowLeft') { e.preventDefault(); this.step(-1); }
    });
  }

  sync() {
    if (!this.numEl) return;
    const s = String(this._v).padStart(2, '0');
    this.numEl.textContent = s;
    this.pill.setAttribute('aria-valuenow', String(this._v));
    this.bDec.disabled = this._v <= this.min;
    this.bInc.disabled = this._v >= this.max;
    this.internals?.setFormValue(String(this._v));
  }

  step(delta) {
    const prev = this._v;
    const next = clamp(prev + delta, this.min, this.max);
    if (next === prev) {
      this.ptilt.x = delta * 5; this.ptilt.to = 0;
      return;
    }
    this._v = next;
    this.sync();

    const btn = delta > 0 ? this.bInc : this.bDec;
    btn.classList.add('hit');
    fx.later(160, () => btn.classList.remove('hit'));

    // Pill squash & tilt kick
    this.ps.x = 0.84; this.ps.to = 1;
    this.ptilt.x = delta * 3.8; this.ptilt.to = 0;
    this.ny.x = delta > 0 ? 14 : -14; this.ny.to = 0;

    const nc = at(this.numEl), bc = at(btn);
    const prevTxt = String(prev).padStart(2, '0'), nextTxt = String(next).padStart(2, '0');
    const dir = delta > 0 ? -1 : 1; // + launches upward, - launches downward!

    afterimageRoll(nc.x, nc.y - 12, prevTxt, nextTxt, { dir, dist: 96, life: 0.48 });
    // Bold sculpted hot-pink impact wedges radiating off the pressed +/- cap (matching concept-f right panel!)
    add(0.32, (k, t) => {
      const s = back(clamp(t / 0.06)) * (1 - inn(clamp((k - 0.48) / 0.52)));
      if (s < 0.08) return;
      const g = fx.g;
      const specs = delta > 0
        ? [[-1.02, 16, 42, 11], [-0.42, 16, 28, 8.5], [0.95, 16, 32, 9.5]]
        : [[-2.12, 16, 42, 11], [-2.72, 16, 28, 8.5], [2.19, 16, 32, 9.5]];
      for (const [ang, r0, len, w] of specs) {
        const ca = Math.cos(ang), sa = Math.sin(ang), nx = -sa, ny = ca;
        const x0 = bc.x + ca * r0, y0 = bc.y + sa * r0;
        const x1 = x0 + ca * len * s, y1 = y0 + sa * len * s;
        g.beginPath();
        g.moveTo(x0, y0); g.lineTo(x1 + nx * w * 0.5 * s, y1 + ny * w * 0.5 * s); g.lineTo(x1 - nx * w * 0.5 * s, y1 - ny * w * 0.5 * s);
        g.closePath(); g.fillStyle = P.accent; g.fill();
      }
    });
    puff(bc.x + delta * 26, bc.y + 16, { size: 7.0, n: 3, vx: delta * 18, vy: 8, life: 0.36 });
    sfx('kacha', nc.x + delta * 82, nc.y + dir * 48, { size: 96, rot: delta > 0 ? 0.14 : -0.14, life: 0.44 });
    this.emit('change', { value: next, prev });
  }

  frame(dt) {
    const s = this.ps.step(dt), r = this.ptilt.step(dt), ny = this.ny.step(dt);
    const still = Math.abs(s - 1) < 0.001 && Math.abs(this.ps.v) < 0.01 && Math.abs(r) < 0.02;
    this.pill.style.transform = still ? '' : `rotate(${r.toFixed(2)}deg) scale(${(1 + (1 - s) * 0.24).toFixed(3)}, ${s.toFixed(3)})`;
    this.numEl.style.transform = Math.abs(ny) < 0.2 && Math.abs(this.ny.v) < 1 ? '' : `translateY(${ny.toFixed(1)}px)`;
  }
}
fx.define('sakuga-stepper', SakugaStepper);
}
component(window.SakugaFX);
})();
