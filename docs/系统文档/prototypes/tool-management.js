const toolDefinitions = new Map([
  ['pc-trainer', {name: 'PC 肌训练', icon: '💪', cardId: 'dashboard-training-tool', reminders: true}],
  ['daily-briefing', {name: '每日简报', icon: '📰', cardId: 'dashboard-briefing-tool'}],
  ['neck_shoulder_care', {name: '肩颈保健', icon: {src: 'shoulder-care-media/tool-icon.png'}, cardId: 'dashboard-shoulder-tool', reminders: true}],
  ['knowledge_base', {name: '知序', icon: '📚', cardId: 'dashboard-kb-tool'}],
  ['diet_guide', {name: '膳食指南', icon: '🥗', cardId: 'dashboard-diet-tool'}],
]);
const toolIconChoices = [
  ['heart', '爱心', '❤️'], ['target', '目标', '🎯'], ['timer', '计时', '⏱️'],
  ['book', '阅读', '📖'], ['sun', '晴天', '☀️'], ['notes', '笔记', '📝'], ['star', '星标', '⭐'],
];
const defaultToolOrder = [...toolDefinitions.keys()];
const toolRows = new Map();
let toolLayout;
let toolSheet;
let toolDraft = null;
let toolManagementParent = 'page-sys-settings';
let cancelManagedToolDrag = () => {};

function readToolLayout() {
  const saved = restore('home-tool-layout', {});
  const order = Array.isArray(saved.order) ? saved.order.filter(id => toolDefinitions.has(id)) : [];
  const hidden = Array.isArray(saved.hidden) ? saved.hidden.filter(id => toolDefinitions.has(id)) : [];
  const icons = Object.fromEntries(defaultToolOrder.flatMap(id => {
    const icon = saved.icons?.[id];
    return toolIconChoices.some(([key]) => key === icon) ? [[id, icon]] : [];
  }));
  return {order: [...new Set([...order, ...defaultToolOrder])], hidden, icons};
}

function selectedToolIcon(id, icon) {
  return toolIconChoices.find(([key]) => key === icon)?.[2] ?? toolDefinitions.get(id).icon;
}

function renderToolIcon(target, icon) {
  if (typeof icon === 'string') {
    target.textContent = icon;
    return;
  }
  const image = node('img', '', 'tool-icon-image');
  image.src = icon.src;
  image.alt = '';
  target.replaceChildren(image);
}

function toolIsHidden(id) {
  return toolLayout?.hidden.includes(id) ?? false;
}

function toolHasRunningTask(id) {
  return (id === 'pc-trainer' && Boolean(session)) || (id === 'neck_shoulder_care' && shoulderCare.active());
}

function renderManagedToolAvailability() {
  const {hidden} = editableToolLayout();
  for (const [id, {toggle, switchTrack, note}] of toolRows) {
    const running = toolHasRunningTask(id);
    const draftHidden = hidden.includes(id);
    toggle.disabled = running;
    toggle.setAttribute('aria-checked', String(!draftHidden));
    switchTrack.textContent = draftHidden ? '隐藏' : '显示';
    const runningMessage = '训练结束后可更改';
    const reminderMessage = '定时推送已暂停。';
    const message = running ? runningMessage : toolIsHidden(id) && toolDefinitions.get(id).reminders ? reminderMessage : '';
    note.textContent = message;
    note.hidden = !message;
  }
}

function canOpenPrototypeTool(id) {
  if (!toolIsHidden(id)) return true;
  logAction(`「${toolDefinitions.get(id).name}」已隐藏，请先在工具管理中恢复显示`);
  return false;
}

function simulateToolReminder() {
  logAction(toolIsHidden('pc-trainer') ? '模拟提醒 · 工具已隐藏，本次不发送' : '模拟提醒 · 按原计划发送');
}

function updateToolOrder(parent, elements) {
  elements.forEach((element, index) => {
    if (parent.children[index] !== element) parent.insertBefore(element, parent.children[index] ?? null);
  });
}

