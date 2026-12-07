const byId = id => document.getElementById(id);
const phoneScreen = document.querySelector('.screen-container');
const prefersLight = matchMedia('(prefers-color-scheme: light)');
const voiceBase = '../../../app/src/main/assets/voice_packs/';
const viewerBase = '../../../feature/feature-pc-trainer/src/main/assets/pelvic-floor/';
const pad = value => String(value).padStart(2, '0');

function restore(key, fallback) {
  try {
    return JSON.parse(localStorage.getItem('life-assistance-prototype:' + key)) ?? fallback;
  } catch {
    return fallback;
  }
}

function remember(key, value) {
  try {
    localStorage.setItem('life-assistance-prototype:' + key, JSON.stringify(value));
  } catch {
    // The demo also works with in-memory state when browser storage is blocked.
  }
}

function node(tag, content, className) {
  const element = document.createElement(tag);
  element.textContent = content ?? '';
  if (className) element.className = className;
  return element;
}

function button(label, action, className = 'chip') {
  const control = node('button', label, className);
  control.type = 'button';
  control.addEventListener('click', action);
  return control;
}

function logAction(message) {
  const entry = node('div', '', 'log-entry');
  entry.append(node('span', '[' + new Date().toTimeString().slice(0, 8) + ']', 'log-time'), message);
  byId('log-box').prepend(entry);
}

let currentPageId = 'page-home';
let themeMode = restore('theme', 'dark');
let profileGender = restore('gender', '');
let bioLockEnabled = restore('lock', true);
let privateOverview = restore('privacy', true);
let headsetConnected = true;
let originOption = null;
const originStates = restore('origin', {});
const originOptions = {startup: '自启动', power: '允许后台耗电'};

function goTo(pageId, message) {
  const nextPage = byId(pageId);
  if (!nextPage?.classList.contains('page')) return;
  if (currentPageId === 'page-train' && pageId !== currentPageId && session) return;
  if (currentPageId === 'page-tutorial' && pageId !== currentPageId) {
    clearTutorialTrial();
    byId('tut-visual-box').replaceChildren();
    delete byId('tut-visual-box').dataset.src;
  }
  if (currentPageId !== pageId) stopPreview();
  document.querySelectorAll('.overlay-mask.show, .sheet-mask.show').forEach(layer => layer.classList.remove('show'));
  document.querySelectorAll('.page').forEach(page => {
    page.classList.toggle('active', page === nextPage);
    page.classList.remove('blurred');
    page.inert = page !== nextPage;
  });
  currentPageId = pageId;
  if (location.hash !== '#' + pageId) history.replaceState({pageId}, '', '#' + pageId);
  nextPage.scrollTo(0, 0);
  if (pageId === 'page-tutorial') renderTutorial();
  if (pageId === 'page-pc-notify') renderReminders();
  if (pageId === 'page-plans') {
    browsedPlan = currentPlan ?? trainingPlans[0];
    draftCustom = {...custom};
    renderPlan();
  }
  if (message) logAction(message);
}

function showOverlay(id) {
  byId(currentPageId).classList.add('blurred');
  byId(id).classList.add('show');
}

function hideOverlay(id) {
  byId(currentPageId).classList.remove('blurred');
  byId(id).classList.remove('show');
}

function applyThemeMode() {
  document.body.classList.toggle('theme-light', themeMode === 'light' || (themeMode === 'system' && prefersLight.matches));
}

function setThemeMode(control, mode) {
  themeMode = mode;
  remember('theme', mode);
  for (const tab of byId('theme-mode-tabs').children) tab.classList.toggle('active', tab === control);
  applyThemeMode();
}

function setProfileGender(value) {
  profileGender = value;
  remember('gender', value);
  for (const tab of byId('profile-gender').children) {
    const selected = tab.dataset.gender === value;
    tab.classList.toggle('active', selected);
    tab.setAttribute('aria-pressed', String(selected));
  }
}

function renderOriginCheck() {
  for (const key of Object.keys(originOptions)) {
    const value = originStates[key];
    byId('origin-' + key).textContent = value === undefined ? '○ 待确认' : value ? '● 已开启' : '○ 未开启';
  }
}

function openOriginCheck(key) {
  originOption = key;
  byId('origin-title').textContent = originOptions[key];
  byId('origin-description').textContent =
    '此项状态由你确认。可在设备的「' + originOptions[key] + '」设置中查看生活助手的权限。';
  showOverlay('modal-origin-check');
}

function confirmOriginCheck(value) {
  originStates[originOption] = value;
  remember('origin', originStates);
  renderOriginCheck();
  hideOverlay('modal-origin-check');
}

function renderPrivacy() {
  byId('pc-lock-badge').hidden = !bioLockEnabled;
  byId('sim-bio-btn').textContent = '🔒 PC 肌隐私锁：' + (bioLockEnabled ? '开启' : '关闭');
  byId('privacy-chip').textContent = '隐私：' + (privateOverview ? '开启' : '关闭');
  const summary = byId('overview-line').lastElementChild;
  summary.textContent = privateOverview
    ? '今日待办：1 项习惯待完成'
    : '今日待办：PC 肌训练 1 项待完成';
  if (privateOverview) {
    byId('dashboard-plan').textContent = currentPlan ? '习惯进度 ' + completedDays.length + '/' + currentPlan.totalDays : '待设定习惯';
  } else {
    byId('dashboard-plan').textContent = currentPlan ? currentPlan.name + ' · ' + completedDays.length + '/' + currentPlan.totalDays + '天' : '未选择计划';
  }
}

