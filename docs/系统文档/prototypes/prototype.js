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

function goTo(pageId, message, {collapse = false, keepScroll = false, toolParent = 'page-sys-settings', preserveSubView = false} = {}) {
  const nextPage = byId(pageId);
  if (!nextPage?.classList.contains('page')) return;
  if ((pageId.startsWith('page-pc-') || ['page-plans', 'page-tutorial', 'page-train'].includes(pageId)) &&
      !canOpenPrototypeTool('pc-trainer')) return;
  if (pageId === 'page-daily-briefing' && !canOpenPrototypeTool('daily-briefing')) return;
  if (pageId === shoulderCare.page && !canOpenPrototypeTool('neck_shoulder_care')) return;
  if (pageId === knowledgeBase.pageId && !canOpenPrototypeTool('knowledge_base')) return;
  if (pageId === dietGuide.pageId && !canOpenPrototypeTool('diet_guide')) return;
  if (currentPageId === shoulderCare.page && pageId !== currentPageId && shoulderCare.active()) {
    shoulderCare.back();
    return;
  }
  if (currentPageId === 'page-train' && pageId !== currentPageId && session && !collapse) return;
  if (currentPageId === 'page-tool-management') {
    if (pageId === currentPageId && toolSheet) return;
    if (pageId !== currentPageId && requestToolManagementExit(() => goTo(pageId, message, {collapse, keepScroll, toolParent}))) return;
  }
  if (currentPageId === 'page-tutorial' && pageId !== currentPageId) {
    clearTutorialTrial();
    byId('tut-visual-box').replaceChildren();
    delete byId('tut-visual-box').dataset.src;
  }
  if (currentPageId !== pageId) {
    if (byId('modal-voice-picker').classList.contains('show')) closeVoicePickerModal({restoreFocus:false});
    else stopPreview();
    if (byId('modal-reminder-picker').classList.contains('show')) closeReminderPicker({restoreFocus:false});
  }
  if (currentPageId === 'page-tool-management' && pageId !== currentPageId) {
    closeToolManagementSheet();
    cancelManagedToolDrag();
    setToolEditing(false);
  }
  if (pageId === 'page-tool-management' && currentPageId !== pageId) toolManagementParent = toolParent;
  if (byId('briefing-schedule').classList.contains('show')) closeBriefingSchedule();
  document.querySelectorAll('.overlay-mask.show, .sheet-mask.show').forEach(layer => layer.classList.remove('show'));
  document.querySelectorAll('.page').forEach(page => {
    page.classList.toggle('active', page === nextPage);
    page.classList.remove('blurred');
    page.inert = page !== nextPage;
  });
  const previousPageId = currentPageId;
  currentPageId = pageId;
  if (previousPageId === shoulderCare.page && pageId !== previousPageId) shoulderCare.exit();
  if (pageId === shoulderCare.page && previousPageId !== pageId) shoulderCare.home();
  if (pageId === knowledgeBase.pageId && previousPageId !== pageId) knowledgeBase.enter({ preserveSubView });
  if (pageId === dietGuide.pageId) dietGuide.open();
  if (pageId === 'page-home') dietGuide.syncHomeCard();
  if (location.hash !== '#' + pageId) history.replaceState({pageId}, '', '#' + pageId);
  if (!keepScroll) nextPage.scrollTo(0, 0);
  renderTrainingViewport();
  if (pageId === 'page-tutorial') renderTutorial();
  if (pageId === 'page-pc-notify') renderReminders();
  if (pageId === 'page-role-settings') shoulderCare.renderRoleSettings();
  if (pageId === 'page-plans') {
    const audience = profileGender || 'male';
    const familyId = currentPlan?.familyId ?? currentPlan?.id ?? 'beginner';
    previewPlan(trainingPlans.find(plan => plan.audience === audience && plan.familyId === familyId));
    renderPlan();
  }
  if (message) logAction(message);
  return true;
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
  if (session) return;
  profileGender = value;
  remember('gender', value);
  for (const tab of byId('profile-gender').children) {
    const selected = tab.dataset.gender === value;
    tab.classList.toggle('active', selected);
    tab.setAttribute('aria-pressed', String(selected));
  }
  renderPlanSummary();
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
  const privacyButton = byId('overview-privacy');
  privacyButton.setAttribute('aria-pressed', String(privateOverview));
  privacyButton.title = privateOverview ? '隐私已开启' : '隐私已关闭';
  byId('overview-eye-closed').toggleAttribute('hidden', !privateOverview);
  byId('overview-eye-open').toggleAttribute('hidden', privateOverview);
  const summary = byId('overview-line').lastElementChild;
  summary.textContent = privateOverview
    ? '今日待办：1 项习惯待完成'
    : '今日待办：PC 肌训练 1 项待完成';
  const plan = eligiblePlan();
  const total = plan?.totalDays ?? 0;
  const completed = Math.min(completedDays.length, total);
  const days = completed + '/' + total;
  byId('dashboard-plan').textContent = privateOverview
    ? (plan ? '习惯进度 ' + days : '待设定习惯')
    : (plan ? plan.name + ' · ' + days + '天' : '未启用计划');
  byId('dashboard-progress').style.width = (total > 0 ? 100 * completed / total : 0) + '%';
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

/* --- 每日简报原型交互 --- */
let briefingLatest = restore('briefing-latest', 'morning');
let briefingReadToday = restore('briefing-opened', '') === briefingLatest;
let briefingDay = 'sun';
const briefingDays = {
  sun: ['12月20日 星期日', '农历十一月十二', '', false],
  term: ['12月22日 星期二', '农历十一月十四', '冬至', true],
  holiday: ['1月1日 星期四', '农历十一月十三', '元旦 · 假期首日', true],
  makeup: ['1月4日 星期日', '农历十一月十六', '元旦调休 · 补班', true],
};
const resetMetrics = setupBriefingMetrics(byId('briefing-view-latest').querySelector('.tickers'));
function resetBriefingMetrics() {
  byId('demo-shanghai').innerHTML = briefingDay === 'term'
    ? '<span>上证指数·前收</span><strong>3,620.00</strong><em class="up">+0.10% ↑</em>'
    : '<span>COMEX 白银</span><strong>45.23</strong><em class="down">−0.36% ↓</em>';
  const [label, value, detail] = {
    sun: ['距元旦', '12 天', '连休 3 天'],
    term: ['距元旦', '10 天', '连休 3 天'],
    holiday: ['元旦假期', '第 1 天', '共 3 天'],
    makeup: ['距春节', '42 天', '连休 9 天'],
  }[briefingDay];
  byId('holiday-countdown').innerHTML = `<span>${label}</span><strong>${value}</strong><em>${detail}</em>`;
  resetMetrics();
}
resetBriefingMetrics();
function previewBriefingDay(day) {
  briefingDay = day;
  resetBriefingMetrics();
  briefingViewMode = 'latest';
  syncBriefingView();
  goTo('page-daily-briefing', '日期与油价显示示例，天气和金价为示例值');
  byId('briefing-web-scroll').scrollTo(0, 0);
}
function markLatestViewed() {
  if (briefingOfflineSim || briefingViewMode !== 'latest') return;
  briefingReadToday = true;
  remember('briefing-opened', briefingLatest);
  renderBriefingHomeCard();
}
let briefingOfflineSim = false;
let briefingViewMode = 'latest'; // 'latest' | 'archive' | 'snapshot'
let briefingCategory = 'finance';
let briefingVotes = restore('briefing-votes', {});
let currentBriefingArticle = null;

let scheduleDraft;
function readBriefingSchedule() {
  return restore('briefing-schedule', {mode:'daily',days:[1,2,3,4,5],times:['08:17','21:30']});
}
function openBriefingSchedule() {
  scheduleDraft = readBriefingSchedule();
  scheduleDraft.times.forEach((time,i) => byId('briefing-time-'+i).textContent = time);
  const days = byId('briefing-days');
  days.replaceChildren(...Array.from('一二三四五六日', (label,index) => {
    const day = (index + 1) % 7;
    const option = button('周'+label, () => {
      const selected = scheduleDraft.days;
      if (selected.includes(day)) {
        if (selected.length === 1) return;
        selected.splice(selected.indexOf(day),1);
      } else selected.push(day);
      option.setAttribute('aria-pressed', selected.includes(day));
    },'day-chk');
    option.setAttribute('aria-pressed', scheduleDraft.days.includes(day));
    return option;
  }));
  setBriefingPolicy(scheduleDraft.mode);
  byId('briefing-site-header').inert = byId('briefing-web-scroll').inert = true;
  byId('briefing-schedule').classList.add('show');
  byId('briefing-schedule').querySelector('button').focus();
}

function setBriefingPolicy(mode) {
  scheduleDraft.mode = mode;
  byId('briefing-days').hidden = mode !== 'custom';
  byId('briefing-schedule').querySelectorAll('[data-policy]').forEach(b =>
    b.setAttribute('aria-pressed', b.dataset.policy === mode));
}

function editBriefingTime(index) {
  const field = index === 0 ? '早报更新时间' : '晚报更新时间';
  openReminderPicker({time:scheduleDraft.times[index]}, {field, onTime: time => {
    if (index === 0 && time >= '16:00') return '早报请选择 00:00–15:59';
    if (index === 1 && time < '16:00') return '晚报请选择 16:00–23:59';
    scheduleDraft.times[index] = time;
    byId('briefing-time-'+index).textContent = time;
  }});
}

function closeBriefingSchedule() {
  byId('briefing-site-header').inert = byId('briefing-web-scroll').inert = false;
  byId('briefing-schedule').classList.remove('show');
  byId('briefing-push').focus();
}

function saveBriefingSchedule() {
  remember('briefing-schedule', scheduleDraft);
  byId('briefing-edition-time').textContent = scheduleDraft.times[briefingLatest === 'evening' ? 1 : 0];
  closeBriefingSchedule();
  showBriefingToast('推送设置已保存');
}

const briefingSampleItems = {
  finance: [
    {
      id: 'fin2',
      title: '年末消费电子换新补贴扩容，多地数码品类纳入线上直补',
      summary: '多省市公布年末促消费补充细则，支持线上渠道即时核销，覆盖平板、穿戴与智能家居设备。',
      source: '每日经济新闻',
      host: 'www.nbd.com.cn',
      url: 'https://www.nbd.com.cn/articles/2026-12-08/subsidy',
    },
  ],
  tech: [
    {
      id: 'tech1',
      title: 'Android WebView 新版优化低内存保活机制，多页签切换掉帧率下降',
      summary: '新版本在主进程与渲染进程间改进了可见性调度策略，混合模式应用在返回上一页时滚动状态恢复更稳定。',
      source: '少数派',
      host: 'sspai.com',
      url: 'https://sspai.com/post/android-webview-2026',
    },
  ],
  github: [
    {
      id: 'gh1',
      title: 'open-briefing/reader-kit · ★ 4.2k',
      summary: '面向静态个人简报的轻量级阅读与归档组件，零后端依赖，支持本地投票记录与多端排版适配。',
      source: 'GitHub',
      host: 'github.com',
      url: 'https://github.com/open-briefing/reader-kit',
    },
  ],
  skill: [
    {
      id: 'sk1',
      title: 'daily-digest-dedup（社区）',
      summary: '自动比对近 14 天历史简报 JSON，对新闻 URL、GitHub 仓库和旅行路线做跨天去重校验。',
      source: '社区 Skill',
      host: 'github.com',
      url: 'https://github.com/skills/daily-digest-dedup',
    },
  ],
};

function renderBriefingHomeCard() {
  const badge = byId('briefing-status-badge');
  if (!badge) return;
  badge.hidden = briefingReadToday;
  badge.textContent = briefingReadToday ? '' : '今天 08:30';
  badge.classList.remove('done');
}

function renderBriefingNews() {
  const list = byId('briefing-news-list');
  if (!list) return;
  list.replaceChildren();
  const items = briefingSampleItems[briefingCategory] || [];
  for (const item of items) {
    const vote = briefingVotes[item.id];
    const card = node('div', '', 'bf-news-card' + (vote === 'down' ? ' disliked' : ''));
    const title = node('div', item.title, '');
    title.style.cssText = 'font-size:13px;font-weight:700;line-height:1.4;';
    const summary = node('div', item.summary, 'muted');
    summary.style.cssText = 'font-size:11px;line-height:1.5;';
    const foot = node('div', '', 'bf-news-foot');
    const source = node('span', vote === 'down' ? '已记录 · 下次少推' : item.source);
    const votes = node('div', '', 'bf-vote-group');
    const likeBtn = button('👍', () => voteBriefingItem(item.id, 'up'), 'bf-vote-btn' + (vote === 'up' ? ' liked' : ''));
    const downBtn = button('👎', () => voteBriefingItem(item.id, 'down'), 'bf-vote-btn' + (vote === 'down' ? ' disliked' : ''));
    const openBtn = button('原文 ↗', () => openBriefingArticle(item), 'bf-link-btn');
    votes.append(likeBtn, downBtn, openBtn);
    foot.append(source, votes);
    card.append(title, summary, foot);
    list.append(card);
  }
}

function voteBriefingItem(id, dir) {
  briefingVotes[id] = briefingVotes[id] === dir ? null : dir;
  remember('briefing-votes', briefingVotes);
  renderBriefingNews();
  logAction('每日简报投票：' + id + ' -> ' + (briefingVotes[id] || '取消'));
}

function switchBriefingCategory(btn, cat) {
  briefingCategory = cat;
  for (const tab of byId('briefing-cat-tabs').children) tab.classList.toggle('active', tab === btn);
  renderBriefingNews();
}

function pulseBriefingProgress() {
  const bar = byId('briefing-progress-bar');
  if (!bar) return;
  bar.style.opacity = '1';
  bar.style.width = '45%';
  setTimeout(() => { bar.style.width = '100%'; }, 120);
  setTimeout(() => { bar.style.opacity = '0'; bar.style.width = '0%'; }, 420);
}

function syncBriefingView() {
  const evening = briefingLatest === 'evening' && briefingDay === 'sun' && briefingViewMode !== 'snapshot';
  byId('temp-delta').innerHTML = evening ? '<span>明日最高温</span><strong>升 1℃</strong><em>最高 9℃</em>' : '<span>今日最高温</span><strong>降 3℃</strong><em>最高 8℃</em>';
  const [date, lunar, festival, oil] = briefingDays[briefingDay];
  const page = byId('briefing-view-latest');
  page.querySelector('.masthead-meta strong').textContent = date;
  page.querySelector('.masthead-meta span').textContent = lunar;
  byId('briefing-festival').hidden = !festival;
  byId('briefing-festival').textContent = festival;
  page.querySelector('.hero-oil').hidden = !oil;
  byId('briefing-next-heading').textContent = (oil ? '02' : '01') + (evening ? '  晚间复盘' : '  头版深读');
  page.querySelector('.masthead h1').textContent = evening ? '今夜慢看' : '早安，成都';
  page.querySelector('.ed-tag').className = 'ed-tag ' + (evening ? 'evening' : 'morning');
  page.querySelector('.ed-tag').firstChild.textContent = evening ? '🌙 晚报 · ' : '☀️ 早报 · ';
  page.querySelector('.dash-card').classList.toggle('evening', evening);
  page.querySelector('.limit-box span').textContent = evening ? '明日限行' : '今日限行';
  page.querySelector('.limit-box b').textContent = evening ? '1 / 6' : briefingDay === 'term' ? '2 / 7' : '不限行';
  page.querySelector('.wx-temp').textContent = evening ? '6°' : '−1°';
  page.querySelector('.wx-advice').textContent = evening ? '明早出门偏冷，午后稍暖。明天降雨概率较低，通勤可穿保暖外套。' : '早晚偏冷，午后稍有回暖。出门带一件挡风的厚外套，方便随气温增减。';
  page.querySelector('.wx-info b').textContent = evening ? '成都 · 明日晴转阴 0°~9°' : '成都 · 晴 -1°~8°';
  byId('briefing-site-header').querySelector('.tb-single-badge').textContent = evening ? '晚报' : '早报';
  byId('briefing-edition-time').textContent = readBriefingSchedule().times[evening ? 1 : 0];
  const latest = byId('briefing-view-latest');
  const archive = byId('briefing-view-archive');
  const error = byId('briefing-view-error');
  const latestBtn = byId('briefing-latest-btn');
  const title = byId('briefing-nav-title');
  if (!latest || !archive || !error) return;
  latest.style.display = (!briefingOfflineSim && briefingViewMode !== 'archive') ? 'flex' : 'none';
  archive.style.display = (!briefingOfflineSim && briefingViewMode === 'archive') ? 'flex' : 'none';
  error.style.display = briefingOfflineSim ? 'flex' : 'none';
  latestBtn.style.display = (!briefingOfflineSim && briefingViewMode !== 'latest') ? 'inline-flex' : 'none';
  byId('briefing-site-header').hidden = briefingOfflineSim;
  byId('briefing-push').hidden = briefingViewMode !== 'latest';
  byId('briefing-site-header').querySelector('.tb-single-badge').hidden = briefingViewMode !== 'latest';
  if (briefingOfflineSim) title.textContent = '每日简报';
  else if (briefingViewMode === 'archive') title.textContent = '历史归档';
  else if (briefingViewMode === 'snapshot') title.textContent = '往期快照';
  else title.textContent = '每日简报';
}

function openDailyBriefing() {
  if (!canOpenPrototypeTool('daily-briefing')) return;
  if (requestToolManagementExit(openDailyBriefing)) return;
  briefingDay = 'sun';
  resetBriefingMetrics();
  closeBriefingArticle();
  briefingViewMode = 'latest';
  syncBriefingView();
  renderBriefingNews();
  goTo('page-daily-briefing', '打开每日简报');
  markLatestViewed();
  pulseBriefingProgress();
  return true;
}

function simulateBriefingReady() {
  if (!canOpenPrototypeTool('daily-briefing') || briefingOfflineSim) return;
  if (briefingLatest === 'evening') return;
  briefingLatest = 'evening';
  remember('briefing-latest', briefingLatest);
  briefingReadToday = false;
  renderBriefingHomeCard();
  byId('briefing-ready-notice').hidden = false;
  logAction('本期线上归档可读，生活助手收到一条简报通知');
}

function readBriefingNotice() {
  if (openDailyBriefing()) {
    byId('briefing-ready-notice').hidden = true;
    byId('briefing-nav-title').textContent = '每日简报';
  }
}

function openBriefingArchive() {
  briefingViewMode = 'archive';
  syncBriefingView();
  byId('briefing-web-scroll').scrollTo(0, 0);
  pulseBriefingProgress();
  logAction('每日简报：打开站内归档列表');
}

function openBriefingSnapshot(label) {
  briefingViewMode = 'snapshot';
  syncBriefingView();
  byId('briefing-nav-title').textContent = label;
  byId('briefing-web-scroll').scrollTo(0, 0);
  pulseBriefingProgress();
  logAction('每日简报：打开历史快照 ' + label);
}

function showBriefingLatest() {
  briefingDay = 'sun';
  briefingViewMode = 'latest';
  markLatestViewed();
  syncBriefingView();
  byId('briefing-web-scroll').scrollTo(0, 0);
  pulseBriefingProgress();
  logAction('每日简报：返回最新一期');
}

function refreshBriefing() {
  pulseBriefingProgress();
  syncBriefingView();
  logAction('每日简报：刷新当前页面');
}

function openBriefingArticle(item) {
  currentBriefingArticle = item;
  byId('bf-article-title').textContent = item.title;
  byId('bf-article-host').textContent = item.host;
  byId('bf-article-source').textContent = item.source;
  byId('bf-article-heading').textContent = item.title;
  byId('bf-article-summary').textContent = item.summary;
  byId('briefing-article-overlay').classList.add('show');
  logAction('站外链接拦截 -> 打开二级文章页：' + item.host);
}

function openBriefingArticleDemo() {
  if (openDailyBriefing()) openBriefingArticle(briefingSampleItems.finance[0]);
}

function closeBriefingArticle() {
  byId('briefing-article-overlay')?.classList.remove('show');
}

function showBriefingToast(text) {
  const toast = byId('bf-toast');
  if (!toast) return;
  toast.textContent = text;
  toast.classList.add('show');
  clearTimeout(showBriefingToast.timer);
  showBriefingToast.timer = setTimeout(() => toast.classList.remove('show'), 1600);
}

function copyBriefingArticleUrl() {
  const url = currentBriefingArticle?.url || 'https://briefing.wjlhm.top/';
  navigator.clipboard?.writeText(url).catch(() => {});
  showBriefingToast('已复制链接');
  logAction('复制原文链接：' + url);
}

function openBriefingArticleExternal() {
  const url = currentBriefingArticle?.url || 'https://briefing.wjlhm.top/';
  showBriefingToast('已调用系统浏览器打开');
  logAction('系统浏览器打开：' + url);
}

function toggleBriefingOfflineSim() {
  if (currentPageId === 'page-daily-briefing' && picker) closeReminderPicker();
  if (byId('briefing-schedule').classList.contains('show')) closeBriefingSchedule();
  briefingOfflineSim = !briefingOfflineSim;
  byId('sim-briefing-offline-btn').textContent = '🌐 简报源站：' + (briefingOfflineSim ? '断网/不可达' : '在线');
  syncBriefingView();
  logAction('模拟简报源站状态：' + (briefingOfflineSim ? '不可达' : '恢复在线'));
}

function retryBriefingFromError() {
  if (briefingOfflineSim) {
    briefingOfflineSim = false;
    byId('sim-briefing-offline-btn').textContent = '🌐 简报源站：在线';
  }
  syncBriefingView();
  pulseBriefingProgress();
  markLatestViewed();
  logAction('每日简报：重新加载成功');
}

let savedNasDemo = restore('nas', null);
function renderNas() {
  const connected = !!savedNasDemo;
  byId('nas-badge').textContent = connected ? '已连接' : '未配置';
  byId('nas-badge').style.color = connected ? 'var(--accent)' : 'var(--amber)';
  byId('nas-configured-box').style.display = connected ? 'flex' : 'none';
  byId('nas-unconfigured-box').style.display = connected ? 'none' : 'flex';
  const network = byId('sim-nas-network').value;
  const homeStatus = byId('home-nas-status');
  homeStatus.hidden = !connected;
  homeStatus.textContent = {
    reachable: '☁ NAS',
    unreachable: 'NAS 不可达',
    mobile: '仅 Wi-Fi 下检测'
  }[network];
  homeStatus.style.color = network === 'reachable' ? 'var(--accent)' : 'var(--muted)';
  byId('demo-network-indicator').textContent = (network === 'mobile' ? '5G' : 'Wi-Fi') + ' 🔋92%';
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

let voices = [...builtInVoices, ...flirtBuiltInVoices, ...shoulderPacks];
let voiceStyleMode = restore('voiceStyleMode', 'standard') === 'flirt' ? 'flirt' : 'standard';
let selectedVoiceStandard = restore('voice', 'yujie_v5');
let selectedVoiceFlirt = restore('voiceFlirt', 'xu_ning_flirt_v6');
if (!builtInVoices.some(pack => pack.id === selectedVoiceStandard) && !shoulderPacks.some(pack => pack.id === selectedVoiceStandard)) {
  selectedVoiceStandard = 'yujie_v5';
}
if (!flirtBuiltInVoices.some(pack => pack.id === selectedVoiceFlirt)) {
  selectedVoiceFlirt = 'xu_ning_flirt_v6';
}
let selectedVoice = voiceStyleMode === 'flirt' ? selectedVoiceFlirt : selectedVoiceStandard;
let previewAudio = null;
let previewControl = null;
let voicePickerTrigger = null;

function setVoiceStyleMode(mode) {
  const next = mode === 'flirt' ? 'flirt' : 'standard';
  if (next === voiceStyleMode) return;
  stopPreview();
  voiceStyleMode = next;
  remember('voiceStyleMode', voiceStyleMode);
  selectedVoice = voiceStyleMode === 'flirt' ? selectedVoiceFlirt : selectedVoiceStandard;
  renderVoiceLists();
  logAction('已切换互动风格：' + (voiceStyleMode === 'flirt' ? '挑逗互动（建议佩戴耳机）' : '专业私教'));
}

function stopPreview() {
  if (previewAudio) previewAudio.pause();
  if (previewControl) paintVoicePreview(previewControl,false);
  previewAudio = null;
  previewControl = null;
}

function paintVoicePreview(control, playing) {
  if (control.dataset.iconPreview) {
    shoulderLabelControl(control,(playing?'停止试听 ':'试听 ')+control.dataset.iconPreview);
    control.replaceChildren(shoulderGlyph(playing?'stop':'volume'));
  } else control.textContent=playing?'停止':'试听';
}

function auditionVoice(pack, control) {
  if (trainingUsesAudio()) return;
  const wasActive = previewControl === control;
  stopPreview();
  if (wasActive) return;
  const cue=control.dataset.iconPreview?'neck_chin_action':'preview';
  const audio = new Audio(pack.coach ? 'data:audio/mpeg;base64,' + shoulderAudioAssets.voice[pack.coach][cue]
    : voiceBase + pack.id + '/preview.mp3');
  previewAudio = audio;
  previewControl = control;
  paintVoicePreview(control,true);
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
  if (pack.styleMode === 'flirt') {
    selectedVoiceFlirt = pack.id;
    if (!pack.local) remember('voiceFlirt', selectedVoiceFlirt);
  } else {
    selectedVoiceStandard = pack.id;
    if (!pack.local) remember('voice', selectedVoiceStandard);
  }
  renderVoiceLists();
  if (fromSheet) closeVoicePickerModal();
  logAction('已选用 ' + pack.name);
}

function renderVoiceLists() {
  const selection = voices.find(pack => pack.id === selectedVoice) ?? voices[0];
  byId('pc-home-voice-chip').textContent = '🎙 ' + selection.name + ' ▾';
  byId('sys-voice-name').textContent = selection.name;
  document.querySelectorAll('[data-voice-style]').forEach(btn => {
    btn.setAttribute('aria-pressed', String(btn.dataset.voiceStyle === voiceStyleMode));
  });
  const flirtActive = voiceStyleMode === 'flirt';
  const hubHint = byId('voice-flirt-hint');
  if (hubHint) hubHint.hidden = !flirtActive;
  const statusBar = byId('manifest-status-bar');
  if (statusBar) {
    statusBar.textContent = flirtActive
      ? '挑逗互动 · 女声清单 v6 · 共 ' + flirtBuiltInVoices.length + ' 款（含许宁 PC 肌专用）'
      : '下拉刷新 · 女声语音清单 v5 · 共 ' + builtInVoices.length + ' 款';
  }
  shoulderCare.refreshVoice();
  for (const listId of ['voice-hub-list', 'voice-picker-list']) {
    const list = byId(listId);
    const shoulderSheet = listId==='voice-picker-list' && byId('modal-voice-picker').dataset.tool==='shoulder';
    if (listId==='voice-picker-list') {
      const pickerToggle = byId('voice-picker-style-toggle');
      const pickerHint = byId('voice-picker-flirt-hint');
      if (pickerToggle) pickerToggle.hidden = shoulderSheet;
      if (pickerHint) pickerHint.hidden = shoulderSheet || !flirtActive;
    }
    const shown = shoulderSheet
      ? voices.filter(pack=>pack.coach)
      : flirtActive
        ? voices.filter(pack=>pack.styleMode==='flirt' || pack.local)
        : voices.filter(pack=>pack.styleMode!=='flirt');
    const current=shoulderSheet?shoulderCare.trainingVoiceId():selectedVoice;
    list.replaceChildren();
    for (const pack of shown) {
      const row = node('div', '', 'voice-row card');
      const label = node('div');
      const subtitle = shoulderSheet ? '肩颈训练语音'
        : pack.local ? '本地导入演示'
        : pack.desc ? pack.desc
        : pack.styleMode==='flirt' ? '挑逗互动 · 离线包（生成后可试听）'
        : pack.coach ? '肩颈保健与 PC 肌共用' : '内置离线';
      label.append(node('strong', pack.emoji + ' ' + pack.title),
        node('p', subtitle, 'muted'));
      const controls = node('div', '', 'controls');
      if (!pack.local) {
        const listen = event=>auditionVoice(pack,event.currentTarget);
        const preview = shoulderSheet?shoulderIcon('试听 '+pack.name,'volume',listen):button('试听',listen);
        if (shoulderSheet) preview.dataset.iconPreview=pack.name;
        preview.dataset.voicePreview = '';
        preview.disabled = trainingUsesAudio();
        controls.append(preview);
      }
      const choosePack = ()=>selectVoicePack(pack,listId==='voice-picker-list');
      const isSelected=pack.id===current;
      const choose=shoulderSheet?shoulderIcon((isSelected?'使用中 ':'选用 ')+pack.name,isSelected?'checked':'select',choosePack)
        :button(isSelected?'使用中':'选用',choosePack);
      choose.setAttribute('aria-pressed', String(pack.id === selectedVoice));
      controls.append(choose);
      row.append(label, controls);
      if (shoulderSheet) shoulderCell(row,choose);
      list.append(row);
    }
  }
}

function openVoicePickerModal({shoulder=false}={}) {
  const modal=byId('modal-voice-picker');
  const close=byId('voice-picker-close');
  voicePickerTrigger=document.activeElement;
  modal.dataset.tool=shoulder?'shoulder':'pc';
  close.className=shoulder?'sc-icon-button':'icon-btn';
  if (shoulder) close.replaceChildren(shoulderGlyph('cross'));
  else close.textContent='×';
  renderVoiceLists();
  modal.classList.add('show');
  if (shoulder) byId(shoulderCare.page).inert=true;
  modal.focus();
}

function closeVoicePickerModal({restoreFocus=true}={}) {
  stopPreview();
  const modal=byId('modal-voice-picker');
  if (modal.dataset.tool==='shoulder' && currentPageId===shoulderCare.page && modal.classList.contains('show')) {
    byId(shoulderCare.page).inert=false;
  }
  modal.classList.remove('show');
  if (restoreFocus && voicePickerTrigger?.isConnected) voicePickerTrigger.focus();
  voicePickerTrigger=null;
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
    voices = [...manifest.packs, ...shoulderPacks, ...voices.filter(pack => pack.local)];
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

const savedPlanId = restore('plan', null);
let currentPlan = [...trainingPlans, ...planTemplates].find(plan => plan.id === savedPlanId);
let browsedPlan = currentPlan?.audience ? currentPlan : trainingPlans[0];
let completedDays = restore('completed', []);
let legacyRpeDelta = restore('rpe', 0);
let timingAdjustment = restore('timing-adjustment', null);
const legacyCustom = restore('custom-plan', null);
const customPlans = restore('custom-plans', {});
let draftCustom = {...customFor(browsedPlan)};
const customFields = [
  ['contract', '收缩（秒）', 2, 30], ['relax', '放松（秒）', 2, 40],
  ['sets', '组数', 1, 8], ['reps', '每组次数', 1, 20]
];

function eligiblePlan() {
  return profileGender && currentPlan?.audience === profileGender ? currentPlan : null;
}

function planDay(plan = eligiblePlan()) {
  return plan ? Math.min(plan.totalDays, completedDays.length + 1) : 1;
}

function isCustom(plan) {
  return (plan.familyId ?? plan.id) === 'custom';
}

function customFor(plan) {
  const {contract, relax, sets, reps} = plan.stages[0].exercises[0];
  return customPlans[plan.id] ?? legacyCustom ?? {contract, relax, sets, reps};
}

function previewPlan(plan) {
  browsedPlan = plan;
  draftCustom = {...customFor(plan)};
}

function exercisesFor(plan, stage, parameters = customFor(plan)) {
  if (!isCustom(plan)) return stage.exercises;
  return [{...stage.exercises[0], ...parameters}];
}

function acceptsTimingFeedback(exercise) {
  return exercise.adjustableByFeedback && exercise.contract === exercise.relax &&
    ['SLOW_HOLD', 'PYRAMID'].includes(exercise.kind);
}

function timingOffsets(plan, exercises, previous, delta = 0) {
  const limit = isCustom(plan) ? 12 : 10;
  return Object.fromEntries(exercises.filter(acceptsTimingFeedback).map(exercise => {
    const minOffset = exercise.contract > 2 ? -1 : 0;
    const maxOffset = Math.max(0, Math.min(3, limit - exercise.contract));
    const offset = Math.max(minOffset, Math.min(maxOffset, previous(exercise.name) + delta));
    return [exercise.name, offset];
  }).filter(([, offset]) => offset !== 0));
}

function currentTimingOffsets(plan, stage, exercises) {
  if (plan !== currentPlan) return {};
  const saved = timingAdjustment?.planId === plan.id && timingAdjustment.stageStart === stage.start
    ? timingAdjustment.offsets : null;
  return timingOffsets(plan, exercises, name => saved?.[name] ??
    (timingAdjustment || isCustom(plan) ? 0 : legacyRpeDelta));
}

function activeExercises(plan, parameters = customFor(plan)) {
  const stage = currentStage(plan);
  const exercises = exercisesFor(plan, stage, parameters);
  const offsets = currentTimingOffsets(plan, stage, exercises);
  return exercises.map(exercise => {
    if (!acceptsTimingFeedback(exercise) || !offsets[exercise.name]) return exercise;
    const seconds = exercise.contract + offsets[exercise.name];
    return {...exercise, contract: seconds, relax: seconds};
  });
}

function currentStage(plan) {
  return plan.stages.find(stage => stage.end >= planDay(plan)) ?? plan.stages[0];
}

function groupRestSeconds(exercise) {
  return Math.max(exercise.rest, exercise.relax);
}

function stageDuration(exercises) {
  const seconds = exercises.reduce((total, ex) => {
    const repetitions = ex.sets * ex.reps * (ex.contract + ex.relax);
    const extraRest = (ex.sets - 1) * (groupRestSeconds(ex) - ex.relax);
    return total + repetitions + extraRest;
  }, 0);
  return Math.floor(seconds / 60) + ' 分 ' + pad(seconds % 60) + ' 秒';
}

function renderPlan() {
  const audienceTabs = byId('plan-audiences');
  audienceTabs.replaceChildren(...Object.entries(planAudiences).map(([audience, label]) => {
    const selected = audience === browsedPlan.audience;
    const tab = button(audience === 'male' ? '♂' : '♀', () => {
      if (selected) return;
      previewPlan(trainingPlans.find(plan => plan.audience === audience && plan.familyId === browsedPlan.familyId));
      renderPlan();
    }, 'chip');
    tab.setAttribute('aria-label', label);
    tab.setAttribute('aria-pressed', String(selected));
    return tab;
  }));
  const tabs = byId('plan-tabs');
  tabs.replaceChildren(...trainingPlans.filter(plan => plan.audience === browsedPlan.audience).map(plan => {
    const tab = button(plan.tabLabel, () => {
      if (browsedPlan === plan) return;
      previewPlan(plan);
      renderPlan();
    }, plan === browsedPlan ? 'tab active' : 'tab');
    tab.setAttribute('aria-pressed', String(plan === browsedPlan));
    return tab;
  }));
  const details = byId('plan-detail-card');
  details.replaceChildren(node('h2', browsedPlan.name, 'card-title'), node('p', browsedPlan.headline, 'muted'));
  const canActivate = browsedPlan.audience === profileGender;
  if (canActivate && isCustom(browsedPlan)) {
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
  const samePlan = eligiblePlan() === browsedPlan;
  if (samePlan) {
    const reset = node('button', '长按重置训练进度', 'chip plan-reset-button');
    reset.type = 'button';
    reset.disabled = Boolean(session);
    if (!session) installPressAndHold(reset, 1200, () => showOverlay('modal-reset-progress'));
    details.append(reset);
  }
  const save = byId('plan-apply');
  const savedCustom = customFor(browsedPlan);
  const customChanged = isCustom(browsedPlan) && customFields.some(([key]) => draftCustom[key] !== savedCustom[key]);
  save.disabled = Boolean(session) || !canActivate || (samePlan && !customChanged);
  if (session) save.textContent = '本次训练结算后可修改计划';
  else if (!profileGender) save.textContent = '请先在系统设置选择性别';
  else if (!canActivate) save.textContent = '与系统性别不符 · 仅预览';
  else if (samePlan) save.textContent = customChanged ? '保存自定义参数' : '已选择训练计划';
  else save.textContent = currentPlan?.id === browsedPlan.familyId ? '沿用进度并启用此版本' : '设为当前训练计划';
  const cards = byId('plan-tut-card');
  cards.replaceChildren(node('h2', '分阶段课表', 'card-title'));
  for (const stage of browsedPlan.stages) {
    const section = node('section', '', 'plan-stage');
    const editingTiming = isCustom(browsedPlan) && (draftCustom.contract !== savedCustom.contract || draftCustom.relax !== savedCustom.relax);
    const nextStage = samePlan && !editingTiming && stage === currentStage(browsedPlan);
    const exercises = nextStage
      ? activeExercises(browsedPlan, draftCustom) : exercisesFor(browsedPlan, stage, draftCustom);
    section.append(node('strong', (nextStage ? '下次训练 · ' : '') + '第 ' + stage.start + '–' + stage.end + ' 天 · ' + stage.title, 'muted'),
      node('p', stage.posture + ' · ' + stageDuration(exercises), 'muted'));
    const list = node('ul');
    for (const ex of exercises) {
      const row = node('li');
      const groupRest = ex.sets > 1 ? ' · 组休共 ' + groupRestSeconds(ex) + 's' : '';
      const feedbackLabel = acceptsTimingFeedback(ex) ? ' · 体感可调' : '';
      row.append(node('span', ex.name + feedbackLabel), node('span', ex.sets + ' 组 × ' + ex.reps + ' 次 · ' + (ex.kind === 'REVERSE_RELAX' ? '轻吸 ' : '收 ') + ex.contract + 's / 放 ' + ex.relax + 's' + groupRest, 'muted'));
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
  const plan = eligiblePlan();
  byId('pc-home-plan-badge').textContent = plan ? plan.name + ' · 第 ' + planDay() + '/' + plan.totalDays + ' 天' : '未启用训练计划';
  const blocks = plan && activeExercises(plan);
  byId('pc-home-plan-sub').textContent =
    blocks ? '今日课表 · ' + blocks.map(ex => ex.name).join('、') + ' · ' + stageDuration(blocks) : profileGender ? '请启用与系统性别一致的计划' : '请先在系统设置选择性别';
  renderPrivacy();
}

function applySelectedPlan() {
  if (session || !profileGender || browsedPlan.audience !== profileGender) return;
  if (currentPlan !== browsedPlan && currentPlan?.id !== browsedPlan.familyId) clearPlanProgress();
  currentPlan = browsedPlan;
  remember('plan', currentPlan.id);
  if (isCustom(currentPlan)) {
    const previous = customFor(currentPlan);
    if (previous.contract !== draftCustom.contract || previous.relax !== draftCustom.relax) clearTimingAdjustment();
    customPlans[currentPlan.id] = {...draftCustom};
    remember('custom-plans', customPlans);
  }
  renderPlanSummary();
  goTo('page-pc-home', '已设为当前训练计划 · ' + currentPlan.name);
}

function clearTimingAdjustment() {
  legacyRpeDelta = 0;
  timingAdjustment = null;
  remember('rpe', 0);
  remember('timing-adjustment', null);
}

function clearPlanProgress() {
  completedDays = [];
  remember('completed', completedDays);
  clearTimingAdjustment();
}

function resetTrainingProgress() {
  if (session) return;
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
  byId('calendar-cta').textContent = eligiblePlan() ? '查看完整课表' : '去选择计划';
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
  byId('reminder-plan-hint').hidden = !!eligiblePlan();
  const list = byId('reminder-list');
  list.replaceChildren();
  if (!reminders.length) list.append(node('p', '暂无提醒', 'card muted'));
  for (const reminder of [...reminders].sort((a,b)=>a.time.localeCompare(b.time))) {
    const row=createReminderCell(reminder,{
      edit:()=>openReminderPicker(reminder),
      remove:()=>{
        reminders=reminders.filter(item=>item.id!==reminder.id);
        remember('reminders',reminders);
        renderReminders();
        logAction('已删除 '+reminder.time+' '+reminder.title);
      },
      toggle:enabled=>{
        reminder.enabled=enabled;
        remember('reminders',reminders);
        logAction('已'+(enabled?'开启 ':'关闭 ')+reminder.time+' '+reminder.title);
      }
    });
    list.append(row);
  }
}

function createReminderCell(reminder, handlers, shoulder=false) {
  const row=node('div','','reminder-row');
  row.dataset.time=reminder.time;
  const name=reminder.time+' '+reminder.title;
  const remove=shoulder?shoulderIcon('删除 '+name,'trash',handlers.remove):button('删除',handlers.remove);
  remove.classList.add('reminder-delete');
  if (!shoulder) remove.setAttribute('aria-label','删除'+reminder.title);
  remove.hidden=true;
  const front=node('div','','reminder-front');
  const edit=shoulder?node('div','','reminder-edit'):button('',open,'reminder-edit');
  if (shoulder) {
    edit.tabIndex=0;
    edit.setAttribute('role','button');
    edit.setAttribute('aria-label','编辑 '+name);
    edit.onclick=open;
  }
  let origin;
  let swiped=false;
  let enabled=reminder.enabled;
  function open() {
    if (!swiped) handlers.edit();
    swiped=false;
  }
  function reveal(visible) {
    if (revealedReminder && revealedReminder!==row) {
      revealedReminder.classList.remove('reveal');
      revealedReminder.querySelector('.reminder-delete').hidden=true;
    }
    row.classList.toggle('reveal',visible);
    remove.hidden=!visible;
    revealedReminder=visible?row:null;
  }
  front.addEventListener('pointerdown',event=>{origin=event.clientX;swiped=false;});
  front.addEventListener('pointerup',event=>{
    if (origin===undefined) return;
    const dx=event.clientX-origin;
    swiped=Math.abs(dx)>32;
    if (swiped) {
      reveal(dx<0);
      const avoidTap=click=>{click.preventDefault();click.stopImmediatePropagation();};
      front.addEventListener('click',avoidTap,{capture:true,once:true});
      setTimeout(()=>front.removeEventListener('click',avoidTap,true),200);
    }
    origin=undefined;
  });
  front.addEventListener('pointercancel',()=>{origin=undefined;});
  front.addEventListener('contextmenu',event=>{
    event.preventDefault();
    reveal(!row.classList.contains('reveal'));
  });
  edit.addEventListener('keydown',event=>{
    if (shoulder&&['Enter',' '].includes(event.key)) {
      event.preventDefault();
      open();
      return;
    }
    if (event.key!=='ArrowLeft') return;
    event.preventDefault();
    reveal(true);
    remove.focus();
  });

  const nameLabel = node('span',reminder.title);
  const detail = {morning:'仰卧激活', noon:'坐姿训练', night:'深度耐力'}[reminder.id];
  if (!shoulder && detail) nameLabel.append(node('small', detail));
  edit.append(node('strong',reminder.time),nameLabel);
  const toggle=button('',()=>{
    enabled=!enabled;
    toggle.classList.toggle('off',!enabled);
    toggle.setAttribute('aria-checked',String(enabled));
    handlers.toggle(enabled);
  },'switch'+(enabled?'':' off'));
  toggle.setAttribute('role','switch');
  toggle.setAttribute('aria-label',shoulder?'提醒 '+name:reminder.title);
  toggle.setAttribute('aria-checked',String(enabled));
  front.append(edit,toggle);
  front.addEventListener('click',event=>{if(!event.target.closest('button, [role=button]')) edit.click();});
  row.append(remove,front);
  return row;
}

function initializeWheel(id, part, limit) {
  const wheel = byId(id);
  wheel.setAttribute('aria-valuemin', '0');
  wheel.setAttribute('aria-valuemax', String(limit - 1));
  const slide = amount => {
    if (!picker || !amount) return;
    picker[part] = (picker[part] + (amount % limit) + limit) % limit;
    paintWheel(wheel, part, limit);
    updatePickerAction();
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

function updatePickerAction() {
  const time = pad(picker.hour) + ':' + pad(picker.minute);
  byId('reminder-save').textContent = picker.field ? '确定 '+time :
    (picker.reminder ? '保存 ' : '添加 ') + time + ' 提醒';
}

function openReminderPicker(reminder = null, {onTime, field, defaultTitle='自定义提醒'}={}) {
  const now = new Date();
  const [hour, minute] = reminder ? reminder.time.split(':').map(Number) : [now.getHours(), now.getMinutes()];
  const parent = byId(currentPageId);
  picker = {reminder, hour, minute, onTime, field, defaultTitle, parent, trigger:document.activeElement};
  const modal = byId('modal-reminder-picker');
  byId('picker-field').hidden = !field;
  byId('picker-field').textContent = field || '';
  byId('reminder-title-label').hidden = byId('reminder-title').hidden = Boolean(field);
  byId('reminder-title').value = reminder?.title ?? defaultTitle;
  byId('reminder-error').textContent = '';
  paintWheel(byId('reminder-hour'), 'hour', 24);
  paintWheel(byId('reminder-minute'), 'minute', 60);
  updatePickerAction();
  parent.inert = true;
  modal.classList.add('show');
  modal.focus();
}

function closeReminderPicker({restoreFocus=true}={}) {
  if (!picker) return;
  const previous = picker;
  byId('reminder-title').blur();
  byId('modal-reminder-picker').classList.remove('show');
  picker = null;
  previous.parent.inert = false;
  if (restoreFocus && previous.trigger?.isConnected) previous.trigger.focus();
}

function saveReminder(event) {
  event.preventDefault();
  if (!picker) return;
  const {reminder, hour, minute, onTime} = picker;
  const time = pad(hour) + ':' + pad(minute);
  if (onTime) {
    const title = byId('reminder-title').value.trim() || picker.defaultTitle;
    const error=onTime(time,title);
    if (error) byId('reminder-error').textContent=error;
    else closeReminderPicker();
    return;
  }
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
  byId('tut-try-btn').textContent = '收 · 还剩 5 秒';
  tutorialTrial = setInterval(() => {
    seconds -= 1;
    if (seconds === 0) {
      clearTutorialTrial();
      logAction('试练完成 · 放松');
    } else {
      byId('tut-try-btn').textContent = '收 · 还剩 ' + seconds + ' 秒';
    }
  }, 1000);
}

let session = null;
let frameId = null;
let cancelTrainingHold = () => {};
const miniViewer = byId('train-mini');
const dashboardTraining = byId('dashboard-training-tool');
const dashboardPage = byId('page-home');
const dashboardToolbar = dashboardPage.querySelector('.top-bar');
const scrollTrainingDemo = byId('sim-scroll-training');
const scrollTrainingLabel = byId('scroll-training-label');
const dashboardWorkout = createWorkoutCard(dashboardTraining);
const floatingWorkout = createWorkoutCard(phoneScreen);
floatingWorkout.card.classList.add('workout-float');
const floatingModel = node('iframe', '', 'workout-model');
floatingModel.title = '三维训练动效';
floatingModel.tabIndex = -1;
floatingModel.setAttribute('aria-hidden', 'true');
floatingWorkout.card.prepend(floatingModel);

function createWorkoutCard(parent) {
  const card = byId('workout-card-template').content.firstElementChild.cloneNode(true);
  const title = card.querySelector('.workout-title');
  const open = card.querySelector('.workout-open');
  const pause = card.querySelector('.workout-pause');
  open.addEventListener('click', openTrainingSession);
  pause.addEventListener('click', toggleTrainPause);
  parent.append(card);
  new ResizeObserver(() => fitWorkoutTitle(title)).observe(title);
  return {card, title, open, pause,
    pauseIcon: pause.querySelector('[data-pause-icon]'), playIcon: pause.querySelector('[data-play-icon]'),
    time: card.querySelector('.workout-time'), phase: card.querySelector('.workout-phase'),
    set: card.querySelector('[data-workout-set]'), rep: card.querySelector('[data-workout-rep]')};
}

function fitWorkoutTitle(title) {
  if (!title.clientWidth) return;
  const overflow = title.firstElementChild.scrollWidth - title.clientWidth;
  title.toggleAttribute('data-scroll', overflow > 1);
  if (overflow > 1) {
    title.style.setProperty('--title-end', -overflow + 'px');
    title.style.setProperty('--scroll-time', Math.max(2.5, overflow / 22) + 's');
  }
}

function toggleTrainingScrollDemo() {
  if (!canOpenPrototypeTool('pc-trainer')) return;
  if (requestToolManagementExit(toggleTrainingScrollDemo)) return;
  const behavior = matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth';
  if (currentPageId === 'page-home' && session && !dashboardWorkoutVisible()) {
    dashboardPage.scrollTo({top: 0, behavior});
    return;
  }

  if (!session) startTraining(true);
  if (!session || (currentPageId === 'page-train' && !collapseTraining(false))) return;
  if (currentPageId !== 'page-home') goTo('page-home');

  const tools = byId('home-more-tools');
  if (!tools.children.length) tools.append(...Array.from({length: 14}, () => node('div', '', 'tool-card dashed')));
  tools.hidden = false;
  const cardBottom = dashboardTraining.getBoundingClientRect().bottom;
  const viewportTop = dashboardPage.getBoundingClientRect().top;
  dashboardPage.scrollBy({top: cardBottom - viewportTop + 12, behavior});
}

function trainingUsesAudio() {
  return session !== null && session.phase !== 'complete';
}

function renderTrainingControls() {
  renderManagedToolAvailability();
  const active = Boolean(session);
  const audioInUse = trainingUsesAudio();
  byId('pc-home-train-icon').textContent = active ? '↗' : '▶';
  byId('pc-home-train-label').textContent = !active ? '开始今日训练' : audioInUse ? '返回本次训练' : '填写训练体感';
  byId('pc-home-train-hint').textContent = !active ? '需佩戴耳机' : audioInUse ? '查看当前进度' : '完成今日打卡';
  byId('profile-gender-training-note').hidden = !active;
  for (const control of byId('profile-gender').children) control.disabled = active;
  byId('voice-hub-training-note').hidden = !audioInUse;
  byId('voice-picker-training-note').hidden = !audioInUse;
  document.querySelectorAll('[data-voice-preview]').forEach(control => { control.disabled = audioInUse; });
}

function renderTrainingViewport() {
  const expanded = currentPageId === 'page-train';
  phoneScreen.classList.toggle('training-expanded', expanded);
  byId('dashboard-training-idle').hidden = Boolean(session);
  dashboardWorkout.card.hidden = !session;
  const showFloating = Boolean(session) && !expanded && !dashboardWorkoutVisible();
  floatingWorkout.card.hidden = !showFloating;
  const showingOffscreenDemo = currentPageId === 'page-home' && showFloating;
  scrollTrainingDemo.toggleAttribute('data-showing-float', showingOffscreenDemo);
  const demoLabel = showingOffscreenDemo ? '返回训练卡片' : '模拟滑出视野';
  if (scrollTrainingLabel.textContent !== demoLabel) scrollTrainingLabel.textContent = demoLabel;
  if (showFloating && trainingUsesAudio() && !floatingModel.hasAttribute('src')) {
    floatingModel.src = viewerUrl('pelvic-floor-training.html', session.plan.audience, true);
  }
  if (session && !expanded) renderWorkoutMonitor();
}

function dashboardWorkoutVisible() {
  if (currentPageId !== 'page-home' || dashboardTraining.hidden) return false;
  const tile = dashboardTraining.getBoundingClientRect();
  return tile.bottom > dashboardToolbar.getBoundingClientRect().bottom && tile.top < dashboardPage.getBoundingClientRect().bottom;
}

function renderWorkoutMonitor() {
  const monitor = floatingWorkout.card.hidden ? dashboardWorkout : floatingWorkout;
  const {phase, paused, intro, duration, elapsed, set, rep, index, exercises} = session;
  const exercise = exercises[index];
  const complete = phase === 'complete';
  const disconnected = !headsetConnected && !complete;
  const state = complete ? 'complete' : disconnected ? 'disconnected' : paused ? 'paused' : 'active';
  const phases = {countdown: '准备', contract: exercise.kind === 'REVERSE_RELAX' ? '轻吸' : '收紧', relax: '放松', rest: '休息'};
  const seconds = phase === 'countdown' ? intro : Math.ceil(Math.max(0, duration - elapsed) / 1000);
  const remaining = phase === 'countdown' ? (intro - elapsed / duration) / 3 : 1 - elapsed / duration;
  const displayPhase = complete ? '待打卡' : disconnected ? '耳机断开' : paused ? '已暂停' : phases[phase];
  const title = complete ? '训练已完成' : exercise.name;
  monitor.card.style.setProperty('--ring-offset', complete ? '0' : String(1 - Math.max(0, Math.min(1, remaining))));
  if (monitor.card.dataset.phase !== phase) monitor.card.dataset.phase = phase;
  if (monitor.title.firstElementChild.textContent !== title) {
    monitor.title.firstElementChild.textContent = title;
    monitor.title.title = title;
    fitWorkoutTitle(monitor.title);
  }
  for (const [element, value] of [[monitor.time, complete ? '✓' : String(seconds)], [monitor.phase, displayPhase],
    [monitor.set, set + '/' + exercise.sets], [monitor.rep, rep + '/' + exercise.reps]]) {
    if (element.textContent !== value) element.textContent = value;
  }
  const action = complete ? '打开训练体感打卡' : '展开训练 · ' + title + ' · ' + displayPhase;
  if (monitor.open.getAttribute('aria-label') !== action) monitor.open.setAttribute('aria-label', action);
  if (monitor.card.dataset.state !== state) {
    monitor.card.dataset.state = state;
    monitor.open.title = complete ? '打开训练体感打卡' : '展开训练';
    monitor.pause.hidden = complete || disconnected;
    monitor.pauseIcon.toggleAttribute('hidden', paused);
    monitor.playIcon.toggleAttribute('hidden', !paused);
    const pauseAction = paused ? '继续训练' : '暂停训练';
    monitor.pause.setAttribute('aria-label', pauseAction);
    monitor.pause.title = pauseAction;
  }
}

function collapseTraining(focusCard = true) {
  if (!session || session.phase === 'complete' || session.confirmingStop || currentPageId !== 'page-train') return false;
  goTo('page-home', '已收起训练到首页卡片', {collapse: true});
  if (focusCard) dashboardWorkout.open.focus({preventScroll: true});
  return true;
}

function openTrainingSession() {
  if (!session || currentPageId === 'page-train') return;
  if (requestToolManagementExit(openTrainingSession)) return;
  session.returnPage = currentPageId;
  goTo('page-train', '返回同一次训练');
  renderTraining();
  if (session.phase === 'complete') showTrainingFeedback();
  else if (!headsetConnected) showOverlay('modal-disconnect');
  else byId('train-collapse').focus({preventScroll: true});
}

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
  if (!headsetConnected && currentPageId === shoulderCare.page) shoulderCare.pause();
}

function attemptStartTraining() {
  if (session) {
    openTrainingSession();
    return;
  }
  const plan = eligiblePlan();
  if (!plan) {
    goTo('page-plans', '请启用与系统性别一致的计划');
    return;
  }
  byId('start-training-detail').textContent = plan.name + ' · 第 ' + planDay() + ' 天';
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
  if (!canOpenPrototypeTool('pc-trainer')) return;
  if (requestToolManagementExit(() => startTraining(directPreview))) return;
  if (shoulderCare.active()) {
    shoulderCare.back();
    logAction('先结束本次肩颈跟练');
    return;
  }
  if (session) {
    openTrainingSession();
    return;
  }
  const plan = eligiblePlan() ?? (directPreview ? trainingPlans.find(item => item.audience === (profileGender || 'male')) : null);
  if (!plan) return;
  if (!headsetConnected) {
    if (directPreview) headsetConnected = true;
    else return;
  }
  updateHeadset();
  session = {plan, exercises: activeExercises(plan), phase: 'countdown', index: 0, rep: 1, set: 1,
    intro: 3, elapsed: 0, duration: 1000, lastTick: null, paused: false, confirmingStop: false, returnPage: null,
    voiceId: selectedVoice};
  goTo('page-train');
  byId('train-title').textContent = plan.name;
  byId('sim-complete-btn').hidden = false;
  showMiniViewer();
  renderTrainingControls();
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
      if (session.rep === ex.reps && session.set < ex.sets) {
        session.set += 1;
        session.rep = 1;
        setPhase('rest', groupRestSeconds(ex));
      } else {
        setPhase('relax', ex.relax);
      }
      break;
    case 'relax':
      if (session.rep < ex.reps) {
        session.rep += 1;
        setPhase('contract', ex.contract);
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
  if (!session.paused && !session.confirmingStop && headsetConnected && session.lastTick !== null) {
    session.elapsed += Math.min(250, now - session.lastTick);
    if (session.elapsed >= session.duration) advanceTraining();
  }
  session.lastTick = now;
  renderTraining();
  if (session.phase !== 'complete') frameId = requestAnimationFrame(tickTraining);
}

function renderTraining() {
  shoulderCare.observePc(session, headsetConnected);
  if (currentPageId !== 'page-train') {
    renderWorkoutMonitor();
    return;
  }
  const {exercises, phase, index, set, rep, intro, duration, elapsed, paused} = session;
  const exercise = exercises[index];
  const preparing = phase === 'countdown';
  const reverse = exercise.kind === 'REVERSE_RELAX';
  const contracting = phase === 'contract';
  const working = phase === 'relax' || contracting;
  const labels = {countdown: '准备开始', contract: reverse ? '🌬️ 轻吸' : '▲ 收',
    relax: '▼ 放', rest: '组间休息', complete: '本次训练任务全部完成'};
  byId('train-phase-title').textContent = labels[phase];
  byId('train-timer-text').textContent = phase === 'complete' ? '00:00.0' : preparing ? String(intro) : '00:' + (Math.max(0, duration - elapsed) / 1000).toFixed(1).padStart(4, '0');
  byId('train-ring-arc').style.strokeDashoffset = 502.6 * Math.min(1, elapsed / duration);
  byId('train-set-label').textContent = exercise.name + ' · 第 ' + set + '/' + exercise.sets + ' 组';
  byId('train-session-progress').textContent = '动作 ' + (index + 1) + '/' + exercises.length;
  const nextIsGroupRest = rep === exercise.reps && set < exercise.sets;
  const nextCue = nextIsGroupRest ? '组休 ' + groupRestSeconds(exercise) + 's' : '放 ' + exercise.relax + 's';
  byId('train-next-cue').textContent = contracting ? '下一拍：' + nextCue : '当前：' + labels[phase];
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
  if (!session || session.phase === 'complete' || !headsetConnected || session.confirmingStop) return;
  session.paused = !session.paused;
  renderTraining();
}

function simulateDisconnectMidSession() {
  renderTraining();
  if (currentPageId === 'page-train' && !session.confirmingStop) showOverlay('modal-disconnect');
}

function reconnectMidSession() {
  headsetConnected = true;
  updateHeadset();
  if (byId('modal-disconnect').classList.contains('show')) hideOverlay('modal-disconnect');
  if (session) renderTraining();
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
    if (startedAt !== null || control.disabled || (event.type==='pointerdown' && (!event.isPrimary||event.button!==0))) return;
    event.preventDefault();
    if (event.pointerId !== undefined) control.setPointerCapture(event.pointerId);
    startedAt = performance.now();
    animation = requestAnimationFrame(tick);
  };
  control.addEventListener('pointerdown', start);
  for (const event of ['pointerup', 'pointercancel', 'lostpointercapture', 'blur']) control.addEventListener(event, cancel);
  control.addEventListener('keydown', event => {
    if (!event.repeat && [' ', 'Enter'].includes(event.key)) start(event);
  });
  control.addEventListener('keyup', cancel);
  return cancel;
}

function confirmStop() {
  if (!session || session.phase === 'complete') return;
  session.confirmingStop = true;
  showOverlay('modal-confirm-stop');
}

function cancelStopConfirm() {
  hideOverlay('modal-confirm-stop');
  session.confirmingStop = false;
  if (!headsetConnected) showOverlay('modal-disconnect');
  renderTraining();
}

function showMiniViewer() {
  miniViewer.style.left = phoneScreen.clientWidth - 126 + 'px';
  miniViewer.style.top = '96px';
  miniViewer.hidden = false;
  const frame = byId('train-mini-frame');
  frame.src = viewerUrl('pelvic-floor-training.html', session?.plan.audience || profileGender || 'male', true);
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
  if (!session || session.phase === 'complete') return;
  session.phase = 'complete';
  session.confirmingStop = false;
  cancelAnimationFrame(frameId);
  byId('sim-complete-btn').hidden = true;
  renderTrainingControls();
  renderTraining();
  if (currentPageId === 'page-train') showTrainingFeedback();
  else logAction('训练已完成，可从小窗填写体感');
}

function showTrainingFeedback() {
  hideOverlay('modal-disconnect');
  hideOverlay('modal-confirm-stop');
  showOverlay('modal-rpe');
  byId('modal-rpe').querySelector('button').focus({preventScroll: true});
}

function submitRpe(choice) {
  if (!session || session.phase !== 'complete') return;
  if (eligiblePlan() && session?.plan === currentPlan) {
    const previousStage = currentStage(currentPlan);
    const previous = currentTimingOffsets(currentPlan, previousStage, exercisesFor(currentPlan, previousStage));
    completedDays = [...new Set([...completedDays, dateKey(new Date())])];
    remember('completed', completedDays);
    const nextStage = currentStage(currentPlan);
    const delta = choice === '太轻松' ? 1 : choice === '有点吃力' ? -1 : 0;
    const keepOffsets = nextStage.start === previousStage.start;
    const offsets = timingOffsets(currentPlan, exercisesFor(currentPlan, nextStage),
      name => (keepOffsets ? previous[name] : 0) ?? 0, delta);
    timingAdjustment = {planId: currentPlan.id, stageStart: nextStage.start, offsets};
    legacyRpeDelta = 0;
    remember('rpe', 0);
    remember('timing-adjustment', timingAdjustment);
  }
  const returnPage = session.returnPage ?? 'page-pc-home';
  clearSession();
  renderPlanSummary();
  goTo(returnPage, '已提交体感 · ' + choice, {keepScroll: true});
}

function clearSession() {
  cancelAnimationFrame(frameId);
  cancelTrainingHold();
  session = null;
  shoulderCare.observePc(null, headsetConnected);
  closeMiniViewer();
  floatingModel.removeAttribute('src');
  byId('sim-complete-btn').hidden = true;
  renderTrainingControls();
}

function stopAndExitTraining() {
  if (!session) return;
  const returnPage = session.returnPage ?? 'page-pc-home';
  clearSession();
  goTo(returnPage, '已提前终止训练', {keepScroll: true});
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
  renderBriefingHomeCard();
  knowledgeBase.renderHomeCard();
  setupToolManagement();
  shoulderCare.init();
  renderBriefingNews();
  syncBriefingView();
  renderVoiceLists();
  updateHeadset();
  initializeWheel('reminder-hour', 'hour', 24);
  initializeWheel('reminder-minute', 'minute', 60);
  enableMiniDrag();
  dashboardPage.addEventListener('scroll', renderTrainingViewport, {passive: true});
  new ResizeObserver(() => renderTrainingViewport()).observe(dashboardPage);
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
      if (picker) closeReminderPicker();
    } else if (byId('briefing-schedule').classList.contains('show')) {
      event.preventDefault();
      closeBriefingSchedule();
    } else if (currentPageId === 'page-daily-briefing') {
      event.preventDefault();
      if (byId('briefing-article-overlay').classList.contains('show')) closeBriefingArticle();
      else if (briefingViewMode === 'snapshot') openBriefingArchive();
      else if (briefingViewMode === 'archive') showBriefingLatest();
      else goTo('page-home');
    } else if (byId('modal-custom-accent').classList.contains('show')) closeCustomAccent();
    else if (currentPageId === shoulderCare.page) {
      event.preventDefault();
      shoulderCare.back();
    } else if (currentPageId === knowledgeBase.pageId) {
      event.preventDefault();
      knowledgeBase.back();
    }
    else if (currentPageId === 'page-tool-management') {
      event.preventDefault();
      backFromToolManagement();
    } else if (currentPageId === 'page-about') {
      event.preventDefault();
      goTo('page-sys-settings', undefined, {keepScroll: true});
    } else if (currentPageId === 'page-open-source') {
      event.preventDefault();
      goTo('page-about', undefined, {keepScroll: true});
    }
  });
  addEventListener('hashchange', () => {
    const pageId = location.hash.slice(1);
    if (pageId === 'page-train') {
      if (session) openTrainingSession();
    } else goTo(pageId);
    if (location.hash !== '#' + currentPageId) history.replaceState({pageId: currentPageId}, '', '#' + currentPageId);
  });
  const params = new URLSearchParams(location.search);
  const shot = params.get('shot');
  if (shot) {
    document.body.classList.add('shot-mode');
    if (params.has('review')) document.body.classList.add('picker-review');
    if (shot === 'home') {
      briefingReadToday = false;
      renderBriefingHomeCard();
      goTo('page-home');
    } else if (['briefing','briefing-settings','briefing-picker'].includes(shot)) {
      openDailyBriefing();
      if (shot !== 'briefing') openBriefingSchedule();
      if (shot === 'briefing-picker') editBriefingTime(0);
    } else if (shot === 'pc-picker') {
      goTo('page-pc-notify');
      byId('reminder-list').querySelector('.reminder-edit')?.click();
    } else if (shot === 'shoulder-picker') {
      goTo(shoulderCare.page);
      shoulderCare.reminderList();
      byId('shoulder-content').querySelector('.reminder-edit')?.click();
    } else if (shot === 'article') {
      openBriefingArticleDemo();
    } else if (shot.startsWith('kb-')) {
      knowledgeBase.setupShot(shot);
    }
    return;
  }
  const anchor = location.hash.slice(1);
  if (anchor === 'page-train') startTraining(true);
  else goTo(byId(anchor)?.classList.contains('page') ? anchor : 'page-home');
  logAction('原型已就绪');
}

setupPrototype();
