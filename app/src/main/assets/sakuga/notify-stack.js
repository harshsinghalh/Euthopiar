// Sakuga Itano Circus Notification Stack (<sakuga-notify-stack>):
// Continuous 60fps Itano Circus motion — incoming toast swoops on a corkscrew contrail & lands pixel-exact into slot 0 while siblings glide smoothly down;
// Clear All launches each real DOM toast from its exact (x, y, w, h, 0°) along 3 intersecting corkscrew contrails straight into synchronized mid-air Yoshinari bursts right at the missiles' tips!
(() => {
function component(fx) {
const { Spring, later, at, esc, itanoContrail, smokePlume, inkBurst, yutaponCubes, smokeRingWisp, kira, sfx } = fx;

const SEED = ['Build passed', 'PR #42 merged', 'Deploy ready'];
const EXTRA = ['Tests green', 'PR #43 merged', 'Release v2.1', 'Build passed'];

class SakugaNotifyStack extends fx.Base {
  static delegates = true;
  static css = `
    :host { display: inline-block; width: 224px; }
    .stage { position: relative; min-height: 184px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 10px; user-select: none; -webkit-user-select: none; }
    .body { position: relative; width: 100%; min-height: 142px; display: flex; flex-direction: column; justify-content: flex-start; padding-top: 2px; }
    .stack { width: 100%; display: flex; flex-direction: column; gap: 8px; }
    .toast { position: relative; width: 100%; padding: 10px 14px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 12px; background: var(--sk-card); color: var(--sk-ink); box-shadow: 4px 5px 0 var(--sk-soft); display: flex; align-items: center; justify-content: space-between; font: 800 13.5px/1.15 -apple-system, "Segoe UI", system-ui, sans-serif; will-change: transform; cursor: pointer; }
    .toast.ghost { visibility: hidden; pointer-events: none; }
    .toast .x { font-size: 13px; color: var(--sk-dim); font-weight: 800; }
    .toast:hover .x { color: var(--sk-acc); }
    .empty { position: absolute; left: 0; right: 0; top: 50%; margin-top: -22px; padding: 12px 16px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 13px; background: var(--sk-card); color: var(--sk-ink); box-shadow: 4px 5px 0 var(--sk-soft); text-align: center; font: 800 14px/1.15 -apple-system, "Segoe UI", system-ui, sans-serif; opacity: 0; pointer-events: none; transition: opacity .18s ease-out; will-change: transform, opacity; }
    .empty.show { opacity: 1; pointer-events: auto; }
    .acts { display: flex; gap: 8px; transition: opacity .16s; }
    .acts.dim { opacity: 0.25; pointer-events: none; }
    .clear { padding: 6px 14px; border: 0; border-radius: 999px; background: var(--sk-ink); color: var(--sk-card); font: 800 12px/1 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: pointer; transition: opacity .15s; }
    .clear.hide { display: none; }
    .add-btn { padding: 6px 12px; border: 2px solid var(--sk-ink); border-radius: 999px; background: var(--sk-card); color: var(--sk-ink); font: 700 12px/1 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: pointer; }
    .add-btn:hover { background: #efeeff; }
  `;

  render() {
    return `<div class="stage">
      <div class="body">
        <div class="stack" part="stack"></div>
        <div class="empty" part="empty">All caught up</div>
      </div>
      <div class="acts">
        <button class="clear" type="button">Clear all</button>
        <button class="add-btn" type="button">+ Incoming</button>
      </div>
    </div>`;
  }

  setup() {
    this.stage = this.$('.stage');
    this.body = this.$('.body');
    this.stack = this.$('.stack');
    this.emptyEl = this.$('.empty');
    this.clearBtn = this.$('.clear');
    this.acts = this.$('.acts');
    this.back = this.backLayer();
    this.items = [...SEED];
    this.nextExtra = 0;
    this.seq = 0;
    this.rowY = [];
    this.rowSy = [];
    this.emptySc = new Spring(0, 360, 20);
    this.renderStack();

    this.clearBtn.addEventListener('click', () => this.clearAll());
    this.$('.add-btn').addEventListener('click', () => this.incoming(EXTRA[this.nextExtra++ % EXTRA.length]));
  }

  renderStack(hideIdx = -1, slideFrom = 0, slideFromIdx = 0) {
    this.clearBtn.classList.toggle('hide', this.items.length === 0);
    this.emptyEl.classList.toggle('show', this.items.length === 0);
    if (this.items.length === 0) this.emptySc.to = 1;
    else { this.emptySc.x = 0; this.emptySc.to = 0; }

    this.stack.innerHTML = this.items.map((txt, i) => `<div class="toast${i === hideIdx ? ' ghost' : ''}" data-i="${i}" role="button" tabindex="0"><span>${esc(txt)}</span><span class="x" aria-hidden="true">×</span></div>`).join('');
    this.rowEls = this.$$('.toast');
    this.rowY = this.rowEls.map((_, i) => {
      const startY = i >= slideFromIdx && i !== hideIdx ? slideFrom : 0;
      const sp = new Spring(startY, 340, 22);
      sp.to = 0;
      return sp;
    });
    this.rowSy = this.rowEls.map(() => new Spring(1, 460, 16));
    this.rowEls.forEach((el) => {
      el.addEventListener('click', () => this.dismissOne(+el.dataset.i));
    });
  }

  // Smooth continuous incoming flight: existing rows glide smoothly down to make room while the new toast sweeps around the left flank on a billowing corkscrew contrail & lands pixel-exact into slot 0 at 0°!
  incoming(label = 'Tests green') {
    const n = ++this.seq;
    // Reserve slot 0 immediately (invisible placeholder) so siblings glide smoothly down from their exact old slots AND we have exact pixel landing coordinates!
    this.items = [label, ...this.items].slice(0, 3);
    this.emptyEl.classList.remove('show');
    this.acts.classList.remove('dim');
    this.renderStack(0, -48, 1);
    const slot0 = this.rowEls[0];
    const target = at(slot0);
    // Cubic Bézier swooping cleanly out around the left flank & gliding horizontally into exact slot 0 so smoke trails off the left edge (never obscuring label text!)
    const p0x = target.x - 168, p0y = target.y + 70;
    const p1x = target.x - 204, p1y = target.y - 44;
    const p2x = target.x - 118, p2y = target.y - 14;
    const p3x = target.x,       p3y = target.y;

    itanoContrail((u) => {
      const m = 1 - u;
      const bx = m * m * m * p0x + 3 * m * m * u * p1x + 3 * m * u * u * p2x + u * u * u * p3x;
      const by = m * m * m * p0y + 3 * m * m * u * p1y + 3 * m * u * u * p2y + u * u * u * p3y;
      const s = Math.sin(u * Math.PI);
      const rip = 10 * Math.sin(u * Math.PI * 3) * s;
      return [bx + rip * 0.4, by + rip];
    }, {
      width: 18, life: 0.50, flightFrac: 0.62, cardLabel: label, flames: false,
      cardW: target.w, cardH: target.h, startScale: 0.78, alignEnd: true, bankScale: 0.42, trailLayer: this.back,
      // Exact rAF-locked handoff at u = 1 (0ms drift!): real DOM toast appears with juicy landing squash while smoke disperses cleanly to the left!
      onArrive: () => {
        if (n !== this.seq) return;
        slot0.classList.remove('ghost');
        this.rowSy[0].x = 0.84; this.rowSy[0].to = 1;
      },
    });
    sfx('hyururu', target.x - 122, target.y - 102, { size: 96, rot: -0.14, life: 0.28 });
  }

  dismissOne(idx) {
    const el = this.rowEls[idx];
    const label = this.items[idx] || '';
    if (!el) return;
    const r = at(el);
    const endX = r.x + 124, endY = r.y - 92;

    itanoContrail((u) => {
      const loop = Math.sin(u * Math.PI);
      return [
        r.x + (endX - r.x) * u + Math.sin(u * Math.PI * 2) * 24 * loop,
        r.y + (endY - r.y) * u - Math.sin(u * Math.PI * 1.5) * 18 * loop,
      ];
    }, {
      width: 15, life: 0.46, flightFrac: 0.60, cardLabel: label, flames: true,
      cardW: r.w, cardH: r.h, endW: 132, endH: 32, alignStart: true,
      onArrive: () => {
        smokePlume(endX, endY, { ang: -0.78, startR: 4, len: 58, headR: 22, life: 0.30 });
        sfx('bon', endX, endY - 40, { size: 88, rot: -0.08, life: 0.30 });
      },
    });

    this.items.splice(idx, 1);
    this.renderStack(-1, 48, idx);
    if (this.items.length === 0) {
      this.emptySc.x = 0.76; this.emptySc.to = 1;
    }
  }

  // Smooth continuous CLEAR ALL: launches EACH real DOM toast from its exact (x, y, w, h, 0°) along 3 intersecting corkscrew contrails,
  // smoothly foreshortening into flaming missiles & detonating 3 synchronized Yoshinari bursts on the EXACT rAF arrival frame!
  clearAll() {
    if (!this.items.length) return;
    const n = ++this.seq;
    const rects = this.rowEls.map((el) => at(el));
    const labels = [...this.items];
    const c = at(this.body);

    // Clear list visually (keep empty card hidden until mid-air detonation clears!)
    this.items = [];
    this.stack.innerHTML = '';
    this.rowEls = [];
    this.clearBtn.classList.add('hide');
    this.acts.classList.add('dim');

    // 3 distinct wide-fanned continuous corkscrew paths from each card's exact (r.x, r.y) to 3 well-spaced mid-air detonation points!
    const targets = [
      { ex: c.x - 122, ey: c.y - 90,  kickX: -62, loopSign: -1, rad: 38 },
      { ex: c.x + 8,   ey: c.y - 124, kickX:  18, loopSign:  1, rad: 32 },
      { ex: c.x + 124, ey: c.y - 78,  kickX:  68, loopSign:  1, rad: 40 },
    ];
    rects.forEach((r, i) => {
      const tg = targets[i % targets.length];
      itanoContrail((u) => {
        const s = Math.sin(u * Math.PI);
        const a = tg.loopSign * u * Math.PI * 1.9;
        const bx = r.x + (tg.ex - r.x) * u + tg.kickX * s * (1 - u * 0.4);
        const by = r.y + (tg.ey - r.y) * u;
        return [bx + Math.sin(a) * tg.rad * s, by + (1 - Math.cos(a)) * (tg.rad * 0.36) * s];
      }, {
        width: 17, life: 0.50, flightFrac: 0.60, cardLabel: labels[i], flames: true,
        cardW: r.w, cardH: r.h, endW: 128, endH: 32, alignStart: true, bankScale: 0.54,
        // Exact frame-locked synchronized detonation on missile arrival (ZERO drift!)
        onArrive: i === 0 ? () => {
          if (n !== this.seq) return;
          inkBurst(c.x + 4, c.y - 76, { r: 74, spikes: 10, life: 0.28, doubleLayer: true, layer: this.back });
          rects.forEach((_, j) => {
            const tgj = targets[j % targets.length];
            const ang = Math.atan2(tgj.ey - c.y, tgj.ex - c.x);
            smokePlume(tgj.ex, tgj.ey, { ang, startR: 4, len: 54, headR: 28, life: 0.30 });
          });
          yutaponCubes(c.x, c.y - 72, { n: 5, speed: 185, size: 11.0, life: 0.30, grav: 170, spread: 56, focal: 175 });
          sfx('bon', c.x + 2, c.y + 62, { size: 132, rot: -0.06, life: 0.28 });

          // Smoothly glide "All caught up" into view as the smoke bursts finish clearing!
          later(230, () => {
            if (n !== this.seq) return;
            this.acts.classList.remove('dim');
            this.emptyEl.classList.add('show');
            this.emptySc.x = 0.76; this.emptySc.to = 1;
            const e = at(this.emptyEl);
            smokeRingWisp(e.x + 8, e.y - 24, { r: 28, life: 0.90 });
            kira(e.x + 54, e.y - 74, { r: 15, life: 0.82 });
            kira(e.x - 24, e.y - 44, { r: 9.5, life: 0.70 });
          });
        } : null,
      });
    });
    sfx('shubaba', c.x + 4, c.y + 88, { size: 108, rot: -0.07, life: 0.26 });

    this.emit('clear');
  }

  frame(dt) {
    for (let i = 0; i < (this.rowEls?.length || 0); i++) {
      const y = this.rowY[i].step(dt), sy = this.rowSy[i].step(dt);
      const still = Math.abs(y) < 0.2 && Math.abs(sy - 1) < 0.002;
      this.rowEls[i].style.transform = still ? '' : `translateY(${y.toFixed(1)}px) scale(${(1 + (1 - sy) * 0.16).toFixed(3)}, ${sy.toFixed(3)})`;
    }
    const es = Math.max(0, this.emptySc.step(dt));
    if (this.emptyEl.classList.contains('show')) {
      this.emptyEl.style.transform = Math.abs(es - 1) < 0.002 ? '' : `scale(${es.toFixed(3)})`;
    }
  }
}
fx.define('sakuga-notify-stack', SakugaNotifyStack);
}
component(window.SakugaFX);
})();
