// Sakuga Cape-Whip Folding Accordion: bold pink spin-arrow + jagged seam crack + razor wind spears (シュッ!)
// → curved billowing anime cape unfold + curved inner fold + twin spiral wind vortices & floor clouds + pink impact wedges (バサッ!)
// → horizontal speed-line row cascade + floating dust puffs → calm open card with pink sparkles (パチン! on close)
(() => {
function component(fx) {
const { Spring, clamp, out, inn, back, later, at, esc, add, P, capeVortex, windSpear, puff, lines, shards, ticks, donut, kira, sfx } = fx;

class SakugaAccordion extends fx.Base {
  static delegates = true;
  static observedAttributes = ['open', 'heading'];
  static css = `
    :host { display: inline-block; width: 256px; }
    .shell { position: relative; width: 100%; user-select: none; -webkit-user-select: none; perspective: 580px; }
    .card { position: relative; width: 100%; will-change: transform; transform-origin: 50% 0%; }
    svg.frame { position: absolute; inset: -34px; width: calc(100% + 68px); height: calc(100% + 68px); overflow: visible; pointer-events: none; z-index: 0; }
    .sh { fill: var(--sk-soft); }
    .bg { fill: var(--sk-card); stroke: var(--sk-ink); stroke-width: 3.2; stroke-linejoin: round; }
    .hdr-fill { fill: #b8b3ff; opacity: 0; transition: opacity .12s; }
    .card.open .hdr-fill { opacity: 1; }
    .fold { fill: #b8b3ff; stroke: var(--sk-ink); stroke-width: 2.2; stroke-linejoin: round; opacity: 0; }
    .fold.show { opacity: 1; }
    .seam-crack { fill: none; stroke: var(--sk-ink); stroke-width: 2.8; stroke-linecap: round; stroke-linejoin: round; opacity: 0; }
    .seam-crack.show { opacity: 1; }
    .hdr { position: relative; z-index: 2; width: 100%; height: 48px; padding: 0 16px; border: 0; background: transparent; display: flex; align-items: center; justify-content: space-between; cursor: pointer; font: 800 14.5px/1.1 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-ink); text-align: left; }
    .hdr-txt { transition: opacity .08s; }
    .card.whip .hdr-txt, .card.cracking .hdr-txt, .card.whip .chev-wrap { opacity: 0; }
    .chev-wrap { position: relative; width: 24px; height: 24px; display: inline-flex; align-items: center; justify-content: center; transition: transform .1s; }
    .card.cracking .chev-wrap { transform: translateX(-100px) scale(1.35); }
    .chev { width: 16px; height: 16px; fill: none; stroke: var(--sk-ink); stroke-width: 3.0; stroke-linecap: round; stroke-linejoin: round; will-change: transform; }
    .spin-arc { position: absolute; left: 50%; top: 50%; width: 58px; height: 58px; margin: -29px 0 0 -29px; pointer-events: none; opacity: 0; }
    .spin-arc.show { opacity: 1; }
    .spin-arc path.arc { fill: none; stroke: var(--sk-acc); stroke-width: 4.4; stroke-linecap: round; }
    .spin-arc polygon { fill: var(--sk-acc); }
    .body { position: relative; z-index: 2; overflow: hidden; height: 0; }
    .rows { border-top: 2.4px solid var(--sk-ink); transition: opacity .08s; }
    .card.whip .rows { opacity: 0; }
    .row { display: flex; align-items: center; justify-content: space-between; padding: 11px 16px; font: 700 13.5px/1.2 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-ink); border-bottom: 1.8px solid rgba(29,26,74,.18); opacity: 0; transform: translateX(-14px); transition: opacity .10s, transform .16s cubic-bezier(.22,1.28,.36,1); }
    .row:last-child { border-bottom: 0; }
    .row.in { opacity: 1; transform: translateX(0); }
    .row span:last-child { font: 700 11px/1 ui-monospace, SFMono-Regular, Menlo, monospace; color: var(--sk-dim); }
  `;

  get isOpen() { return !!this._open; }
  set isOpen(v) { v ? this.open() : this.close(); }

  render() {
    const heading = esc(this.getAttribute('heading') || 'Tool trace · 3 steps');
    return `<div class="shell">
      <div class="card" part="card">
        <svg class="frame" aria-hidden="true">
          <defs><clipPath id="sk-acc-clip"><path class="clip-p" d=""/></clipPath></defs>
          <path class="sh" d=""/>
          <path class="bg" d=""/>
          <path class="hdr-fill" d="" clip-path="url(#sk-acc-clip)"/>
          <path class="fold" d="" clip-path="url(#sk-acc-clip)"/>
          <path class="out" d="" fill="none" stroke="var(--sk-ink)" stroke-width="3.2" stroke-linejoin="round"/>
          <path class="seam-crack" d=""/>
        </svg>
        <button class="hdr" part="header" type="button" aria-expanded="false">
          <span class="hdr-txt">${heading}</span>
          <span class="chev-wrap">
            <svg class="spin-arc" viewBox="0 0 60 60" aria-hidden="true">
              <path class="arc" d="M22 10 A21 21 0 1 1 13 43"/>
              <polygon points="8,36 16,52 24,38"/>
            </svg>
            <svg class="chev" viewBox="0 0 16 16" aria-hidden="true"><path d="M3.5 6l4.5 4.5L12.5 6"/></svg>
          </span>
        </button>
        <div class="body" part="body">
          <div class="rows">
            <div class="row"><span>1. Search</span><span>42ms</span></div>
            <div class="row"><span>2. Parse</span><span>18ms</span></div>
            <div class="row"><span>3. Answer</span><span>96ms</span></div>
          </div>
        </div>
      </div>
    </div>`;
  }

  setup() {
    this.card = this.$('.card');
    this.hdr = this.$('.hdr');
    this.body = this.$('.body');
    this.rows = this.$$('.row');
    this.chev = this.$('.chev');
    this.spinArc = this.$('.spin-arc');
    this.frameSvg = this.$('svg.frame');
    this.shP = this.$('.sh');
    this.bgP = this.$('.bg');
    this.hdrFillP = this.$('.hdr-fill');
    this.foldP = this.$('.fold');
    this.clipP = this.$('.clip-p');
    this.outP = this.$('.out');
    this.crackP = this.$('.seam-crack');
    this.back = this.backLayer();

    this._open = false;
    this.seq = 0;
    this.fullBodyH = 122;
    this.hSpr = new Spring(0, 340, 15);
    this.cape = new Spring(0, 260, 11);   // curved billowing anime cape deformation!
    this.crack = new Spring(0, 420, 14);  // Beat 2 bottom seam crack bow!
    this.rx = new Spring(0, 300, 14);     // 3D perspective cape swing!
    this.rot = new Spring(0, 420, 16);    // chevron rotation

    this.hdr.addEventListener('click', () => this.toggle());
    this.drawBox(48, 0, 0);
  }

  toggle() { this._open ? this.close() : this.open(); }

  // Bold sculpted hot-pink impact wedges flanking the cape corners (matching concept-h Frame 3!)
  capeWedges(cx, topY, botY) {
    const specs = [
      // Upper-left twin dramatic wedges shooting up-left
      { x: cx - 122, y: topY + 20, ang: -2.28, len: 54, w: 15 },
      { x: cx - 126, y: topY + 42, ang: -2.62, len: 36, w: 10 },
      // Upper-right twin dramatic wedges shooting up-right
      { x: cx + 122, y: topY + 20, ang: -0.86, len: 54, w: 15 },
      { x: cx + 126, y: topY + 42, ang: -0.52, len: 36, w: 10 },
      // Lower-left & lower-right floor wedges tucked between the clouds
      { x: cx - 34,  y: botY + 12, ang:  2.05, len: 36, w: 11 },
      { x: cx + 34,  y: botY + 12, ang:  1.09, len: 36, w: 11 },
    ];
    add(0.19, (k, t) => {
      const sc = back(clamp(t / 0.06)) * (1 - inn(clamp((k - 0.50) / 0.50)));
      if (sc < 0.08) return;
      const g = fx.g;
      for (const s of specs) {
        const ca = Math.cos(s.ang), sa = Math.sin(s.ang), nx = -sa, ny = ca;
        const L = s.len * sc, W = s.w * sc;
        const x1 = s.x + ca * L, y1 = s.y + sa * L;
        g.beginPath();
        g.moveTo(s.x, s.y);
        g.lineTo(x1 + nx * W * 0.5, y1 + ny * W * 0.5);
        g.lineTo(x1 - nx * W * 0.5, y1 - ny * W * 0.5);
        g.closePath();
        g.fillStyle = P.accent; g.fill();
      }
    });
  }

  open() {
    if (this._open) return;
    const n = ++this.seq;
    this._open = true;
    this.hdr.setAttribute('aria-expanded', 'true');
    this.rows.forEach((r) => r.classList.remove('in'));

    const c = at(this.hdr);
    // Beat 2: CRACK OPEN — big centered hot-pink 280° spin-arrow + jagged bottom seam split + twin razor horizontal cel wind spears + シュッ!
    this.card.classList.add('cracking');
    this.rot.x = -90; this.rot.to = -90; // bold '>' mid-spin chevron inside the pink arrow!
    this.spinArc.classList.add('show');
    this.crackP.classList.add('show');
    this.crack.x = 1.0; this.crack.to = 1.0;
    this.hSpr.x = 16; this.hSpr.to = 16;
    windSpear(c.x - 16, c.y + 32, { dir: -1, len: 146, thick: 9.0, life: 0.10 });
    windSpear(c.x + 16, c.y + 32, { dir:  1, len: 146, thick: 9.0, life: 0.10 });
    shards(c.x, c.y + 42, { n: 2, speed: 95, size: 5.0, dir: Math.PI / 2, arc: 0.8, grav: 240, life: 0.10 });
    sfx('shu', c.x - 10, c.y - 54, { size: 96, rot: -0.14, life: 0.095 });

    // Beat 3: CAPE-WHIP UNFOLD! Full tall billowing curved SVG cape + inner fold crease + twin OUTWARD spiral wind vortices & floor clouds + bold hot-pink wedges + バサッ!
    later(105, () => {
      if (n !== this.seq) return;
      this.card.classList.remove('cracking');
      this.card.classList.add('open', 'whip');
      this.spinArc.classList.remove('show');
      this.crackP.classList.remove('show');
      this.foldP.classList.add('show');
      this.crack.to = 0;
      this.rot.to = 180;
      this.hSpr.x = this.fullBodyH * 0.94;
      this.hSpr.to = this.fullBodyH;
      this.hSpr.v = 340;
      this.cape.x = 1.45; this.cape.to = 0;
      this.rx.x = -20; this.rx.to = 0;

      const topY = c.y - 24;
      const botY = c.y + 24 + this.fullBodyH;
      capeVortex(c.x - 74, botY - 8, { dir: -1, scale: 1.05, life: 0.21 });
      capeVortex(c.x + 74, botY - 8, { dir:  1, scale: 1.05, life: 0.21 });
      this.capeWedges(c.x, topY, botY);
      sfx('basa', c.x + 6, c.y - 62, { size: 148, rot: -0.06, life: 0.24 });
    });

    // Beat 4: SETTLE CASCADE! Snap cape flat, cascade rows in with sharp horizontal speed streaks & floating side lavender puffs!
    later(255, () => {
      if (n !== this.seq) return;
      this.card.classList.remove('whip');
      this.foldP.classList.remove('show');
      this.cape.x = 0; this.cape.to = 0;
      const botY = c.y + 24 + this.fullBodyH;
      puff(c.x + 144, c.y + 52, { size: 9, n: 3, vx: 22, vy: -8, life: 0.20 });
      puff(c.x + 152, botY - 26, { size: 10.5, n: 3, vx: 28, vy: 4, life: 0.21 });
      puff(c.x + 132, botY + 14, { size: 7.5, n: 2, vx: 16, vy: 12, life: 0.20 });
    });

    this.rows.forEach((row, i) => {
      later(255 + i * 32, () => {
        if (n !== this.seq) return;
        row.classList.add('in');
        const r = at(row);
        lines(r.x - 118, r.y, { n: 4, dir: Math.PI, len: 70, spread: 7, life: 0.16 });
        lines(r.x + 118, r.y, { n: 3, dir: 0, len: 56, spread: 7, life: 0.16 });
      });
    });

    // Beat 5: CALM OPEN! Clean crisp card + hot-pink corner sparkles!
    later(470, () => {
      if (n !== this.seq) return;
      const topR = at(this.card, 1, 0), botR = at(this.card, 1, 1), topL = at(this.card, 0, 0);
      kira(topL.x - 10, topL.y + 8,  { r: 13, life: 0.78 });
      kira(topR.x + 8,  topR.y + 18, { r: 10, life: 0.72 });
      kira(botR.x + 10, botR.y - 4,  { r: 16, life: 0.88 });
      later(60, () => kira(botR.x - 8, botR.y + 14, { r: 8.5, life: 0.64 }));
    });

    this.emit('toggle', { open: true });
  }

  close() {
    if (!this._open) return;
    const n = ++this.seq;
    this._open = false;
    this.hdr.setAttribute('aria-expanded', 'false');
    this.rows.forEach((r) => r.classList.remove('in'));
    this.card.classList.remove('open', 'whip', 'cracking');
    this.spinArc.classList.remove('show');
    this.crackP.classList.remove('show');
    this.foldP.classList.remove('show');
    this.rot.to = 0;
    this.hSpr.to = 0;
    this.cape.x = -0.35; this.cape.to = 0;
    this.crack.to = 0;
    const c = at(this.hdr);
    donut(c.x, c.y + 38, { r: 24, vx: 0, vy: -12, life: 0.78 });
    ticks(c.x + 132, c.y + 20, { dir: 0, n: 3, r: 6, len: 12, fan: 0.45, life: 0.34 });
    sfx('pachin', c.x + 6, c.y + 46, { size: 96, rot: -0.06, life: 0.65 });
    this.emit('toggle', { open: false });
  }

  // Elastic SVG box path: calm rounded rectangle at rest, cracked bowing seam on Beat 2, billowing curved anime cape on Beat 3!
  boxPath(ox, oy, w, h, r, cape, crack) {
    const x0 = ox, x1 = ox + w, y0 = oy, y1 = oy + h;
    const mx = (x0 + x1) / 2, my = (y0 + y1) / 2;
    const cp = clamp(cape, -0.5, 1.5) * clamp((h - 48) / 85);
    const cr = clamp(crack, 0, 1.2);

    // Beat 2: bowed top/bottom seam cracking open
    if (cr > 0.15 && Math.abs(cp) < 0.15) {
      const topDip = 5 * cr, botDip = 10 * cr;
      return `M${(x0 + r).toFixed(1)} ${y0.toFixed(1)} ` +
        `Q${mx.toFixed(1)} ${(y0 + topDip).toFixed(1)} ${(x1 - r).toFixed(1)} ${y0.toFixed(1)} ` +
        `Q${x1.toFixed(1)} ${y0.toFixed(1)} ${x1.toFixed(1)} ${(y0 + r).toFixed(1)} ` +
        `L${x1.toFixed(1)} ${(y1 - r).toFixed(1)} ` +
        `Q${x1.toFixed(1)} ${y1.toFixed(1)} ${(x1 - r).toFixed(1)} ${(y1 + botDip * 0.4).toFixed(1)} ` +
        `Q${mx.toFixed(1)} ${(y1 + botDip).toFixed(1)} ${(x0 + r).toFixed(1)} ${(y1 + botDip * 0.4).toFixed(1)} ` +
        `Q${x0.toFixed(1)} ${y1.toFixed(1)} ${x0.toFixed(1)} ${(y1 - r).toFixed(1)} ` +
        `L${x0.toFixed(1)} ${(y0 + r).toFixed(1)} ` +
        `Q${x0.toFixed(1)} ${y0.toFixed(1)} ${(x0 + r).toFixed(1)} ${y0.toFixed(1)}Z`;
    }

    // Beat 3: Sculpted billowing anime cape silhouette (flaring top corners, sweeping curved cloth sides & billowing bottom hem!)
    const topFlare = 12 * cp;
    const sideBillowL = 22 * cp;
    const sideBillowR = 26 * cp;
    const botCurve = 16 * cp;
    const tlX = x0 - topFlare, trX = x1 + topFlare;
    const blX = x0 + 6 * cp, brX = x1 + 12 * cp;
    return `M${(tlX + r).toFixed(1)} ${y0.toFixed(1)} ` +
      `Q${mx.toFixed(1)} ${(y0 + 7 * cp).toFixed(1)} ${(trX - r).toFixed(1)} ${y0.toFixed(1)} ` +
      `Q${trX.toFixed(1)} ${y0.toFixed(1)} ${trX.toFixed(1)} ${(y0 + r).toFixed(1)} ` +
      `C${(trX - sideBillowR * 0.65).toFixed(1)} ${(y0 + h * 0.34).toFixed(1)} ${(brX + sideBillowR * 0.45).toFixed(1)} ${(y0 + h * 0.70).toFixed(1)} ${brX.toFixed(1)} ${(y1 - r).toFixed(1)} ` +
      `Q${brX.toFixed(1)} ${y1.toFixed(1)} ${(brX - r).toFixed(1)} ${y1.toFixed(1)} ` +
      `Q${mx.toFixed(1)} ${(y1 + botCurve).toFixed(1)} ${(blX + r).toFixed(1)} ${y1.toFixed(1)} ` +
      `Q${blX.toFixed(1)} ${y1.toFixed(1)} ${blX.toFixed(1)} ${(y1 - r).toFixed(1)} ` +
      `C${(blX + sideBillowL * 0.45).toFixed(1)} ${(y0 + h * 0.68).toFixed(1)} ${(tlX + sideBillowL * 0.95).toFixed(1)} ${(y0 + h * 0.36).toFixed(1)} ${tlX.toFixed(1)} ${(y0 + r).toFixed(1)} ` +
      `Q${tlX.toFixed(1)} ${y0.toFixed(1)} ${(tlX + r).toFixed(1)} ${y0.toFixed(1)}Z`;
  }

  drawBox(totalH, cape, crack) {
    const w = 256, r = 14;
    this.frameSvg.setAttribute('viewBox', `-34 -34 ${w + 68} ${Math.round(totalH) + 68}`);
    const mainD = this.boxPath(0, 0, w, totalH, r, cape, crack);
    const shD = this.boxPath(5.5, 6.5, w, totalH, r, cape, crack);
    this.shP.setAttribute('d', shD);
    this.bgP.setAttribute('d', mainD);
    this.clipP.setAttribute('d', mainD);
    this.outP.setAttribute('d', mainD);

    // Header lavender fill curving gently with the cape flap!
    const cp = clamp(cape, 0, 1.5) * clamp((totalH - 48) / 85);
    const hy = 48 + 4 * cp;
    this.hdrFillP.setAttribute('d', `M-20 -10 L${w + 20} -10 L${w + 20} ${hy.toFixed(1)} Q${w * 0.5} ${(hy - 9 * cp).toFixed(1)} -20 ${hy.toFixed(1)} Z`);

    // Inner curved cape cloth fold shadow on left flank during Beat 3 (matching concept-h Frame 3!)
    if (cp > 0.12) {
      const fW = 36 * cp;
      this.foldP.setAttribute('d',
        `M${(-12 * cp).toFixed(1)} ${(hy - 2).toFixed(1)} ` +
        `Q${(fW * 0.9).toFixed(1)} ${(totalH * 0.55).toFixed(1)} ${(fW * 1.15).toFixed(1)} ${(totalH + 6).toFixed(1)} ` +
        `L${(-12).toFixed(1)} ${(totalH + 6).toFixed(1)} Z`);
    } else {
      this.foldP.setAttribute('d', '');
    }

    // Jagged lightning seam crack splitting the bottom lip during Beat 2 (matching concept-h Frame 2!)
    if (crack > 0.15) {
      const mx = w * 0.5, by = totalH + 4 * crack;
      this.crackP.setAttribute('d',
        `M${(mx - 12).toFixed(1)} ${(by - 12).toFixed(1)} L${(mx + 2).toFixed(1)} ${(by - 2).toFixed(1)} ` +
        `L${(mx - 8).toFixed(1)} ${(by + 5).toFixed(1)} L${(mx + 6).toFixed(1)} ${(by + 16).toFixed(1)}`);
    } else {
      this.crackP.setAttribute('d', '');
    }
  }

  frame(dt) {
    const bh = Math.max(0, this.hSpr.step(dt));
    const cp = this.cape.step(dt);
    const cr = this.crack.step(dt);
    const rx = this.rx.step(dt);
    const rot = this.rot.step(dt);
    this.body.style.height = bh < 0.3 ? '0px' : `${bh.toFixed(1)}px`;
    this.chev.style.transform = Math.abs(rot) < 0.2 ? '' : `rotate(${rot.toFixed(1)}deg)`;
    this.card.style.transform = Math.abs(rx) < 0.08 ? '' : `rotateX(${rx.toFixed(2)}deg)`;
    this.drawBox(48 + bh, cp, cr);
  }
}
fx.define('sakuga-accordion', SakugaAccordion);
}
component(window.SakugaFX);
})();
