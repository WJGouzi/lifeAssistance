// 每次移动一整屏，手指松开后重新计时。保留纵向滚动和双指缩放。
function setupBriefingMetrics(panel) {
  const track = panel.querySelector('.metric-track');
  const dots = panel.nextElementSibling.children;
  const pages = Array.from(track.children);
  let current = 0, timer, drag, visible = false, endMotion;
  function schedule() {
    clearTimeout(timer);
    if (visible && !document.hidden && !drag) timer = setTimeout(() => move(1), 10000);
  }
  function layout() {
    track.style.transition = 'none';
    track.replaceChildren(pages[(current+2)%3], pages[current], pages[(current+1)%3]);
    track.style.transform = 'translateX(-100%)';
    pages.forEach((page, i) => {
      page.setAttribute('aria-hidden', String(i !== current));
      dots[i].classList.toggle('here', i === current);
    });
    endMotion = null;
  }
  function finish() {
    clearTimeout(endMotion);
    layout();
  }
  function move(step) {
    if (endMotion != null) finish();
    current = (current + step + 3) % 3;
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
    drag = { id: e.pointerId, x: e.clientX, y: e.clientY };
    panel.setPointerCapture(e.pointerId);
  });
  panel.addEventListener('pointermove', e => {
    if (drag?.id !== e.pointerId) return;
    const dx = e.clientX - drag.x;
    if (Math.abs(dx) <= Math.abs(e.clientY - drag.y)) return;
    const shift = Math.max(-1, Math.min(1, dx / panel.clientWidth));
    track.style.transform = 'translateX(' + ((shift - 1)*100) + '%)';
  });
  const release = e => {
    if (drag?.id !== e.pointerId) return;
    const dx = e.clientX - drag.x, dy = e.clientY - drag.y;
    drag = null;
    move(e.type === 'pointerup' && Math.abs(dx) > Math.max(26, Math.abs(dy)*1.3) ? -Math.sign(dx) : 0);
  };
  for (const type of ['pointerup', 'pointercancel', 'lostpointercapture']) panel.addEventListener(type, release);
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
