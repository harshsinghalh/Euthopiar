// Sakuga Beam-Launch AI Prompt Composer: typing micro-pulses (カタカタ)
// → 3D compressed lavender piston squash + blazing 8-point hot-pink cross-flare & converging navy tension needles (ignition)
// → ↑ orb rockets straight up on tapered cel exhaust beam + 3D pedestal collar + wide 3D front/back shockwave ring + huge Yoshinari base clouds + blazing pink nose flames + flanking 3D perspective cubes (ドーン!!)
// → cleared input + graceful S-curve smoke wisp flowing into a wavy cel smoke ring
(() => {
function component(fx) {
const { Spring, later, at, esc, ignitionFlare, beamJet, smokeRingWisp, yutaponCubes, ticks, sfx } = fx;

class SakugaComposer extends fx.Base {
  static delegates = true;
  static observedAttributes = ['placeholder'];
  static css = `
    :host { display: inline-block; width: 276px; }
    .wrap { position: relative; display: flex; flex-direction: column; align-items: center; gap: 14px; user-select: none; -webkit-user-select: none; }
    .bar { position: relative; width: 100%; height: 52px; display: flex; align-items: center; gap: 8px; padding: 0 7px 0 16px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 999px; background: var(--sk-card); box-shadow: 5px 6px 0 var(--sk-soft); will-change: transform; }
    input { flex: 1; min-width: 0; border: 0; outline: 0; background: transparent; font: 700 14.5px/1.2 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-ink); }
    input::placeholder { color: var(--sk-dim); font-weight: 600; }
    .socket { position: relative; width: 38px; height: 38px; flex: none; border-radius: 50%; background: #efeeff; display: flex; align-items: center; justify-content: center; }
    .send { position: relative; z-index: 4; width: 38px; height: 38px; border: 0; border-radius: 50%; background: var(--sk-ink); color: var(--sk-card); display: inline-flex; align-items: center; justify-content: center; cursor: pointer; touch-action: manipulation; will-change: transform; transition: box-shadow .06s; }
    .send.ignite { box-shadow: 0 9px 0 #b8b3ff, 0 11.5px 0 var(--sk-ink); border: 2px solid var(--sk-ink); }
    .send.gone { opacity: 0; pointer-events: none; }
    .send svg { width: 18px; height: 18px; fill: none; stroke: currentColor; stroke-width: 3.1; stroke-linecap: round; stroke-linejoin: round; }
    .demo-btn { padding: 6px 12px; border: 2px solid var(--sk-ink); border-radius: 9px; background: var(--sk-card); color: var(--sk-ink); font: 700 12px/1 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: pointer; }
    .demo-btn:hover { background: #efeeff; }
  `;

  render() {
    const ph = esc(this.getAttribute('placeholder') || 'Ask anything...');
    return `<div class="wrap">
      <div class="bar" part="bar">
        <input part="input" type="text" placeholder="${ph}" aria-label="${ph}">
        <div class="socket">
          <button class="send" part="button" type="button" aria-label="Send prompt">
            <svg viewBox="0 0 20 20" aria-hidden="true"><path d="M10 15V5M5 9.5L10 4.5l5 5"/></svg>
          </button>
        </div>
      </div>
      <button class="demo-btn" type="button">Simulate beam send ↑</button>
    </div>`;
  }

  setup() {
    this.bar = this.$('.bar');
    this.inp = this.$('input');
    this.socket = this.$('.socket');
    this.sendBtn = this.$('.send');
    this.back = this.backLayer();

    this.barSy = new Spring(1, 520, 16);
    this.btnY = new Spring(0, 320, 14);
    this.btnSx = new Spring(1, 480, 14);
    this.btnSy = new Spring(1, 480, 14);
    this.btnSc = new Spring(1, 460, 15);
    this.launching = false;
    this.seq = 0;
    this.t = 0;
    this.typeSfxT = -9;

    this.inp.addEventListener('input', () => this.onType());
    this.inp.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') { e.preventDefault(); this.send(); }
    });
    this.sendBtn.addEventListener('click', () => this.send());
    this.$('.demo-btn').addEventListener('click', () => this.simulateSend());
  }

  onType() {
    this.barSy.x = 0.94; this.barSy.to = 1;
    this.btnSc.x = 1.10; this.btnSc.to = 1;
    const s = at(this.sendBtn);
    ticks(s.x + 20, s.y - 14, { dir: -0.65, n: 2, r: 5, len: 11, fan: 0.5, life: 0.24, col: fx.P.shade });
    ticks(s.x + 18, s.y + 18, { dir:  0.75, n: 2, r: 5, len: 11, fan: 0.5, life: 0.24, col: fx.P.shade });
    if (this.t - this.typeSfxT > 0.75) {
      this.typeSfxT = this.t;
      const b = at(this.bar);
      sfx('katakata', b.x - 14, b.y - 50, { size: 80, rot: -0.07, life: 0.17 });
    }
  }

  simulateSend() {
    const n = ++this.seq;
    this.inp.value = 'Build v2 FX';
    this.onType();
    later(180, () => {
      if (n !== this.seq) return;
      this.send(true);
    });
  }

  send(fromDemo = false) {
    const n = fromDemo ? this.seq : ++this.seq;
    const text = this.inp.value.trim() || 'Build v2 FX';
    if (!this.inp.value.trim()) this.inp.value = text;
    this.launching = true;

    const s = at(this.socket);
    // Beat 3: IGNITION CHARGE — compress send button into 3D squashed lavender-piston disc + massive canvas 8-point hot-pink cross-flare & 14 converging navy tension needles!
    this.sendBtn.classList.add('ignite');
    this.btnY.x = 4; this.btnY.to = 4;
    this.btnSx.x = 1.24; this.btnSx.to = 1.22;
    this.btnSy.x = 0.64; this.btnSy.to = 0.68;
    this.barSy.x = 0.90; this.barSy.to = 1;
    ignitionFlare(s.x, s.y + 2, { r: 80, life: 0.20 });

    // Beat 4: BEAM LAUNCH! Massive symmetrical Yoshinari base clouds + 3D launch pedestal + tapered cel exhaust beam + front/back 3D shockwave ring + blazing pink nose flames + crisp ↑ orb + flanking 3D cubes + ドーン!!
    later(135, () => {
      if (n !== this.seq) return;
      this.sendBtn.classList.remove('ignite');
      this.sendBtn.classList.add('gone');
      this.barSy.x = 0.84; this.barSy.to = 1;

      beamJet(s.x, s.y, { height: 146, width: 34, life: 0.45, drawOrb: true });
      // Crisp 3D perspective cel cubes strictly flanking LEFT & RIGHT of the beam, spread nicely across upper & lower flanks!
      yutaponCubes(s.x - 58, s.y - 72, { n: 3, speed: 165, size: 12.5, life: 0.54, grav: 140, spread: 34, dir: -2.55, arc: 1.45, focal: 165 });
      yutaponCubes(s.x + 58, s.y - 72, { n: 3, speed: 165, size: 12.5, life: 0.54, grav: 140, spread: 34, dir: -0.59, arc: 1.45, focal: 165 });
      sfx('doon', s.x - 2, s.y - 218, { size: 144, rot: -0.05, life: 0.46 });
    });

    // Beat 5: CLEARED! Reset input, pop ↑ button cleanly back into socket, release single graceful S-tail cel smoke ring wisp!
    later(610, () => {
      if (n !== this.seq) return;
      this.inp.value = '';
      this.launching = false;
      this.sendBtn.classList.remove('gone', 'ignite');
      this.btnY.x = 0; this.btnY.v = 0; this.btnY.to = 0;
      this.btnSx.x = 1; this.btnSx.to = 1;
      this.btnSy.x = 1; this.btnSy.to = 1;
      this.btnSc.x = 0.46; this.btnSc.to = 1;
      smokeRingWisp(s.x, s.y - 12, { r: 30, life: 0.96 });
    });

    this.emit('send', { text });
  }

  frame(dt) {
    this.t += dt;
    const by = this.barSy.step(dt);
    const ty = this.btnY.step(dt), bsx = this.btnSx.step(dt), bsy = this.btnSy.step(dt), bsc = this.btnSc.step(dt);
    const barStill = Math.abs(by - 1) < 0.001 && Math.abs(this.barSy.v) < 0.01;
    this.bar.style.transform = barStill ? '' : `scale(${(1 + (1 - by) * 0.14).toFixed(3)}, ${by.toFixed(3)})`;
    const btnStill = Math.abs(ty) < 0.2 && Math.abs(bsx - 1) < 0.002 && Math.abs(bsy - 1) < 0.002 && Math.abs(bsc - 1) < 0.002;
    this.sendBtn.style.transform = btnStill ? '' : `translateY(${ty.toFixed(1)}px) scale(${(bsx * bsc).toFixed(3)}, ${(bsy * bsc).toFixed(3)})`;
  }
}
fx.define('sakuga-composer', SakugaComposer);
}
component(window.SakugaFX);
})();
