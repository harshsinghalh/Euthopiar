// Sakuga Combo-Slash Star Rating (<sakuga-star-rating>):
// empty (5 hollow outlined stars) → hover charge (lavender highlight + curved wind swoosh)
// → Z-slash chain (blazing hot-pink/white Z katana ribbon + 2-facet cel crystals + シャキン!)
// → 5-star nova (Gainax 4-point cross-nova star gleam off star 5 + billowing mini-clouds + pink micro-stars + キラァン!!)
// → rated (clean filled hot-pink stars + twin top-right sparkles)
(() => {
function component(fx) {
const { Spring, clamp, out, inn, later, at, add, P, zSlash, starNova, puff, shards, kira, sfx } = fx;

const STAR_D = 'M12 1.8l3.1 6.3 7 1-5 4.9 1.2 7L12 17.7 5.7 21l1.2-7-5-4.9 7-1z';

class SakugaStarRating extends fx.Base {
  static delegates = true;
  static observedAttributes = ['value'];
  static css = `
    :host { display: inline-block; }
    .pill { position: relative; display: inline-flex; align-items: center; gap: 4px; padding: 8px 14px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 999px; background: var(--sk-card); box-shadow: 5px 6px 0 var(--sk-soft); user-select: none; -webkit-user-select: none; will-change: transform; }
    .star { position: relative; width: 32px; height: 32px; padding: 2px; border: 0; background: transparent; cursor: pointer; touch-action: manipulation; display: inline-flex; align-items: center; justify-content: center; will-change: transform; }
    .star svg { width: 26px; height: 26px; overflow: visible; }
    .star path { fill: var(--sk-card); stroke: var(--sk-ink); stroke-width: 2.3; stroke-linejoin: round; transition: fill .08s; }
    .star.hov path { fill: var(--sk-soft); }
    .star.on path { fill: var(--sk-acc); }
  `;

  get value() { return this._val || 0; }
  set value(v) { this.rate(clamp(Math.round(+v || 0), 0, 5), false); }

  render() {
    return `<div class="pill" part="pill" role="radiogroup" aria-label="Star rating">
      ${[1, 2, 3, 4, 5].map((i) => `<button class="star" type="button" role="radio" data-i="${i}" aria-label="${i} star${i > 1 ? 's' : ''}" aria-checked="false"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="${STAR_D}"/></svg></button>`).join('')}
    </div>`;
  }

  setup() {
    this.pill = this.$('.pill');
    this.stars = this.$$('.star');
    this.back = this.backLayer();
    this._val = 0;
    this._hov = 0;
    this.seq = 0;
    this.sy = new Spring(1, 500, 15);
    this.pop = new Spring(1, 360, 13);
    this.starSc = this.stars.map(() => new Spring(1, 520, 13));

    this.stars.forEach((btn, idx) => {
      const i = idx + 1;
      btn.addEventListener('pointerenter', () => this.hover(i));
      btn.addEventListener('click', () => this.rate(i, true));
    });
    this.pill.addEventListener('pointerleave', () => this.hover(0));
  }

  sync() {
    this.stars.forEach((btn, idx) => {
      const i = idx + 1;
      const isOn = i <= this._val;
      const isHov = !isOn && i <= this._hov;
      btn.classList.toggle('on', isOn);
      btn.classList.toggle('hov', isHov);
      btn.setAttribute('aria-checked', String(i === this._val));
    });
  }

  // Beat 2: Hover charge — flat-lavender highlight + sweeping curved lavender wind swoosh arc under the pill!
  hover(n) {
    if (n === this._hov) return;
    this._hov = n;
    this.sync();
    if (n > 0) {
      const c = at(this.pill);
      this.starSc[n - 1].x = 1.22; this.starSc[n - 1].to = 1;
      add(0.22, (k) => {
        const head = out(clamp(k / 0.34)), tail = inn(clamp((k - 0.30) / 0.70));
        if (head - tail < 0.04) return;
        const g = fx.g, hw = c.w * 0.56;
        const p = new Path2D();
        p.moveTo(c.x - hw * 1.05, c.y + 4);
        p.bezierCurveTo(c.x - hw * 0.92, c.y + 52, c.x + hw * 0.45, c.y + 54, c.x + hw * 1.06, c.y + 2);
        p.bezierCurveTo(c.x + hw * 0.35, c.y + 38, c.x - hw * 0.72, c.y + 36, c.x - hw * 1.05, c.y + 4);
        p.closePath();
        g.save();
        g.fillStyle = P.shade; g.fill(p);
        g.strokeStyle = P.ink; g.lineWidth = 2.0 * (1 - tail * 0.8);
        g.beginPath(); g.moveTo(c.x - hw * 0.25, c.y + 44); g.quadraticCurveTo(c.x + hw * 0.48, c.y + 42, c.x + hw * 0.94, c.y + 16); g.stroke();
        g.restore();
      }, this.back);
    }
  }

  // Programmatic full 5-beat demo sequence (hover → Z-slash chain → 5-star nova → clean rated)
  simulateFiveStar() {
    const n = ++this.seq;
    this._val = 0; this._hov = 0; this.sync();
    this.hover(4);
    later(180, () => {
      if (n !== this.seq) return;
      this.rate(5, true, true);
    });
  }

  rate(val, withFx = true, fromDemo = false) {
    const n = fromDemo ? this.seq : ++this.seq;
    this._hov = 0;
    if (!withFx) { this._val = val; this.sync(); return; }

    const c = at(this.pill);
    // Beat 3: Z-SLASH CHAIN! Blazing hot-pink/white Z-shaped katana slash across stars + cel crystal splinters + シャキン!
    this.sy.x = 0.82; this.sy.to = 1;
    this.pop.x = 1.12; this.pop.to = 1;
    this.stars.forEach((_, idx) => { if (idx < val) { this.starSc[idx].x = 1.32; this.starSc[idx].to = 1; } });
    zSlash(c.x, c.y, c.w, c.h, { life: 0.20 });
    sfx('shakin', c.x + 2, c.y - 68, { size: 122, rot: -0.09, life: 0.20 });

    // Beat 4: STAMP + 5-STAR GAINAX CROSS-NOVA GLEAM!
    later(210, () => {
      if (n !== this.seq) return;
      this._val = val;
      this.sync();
      this.sy.x = 0.86; this.sy.to = 1;
      this.pop.x = 1.14; this.pop.to = 1;
      const tip = at(this.stars[Math.max(0, val - 1)]);
      if (val >= 5) {
        starNova(tip.x + 6, tip.y, { r: 84, life: 0.28 });
        puff(c.x - c.w * 0.44, c.y + 32, { size: 15, n: 4, vx: -26, vy: 10, life: 0.28 });
        puff(c.x - c.w * 0.42, c.y - 32, { size: 9,  n: 3, vx: -14, vy: -8, life: 0.26, layer: this.back });
        puff(c.x + c.w * 0.48, c.y - 34, { size: 14, n: 4, vx:  24, vy: -12, life: 0.28, layer: this.back });
        puff(c.x + c.w * 0.46, c.y + 32, { size: 9,  n: 3, vx:  18, vy:  8, life: 0.26 });
        shards(c.x, c.y + 24, { n: 4, speed: 125, size: 5.5, dir: Math.PI / 2, arc: 1.6, grav: 120, life: 0.28 });
        sfx('kiraan', c.x - 4, c.y - 72, { size: 132, rot: -0.08, life: 0.27 });
      } else {
        kira(tip.x + 12, tip.y - 16, { r: 24, life: 0.42 });
      }

      // Beat 5: CLEAN RATED! Settled crisp pill + twin delicate hot-pink sparkles at top-right!
      later(320, () => {
        if (n !== this.seq) return;
        const tr = at(this.pill, 1, 0);
        kira(tr.x - 4, tr.y - 14, { r: 14, life: 0.80 });
        later(55, () => kira(tr.x + 12, tr.y - 2, { r: 8.5, life: 0.65 }));
      });
    });

    this.emit('change', { value: val });
  }

  frame(dt) {
    const y = this.sy.step(dt), p = this.pop.step(dt);
    const still = Math.abs(y - 1) < 0.001 && Math.abs(this.sy.v) < 0.01 && Math.abs(p - 1) < 0.001;
    this.pill.style.transform = still ? '' : `scale(${((1 + (1 - y) * 0.2) * p).toFixed(3)}, ${(y * p).toFixed(3)})`;
    for (let i = 0; i < this.stars.length; i++) {
      const s = this.starSc[i].step(dt);
      this.stars[i].style.transform = Math.abs(s - 1) < 0.002 ? '' : `scale(${s.toFixed(3)})`;
    }
  }
}
fx.define('sakuga-star-rating', SakugaStarRating);
}
component(window.SakugaFX);
})();