function toggleBioSetting() {
  bioLockEnabled = !bioLockEnabled;
  remember('lock', bioLockEnabled);
  renderPrivacy();
}

function toggleDesensitize() {
  privateOverview = !privateOverview;
  remember('privacy', privateOverview);
  renderPrivacy();
}

function openPcTool() {
  if (bioLockEnabled) showOverlay('modal-bio');
  else goTo('page-pc-home');
}

function passBioLock() {
  hideOverlay('modal-bio');
  goTo('page-pc-home');
}

let savedNasDemo = restore('nas', null);
function renderNas() {
  const connected = !!savedNasDemo;
  byId('nas-badge').textContent = connected ? '已连接' : '未配置';
  byId('nas-badge').style.color = connected ? 'var(--accent)' : 'var(--amber)';
  byId('nas-configured-box').style.display = connected ? 'flex' : 'none';
  byId('nas-unconfigured-box').style.display = connected ? 'none' : 'flex';
  byId('home-nas-line').style.display = connected ? 'block' : 'none';
  byId('nas-saved-url').textContent = savedNasDemo?.url ?? '';
  byId('nas-sync-status').textContent = savedNasDemo?.lastBackup
    ? '上次成功备份 ' + new Date(savedNasDemo.lastBackup).toLocaleString('zh-CN', {hour12: false})
    : '尚未备份';
}

function saveNasConfig() {
  let url;
  try {
    url = new URL(byId('nas-url-input').value.trim());
    if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.search || url.hash) throw Error();
  } catch {
    byId('nas-error').textContent = '请输入完整的 HTTP 或 HTTPS WebDAV 目录，账号和密码请另填。';
    return;
  }
  url.pathname = url.pathname.replace(/\/+$/, '') + '/';
  const lastBackup = savedNasDemo?.url === url.href && !byId('nas-user-input').value && !byId('nas-pass-input').value
    ? savedNasDemo.lastBackup : null;
  savedNasDemo = {url: url.href, lastBackup};
  remember('nas', savedNasDemo);
  cancelNasEdit();
  logAction('演示：WebDAV 连接已验证并保存');
}

function editNasConfig() {
  byId('nas-url-input').value = savedNasDemo.url;
  byId('nas-unconfigured-box').style.display = 'flex';
  byId('nas-configured-box').style.display = 'none';
  byId('nas-cancel-edit').hidden = false;
}

function cancelNasEdit() {
  byId('nas-error').textContent = '';
  byId('nas-user-input').value = '';
  byId('nas-pass-input').value = '';
  byId('nas-cancel-edit').hidden = true;
  renderNas();
}

function backUpNasDemo() {
  if (!savedNasDemo) return;
  savedNasDemo.lastBackup = Date.now();
  remember('nas', savedNasDemo);
  renderNas();
  logAction('演示：生活助手 / PC肌训练 / backup.json 与 backup.md 已覆盖，两份文件内记录时间');
}

function exportBackupDemo() {
  const payloads = {pc_trainer: JSON.stringify({
    activePlanId: currentPlan?.id ?? null, completedDatesIso: completedDays, reminders
  })};
  const data = {schemaVersion: 1, exportedAtEpochMs: Date.now(), payloads};
  const url = URL.createObjectURL(new Blob([JSON.stringify(data, null, 2)], {type: 'application/json'}));
  const link = node('a');
  link.href = url;
  link.download = 'lifeAssistance-prototype-backup.json';
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
  logAction('已导出演示数据');
}

let voices = [...builtInVoices];
let selectedVoice = restore('voice', 'yujie_v5');
if (!voices.some(pack => pack.id === selectedVoice)) selectedVoice = 'yujie_v5';
let previewAudio = null;
let previewControl = null;

function stopPreview() {
  if (previewAudio) previewAudio.pause();
  if (previewControl) previewControl.textContent = '试听';
  previewAudio = null;
  previewControl = null;
}

function auditionVoice(pack, control) {
  const wasActive = previewControl === control;
  stopPreview();
  if (wasActive) return;
  const audio = new Audio(voiceBase + pack.id + '/preview.mp3');
  previewAudio = audio;
  previewControl = control;
  control.textContent = '停止';
  audio.addEventListener('ended', () => {
    if (previewAudio === audio) stopPreview();
  }, {once: true});
  audio.play().catch(() => {
    if (previewAudio !== audio) return;
    stopPreview();
    logAction('试听资源需通过本地服务加载');
  });
}

function selectVoicePack(pack, fromSheet) {
  stopPreview();
  selectedVoice = pack.id;
  if (!pack.local) remember('voice', selectedVoice);
  renderVoiceLists();
  if (fromSheet) closeVoicePickerModal();
  logAction('已选用 ' + pack.name);
}

