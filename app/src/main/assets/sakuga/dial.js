// Sakuga Overdrive Tachometer Dial (<sakuga-dial>):
// Escalating energy as you approach Overdrive — calm & rock-steady at low RPM, progressive needle vibration + crackling sparks/lightning/steam & filling redline arc as you climb through Turbo,
// erupting into a MASSIVE Overdrive Burst (double-layer starburst + 4 Yoshinari exhaust plumes + twin roaring flames + shockwave ring + 4 anime lightning bolts + 8 Yutapon 3D cubes + ドドド!!)
// with sustained fierce redline needle shake & live sparks at 2.0 · MAX! Works on BOTH direct gauge scrubbing AND preset buttons!
(() => {
function component(fx) {
const { Spring, clamp, later, at, animeBolt, dialBackfire, inkBurst, yutaponCubes, puff, lines, ticks, kira, sfx } = fx;

const MIN_ANG = -124, MAX_ANG = 124; // degrees from 12 o'clock (-124° lower-left → +124° lower-right)
const degToRad = (d) => ((d - 90) * Math.PI) / 180;
const arcD = (cx, cy, r, a0, a1) => {
  if (Math.abs(a1 - a0) < 1) return '';
  const r0 = degToRad(a0), r1 = degToRad(a1);
  const x0 = cx + Math.cos(r0) * r, y0 = cy + Math.sin(r0) * r;
  const x1 = cx + Math.cos(r1) * r, y1 = cy + Math.sin(r1) * r;
  const large = Math.abs(a1 - a0) > 180 ? 1 : 0;
  return `M${x0.toFixed(1)} ${y0.toFixed(1)} A${r} ${r} 0 ${large} ${a1 >= a0 ? 1 : 0} ${x1.toFixed(1)} ${y1.toFixed(1)}`;
};
const wedgeD = (cx, cy, r, a0, a1) => {
  if (Math.abs(a1 - a0) < 2) return '';
  const r0 = degToRad(a0), r1 = degToRad(a1);
  const x0 = cx + Math.cos(r0) * r, y0 = cy + Math.sin(r0) * r;
  const x1 = cx + Math.cos(r1) * r, y1 = cy + Math.sin(r1) * r;
  const large = Math.abs(a1 - a0) > 180 ? 1 : 0;
  return `M${cx} ${cy} L${x0.toFixed(1)} ${y0.toFixed(1)} A${r} ${r} 0 ${large} ${a1 >= a0 ? 1 : 0} ${x1.toFixed(1)} ${y1.toFixed(1)} Z`;
};

class SakugaDial extends fx.Base {
  static delegates = true;
  static observedAttributes = ['value'];
  static css = `
    :host { display: inline-block; width: 210px; }
    .wrap { position: relative; display: flex; flex-direction: column; align-items: center; gap: 10px; user-select: none; -webkit-user-select: none; }
    .gauge { position: relative; width: 176px; height: 148px; cursor: grab; touch-action: none; will-change: transform; }
    .gauge:active { cursor: grabbing; }
    svg.dial { width: 100%; height: 100%; overflow: visible; }
    .arc-sh { fill: none; stroke: var(--sk-soft); stroke-width: 11; stroke-linecap: round; }
    .arc-red { fill: none; stroke: var(--sk-acc); stroke-width: 14; stroke-linecap: butt; opacity: 0; transition: opacity .08s; }
    .arc-red.show { opacity: 1; }
    .arc-out { fill: none; stroke: var(--sk-ink); stroke-width: 3.4; stroke-linecap: round; }
    .ticks line { stroke: var(--sk-ink); stroke-linecap: round; }
    .smear-a { fill: #e3e0ff; opacity: 0; }
    .smear-b { fill: #c6c1ff; opacity: 0; }
    .smear-c { fill: #a49ef8; opacity: 0; }
    .smear-lines { fill: none; stroke: var(--sk-ink); stroke-width: 2.2; stroke-linecap: round; opacity: 0; }
    .shake-ghost { fill: #ff5fa8; opacity: 0; }
    .shake-lines { fill: none; stroke: var(--sk-ink); stroke-width: 2.0; stroke-linecap: round; opacity: 0; }
    .needle { fill: var(--sk-ink); }
    .hub { fill: var(--sk-ink); }
    .read { position: absolute; left: 0; right: 0; bottom: 16px; text-align: center; font: 900 15px/1 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-ink); pointer-events: none; transition: color .1s; }
    .read.hot { color: var(--sk-acc); }
    .presets { display: flex; gap: 6px; }
    .presets button { padding: 5px 10px; border: 2px solid var(--sk-ink); border-radius: 9px; background: var(--sk-card); color: var(--sk-ink); font: 700 11.5px/1 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: pointer; }
    .presets button:hover { background: #efeeff; }
    .presets button.hot { border-color: var(--sk-acc); color: var(--sk-acc); }
  `;

  get value() { return this._val ?? 0.4; }
  set value(v) { this.setValue(v, true); }

  render() {
    const cx = 88, cy = 88, R = 74;
    const tks = [];
    for (let i = 0; i <= 24; i++) {
      const a = MIN_ANG + (i / 24) * (MAX_ANG - MIN_ANG);
      const rad = degToRad(a);
      const major = i % 4 === 0;
      const r0 = R - (major ? 14 : 8), r1 = R - 2;
      tks.push(`<line x1="${(cx + Math.cos(rad) * r0).toFixed(1)}" y1="${(cy + Math.sin(rad) * r0).toFixed(1)}" x2="${(cx + Math.cos(rad) * r1).toFixed(1)}" y2="${(cy + Math.sin(rad) * r1).toFixed(1)}" stroke-width="${major ? 2.8 : 1.7}"/>`);
    }
    return `<div class="wrap">
      <div class="gauge" part="gauge" role="slider" tabindex="0" aria-valuemin="0" aria-valuemax="2" aria-valuenow="0.4" aria-label="Overdrive dial">
        <svg class="dial" viewBox="0 0 176 148" aria-hidden="true">
          <path class="arc-sh" d="${arcD(cx - 2, cy + 3, R + 2, MIN_ANG, -55)}"/>
          <circle cx="${cx}" cy="${cy}" r="${R}" fill="var(--sk-card)"/>
          <path class="arc-red" d=""/>
          <path class="smear-a" d=""/>
          <path class="smear-b" d=""/>
          <path class="smear-c" d=""/>
          <path class="smear-lines" d=""/>
          <path class="shake-lines" d=""/>
          <g class="ticks">${tks.join('')}</g>
          <path class="arc-out" d="${arcD(cx, cy, R, MIN_ANG, MAX_ANG)}"/>
          <g class="ptr-ghost" transform="translate(88 88) rotate(-74)">
            <polygon class="shake-ghost" points="-4,6 0,-60 4,6"/>
          </g>
          <g class="ptr" transform="translate(88 88) rotate(-74)">
            <polygon class="needle" points="-5,10 0,-60 5,10"/>
            <circle class="hub" cx="0" cy="0" r="9.5"/>
          </g>
        </svg>
        <div class="read">0.4 · Calm</div>
      </div>
      <div class="presets">
        <button type="button" data-v="0.4">Calm</button>
        <button type="button" data-v="1.8">Turbo</button>
        <button type="button" class="hot" data-demo="1">Overdrive ▶</button>
      </div>
    </div>`;
  }

  setup() {
    this.gauge = this.$('.gauge');
    this.ptr = this.$('.ptr');
    this.ptrGhost = this.$('.ptr-ghost');
    this.shakeGhost = this.$('.shake-ghost');
    this.shakeLines = this.$('.shake-lines');
    this.arcRed = this.$('.arc-red');
    this.smA = this.$('.smear-a');
    this.smB = this.$('.smear-b');
    this.smC = this.$('.smear-c');
    this.smL = this.$('.smear-lines');
    this.read = this.$('.read');
    this.back = this.backLayer();

    this._val = 0.4;
    this.seq = 0;
    this._t = 0;
    this._fxAcc = 0;
    this._burstShake = 0;
    this._burstCd = 0;
    this.ang = new Spring(this.valToAng(0.4), 260, 14);
    this.trailAng = this.ang.x;
    this.sy = new Spring(1, 520, 14);
    this.pop = new Spring(1, 360, 13);

    this.$$('[data-v]').forEach((b) => b.addEventListener('click', () => {
      this.seq++;
      this.setValue(+b.dataset.v, true);
    }));
    this.$('[data-demo]').addEventListener('click', () => this.simulateOverdrive());

    // Direct drag/click scrubbing right on the gauge with FULL live escalating FX & Overdrive burst!
    const fromPtr = (e) => {
      const r = this.gauge.getBoundingClientRect();
      const dx = e.clientX - (r.left + r.width * 0.5), dy = e.clientY - (r.top + r.height * 0.59);
      let deg = (Math.atan2(dy, dx) * 180) / Math.PI + 90;
      if (deg > 180) deg -= 360;
      const u = clamp((deg - MIN_ANG) / (MAX_ANG - MIN_ANG));
      return Math.round(u * 20) / 10;
    };
    let down = false;
    this.gauge.addEventListener('pointerdown', (e) => {
      down = true;
      this.seq++;
      try { this.gauge.setPointerCapture(e.pointerId); } catch {}
      this.setValue(fromPtr(e), true);
    });
    this.gauge.addEventListener('pointermove', (e) => {
      if (!down) return;
      const v = fromPtr(e);
      if (v !== this._val) this.setValue(v, true, true);
    });
    this.gauge.addEventListener('pointerup', () => { down = false; });
    this.gauge.addEventListener('pointercancel', () => { down = false; });
  }

  valToAng(v) { return MIN_ANG + (clamp(v, 0, 2) / 2) * (MAX_ANG - MIN_ANG); }

  tagFor(v) {
    if (v >= 1.95) return `${v.toFixed(1)} · MAX`;
    if (v >= 1.4)  return `${v.toFixed(1)} · Turbo`;
    if (v >= 1.0)  return `${v.toFixed(1)} · Rev`;
    return `${v.toFixed(1)} · Calm`;
  }

  updateRedArc(v) {
    if (v >= 1.95) {
      this.arcRed.setAttribute('d', arcD(88, 88, 67, MIN_ANG, MAX_ANG));
      this.arcRed.classList.add('show');
    } else if (v >= 1.05) {
      // Progressive hot-pink redline arc charging upward with the needle as you approach Overdrive!
      const tipA = Math.max(8, this.valToAng(v));
      this.arcRed.setAttribute('d', arcD(88, 88, 67, 0, tipA));
      this.arcRed.classList.add('show');
    } else {
      this.arcRed.classList.remove('show');
    }
    this.read.classList.toggle('hot', v >= 1.95);
  }

  // BIG OVERDRIVE BURST ANIMATION! Fires on both Overdrive ▶ AND manual drag all the way to 2.0 MAX!
  triggerOverdriveBurst() {
    const c = at(this.gauge);
    this.sy.x = 0.74; this.sy.to = 1;
    this.pop.x = 1.20; this.pop.to = 1;
    this._burstShake = 1.0;
    this._burstCd = 0.45;

    // 1. Massive double-layer lavender + hot-pink anime impact starburst behind the entire dial!
    inkBurst(c.x, c.y + 6, { r: 128, spikes: 16, life: 0.40, doubleLayer: true, layer: this.back });
    // 2. Upgraded big Overdrive backfire: 4 Yoshinari exhaust plumes + twin roaring hot-pink flames + shockwave ring + 4 radial lightning bolts!
    dialBackfire(c.x, c.y + 8, 74, { life: 0.44, big: true });
    // 3. Tumbling 3D Yutapon cubes erupting out across upper fan!
    yutaponCubes(c.x, c.y - 36, { n: 8, speed: 230, size: 12.2, life: 0.42, grav: 215, spread: 58, dir: -Math.PI / 2, arc: 2.1, focal: 175 });
    // 4. Radial speed bursts framing the dial rim!
    ticks(c.x, c.y + 6, { n: 10, r: 76, len: 24, fan: Math.PI * 1.4, dir: -Math.PI / 2, life: 0.30 });
    sfx('dododo', c.x + 2, c.y - 96, { size: 148, rot: -0.05, life: 0.36 });
  }

  setValue(v, withFx = true, scrubbing = false) {
    const next = clamp(Math.round(v * 10) / 10, 0, 2);
    const prev = this._val;
    this._val = next;
    this.ang.to = this.valToAng(next);
    this.read.textContent = this.tagFor(next);
    this.gauge.setAttribute('aria-valuenow', String(next));
    this.updateRedArc(next);

    if (withFx) {
      const c = at(this.gauge);
      const enteredMax = next >= 1.95 && (prev < 1.95 || !scrubbing);
      const enteredTurbo = next >= 1.4 && next < 1.95 && (prev < 1.4 || (!scrubbing && Math.abs(next - prev) >= 0.4));

      if (enteredMax && this._burstCd <= 0) {
        this.triggerOverdriveBurst();
      } else if (enteredTurbo) {
        this.sy.x = 0.90; this.sy.to = 1;
        animeBolt(c.x + 42, c.y - 42, c.x + 96, c.y - 102, { width: 14, color: 'pink', life: 0.24 });
        animeBolt(c.x + 56, c.y - 24, c.x + 106, c.y - 58, { width: 11, color: 'pink', life: 0.22 });
        lines(c.x + 64, c.y - 22, { n: 5, dir: -0.45, len: 38, spread: 34, life: 0.22 });
        sfx('buon', c.x - 16, c.y - 84, { size: 118, rot: -0.10, life: 0.22 });
      } else if (scrubbing && next > prev && next >= 1.0) {
        // Immediate tactile spark feedback as you scrub closer to Overdrive!
        const rad = degToRad(this.valToAng(next));
        const tx = c.x + Math.cos(rad) * 72, ty = c.y + 12 + Math.sin(rad) * 72;
        ticks(tx, ty, { n: 3, dir: rad, r: 4, len: 14 + (next - 1) * 10, fan: 0.85, life: 0.16 });
        if (next >= 1.6) {
          animeBolt(tx, ty, tx + Math.cos(rad) * 44, ty + Math.sin(rad) * 44, { width: 9.5, color: 'pink', life: 0.16 });
        }
      }
    }
    this.emit('change', { value: next });
  }

  // Full 5-beat Overdrive Sequence:
  // Calm → Whip Turn (smear fan + ビュン!) → Turbo Redline (climbing active needle shake + bolts + ブォン!!) → HUGE OVERDRIVE BURST (ドドド!!) → Sustained roaring Overdrive needle shake + sparks!
  simulateOverdrive() {
    const n = ++this.seq;
    this._burstCd = 0;
    this._burstShake = 0;
    this.setValue(0.4, false);
    this.ang.x = this.trailAng = this.valToAng(0.4);
    const c = at(this.gauge);

    // Beat 2: WHIP TURN! Sweeping needle + curved multi-frame flat-lavender smear fan + ビュン!
    later(20, () => {
      if (n !== this.seq) return;
      this._val = 1.3;
      this.ang.to = this.valToAng(1.3);
      this.ang.v = 1180;
      this.updateRedArc(1.3);
      this.read.textContent = '';
      sfx('byun', c.x + 4, c.y + 44, { size: 102, rot: -0.08, life: 0.17 });
    });

    // Beat 3: APPROACHING OVERDRIVE / REDLINE (1.8 · Turbo)! Active needle shake + hot-pink lightning bolts + ブォン!!
    later(205, () => {
      if (n !== this.seq) return;
      this.setValue(1.8, true);
    });

    // Beat 4: MASSIVE OVERDRIVE BURST (2.0 · MAX)! Double starburst + 4 plumes + roaring flames + shockwave + 4 bolts + 8 3D cubes + ドドド!!
    later(445, () => {
      if (n !== this.seq) return;
      this._burstCd = 0;
      this.setValue(2.0, true);
    });

    // Beat 5: OVERDRIVE ACTIVE! Needle keeps shaking fiercely at 2.0 · MAX with live crackling sparks + hot-pink glints!
    later(845, () => {
      if (n !== this.seq) return;
      kira(c.x + 74, c.y - 52, { r: 17, life: 0.85 });
      later(55, () => {
        if (n !== this.seq) return;
        kira(c.x + 92, c.y - 30, { r: 9.5, life: 0.72 });
      });
    });
  }

  // Emit progressive ambient sparks/bolts/steam scaled smoothly by proximity to Overdrive!
  emitHeatPulse(heat) {
    const r = this.gauge.getBoundingClientRect();
    if (r.width === 0 || r.bottom < 0 || r.top > window.innerHeight) return;
    const c = { x: r.left + r.width * 0.5, y: r.top + r.height * 0.59 };
    const rad = degToRad(this.ang.x);
    const tipX = c.x + Math.cos(rad) * 70, tipY = c.y + Math.sin(rad) * 70;

    if (heat >= 0.96) {
      // OVERDRIVE MAX: continuous crackling bolts, hot-pink spark bursts, & sizzling lower vent steam!
      const side = Math.random() < 0.5 ? -1 : 1;
      const bAng = -Math.PI * 0.5 + side * (0.45 + Math.random() * 0.95);
      const bx0 = c.x + Math.cos(bAng) * 68, by0 = c.y + Math.sin(bAng) * 68;
      animeBolt(bx0, by0, bx0 + Math.cos(bAng) * 44, by0 + Math.sin(bAng) * 44, { width: 10.5, color: Math.random() < 0.72 ? 'pink' : 'lav', life: 0.16 });
      ticks(tipX, tipY, { n: 3, dir: rad + (Math.random() - 0.5) * 0.6, r: 5, len: 18, fan: 0.9, life: 0.16 });
      puff(c.x + side * 68, c.y + 20, { size: 7.5, n: 2, vx: side * 42, vy: -18, life: 0.22, layer: this.back });
      if (Math.random() < 0.35) kira(c.x + side * (62 + Math.random() * 24), c.y - 36 - Math.random() * 28, { r: 10 + Math.random() * 5, life: 0.34 });
    } else if (heat >= 0.52) {
      // TURBO / APPROACHING OVERDRIVE (1.4 .. 1.9): crackling rim sparks, mini lightning, & speed lines!
      ticks(tipX, tipY, { n: 2 + (heat > 0.75 ? 1 : 0), dir: rad, r: 4, len: 14 + heat * 8, fan: 0.85, life: 0.16 });
      if (heat >= 0.68 || Math.random() < 0.55) {
        const bAng = rad + (Math.random() - 0.5) * 0.55;
        const bx0 = c.x + Math.cos(bAng) * 66, by0 = c.y + Math.sin(bAng) * 66;
        animeBolt(bx0, by0, bx0 + Math.cos(bAng) * (28 + heat * 20), by0 + Math.sin(bAng) * (28 + heat * 20), { width: 8.5 + heat * 2.5, color: 'pink', life: 0.15 });
      }
      if (Math.random() < 0.55) {
        const side = Math.random() < 0.5 ? -1 : 1;
        puff(c.x + side * 66, c.y + 22, { size: 6.5, n: 2, vx: side * 28, vy: -14, life: 0.20, layer: this.back });
      }
    } else {
      // WARMING UP / REVVING (0.95 .. 1.35): subtle energetic ticks & tiny steam puff
      ticks(tipX, tipY, { n: 2, dir: rad, r: 4, len: 11, fan: 0.7, life: 0.14 });
    }
  }

  frame(dt) {
    this._t += dt;
    if (this._burstCd > 0) this._burstCd = Math.max(0, this._burstCd - dt);
    if (this._burstShake > 0) this._burstShake = Math.max(0, this._burstShake - dt * 2.4);

    const a = this.ang.step(dt);
    const y = this.sy.step(dt), p = this.pop.step(dt);
    this.trailAng += (a - this.trailAng) * Math.min(1, dt * 11);
    const delta = a - this.trailAng;

    // Continuous escalating heat (0 at Calm <= 0.75 → 1.0 at Overdrive 2.0 MAX!)
    const heat = clamp((this._val - 0.75) / 1.25);
    let jitterDeg = 0;
    if (heat > 0.02 || this._burstShake > 0.01) {
      const freq = 34 + heat * 36;
      const amp = heat * heat * 6.8 + this._burstShake * 5.2;
      jitterDeg = (
        Math.sin(this._t * freq) * 0.55 +
        Math.sin(this._t * freq * 1.73 + 1.1) * 0.30 +
        Math.cos(this._t * freq * 2.41 + 2.3) * 0.15
      ) * amp;
    }

    const renderA = a + jitterDeg;
    this.ptr.setAttribute('transform', `translate(88 88) rotate(${renderA.toFixed(2)})`);

    // Crisp visual needle-shake echo & vibration arcs flanking the roaring needle as heat climbs!
    if (heat >= 0.36 || this._burstShake > 0.08) {
      const echoSpan = 4.5 + heat * 8.5 + this._burstShake * 5;
      const ghostA = a - jitterDeg * 1.15;
      this.ptrGhost.setAttribute('transform', `translate(88 88) rotate(${ghostA.toFixed(2)})`);
      this.shakeGhost.style.opacity = String(Math.min(0.42, 0.16 + heat * 0.24));
      this.shakeLines.setAttribute('d', `${arcD(88, 88, 56, renderA - echoSpan, renderA - 3.5)} ${arcD(88, 88, 56, renderA + 3.5, renderA + echoSpan)} ${arcD(88, 88, 84, renderA - echoSpan * 1.15, renderA + echoSpan * 1.15)}`);
      this.shakeLines.style.opacity = String(Math.min(1, 0.45 + heat * 0.55));
    } else {
      this.shakeGhost.style.opacity = '0';
      this.shakeLines.style.opacity = '0';
    }

    // Curved multi-frame lavender smear fan during fast needle sweeps
    if (Math.abs(delta) > 6) {
      const a0 = this.trailAng, a1 = a;
      this.smA.setAttribute('d', wedgeD(88, 88, 66, a0, a1));
      this.smB.setAttribute('d', wedgeD(88, 88, 66, a0 + delta * 0.35, a1));
      this.smC.setAttribute('d', wedgeD(88, 88, 66, a0 + delta * 0.68, a1));
      this.smL.setAttribute('d', `${arcD(88, 88, 84, a0 - 12, a1 + 8)} ${arcD(88, 88, 92, a0 + 18, a1 + 16)}`);
      this.smA.style.opacity = '1';
      this.smB.style.opacity = '1';
      this.smC.style.opacity = '1';
      this.smL.style.opacity = '1';
    } else {
      this.smA.style.opacity = '0';
      this.smB.style.opacity = '0';
      this.smC.style.opacity = '0';
      this.smL.style.opacity = '0';
    }

    // Escalating live ambient effects as dial gets closer to Overdrive (and roaring at 2.0 MAX!)
    if (heat >= 0.16 && document.visibilityState === 'visible') {
      const interval = heat >= 0.96 ? 0.13 : (0.42 - heat * 0.28);
      this._fxAcc += dt;
      if (this._fxAcc >= interval) {
        this._fxAcc = 0;
        this.emitHeatPulse(heat);
      }
    } else {
      this._fxAcc = 0;
    }

    // Engine micro-rumble + heavy Overdrive burst shake on the gauge body!
    const rumble = (heat > 0.48 ? (heat - 0.48) * 3.1 : 0) + this._burstShake * 7.0;
    const rx = rumble > 0.05 ? Math.sin(this._t * 62) * rumble : 0;
    const ry = rumble > 0.05 ? Math.cos(this._t * 79 + 0.7) * rumble * 0.85 : 0;
    const still = rumble < 0.05 && Math.abs(y - 1) < 0.001 && Math.abs(this.sy.v) < 0.01 && Math.abs(p - 1) < 0.001;
    this.gauge.style.transform = still
      ? ''
      : `translate(${rx.toFixed(1)}px, ${ry.toFixed(1)}px) scale(${((1 + (1 - y) * 0.22) * p).toFixed(3)}, ${(y * p).toFixed(3)})`;
  }
}
fx.define('sakuga-dial', SakugaDial);
}
component(window.SakugaFX);
})();
