// Sakuga Mecha-Lock Sortable List (<sakuga-sortable>):
// Full 60fps direct pointer drag-and-drop sorting (+ keyboard ArrowUp/ArrowDown + Demo swap button!):
// Grab & drag any row to lift in crisp 3D tilt (フワッ + airy dust wisps), scrub smoothly across siblings as hot-pink target brackets track live and crossed rows hop-smear out of the way,
// then release to slam-lock into the slot with symmetrical twin horizontal exhaust steam jets, 4 corner pink starburst wedges, 3D cubes & ガチャン!!
(() => {
function component(fx) {
const { Spring, clamp, later, at, esc, mechaExhaust, yutaponCubes, puff, windRibbon, kira, sfx } = fx;

const DEFAULT_ROWS = ['01 · Keyframes', '02 · In-betweens', '03 · Compositing'];
const SLOT_H = 58; // 48px row + 10px gap

class SakugaSortable extends fx.Base {
  static delegates = true;
  static css = `
    :host { display: inline-block; width: 224px; }
    .wrap { position: relative; display: flex; flex-direction: column; align-items: center; gap: 10px; user-select: none; -webkit-user-select: none; }
    .list { position: relative; width: 100%; display: flex; flex-direction: column; gap: 10px; }
    .item { position: relative; z-index: 2; width: 100%; height: 48px; padding: 0 14px; border: var(--sk-bw) solid var(--sk-ink); border-radius: 12px; background: var(--sk-card); color: var(--sk-ink); box-shadow: 4px 5px 0 var(--sk-soft); display: flex; align-items: center; gap: 10px; font: 800 13.5px/1 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: grab; touch-action: none; will-change: transform; transition: box-shadow .1s; }
    .item:focus-visible { outline: 3px solid var(--sk-acc); outline-offset: 2px; }
    .item.lifted { z-index: 10; box-shadow: 9px 14px 0 var(--sk-soft); cursor: grabbing; }
    .item.hop { z-index: 5; }
    .grip { display: grid; grid-template-columns: repeat(2, 4px); gap: 3px; flex: none; opacity: .88; }
    .grip i { width: 4px; height: 4px; border-radius: 50%; background: var(--sk-ink); display: block; }
    .target-br { position: absolute; z-index: 7; left: -6px; right: -6px; height: 56px; pointer-events: none; opacity: 0; transition: top .11s cubic-bezier(.22,1,.36,1), opacity .08s; }
    .target-br.show { opacity: 1; }
    .target-br svg { width: 100%; height: 100%; overflow: visible; }
    .target-br path { fill: none; stroke: var(--sk-acc); stroke-width: 3.6; stroke-linecap: square; }
    .foot { display: flex; align-items: center; gap: 8px; }
    .hint { font: 700 11px/1 -apple-system, "Segoe UI", system-ui, sans-serif; color: var(--sk-dim); }
    .demo-btn { padding: 6px 11px; border: 2px solid var(--sk-ink); border-radius: 9px; background: var(--sk-card); color: var(--sk-ink); font: 700 11.5px/1 -apple-system, "Segoe UI", system-ui, sans-serif; cursor: pointer; }
    .demo-btn:hover { background: #efeeff; }
  `;

  render() {
    return `<div class="wrap">
      <div class="list" part="list">
        <div class="target-br" aria-hidden="true">
          <svg viewBox="0 0 236 56" preserveAspectRatio="none">
            <path d="M14 2H2v12M222 2h12v12M2 42v12h12M234 42v12h-12"/>
          </svg>
        </div>
      </div>
      <div class="foot">
        <span class="hint">Drag rows</span>
        <button class="demo-btn" type="button">Demo swap ⇅</button>
      </div>
    </div>`;
  }

  setup() {
    this.list = this.$('.list');
    this.br = this.$('.target-br');
    this.back = this.backLayer();
    this.items = [...DEFAULT_ROWS];
    this.seq = 0;
    this.drag = null;
    this.rowEls = [];
    this.rx = [];
    this.ry = [];
    this.rrot = [];
    this.rsy = [];
    this.rebuildRows();

    this.$('.demo-btn').addEventListener('click', () => this.simulateSwap(0, 1));
  }

  rebuildRows() {
    this.list.querySelectorAll('.item').forEach((n) => n.remove());
    this.rowEls = this.items.map((label, i) => {
      const el = document.createElement('div');
      el.className = 'item';
      el.dataset.i = String(i);
      el.setAttribute('role', 'listitem');
      el.setAttribute('tabindex', '0');
      el.setAttribute('aria-label', `${label}, drag or press Arrow Up/Down to reorder`);
      el.innerHTML = `<span class="grip" aria-hidden="true"><i></i><i></i><i></i><i></i><i></i><i></i></span><span>${esc(label)}</span>`;
      this.bindRow(el);
      this.list.append(el);
      return el;
    });
    this.rx = this.rowEls.map(() => new Spring(0, 440, 22));
    this.ry = this.rowEls.map(() => new Spring(0, 420, 22));
    this.rrot = this.rowEls.map(() => new Spring(0, 360, 17));
    this.rsy = this.rowEls.map(() => new Spring(1, 500, 16));
  }

  bindRow(el) {
    el.addEventListener('pointerdown', (e) => {
      if (e.button !== 0 && e.pointerType === 'mouse') return;
      e.preventDefault();
      const fromIdx = +el.dataset.i;
      this.seq++; // cancel any demo swap in flight
      el.setPointerCapture && (() => { try { el.setPointerCapture(e.pointerId); } catch {} })();
      this.drag = {
        el,
        pointerId: e.pointerId,
        fromIdx,
        overIdx: fromIdx,
        startX: e.clientX,
        startY: e.clientY,
        lastY: e.clientY,
        dx: 0,
        dy: 0,
        active: false,
      };
    });

    el.addEventListener('pointermove', (e) => {
      const d = this.drag;
      if (!d || d.el !== el || d.pointerId !== e.pointerId) return;
      const rawDx = e.clientX - d.startX;
      const rawDy = e.clientY - d.startY;

      if (!d.active && Math.hypot(rawDx, rawDy) >= 4) {
        d.active = true;
        el.classList.add('lifted');
        this.rrot[d.fromIdx].to = -4.5;
        this.br.style.top = `${d.fromIdx * SLOT_H - 4}px`;
        this.br.classList.add('show');
        const ra = at(el);
        puff(ra.x - ra.w * 0.44, ra.y - 16, { size: 8.5, n: 3, vx: -16, vy: -12, life: 0.18, layer: this.back });
        puff(ra.x + ra.w * 0.46, ra.y + 12, { size: 7.5, n: 3, vx:  14, vy:  -6, life: 0.18, layer: this.back });
        sfx('fuwa', ra.x + 8, ra.y - 48, { size: 78, rot: -0.08, life: 0.18, col: fx.P.shade });
      }
      if (!d.active) return;

      const minY = -d.fromIdx * SLOT_H - 18;
      const maxY = (this.items.length - 1 - d.fromIdx) * SLOT_H + 18;
      d.dx = clamp(rawDx * 0.16, -14, 14);
      d.dy = clamp(rawDy, minY, maxY);
      const vy = e.clientY - d.lastY;
      d.lastY = e.clientY;
      // Direct zero-latency tracking under cursor with subtle dynamic velocity tilt
      this.rx[d.fromIdx].x = this.rx[d.fromIdx].to = d.dx;
      this.ry[d.fromIdx].x = this.ry[d.fromIdx].to = d.dy;
      this.rrot[d.fromIdx].to = clamp(-4.2 + vy * 0.28, -9.5, 4.5);

      const nextOver = clamp(Math.round(d.fromIdx + d.dy / SLOT_H), 0, this.items.length - 1);
      if (nextOver !== d.overIdx) {
        const dir = nextOver > d.overIdx ? 1 : -1;
        d.overIdx = nextOver;
        this.br.style.top = `${nextOver * SLOT_H - 4}px`;

        // Smoothly spring-shift every sibling & fire hop-smear wind ribbons on crossed rows!
        for (let i = 0; i < this.rowEls.length; i++) {
          if (i === d.fromIdx) continue;
          let targetY = 0;
          if (nextOver > d.fromIdx && i > d.fromIdx && i <= nextOver) targetY = -SLOT_H;
          else if (nextOver < d.fromIdx && i >= nextOver && i < d.fromIdx) targetY = SLOT_H;

          if (this.ry[i].to !== targetY) {
            this.ry[i].to = targetY;
            this.rowEls[i].classList.add('hop');
            this.rrot[i].x = dir * -9;
            this.rrot[i].to = 0;
            const rb = at(this.rowEls[i]);
            windRibbon(rb.x - rb.w * 0.42, rb.y + 12, { len: 110, ang: dir > 0 ? 2.65 : -2.65, curl: -0.7 * dir, thick: 8, life: 0.16 });
            windRibbon(rb.x + rb.w * 0.36, rb.y - 10, { len: 102, ang: dir > 0 ? 0.45 : -0.45, curl:  0.8 * dir, thick: 8, life: 0.16 });
          }
        }
      }
    });

    const finishDrag = (e) => {
      const d = this.drag;
      if (!d || d.el !== el || d.pointerId !== e.pointerId) return;
      this.drag = null;
      try { el.releasePointerCapture(e.pointerId); } catch {}
      el.classList.remove('lifted');
      this.br.classList.remove('show');
      if (!d.active) return;

      const { fromIdx, overIdx, dx, dy } = d;
      const residualY = dy - (overIdx - fromIdx) * SLOT_H;
      if (overIdx !== fromIdx) {
        this.commitMechaLock(fromIdx, overIdx, dx, residualY);
      } else {
        // Dropped back in same slot — crisp spring settle home
        this.rx[fromIdx].to = 0;
        this.ry[fromIdx].to = 0;
        this.rrot[fromIdx].to = 0;
        this.rsy[fromIdx].x = 0.90; this.rsy[fromIdx].to = 1;
      }
    };

    el.addEventListener('pointerup', finishDrag);
    el.addEventListener('pointercancel', finishDrag);

    // Keyboard sorting support (ArrowUp / ArrowDown)
    el.addEventListener('keydown', (e) => {
      const cur = +el.dataset.i;
      if (e.key === 'ArrowUp' && cur > 0) {
        e.preventDefault();
        this.simulateSwap(cur, cur - 1, true);
      } else if (e.key === 'ArrowDown' && cur < this.items.length - 1) {
        e.preventDefault();
        this.simulateSwap(cur, cur + 1, true);
      }
    });
  }

  // Commits a reorder cleanly from the exact release offset with full Mecha-Lock impact slam FX!
  commitMechaLock(fromIdx, toIdx, startX = 0, startY = 0, refocus = false) {
    const n = ++this.seq;
    const [moved] = this.items.splice(fromIdx, 1);
    this.items.splice(toIdx, 0, moved);
    this.rebuildRows();

    const locked = this.rowEls[toIdx];
    this.rx[toIdx].x = startX; this.rx[toIdx].to = 0;
    this.ry[toIdx].x = startY; this.ry[toIdx].to = 0;
    this.rsy[toIdx].x = 0.78;  this.rsy[toIdx].to = 1;
    if (refocus) locked.focus({ preventScroll: true });

    const rl = at(locked);
    mechaExhaust(rl.x, rl.y, rl.w * 0.5, { life: 0.28, layer: this.back });
    yutaponCubes(rl.x, at(this.rowEls[0]).y - 34, { n: 2, speed: 125, size: 10.5, life: 0.29, grav: 150, spread: 56, dir: -1.55, arc: 1.4, focal: 175 });
    yutaponCubes(rl.x, at(this.rowEls[this.rowEls.length - 1]).y + 38, { n: 3, speed: 125, size: 10.5, life: 0.29, grav: 160, spread: 64, dir: 1.55, arc: 1.4, focal: 175 });
    sfx('gachan', rl.x + 2, at(this.rowEls[0]).y - 54, { size: 138, rot: -0.07, life: 0.28 });

    later(320, () => {
      if (n !== this.seq || !this.rowEls[toIdx]) return;
      const rDone = at(this.rowEls[toIdx]);
      kira(rDone.x + rDone.w * 0.5 + 10, rDone.y - 16, { r: 17, life: 0.85 });
      kira(rDone.x + rDone.w * 0.5 + 22, rDone.y + 8,  { r: 9.5, life: 0.72 });
      kira(rDone.x - rDone.w * 0.5 - 10, rDone.y + 18, { r: 13, life: 0.78 });
    });

    this.emit('reorder', { items: [...this.items], from: fromIdx, to: toIdx });
  }

  // Programmatic / Demo swap preview (also driven by keyboard ArrowUp/Down)
  simulateSwap(fromIdx = 0, toIdx = 1, refocus = false) {
    if (this.drag?.active) return;
    if (fromIdx === toIdx || fromIdx < 0 || toIdx < 0 || fromIdx >= this.items.length || toIdx >= this.items.length) return;
    const n = ++this.seq;
    const a = this.rowEls[fromIdx], b = this.rowEls[toIdx];
    const ra = at(a), rb = at(b);
    const dy = (toIdx - fromIdx) * SLOT_H;

    // Beat 2: LIFT!
    a.classList.add('lifted');
    this.ry[fromIdx].to = -6;
    this.rrot[fromIdx].to = -5.2;
    puff(ra.x - ra.w * 0.44, ra.y - 16, { size: 8.5, n: 3, vx: -16, vy: -12, life: 0.18, layer: this.back });
    puff(ra.x + ra.w * 0.46, ra.y + 12, { size: 7.5, n: 3, vx:  14, vy:  -6, life: 0.18, layer: this.back });
    sfx('fuwa', ra.x + 8, ra.y - 48, { size: 82, rot: -0.08, life: 0.17, col: fx.P.shade });

    // Beat 3: DRAG ACROSS + SWAP SMEAR + PINK BRACKETS!
    later(185, () => {
      if (n !== this.seq) return;
      b.classList.add('hop');
      this.ry[fromIdx].to = dy * 0.78;
      this.rrot[fromIdx].to = -2.2;
      this.ry[toIdx].to = -dy;
      this.rrot[toIdx].x = -10; this.rrot[toIdx].to = 0;
      this.br.style.top = `${toIdx * SLOT_H - 4}px`;
      this.br.classList.add('show');
      windRibbon(rb.x - rb.w * 0.42, rb.y + 16, { len: 122, ang: 2.65, curl: -0.75, thick: 8.5, life: 0.17 });
      windRibbon(rb.x + rb.w * 0.36, rb.y - 12, { len: 112, ang: 0.45, curl:  0.85, thick: 8.5, life: 0.17 });
    });

    // Beat 4 → 5: MECHA LOCK SLAM!
    later(375, () => {
      if (n !== this.seq) return;
      this.br.classList.remove('show');
      const residualY = this.ry[fromIdx].x - dy;
      this.commitMechaLock(fromIdx, toIdx, 0, residualY, refocus);
    });
  }

  frame(dt) {
    for (let i = 0; i < this.rowEls.length; i++) {
      const isDragged = this.drag?.active && this.drag.fromIdx === i;
      const x = isDragged ? this.drag.dx : this.rx[i].step(dt);
      const y = isDragged ? this.drag.dy : this.ry[i].step(dt);
      const r = this.rrot[i].step(dt);
      const sy = this.rsy[i].step(dt);
      const liftSc = isDragged ? 1.03 : 1;
      const sx = (1 + (1 - sy) * 0.16) * liftSc;
      const syf = sy * liftSc;
      const still = !isDragged && Math.abs(x) < 0.2 && Math.abs(y) < 0.2 && Math.abs(r) < 0.08 && Math.abs(sy - 1) < 0.002;
      this.rowEls[i].style.transform = still ? '' : `translate(${x.toFixed(1)}px, ${y.toFixed(1)}px) rotate(${r.toFixed(2)}deg) scale(${sx.toFixed(3)}, ${syf.toFixed(3)})`;
    }
  }
}
fx.define('sakuga-sortable', SakugaSortable);
}
component(window.SakugaFX);
})();
