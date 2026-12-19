// Sakuga AI Agent Status Pill: 5-state Sakuga power-up state machine:
// idle (Ready) → thinking (levitating pebbles + aura cloud + ゴゴゴゴ) → tool (Kutsuna lightning + バチッ!)
// → streaming (tilted dry-brush speed dashes + シュババ) → done (pink checkmark + 4-point sparkle + キラッ!)
(() => {
function component(fx) {
const { Spring, clamp, back, inn, rnd, later, at, add, P, puff, pebble, animeBolt, auraSwirl, lines, shards, kira, sfx, hollow } = fx;

const STATES = {
  idle:      { label: 'Ready',        dot: 'hollow' },
  thinking:  { label: 'Thinking...',  dot: 'lav' },
  tool:      { label: 'Running tool', dot: 'pink-sq' },
  streaming: { label: 'Writing...',   dot: 'none' },
  done:      { label: 'Done',         dot: 'check' },
};

class SakugaAgentStatus extends fx.Base {
  static observedAttributes = ['state'];
  static css = `
    :host { display: inline-block; }
    .box { display: flex; flex-direction: column; align-items: center; gap: 38px; }
    .pill { position: relative; display: inline-flex; align-items: center; justify-content: center; gap: 10px; min-width: 176px; height: 54px; padding: 0 24px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 999px; background: var(--sk-card); color: var(--sk-ink); font: 800 18px/1 -apple-system, "Segoe UI", system-ui, sans-serif; box-shadow: 5px 6px 0 var(--sk-soft); user-select: none; will-change: transform; }
    .ic { display: inline-flex; align-items: center; justify-content: center; width: 20px; height: 20px; flex: none; }
    .ic.hide { display: none; }
    .dot-h { width: 16px; height: 16px; border-radius: 50%; border: 2.8px solid var(--sk-ink); background: transparent; }
    .dot-l { width: 15px; height: 15px; border-radius: 50%; background: var(--sk-pri); }
    .dot-p { width: 15px; height: 15px; border-radius: 4px; background: var(--sk-acc); }
    .chk { width: 22px; height: 17px; fill: none; stroke: var(--sk-acc); stroke-width: 4.5; stroke-linecap: round; stroke-linejoin: round; }
    .nav { display: flex; flex-wrap: wrap; justify-content: center; gap: 6px; }
    .nav button { padding: 5px 10px; border: 2px solid var(--sk-ink); border-radius: 9px; background: var(--sk-card); color: var(--sk-ink); font: 700 12px/1.1 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: pointer; }
    .nav button[aria-pressed="true"] { background: var(--sk-ink); color: var(--sk-card); }
    .nav button.run { border-color: var(--sk-acc); color: var(--sk-acc); }
    .nav button.run:hover { background: var(--sk-acc); color: #fff; }
  `;

  get state() { return this._state || this.getAttribute('state') || 'idle'; }
  set state(v) { if (STATES[v]) this.setState(v); }
  attributeChangedCallback(name, _, v) { if (name === 'state' && this.pill && STATES[v] && v !== this._state) this.setState(v); }

  render() {
    return `<div class="box">
      <div class="pill" part="pill" role="status" aria-live="polite">
        <span class="ic"><span class="dot-h"></span></span>
        <span class="txt">Ready</span>
      </div>
      <div class="nav" part="controls">
        ${Object.keys(STATES).map((k) => `<button type="button" data-st="${k}" aria-pressed="${k === 'idle'}">${k}</button>`).join('')}
        <button type="button" class="run" data-run="1">Run turn ▶</button>
      </div>
    </div>`;
  }

  setup() {
    this.pill = this.$('.pill');
    this.ic = this.$('.ic');
    this.txt = this.$('.txt');
    this.back = this.backLayer();
    this.sy = new Spring(1, 440, 15);
    this.pop = new Spring(1, 320, 13);
    this.tilt = new Spring(0, 260, 12);
    this._state = 'idle';
    this.acc = 0;
    this.turnSeq = 0;
    this.sfxCd = 0;

    this.$$('.nav button[data-st]').forEach((b) => b.addEventListener('click', () => { this.turnSeq++; this.setState(b.dataset.st); }));
    this.$('[data-run]').addEventListener('click', () => this.runTurn());

    const init = this.getAttribute('state');
    if (init && STATES[init] && init !== 'idle') this.setState(init);
  }

  runTurn() {
    const seq = ++this.turnSeq;
    const plan = [
      [0,    'thinking'],
      [1550, 'tool'],
      [2800, 'streaming'],
      [4200, 'done'],
    ];
    for (const [ms, st] of plan) later(ms, () => { if (seq === this.turnSeq) this.setState(st); });
  }

  setState(st) {
    if (!STATES[st]) return;
    this._state = st;
    const cfg = STATES[st];
    this.txt.textContent = cfg.label;
    this.ic.classList.toggle('hide', cfg.dot === 'none');
    this.ic.innerHTML = cfg.dot === 'hollow' ? '<span class="dot-h"></span>'
      : cfg.dot === 'lav' ? '<span class="dot-l"></span>'
      : cfg.dot === 'pink-sq' ? '<span class="dot-p"></span>'
      : cfg.dot === 'check' ? '<svg class="chk" viewBox="0 0 22 17"><path d="M3 8.5l5.5 5.5L19 3"/></svg>'
      : '';
    this.$$('.nav button[data-st]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.st === st)));
    this.acc = 0;
    this.sfxCd = 0;

    const c = at(this.pill);
    if (st === 'idle') {
      this.tilt.to = 0; this.sy.to = 1;
    } else if (st === 'thinking') {
      this.tilt.to = 0; this.sy.x = 0.88; this.sy.to = 1;
      // 3D rocks & dust layered BOTH behind (this.back) AND in front (null) of the pill so it sits INSIDE the swirling aura!
      const backRocks = [
        [c.x - 56, c.y - 16, rnd(8.2, 10.0), -rnd(26, 36)], // peeks out from behind top-left border!
        [c.x + 50, c.y + 24, rnd(7.8, 9.4),  -rnd(16, 24)], // peeks out from behind bottom-right border!
        [c.x - 6,  c.y + 30, rnd(7.0, 8.6),  -rnd(22, 32)], // rises straight up behind the pill!
      ];
      for (const [px, py, sz, vy] of backRocks) pebble(px, py, { size: sz, vy, life: rnd(0.58, 0.72), drift: 6, layer: this.back });
      const frontRocks = [
        [c.x + 42, c.y - 23, rnd(8.6, 10.4), -rnd(14, 22), 5],  // overlaps IN FRONT of top-right pill border!
        [c.x - 42, c.y + 25, rnd(8.0, 9.6),  -rnd(2, 6),  10],  // overlaps IN FRONT of bottom-left pill border!
        [c.x - 16, c.y - 42, rnd(5.6, 7.0),  -rnd(18, 28), 6],  // floating high in front above pill
        [c.x - 98, c.y + 4,  rnd(6.4, 8.0),  -rnd(20, 32), 5],  // left flank
        [c.x + 102, c.y + 8, rnd(6.6, 8.2),  -rnd(20, 32), 5],  // right flank
      ];
      for (const [px, py, sz, vy, drift] of frontRocks) pebble(px, py, { size: sz, vy, life: rnd(0.54, 0.64), drift });

      // Iconic swirling curved ground power-up aura ring sweeping under the pill (matching concept-d Frame 2!)
      auraSwirl(c.x, c.y + 12, c.w * 0.54, { life: 0.72, layer: this.back });
      // Subtle foreground swirling curl hugging bottom-left & bottom-right rims (keeps text 100% readable!)
      puff(c.x - 66, c.y + 26, { size: 8.5, n: 3, vx: -18, vy: -2, life: 0.56 });
      puff(c.x + 66, c.y + 26, { size: 8.5, n: 3, vx:  18, vy: -2, life: 0.56 });

      // Crisp vertical rising lavender aura streaks behind & above the pill
      lines(c.x, c.y + 6,  { n: 7, dir: -Math.PI / 2, len: 64, spread: 88, life: 0.52, col: fx.P.shade, layer: this.back });
      lines(c.x, c.y - 44, { n: 5, dir: -Math.PI / 2, len: 34, spread: 78, life: 0.46, col: fx.P.shade });
      sfx('gogo', c.x + 6, c.y - 84, { size: 118, rot: -0.06, life: 0.64 });
    } else if (st === 'tool') {
      this.tilt.to = 0; this.tilt.x = -5; this.sy.x = 0.78; this.sy.to = 1; this.pop.x = 1.14; this.pop.to = 1;
      // Razor-sharp polygonal white+lavender anime lightning bolts shooting cleanly UP-RIGHT & DOWN-LEFT (matching concept-d Frame 3!)
      animeBolt(c.x + 12, c.y - 26, c.x + 88, c.y - 108, { width: 15, color: 'lav', life: 0.44 });
      animeBolt(c.x - 10, c.y + 26, c.x - 78, c.y + 94,  { width: 14, color: 'lav', life: 0.42 });
      // Bold hot-pink diagonal impact wedges flanking the bolt roots
      add(0.36, (k, t) => {
        const s = back(clamp(t / 0.06)) * (1 - inn(clamp((k - 0.5) / 0.5)));
        if (s < 0.08) return;
        const g = fx.g;
        for (const [ox, oy, ang, len, w] of [
          [-26, -32, -2.22, 34, 9.5], [-46, -24, -2.65, 22, 6.5],
          [ 68, -20, -0.52, 26, 7.5], [ 76, -10, -0.22, 18, 5.5],
          [ 30,  32,  0.92, 34, 9.5], [-60,  20,  2.65, 24, 6.8],
        ]) {
          const ca = Math.cos(ang), sa = Math.sin(ang), nx = -sa, ny = ca;
          const x0 = c.x + ox, y0 = c.y + oy, x1 = x0 + ca * len * s, y1 = y0 + sa * len * s;
          g.beginPath();
          g.moveTo(x0, y0); g.lineTo(x1 + nx * w * 0.5 * s, y1 + ny * w * 0.5 * s); g.lineTo(x1 - nx * w * 0.5 * s, y1 - ny * w * 0.5 * s);
          g.closePath(); g.fillStyle = P.accent; g.fill();
        }
      });
      sfx('bachi', c.x - 38, c.y - 68, { size: 116, rot: -0.14, life: 0.56 });
    } else if (st === 'streaming') {
      this.tilt.to = -9.5; this.sy.x = 0.9; this.sy.to = 1; this.pop.x = 1.08; this.pop.to = 1;
      lines(c.x - 108, c.y + 4, { n: 8, dir: -0.17, len: 64, spread: 26, life: 0.36 });
      lines(c.x - 8, c.y - 34, { n: 3, dir: -0.17, len: 74, spread: 8, life: 0.36 });
      lines(c.x - 8, c.y + 34, { n: 3, dir: -0.17, len: 74, spread: 8, life: 0.36 });
      shards(c.x - 96, c.y + 22, { n: 3, speed: 125, size: 5.5, dir: Math.PI - 0.18, arc: 0.62, grav: 36, life: 0.44 });
      // Crisp triple hot-pink streaming chevron arrows (>>>) neatly aligned above-right & below-right (matching concept-d Frame 4!)
      add(0.46, (k, t) => {
        const s = back(clamp(t / 0.08)) * (1 - inn(clamp((k - 0.55) / 0.45)));
        if (s < 0.08) return;
        const g = fx.g;
        g.save(); g.strokeStyle = P.accent; g.lineWidth = 3.2 * s; g.lineCap = 'round'; g.lineJoin = 'round';
        for (const [bx, by] of [[c.x + 56, c.y - 42], [c.x + 56, c.y + 32]]) {
          for (let q = 0; q < 3; q++) {
            const cx = bx + q * 16 + k * 14, cy = by - q * 2.5 - k * 2.4;
            g.beginPath(); g.moveTo(cx - 4 * s, cy - 5 * s); g.lineTo(cx + 3 * s, cy); g.lineTo(cx - 4 * s, cy + 5 * s); g.stroke();
          }
        }
        g.restore();
      });
      sfx('shubaba', c.x - 4, c.y - 72, { size: 122, rot: -0.15, life: 0.58 });
    } else if (st === 'done') {
      this.tilt.to = 0; this.sy.x = 0.78; this.sy.to = 1; this.pop.x = 1.14; this.pop.to = 1;
      puff(c.x - 58, c.y + 38, { size: 10.5, n: 4, vx: -12, vy: 6, life: 0.76, layer: this.back });
      later(60, () => puff(c.x - 82, c.y + 52, { size: 6.2, n: 3, vx: -10, vy: 8, life: 0.64, layer: this.back }));
      // Hero bold 4-point hot-pink sparkle with crisp outline right on the upper-right rim (matching concept-d Frame 5!)
      kira(c.x + 82, c.y - 20, { r: 28, life: 0.98 });
      later(55, () => kira(c.x + 48, c.y - 36, { r: 11, life: 0.74 }));
      sfx('kira', c.x - 6, c.y - 68, { size: 122, rot: -0.1, life: 0.88, ...hollow() });
    }
    this.emit('statechange', { state: st });
  }

  frame(dt) {
    const y = this.sy.step(dt), p = this.pop.step(dt), r = this.tilt.step(dt);
    const still = Math.abs(y - 1) < 0.001 && Math.abs(this.sy.v) < 0.01 && Math.abs(p - 1) < 0.001 && Math.abs(r) < 0.02;
    this.pill.style.transform = still ? '' : `rotate(${r.toFixed(2)}deg) scale(${((1 + (1 - y) * 0.24) * p).toFixed(3)}, ${(y * p).toFixed(3)})`;

    if (this._state === 'thinking') {
      this.acc += dt * 4.0;
      if (this.acc >= 1) {
        this.acc -= 1;
        const c = at(this.pill);
        const zone = Math.random();
        if (zone < 0.34) pebble(c.x + rnd(-72, 72), c.y - 24, { size: rnd(6.8, 9.6), vy: -rnd(16, 26), life: 0.58, drift: 7 });
        else if (zone < 0.62) pebble(c.x + rnd(-66, 66), c.y + 25, { size: rnd(6.4, 8.8), vy: -rnd(2, 6), life: 0.54, drift: 10 });
        else pebble(c.x + rnd(-72, 72), c.y + 32, { size: rnd(6.6, 9.2), vy: -rnd(28, 44), life: 0.64, drift: 6, layer: this.back });
        if (Math.random() < 0.55) {
          const frontDust = Math.random() < 0.5;
          const side = Math.random() < 0.5 ? -1 : 1;
          if (frontDust) puff(c.x + side * rnd(44, 72), c.y + rnd(22, 28), { size: rnd(6.5, 9.2), n: 3, vx: side * rnd(16, 26), vy: -2, life: 0.54 });
          else puff(c.x + rnd(-70, 70), c.y + rnd(18, 28), { size: rnd(9, 13), n: 4, vx: rnd(-22, 22), vy: -6, life: 0.66, layer: this.back });
        }
      }
    } else if (this._state === 'streaming') {
      this.acc += dt * 6.5;
      if (this.acc >= 1) {
        this.acc -= 1;
        const c = at(this.pill);
        lines(c.x - 104, c.y + rnd(-16, 20), { n: 2, dir: -0.17, len: rnd(42, 62), spread: 14, life: 0.28 });
        if (Math.random() < 0.4) shards(c.x - 58, c.y + 24, { n: 1, speed: 95, size: 4.5, dir: Math.PI - 0.2, arc: 0.5, grav: 30, life: 0.42 });
      }
    }
  }
}
fx.define('sakuga-agent-status', SakugaAgentStatus);
}
component(window.SakugaFX);
})();
