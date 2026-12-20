// 只适配生活助手内的简报主页面，复用站点的日期选择和推送设置接口。
(function install() {
  if (location.origin !== 'https://briefing.wjlhm.top' || window !== window.top) return;
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', install, { once: true });
    return;
  }
  const modal = document.getElementById('pushModal');
  const badge = document.querySelector('.masthead .ed-tag.morning, .masthead .ed-tag.evening');
  if (!modal || !badge || modal.dataset.appPicker) return;
  const fields = ['pushTime1', 'pushTime2'].map(id => modal.querySelector('#' + id));
  const save = modal.querySelector('#savePushBtn');
  const toast = document.getElementById('toast');
  if (!save || !toast || fields.some(field => !field)) return;
  modal.dataset.appPicker = 'true';

  const edition = badge.classList.contains('evening') ? 1 : 0;
  const label = badge.textContent.split('·')[0].trim();
  const validTime = /^(?:[01]\d|2[0-3]):[0-5]\d$/;
  let revision = 0;
  let draft = modal.hidden ? null : fields.map(field => field.value);
  let saved = null;
  let toastTimer;

  function showToast(message) {
    clearTimeout(toastTimer);
    toast.textContent = message;
    toast.classList.add('show');
    toastTimer = setTimeout(() => toast.classList.remove('show'), 2600);
  }

  function applySettings(settings) {
    if (!Array.isArray(settings.times) || !validTime.test(settings.times[edition])) return;
    saved = settings;
    badge.textContent = label + ' · ' + settings.times[edition];
  }

  // 首次读取前隐藏模板时间。旧请求和读取失败均不覆盖最近确认的时刻。
  badge.textContent = label;
  async function refreshHeader() {
    const current = ++revision;
    try {
      const response = await fetch('/api/push-settings', { cache: 'no-store' });
      if (!response.ok) return;
      const settings = await response.json();
      if (current === revision) applySettings(settings);
    } catch (_) { /* 断网时保留已确认值 */ }
  }
  refreshHeader();
  window.addEventListener('pageshow', event => { if (event.persisted) refreshHeader(); });
  document.addEventListener('visibilitychange', () => {
    if (!document.hidden && modal.hidden) refreshHeader();
  });

  fields.forEach((field, index) => {
    const value = field.value;
    field.type = 'button';
    field.value = value;
    Object.assign(field.style, {
      width: '130px', textAlign: 'left', color: 'var(--ink)', fontVariantNumeric: 'tabular-nums',
      backgroundImage: 'linear-gradient(45deg, transparent 50%, currentColor 50%), linear-gradient(135deg, currentColor 50%, transparent 50%)',
      backgroundSize: '5px 5px', backgroundPosition: 'right 15px center, right 10px center', backgroundRepeat: 'no-repeat'
    });
    field.addEventListener('click', () => {
      if (modal.hidden || !draft || !validTime.test(field.value)) return;
      const time = window.prompt('briefing:' + field.id, field.value);
      if (!time || !validTime.test(time)) return;
      field.value = time;
      draft[index] = time;
    });
  });

  // 站点在切换日期策略或星期时重新渲染时刻，恢复已经选定的本次草稿。
  new MutationObserver(() => {
    draft = modal.hidden ? null : fields.map(field => field.value);
  }).observe(modal, { attributes: true, attributeFilter: ['hidden'] });
  modal.addEventListener('click', event => {
    if (draft && event.target.closest('[data-pmode],[data-pday]')) {
      fields.forEach((field, i) => { field.value = draft[i]; });
    }
  });

  // 原网页遇到非 2xx 响应也会关闭面板并提示成功。这里只接管保存按钮，避免重复提交。
  save.addEventListener('click', async event => {
    event.stopImmediatePropagation();
    event.preventDefault();
    if (!draft || save.disabled) return;
    const mode = modal.querySelector('[data-pmode].active')?.dataset.pmode;
    const days = Array.from(modal.querySelectorAll('[data-pday].active'), b => Number(b.dataset.pday));
    const times = fields.map(field => field.value);
    if (!mode || (mode === 'custom' && !days.length)) return showToast('请选择推送日期');
    if (!times.every(time => validTime.test(time)) || times[0] >= '16:00' || times[1] < '16:00') {
      return showToast('请检查早报和晚报时间');
    }
    const skipHolidays = mode === 'workdays' || (mode === 'custom' && !!saved?.skipHolidays);
    ++revision;
    save.disabled = true;
    modal.inert = true;
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 15000);
    try {
      const response = await fetch('/api/push-settings', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ version: 2, mode, days, times, skipHolidays }),
        signal: controller.signal
      });
      if (!response.ok) throw new Error();
      const settings = await response.json();
      const matchedDays = mode !== 'custom' || (Array.isArray(settings.days) &&
        days.length === settings.days.length && days.every(day => settings.days.includes(day)));
      if (settings.mode !== mode || !matchedDays || !Array.isArray(settings.times) ||
          times.some((time, i) => settings.times[i] !== time)) throw new Error();
      applySettings(settings);
      modal.hidden = true;
      showToast('推送设置已保存');
      window.prompt('briefing:settingsSaved', '');
    } catch (_) {
      showToast('未能确认保存，请重试');
    } finally {
      clearTimeout(timeout);
      modal.inert = false;
      save.disabled = false;
    }
  }, true);
})();