function renderVoiceLists() {
  const selection = voices.find(pack => pack.id === selectedVoice) ?? voices[0];
  byId('pc-home-voice-chip').textContent = '🎙 ' + selection.name + ' ▾';
  byId('sys-voice-name').textContent = selection.name;
  for (const listId of ['voice-hub-list', 'voice-picker-list']) {
    const list = byId(listId);
    list.replaceChildren();
    for (const pack of voices) {
      const row = node('div', '', 'voice-row card');
      const label = node('div');
      label.append(node('strong', pack.emoji + ' ' + pack.title), node('p', pack.local ? '本地导入演示' : '内置离线', 'muted'));
      const controls = node('div', '', 'controls');
      if (!pack.local) controls.append(button('试听', event => auditionVoice(pack, event.currentTarget)));
      const choose = button(pack.id === selectedVoice ? '使用中' : '选用', () => selectVoicePack(pack, listId === 'voice-picker-list'));
      choose.setAttribute('aria-pressed', String(pack.id === selectedVoice));
      controls.append(choose);
      row.append(label, controls);
      list.append(row);
    }
  }
}

function openVoicePickerModal() {
  byId('modal-voice-picker').classList.add('show');
}

function closeVoicePickerModal() {
  stopPreview();
  byId('modal-voice-picker').classList.remove('show');
}

async function refreshOnlineManifest() {
  const status = byId('manifest-status-bar');
  status.textContent = '正在读取语音包清单…';
  try {
    const response = await fetch('../../../assets-src/voice-packs/manifest.json');
    if (!response.ok) throw Error('清单不可用');
    const manifest = await response.json();
    if (manifest.version < 5 || !Array.isArray(manifest.packs)) throw Error('清单版本不匹配');
    stopPreview();
    voices = [...manifest.packs, ...voices.filter(pack => pack.local)];
    renderVoiceLists();
    status.textContent = '下拉刷新 · 仓库清单 v' + manifest.version + ' · 共 ' + voices.length + ' 款';
  } catch {
    status.textContent = '下拉刷新 · 本地女声清单 v5 · 共 ' + voices.length + ' 款';
  }
}

function importVoiceDemo(input) {
  const file = input.files[0];
  if (!file) return;
  if (!/\.zip$/i.test(file.name)) {
    logAction('请选择 ZIP 文件');
    return;
  }
  const name = file.name.slice(0, -4);
  const pack = {id: 'local_' + Date.now(), emoji: '🎙', name, title: name, local: true};
  voices.push(pack);
  selectVoicePack(pack, false);
  byId('manifest-status-bar').textContent = '下拉刷新 · 共 ' + voices.length + ' 款';
  input.value = '';
}

let currentPlan = trainingPlans.find(plan => plan.id === restore('plan', null));
let browsedPlan = currentPlan ?? trainingPlans[0];
let completedDays = restore('completed', []);
let rpeDelta = restore('rpe', 0);
const custom = restore('custom-plan', {contract: 6, relax: 7, sets: 4, reps: 10});
let draftCustom = {...custom};
const rpeExerciseKinds = ['SLOW_HOLD', 'PYRAMID'];
const customFields = [
  ['contract', '收缩（秒）', 2, 30], ['relax', '放松（秒）', 2, 40],
  ['sets', '组数', 1, 8], ['reps', '每组次数', 1, 20]
];

function planDay(plan = currentPlan) {
  return plan ? Math.min(plan.totalDays, completedDays.length + 1) : 1;
}

function exercisesFor(plan, stage, parameters = custom) {
  if (plan.id !== 'custom') return stage.exercises;
  return [{name: '自定义节拍主训练', kind: 'SLOW_HOLD', ...parameters, rest: 15}];
}

function activeExercises(plan) {
  return exercisesFor(plan, currentStage(plan)).map(ex =>
    rpeDelta && rpeExerciseKinds.includes(ex.kind)
      ? {...ex, contract: Math.max(2, Math.min(35, ex.contract + rpeDelta))}
      : ex);
}

function currentStage(plan) {
  return plan.stages.find(stage => stage.end >= planDay(plan)) ?? plan.stages[0];
}

function stageDuration(exercises) {
  const seconds = exercises.reduce((total, ex) => total + ex.sets * ex.reps * (ex.contract + ex.relax) + (ex.sets - 1) * ex.rest, 0);
  return Math.floor(seconds / 60) + ' 分 ' + pad(seconds % 60) + ' 秒';
}

