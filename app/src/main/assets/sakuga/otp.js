// Sakuga Combo-Chain OTP Input: 4-hit escalating anime combo — stamp hits (カッ!) → box-to-box lightning link + 3D cubes (バチッ!)
// → 4th-digit full-row electric Kutsuna starburst finisher (ドン!) → verified badge & sparkles
(() => {
function component(fx) {
const { Spring, later, at, focusLines, animeBolt, inkBurst, yutaponCubes, puff, ticks, kira, sfx } = fx;

class SakugaOtp extends fx.Base {
  static delegates = true;
  static css = `
    :host { display: inline-block; }
    .wrap { position: relative; display: flex; flex-direction: column; align-items: center; gap: 16px; user-select: none; -webkit-user-select: none; }
    .row { position: relative; display: inline-flex; align-items: center; gap: 10px; }
    .cell { position: relative; width: 48px; height: 56px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 13px; background: var(--sk-card); box-shadow: 4px 5px 0 var(--sk-soft); display: flex; align-items: center; justify-content: center; will-change: transform; transition: background .14s; }
    .cell.hot { background: #e8e6ff; }
    .cell.done { background: #d5d1ff; }
    .cell input { width: 100%; height: 100%; border: 0; outline: 0; background: transparent; text-align: center; font: 900 24px/1 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-ink); caret-color: var(--sk-acc); }
    .badge { position: absolute; right: -12px; top: -12px; z-index: 6; width: 26px; height: 26px; border-radius: 50%; background: var(--sk-acc); border: 2.5px solid var(--sk-ink); display: flex; align-items: center; justify-content: center; pointer-events: none; opacity: 0; will-change: transform; }
    .badge.show { opacity: 1; }
    .badge svg { width: 14px; height: 14px; fill: none; stroke: #fff; stroke-width: 3.4; stroke-linecap: round; stroke-linejoin: round; }
    .demo-btn { padding: 6px 12px; border: 2px solid var(--sk-ink); border-radius: 9px; background: var(--sk-card); color: var(--sk-ink); font: 700 12px/1 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: pointer; }
    .demo-btn:hover { background: #efeeff; }
  `;

  render() {
    return `<div class="wrap">
      <div class="row" part="row">
        ${[0, 1, 2, 3].map((i) => `<div class="cell" data-i="${i}"><input type="text" inputmode="numeric" maxlength="1" autocomplete="one-time-code" aria-label="Digit ${i + 1}"></div>`).join('')}
        <span class="badge" aria-hidden="true"><svg viewBox="0 0 16 16"><path d="M3 8.5l3.2 3.2L13 4.5"/></svg></span>
      </div>
      <button class="demo-btn" type="button">Simulate 4-hit combo ▶</button>
    </div>`;
  }

  setup() {
    this.row = this.$('.row');
    this.cells = this.$$('.cell');
    this.inputs = this.$$('input');
    this.badge = this.$('.badge');
    this.back = this.backLayer();

    this.sy = this.cells.map(() => new Spring(1, 480, 13));
    this.pop = this.cells.map(() => new Spring(1, 340, 12));
    this.badgeSc = new Spring(0, 440, 12);
    this.seq = 0;

    this.inputs.forEach((inp, i) => {
      inp.addEventListener('input', () => {
        const ch = (inp.value || '').replace(/\D/g, '').slice(-1);
        inp.value = ch;
        if (ch) {
          this.hit(i);
          if (i < 3) this.inputs[i + 1].focus();
        } else {
          this.cells[i].classList.remove('hot', 'done');
          this.badge.classList.remove('show');
          this.badgeSc.to = 0;
        }
      });
      inp.addEventListener('keydown', (e) => {
        if (e.key === 'Backspace' && !inp.value && i > 0) this.inputs[i - 1].focus();
      });
      inp.addEventListener('paste', (e) => {
        const txt = (e.clipboardData?.getData('text') || '').replace(/\D/g, '').slice(0, 4);
        if (txt.length >= 2) {
          e.preventDefault();
          this.runDigits(txt.padEnd(4, '0').slice(0, 4));
        }
      });
    });

    this.$('.demo-btn').addEventListener('click', () => this.simulateCombo());
  }

  clearAll() {
    this.seq++;
    this.inputs.forEach((inp, i) => {
      inp.value = '';
      this.cells[i].classList.remove('hot', 'done');
    });
    this.badge.classList.remove('show');
    this.badgeSc.x = 0; this.badgeSc.to = 0;
  }

  simulateCombo() {
    this.runDigits('4720');
  }

  runDigits(code = '4720') {
    this.clearAll();
    const n = ++this.seq;
    [0, 1, 2, 3].forEach((i) => {
      later(i * 220, () => {
        if (n !== this.seq) return;
        this.inputs[i].value = code[i];
        this.hit(i);
      });
    });
  }

  hit(i) {
    const n = this.seq;
    const c = at(this.cells[i]);
    const filled = this.inputs.filter((x) => x.value).length;

    if (i === 0 || i === 1) {
      // Hits 1–2: Snappy stamp squash + radial manga speed lines + 4 diagonal lavender puffs + カッ! (matching concept-k Panel 2!)
      this.sy[i].x = 0.72; this.sy[i].to = 1;
      this.pop[i].x = 1.18; this.pop[i].to = 1;
      focusLines(c.x, c.y, { rx: 46, ry: 48, outer: 158, n: 26, life: 0.19, layer: this.back });
      puff(c.x - 32, c.y - 32, { size: 9.0, n: 3, vx: -18, vy: -14, life: 0.21 });
      puff(c.x + 32, c.y - 32, { size: 9.0, n: 3, vx:  18, vy: -14, life: 0.21 });
      puff(c.x - 32, c.y + 32, { size: 9.0, n: 3, vx: -18, vy:  12, life: 0.21 });
      puff(c.x + 32, c.y + 32, { size: 9.0, n: 3, vx:  18, vy:  12, life: 0.21 });
      if (i === 1) sfx('ka', c.x - 6, c.y - 62, { size: 96, rot: -0.08, life: 0.19 });
    } else if (i === 2) {
      // Hit 3 (COMBO HEAT!): Hot-pink zigzag lightning bolt across Box 2 → Box 3 + 3D cubes flying cleanly ABOVE & BELOW row + バチッ! (matching concept-k Panel 3!)
      this.cells[i].classList.add('hot');
      this.sy[i].x = 0.66; this.sy[i].to = 1;
      this.pop[i].x = 1.22; this.pop[i].to = 1;
      const prev = at(this.cells[1]);
      animeBolt(prev.x - 16, prev.y + 22, c.x + 18, c.y - 24, { width: 12, color: 'pink', life: 0.21 });
      yutaponCubes(c.x - 8, c.y - 44, { n: 3, speed: 155, size: 12.5, life: 0.22, grav: 210, spread: 34, dir: -1.55, arc: 1.4, focal: 180 });
      yutaponCubes(c.x - 8, c.y + 44, { n: 3, speed: 155, size: 12.5, life: 0.22, grav: 210, spread: 34, dir:  1.55, arc: 1.4, focal: 180 });
      ticks(c.x - 8, c.y - 34, { dir: -Math.PI / 2, n: 3, r: 8, len: 16, fan: 0.85, life: 0.20 });
      ticks(c.x - 8, c.y + 34, { dir:  Math.PI / 2, n: 3, r: 8, len: 16, fan: 0.85, life: 0.20 });
      sfx('bachi', (prev.x + c.x) * 0.5 + 4, c.y - 68, { size: 112, rot: -0.08, life: 0.20 });
    }

    // 4th-digit FINISHER! Layered double starburst (lavender outer + hot-pink inner) + full-row pink/white bolt + flanking 3D cubes + ドン! (matching concept-k Panel 4!)
    if (filled === 4) {
      const r = at(this.row);
      const first = at(this.cells[0]), last = at(this.cells[3]);
      this.cells.forEach((cell, q) => {
        this.sy[q].x = 0.68; this.sy[q].to = 1;
        this.pop[q].x = 1.18; this.pop[q].to = 1;
      });
      inkBurst(r.x, r.y, { r: 148, spikes: 14, life: 0.29, doubleLayer: true, layer: this.back });
      animeBolt(first.x - 24, first.y + 24, last.x + 24, last.y - 26, { width: 15, color: 'pink', life: 0.29 });
      yutaponCubes(r.x - 42, r.y - 54, { n: 3, speed: 190, size: 13.5, life: 0.30, grav: 220, spread: 36, dir: -2.05, arc: 1.1, focal: 180 });
      yutaponCubes(r.x + 48, r.y + 46, { n: 3, speed: 190, size: 13.5, life: 0.30, grav: 220, spread: 36, dir:  0.85, arc: 1.1, focal: 180 });
      sfx('don', r.x + 4, r.y - 78, { size: 152, rot: -0.07, life: 0.29 });

      // Beat 5: VERIFIED! Clean lavender locked row + hot-pink circular checkmark badge + 4 framing hot-pink sparkles (matching concept-k Panel 5!)
      later(360, () => {
        if (n !== this.seq) return;
        this.cells.forEach((cell) => { cell.classList.remove('hot'); cell.classList.add('done'); });
        this.badge.classList.add('show');
        this.badgeSc.x = 0.2; this.badgeSc.to = 1;
        kira(first.x - 14, first.y - 42, { r: 17, life: 0.85 });
        kira(last.x + 22,  last.y - 36,  { r: 12, life: 0.78 });
        kira(first.x - 18, first.y + 42, { r: 11, life: 0.76 });
        later(55, () => kira(last.x + 12, last.y + 44, { r: 15, life: 0.82 }));
      });
      const code = this.inputs.map((x) => x.value).join('');
      this.emit('complete', { code });
    }
  }

  frame(dt) {
    for (let i = 0; i < this.cells.length; i++) {
      const y = this.sy[i].step(dt), p = this.pop[i].step(dt);
      const still = Math.abs(y - 1) < 0.001 && Math.abs(this.sy[i].v) < 0.01 && Math.abs(p - 1) < 0.001;
      this.cells[i].style.transform = still ? '' : `scale(${((1 + (1 - y) * 0.24) * p).toFixed(3)}, ${(y * p).toFixed(3)})`;
    }
    const bs = Math.max(0, this.badgeSc.step(dt));
    if (this.badge.classList.contains('show')) this.badge.style.transform = `scale(${bs.toFixed(3)})`;
  }
}
fx.define('sakuga-otp', SakugaOtp);
}
component(window.SakugaFX);
})();
