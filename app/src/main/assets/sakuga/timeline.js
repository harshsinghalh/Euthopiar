'use strict';
(() => {
  const s = document.querySelector('sakuga-slider');
  const track = s.shadowRoot.querySelector('.trk');
  const value = s.shadowRoot.querySelector('.val');
  let dragging = false, last = -1;
  function stamp(ms) {
    let t = Math.max(0, Math.floor(ms/1000));
    const h = Math.floor(t/3600);
    return (h ? h+':' : '') + String(Math.floor(t/60)%60).padStart(2,'0') + ':' + String(t%60).padStart(2,'0');
  }
  window.seekState = (amount, buffer, millis, down) => {
    if (amount !== last) {
      s.value = amount;
      if (last < 0) s.s.x = s.s.to;
      last = amount;
    }
    value.textContent = stamp(millis);
    value.style.opacity = down ? '1' : '0';
    const t = Math.min(100, Math.max(0,buffer/10000)) + '%';
    track.style.background = 'linear-gradient(90deg,#d2cffc '+t+',white '+t+')';
    if (dragging && !down) s.r.dispatchEvent(new Event('change'));
    dragging = down;
    return true;
  };
})();