function renderToolLayout() {
  const home = byId('home-tools');
  updateToolOrder(home, toolLayout.order.map(id => byId(toolDefinitions.get(id).cardId)));
  for (const [id, tool] of toolDefinitions) {
    byId(tool.cardId).hidden = toolIsHidden(id);
    renderToolIcon(byId('home-icon-' + id), selectedToolIcon(id, toolLayout.icons[id]));
  }
  renderManagedTools();
  byId('overview-line').hidden = toolIsHidden('pc-trainer');
  const visibleCount = toolLayout.order.length - toolLayout.hidden.length;
  home.hidden = visibleCount === 0;
  byId('home-tools-empty').hidden = visibleCount > 0;
}

function editableToolLayout() {
  return toolDraft ?? toolLayout;
}

function renderManagedTools() {
  const {order, icons} = editableToolLayout();
  updateToolOrder(byId('managed-tools'), order.map(id => toolRows.get(id).row));
  for (const [id, {icon, iconPreview}] of toolRows) {
    const selected = selectedToolIcon(id, icons[id]);
    renderToolIcon(icon, selected);
    renderToolIcon(iconPreview, selected);
  }
  renderManagedToolAvailability();
}

function saveToolLayout(next, message) {
  toolLayout = next;
  remember('home-tool-layout', toolLayout);
  renderToolLayout();
  renderTrainingViewport();
  logAction(message);
}

function updateEditableToolLayout(next, message) {
  if (!toolDraft) {
    saveToolLayout(next, message);
    return;
  }
  toolDraft = next;
  byId('tool-edit-error').hidden = true;
  renderManagedTools();
}

function moveManagedTool(id, position) {
  const layout = editableToolLayout();
  const order = [...layout.order];
  const current = order.indexOf(id);
  if (current === position || position < 0 || position >= order.length) return;
  order.splice(position, 0, ...order.splice(current, 1));
  const message = `「${toolDefinitions.get(id).name}」已移到第 ${position + 1} 位`;
  updateEditableToolLayout({...layout, order}, message);
  byId('tool-order-status').textContent = message;
}

function toggleToolVisibility(id) {
  if (toolHasRunningTask(id)) return;
  const layout = editableToolLayout();
  const wasHidden = layout.hidden.includes(id);
  const hidden = wasHidden ? layout.hidden.filter(item => item !== id) : [...layout.hidden, id];
  updateEditableToolLayout({...layout, hidden}, `「${toolDefinitions.get(id).name}」${wasHidden ? '已在首页显示' : '已从首页隐藏'}`);
}

function openToolManagementFromHome() {
  goTo('page-tool-management', undefined, {toolParent: 'page-home'});
}

function backFromToolManagement() {
  if (toolSheet) closeToolManagementSheet();
  else if (!cancelManagedToolDrag()) goTo(toolManagementParent, undefined, {keepScroll: true});
}

function toolDraftVisibilityChanged(id) {
  return toolDraft.hidden.includes(id) !== toolLayout.hidden.includes(id);
}

function hasToolDraftChanges() {
  return toolDraft.order.some((id, index) => id !== toolLayout.order[index]) ||
    defaultToolOrder.some(id => toolDraftVisibilityChanged(id) || toolDraft.icons[id] !== toolLayout.icons[id]);
}

function finishToolEditing() {
  if (!toolDraft) return true;
  if (defaultToolOrder.some(id => toolDraftVisibilityChanged(id) && toolHasRunningTask(id))) {
    const error = byId(toolSheet ? 'tool-sheet-error' : 'tool-edit-error');
    error.textContent = '工具任务结束后才能保存显示状态。';
    error.hidden = false;
    return false;
  }
  const next = toolDraft;
  const changed = hasToolDraftChanges();
  setToolEditing(false);
  if (changed) saveToolLayout(next, '已保存工具布局');
  return true;
}

function requestToolManagementExit(navigate) {
  if (currentPageId !== 'page-tool-management' || !toolDraft) return false;
  if (toolSheet) return true;
  cancelManagedToolDrag();
  const dirty = hasToolDraftChanges();
  const leave = () => {
    closeToolManagementSheet();
    navigate();
  };
  showToolManagementSheet(byId('tool-management-back'), dirty ? '保存修改后退出？' : '退出编辑？', dirty ? '保存并退出' : '退出', () => {
    if (finishToolEditing()) leave();
  }, {
    description: dirty ? '工具布局还有待保存的修改。' : '当前没有待保存的修改。',
    cancelLabel: '继续编辑',
    discard: dirty ? () => { setToolEditing(false); leave(); } : null,
  });
  byId('tool-icon-panel').hidden = true;
  return true;
}