function renderPlan() {
  const tabs = byId('plan-tabs');
  tabs.replaceChildren(...trainingPlans.map(plan => {
    const tab = button(plan.tabLabel, () => {
      browsedPlan = plan;
      renderPlan();
    }, plan === browsedPlan ? 'tab active' : 'tab');
    tab.setAttribute('aria-pressed', String(plan === browsedPlan));
    return tab;
  }));
  const details = byId('plan-detail-card');
  details.replaceChildren(node('h2', browsedPlan.name, 'card-title'), node('p', browsedPlan.headline, 'muted'));
  if (browsedPlan.id === 'custom') {
    for (const [key, label, min, max] of customFields) {
      const row = node('div', '', 'row-between');
      row.append(node('span', label, 'muted'));
      const step = node('div', '', 'row-between');
      const adjust = value => {
        draftCustom[key] = Math.min(max, Math.max(min, draftCustom[key] + value));
        renderPlan();
      };
      const minus = button('−', () => adjust(-1));
      minus.setAttribute('aria-label', '减少' + label);
      const plus = button('＋', () => adjust(1));
      plus.setAttribute('aria-label', '增加' + label);
      step.append(minus, node('span', draftCustom[key]), plus);
      row.append(step);
      details.append(row);
    }
  }
  const samePlan = currentPlan === browsedPlan;
  if (samePlan) {
    const reset = node('button', '长按重置训练进度', 'chip plan-reset-button');
    reset.type = 'button';
    installPressAndHold(reset, 1200, () => showOverlay('modal-reset-progress'));
    details.append(reset);
  }
  const save = byId('plan-apply');
  const customChanged = browsedPlan.id === 'custom' && customFields.some(([key]) => draftCustom[key] !== custom[key]);
  save.disabled = samePlan && !customChanged;
  save.textContent = samePlan
    ? customChanged ? '保存自定义参数' : '已选择训练计划'
    : '设为当前训练计划';
  const cards = byId('plan-tut-card');
  cards.replaceChildren(node('h2', '分阶段课表', 'card-title'));
  for (const stage of browsedPlan.stages) {
    const section = node('section', '', 'plan-stage');
    const exercises = exercisesFor(browsedPlan, stage, draftCustom);
    section.append(node('strong', '第 ' + stage.start + '–' + stage.end + ' 天 · ' + stage.title, 'muted'),
      node('p', stage.posture + ' · ' + stageDuration(exercises), 'muted'));
    const list = node('ul');
    for (const ex of exercises) {
      const row = node('li');
      row.append(node('span', ex.name), node('span', ex.sets + ' 组 × ' + ex.reps + ' 次 · ' + ex.contract + 's / ' + ex.relax + 's', 'muted'));
      list.append(row);
    }
    section.append(list);
    cards.append(section);
  }
  const hints = node('details', '', 'card muted');
  hints.append(node('summary', '发力与训练提示'));
  for (const tutorial of browsedPlan.tutorials) hints.append(node('p', tutorial.title + '。' + tutorial.detail));
  cards.append(hints);
}

function renderPlanSummary() {
  byId('dashboard-progress').style.width = currentPlan ? 100 * completedDays.length / currentPlan.totalDays + '%' : '0';
  byId('pc-home-plan-badge').textContent = currentPlan ? currentPlan.name + ' · 第 ' + planDay() + '/' + currentPlan.totalDays + ' 天' : '未选择训练计划';
  const blocks = currentPlan && activeExercises(currentPlan);
  byId('pc-home-plan-sub').textContent =
    blocks ? '今日课表 · ' + blocks.map(ex => ex.name).join('、') + ' · ' + stageDuration(blocks) : '选择训练计划后查看今日课表';
  renderPrivacy();
}

function applySelectedPlan() {
  if (currentPlan !== browsedPlan) {
    currentPlan = browsedPlan;
    clearPlanProgress();
  }
  remember('plan', currentPlan.id);
  if (currentPlan.id === 'custom') {
    Object.assign(custom, draftCustom);
    remember('custom-plan', custom);
  }
  renderPlanSummary();
  goTo('page-pc-home', '已设为当前训练计划 · ' + currentPlan.name);
}

function clearPlanProgress() {
  completedDays = [];
  rpeDelta = 0;
  remember('completed', completedDays);
  remember('rpe', rpeDelta);
}

function resetTrainingProgress() {
  clearPlanProgress();
  hideOverlay('modal-reset-progress');
  renderPlanSummary();
  renderPlan();
  logAction('已重置当前训练计划进度');
}

function dateKey(date) {
  return date.getFullYear() + '-' + pad(date.getMonth() + 1) + '-' + pad(date.getDate());
}

function openCalendar() {
  const now = new Date();
  byId('calendar-title').textContent = '训练日历 · ' + now.getFullYear() + ' 年 ' + (now.getMonth() + 1) + ' 月';
  const grid = byId('calendar-grid');
  grid.replaceChildren(...'日一二三四五六'.split('').map(day => node('span', day, 'muted')));
  const start = new Date(now.getFullYear(), now.getMonth(), 1);
  for (let n = 0; n < start.getDay(); n++) grid.append(node('span'));
  const daysInMonth = new Date(now.getFullYear(), now.getMonth() + 1, 0).getDate();
  for (let day = 1; day <= daysInMonth; day++) {
    const date = new Date(now.getFullYear(), now.getMonth(), day);
    grid.append(node('span', day, completedDays.includes(dateKey(date)) ? 'done' : ''));
  }
  byId('calendar-cta').textContent = currentPlan ? '查看完整课表' : '去选择计划';
  byId('modal-calendar').classList.add('show');
}

const defaultReminders = [
  {id: 'morning', title: '早间提醒', time: '08:00', enabled: false},
  {id: 'noon', title: '午间提醒', time: '12:30', enabled: false},
  {id: 'night', title: '晚间提醒', time: '22:00', enabled: false}
];
let reminders = restore('reminders', defaultReminders.map(reminder => ({...reminder})));
let picker = null;
let revealedReminder = null;

