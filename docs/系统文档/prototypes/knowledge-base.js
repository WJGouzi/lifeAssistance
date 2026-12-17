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
  const serviceUrl = 'https://kb.wjlhm.top';
  let activeTab = 'vault'; // 'qa' | 'vault' | 'reviews'
  let subView = null; // null | 'wiki-detail' | 'wiki-edit' | 'review-detail' | 'categories' | 'jobs'
  let qaScopeCategoryId = 'all';
  let searchQuery = '';
  let askInput = 'NAS WebDAV 备份写入失败时如何回滚？';
  let currentWikiId = null;
  let currentReviewId = null;
  let clipboardPendingUrl = 'https://developer.android.com/guide/components/intents-filters';
  let clipboardPromptedUrls = new Set();
  let toastTimer = null;

  let qaHistory = [
    {
      id: 'ans-1',
      question: 'NAS WebDAV 备份写入失败时如何回滚？',
      content: '备份流程采用目录锁与双文件原子切换：先上传临时文件并保存旧版副本，再发布 `backup.json` 与 `backup.md`[1]。若写入或发布中途失败，系统会尝试恢复上一组可用备份并保留原成功时间戳[1][2]。',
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
  ];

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
    footer.textContent = 'kb.wjlhm.top';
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
    titleEl.textContent = subView ? titles[subView] : '知序 Vault';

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
        当前无法连接 ${serviceUrl}。如果 Mac 已关机或休眠，请开机唤醒后重试（launchd 看门狗会自动拉起服务）。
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

  /* 1. 问答与全局快搜（Obsidian Quick Switcher + Copilot） */
  function renderQaTab(container) {
    const searchWrap = node('div', '', 'kb-search-bar');
    searchWrap.innerHTML = iconSvg('search');
    const searchEl = document.createElement('input');
    searchEl.type = 'search';
    searchEl.placeholder = '快速跳转笔记 / 搜索原文片段…';
    searchEl.value = searchQuery;
    searchEl.oninput = event => {
      searchQuery = event.target.value;
      renderQaBody();
    };
    searchWrap.append(searchEl);
    if (searchQuery) {
      const clearBtn = button('✕', () => { searchQuery = ''; render(); }, 'kb-search-clear');
      clearBtn.setAttribute('aria-label', '清空搜索');
      searchWrap.append(clearBtn);
    }
    container.append(searchWrap);

    const scopeRow = node('div', '', 'kb-scope-row');
    scopeRow.append(button('范围：全库', () => { qaScopeCategoryId = 'all'; render(); }, 'kb-chip' + (qaScopeCategoryId === 'all' ? ' active' : '')));
    categories.filter(c => c.enabled).forEach(cat => {
      scopeRow.append(button(cat.name, () => { qaScopeCategoryId = cat.id; render(); }, 'kb-chip' + (qaScopeCategoryId === cat.id ? ' active' : '')));
    });
    container.append(scopeRow);

    const bodyArea = node('div', '', '');
    bodyArea.style.display = 'flex';
    bodyArea.style.flexDirection = 'column';
    bodyArea.style.gap = '8px';
    container.append(bodyArea);

    function renderQaBody() {
      bodyArea.replaceChildren();
      const term = searchQuery.trim().toLowerCase();
      if (term) {
        const matched = wikis.filter(w =>
          (qaScopeCategoryId === 'all' || w.categoryId === qaScopeCategoryId) &&
          (w.title.toLowerCase().includes(term) || w.content.toLowerCase().includes(term) || w.tags.some(t => t.toLowerCase().includes(term)))
        );
        const hint = node('div', `Quick Switcher · 匹配 ${matched.length} 篇笔记`, 'muted');
        hint.style.fontSize = '11px';
        bodyArea.append(hint);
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
          bodyArea.append(row);
        });
        if (!matched.length) {
          bodyArea.append(node('div', '没有匹配笔记，可在下方直接发起 AI 证据问答。', 'muted'));
        }
        return;
      }

      const askBar = node('div', '', 'kb-ask-bar');
      const textarea = document.createElement('textarea');
      textarea.className = 'kb-ask-input';
      textarea.placeholder = '向知序提问（仅基于真实原文切片作答）…';
      textarea.value = askInput;
      textarea.oninput = e => { askInput = e.target.value; };
      const sendBtn = button('提问', () => {
        const q = askInput.trim();
        if (!q) { showToast('请先输入问题'); return; }
        qaHistory.unshift({
          id: 'ans-' + Date.now(),
          question: q,
          content: `已检索「${qaScopeCategoryId === 'all' ? '全部库' : categoryName(qaScopeCategoryId)}」有效原文与已审核 Wiki：关于「${q}」，核心结论均附原文位置引用[1]。`,
          evidence: [
            {
              number: 1,
              sourceTitle: '知序检索与证据核验说明.md',
              location: '证据核验流水线 · 第 2 节',
              snippet: '每次问答都重新检索当前有效原文，已审核且来源有效的 Wiki 辅助定位和归纳，不复用旧答案缓存。',
            },
          ],
        });
        askInput = '';
        render();
        logAction('知序问答已完成 · ' + q);
      }, 'kb-ask-send');
      askBar.append(textarea, sendBtn);
      bodyArea.append(askBar);

      qaHistory.forEach(answer => {
        const turn = node('div', '', 'kb-qa-turn');
        turn.innerHTML = `
          <div class="kb-row-between">
            <span class="kb-qa-question">${answer.question}</span>
            <span class="kb-pill ready">已核验</span>
          </div>
          <div class="kb-prose">${renderMarkdownHtml(answer.content, { isAnswer: true })}</div>
          <div class="muted" style="font-size:11px;">点击 [编号] 查看原文证据切片（${answer.evidence.length} 条）</div>
        `;
        turn.querySelectorAll('.kb-cite-btn').forEach(btn => {
          btn.onclick = () => {
            const num = Number(btn.dataset.cite);
            const ev = answer.evidence.find(item => item.number === num) || answer.evidence[0];
            openEvidenceModal(ev);
          };
        });
        bodyArea.append(turn);
      });
    }

    renderQaBody();
  }

  /* 2. Vault 目录树（Obsidian File Explorer 风格：文件夹即分类，一目了然） */
  function renderVaultTab(container) {
    const headerRow = node('div', '', 'kb-row-between');
    headerRow.innerHTML = `<span class="muted" style="font-size:11px;">分类文件夹 · ${categories.length} 个（共 ${wikis.length} 篇笔记）</span>`;
    const newFolderBtn = button('＋ 新建分类', () => openCategoryModal(), 'kb-text-btn confirm');
    newFolderBtn.style.minHeight = '28px';
    newFolderBtn.style.padding = '0 4px';
    newFolderBtn.style.fontSize = '12px';
    headerRow.append(newFolderBtn);
    container.append(headerRow);

    const tree = node('div', '', 'kb-vault-tree');
    categories.forEach(cat => {
      const folderNotes = wikis.filter(w => w.categoryId === cat.id);
      const block = node('div', '', 'kb-folder-block' + (cat.open ? ' open' : ''));

      const row = node('div', '', 'kb-folder-row');
      const toggle = document.createElement('button');
      toggle.type = 'button';
      toggle.className = 'kb-folder-toggle';
      toggle.innerHTML = `
        <span class="kb-folder-chevron">▶</span>
        <span class="kb-cat-dot" style="background:${cat.color}"></span>
        <span style="flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${cat.name}</span>
        <span class="muted" style="font-size:11px;font-weight:500;">${folderNotes.length}</span>
      `;
      toggle.onclick = () => {
        cat.open = !cat.open;
        render();
      };

      row.append(toggle);
      block.append(row);

      const filesBox = node('div', '', 'kb-folder-files');
      filesBox.hidden = !cat.open;
      if (!folderNotes.length) {
        const emptyRow = node('div', '暂无笔记，点右侧 ＋ 导入资料或记笔记', 'muted');
        emptyRow.style.fontSize = '11px';
        emptyRow.style.padding = '6px 12px';
        filesBox.append(emptyRow);
      } else {
        folderNotes.forEach(wiki => {
          const pendingSugg = wiki.suggestions.some(s => s.status === 'pending');
          const fileBtn = document.createElement('button');
          fileBtn.type = 'button';
          fileBtn.className = 'kb-file-row';
          fileBtn.innerHTML = `
            <div class="kb-row-between">
              <div class="kb-file-title">
                <span>${wiki.title}.md</span>
              </div>
              <span class="kb-pill ${pendingSugg ? 'warn' : wiki.status === 'published' ? 'ready' : ''}">
                ${pendingSugg ? 'AI 建议' : statusLabels[wiki.status]}
              </span>
            </div>
            <div class="muted" style="font-size:11px;line-height:1.45;">${wiki.summary}</div>
          `;
          fileBtn.onclick = () => {
            currentWikiId = wiki.id;
            subView = 'wiki-detail';
            render();
          };
          filesBox.append(fileBtn);
        });
      }
      block.append(filesBox);
      tree.append(block);
    });

    container.append(tree);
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
    const statusCard = node('div', '', 'kb-card');
    statusCard.innerHTML = `
      <div class="kb-row-between">
        <strong style="font-size:13px;">服务状态（内置零配置）</strong>
        <span class="kb-pill ${serviceOnline ? 'ready' : 'danger'}">${serviceOnline ? 'kb.wjlhm.top 在线' : '未连接'}</span>
      </div>
      <div class="muted" style="font-size:11px;line-height:1.5;">
        原件与 Wiki 存放在 NAS，PG 17 与向量库位于 Mac 本机并定时冷备至 NAS；访问令牌打包时已自动注入。
      </div>
    `;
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
      { id: 'vault', icon: 'folder', label: '库目录' },
      { id: 'qa', icon: 'search', label: '问答快搜' },
      { id: 'reviews', icon: 'inbox', label: '待核查', badge: pendingReviewCount() },
    ];

    tabs.forEach(item => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'kb-nav-tab' + (activeTab === item.id ? ' active' : '');
      btn.innerHTML = iconSvg(item.icon) + `<span>${item.label}</span>` + (item.badge ? `<span class="kb-nav-badge">${item.badge}</span>` : '');
      btn.onclick = () => {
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
      desc.textContent = '发现复制的网页链接，是否存入「知序 Vault」并由 Mac 后端写入 NAS 及 AI 归档？';
    } else if (source === 'share') {
      heading.textContent = '存入知序 Vault';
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
    goTo('page-home', '返回「生活助手」首页');
    return true;
  }

  function simulateClipboardLink() {
    const sample = 'https://www.anthropic.com/engineering/building-effective-agents';
    clipboardPendingUrl = sample;
    clipboardPromptedUrls.delete(sample);
    if (currentPageId !== pageId) goTo(pageId, '模拟复制链接后进入「知序知识库」');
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
    if (shot === 'kb-home') {
      activeTab = 'qa';
      subView = null;
      goTo(pageId);
    } else if (shot === 'kb-clipboard') {
      activeTab = 'vault';
      subView = null;
      clipboardPromptedUrls.delete(clipboardPendingUrl);
      goTo(pageId);
    } else if (shot === 'kb-wiki') {
      activeTab = 'vault';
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
  }

  return {
    pageId,
    renderHomeCard,
    enter,
    back,
    simulateClipboardLink,
    simulateSystemShare,
    toggleOnlineSim,
    simulateAiArchiveDone,
    setupShot,
  };
})();