function setToolEditing(editing) {
  if (!editing) cancelManagedToolDrag();
  toolDraft = editing ? toolDraft ?? toolLayout : null;
  byId('tool-edit-error').hidden = true;
  byId('managed-tools').toggleAttribute('data-editing', editing);
  const finish = byId('finish-tool-edit');
  const returnFocus = !editing && document.activeElement === finish;
  finish.hidden = !editing;
  if (returnFocus) byId('tool-management-back').focus({preventScroll: true});
  byId('restore-tool-layout').hidden = !editing;
  byId('tool-edit-hint').textContent = editing
    ? '拖动把手排序，点左侧换图标，点勾保存。'
    : '长按工具可调整顺序或更换图标。';
  for (const {row, icon, iconPreview, grip} of toolRows.values()) {
    row.tabIndex = editing ? -1 : 0;
    icon.hidden = !editing;
    iconPreview.hidden = editing;
    grip.hidden = !editing;
  }
  renderManagedTools();
}

function showToolManagementSheet(origin, title, confirmLabel, confirm, {description = '', cancelLabel = '取消', discard = null} = {}) {
  const sheet = byId('tool-management-sheet');
  toolSheet = {origin};
  byId('tool-sheet-title').textContent = title;
  const action = byId('tool-sheet-confirm');
  action.textContent = confirmLabel;
  action.onclick = confirm;
  const note = byId('tool-sheet-description');
  note.textContent = description;
  note.hidden = !description;
  byId('tool-sheet-cancel').textContent = cancelLabel;
  byId('tool-sheet-error').hidden = true;
  const discardButton = byId('tool-sheet-discard');
  discardButton.hidden = !discard;
  discardButton.onclick = discard;
  sheet.classList.add('show');
  byId('tool-sheet-cancel').focus();
  byId('page-tool-management').inert = true;
  floatingWorkout.card.inert = true;
}

function closeToolManagementSheet() {
  if (!toolSheet) return;
  byId('tool-management-sheet').classList.remove('show');
  byId('page-tool-management').inert = false;
  floatingWorkout.card.inert = false;
  toolSheet.origin.focus();
  toolSheet = null;
}

function openToolIconPicker(id, origin) {
  const tool = toolDefinitions.get(id);
  const preview = byId('tool-icon-preview');
  const options = byId('tool-icon-options');
  let draft = editableToolLayout().icons[id] ?? '';
  byId('tool-icon-panel').hidden = false;
  byId('tool-icon-preview-name').textContent = tool.name;
  renderToolIcon(preview, selectedToolIcon(id, draft));
  options.replaceChildren();
  for (const [key, name, icon] of [['', '默认', tool.icon], ...toolIconChoices]) {
    const option = button('', () => {
      draft = key;
      renderToolIcon(preview, icon);
      for (const item of options.children) item.setAttribute('aria-pressed', String(item === option));
    }, 'tool-icon-option');
    const symbol = node('span');
    renderToolIcon(symbol, icon);
    symbol.setAttribute('aria-hidden', 'true');
    option.append(symbol, node('span', name));
    option.setAttribute('aria-pressed', String(key === draft));
    options.append(option);
  }
  showToolManagementSheet(origin, '更换图标', '应用', () => {
    const layout = editableToolLayout();
    const icons = {...layout.icons};
    if (draft) icons[id] = draft;
    else delete icons[id];
    updateEditableToolLayout({...layout, icons}, `「${tool.name}」已更新图标`);
    closeToolManagementSheet();
  });
}

function openRestoreToolLayout(origin) {
  byId('tool-icon-panel').hidden = true;
  showToolManagementSheet(origin, '恢复默认布局？', '恢复默认', () => {
    updateEditableToolLayout({order: [...defaultToolOrder], hidden: [], icons: {}}, '已恢复默认工具布局');
    closeToolManagementSheet();
  }, {description: '保存后，所有工具都会重新显示在首页，并恢复默认顺序和图标。原先开启的定时推送将恢复。'});
}