function renderReminders() {
  byId('reminder-plan-hint').hidden = !!currentPlan;
  const list = byId('reminder-list');
  list.replaceChildren();
  const sorted = [...reminders].sort((a, b) => a.time.localeCompare(b.time));
  if (!sorted.length) list.append(node('p', '暂无提醒', 'card muted'));
  for (const reminder of sorted) {
    const row = node('div', '', 'reminder-row');
    row.dataset.time = reminder.time;
    const reveal = visible => {
      if (revealedReminder && revealedReminder !== row) {
        revealedReminder.classList.remove('reveal');
        revealedReminder.querySelector('.reminder-delete').hidden = true;
      }
      row.classList.toggle('reveal', visible);
      remove.hidden = !visible;
      revealedReminder = visible ? row : null;
    };
    const remove = button('删除', () => {
      reminders = reminders.filter(item => item.id !== reminder.id);
      remember('reminders', reminders);
      revealedReminder = null;
      renderReminders();
      logAction('已删除 ' + reminder.time + ' ' + reminder.title);
    }, 'reminder-delete');
    remove.hidden = true;
    remove.setAttribute('aria-label', '删除' + reminder.title);
    const front = node('div', '', 'reminder-front');
    let swipeOrigin = null;
    let swiped = false;
    front.addEventListener('pointerdown', event => {
      swipeOrigin = event.clientX;
      swiped = false;
    });
    front.addEventListener('pointerup', event => {
      if (swipeOrigin === null) return;
      const dx = event.clientX - swipeOrigin;
      const trigger = Math.abs(dx) > 32;
      if (trigger) reveal(dx < 0);
      swiped = trigger;
      swipeOrigin = null;
    });
    front.addEventListener('pointercancel', () => { swipeOrigin = null; });
    front.addEventListener('contextmenu', event => {
      event.preventDefault();
      reveal(!row.classList.contains('reveal'));
    });
    const edit = button('', () => {
      if (!swiped) openReminderPicker(reminder);
      swiped = false;
    }, 'reminder-edit');
    edit.addEventListener('keydown', event => {
      if (event.key === 'ArrowLeft') {
        reveal(true);
        remove.focus();
      }
    });
    edit.append(node('strong', reminder.time), node('span', reminder.title));
    const toggle = button('', () => {
      reminder.enabled = !reminder.enabled;
      toggle.classList.toggle('off', !reminder.enabled);
      toggle.setAttribute('aria-checked', String(reminder.enabled));
      remember('reminders', reminders);
      logAction('已' + (reminder.enabled ? '开启 ' : '关闭 ') + reminder.time + ' ' + reminder.title);
    }, 'switch' + (reminder.enabled ? '' : ' off'));
    toggle.setAttribute('role', 'switch');
    toggle.setAttribute('aria-label', reminder.title);
    toggle.setAttribute('aria-checked', String(reminder.enabled));
    front.append(edit, toggle);
    row.append(remove, front);
    list.append(row);
  }
}

function initializeWheel(id, part, limit) {
  const wheel = byId(id);
  wheel.setAttribute('aria-valuemin', '0');
  wheel.setAttribute('aria-valuemax', String(limit - 1));
  const slide = amount => {
    if (!picker || !amount) return;
    picker[part] = (picker[part] + amount + limit) % limit;
    paintWheel(wheel, part, limit);
    byId('reminder-error').textContent = '';
  };
  wheel.addEventListener('wheel', event => {
    event.preventDefault();
    slide(Math.sign(event.deltaY));
  }, {passive: false});
  wheel.addEventListener('keydown', event => {
    if (!['ArrowUp', 'ArrowDown'].includes(event.key)) return;
    event.preventDefault();
    slide(event.key === 'ArrowUp' ? -1 : 1);
  });
  let drag = null;
  wheel.addEventListener('pointerdown', event => {
    drag = {start: event.clientY, last: event.clientY, moved: false, offset: Number(event.target.dataset.offset ?? 0)};
    wheel.setPointerCapture(event.pointerId);
  });
  wheel.addEventListener('pointermove', event => {
    if (!drag) return;
    const delta = Math.trunc((drag.last - event.clientY) / 26);
    if (!delta) return;
    drag.last -= delta * 26;
    drag.moved = true;
    slide(delta);
  });
  wheel.addEventListener('pointerup', event => {
    if (drag && !drag.moved && Math.abs(drag.start - event.clientY) < 10) slide(drag.offset);
    drag = null;
  });
  wheel.addEventListener('pointercancel', () => { drag = null; });
}

function paintWheel(wheel, part, limit) {
  const value = picker[part];
  wheel.setAttribute('aria-valuenow', String(value));
  wheel.replaceChildren(...[-2, -1, 0, 1, 2].map(offset => {
    const item = node('span', pad((value + offset + limit) % limit), offset ? '' : 'selected');
    item.dataset.offset = offset;
    item.setAttribute('aria-hidden', 'true');
    return item;
  }));
}

function openReminderPicker(reminder = null) {
  const now = new Date();
  const [hour, minute] = reminder ? reminder.time.split(':').map(Number) : [now.getHours(), now.getMinutes()];
  picker = {reminder, hour, minute};
  byId('reminder-title').value = reminder?.title ?? '自定义提醒';
  byId('reminder-error').textContent = '';
  byId('reminder-save').textContent = reminder ? '保存' : '添加';
  paintWheel(byId('reminder-hour'), 'hour', 24);
  paintWheel(byId('reminder-minute'), 'minute', 60);
  byId('modal-reminder-picker').classList.add('show');
}

function closeReminderPicker() {
  byId('reminder-title').blur();
  byId('modal-reminder-picker').classList.remove('show');
  picker = null;
}

function saveReminder(event) {
  event.preventDefault();
  if (!picker) return;
  const {reminder, hour, minute} = picker;
  const time = pad(hour) + ':' + pad(minute);
  const preset = defaultReminders.find(item => item.id === reminder?.id);
  if (!preset && reminders.some(item => item !== reminder && item.time === time && !defaultReminders.some(base => base.id === item.id))) {
    byId('reminder-error').textContent = '该时间已有自定义提醒，请换个时间。';
    return;
  }
  const title = byId('reminder-title').value.trim() || preset?.title || '自定义提醒';
  if (reminder) Object.assign(reminder, {title, time});
  else reminders.push({id: 'custom-' + Date.now(), title, time, enabled: true});
  remember('reminders', reminders);
  closeReminderPicker();
  renderReminders();
  logAction((reminder ? '已保存 ' : '已添加 ') + time + ' ' + title);
}

