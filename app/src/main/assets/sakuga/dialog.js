// Sakuga Ground-Slam Modal Dialog: angled 3D slate drop + long dense vertical Nakamura smear (ヒュン!)
// → heavy inward-sagging pancake squash + towering symmetrical Yoshinari smoke plumes + jagged hot-pink crater bolts + flanking 3D perspective cubes (ズドン!)
// → calm flat readable modal → narrow 3D blade zipping straight up pulling a sleek tapered cel vortex tail out of a circular floor cloud ring (シュッ!)
(() => {
function component(fx) {
const { Spring, clamp, later, at, esc, smearTrail, groundSlamSmoke, dialogZipDismiss, yutaponCubes, sfx } = fx;

class SakugaDialog extends fx.Base {
  static delegates = true;
  static observedAttributes = ['heading', 'open'];
  static css = `
    :host { display: inline-block; width: 280px; }
    .stage { position: relative; width: 100%; min-height: 184px; display: flex; flex-direction: column; align-items: center; justify-content: center; user-select: none; -webkit-user-select: none; perspective: 520px; }
    .trig { padding: 11px 22px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 12px; background: var(--sk-card); color: var(--sk-ink); font: 800 15px/1 -apple-system, "Segoe UI", system-ui, sans-serif; box-shadow: 5px 6px 0 var(--sk-soft); cursor: pointer; touch-action: manipulation; transition: transform .1s, opacity .12s; }
    .trig:hover { transform: translateY(-1px); }
    .trig.hide { opacity: 0; pointer-events: none; }
    .modal { position: absolute; z-index: 4; width: 256px; padding: 18px 18px 16px; color: var(--sk-ink); pointer-events: none; opacity: 0; will-change: transform; transform-origin: 50% 100%; }
    .modal.vis { opacity: 1; pointer-events: auto; }
    .modal.fly { pointer-events: none; }
    svg.chrome { position: absolute; inset: -24px; width: calc(100% + 48px); height: calc(100% + 48px); overflow: visible; pointer-events: none; z-index: 0; }
    .sh { fill: var(--sk-soft); }
    .bg { fill: var(--sk-card); stroke: var(--sk-ink); stroke-width: 3.4; stroke-linejoin: round; }
    .crease { fill: var(--sk-soft); opacity: 0; }
    .crease.show { opacity: 1; }
    .inner { position: relative; z-index: 2; transition: opacity .08s; }
    .modal.smear .inner { opacity: 0; }
    h3 { margin: 0 0 6px; font: 800 17px/1.2 -apple-system, "Segoe UI", system-ui, sans-serif; text-align: center; }
    p { margin: 0 0 15px; font: 600 12.5px/1.35 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-dim); text-align: center; }
    .acts { display: flex; gap: 8px; justify-content: center; }
    .acts button { flex: 1; padding: 8px 12px; border: 2.4px solid var(--sk-ink); border-radius: 9px; font: 800 13px/1 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: pointer; touch-action: manipulation; }
    .acts .cancel { background: var(--sk-card); color: var(--sk-ink); }
    .acts .confirm { background: var(--sk-ink); color: var(--sk-card); }
  `;

  render() {
    const heading = esc(this.getAttribute('heading') || 'Deploy release?');
    return `<div class="stage">
      <button class="trig" part="trigger" type="button">Open Dialog</button>
      <div class="modal" part="dialog" role="dialog" aria-modal="false" aria-label="${heading}">
        <svg class="chrome" aria-hidden="true">
          <defs><clipPath id="sk-dlg-clip"><path class="clip-p" d=""/></clipPath></defs>
          <path class="sh" d=""/>
          <path class="bg" d=""/>
          <path class="crease" d="" clip-path="url(#sk-dlg-clip)"/>
          <path class="out" d="" fill="none" stroke="var(--sk-ink)" stroke-width="3.4" stroke-linejoin="round"/>
        </svg>
        <div class="inner">
          <h3>${heading}</h3>
          <p>Ship Sakuga VFX v2 to production.</p>
          <div class="acts">
            <button class="cancel" type="button">Cancel</button>
            <button class="confirm" type="button">Confirm</button>
          </div>
        </div>
      </div>
    </div>`;
  }

  setup() {
    this.stage = this.$('.stage');
    this.trig = this.$('.trig');
    this.modal = this.$('.modal');
    this.chromeSvg = this.$('svg.chrome');
    this.shP = this.$('.sh');
    this.bgP = this.$('.bg');
    this.creaseP = this.$('.crease');
    this.clipP = this.$('.clip-p');
    this.outP = this.$('.out');
    this.back = this.backLayer();

    this._open = false;
    this.seq = 0;
    this.my = new Spring(-155, 380, 18);
    this.sx = new Spring(1, 440, 14);
    this.sy = new Spring(1, 440, 14);
    this.rx = new Spring(0, 320, 13);
    this.ry = new Spring(0, 340, 14);
    this.bow = new Spring(0, 300, 12); // heavy inward sagging top-lip pancake curve on slam!

    this.trig.addEventListener('click', () => this.open());
    this.$('.cancel').addEventListener('click', () => this.close('cancel'));
    this.$('.confirm').addEventListener('click', () => this.close('confirm'));
    this.drawChrome(0, 0);
  }

  // Elastic SVG modal frame: flat rounded dialog at rest, heavy inward-sagging pancake on slam, 3D thickness edge on angled drop/zip!
  boxPath(ox, oy, w, h, r, bow) {
    const x0 = ox, x1 = ox + w, y0 = oy, y1 = oy + h;
    const mx = (x0 + x1) / 2, my = (y0 + y1) / 2;
    const sag = bow;           // +bow pushes top edge inward/downward like heavy impact pancake!
    const bulge = bow * 0.55;  // sides puff outward as top sags!
    return `M${(x0 + r).toFixed(1)} ${y0.toFixed(1)} ` +
      `Q${mx.toFixed(1)} ${(y0 + sag).toFixed(1)} ${(x1 - r).toFixed(1)} ${y0.toFixed(1)} ` +
      `Q${x1.toFixed(1)} ${y0.toFixed(1)} ${x1.toFixed(1)} ${(y0 + r).toFixed(1)} ` +
      `Q${(x1 + bulge).toFixed(1)} ${my.toFixed(1)} ${x1.toFixed(1)} ${(y1 - r).toFixed(1)} ` +
      `Q${x1.toFixed(1)} ${y1.toFixed(1)} ${(x1 - r).toFixed(1)} ${y1.toFixed(1)} ` +
      `Q${mx.toFixed(1)} ${(y1 + sag * 0.22).toFixed(1)} ${(x0 + r).toFixed(1)} ${y1.toFixed(1)} ` +
      `Q${x0.toFixed(1)} ${y1.toFixed(1)} ${x0.toFixed(1)} ${(y1 - r).toFixed(1)} ` +
      `Q${(x0 - bulge).toFixed(1)} ${my.toFixed(1)} ${x0.toFixed(1)} ${(y0 + r).toFixed(1)} ` +
      `Q${x0.toFixed(1)} ${y0.toFixed(1)} ${(x0 + r).toFixed(1)} ${y0.toFixed(1)}Z`;
  }

  drawChrome(bow, ry) {
    const w = this.modal.offsetWidth || 256;
    const h = this.modal.offsetHeight || 136;
    const r = 16;
    this.chromeSvg.setAttribute('viewBox', `-24 -24 ${w + 48} ${h + 48}`);
    const mainD = this.boxPath(0, 0, w, h, r, bow);
    // Offset lavender shadow doubles as crisp 3D card-edge thickness during angled 3D drop/zip!
    const shX = Math.abs(ry) > 5 ? (ry < 0 ? 11 : -11) : 6;
    const shY = Math.abs(ry) > 5 ? 4 : 7;
    const shD = this.boxPath(shX, shY, w, h, r, bow);
    this.shP.setAttribute('d', shD);
    this.bgP.setAttribute('d', mainD);
    this.clipP.setAttribute('d', mainD);
    this.outP.setAttribute('d', mainD);

    // Underside shadow crease band inside the squashed pancake slab (matching concept-l Frame 3!)
    if (bow > 4) {
      this.creaseP.classList.add('show');
      this.creaseP.setAttribute('d', `M-12 ${(h - 24).toFixed(1)} Q${(w * 0.5).toFixed(1)} ${(h - 14 + bow * 0.2).toFixed(1)} ${(w + 12).toFixed(1)} ${(h - 24).toFixed(1)} L${(w + 12).toFixed(1)} ${(h + 16).toFixed(1)} L-12 ${(h + 16).toFixed(1)} Z`);
    } else {
      this.creaseP.classList.remove('show');
      this.creaseP.setAttribute('d', '');
    }
  }

  open() {
    if (this._open) return;
    const n = ++this.seq;
    this._open = true;
    this.trig.classList.add('hide');
    this.modal.classList.add('vis', 'fly', 'smear');

    const c = at(this.stage);
    // Beat 2: DROP SMEAR — tall narrow angled 3D slate plummeting from top + dense towering vertical Nakamura cel streaks cleanly behind top edge + ヒュン!
    this.my.x = -148; this.my.v = 680; this.my.to = 0;
    this.sx.x = 0.56; this.sx.to = 0.64;
    this.sy.x = 1.48; this.sy.to = 1.38;
    this.rx.x = 8;    this.rx.to = 6;
    this.ry.x = -28;  this.ry.to = -24;
    this.bow.x = 0;   this.bow.to = 0;
    smearTrail(c.x, c.y - 122, 134, 96, { dir: 1, tail: 196, travel: 76, life: 0.145, vertical: true, layer: this.back });
    sfx('hyun', c.x - 102, c.y - 118, { size: 104, rot: -0.14, life: 0.14 });

    // Beat 3: GROUND SLAM! Heavy inward-sagging pancake squash + towering symmetrical Yoshinari smoke plumes curling up past top corners + jagged hot-pink bolts + soaring 3D cubes + ズドン!
    later(145, () => {
      if (n !== this.seq) return;
      this.modal.classList.remove('fly');
      this.sx.x = 1.24; this.sx.to = 1;
      this.sy.x = 0.50; this.sy.to = 1;
      this.rx.x = 14;   this.rx.to = 0;
      this.ry.x = 0;    this.ry.to = 0;
      this.bow.x = 28;  this.bow.to = 0;

      const baseY = c.y + 66;
      groundSlamSmoke(c.x, baseY, { halfW: 122, height: 142, life: 0.40, bolts: true });
      groundSlamSmoke(c.x, baseY - 6, { halfW: 108, height: 126, life: 0.36, bolts: false, layer: this.back });
      // Crisp wide-angle 3D perspective cel cubes erupting cleanly UP & OUT into open crater air (matching concept-l Frame 3!)
      yutaponCubes(c.x - 54, baseY - 76, { n: 3, speed: 245, size: 14.0, life: 0.40, grav: 250, spread: 30, dir: -1.85, arc: 1.05, focal: 175 });
      yutaponCubes(c.x + 54, baseY - 76, { n: 3, speed: 245, size: 14.0, life: 0.40, grav: 250, spread: 30, dir: -1.29, arc: 1.05, focal: 175 });
      sfx('zudon', c.x, c.y - 160, { size: 156, rot: -0.06, life: 0.38 });

      // Reveal crisp readable UI copy cleanly right as the pancake rebounds into Beat 4 (settled)!
      later(95, () => { if (n === this.seq) this.modal.classList.remove('smear'); });
    });

    this.emit('open');
  }

  close(reason = 'close') {
    if (!this._open) return;
    const n = ++this.seq;
    this._open = false;
    // Immediately replace DOM box with the seamless unified rising 3D blade + melting cel vortex tail + hollow O-ring floor cloud (answers s84 / crop-s84-2e.png!)
    this.modal.classList.remove('vis', 'fly', 'smear');

    const c = at(this.stage);
    dialogZipDismiss(c.x, c.y + 4, { bladeW: 54, bladeH: 124, tailH: 144, life: 0.36 });
    sfx('shu', c.x + 86, c.y - 10, { size: 96, rot: -0.06, life: 0.36 });

    later(250, () => {
      if (n !== this.seq) return;
      this.trig.classList.remove('hide');
    });

    this.emit('close', { reason });
  }

  frame(dt) {
    const y = this.my.step(dt), sx = this.sx.step(dt), sy = this.sy.step(dt);
    const rx = this.rx.step(dt), ry = this.ry.step(dt), bow = this.bow.step(dt);
    if (!this.modal.classList.contains('vis')) return;
    this.drawChrome(bow, ry);
    const still = Math.abs(y) < 0.2 && Math.abs(sx - 1) < 0.002 && Math.abs(sy - 1) < 0.002 && Math.abs(rx) < 0.06 && Math.abs(ry) < 0.06;
    this.modal.style.transform = still
      ? ''
      : `translateY(${y.toFixed(1)}px) rotateY(${ry.toFixed(2)}deg) rotateX(${rx.toFixed(2)}deg) scale(${sx.toFixed(3)}, ${sy.toFixed(3)})`;
  }
}
fx.define('sakuga-dialog', SakugaDialog);
}
component(window.SakugaFX);
})();
