// Sakuga Swipe Card Deck: flicking a card sends the REAL outgoing card whipping off-axis with rounded leading corners,
// while Nakamura-style razor-tapered dry-brush smear wisps & curling two-tone wind ribbons trail cleanly behind it (+ ヒュン!).
(() => {
function component(fx) {
const { Spring, clamp, later, at, esc, dryBrushFangs, windRibbon, lines, ticks, wob, puff, sfx } = fx;

const CARDS = [
  { num: 'Card 01', tag: 'Impact Frame',   note: 'Drag or flick left / right' },
  { num: 'Card 02', tag: 'Yutapon Cubes',  note: 'Projected 3D cel rubble' },
  { num: 'Card 03', tag: 'Kutsuna Bolt',   note: 'Branching lightning on twos' },
  { num: 'Card 04', tag: 'Focus Cut-In',   note: 'Radial 集中線 speed wedges' },
];

class SakugaSwipeDeck extends fx.Base {
  static css = `
    :host { display: inline-block; width: 224px; }
    .wrap { display: flex; flex-direction: column; align-items: center; gap: 14px; user-select: none; -webkit-user-select: none; }
    .deck { position: relative; width: 210px; height: 158px; }
    .card { position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 6px; padding: 18px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 18px; background: var(--sk-card); color: var(--sk-ink); box-shadow: 5px 6px 0 var(--sk-soft); will-change: transform; }
    .card.back2 { transform: translate(0, 14px) scale(.92); z-index: 1; opacity: .95; }
    .card.back1 { transform: translate(0, 7px) scale(.96); z-index: 2; }
    .card.top { z-index: 3; cursor: grab; touch-action: none; }
    .card.top:active { cursor: grabbing; }
    .card.fly { z-index: 5; pointer-events: none; display: none; }
    .num { font: 900 22px/1.1 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-ink); }
    .tag { padding: 3px 10px; border: 2px solid var(--sk-ink); border-radius: 999px; background: var(--sk-soft); font: 800 11.5px/1.1 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-ink); }
    .note { margin-top: 4px; font: 600 12px/1.2 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-dim); text-align: center; }
    .btns { display: flex; gap: 8px; }
    .btns button { padding: 6px 13px; border: 2.2px solid var(--sk-ink); border-radius: 10px; background: var(--sk-card); color: var(--sk-ink); font: 800 12.5px/1 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: pointer; }
    .btns button:hover { background: #efeeff; }
  `;

  render() {
    return `<div class="wrap">
      <div class="deck" part="deck">
        <div class="card back2"></div>
        <div class="card back1"></div>
        <div class="card top" tabindex="0" role="button" aria-label="Swipe card"></div>
        <div class="card fly" aria-hidden="true"></div>
      </div>
      <div class="btns">
        <button type="button" data-dir="-1">← Flick left</button>
        <button type="button" data-dir="1">Flick right →</button>
      </div>
    </div>`;
  }

  setup() {
    this.cTop = this.$('.card.top');
    this.cB1 = this.$('.card.back1');
    this.cB2 = this.$('.card.back2');
    this.cFly = this.$('.card.fly');
    this.back = this.backLayer();
    this.idx = 0;
    this.x = new Spring(0, 340, 18);
    this.sc = new Spring(1, 380, 15);
    this.fly = null;
    this.dragging = false;
    this.lastX = 0;
    this.vx = 0;
    this.paintCards();

    let startX = 0;
    this.cTop.addEventListener('pointerdown', (e) => {
      this.dragging = true;
      startX = this.lastX = e.clientX;
      this.vx = 0;
      this.cTop.setPointerCapture(e.pointerId);
    });
    this.cTop.addEventListener('pointermove', (e) => {
      if (!this.dragging) return;
      const dx = e.clientX - startX;
      this.vx = e.clientX - this.lastX;
      this.lastX = e.clientX;
      this.x.x = this.x.to = dx;
      if (Math.abs(this.vx) > 9) {
        const c = at(this.cTop), dir = Math.sign(this.vx);
        lines(c.x - dir * c.w * 0.45, c.y, { n: 2, dir: dir > 0 ? Math.PI : 0, len: 52, spread: 42, life: 0.2 });
      }
    });
    const end = () => {
      if (!this.dragging) return;
      this.dragging = false;
      if (Math.abs(this.x.x) > 58 || Math.abs(this.vx) > 13) {
        this.flick(Math.sign(this.x.x || this.vx) || 1);
      } else {
        this.x.to = 0;
      }
    };
    this.cTop.addEventListener('pointerup', end);
    this.cTop.addEventListener('pointercancel', end);
    this.cTop.addEventListener('keydown', (e) => {
      if (e.key === 'ArrowRight') { e.preventDefault(); this.flick(1); }
      else if (e.key === 'ArrowLeft') { e.preventDefault(); this.flick(-1); }
    });
    this.$$('.btns button').forEach((b) => b.addEventListener('click', () => this.flick(+b.dataset.dir)));
  }

  paintCard(el, card) {
    el.innerHTML = `<div class="num">${esc(card.num)}</div><div class="tag">${esc(card.tag)}</div><div class="note">${esc(card.note)}</div>`;
  }
  paintCards() {
    this.paintCard(this.cTop, CARDS[this.idx % CARDS.length]);
    this.paintCard(this.cB1, CARDS[(this.idx + 1) % CARDS.length]);
    this.paintCard(this.cB2, CARDS[(this.idx + 2) % CARDS.length]);
  }

  flick(dir = 1) {
    const c = at(this.cTop);
    // Launch the ACTUAL outgoing card cleanly with rounded corners + stretch + skew, shrinking out cleanly (zero blunt cut-off!)
    this.paintCard(this.cFly, CARDS[this.idx % CARDS.length]);
    this.cFly.style.display = 'flex';
    this.fly = { t: 0, life: 0.24, dir, x0: this.x.x };

    // Jagged anime dry-brush smear fangs tearing cleanly off the exiting card's trailing edge (drawn visibly in foreground right behind the departing edge!) + twin curling wind ribbons + ヒュン!
    dryBrushFangs(c.x - dir * (c.w * 0.32), c.y, c.h * 0.92, { dir, len: 148, life: 0.24 });
    windRibbon(c.x + dir * (c.w * 0.34), c.y + 34, { len: 138, ang: dir > 0 ? -0.18 : Math.PI + 0.18, curl: dir, thick: 11, life: 0.34 });
    windRibbon(c.x - dir * (c.w * 0.56), c.y - 34, { len: 86, ang: dir > 0 ? 0.14 : Math.PI - 0.14, curl: -dir, thick: 8.5, life: 0.30, layer: this.back });
    ticks(c.x + dir * (c.w * 0.62), c.y - c.h * 0.44, { dir: dir > 0 ? -0.55 : -2.6, n: 3, r: 6, len: 14, life: 0.30 });
    ticks(c.x + dir * (c.w * 0.62), c.y + c.h * 0.44, { dir: dir > 0 ? 0.55 : 2.6, n: 2, r: 6, len: 12, life: 0.28 });
    sfx('hyun', c.x + dir * 20, c.y - c.h / 2 - 46, { size: 128, rot: dir > 0 ? -0.14 : 0.14, life: 0.38 });

    // Advance card cleanly and spring next card up with bounce overshoot
    this.idx = (this.idx + 1) % CARDS.length;
    this.paintCards();
    this.x.x = -dir * 22; this.x.v = dir * 190; this.x.to = 0;
    this.sc.x = 0.88; this.sc.v = 3.2; this.sc.to = 1;
    later(95, () => {
      const nc = at(this.cTop);
      wob(nc.x - nc.w / 2 - 10, nc.y, { dir: -1, r: 14, life: 0.35 });
      wob(nc.x + nc.w / 2 + 10, nc.y, { dir: 1, r: 14, life: 0.35 });
      puff(nc.x - dir * (nc.w * 0.42), nc.y + nc.h * 0.42, { size: 8, n: 3, vx: -dir * 18, vy: 8, life: 0.55 });
    });
    this.emit('swipe', { dir, index: this.idx, card: CARDS[this.idx] });
  }

  frame(dt) {
    const x = this.x.step(dt), s = this.sc.step(dt);
    const v = this.dragging ? this.vx * 18 : this.x.v;
    const stretch = 1 + Math.min(0.24, Math.abs(v) * 0.0004);
    const rot = clamp(x * 0.09, -15, 15);
    const still = !this.dragging && Math.abs(x) < 0.2 && Math.abs(this.x.v) < 1 && Math.abs(s - 1) < 0.002;
    this.cTop.style.transform = still ? '' : `translateX(${x.toFixed(1)}px) rotate(${rot.toFixed(2)}deg) scale(${(s * stretch).toFixed(3)}, ${(s / Math.sqrt(stretch)).toFixed(3)})`;

    if (this.fly) {
      this.fly.t += dt;
      const k = clamp(this.fly.t / this.fly.life);
      if (k >= 1) {
        this.fly = null;
        this.cFly.style.display = 'none';
      } else {
        const d = this.fly.dir;
        const p = fx.out(k);
        const shrink = 1 - fx.inn(clamp((k - 0.38) / 0.62));
        const fxX = this.fly.x0 + d * p * 165;
        const fxY = -Math.sin(p * Math.PI) * 14;
        const sx = (1.18 + p * 0.22) * shrink;
        const sy = Math.max(0.05, (0.92 - p * 0.34) * shrink);
        this.cFly.style.transform = `translate(${fxX.toFixed(1)}px, ${fxY.toFixed(1)}px) rotate(${(d * (6 + p * 8)).toFixed(1)}deg) skewX(${(-d * 14 * p).toFixed(1)}deg) scale(${sx.toFixed(3)}, ${sy.toFixed(3)})`;
      }
    }
  }
}
fx.define('sakuga-swipe-deck', SakugaSwipeDeck);
}
component(window.SakugaFX);
})();