const demoScenes = [
  ['pelvic-floor-training.html', '找准发力感', {
    male: '想象盆底深处轻轻向内向上提拉，留意发力与放松的变化。',
    female: '想象盆底轻轻向内向上托起，观察发力及自然放松的变化。'
  }],
  ['compensation.html', '3 秒防代偿自检法', {
    male: '观察腹部、臀部和大腿是否借力，保持自然呼吸。'
  }],
  ['breathing.html', '呼吸与盆底联动', {
    male: '呼气时观察盆底上提，吸气时观察盆底自然舒展。'
  }]
];
let tutorialBody = 'male';
let tutorialStep = 0;
let tutorialTrial = null;

function viewerUrl(file, body, mini = false) {
  return viewerBase + file + '?embed=1&body=' + body + (mini ? '&mini=1' : '');
}

function renderTutorial() {
  const [file, heading, copy] = demoScenes[tutorialStep];
  const box = byId('tut-visual-box');
  const url = viewerUrl(file, tutorialBody);
  byId('tut-visual-title').textContent = (tutorialBody === 'female' ? '女性' : '男性') + '盆底 3D 动画 · 拖拽旋转';
  if (box.dataset.src !== url) {
    const frame = node('iframe');
    frame.src = url;
    frame.title = '盆底三维教学';
    box.dataset.src = url;
    box.replaceChildren(frame);
  }
  byId('tut-content-card').replaceChildren(node('strong', heading, 'card-title'), node('p', copy[tutorialBody] ?? copy.male, 'muted'));
}

function setTutorialBody(body) {
  tutorialBody = body;
  for (const [index, control] of [...byId('tutorial-body').children].entries()) {
    control.setAttribute('aria-pressed', String((index === 1) === (body === 'female')));
  }
  renderTutorial();
}

function selectTutStep(step) {
  tutorialStep = step;
  [...byId('tut-tabs').children].forEach((tab, index) => tab.classList.toggle('active', index === step));
  renderTutorial();
}

function resetTutorialView() {
  const frame = byId('tut-visual-box').querySelector('iframe');
  try {
    if (frame.contentWindow.pelvicApp) {
      frame.contentWindow.pelvicApp.resetCamera();
      return;
    }
  } catch {
    // The parent cannot access a separate file:// origin.
  }
  frame.src = viewerUrl(demoScenes[tutorialStep][0], tutorialBody);
}

function clearTutorialTrial() {
  clearInterval(tutorialTrial);
  tutorialTrial = null;
  byId('tut-try-btn').textContent = '跟着 3D 动效试练 1 次（5 秒）';
}

function runTutorialTrial() {
  if (tutorialTrial) return;
  let seconds = 5;
  byId('tut-try-btn').textContent = '保持夹紧 · 还剩 5 秒';
  tutorialTrial = setInterval(() => {
    seconds -= 1;
    if (seconds === 0) {
      clearTutorialTrial();
      logAction('试练完成 · 放松');
    } else {
      byId('tut-try-btn').textContent = '保持夹紧 · 还剩 ' + seconds + ' 秒';
    }
  }, 1000);
}

let session = null;
let frameId = null;
let cancelTrainingHold = () => {};
let wasPausedOnStop = false;
const miniViewer = byId('train-mini');

function updateHeadset() {
  byId('headset-pill').classList.toggle('disconnected', !headsetConnected);
  byId('headset-dot').classList.toggle('red', !headsetConnected);
  byId('headset-text').textContent = headsetConnected ? '已连接蓝牙耳机' : '未连接耳机';
  byId('sim-hs-btn').textContent = '🎧 耳机：' + (headsetConnected ? '已连接' : '未连接');
}

function toggleHeadsetSim() {
  headsetConnected = !headsetConnected;
  updateHeadset();
  if (headsetConnected && byId('modal-headset-gate').classList.contains('show')) {
    connectHeadsetAndUnlock();
  } else if (session && session.phase !== 'complete') {
    if (headsetConnected) reconnectMidSession();
    else simulateDisconnectMidSession();
  }
}

function attemptStartTraining() {
  if (!currentPlan) {
    goTo('page-plans', '请先选择训练计划');
    return;
  }
  byId('start-training-detail').textContent = currentPlan.name + ' · 第 ' + planDay() + ' 天';
  showOverlay('modal-start-training');
}

function confirmTraining() {
  hideOverlay('modal-start-training');
  if (!headsetConnected) {
    showOverlay('modal-headset-gate');
    return;
  }
  startTraining();
}

function connectHeadsetAndUnlock() {
  headsetConnected = true;
  updateHeadset();
  hideOverlay('modal-headset-gate');
  startTraining();
}

function startTraining(directPreview = false) {
  if (session) return;
  const plan = currentPlan ?? (directPreview ? trainingPlans[0] : null);
  if (!plan) return;
  if (!headsetConnected) {
    if (directPreview) headsetConnected = true;
    else return;
  }
  updateHeadset();
  goTo('page-train');
  session = {plan, exercises: activeExercises(plan), phase: 'countdown', index: 0, rep: 1, set: 1,
    intro: 3, elapsed: 0, duration: 1000, lastTick: null, paused: false};
  byId('train-title').textContent = plan.name;
  byId('sim-complete-btn').hidden = false;
  showMiniViewer();
  renderTraining();
  frameId = requestAnimationFrame(tickTraining);
}

