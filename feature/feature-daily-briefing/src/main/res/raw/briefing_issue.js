// 只读已加载的正文标识。归档列表、外链及隔离测试页均不改变首页角标。
(function () {
  if (window !== window.top || location.origin !== 'https://briefing.wjlhm.top') return null;
  if (!/^\/(?:index\.html|web\.html|morning\.html|evening\.html|archive\/\d{4}-\d\d-\d\d_\d{4}\.html)?$/.test(location.pathname)) return null;
  const tag = document.querySelector('.masthead .ed-tag');
  if (!tag || !document.querySelector('main .dash-card')) return null;
  const edition = tag.classList.contains('evening') ? 'evening' : tag.classList.contains('morning') ? 'morning' : null;
  if (!edition) return null;
  const key = document.querySelector('meta[name="briefing-issue"]')?.content;
  if (key) return key.endsWith('#' + edition) ? key : null;
  // 兼容更新前已发布的快照和轻量首页。旧快照的年份以文件名为准。
  const meta = document.querySelector('.masthead-meta');
  const number = meta?.querySelector('strong')?.textContent.match(/第\s*(\d+)\s*期/);
  const date = meta?.querySelector('span')?.textContent.match(/(\d+)月(\d+)日/);
  if (!number || !date) return null;
  const day = location.pathname.match(/^\/archive\/(\d{4}-\d\d-\d\d)_/)?.[1] ||
    [new Date(Date.now() + 8 * 3600000).getUTCFullYear(), date[1].padStart(2, '0'), date[2].padStart(2, '0')].join('-');
  return [day, number[1], edition].join('#');
})();