const reduceToolMotion = matchMedia('(prefers-reduced-motion: reduce)');

function animateToolRows(list, update) {
  const positions = [...list.children].map(row => [row, row.getBoundingClientRect().top]);
  for (const [row] of positions) row.getAnimations().forEach(animation => animation.cancel());
  update();
  if (reduceToolMotion.matches) return;
  for (const [row, oldTop] of positions) {
    if (row.hasAttribute('data-dragging')) continue;
    const delta = oldTop - row.getBoundingClientRect().top;
    if (Math.abs(delta) < 1) continue;
    row.animate([{transform: `translateY(${delta}px)`}, {transform: 'none'}], {
      duration: 200, easing: 'cubic-bezier(.19,.78,.33,1.09)',
    });
  }
}

function enableManagedToolDrag(list) {
  let gesture;
  const scroll = list.parentElement;
  function begin() {
    setToolEditing(true);
    const {row, body} = toolRows.get(gesture.id);
    row.getAnimations().forEach(animation => animation.cancel());
    body.getAnimations().forEach(animation => animation.cancel());
    row.removeAttribute('data-settling');
    gesture.active = true;
    gesture.startTop = row.offsetTop;
    gesture.startScroll = scroll.scrollTop;
    row.setAttribute('data-dragging', '');
    list.setAttribute('data-reordering', '');
  }

  function finish(commit) {
    if (!gesture) return;
    const {pointer, timer, id, active, position} = gesture;
    gesture = null;
    clearTimeout(timer);
    if (list.hasPointerCapture(pointer)) list.releasePointerCapture(pointer);
    if (!active) return;
    const {row, body} = toolRows.get(id);
    const before = body.getBoundingClientRect();
    const currentScale = getComputedStyle(body).scale;
    animateToolRows(list, () => {
      if (commit) moveManagedTool(id, position);
      else renderManagedTools();
    });
    list.removeAttribute('data-reordering');
    row.removeAttribute('data-dragging');
    row.style.removeProperty('--tool-drag-offset');
    if (reduceToolMotion.matches) return;
    const after = body.getBoundingClientRect();
    const delta = before.top + before.height / 2 - (after.top + after.height / 2);
    const overshoot = -Math.sign(delta) * Math.min(Math.abs(delta) * 0.15, 5);
    row.setAttribute('data-settling', '');
    const animation = body.animate([
      {translate: `0 ${delta}px`, scale: currentScale, easing: 'cubic-bezier(.22,.65,.4,1)'},
      {offset: 0.64, translate: `0 ${overshoot}px`, scale: '0.989', easing: 'ease-out'},
      {offset: 0.84, translate: `0 ${-overshoot * 0.17}px`, scale: '1.003', easing: 'ease-out'},
      {translate: '0 0', scale: '1'},
    ], {duration: 290});
    animation.onfinish = animation.oncancel = () => row.removeAttribute('data-settling');
  }

  list.addEventListener('pointerdown', event => {
    const row = event.target.closest('.managed-tool');
    const grip = event.target.closest('.tool-grip');
    if (!row || (event.target.closest('button') && !grip) || !event.isPrimary || event.button !== 0 || gesture) return;
    const id = row.dataset.toolId;
    gesture = {id, pointer: event.pointerId, startY: event.clientY, startX: event.clientX,
      position: editableToolLayout().order.indexOf(id), active: false};
    list.setPointerCapture(event.pointerId);
    if (grip && toolDraft) begin();
    else gesture.timer = setTimeout(begin, 380);
  });
  list.addEventListener('pointermove', event => {
    if (event.pointerId !== gesture?.pointer) return;
    if (!gesture.active) {
      if (Math.hypot(event.clientY - gesture.startY, event.clientX - gesture.startX) > 8) finish(false);
      return;
    }
    const {row} = toolRows.get(gesture.id);
    const top = gesture.startTop + event.clientY - gesture.startY + scroll.scrollTop - gesture.startScroll;
    const center = top + row.offsetHeight / 2;
    const targets = [...list.children].filter(item => item !== row);
    const next = targets.findIndex(item => center < item.offsetTop + item.offsetHeight / 2);
    const position = next < 0 ? targets.length : next;
    if (position !== gesture.position) {
      gesture.position = position;
      targets.splice(position, 0, row);
      animateToolRows(list, () => updateToolOrder(list, targets));
    }
    row.style.setProperty('--tool-drag-offset', `${top - row.offsetTop}px`);
  });
  list.addEventListener('touchmove', event => { if (gesture?.active && event.cancelable) event.preventDefault(); }, {passive: false});
  list.addEventListener('pointerup', event => { if (event.pointerId === gesture?.pointer) finish(true); });
  list.addEventListener('pointercancel', event => { if (event.pointerId === gesture?.pointer) finish(false); });
  list.addEventListener('lostpointercapture', event => { if (event.pointerId === gesture?.pointer) finish(false); });
  list.addEventListener('contextmenu', event => { if (event.target.closest('.managed-tool') || gesture) event.preventDefault(); });
  cancelManagedToolDrag = () => {
    const pending = Boolean(gesture);
    finish(false);
    return pending;
  };
}