function setPhase(phase, seconds) {
  session.phase = phase;
  session.duration = seconds * 1000;
  session.elapsed = 0;
}

function advanceTraining() {
  const ex = session.exercises[session.index];
  switch (session.phase) {
    case 'countdown':
      session.intro -= 1;
      if (session.intro > 0) setPhase('countdown', 1);
      else setPhase('contract', ex.contract);
      break;
    case 'contract':
      setPhase('relax', ex.relax);
      break;
    case 'relax':
      if (session.rep < ex.reps) {
        session.rep += 1;
        setPhase('contract', ex.contract);
      } else if (session.set < ex.sets) {
        session.set += 1;
        session.rep = 1;
        setPhase('rest', ex.rest);
      } else if (session.index < session.exercises.length - 1) {
        session.index += 1;
        session.set = 1;
        session.rep = 1;
        setPhase('rest', 20);
      } else {
        finishTrainingDemo();
      }
      break;
    case 'rest':
      setPhase('contract', ex.contract);
      break;
  }
}

function tickTraining(now) {
  if (!session || session.phase === 'complete') return;
  if (!session.paused && session.lastTick !== null) {
    session.elapsed += Math.min(250, now - session.lastTick);
    if (session.elapsed >= session.duration) advanceTraining();
  }
  session.lastTick = now;
  renderTraining();
  if (session.phase !== 'complete') frameId = requestAnimationFrame(tickTraining);
}

function renderTraining() {
  const {exercises, phase, index, set, rep, intro, duration, elapsed, paused} = session;
  const exercise = exercises[index];
  const preparing = phase === 'countdown';
  const reverse = exercise.kind === 'REVERSE_RELAX';
  const fast = exercise.kind === 'QUICK_PULSE';
  const contracting = phase === 'contract';
  const working = phase === 'relax' || contracting;
  const labels = {countdown: '准备开始', contract: reverse ? '轻吸准备' : fast ? '⚡ 快收' : '▲ 夹紧',
    relax: reverse ? '深度舒展' : '▼ 放松', rest: '组间休息', complete: '训练完成'};
  byId('train-phase-title').textContent = labels[phase];
  byId('train-timer-text').textContent = preparing ? String(intro) : '00:' + (Math.max(0, duration - elapsed) / 1000).toFixed(1).padStart(4, '0');
  byId('train-ring-arc').style.strokeDashoffset = 502.6 * Math.min(1, elapsed / duration);
  byId('train-set-label').textContent = exercise.name + ' · 第 ' + set + '/' + exercise.sets + ' 组';
  byId('train-session-progress').textContent = '动作 ' + (index + 1) + '/' + exercises.length;
  byId('train-next-cue').textContent = contracting ? '下一拍：放松 ' + exercise.relax + 's' : '当前：' + labels[phase];
  byId('train-breath-cue').textContent = working && contracting && !reverse ? '呼气 · 向上提拉' : '保持自然呼吸';
  byId('train-mini-indicator').textContent = contracting && !reverse ? '▲' : '▼';
  byId('train-wave').classList.toggle('contracting', contracting);
  byId('train-wave').classList.toggle('relaxing', phase === 'relax');
  byId('train-pause-btn').textContent = paused ? '继续' : '暂停';
  byId('train-rep-label').textContent = '本组动作序列（' + exercise.reps + ' 次）';
  const reps = byId('train-reps');
  const repState = exercise.reps + ':' + rep;
  if (reps.dataset.state !== repState) {
    reps.dataset.state = repState;
    reps.replaceChildren(...Array.from({length: exercise.reps}, (_, i) =>
      node('span', '', 'rep-dot' + (i + 1 < rep ? ' done' : i + 1 === rep ? ' now' : ''))));
  }
}

function toggleTrainPause() {
  if (!session) return;
  session.paused = !session.paused;
  renderTraining();
}

function simulateDisconnectMidSession() {
  session.paused = true;
  renderTraining();
  showOverlay('modal-disconnect');
}

function reconnectMidSession() {
  headsetConnected = true;
  updateHeadset();
  hideOverlay('modal-disconnect');
  if (session) {
    session.paused = false;
    renderTraining();
  }
}

function installPressAndHold(control, duration, complete, onProgress = () => {}) {
  let startedAt = null;
  let animation = null;
  const cancel = () => {
    cancelAnimationFrame(animation);
    startedAt = null;
    onProgress(0);
  };
  const tick = now => {
    if (startedAt === null) return;
    const progress = Math.min(1, (now - startedAt) / duration);
    onProgress(progress);
    if (progress < 1) animation = requestAnimationFrame(tick);
    else {
      cancel();
      complete();
    }
  };
  const start = event => {
    if (startedAt !== null) return;
    event.preventDefault();
    if (event.pointerId !== undefined) control.setPointerCapture(event.pointerId);
    startedAt = performance.now();
    animation = requestAnimationFrame(tick);
  };
  control.addEventListener('pointerdown', start);
  for (const event of ['pointerup', 'pointercancel', 'blur']) control.addEventListener(event, cancel);
  control.addEventListener('keydown', event => {
    if (!event.repeat && [' ', 'Enter'].includes(event.key)) start(event);
  });
  control.addEventListener('keyup', cancel);
  return cancel;
}

