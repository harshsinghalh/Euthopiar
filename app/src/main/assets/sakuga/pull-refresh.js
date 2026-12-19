// Sakuga Pull-to-Refresh: pulling down stretches the white card itself as ONE unified pure-white liquid silhouette
// (single continuous navy outline & lavender offset shadow, zero interior intersection border — genuinely tearing into 2 pieces!);
// releasing snaps the neck cleanly into surrounding liquid splash jets, arcing two-tone cel teardrops & バシャッ!
(() => {
function component(fx) {
const { Spring, clamp, lerp, later, at, liquidBurst, kira, ticks, sfx } = fx;

class SakugaPullRefresh extends fx.Base {
  static css = `
    :host { display: inline-block; width: 256px; }
    .shell { position: relative; width: 100%; user-select: none; -webkit-user-select: none; }
    svg.chrome { position: absolute; left: 0; top: 0; width: 256px; height: 320px; pointer-events: none; z-index: 2; overflow: visible; }
    .topbar { position: relative; z-index: 3; height: 46px; display: flex; align-items: center; justify-content: space-between; padding: 0 15px; background: transparent; }
    .topbar svg { width: 18px; height: 18px; stroke: var(--sk-ink); fill: none; stroke-width: 2.5; stroke-linecap: round; stroke-linejoin: round; }
    .top-r { display: flex; align-items: center; gap: 10px; }
    .list { position: relative; z-index: 3; margin-top: 12px; padding: 14px 16px; background: transparent; cursor: grab; touch-action: none; will-change: transform; }
    .list:active { cursor: grabbing; }
    .lh { display: flex; align-items: center; justify-content: space-between; font: 800 15px/1.2 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-ink); }
    .hint { font: 600 11.5px/1.2 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-dim); }
    .items { margin-top: 10px; display: flex; flex-direction: column; gap: 7px; }
    .it { display: flex; align-items: center; justify-content: space-between; padding: 7px 10px; border: 2px solid rgba(29,26,74,.16); border-radius: 9px; background: #fff; font: 600 13px/1.2 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-ink); }
    .it span:last-child { color: var(--sk-dim); font-size: 11px; font-weight: 700; }
    .demo-btn { position: relative; z-index: 0; margin-top: 20px; width: 100%; padding: 7px 12px; border: 2.2px solid var(--sk-ink); border-radius: 10px; background: var(--sk-card); color: var(--sk-ink); font: 700 12.5px/1 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: pointer; }
    .demo-btn:hover { background: #efeeff; }
  `;

  render() {
    return `<div class="shell">
      <svg class="chrome" viewBox="0 0 256 320" aria-hidden="true">
        <defs><clipPath id="sk-pr-clip"><path class="clip-p" d=""/></clipPath></defs>
        <path class="sh-p" d="" fill="var(--sk-soft)"/>
        <path class="bg-p" d="" fill="var(--sk-card)"/>
        <path class="neck-sh" d="" fill="var(--sk-soft)" clip-path="url(#sk-pr-clip)"/>
        <path class="out-p" d="" fill="none" stroke="var(--sk-ink)" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round"/>
      </svg>
      <div class="topbar" part="bar">
        <svg viewBox="0 0 20 20" aria-hidden="true"><path d="M3 5h14M3 10h14M3 15h14"/></svg>
        <div class="top-r">
          <svg viewBox="0 0 20 20" aria-hidden="true"><circle cx="9" cy="9" r="5.5"/><path d="M13.5 13.5L17 17"/></svg>
          <svg viewBox="0 0 20 20" aria-hidden="true"><circle cx="10" cy="7" r="3.2"/><path d="M4.5 17c.8-3 2.8-4.5 5.5-4.5s4.7 1.5 5.5 4.5"/></svg>
        </div>
      </div>
      <div class="list" part="list">
        <div class="lh"><span>Feed</span><span class="hint">Pull down ↓</span></div>
        <div class="items">
          <div class="it"><span>Keyframes v2</span><span>just now</span></div>
          <div class="it"><span>Yutapon cubes</span><span>2m ago</span></div>
        </div>
      </div>
      <button type="button" class="demo-btn">Simulate pull & snap ↓</button>
    </div>`;
  }

  setup() {
    this.bar = this.$('.topbar');
    this.list = this.$('.list');
    this.clipP = this.$('.clip-p');
    this.shP = this.$('.sh-p');
    this.bgP = this.$('.bg-p');
    this.neckSh = this.$('.neck-sh');
    this.outP = this.$('.out-p');
    this.hintEl = this.$('.hint');

    this.pull = new Spring(0, 380, 17);
    this.recoil = new Spring(0, 440, 11); // elastic snap-back ripple on facing card edges after separation!
    this.dragging = false;
    this.snapped = false;
    this.count = 0;
    this.t = 0;

    let startY = 0;
    this.list.addEventListener('pointerdown', (e) => {
      this.dragging = true; this.snapped = false;
      startY = e.clientY;
      this.list.setPointerCapture(e.pointerId);
    });
    this.list.addEventListener('pointermove', (e) => {
      if (!this.dragging) return;
      const dy = clamp(e.clientY - startY, 0, 118);
      const eased = dy < 72 ? dy : 72 + (dy - 72) * 0.48;
      this.pull.to = eased;
      this.pull.x = eased;
      this.hintEl.textContent = eased >= 58 ? 'Release to snap!' : 'Keep pulling ↓';
    });
    const end = () => {
      if (!this.dragging) return;
      this.dragging = false;
      const reached = this.pull.x >= 56;
      this.pull.to = 0;
      if (reached) this.snapRefresh();
      else this.hintEl.textContent = 'Pull down ↓';
    };
    this.list.addEventListener('pointerup', end);
    this.list.addEventListener('pointercancel', end);
    this.$('.demo-btn').addEventListener('click', () => this.simulatePull());
    this.drawShape(0, 0);
  }

  simulatePull() {
    this.snapped = false;
    this.pull.to = 78;
    this.hintEl.textContent = 'Release to snap!';
    later(340, () => {
      this.pull.to = 0;
      this.snapRefresh();
    });
  }

  snapRefresh() {
    this.snapped = true;
    this.count++;
    this.hintEl.textContent = `Updated #${this.count}`;
    // Trigger juicy elastic recoil ripple on the separated facing edges!
    this.recoil.x = 13; this.recoil.v = -160; this.recoil.to = 0;
    const c = at(this.bar, 0.5, 1);
    // Surrounding naturally-tapered anime liquid splash plumes + arcing cel teardrops around perimeter & flanks (zero card overlap!)
    liquidBurst(c.x, c.y + 8, { halfW: 130, topH: 48, life: 0.52 });
    sfx('basha', c.x + 4, c.y - 76, { size: 126, rot: -0.1, life: 0.46 });
    later(420, () => {
      const q = at(this.list, 1, 0);
      kira(q.x - 8, q.y + 4, { r: 14, life: 0.78 });
      ticks(q.x + 4, q.y - 6, { dir: -0.7, n: 2, r: 4, len: 10 });
    });
    this.emit('refresh', { count: this.count });
  }

  // Rounded rectangle helper (with optional center edge bulge `bulgeTop` / `bulgeBot` for post-snap liquid recoil!)
  rrect(x, y, w, h, r, bulgeTop = 0, bulgeBot = 0) {
    const mx = x + w / 2;
    return `M${(x + r).toFixed(1)} ${y.toFixed(1)} ` +
      (Math.abs(bulgeTop) > 0.2 ? `Q${mx.toFixed(1)} ${(y - bulgeTop).toFixed(1)} ${(x + w - r).toFixed(1)} ${y.toFixed(1)} ` : `L${(x + w - r).toFixed(1)} ${y.toFixed(1)} `) +
      `Q${(x + w).toFixed(1)} ${y.toFixed(1)} ${(x + w).toFixed(1)} ${(y + r).toFixed(1)} ` +
      `L${(x + w).toFixed(1)} ${(y + h - r).toFixed(1)} ` +
      `Q${(x + w).toFixed(1)} ${(y + h).toFixed(1)} ${(x + w - r).toFixed(1)} ${(y + h).toFixed(1)} ` +
      (Math.abs(bulgeBot) > 0.2 ? `Q${mx.toFixed(1)} ${(y + h + bulgeBot).toFixed(1)} ${(x + r).toFixed(1)} ${(y + h).toFixed(1)} ` : `L${(x + r).toFixed(1)} ${(y + h).toFixed(1)} `) +
      `Q${x.toFixed(1)} ${(y + h).toFixed(1)} ${x.toFixed(1)} ${(y + h - r).toFixed(1)} ` +
      `L${x.toFixed(1)} ${(y + r).toFixed(1)} ` +
      `Q${x.toFixed(1)} ${y.toFixed(1)} ${(x + r).toFixed(1)} ${y.toFixed(1)}Z`;
  }

  // ONE UNIFIED SINGLE-CONTOUR PATH fusing topbar + liquid waist + list card (ZERO interior borders!)
  unifiedPath(ox, oy, w, barH, listY, listH, y) {
    const r1 = 14, r2 = 16;
    const cx = ox + w / 2;
    const yTop = oy + barH;
    const yBot = oy + listY;
    const span = yBot - yTop;
    const t = clamp(y / 84);
    const wobX = Math.sin(this.t * 11) * 1.1 * clamp(Math.abs(this.pull.v) / 140, 0, 1);

    // Wide horizontally-tangent fillets melting smoothly out of the topbar & Feed card!
    const topW = lerp(100, 88, t);
    const botW = lerp(96, 84, t);
    const neckW = lerp(46, 12.5, t ** 1.18);
    const yMid = yTop + span * 0.51;
    const fTop = topW * 0.44, fBot = botW * 0.44, waistH = span * 0.25;

    const x0 = ox, x1 = ox + w;
    // Trace ONE unbroken clockwise silhouette around topbar → right liquid curve → Feed card → left liquid curve → back to topbar!
    return [
      `M${(x0 + r1).toFixed(1)} ${oy.toFixed(1)}`,
      `L${(x1 - r1).toFixed(1)} ${oy.toFixed(1)}`,
      `Q${x1.toFixed(1)} ${oy.toFixed(1)} ${x1.toFixed(1)} ${(oy + r1).toFixed(1)}`,
      `L${x1.toFixed(1)} ${(yTop - r1).toFixed(1)}`,
      `Q${x1.toFixed(1)} ${yTop.toFixed(1)} ${(x1 - r1).toFixed(1)} ${yTop.toFixed(1)}`,
      `L${(cx + topW).toFixed(1)} ${yTop.toFixed(1)}`,
      // Right fluid fillet curving down into the pinched waist and fanning seamlessly into Feed card's top border
      `C${(cx + fTop).toFixed(1)} ${yTop.toFixed(1)} ${(cx + neckW + wobX).toFixed(1)} ${(yMid - waistH).toFixed(1)} ${(cx + neckW + wobX).toFixed(1)} ${yMid.toFixed(1)}`,
      `C${(cx + neckW + wobX).toFixed(1)} ${(yMid + waistH).toFixed(1)} ${(cx + fBot).toFixed(1)} ${yBot.toFixed(1)} ${(cx + botW).toFixed(1)} ${yBot.toFixed(1)}`,
      `L${(x1 - r2).toFixed(1)} ${yBot.toFixed(1)}`,
      `Q${x1.toFixed(1)} ${yBot.toFixed(1)} ${x1.toFixed(1)} ${(yBot + r2).toFixed(1)}`,
      `L${x1.toFixed(1)} ${(yBot + listH - r2).toFixed(1)}`,
      `Q${x1.toFixed(1)} ${(yBot + listH).toFixed(1)} ${(x1 - r2).toFixed(1)} ${(yBot + listH).toFixed(1)}`,
      `L${(x0 + r2).toFixed(1)} ${(yBot + listH).toFixed(1)}`,
      `Q${x0.toFixed(1)} ${(yBot + listH).toFixed(1)} ${x0.toFixed(1)} ${(yBot + listH - r2).toFixed(1)}`,
      `L${x0.toFixed(1)} ${(yBot + r2).toFixed(1)}`,
      `Q${x0.toFixed(1)} ${yBot.toFixed(1)} ${(x0 + r2).toFixed(1)} ${yBot.toFixed(1)}`,
      `L${(cx - botW).toFixed(1)} ${yBot.toFixed(1)}`,
      // Left fluid fillet curving up through waist and fanning seamlessly back into topbar's bottom border
      `C${(cx - fBot).toFixed(1)} ${yBot.toFixed(1)} ${(cx - neckW + wobX).toFixed(1)} ${(yMid + waistH).toFixed(1)} ${(cx - neckW + wobX).toFixed(1)} ${yMid.toFixed(1)}`,
      `C${(cx - neckW + wobX).toFixed(1)} ${(yMid - waistH).toFixed(1)} ${(cx - fTop).toFixed(1)} ${yTop.toFixed(1)} ${(cx - topW).toFixed(1)} ${yTop.toFixed(1)}`,
      `L${(x0 + r1).toFixed(1)} ${yTop.toFixed(1)}`,
      `Q${x0.toFixed(1)} ${yTop.toFixed(1)} ${x0.toFixed(1)} ${(yTop - r1).toFixed(1)}`,
      `L${x0.toFixed(1)} ${(oy + r1).toFixed(1)}`,
      `Q${x0.toFixed(1)} ${oy.toFixed(1)} ${(x0 + r1).toFixed(1)} ${oy.toFixed(1)}Z`,
    ].join(' ');
  }

  drawShape(y, rec) {
    const w = 256, barH = this.bar.offsetHeight || 46, listH = this.list.offsetHeight || 120;
    const listY = barH + 12 + y;
    const connected = y > 2 && !this.snapped;

    if (connected) {
      const mainD = this.unifiedPath(0, 0, w, barH, listY, listH, y);
      const shD = this.unifiedPath(5.5, 6.5, w, barH, listY, listH, y);
      this.bgP.setAttribute('d', mainD);
      this.clipP.setAttribute('d', mainD);
      this.outP.setAttribute('d', mainD);
      this.shP.setAttribute('d', shD);

      // Subtle tapered two-tone cel crescent hugging ONLY the right curve of the white liquid waist (fades to 0 at both joins!)
      const cx = w / 2, yTop = barH, yBot = listY, span = yBot - yTop, t = clamp(y / 84);
      const topW = lerp(100, 88, t), botW = lerp(96, 84, t), neckW = lerp(46, 12.5, t ** 1.18);
      const yMid = yTop + span * 0.51, waistH = span * 0.25, fTop = topW * 0.44, fBot = botW * 0.44;
      const band = Math.min(9.5, neckW * 0.42 + 3.0);
      const shadeD =
        `M${(cx + topW).toFixed(1)} ${yTop.toFixed(1)} ` +
        `C${(cx + fTop).toFixed(1)} ${yTop.toFixed(1)} ${(cx + neckW).toFixed(1)} ${(yMid - waistH).toFixed(1)} ${(cx + neckW).toFixed(1)} ${yMid.toFixed(1)} ` +
        `C${(cx + neckW).toFixed(1)} ${(yMid + waistH).toFixed(1)} ${(cx + fBot).toFixed(1)} ${yBot.toFixed(1)} ${(cx + botW).toFixed(1)} ${yBot.toFixed(1)} ` +
        `C${(cx + fBot - band * 0.5).toFixed(1)} ${yBot.toFixed(1)} ${(cx + neckW - band).toFixed(1)} ${(yMid + waistH * 0.92).toFixed(1)} ${(cx + neckW - band).toFixed(1)} ${yMid.toFixed(1)} ` +
        `C${(cx + neckW - band).toFixed(1)} ${(yMid - waistH * 0.92).toFixed(1)} ${(cx + fTop - band * 0.5).toFixed(1)} ${yTop.toFixed(1)} ${(cx + topW).toFixed(1)} ${yTop.toFixed(1)}Z`;
      this.neckSh.setAttribute('d', shadeD);
    } else {
      const b1 = this.rrect(0, 0, w, barH, 14, 0, rec * 0.7);
      const b2 = this.rrect(0, listY, w, listH, 16, rec, 0);
      const s1 = this.rrect(5.5, 6.5, w, barH, 14, 0, rec * 0.7);
      const s2 = this.rrect(5.5, listY + 6.5, w, listH, 16, rec, 0);
      this.bgP.setAttribute('d', `${b1} ${b2}`);
      this.clipP.setAttribute('d', `${b1} ${b2}`);
      this.outP.setAttribute('d', `${b1} ${b2}`);
      this.shP.setAttribute('d', `${s1} ${s2}`);
      this.neckSh.setAttribute('d', '');
    }
  }

  frame(dt) {
    this.t += dt;
    const y = Math.max(0, this.pull.step(dt));
    const rec = this.recoil.step(dt);
    this.list.style.transform = y < 0.2 ? '' : `translateY(${y.toFixed(1)}px)`;
    this.drawShape(y, rec);
  }
}
fx.define('sakuga-pull-refresh', SakugaPullRefresh);
}
component(window.SakugaFX);
})();
