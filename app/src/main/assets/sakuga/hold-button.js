// Sakuga Power-Charge Hold-to-Confirm Button (<sakuga-hold-button>):
// idle ("Hold to deploy") → charging (lavender progress fill + inward suction lines + pulled 3D rocks + ギギギ...)
// → critical (95% tight squash + jagged hot-pink stress cracks + tension lines)
// → release shatter (inverted dark core + double-layer pink/lavender starburst + tilted 3D shockwave ring + 3D cubes & pink diamonds + twin Yoshinari plumes + ズバァン!!)
// → deployed (calm white "✓ Deployed" + twin pink sparkles)
(() => {
function component(fx) {
const { Spring, clamp, rnd, later, at, esc, suctionLines, inkBurst, ring, smokePlume, yutaponCubes, pebble, shards, ticks, kira, sfx } = fx;

class SakugaHoldButton extends fx.Base {
  static delegates = true;
  static observedAttributes = ['label', 'done-label'];
  static css = `
    :host { display: inline-block; }
    .wrap { position: relative; display: flex; flex-direction: column; align-items: center; gap: 12px; user-select: none; -webkit-user-select: none; }
    .btn { position: relative; min-width: 196px; height: 54px; padding: 0 24px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 16px; background: var(--sk-card); color: var(--sk-ink); box-shadow: 5px 6px 0 var(--sk-soft); overflow: hidden; cursor: pointer; touch-action: none; display: inline-flex; align-items: center; justify-content: center; gap: 8px; font: 800 16px/1 -apple-system, "Segoe UI", system-ui, sans-serif; will-change: transform; }
    .btn.inv { background: var(--sk-ink); color: var(--sk-card); }
    .fill { position: absolute; left: 0; top: 0; bottom: 0; width: 0%; background: var(--sk-soft); z-index: 0; pointer-events: none; }
    .btn.inv .fill { opacity: 0; }
    svg.cracks { position: absolute; inset: 0; width: 100%; height: 100%; z-index: 2; pointer-events: none; opacity: 0; }
    .btn.crit svg.cracks { opacity: 1; }
    svg.cracks path { fill: none; stroke: var(--sk-acc); stroke-width: 3.4; stroke-linecap: round; stroke-linejoin: round; }
    .lbl { position: relative; z-index: 3; display: inline-flex; align-items: center; gap: 8px; }
    .chk { display: none; width: 20px; height: 16px; fill: none; stroke: var(--sk-acc); stroke-width: 4.2; stroke-linecap: round; stroke-linejoin: round; }
    .btn.done .chk { display: block; }
    .tri { display: none; width: 16px; height: 16px; fill: var(--sk-soft); }
    .btn.inv .tri { display: block; }
    .btn.inv .txt, .btn.inv .chk { display: none; }
    .demo-btn { padding: 6px 12px; border: 2px solid var(--sk-ink); border-radius: 9px; background: var(--sk-card); color: var(--sk-ink); font: 700 12px/1 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: pointer; }
    .demo-btn:hover { background: #efeeff; }
  `;

  render() {
    const label = esc(this.getAttribute('label') || 'Hold to deploy');
    return `<div class="wrap">
      <button class="btn" part="button" type="button">
        <span class="fill" aria-hidden="true"></span>
        <svg class="cracks" viewBox="0 0 200 54" preserveAspectRatio="none" aria-hidden="true">
          <path d="M0 24 L26 20 L38 29 L56 19 M26 20 L42 0 M38 29 L30 54 M200 30 L170 25 L154 33 L138 22 M170 25 L156 0 M154 33 L166 54"/>
        </svg>
        <span class="lbl">
          <svg class="chk" viewBox="0 0 20 16" aria-hidden="true"><path d="M2.5 8.5l4.8 4.8L17.5 2.5"/></svg>
          <svg class="tri" viewBox="0 0 16 16" aria-hidden="true"><polygon points="2,3 14,3 8,14"/></svg>
          <span class="txt">${label}</span>
        </span>
      </button>
      <button class="demo-btn" type="button">Simulate full charge ▶</button>
    </div>`;
  }

  setup() {
    this.btn = this.$('.btn');
    this.fill = this.$('.fill');
    this.txt = this.$('.txt');
    this.back = this.backLayer();

    this.baseLabel = this.getAttribute('label') || 'Hold to deploy';
    this.doneLabel = this.getAttribute('done-label') || 'Deployed';
    this.holding = false;
    this.demoing = false;
    this.done = false;
    this.charge = 0; // 0..1
    this.seq = 0;
    this.acc = 0;
    this.sfxDone = { gigigi: false, crit: false };

    this.sy = new Spring(1, 520, 14);
    this.pop = new Spring(1, 340, 12);
    this.jit = 0;

    const startHold = (e) => {
      if (e.button && e.button !== 0) return;
      if (this.done) { this.reset(); return; }
      this.seq++;
      this.holding = true;
      this.demoing = false;
      this.sfxDone = { gigigi: false, crit: false };
      this.btn.setPointerCapture?.(e.pointerId);
    };
    const endHold = () => {
      if (!this.holding) return;
      this.holding = false;
      if (!this.done) {
        this.btn.classList.remove('crit');
        this.charge = 0;
        this.fill.style.width = '0%';
        this.txt.textContent = this.baseLabel;
      }
    };
    this.btn.addEventListener('pointerdown', startHold);
    this.btn.addEventListener('pointerup', endHold);
    this.btn.addEventListener('pointercancel', endHold);
    this.btn.addEventListener('keydown', (e) => {
      if ((e.key === ' ' || e.key === 'Enter') && !e.repeat) { e.preventDefault(); this.simulateCharge(); }
    });
    this.$('.demo-btn').addEventListener('click', () => this.simulateCharge());
  }

  reset() {
    this.seq++;
    this.holding = false;
    this.demoing = false;
    this.done = false;
    this.charge = 0;
    this.btn.classList.remove('done', 'inv', 'crit');
    this.fill.style.width = '0%';
    this.txt.textContent = this.baseLabel;
    this.sy.x = 0.9; this.sy.to = 1;
  }

  simulateCharge() {
    this.reset();
    const n = ++this.seq;
    this.demoing = true;
    this.sfxDone = { gigigi: false, crit: false };
    // Drive smoothly from 0% → 60% → 95% → 100% release over ~0.58s (matches 5-beat storyboard cleanly!)
    later(10, () => { if (n === this.seq) this.holding = true; });
  }

  triggerRelease() {
    const n = this.seq;
    this.holding = false;
    this.demoing = false;
    this.done = true;
    this.charge = 1;
    this.btn.classList.remove('crit');
    this.btn.classList.add('inv');
    this.sy.x = 0.68; this.sy.to = 1;
    this.pop.x = 1.24; this.pop.to = 1;

    const c = at(this.btn);
    // Beat 4: RELEASE SHATTER! Inverted dark core + huge double-layer pink/lavender starburst + tilted 3D shockwave ring + twin Yoshinari plumes + 3D cubes & pink crystal diamonds + ズバァン!!
    inkBurst(c.x, c.y, { r: 128, spikes: 14, life: 0.28, doubleLayer: true, layer: this.back });
    ring(c.x, c.y, { rx: 108, ry: 34, rot: -0.34, life: 0.28, w: 12 });
    smokePlume(c.x, c.y, { ang: -0.78, startR: 48, len: 108, headR: 26, life: 0.28 });
    smokePlume(c.x, c.y, { ang:  2.36, startR: 48, len: 108, headR: 26, life: 0.28 });
    yutaponCubes(c.x, c.y, { n: 6, speed: 245, size: 14.5, life: 0.30, grav: 220, spread: 34, focal: 175 });
    shards(c.x, c.y, { n: 6, speed: 240, size: 7.0, dir: 0, arc: fx.TAU, grav: 160, life: 0.28, col: fx.P.accent });
    sfx('zubaan', c.x + 2, c.y - 84, { size: 158, rot: -0.07, life: 0.28 });

    // Beat 5: DEPLOYED! Clean calm white button ("✓ Deployed") + twin hot-pink sparkles top-right & bottom-left!
    later(320, () => {
      if (n !== this.seq) return;
      this.btn.classList.remove('inv');
      this.btn.classList.add('done');
      this.fill.style.width = '0%';
      this.txt.textContent = this.doneLabel;
      this.sy.x = 1.12; this.sy.to = 1;
      const topR = at(this.btn, 1, 0), botL = at(this.btn, 0, 1);
      kira(topR.x + 12, topR.y - 6,  { r: 19, life: 0.85 });
      kira(topR.x - 10, topR.y - 24, { r: 10, life: 0.70 });
      kira(botL.x - 14, botL.y + 10, { r: 14, life: 0.80 });
      later(60, () => kira(botL.x + 10, botL.y + 22, { r: 8.5, life: 0.64 }));
    });

    this.emit('confirm');
  }

  frame(dt) {
    if (this.holding && !this.done) {
      const rate = this.demoing ? 1.85 : 1.05;
      this.charge = clamp(this.charge + dt * rate);
      const pct = Math.round(this.charge * 100);
      this.fill.style.width = `${pct}%`;
      this.txt.textContent = `${pct}%`;
      this.jit += dt * 48;

      const c = at(this.btn);
      if (this.charge >= 0.22 && !this.sfxDone.gigigi) {
        this.sfxDone.gigigi = true;
        suctionLines(c.x, c.y, c.w * 0.46, c.h * 0.46, { n: 18, len: 42, life: 0.20 });
        for (const [ox, oy] of [[-78, -42], [78, -46], [-72, 46], [80, 44]]) {
          pebble(c.x + ox, c.y + oy, { size: rnd(8.5, 11.5), vy: oy > 0 ? -38 : 34, drift: ox > 0 ? -36 : 36, life: 0.22 });
        }
        sfx('gigigi', c.x + 4, c.y - 62, { size: 112, rot: -0.06, life: 0.22 });
      }
      if (this.charge >= 0.74 && !this.sfxDone.crit) {
        this.sfxDone.crit = true;
        this.btn.classList.add('crit');
        this.sy.x = 0.84; this.sy.to = 0.88;
        ticks(c.x - c.w * 0.48, c.y - 28, { dir: -2.35, n: 2, r: 6, len: 18, life: 0.16 });
        ticks(c.x + c.w * 0.48, c.y - 28, { dir: -0.78, n: 2, r: 6, len: 18, life: 0.16 });
        ticks(c.x - c.w * 0.48, c.y + 28, { dir:  2.35, n: 2, r: 6, len: 18, life: 0.16 });
        ticks(c.x + c.w * 0.48, c.y + 28, { dir:  0.78, n: 2, r: 6, len: 18, life: 0.16 });
      }
      if (this.charge >= 1) this.triggerRelease();
    }

    const y = this.sy.step(dt), p = this.pop.step(dt);
    const vibX = this.holding ? Math.sin(this.jit) * (1.2 + this.charge * 2.8) : 0;
    const vibY = this.holding ? Math.cos(this.jit * 1.3) * (0.8 + this.charge * 1.8) : 0;
    const still = !this.holding && Math.abs(y - 1) < 0.001 && Math.abs(this.sy.v) < 0.01 && Math.abs(p - 1) < 0.001;
    this.btn.style.transform = still ? '' : `translate(${vibX.toFixed(1)}px, ${vibY.toFixed(1)}px) scale(${((1 + (1 - y) * 0.24) * p).toFixed(3)}, ${(y * p).toFixed(3)})`;
  }
}
fx.define('sakuga-hold-button', SakugaHoldButton);
}
component(window.SakugaFX);
})();