function confirmStop() {
  if (!session || session.phase === 'complete') return;
  wasPausedOnStop = session.paused;
  session.paused = true;
  showOverlay('modal-confirm-stop');
}

function cancelStopConfirm() {
  hideOverlay('modal-confirm-stop');
  session.paused = wasPausedOnStop;
  renderTraining();
}

function showMiniViewer() {
  miniViewer.style.left = phoneScreen.clientWidth - 126 + 'px';
  miniViewer.style.top = '66px';
  miniViewer.hidden = false;
  const frame = byId('train-mini-frame');
  frame.src = viewerUrl('pelvic-floor-training.html', profileGender || 'male', true);
}

function closeMiniViewer() {
  miniViewer.hidden = true;
  byId('train-mini-frame').removeAttribute('src');
}

function enableMiniDrag() {
  const handle = byId('train-mini-handle');
  let drag = null;
  handle.addEventListener('pointerdown', event => {
    drag = {x: event.clientX - miniViewer.offsetLeft, y: event.clientY - miniViewer.offsetTop};
    handle.setPointerCapture(event.pointerId);
  });
  handle.addEventListener('pointermove', event => {
    if (!drag) return;
    const clip = (value, max) => Math.max(0, Math.min(value, max));
    miniViewer.style.left = clip(event.clientX - drag.x, phoneScreen.clientWidth - miniViewer.offsetWidth) + 'px';
    miniViewer.style.top = clip(event.clientY - drag.y, phoneScreen.clientHeight - miniViewer.offsetHeight) + 'px';
  });
  handle.addEventListener('lostpointercapture', () => { drag = null; });
}

function finishTrainingDemo() {
  if (!session) return;
  session.phase = 'complete';
  session.paused = true;
  cancelAnimationFrame(frameId);
  byId('sim-complete-btn').hidden = true;
  showOverlay('modal-rpe');
}

function submitRpe(choice) {
  if (currentPlan) {
    completedDays = [...new Set([...completedDays, dateKey(new Date())])];
    remember('completed', completedDays);
    const adjustment = choice === '太轻松' ? 1 : choice === '有点吃力' ? -1 : 0;
    rpeDelta = Math.max(-2, Math.min(3, rpeDelta + adjustment));
    remember('rpe', rpeDelta);
    if (currentPlan.id === 'custom' && adjustment) {
      custom.contract = adjustment > 0 ? Math.min(12, custom.contract + 1) : Math.max(2, custom.contract - 1);
      remember('custom-plan', custom);
    }
  }
  clearSession();
  renderPlanSummary();
  goTo('page-pc-home', '已提交体感 · ' + choice);
}

function clearSession() {
  cancelAnimationFrame(frameId);
  cancelTrainingHold();
  session = null;
  closeMiniViewer();
  byId('sim-complete-btn').hidden = true;
}

function stopAndExitTraining() {
  clearSession();
  goTo('page-pc-home', '已提前终止训练');
}

function setupPrototype() {
  const appearance = [...byId('theme-mode-tabs').children];
  setThemeMode(appearance[['dark', 'light', 'system'].indexOf(themeMode)] ?? appearance[0], themeMode);
  prefersLight.addEventListener('change', applyThemeMode);
  const savedColor = restore('accent', null);
  const customColor = restore('custom-accent', null);
  if (customColor) {
    accentPicker.saved = customColor;
    byId('custom-accent-dot').style.background = customColor;
  }
  if (savedColor && byId(savedColor.id)) {
    setAccentColor(byId(savedColor.id), savedColor.color, savedColor.dark, savedColor.glow, savedColor.soft, savedColor.name);
  }
  setProfileGender(profileGender);
  renderOriginCheck();
  renderNas();
  renderPlanSummary();
  renderVoiceLists();
  updateHeadset();
  initializeWheel('reminder-hour', 'hour', 24);
  initializeWheel('reminder-minute', 'minute', 60);
  enableMiniDrag();
  cancelTrainingHold = installPressAndHold(byId('train-stop'), 1200, confirmStop, progress => {
    byId('hold-fill-bar').style.width = progress * 100 + '%';
  });
  let pullStart = null;
  byId('page-voice-hub').addEventListener('touchstart', event => {
    pullStart = byId('page-voice-hub').scrollTop === 0 ? event.touches[0].clientY : null;
  }, {passive: true});
  byId('page-voice-hub').addEventListener('touchend', event => {
    if (pullStart !== null && event.changedTouches[0].clientY - pullStart > 65) refreshOnlineManifest();
    pullStart = null;
  }, {passive: true});
  document.addEventListener('keydown', event => {
    if (event.key !== 'Escape') return;
    if (currentPageId === 'page-train' || byId('modal-reminder-picker').classList.contains('show')) {
      event.preventDefault();
    } else if (byId('modal-custom-accent').classList.contains('show')) closeCustomAccent();
  });
  addEventListener('hashchange', () => {
    if (session) history.replaceState({}, '', '#page-train');
    else if (location.hash !== '#page-train') goTo(location.hash.slice(1));
  });
  const anchor = location.hash.slice(1);
  if (anchor === 'page-train') startTraining(true);
  else goTo(byId(anchor)?.classList.contains('page') ? anchor : 'page-home');
  logAction('原型已就绪');
}

setupPrototype();
