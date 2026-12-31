// 每次移动一整屏，手指松开后重新计时。保留纵向滚动和双指缩放。
function setupBriefingMetrics(panel) {
  const track = panel.querySelector('.metric-track');
  const pages = Array.from(track.children);
  const count = pages.length;
  if (count < 3) throw new Error('简报滑动区至少需要三组');
  let current = 0, timer, drag, visible = false, endMotion, moved = false;
  function schedule() {
    clearTimeout(timer);
    if (visible && !document.hidden && !drag) timer = setTimeout(() => move(1), 10000);
  }
  function layout() {
    track.style.transition = 'none';
    track.style.transform = 'translateX(-100%)';
    pages.forEach((page, i) => {
      const distance = (i - current + count) % count;
      page.hidden = distance > 1 && distance < count - 1;
      page.style.order = distance === count - 1 ? 0 : distance + 1;
      page.setAttribute('aria-hidden', String(i !== current));
      page.inert = i !== current;
    });
    endMotion = null;
  }
  function finish() {
    clearTimeout(endMotion);
    layout();
  }
  function move(step) {
    if (endMotion != null) finish();
    current = (current + step + count) % count;
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) {
      layout();
    } else {
      track.style.transition = 'transform 280ms ease-out';
      track.style.transform = 'translateX(' + (-100 - 100*step) + '%)';
      endMotion = setTimeout(finish, 330);
    }
    schedule();
  }
  panel.addEventListener('pointerdown', e => {
    if (!e.isPrimary || e.button !== 0) return;
    clearTimeout(timer);
    if (endMotion != null) finish();
    moved = false;
    drag = { id: e.pointerId, x: e.clientX, y: e.clientY };
    (e.target.closest('a') || panel).setPointerCapture(e.pointerId);
  });
  panel.addEventListener('pointermove', e => {
    if (drag?.id !== e.pointerId) return;
    const dx = e.clientX - drag.x;
    if (Math.abs(dx) > 7) moved = true;
    if (Math.abs(dx) <= Math.abs(e.clientY - drag.y)) return;
    const shift = Math.max(-1, Math.min(1, dx / panel.clientWidth));
    track.style.transform = 'translateX(' + ((shift - 1)*100) + '%)';
  });
  const release = e => {
    if (drag?.id !== e.pointerId) return;
    const dx = e.clientX - drag.x, dy = e.clientY - drag.y;
    moved ||= Math.abs(dx) > 7 || Math.abs(dy) > 7;
    drag = null;
    if (!moved) { layout(); schedule(); return; }
    move(e.type === 'pointerup' && Math.abs(dx) > Math.max(26, Math.abs(dy)*1.3) ? -Math.sign(dx) : 0);
  };
  for (const type of ['pointerup', 'pointercancel', 'lostpointercapture']) panel.addEventListener(type, release);
  panel.addEventListener('click', e => {
    if (moved && e.detail !== 0) e.preventDefault();
  }, true);
  panel.addEventListener('keydown', e => {
    if (!drag && (e.key === 'ArrowRight' || e.key === 'ArrowLeft')) {
      e.preventDefault();
      move(e.key === 'ArrowRight' ? 1 : -1);
    }
  });
  document.addEventListener('visibilitychange', schedule);
  new IntersectionObserver(([entry]) => {
    visible = entry.isIntersecting && entry.intersectionRatio >= 0.5;
    schedule();
  }, { threshold: [0, 0.5] }).observe(panel);
  const reset = () => { current = 0; drag = null; finish(); schedule(); };
  reset();
  return reset;
}
