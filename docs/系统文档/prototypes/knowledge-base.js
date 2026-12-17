const knowledgeBase = (() => {
  const pageId = 'page-knowledge-base';

  const categories = [
    { id: 'cat-inbox', name: '手机收集箱', color: '#10b981', description: '手机端剪贴板与分享默认收件箱', rules: '优先提炼核心观点与后续待办', sources: 6, wiki: 3, revision: 1, enabled: true, open: false },
    { id: 'cat-tech', name: '技术架构', color: '#38bdf8', description: 'Android、NAS 与服务运维笔记', rules: '保留命令、接口约束与故障回滚步骤', sources: 14, wiki: 8, revision: 2, enabled: true, open: true },
    { id: 'cat-life', name: '生活健康', color: '#f59e0b', description: '日常健身、肩颈保养与饮食记录', rules: '标注适用条件、剂量与安全禁忌', sources: 5, wiki: 4, revision: 1, enabled: true, open: true },
    { id: 'cat-finance', name: '理财税务', color: '#a855f7', description: '个税政策、账单与保险条款', rules: '严格核对金额、时间窗口与适用条件', sources: 4, wiki: 2, revision: 1, enabled: true, open: false },
  ];
  const categoryColorPalette = ['#10b981', '#8b7cf6', '#38bdf8', '#f59e0b', '#f43f5e', '#3c8568'];

  let serviceOnline = true;
  let routeMode = 'lan'; // 'lan' | 'public'
  const lanServiceUrl = 'http://192.168.31.26:5174';
  const publicServiceUrl = 'https://kb.wjlhm.top';
  let activeTab = 'qa'; // 'qa' | 'vault' | 'reviews'
  let qaSubMode = 'ask'; // 'ask' | 'search'
  let subView = null; // null | 'wiki-detail' | 'wiki-edit' | 'review-detail' | 'categories' | 'jobs'
  let qaScopeCategoryId = 'all';
  let vaultFolderId = null; // null -> L1 分类列表; 非空 -> 单分类笔记视图
  let vaultFolderFilter = '';
  let vaultNoteFilter = '';
  let qaInput = '';
  let submittedSearchQuery = '';
  let modeMenuOpen = false;
  let currentWikiId = null;
  let currentReviewId = null;
  let clipboardPendingUrl = 'https://developer.android.com/guide/components/intents-filters';
  let clipboardPromptedUrls = new Set();
  let toastTimer = null;

  let conversations = [
    {
      id: 'conv-0',
      mode: 'ask',
      title: '新对话',
      scopeCategoryId: 'all',
      groupLabel: '今天',
      updatedAt: '刚刚',
      draftInput: '',
      searchQuery: '',
      turns: [],
    },
    {
      id: 'conv-1',
      mode: 'ask',
      title: 'NAS WebDAV 备份写入失败时如何回滚？',
      scopeCategoryId: 'all',
      groupLabel: '今天',
      updatedAt: '22:05',
      draftInput: '',
      searchQuery: '',
      turns: [
        {
          id: 'turn-1',
          question: 'NAS WebDAV 备份写入失败时如何回滚？',
          content: '备份流程采用目录锁与双文件原子切换：先上传临时文件并保存旧版副本，再发布 `backup.json` 与 `backup.md`[1]。若写入或发布中途失败，系统会尝试恢复上一组可用备份并保留原成功时间戳[1][2]。',
          time: '22:05',
          evidence: [
            {
              number: 1,
              sourceTitle: '本地导出与 NAS 备份规范.md',
              location: '覆盖与故障处理 · 第 3 节',
              snippet: '系统先上传临时文件并保存被替换文件的副本，再发布 backup.json 与 backup.md。写入或发布失败时会尝试恢复上一组，并保留界面上的上次成功时间。',
            },
            {
              number: 2,
              sourceTitle: 'NasConfigRepository.kt',
              location: 'L280 - L334',
              snippet: '采用 .upload-* 与 .previous-* 临时文件配合 WebDAV MOVE 替换，避免单边写入损坏既有备份。',
            },
          ],
        },
      ],
    },
    {
      id: 'conv-search-1',
      mode: 'search',
      title: 'WebDAV',
      scopeCategoryId: 'cat-tech',
      groupLabel: '今天',
      updatedAt: '21:40',
      draftInput: '',
      searchQuery: 'WebDAV',
      turns: [],
    },
    {
      id: 'conv-2',
      mode: 'ask',
      title: 'vivo Android 15 后台保活怎么引导用户？',
      scopeCategoryId: 'cat-tech',
      groupLabel: '最近 7 天',
      updatedAt: '昨天',
      draftInput: '',
      searchQuery: '',
      turns: [
        {
          id: 'turn-2',
          question: 'vivo Android 15 后台保活怎么引导用户？',
          content: '在 OriginOS 5 上除了请求忽略电池优化外，还需引导用户前往系统应用详情中的「耗电管理 → 允许完全后台行为」[1]。',
          time: '昨天 19:20',
          evidence: [
            {
              number: 1,
              sourceTitle: '实测反馈笔记.md',
              location: '权限清单 · vivo X200 Pro mini',
              snippet: 'vivo X200 Pro mini 需引导用户到「耗电管理 → 允许完全后台行为」，确保定时提醒准时触达。',
            },
          ],
        },
      ],
    },
  ];
  let currentConversationId = 'conv-0';

  let wikis = [
    {
      id: 'wiki-1',
      title: '绿联 NAS 备份与安全策略',
      categoryId: 'cat-tech',
      status: 'published',
      revision: 4,
      updatedAt: '今天 14:20',
      tags: ['NAS', 'WebDAV', '备份'],
      summary: '仅在 Wi-Fi 下探测绿联 NAS 并通过临时副本回滚机制保障备份完整。',
      content: '## 核心原则\n\n仅在连接家庭 Wi-Fi 时探测 WebDAV 目录，避免移动网络产生无效等待。\n\n## 回滚保护\n\n写入失败时自动恢复上一组 `backup.json` 与 `backup.md`，不清理历史旧文件。关联主题：[[Android 后台保活清单]]。',
      suggestions: [
        {
          position: 0,
          status: 'pending',
          summary: 'AI 根据新入库的《Mac LaunchAgent 运维手册》建议补充 SMB 自动重连说明。',
          proposedContent: '## 核心原则\n\n仅在连接家庭 Wi-Fi 时探测 WebDAV 目录，避免移动网络产生无效等待。\n\n## Mac 挂载与回滚保护\n\nMac 唤醒后若 `/Volumes/wangjun_dataHouse` 断开，看门狗自动重连 SMB；手机端写入失败时自动恢复上一组 `backup.json` 与 `backup.md`。关联主题：[[Android 后台保活清单]]。',
        },
      ],
    },
    {
      id: 'wiki-2',
      title: 'Android 后台保活清单',
      categoryId: 'cat-tech',
      status: 'compiled',
      revision: 2,
      updatedAt: '昨天 21:05',
      tags: ['Android', 'OriginOS'],
      summary: 'OriginOS 后台高耗电、自启动与定时提醒白名单要点。',
      content: '## 关键权限\n\n1. 开启自启动与允许后台高耗电。\n2. 授予精确闹钟权限保障定时提醒准点触发。\n\n关联记录：[[绿联 NAS 备份与安全策略]]。',
      suggestions: [],
    },
    {
      id: 'wiki-3',
      title: '颈肩日常活动建议',
      categoryId: 'cat-life',
      status: 'draft',
      revision: 1,
      updatedAt: '12-12',
      tags: ['健康', '办公'],
      summary: '久坐每 45 分钟肩胛轻收与轻收下巴，出现放射性麻木立即停练。',
      content: '## 日常节奏\n\n工作间隙完成 2 组 × 6 次肩胛轻收，保持自然呼吸。',
      suggestions: [],
    },
    {
      id: 'wiki-4',
      title: '个人知识库移动化构想',
      categoryId: 'cat-inbox',
      status: 'draft',
      revision: 1,
      updatedAt: '今天 09:15',
      tags: ['灵感', '知序'],
      summary: '把剪贴板链接与系统分享作为最快收集入口，后端异步 AI 归档。',
      content: '## 核心工作流\n\n手机端负责快搜、问答、随手收藏与阅读批注；Mac 常驻后端负责切片、向量与主题编译。',
      suggestions: [],
    },
  ];

  let reviews = [
    {
      id: 'rev-1',
      kind: 'suggestion',
      wikiId: 'wiki-1',
      title: '绿联 NAS 备份与安全策略',
      label: 'Wiki 更新建议',
      status: 'pending',
      detail: '新资料《Mac LaunchAgent 运维手册》补充了 Mac 唤醒后 SMB 断线重连策略，建议同步更新该主题 Wiki。',
      beforeText: '写入失败时自动恢复上一组 backup.json 与 backup.md，不清理历史旧文件。',
      afterText: 'Mac 唤醒后若 SMB 挂载断开，看门狗自动重连；手机端写入失败时自动恢复上一组 backup.json 与 backup.md。',
    },
    {
      id: 'rev-2',
      kind: 'comparison',
      title: 'OriginOS 权限文档 / 实测反馈笔记',
      label: '资料比较',
      status: 'pending',
      detail: '两份资料均提及电池优化白名单，实测笔记补充了 Android 15 上需要单独跳转系统应用详情页。',
      beforeText: '《OriginOS 权限文档》：通过标准 IgnoreBatteryOptimizations 即可生效。[1]',
      afterText: '《实测反馈笔记》：vivo X200 Pro mini 需引导用户到「耗电管理 → 允许完全后台行为」。[2]',
    },
  ];

  let jobs = [
    {
      id: 'job-101',
      title: 'Android Intent 过滤器开发指南',
      kind: '网页抓取 + AI 归档',
      categoryName: '技术架构',
      status: 'done',
      detail: '已完成切片索引，关联至「Android 后台保活清单」',
      time: '18:40',
    },
    {
      id: 'job-102',
      title: '2026个人所得税专项附加扣除.pdf',
      kind: 'PDF OCR + AI 归档',
      categoryName: '理财税务',
      status: 'running',
      detail: '正在进行 AI 摘要与主题 Wiki 归档…',
      time: '刚刚',
    },
  ];

  const statusLabels = {
    published: '已审核',
    compiled: 'AI 归档',
    draft: '草稿',
  };

  function iconSvg(name) {
    const paths = {
      back: '<path d="M15 18l-6-6 6-6"/><path d="M9 12h10"/>',
      plus: '<path d="M12 5v14"/><path d="M5 12h14"/>',
      jobs: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
      settings: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/>',
      search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/>',
      folder: '<path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>',
      inbox: '<path d="M4 4h16v12h-4l-2 3h-4l-2-3H4z"/>',
      edit: '<path d="M12 20h9"/><path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z"/>',
      book: '<path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/>',
      menu: '<path d="M4 9h16"/><path d="M4 15h10"/>',
    };
    return `<svg viewBox="0 0 24 24" aria-hidden="true">${paths[name] || ''}</svg>`;
  }

  function showToast(text) {
    const toast = byId('kb-toast');
    if (!toast) return;
    toast.textContent = text;
    toast.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toast.classList.remove('show'), 2200);
  }

  function pendingReviewCount() {
    return reviews.filter(item => item.status === 'pending').length;
  }

  function runningJobCount() {
    return jobs.filter(item => item.status === 'running').length;
  }

  function categoryName(id) {
    return categories.find(item => item.id === id)?.name || '手机收集箱';
  }

  function renderHomeCard() {
    const badge = byId('kb-status-badge');
    const footer = byId('kb-meta-home');
    if (!badge || !footer) return;
    if (!serviceOnline) {
      badge.textContent = '离线';
      footer.textContent = 'Mac 服务未连接';
      return;
    }
    const pending = pendingReviewCount();
    const running = runningJobCount();
    if (running > 0) badge.textContent = `归档中 ${running}`;
    else if (pending > 0) badge.textContent = `待核查 ${pending}`;
    else badge.textContent = '在线';
    footer.textContent = routeMode === 'lan' ? '内网直连' : 'kb.wjlhm.top';
  }

  function makeIconBtn(icon, label, onClick, { dot = false } = {}) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'kb-icon-btn';
    btn.setAttribute('aria-label', label);
    btn.title = label;
    btn.innerHTML = iconSvg(icon) + (dot ? '<span class="kb-icon-dot"></span>' : '');
    btn.onclick = onClick;
    return btn;
  }

  function syncTopbar() {
    const titleEl = byId('kb-topbar-title');
    const actionsEl = byId('kb-topbar-actions');
    const backBtn = byId('kb-back-btn');
    if (!titleEl || !actionsEl || !backBtn) return;

    backBtn.innerHTML = iconSvg('back');
    backBtn.onclick = () => back();

    const titles = {
      'wiki-detail': '阅读笔记',
      'wiki-edit': 'Markdown 编辑',
      'review-detail': '核查详情',
      'categories': '知序设置与分类管理',
      'jobs': 'AI 归档队列',
    };
    titleEl.textContent = subView ? titles[subView] : '知序';

    actionsEl.replaceChildren();
    if (subView === 'wiki-detail') {
      actionsEl.append(makeIconBtn('edit', '切换编辑模式', () => { subView = 'wiki-edit'; render(); }));
    } else if (subView === 'wiki-edit') {
      actionsEl.append(makeIconBtn('book', '切回阅读模式', () => { subView = 'wiki-detail'; render(); }));
    } else if (!subView) {
      actionsEl.append(
        makeIconBtn('plus', '新增笔记或收藏', () => openCaptureModal({ source: 'manual' })),
        makeIconBtn('jobs', 'AI 归档队列', () => { subView = 'jobs'; render(); }, { dot: runningJobCount() > 0 }),
        makeIconBtn('settings', '知序设置与分类管理', () => { subView = 'categories'; render(); })
      );
    }
  }

  function renderOfflineView(container) {
    const card = node('div', '', 'kb-offline-card');
    card.innerHTML = `
      <div style="font-size:32px;">💻</div>
      <div style="font-size:15px;font-weight:700;">知序 Mac 服务当前不可用</div>
      <div class="muted" style="font-size:12px;line-height:1.55;">
        当前无法连接 ${routeMode === 'lan' ? lanServiceUrl + ' / ' + publicServiceUrl : publicServiceUrl}。如果 Mac 已关机或休眠，请开机唤醒后重试（launchd 看门狗会自动拉起服务）。
      </div>
    `;
    card.append(
      button('重新检测连接', () => {
        showToast('正在检测 Mac 知识库服务…');
        if (serviceOnline) render();
        else showToast('Mac 服务仍未响应（可在右侧模拟器切换在线）');
      }, 'kb-primary-btn')
    );
    container.append(card);
  }

  function renderMarkdownHtml(text, { isAnswer = false } = {}) {
    return text
      .replaceAll('&', '&amp;')
      .replaceAll('<', '&lt;')
      .replaceAll('>', '&gt;')
      .replace(/^## (.+)$/gm, '<h2>$1</h2>')
      .replace(/`([^`\n]+)`/g, '<code>$1</code>')
      .replace(/\[\[([^\]\n]+)\]\]/g, (_, target) => `<button type="button" class="kb-wiki-link" data-wiki-title="${target}">[[${target}]]</button>`)
      .replace(/\[(\d+)\]/g, (_, n) => isAnswer ? `<button type="button" class="kb-cite-btn" data-cite="${n}">[${n}]</button>` : `[${n}]`)
      .replace(/\n/g, '<br>');
  }

  function defaultSessionTitle(modeId) {
    return modeId === 'search' ? '新检索' : '新对话';
  }

  function isConversationBlank(conv) {
    return !conv.turns.length && !(conv.searchQuery && conv.searchQuery.trim()) && !(conv.draftInput && conv.draftInput.trim());
  }

  function activeConversation() {
    return conversations.find(c => c.id === currentConversationId) || conversations[0] || null;
  }

  function syncActiveDraftFromInput() {
    const domEl = byId('kb-qa-input');
    if (domEl) qaInput = domEl.value;
    const cur = activeConversation();
    if (cur) {
      cur.draftInput = qaInput;
      if (!cur.turns.length && !(cur.searchQuery && cur.searchQuery.trim())) {
        cur.title = qaInput.trim() ? qaInput.trim() : defaultSessionTitle(cur.mode || qaSubMode);
      }
      if (qaInput.trim()) cur.updatedAt = '草稿';
    }
  }

  function startNewConversation({ forceIfEmpty = false } = {}) {
    syncActiveDraftFromInput();
    const cur = activeConversation();
    if (cur && (cur.mode || 'ask') === qaSubMode && isConversationBlank(cur) && !qaInput.trim() && !forceIfEmpty) {
      return;
    }
    const id = 'conv-' + Date.now();
    conversations = conversations.filter(c => !isConversationBlank(c));
    conversations.unshift({
      id,
      mode: qaSubMode,
      title: defaultSessionTitle(qaSubMode),
      scopeCategoryId: qaScopeCategoryId,
      groupLabel: '今天',
      updatedAt: '刚刚',
      draftInput: '',
      searchQuery: '',
      turns: [],
    });
    currentConversationId = id;
    qaInput = '';
    submittedSearchQuery = '';
    render();
  }

  function toggleModeMenu(force) {
    modeMenuOpen = force !== undefined ? force : !modeMenuOpen;
    render();
  }

  function selectQaMode(modeId) {
    syncActiveDraftFromInput();
    modeMenuOpen = false;
    const cur = activeConversation();
    qaInput = '';
    submittedSearchQuery = '';
    qaSubMode = modeId;
    if (cur && (cur.mode || 'ask') === modeId && isConversationBlank(cur)) {
      conversations = conversations.filter(c => c.id === cur.id || !isConversationBlank(c));
      render();
      return;
    }
    startNewConversation({ forceIfEmpty: true });
  }

  function openCategoryPickerModal({ title = '选择知识分类', selectedId = 'all', includeAll = true, onSelect }) {
    byId('kb-picker-title').textContent = title;
    const searchEl = byId('kb-picker-search');
    const listEl = byId('kb-picker-list');
    searchEl.value = '';

    function drawList(filter) {
      const term = filter.trim().toLowerCase();
      listEl.replaceChildren();
      const items = [];
      if (includeAll && (!term || '全库全部'.includes(term))) {
        items.push({ id: 'all', name: '全部知识库（全库）', color: '#10b981', count: wikis.length, desc: '跨所有启用分类检索与作答' });
      }
      categories
        .filter(c => c.enabled && (!term || c.name.toLowerCase().includes(term) || (c.description || '').toLowerCase().includes(term)))
        .forEach(c => {
          const cnt = wikis.filter(w => w.categoryId === c.id).length;
          items.push({ id: c.id, name: c.name, color: c.color, count: cnt, desc: c.description || '分类文件夹' });
        });
      if (!items.length) {
        listEl.append(node('div', '没有找到匹配的分类', 'muted'));
        return;
      }
      items.forEach(item => {
        const row = document.createElement('button');
        row.type = 'button';
        row.className = 'kb-list-item';
        const isCurrent = item.id === selectedId;
        row.innerHTML = `
          <div class="kb-row-between">
            <span style="display:inline-flex;align-items:center;gap:8px;font-weight:700;font-size:13.5px;">
              <span class="kb-cat-dot" style="background:${item.color}"></span>
              <span>${item.name}</span>
            </span>
            <span class="kb-pill ${isCurrent ? 'ready' : ''}">${isCurrent ? '当前 · ' : ''}${item.count} 篇</span>
          </div>
          <div class="muted" style="font-size:11px;">${item.desc}</div>
        `;
        row.onclick = () => {
          hideOverlay('modal-kb-picker');
          onSelect(item.id);
        };
        listEl.append(row);
      });
    }

    searchEl.oninput = e => drawList(e.target.value);
    drawList('');
    showOverlay('modal-kb-picker');
  }

  function openHistoryDrawer() {
    syncActiveDraftFromInput();
    const titleEl = byId('kb-history-title');
    if (titleEl) {
      titleEl.textContent = qaSubMode === 'search' ? '关键词快搜历史' : 'AI 提问历史';
    }
    const newBtn = byId('kb-drawer-new-chat');
    if (newBtn) {
      newBtn.textContent = qaSubMode === 'search' ? '＋ 新建空白检索' : '＋ 新建空白对话';
      newBtn.onclick = () => {
        hideOverlay('drawer-kb-history');
        startNewConversation();
      };
    }
    const listEl = byId('kb-history-list');
    listEl.replaceChildren();
    let totalRendered = 0;
    ['今天', '最近 7 天'].forEach(group => {
      const groupItems = conversations.filter(c =>
        (c.groupLabel || '今天') === group &&
        (c.mode || 'ask') === qaSubMode &&
        (!isConversationBlank(c) || c.id === currentConversationId)
      );
      if (!groupItems.length) return;
      totalRendered += groupItems.length;
      const gLabel = node('div', group, 'muted');
      gLabel.style.fontSize = '11px';
      gLabel.style.marginTop = '4px';
      listEl.append(gLabel);
      groupItems.forEach(conv => {
        const modeId = conv.mode || 'ask';
        const isSearch = modeId === 'search';
        const hasDraft = Boolean(conv.draftInput && conv.draftInput.trim());
        const item = document.createElement('button');
        item.type = 'button';
        item.className = 'kb-history-item' + (conv.id === currentConversationId ? ' active' : '');
        const scopeLabel = conv.scopeCategoryId === 'all' ? '全库' : categoryName(conv.scopeCategoryId);
        const titleText = (!conv.turns.length && !(conv.searchQuery && conv.searchQuery.trim()) && hasDraft) ? conv.draftInput.trim() : conv.title;
        const modePill = `<span class="kb-pill ${isSearch ? '' : 'ready'}" style="font-size:10px;">${isSearch ? '关键词快搜' : 'AI 提问'}</span>`;
        const statusDesc = isSearch
          ? (conv.searchQuery ? '已检索' : (hasDraft ? '未检索草稿' : '空白检索'))
          : (conv.turns.length > 0 ? `${conv.turns.length} 轮问答` : (hasDraft ? '未发送草稿' : '空白对话'));
        item.innerHTML = `
          <div class="kb-row-between">
            <strong style="font-size:13px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${isSearch ? '🔍 ' : '✨ '}${hasDraft ? '📝 ' : ''}${titleText}</strong>
            ${hasDraft ? '<span class="kb-pill warn">草稿</span>' : `<span class="muted" style="font-size:10px;flex-shrink:0;">${conv.updatedAt}</span>`}
          </div>
          <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;margin-top:2px;">
            ${modePill}
            <span class="muted" style="font-size:11px;">${statusDesc} · 范围：${scopeLabel}</span>
          </div>
        `;
        item.onclick = () => {
          syncActiveDraftFromInput();
          conversations = conversations.filter(c => c.id === conv.id || !isConversationBlank(c));
          currentConversationId = conv.id;
          qaSubMode = conv.mode || 'ask';
          qaScopeCategoryId = conv.scopeCategoryId || 'all';
          qaInput = conv.draftInput || '';
          submittedSearchQuery = qaSubMode === 'search' ? (conv.searchQuery || '') : '';
          hideOverlay('drawer-kb-history');
          render();
        };
        listEl.append(item);
      });
    });
    if (totalRendered === 0) {
      listEl.append(node('div', qaSubMode === 'search' ? '暂无关键词快搜记录' : '暂无 AI 提问记录', 'muted'));
    }
    showOverlay('drawer-kb-history');
  }

  /* 1. 问答快搜（Gemini 风格顶部抽屉栏 + 底部单胶囊输入法确认 + 尾随模式切换弹框） */
  function renderQaTab(container) {
    const sessionBar = node('div', '', 'kb-session-bar');
    const drawerBtn = makeIconBtn('menu', '打开对话历史抽屉', () => openHistoryDrawer());
    const scopeLabel = qaScopeCategoryId === 'all' ? '范围：全库 ▾' : `${categoryName(qaScopeCategoryId)} ▾`;
    const scopeBtn = button(`📂 ${scopeLabel}`, () => openCategoryPickerModal({
      title: '切换问答 / 检索范围',
      selectedId: qaScopeCategoryId,
      includeAll: true,
      onSelect: id => {
        qaScopeCategoryId = id;
        const conv = activeConversation();
        if (conv && !conv.turns.length) conv.scopeCategoryId = id;
        render();
      },
    }), 'kb-pill-btn' + (qaScopeCategoryId !== 'all' ? ' accent' : ''));
    scopeBtn.style.margin = '0 auto';
    const newChatBtn = makeIconBtn('edit', qaSubMode === 'ask' ? '新建空白对话' : '新建空白检索', () => {
      startNewConversation();
    });
    sessionBar.append(drawerBtn, scopeBtn, newChatBtn);
    container.append(sessionBar);

    const stage = node('div', '', 'kb-chat-stream');
    container.append(stage);

    function submitAsk(customPrompt) {
      const q = (customPrompt !== undefined ? customPrompt : qaInput).trim();
      if (!q) { showToast('请先输入问题'); return; }
      let conv = activeConversation();
      if (!conv) {
        startNewConversation({ toast: '' });
        conv = activeConversation();
      }
      if (!conv.turns.length) conv.title = q;
      conv.draftInput = '';
      conv.scopeCategoryId = qaScopeCategoryId;
      conv.updatedAt = '刚刚';
      conv.turns.push({
        id: 'turn-' + Date.now(),
        question: q,
        content: `已检索「${qaScopeCategoryId === 'all' ? '全库' : categoryName(qaScopeCategoryId)}」有效原文与已审核 Wiki：关于「${q}」，核心结论均附原文位置引用[1]，且本轮对话已自动保留用于系统设置 NAS 备份。`,
        time: '刚刚',
        evidence: [
          {
            number: 1,
            sourceTitle: '知序检索与证据核验说明.md',
            location: '证据核验流水线 · 第 2 节',
            snippet: '每次问答都重新检索当前有效原文，已审核且来源有效的 Wiki 辅助定位和归纳，不复用旧答案缓存。',
          },
        ],
      });
      qaInput = '';
      render();
      logAction('知序多轮对话新增一轮 · ' + q);
    }

    function submitSearch(customTerm) {
      const q = (customTerm !== undefined ? customTerm : qaInput).trim();
      if (!q) { showToast('请输入关键词后按输入法确认键搜索'); return; }
      let conv = activeConversation();
      if (!conv || (conv.mode || 'ask') !== 'search' || (conv.searchQuery && conv.searchQuery !== q)) {
        if (conv) conv.draftInput = '';
        const id = 'conv-' + Date.now();
        conv = {
          id,
          mode: 'search',
          title: q,
          scopeCategoryId: qaScopeCategoryId,
          groupLabel: '今天',
          updatedAt: '刚刚',
          draftInput: '',
          searchQuery: q,
          turns: [],
        };
        conversations = conversations.filter(c => !isConversationBlank(c));
        conversations.unshift(conv);
        currentConversationId = id;
      } else {
        conv.mode = 'search';
        conv.title = q;
        conv.draftInput = '';
        conv.scopeCategoryId = qaScopeCategoryId;
        conv.updatedAt = '刚刚';
        conv.searchQuery = q;
      }
      qaInput = '';
      submittedSearchQuery = q;
      render();
      logAction('知序关键词快搜 · ' + q);
    }

    function renderStage() {
      stage.replaceChildren();
      if (qaSubMode === 'search') {
        const term = submittedSearchQuery.trim().toLowerCase();
        if (!term) {
          const searchWelcome = node('div', '', 'kb-chat-welcome');
          searchWelcome.innerHTML = `
            <div style="font-size:28px;">🔍</div>
            <strong style="font-size:16px;">关键词快搜</strong>
            <div class="muted" style="font-size:12px;line-height:1.5;">
              输入标题、标签或原文关键词，按输入法确认键检索。
            </div>
          `;
          stage.append(searchWelcome);
          return;
        }
        const matched = wikis.filter(w =>
          (qaScopeCategoryId === 'all' || w.categoryId === qaScopeCategoryId) &&
          (w.title.toLowerCase().includes(term) || w.content.toLowerCase().includes(term) || w.tags.some(t => t.toLowerCase().includes(term)))
        );
        const hint = node('div', `「${submittedSearchQuery}」命中 ${matched.length} 篇主题笔记`, 'muted');
        hint.style.fontSize = '11px';
        stage.append(hint);
        matched.forEach(wiki => {
          const row = document.createElement('button');
          row.type = 'button';
          row.className = 'kb-list-item';
          row.innerHTML = `
            <div class="kb-row-between">
              <strong style="font-size:13.5px;">📄 ${wiki.title}</strong>
              <span class="kb-pill ${wiki.status === 'published' ? 'ready' : ''}">${categoryName(wiki.categoryId)}</span>
            </div>
            <div class="muted" style="font-size:11.5px;line-height:1.5;">${wiki.summary}</div>
          `;
          row.onclick = () => { currentWikiId = wiki.id; subView = 'wiki-detail'; render(); };
          stage.append(row);
        });
        if (!matched.length) {
          stage.append(node('div', '没有匹配笔记，可点击输入框右侧切换为「AI 提问」。', 'muted'));
        }
        return;
      }

      const conv = activeConversation();
      if (!conv || !conv.turns.length) {
        const welcome = node('div', '', 'kb-chat-welcome');
        welcome.innerHTML = `
          <div style="font-size:28px;">✨</div>
          <strong style="font-size:16px;">你好，向「知序」提问</strong>
          <div class="muted" style="font-size:12px;line-height:1.5;">
            仅基于真实原文与已核验 Wiki 作答
          </div>
        `;
        stage.append(welcome);
        return;
      }

      conv.turns.forEach(turn => {
        const userWrap = node('div', '', 'kb-user-bubble-wrap');
        const bubble = node('div', turn.question, 'kb-user-bubble');
        userWrap.append(bubble);
        stage.append(userWrap);

        const aiBlock = node('div', '', 'kb-ai-turn');
        aiBlock.innerHTML = `
          <div class="kb-ai-header">
            <span>知序 · 基于原文证据</span>
            <span class="kb-pill ready">已核验</span>
          </div>
          <div class="kb-prose">${renderMarkdownHtml(turn.content, { isAnswer: true })}</div>
        `;
        aiBlock.querySelectorAll('.kb-cite-btn').forEach(btn => {
          btn.onclick = () => {
            const num = Number(btn.dataset.cite);
            const ev = turn.evidence.find(item => item.number === num) || turn.evidence[0];
            openEvidenceModal(ev);
          };
        });
        const actionsRow = node('div', '', 'kb-ai-actions');
        actionsRow.append(
          button('复制回答', () => showToast('已复制回答内容'), 'kb-mini-action'),
          button(`查看证据 (${turn.evidence.length})`, () => turn.evidence[0] && openEvidenceModal(turn.evidence[0]), 'kb-mini-action')
        );
        aiBlock.append(actionsRow);
        stage.append(aiBlock);
      });
    }

    renderStage();

    const composer = node('div', '', 'kb-composer');
    const inputEl = document.createElement('input');
    inputEl.id = 'kb-qa-input';
    inputEl.type = qaSubMode === 'search' ? 'search' : 'text';
    inputEl.enterKeyHint = qaSubMode === 'search' ? 'search' : 'send';
    inputEl.className = 'kb-composer-input';
    inputEl.placeholder = qaSubMode === 'ask' ? '输入提问，按键盘确认键发送…' : '输入关键词，按键盘确认键搜索…';
    inputEl.value = qaInput;
    inputEl.oninput = e => {
      qaInput = e.target.value;
      const cur = activeConversation();
      if (cur) cur.draftInput = qaInput;
    };
    inputEl.onkeydown = e => {
      if (e.key === 'Enter') {
        e.preventDefault();
        if (qaSubMode === 'ask') submitAsk();
        else submitSearch();
      }
    };
    const modeSwitchBtn = button(qaSubMode === 'ask' ? '✨ AI提问 ▾' : '🔍 快搜 ▾', () => toggleModeMenu(), 'kb-mode-pill-btn');
    modeSwitchBtn.setAttribute('aria-label', '切换 AI 提问或关键词快搜模式');
    modeSwitchBtn.setAttribute('aria-expanded', String(modeMenuOpen));
    composer.append(inputEl, modeSwitchBtn);
    if (modeMenuOpen) {
      const scrim = node('div', '', 'kb-popover-scrim');
      scrim.onclick = () => toggleModeMenu(false);
      const popover = node('div', '', 'kb-mode-popover');
      popover.setAttribute('role', 'menu');
      [
        { id: 'ask', label: '✨ AI 提问' },
        { id: 'search', label: '🔍 关键词快搜' },
      ].forEach(opt => {
        const active = qaSubMode === opt.id;
        const item = document.createElement('button');
        item.type = 'button';
        item.className = 'kb-mode-menu-item' + (active ? ' active' : '');
        item.setAttribute('role', 'menuitem');
        item.innerHTML = `<span>${opt.label}</span><span>${active ? '✓' : ''}</span>`;
        item.onclick = () => selectQaMode(opt.id);
        popover.append(item);
      });
      container.append(scrim);
      composer.append(popover);
    }
    container.append(composer);
  }

  /* 2. 库目录（两层级导航：L1 分类总览 -> L2 单分类聚焦笔记，不相互挤压 + 移除顶部重复描述与重复按钮） */
  function renderVaultTab(container) {
    if (!vaultFolderId) {
      const searchWrap = node('div', '', 'kb-search-bar');
      searchWrap.innerHTML = iconSvg('search');
      const filterEl = document.createElement('input');
      filterEl.type = 'search';
      filterEl.placeholder = '按名称筛选分类文件夹…';
      filterEl.value = vaultFolderFilter;
      filterEl.oninput = e => {
        vaultFolderFilter = e.target.value;
        drawFolders();
      };
      searchWrap.append(filterEl);
      if (vaultFolderFilter) {
        const clr = button('✕', () => { vaultFolderFilter = ''; render(); }, 'kb-search-clear');
        searchWrap.append(clr);
      }
      container.append(searchWrap);

      const listBox = node('div', '', 'kb-vault-tree');
      container.append(listBox);

      function drawFolders() {
        listBox.replaceChildren();
        const term = vaultFolderFilter.trim().toLowerCase();
        const matchedCats = categories.filter(c =>
          !term || c.name.toLowerCase().includes(term) || (c.description || '').toLowerCase().includes(term)
        );
        if (!matchedCats.length) {
          listBox.append(node('div', '未找到匹配分类，可点顶栏 ＋ 新建或进入设置管理', 'muted'));
          return;
        }
        matchedCats.forEach(cat => {
          const count = wikis.filter(w => w.categoryId === cat.id).length;
          const row = document.createElement('button');
          row.type = 'button';
          row.className = 'kb-folder-summary-row';
          row.innerHTML = `
            <span class="kb-cat-dot" style="background:${cat.color}"></span>
            <div style="flex:1;min-width:0;">
              <div style="font-size:14px;font-weight:700;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${cat.name}</div>
              <div class="muted" style="font-size:11px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${cat.description || '分类文件夹'}</div>
            </div>
            <span class="muted" style="font-size:12px;font-weight:600;">${count} 篇 ›</span>
          `;
          row.onclick = () => {
            vaultFolderId = cat.id;
            vaultNoteFilter = '';
            render();
          };
          listBox.append(row);
        });
      }
      drawFolders();
      return;
    }

    const currentCat = categories.find(c => c.id === vaultFolderId) || categories[0];
    const folderNotesAll = wikis.filter(w => w.categoryId === currentCat.id);

    const navBar = node('div', '', 'kb-folder-nav-bar');
    navBar.append(
      button('← 所有分类', () => { vaultFolderId = null; render(); }, 'kb-pill-btn'),
      button(`📂 ${currentCat.name} (${folderNotesAll.length}) ▾`, () => openCategoryPickerModal({
        title: '切换到其他分类目录',
        selectedId: currentCat.id,
        includeAll: false,
        onSelect: id => {
          vaultFolderId = id;
          vaultNoteFilter = '';
          render();
        },
      }), 'kb-pill-btn accent')
    );
    container.append(navBar);

    const noteSearchWrap = node('div', '', 'kb-search-bar');
    noteSearchWrap.innerHTML = iconSvg('search');
    const noteFilterEl = document.createElement('input');
    noteFilterEl.type = 'search';
    noteFilterEl.placeholder = `在「${currentCat.name}」内筛选笔记…`;
    noteFilterEl.value = vaultNoteFilter;
    noteFilterEl.oninput = e => {
      vaultNoteFilter = e.target.value;
      drawNotes();
    };
    noteSearchWrap.append(noteFilterEl);
    container.append(noteSearchWrap);

    const notesBox = node('div', '', '');
    container.append(notesBox);

    function drawNotes() {
      notesBox.replaceChildren();
      const term = vaultNoteFilter.trim().toLowerCase();
      const filtered = folderNotesAll.filter(w =>
        !term || w.title.toLowerCase().includes(term) || w.summary.toLowerCase().includes(term)
      );
      if (!filtered.length) {
        notesBox.append(node('div', '当前分类暂无匹配笔记，点顶栏 ＋ 可收藏或记笔记。', 'muted'));
        return;
      }
      filtered.forEach(wiki => {
        const pendingSugg = wiki.suggestions.some(s => s.status === 'pending');
        const fileBtn = document.createElement('button');
        fileBtn.type = 'button';
        fileBtn.className = 'kb-list-item';
        fileBtn.innerHTML = `
          <div class="kb-row-between">
            <strong style="font-size:13.5px;">${wiki.title}.md</strong>
            <span class="kb-pill ${pendingSugg ? 'warn' : wiki.status === 'published' ? 'ready' : ''}">
              ${pendingSugg ? 'AI 建议' : statusLabels[wiki.status]}
            </span>
          </div>
          <div class="muted" style="font-size:11.5px;line-height:1.45;">${wiki.summary}</div>
        `;
        fileBtn.onclick = () => {
          currentWikiId = wiki.id;
          subView = 'wiki-detail';
          render();
        };
        notesBox.append(fileBtn);
      });
    }
    drawNotes();
  }

  /* 3. 待核查收件箱 */
  function renderReviewsTab(container) {
    const pending = reviews.filter(r => r.status === 'pending');
    const history = reviews.filter(r => r.status !== 'pending');

    const summary = node('div', `待核查 ${pending.length} 项 · 已处理 ${history.length} 项`, 'muted');
    summary.style.fontSize = '11px';
    container.append(summary);

    if (!pending.length) {
      container.append(node('div', '暂无待核查事项。AI 归档产生新的 Wiki 更新建议或资料比较后会显示在这里。', 'kb-card muted'));
    }

    pending.forEach(item => {
      const row = document.createElement('button');
      row.type = 'button';
      row.className = 'kb-list-item';
      row.innerHTML = `
        <div class="kb-row-between">
          <span class="kb-pill warn">${item.label}</span>
          <span class="muted" style="font-size:10px;">点击核对原文</span>
        </div>
        <strong style="font-size:14px;">${item.title}</strong>
        <div class="muted" style="font-size:12px;line-height:1.5;">${item.detail}</div>
      `;
      row.onclick = () => {
        currentReviewId = item.id;
        subView = 'review-detail';
        render();
      };
      container.append(row);
    });

    if (history.length) {
      const histLabel = node('div', '最近已处理', 'muted');
      histLabel.style.fontSize = '11px';
      histLabel.style.marginTop = '6px';
      container.append(histLabel);
      history.forEach(item => {
        const row = node('div', '', 'kb-list-item');
        row.innerHTML = `
          <div class="kb-row-between">
            <strong style="font-size:13px;">${item.title}</strong>
            <span class="kb-pill ${item.status === 'accepted' ? 'ready' : ''}">${item.status === 'accepted' ? '已采纳' : '已忽略'}</span>
          </div>
          <div class="muted" style="font-size:11px;">${item.label}</div>
        `;
        container.append(row);
      });
    }
  }

  /* 4. Obsidian 阅读模式（Properties + Callout + Backlinks） */
  function renderWikiDetail(container) {
    const wiki = wikis.find(w => w.id === currentWikiId);
    if (!wiki) { subView = null; render(); return; }

    const crumb = node('div', '', 'kb-breadcrumb');
    crumb.innerHTML = `<span class="kb-cat-dot" style="background:${categories.find(c => c.id === wiki.categoryId)?.color || '#10b981'}"></span><span>${categoryName(wiki.categoryId)}</span><span>/</span><span>${wiki.title}.md</span>`;
    container.append(crumb);

    const h1 = node('div', wiki.title, 'kb-note-h1');
    container.append(h1);

    const props = document.createElement('details');
    props.className = 'kb-properties';
    props.innerHTML = `
      <summary>
        <span>笔记属性 Properties</span>
        <span class="kb-pill ${wiki.status === 'published' ? 'ready' : ''}">${statusLabels[wiki.status]} · v${wiki.revision}</span>
      </summary>
      <div class="kb-prop-grid">
        <span class="muted">tags</span>
        <div style="display:flex;gap:5px;flex-wrap:wrap;">${wiki.tags.map(t => `<span class="kb-pill link">#${t}</span>`).join('')}</div>
        <span class="muted">updated</span>
        <span>${wiki.updatedAt}</span>
        <span class="muted">vault</span>
        <span>${categoryName(wiki.categoryId)}</span>
      </div>
    `;
    container.append(props);

    const pendingSuggestion = wiki.suggestions.find(s => s.status === 'pending');
    if (pendingSuggestion) {
      const callout = node('div', '', 'kb-callout');
      callout.innerHTML = `
        <div class="kb-row-between">
          <strong style="font-size:12.5px;color:var(--amber);">💡 AI 归档更新建议</strong>
          <span class="kb-pill warn">待确认</span>
        </div>
        <div style="font-size:12px;line-height:1.5;">${pendingSuggestion.summary}</div>
      `;
      const actions = node('div', '', 'kb-dialog-actions');
      actions.append(
        button('忽略', () => {
          pendingSuggestion.status = 'rejected';
          wiki.revision += 1;
          const linkedReview = reviews.find(r => r.wikiId === wiki.id && r.status === 'pending');
          if (linkedReview) linkedReview.status = 'rejected';
          showToast('已忽略更新建议');
          render();
        }, 'kb-text-btn'),
        button('应用建议为草稿', () => {
          pendingSuggestion.status = 'accepted';
          wiki.content = pendingSuggestion.proposedContent;
          wiki.status = 'draft';
          wiki.revision += 1;
          wiki.updatedAt = '刚刚';
          const linkedReview = reviews.find(r => r.wikiId === wiki.id && r.status === 'pending');
          if (linkedReview) linkedReview.status = 'accepted';
          showToast('已应用建议并同步 NAS Wiki');
          render();
        }, 'kb-text-btn confirm')
      );
      callout.append(actions);
      container.append(callout);
    }

    const prose = node('div', '', 'kb-prose');
    prose.innerHTML = renderMarkdownHtml(wiki.content);
    prose.querySelectorAll('.kb-wiki-link').forEach(link => {
      link.onclick = () => {
        const target = wikis.find(w => w.title === link.dataset.wikiTitle);
        if (target) {
          currentWikiId = target.id;
          render();
        } else {
          showToast('未找到关联笔记：' + link.dataset.wikiTitle);
        }
      };
    });
    container.append(prose);

    const backlinks = wikis.filter(w => w.id !== wiki.id && w.content.includes(`[[${wiki.title}]]`));
    const backlinkBox = document.createElement('details');
    backlinkBox.className = 'kb-properties';
    backlinkBox.style.marginTop = '8px';
    backlinkBox.innerHTML = `<summary><span>反向链接 Backlinks</span><span class="muted">${backlinks.length}</span></summary>`;
    if (backlinks.length) {
      backlinks.forEach(b => {
        const linkBtn = button(`[[${b.title}]]`, () => { currentWikiId = b.id; render(); }, 'kb-wiki-link');
        linkBtn.style.display = 'block';
        linkBtn.style.marginTop = '6px';
        backlinkBox.append(linkBtn);
      });
    } else {
      const none = node('div', '暂无其他笔记双链到此页', 'muted');
      none.style.marginTop = '6px';
      backlinkBox.append(none);
    }
    container.append(backlinkBox);
  }

  /* 5. Obsidian Markdown 编辑模式 + 快捷工具条 */
  function renderWikiEdit(container) {
    const wiki = wikis.find(w => w.id === currentWikiId);
    if (!wiki) { subView = null; render(); return; }

    const titleField = node('div', '', 'kb-field');
    titleField.innerHTML = '<label for="kb-edit-title">标题</label>';
    const titleInput = document.createElement('input');
    titleInput.id = 'kb-edit-title';
    titleInput.className = 'kb-input';
    titleInput.value = wiki.title;
    titleField.append(titleInput);

    const tagsField = node('div', '', 'kb-field');
    tagsField.innerHTML = '<label for="kb-edit-tags">标签（逗号分隔）</label>';
    const tagsInput = document.createElement('input');
    tagsInput.id = 'kb-edit-tags';
    tagsInput.className = 'kb-input';
    tagsInput.value = wiki.tags.join(', ');
    tagsField.append(tagsInput);

    const editorField = node('div', '', 'kb-field');
    editorField.innerHTML = `<label for="kb-edit-content">Markdown 正文（修订 v${wiki.revision} 保护）</label>`;
    const toolbar = node('div', '', 'kb-md-toolbar');
    const contentInput = document.createElement('textarea');
    contentInput.id = 'kb-edit-content';
    contentInput.className = 'kb-markdown-editor';
    contentInput.value = wiki.content;

    const snippets = [
      ['H2', '## '],
      ['- [ ]', '- [ ] '],
      ['[[]]', '[[]]'],
      ['**B**', '****'],
      ['`code`', '``'],
      ['>', '> '],
    ];
    snippets.forEach(([label, insert]) => {
      toolbar.append(button(label, () => {
        const pos = contentInput.selectionStart ?? contentInput.value.length;
        const val = contentInput.value;
        contentInput.value = val.slice(0, pos) + insert + val.slice(pos);
        contentInput.focus();
      }, 'kb-md-tool'));
    });

    editorField.append(toolbar, contentInput);
    container.append(titleField, tagsField, editorField);

    const actions = node('div', '', '');
    actions.style.display = 'grid';
    actions.style.gap = '8px';
    actions.style.marginTop = 'auto';
    actions.append(
      button('保存并发布已审核版本', () => saveWikiEdit(true), 'kb-primary-btn'),
      button('保存为草稿', () => saveWikiEdit(false), 'kb-secondary-btn')
    );
    container.append(actions);

    function saveWikiEdit(publish) {
      const nextTitle = titleInput.value.trim();
      const nextContent = contentInput.value.trim();
      if (!nextTitle || !nextContent) {
        showToast('标题和正文不能为空');
        return;
      }
      wiki.title = nextTitle;
      wiki.tags = tagsInput.value.split(/[,，]/).map(s => s.trim()).filter(Boolean);
      wiki.content = nextContent;
      wiki.summary = nextContent.replace(/[#*`>]/g, '').split('\n').find(l => l.trim())?.slice(0, 60) || wiki.summary;
      wiki.status = publish ? 'published' : 'draft';
      wiki.revision += 1;
      wiki.updatedAt = '刚刚';
      subView = 'wiki-detail';
      render();
      showToast(publish ? '已发布新版本并同步 NAS Wiki' : '已保存为草稿');
      logAction(`Wiki「${wiki.title}」已更新为 v${wiki.revision}（${publish ? '已审核' : '草稿'}）`);
    }
  }

  function renderReviewDetail(container) {
    const rev = reviews.find(r => r.id === currentReviewId);
    if (!rev) { subView = null; render(); return; }

    const card = node('div', '', 'kb-card');
    card.innerHTML = `
      <div class="kb-row-between">
        <span class="kb-pill warn">${rev.label}</span>
        <span class="muted" style="font-size:11px;">需人工核对原文</span>
      </div>
      <strong style="font-size:15px;">${rev.title}</strong>
      <div class="muted" style="font-size:12px;line-height:1.5;">${rev.detail}</div>
      <div style="font-size:11px;font-weight:600;color:var(--muted);margin-top:4px;">当前内容 / 依据 A</div>
      <div class="kb-diff-box">${rev.beforeText}</div>
      <div style="font-size:11px;font-weight:600;color:var(--accent);margin-top:4px;">建议更新 / 依据 B</div>
      <div class="kb-diff-box">${rev.afterText}</div>
    `;
    container.append(card);

    const actions = node('div', '', '');
    actions.style.display = 'grid';
    actions.style.gap = '8px';
    actions.style.marginTop = 'auto';
    actions.append(
      button(rev.kind === 'suggestion' ? '采纳并应用更新' : '确认并记录比对结果', () => {
        rev.status = 'accepted';
        if (rev.kind === 'suggestion' && rev.wikiId) {
          const wiki = wikis.find(w => w.id === rev.wikiId);
          const s = wiki?.suggestions.find(item => item.status === 'pending');
          if (wiki && s) {
            s.status = 'accepted';
            wiki.content = s.proposedContent;
            wiki.status = 'draft';
            wiki.revision += 1;
            wiki.updatedAt = '刚刚';
          }
        }
        subView = null;
        render();
        showToast('已确认核查结果');
      }, 'kb-primary-btn'),
      button('忽略 / 驳回', () => {
        rev.status = 'rejected';
        if (rev.kind === 'suggestion' && rev.wikiId) {
          const wiki = wikis.find(w => w.id === rev.wikiId);
          const s = wiki?.suggestions.find(item => item.status === 'pending');
          if (s) s.status = 'rejected';
        }
        subView = null;
        render();
        showToast('已忽略该核查项');
      }, 'kb-secondary-btn')
    );
    container.append(actions);
  }

  function renderCategoriesView(container) {
    const routeLabel = !serviceOnline
      ? '未连接'
      : (routeMode === 'lan' ? '内网直连' : 'kb.wjlhm.top');
    const channelText = routeMode === 'lan' ? '局域网直连（同 Wi-Fi 自动优先）' : publicServiceUrl;
    const statusCard = node('div', '', 'kb-card');
    statusCard.innerHTML = `
      <div class="kb-row-between">
        <strong style="font-size:13px;">智能连接（内网优先 + 公网兜底）</strong>
        <span class="kb-pill ${serviceOnline ? 'ready' : 'danger'}">${routeLabel}</span>
      </div>
      <div class="muted" style="font-size:11px;line-height:1.5;">
        当前通道：${channelText}。离家自动切回 ${publicServiceUrl}；问答对话记录跟随「系统设置 → NAS 备份」同步导出。
      </div>
    `;
    const reprobeBtn = button('重新检测并优选线路', () => {
      showToast(routeMode === 'lan' ? '内网直连已就绪' : `已自动回退公网隧道（${publicServiceUrl}）`);
    }, 'kb-secondary-btn');
    reprobeBtn.style.minHeight = '36px';
    statusCard.append(reprobeBtn);
    container.append(statusCard);

    const catHeading = node('div', '分类目录管理（点击整行可编辑名称、颜色与 AI 整理重点）', 'muted');
    catHeading.style.fontSize = '11px';
    catHeading.style.marginTop = '4px';
    container.append(catHeading);

    categories.forEach(cat => {
      const row = document.createElement('button');
      row.type = 'button';
      row.className = 'kb-list-item';
      row.innerHTML = `
        <div class="kb-row-between">
          <span style="display:inline-flex;align-items:center;gap:8px;font-size:14px;font-weight:700;">
            <span class="kb-cat-dot" style="background:${cat.color}"></span>
            <span>${cat.name}</span>
          </span>
          <span class="kb-pill ${cat.enabled ? 'ready' : ''}">${cat.enabled ? '已启用' : '已停用'} · v${cat.revision}</span>
        </div>
        <div class="muted" style="font-size:12px;line-height:1.45;">${cat.description || '暂无简介'}</div>
        ${cat.rules ? `<div style="font-size:11px;color:var(--kb-link);">AI 重点：${cat.rules}</div>` : ''}
        <div class="muted" style="font-size:10px;">资料 ${cat.sources} 份 · Wiki ${cat.wiki} 篇</div>
      `;
      row.onclick = () => openCategoryModal({ existing: cat });
      container.append(row);
    });

    const footer = node('div', '', '');
    footer.style.marginTop = 'auto';
    footer.style.paddingTop = '8px';
    footer.append(button('新建知识分类', () => openCategoryModal(), 'kb-primary-btn'));
    container.append(footer);
  }

  function openCategoryModal({ existing = null, returnToCapture = false, onCreated = null } = {}) {
    const titleEl = byId('kb-cat-modal-title');
    const nameInput = byId('kb-cat-name');
    const descInput = byId('kb-cat-desc');
    const rulesInput = byId('kb-cat-rules');
    const colorsEl = byId('kb-cat-colors');
    const cancelBtn = byId('kb-cat-cancel');
    const saveBtn = byId('kb-cat-save');

    let selectedColor = existing?.color || categoryColorPalette[0];
    titleEl.textContent = existing ? `编辑分类 · ${existing.name}` : '新建知识分类';
    nameInput.value = existing?.name || '';
    descInput.value = existing?.description || '';
    rulesInput.value = existing?.rules || '';

    colorsEl.replaceChildren();
    categoryColorPalette.forEach(hex => {
      const swatch = document.createElement('button');
      swatch.type = 'button';
      swatch.className = 'kb-color-swatch';
      swatch.style.background = hex;
      swatch.setAttribute('role', 'radio');
      swatch.setAttribute('aria-label', hex);
      swatch.setAttribute('aria-checked', String(selectedColor === hex));
      swatch.onclick = () => {
        selectedColor = hex;
        colorsEl.querySelectorAll('.kb-color-swatch').forEach((el, idx) => {
          el.setAttribute('aria-checked', String(categoryColorPalette[idx] === selectedColor));
        });
      };
      colorsEl.append(swatch);
    });

    cancelBtn.onclick = () => {
      hideOverlay('modal-kb-category');
      if (returnToCapture) showOverlay('modal-kb-capture');
    };

    saveBtn.onclick = () => {
      const name = nameInput.value.trim();
      if (!name || name === '全部分类' || name === '未分类') {
        showToast('请输入有效的分类名称（不能为系统保留名）');
        return;
      }
      if (categories.some(c => c !== existing && c.name === name)) {
        showToast('分类名称已存在');
        return;
      }
      let targetCat = existing;
      if (existing) {
        existing.name = name;
        existing.color = selectedColor;
        existing.description = descInput.value.trim();
        existing.rules = rulesInput.value.trim();
        existing.revision += 1;
        showToast(`已更新分类「${name}」`);
      } else {
        targetCat = {
          id: 'cat-' + Date.now(),
          name,
          color: selectedColor,
          description: descInput.value.trim(),
          rules: rulesInput.value.trim(),
          sources: 0,
          wiki: 0,
          revision: 1,
          enabled: true,
          open: true,
        };
        categories.push(targetCat);
        showToast(`已创建分类「${name}」`);
        logAction(`知序新建分类：${name}`);
      }
      hideOverlay('modal-kb-category');
      if (onCreated) onCreated(targetCat);
      if (returnToCapture) showOverlay('modal-kb-capture');
      render();
    };

    if (returnToCapture) hideOverlay('modal-kb-capture');
    showOverlay('modal-kb-category');
  }

  function renderJobsView(container) {
    const hint = node('div', '手机提交的原件会先存入你的 NAS（/Volumes/wangjun_dataHouse/knowledgeBase），再由 Mac 后端写入本地 PG 与 Qdrant 并触发 AI 归档。', 'muted');
    hint.style.fontSize = '12px';
    hint.style.lineHeight = '1.5';
    container.append(hint);

    jobs.forEach(job => {
      const row = node('div', '', 'kb-list-item');
      const pillClass = job.status === 'done' ? 'ready' : job.status === 'running' ? 'warn' : 'danger';
      const statusText = job.status === 'done' ? '已完成归档' : job.status === 'running' ? 'AI 归档中' : '处理失败';
      row.innerHTML = `
        <div class="kb-row-between">
          <strong style="font-size:13px;">${job.title}</strong>
          <span class="kb-pill ${pillClass}">${statusText}</span>
        </div>
        <div class="muted" style="font-size:11px;">${job.kind} · 分类：${job.categoryName} · ${job.time}</div>
        <div style="font-size:12px;">${job.detail}</div>
      `;
      container.append(row);
    });
  }

  function renderBottomNav(container) {
    const bar = node('nav', '', 'kb-bottom-nav fixed-bottom');
    bar.setAttribute('aria-label', '知序底部导航');

    const tabs = [
      { id: 'qa', icon: 'search', label: '问答快搜' },
      { id: 'vault', icon: 'folder', label: '库目录' },
      { id: 'reviews', icon: 'inbox', label: '待核查', badge: pendingReviewCount() },
    ];

    tabs.forEach(item => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'kb-nav-tab' + (activeTab === item.id ? ' active' : '');
      btn.innerHTML = iconSvg(item.icon) + `<span>${item.label}</span>` + (item.badge ? `<span class="kb-nav-badge">${item.badge}</span>` : '');
      btn.onclick = () => {
        if (activeTab === 'qa') syncActiveDraftFromInput();
        activeTab = item.id;
        render();
      };
      bar.append(btn);
    });
    container.append(bar);
  }

  function render() {
    renderHomeCard();
    syncTopbar();
    const page = byId(pageId);
    const body = byId('kb-content');
    if (!body || !page) return;
    body.replaceChildren();
    page.querySelector('.kb-bottom-nav')?.remove();

    if (!serviceOnline) { renderOfflineView(body); return; }
    if (subView === 'wiki-detail') { renderWikiDetail(body); return; }
    if (subView === 'wiki-edit') { renderWikiEdit(body); return; }
    if (subView === 'review-detail') { renderReviewDetail(body); return; }
    if (subView === 'categories') { renderCategoriesView(body); return; }
    if (subView === 'jobs') { renderJobsView(body); return; }

    if (activeTab === 'qa') renderQaTab(body);
    else if (activeTab === 'vault') renderVaultTab(body);
    else renderReviewsTab(body);

    renderBottomNav(page);
  }

  function openEvidenceModal(ev) {
    byId('kb-evidence-title').textContent = `[${ev.number}] ${ev.sourceTitle}`;
    byId('kb-evidence-location').textContent = ev.location;
    byId('kb-evidence-snippet').textContent = ev.snippet;
    showOverlay('modal-kb-evidence');
  }

  function openCaptureModal({ source = 'manual', url = '', title = '', defaultCategoryId = null } = {}) {
    const heading = byId('kb-capture-heading');
    const desc = byId('kb-capture-desc');
    const modeTabs = byId('kb-capture-modes');
    const urlWrap = byId('kb-capture-url-wrap');
    const noteWrap = byId('kb-capture-note-wrap');
    const fileWrap = byId('kb-capture-file-wrap');
    const urlInput = byId('kb-capture-url');
    const noteTitle = byId('kb-capture-note-title');
    const noteBody = byId('kb-capture-note-body');
    const catGrid = byId('kb-capture-categories');
    const submitBtn = byId('kb-capture-submit');

    let captureKind = source === 'file' ? 'file' : source === 'manual' ? 'note' : 'url';
    let chosenCategory = defaultCategoryId || categories[0].id;

    if (source === 'clipboard') {
      heading.textContent = '检测到剪贴板链接';
      desc.textContent = '发现复制的网页链接，是否存入「知序」并由 Mac 后端写入 NAS 及 AI 归档？';
    } else if (source === 'share') {
      heading.textContent = '存入知序';
      desc.textContent = '系统分享内容将把原件保存至 NAS，并交由 Mac 后端自动切分与整理主题 Wiki。';
    } else {
      heading.textContent = '速记与收藏入库';
      desc.textContent = '随手记 Markdown 笔记、粘贴链接或选手机文件，提交后自动同步至 NAS 并由 AI 归档。';
    }

    urlInput.value = url || (source === 'manual' ? 'https://' : '');
    noteTitle.value = title || '';
    noteBody.value = '';

    function syncCaptureMode() {
      modeTabs.querySelectorAll('button').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.mode === captureKind);
      });
      urlWrap.hidden = captureKind !== 'url';
      noteWrap.hidden = captureKind !== 'note';
      fileWrap.hidden = captureKind !== 'file';
    }

    modeTabs.hidden = source === 'clipboard' || source === 'share';
    modeTabs.querySelectorAll('button').forEach(btn => {
      btn.onclick = () => {
        captureKind = btn.dataset.mode;
        syncCaptureMode();
      };
    });
    syncCaptureMode();

    function renderCategoryChoices() {
      const enabledCats = categories.filter(c => c.enabled);
      if (!enabledCats.some(c => c.id === chosenCategory)) {
        chosenCategory = enabledCats[0]?.id || '';
      }
      catGrid.replaceChildren();
      enabledCats.forEach(cat => {
        const opt = document.createElement('button');
        opt.type = 'button';
        opt.className = 'kb-category-option';
        opt.setAttribute('role', 'radio');
        opt.setAttribute('aria-checked', String(chosenCategory === cat.id));
        opt.innerHTML = `<span class="kb-cat-dot" style="background:${cat.color}"></span><span>${cat.name}</span>`;
        opt.onclick = () => {
          chosenCategory = cat.id;
          catGrid.querySelectorAll('.kb-category-option').forEach((el, idx) => {
            el.setAttribute('aria-checked', String(enabledCats[idx].id === chosenCategory));
          });
        };
        catGrid.append(opt);
      });
      const addCatBtn = document.createElement('button');
      addCatBtn.type = 'button';
      addCatBtn.className = 'kb-category-add';
      addCatBtn.textContent = '＋ 新建分类';
      addCatBtn.onclick = () => {
        openCategoryModal({
          returnToCapture: true,
          onCreated: created => {
            chosenCategory = created.id;
            renderCategoryChoices();
          },
        });
      };
      catGrid.append(addCatBtn);
    }
    renderCategoryChoices();

    submitBtn.onclick = () => {
      const cat = categories.find(c => c.id === chosenCategory) || categories[0];
      let jobTitle = '';
      let kindLabel = '';
      if (captureKind === 'url') {
        const val = urlInput.value.trim();
        if (!val || val === 'https://') { showToast('请输入有效的网页链接'); return; }
        jobTitle = title || val.replace(/^https?:\/\//, '').slice(0, 38);
        kindLabel = '网页抓取 + AI 归档';
      } else if (captureKind === 'note') {
        const t = noteTitle.value.trim() || '手机随手笔记';
        if (!noteBody.value.trim()) { showToast('请输入笔记内容'); return; }
        jobTitle = t + '.md';
        kindLabel = '笔记入库 + AI 归档';
      } else {
        jobTitle = '手机相册扫描件_20261217.pdf';
        kindLabel = '文件上传 + OCR + AI 归档';
      }

      jobs.unshift({
        id: 'job-' + Date.now(),
        title: jobTitle,
        kind: kindLabel,
        categoryName: cat.name,
        status: 'running',
        detail: '已写入 NAS 原件，Mac 后端正在解析并触发 AI 归档…',
        time: '刚刚',
      });
      if (source === 'clipboard' && url) clipboardPromptedUrls.add(url);
      hideOverlay('modal-kb-capture');
      render();
      showToast(`已提交至「${cat.name}」，后端 AI 归档中`);
      logAction(`知序入库提交：${jobTitle} → ${cat.name}`);
    };

    byId('kb-capture-cancel').onclick = () => {
      if (source === 'clipboard' && url) clipboardPromptedUrls.add(url);
      hideOverlay('modal-kb-capture');
    };

    showOverlay('modal-kb-capture');
  }

  function enter({ skipClipboard = false, preserveSubView = false } = {}) {
    if (!preserveSubView) subView = null;
    render();
    if (!skipClipboard && serviceOnline && clipboardPendingUrl && !clipboardPromptedUrls.has(clipboardPendingUrl)) {
      openCaptureModal({ source: 'clipboard', url: clipboardPendingUrl });
    }
  }

  function back() {
    if (modeMenuOpen) {
      modeMenuOpen = false;
      render();
      return true;
    }
    if (byId('modal-kb-picker')?.classList.contains('show')) {
      hideOverlay('modal-kb-picker');
      return true;
    }
    if (byId('drawer-kb-history')?.classList.contains('show')) {
      hideOverlay('drawer-kb-history');
      return true;
    }
    if (byId('modal-kb-category')?.classList.contains('show')) {
      byId('kb-cat-cancel')?.click();
      return true;
    }
    if (byId('modal-kb-capture')?.classList.contains('show')) {
      hideOverlay('modal-kb-capture');
      return true;
    }
    if (byId('modal-kb-evidence')?.classList.contains('show')) {
      hideOverlay('modal-kb-evidence');
      return true;
    }
    if (subView === 'wiki-edit') {
      subView = 'wiki-detail';
      render();
      return true;
    }
    if (subView) {
      subView = null;
      render();
      return true;
    }
    if (activeTab === 'vault' && vaultFolderId) {
      vaultFolderId = null;
      render();
      return true;
    }
    goTo('page-home', '返回「生活助手」首页');
    return true;
  }

  function simulateClipboardLink() {
    const sample = 'https://www.anthropic.com/engineering/building-effective-agents';
    clipboardPendingUrl = sample;
    clipboardPromptedUrls.delete(sample);
    if (currentPageId !== pageId) goTo(pageId, '模拟复制链接后进入「知序」');
    else openCaptureModal({ source: 'clipboard', url: sample });
  }

  function simulateSystemShare() {
    if (currentPageId !== pageId) goTo(pageId, '模拟系统分享「存入知序」');
    openCaptureModal({
      source: 'share',
      url: 'https://mp.weixin.qq.com/s/example-knowledge-article',
      title: '微信文章：个人知识库的自动化归档实践',
    });
  }

  function toggleOnlineSim(buttonEl) {
    serviceOnline = !serviceOnline;
    if (buttonEl) buttonEl.textContent = serviceOnline ? '🌐 知序服务：在线' : '🌐 知序服务：离线（Mac关机）';
    render();
    logAction(serviceOnline ? '知序 Mac 服务恢复在线' : '模拟 Mac 关机 · 知序服务不可达');
  }

  function toggleNetworkSim(buttonEl) {
    routeMode = routeMode === 'lan' ? 'public' : 'lan';
    if (buttonEl) buttonEl.textContent = routeMode === 'lan' ? '📶 链路：内网直连' : '☁️ 链路：公网 kb.wjlhm.top';
    render();
    logAction(routeMode === 'lan' ? '切换至局域网直连' : '离开内网 · 自动切换公网隧道 kb.wjlhm.top');
  }

  function simulateAiArchiveDone() {
    const running = jobs.find(j => j.status === 'running');
    if (running) {
      running.status = 'done';
      running.detail = '已完成向量索引，并生成新主题 Wiki 与 1 条待核查建议';
    }
    wikis.unshift({
      id: 'wiki-' + Date.now(),
      title: running ? running.title.replace(/\.[^.]+$/, '') : 'AI 新归档主题',
      categoryId: 'cat-inbox',
      status: 'compiled',
      revision: 1,
      updatedAt: '刚刚',
      tags: ['AI归档', '待审核'],
      summary: '由 Mac 后端自动提取要点、关联来源快照并生成主题 Wiki 草稿。',
      content: '## 自动归档摘要\n\n该笔记由后台任务自动编译生成，可直接在手机端审阅或编辑修订。',
      suggestions: [],
    });
    render();
    showToast('后端 AI 归档完成，已新增主题笔记');
    logAction('模拟后端 AI 归档完成');
  }

  function setupShot(shot) {
    clipboardPromptedUrls.add(clipboardPendingUrl);
    serviceOnline = true;
    modeMenuOpen = false;
    if (shot === 'kb-home') {
      activeTab = 'qa';
      qaSubMode = 'ask';
      currentConversationId = 'conv-1';
      subView = null;
      goTo(pageId);
    } else if (shot === 'kb-clipboard') {
      activeTab = 'qa';
      subView = null;
      clipboardPromptedUrls.delete(clipboardPendingUrl);
      goTo(pageId);
      openCaptureModal({ source: 'clipboard', url: clipboardPendingUrl });
    } else if (shot === 'kb-wiki') {
      activeTab = 'vault';
      vaultFolderId = null;
      subView = null;
      goTo(pageId);
    } else if (shot === 'kb-wiki-detail') {
      currentWikiId = 'wiki-1';
      subView = 'wiki-detail';
      goTo(pageId, undefined, { preserveSubView: true });
    } else if (shot === 'kb-wiki-edit') {
      currentWikiId = 'wiki-1';
      subView = 'wiki-edit';
      goTo(pageId, undefined, { preserveSubView: true });
    } else if (shot === 'kb-reviews') {
      activeTab = 'reviews';
      subView = null;
      goTo(pageId);
    } else if (shot === 'kb-categories') {
      subView = 'categories';
      goTo(pageId, undefined, { preserveSubView: true });
    } else if (shot === 'kb-offline') {
      serviceOnline = false;
      subView = null;
      goTo(pageId);
    }
    render();
  }

  return {
    pageId,
    renderHomeCard,
    enter,
    back,
    simulateClipboardLink,
    simulateSystemShare,
    toggleOnlineSim,
    toggleNetworkSim,
    simulateAiArchiveDone,
    setupShot,
  };
})();