function setupToolManagement() {
  const list = byId('managed-tools');
  toolLayout = readToolLayout();
  byId('about-app-version').textContent = '版本 ' + previewAppVersion;
  byId('about-app-intro').textContent = previewAppIntro;
  for (const [name, version] of previewOpenSourceTechnologies) {
    const item = node('div');
    item.append(node('dt', name), node('dd', version));
    byId('about-open-source-list').append(item);
  }
  for (const [id, tool] of toolDefinitions) {
    const row = node('li', '', 'managed-tool');
    row.dataset.toolId = id;
    const body = node('div', '', 'managed-tool-content');
    const iconPreview = node('span', '', 'managed-tool-icon');
    iconPreview.setAttribute('aria-hidden', 'true');
    const icon = button('', () => openToolIconPicker(id, icon), 'managed-tool-icon');
    icon.setAttribute('aria-label', `更换${tool.name}图标`);
    const toggle = button('', () => toggleToolVisibility(id), 'tool-visibility');
    toggle.setAttribute('role', 'switch');
    toggle.setAttribute('aria-label', `在首页显示${tool.name}`);
    const note = node('p', '', 'muted tool-task-note');
    note.id = 'managed-tool-note-' + id;
    toggle.setAttribute('aria-describedby', note.id);
    const switchTrack = node('span', '', 'tool-switch-track');
    switchTrack.setAttribute('aria-hidden', 'true');
    toggle.append(switchTrack);
    const grip = node('button', '', 'tool-grip');
    grip.type = 'button';
    grip.setAttribute('aria-label', `调整${tool.name}顺序`);
    grip.setAttribute('aria-keyshortcuts', 'ArrowUp ArrowDown');
    grip.title = '长按拖动，或使用上、下方向键';
    grip.addEventListener('keydown', event => {
      if (event.key !== 'ArrowUp' && event.key !== 'ArrowDown') return;
      event.preventDefault();
      animateToolRows(list, () => moveManagedTool(id, editableToolLayout().order.indexOf(id) + (event.key === 'ArrowUp' ? -1 : 1)));
      grip.focus();
    });
    row.setAttribute('aria-label', tool.name);
    row.setAttribute('aria-describedby', 'tool-edit-hint');
    row.addEventListener('keydown', event => {
      if (event.target !== row || event.key !== 'Enter' || toolDraft) return;
      setToolEditing(true);
      grip.focus();
    });
    const caption = node('div');
    caption.append(node('strong', tool.name, 'managed-tool-name'), note);
    body.append(iconPreview, icon, caption, toggle, grip);
    row.append(body);
    list.append(row);
    toolRows.set(id, {row, body, iconPreview, icon, grip, toggle, switchTrack, note});
  }
  setToolEditing(false);
  enableManagedToolDrag(list);
  renderToolLayout();
  const lock = button('肩颈保健隐私锁', shoulderCare.toggleLock, 'sec-btn');
  lock.id = 'shoulder-lock-setting';
  list.after(lock);
}
