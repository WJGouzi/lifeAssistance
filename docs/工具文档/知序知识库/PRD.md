# 知序知识库产品需求文档

2026-12-16 · 交互评审稿。本工具将个人本地知识库「知序」（`knowledgeBase`）以**原生 Compose 界面 + 远程 API（方案 B）**融入生活助手，提供证据问答、全局检索、剪贴板链接自动识别导入、系统分享选分类入库、主题 Wiki 浏览与编辑、待核查事项处理以及后台 AI 归档队列追踪。 [交互原型](../../系统文档/prototypes/index.html#page-knowledge-base)

---

## 产品定位与底座集成清单

「知序知识库」作为生活助手的独立工具模块接入，后端继续运行于用户个人 Mac 主机（Python FastAPI + PostgreSQL 17 + 本地 Qdrant + Swift OCR + NAS SMB），通过 Cloudflare Tunnel 域名 `https://kb.wjlhm.top` 对手机端提供服务。Mac 关机或深度休眠时，手机端明确呈现离线占位提示，确保不卡死、不丢本地状态。

| 项目 | 规格 |
| --- | --- |
| 工具模块名 | `feature/feature-knowledge-base` |
| 工具 ID | `knowledge_base` |
| 中文名称 | `知序知识库` |
| 卡片副标题 | `问答 · 检索 · 收藏归档` |
| 卡片图标 | `ToolIconType.KNOWLEDGE`（默认书库图标，支持在「工具管理」自由替换） |
| 首页卡片样式 | 遵循系统差异化规范（`ToolHomeCardStyle.Status`）：不展示进度条；右上角状态角标显示 `待核查 N` / `归档中 N` / `在线` / `离线`；底部显示服务标识 `kb.wjlhm.top` |
| 工具隐私锁 | **默认关闭**（`defaultLocked = false`），无需生物识别即可直接进入 |
| 隐私模式遮罩 | 开启首页隐私遮罩时，角标显示中性文案 `已配置` / `就绪`，隐藏待核查数量与具体链接 |
| 共享底座接入 | 不接入 `core-notify` 定时提醒与 `core-audio`；不通过 `core-backup` 导出配置。服务地址写死 `https://kb.wjlhm.top`，设备 Bearer Token 通过本地 `.gitignore` 忽略的 `secrets.properties` 在编译打包时注入 `BuildConfig`，手机端零配置开箱即用 |
| 浮窗共存 | PC 肌训练收起后，知序主页面、二级页（Wiki 详情/编辑、核查详情、分类目录、归档队列）右下角均正常保留跨页面训练浮窗，底部操作区自动预留避让边距 |

---

## Mac 常驻运行与跨项目配套改造

由于知识库全量检索引擎与 AI 归档均在 Mac 本地运行，上线本工具前需同步完成以下 Mac 运维保障与 `knowledgeBase` 后端最小改造：

### 1. Mac 插电长开与开机自启保障

| 组件 | 当前状态 | 目标配置与自愈策略 |
| --- | --- | --- |
| PostgreSQL 17 | 已由 `sh.brew.postgresql@17.plist` 托管 | 保持 `RunAtLoad` 自启 |
| 知序前端网关（`5174`） | 已由 `com.wangjun.knowledgebase-web.plist` 托管 | 保持 `KeepAlive=true` 与 `KB_PUBLIC_ORIGIN=https://kb.wjlhm.top` |
| Cloudflare Tunnel | 已由 `com.wangjun.cloudflared-briefing.plist` 托管 | 确保隧道路由包含 `kb.wjlhm.top -> http://127.0.0.1:5174`，并用 `configure_remote_auth.py` 补全网页远程登录配置 |
| **知序后端（`8766`）** | **缺失 LaunchAgent** | 新增 `com.wangjun.knowledgebase-backend.plist`，使用虚拟环境 `uvicorn kb.app:create_app --factory --host 127.0.0.1 --port 8766`，配置 `RunAtLoad=true` 与 `KeepAlive=true`（禁止重复运行 `scripts/run.py` 触发 Qdrant 锁冲突） |
| **健康看门狗** | 仅巡检简报 `9201` 与隧道 | 在看门狗脚本中增加对 `http://127.0.0.1:8766/health` 与 `http://127.0.0.1:5174` 的 60 秒巡检，无响应时自动 `launchctl kickstart -k` 拉起 |
| **NAS SMB 挂载** | 依赖 `/Volumes/wangjun_dataHouse` | 唤醒或启动检测 SMB 断线时自动触发重连，保证原件与 Wiki 写入不因挂载丢失中断 |
| **PG 与向量定时备份** | 仅提供手动脚本 `scripts/backup.py` | 新增每日定时备份 LaunchAgent（凌晨 04:00 执行）：日常执行 `pg_dump` 热备到 NAS 专用备份目录，并可按周执行短时停机冷备（通过 `scripts/backup.py` 校验 `pg_dump`、`vectors/`、`master.key` 与 `.env` 的 SHA-256 完整性后写入 NAS） |

### 2. `knowledgeBase` 网关与接口改造

1. **公网网关移动端认证通道（`scripts/serve.mjs`）**：
   - 保留网页端 8 位邮箱验证码与 `__Host-kb_session` Cookie 流程不变；
   - 新增设备级 `Authorization: Bearer <mobile-token>` 校验分支：在确认令牌 SHA-256 摘要匹配后，允许 Android 原生 `OkHttp` 访问 `/api/*`（无需浏览器 `Origin` 与同源 Cookie），并由 `serve.mjs` 内部注入 `x-kb-token` 转发至 `127.0.0.1:8766`。
2. **收藏入库与 AI 归档复用**：
   - 网页链接直接调用 `POST /api/sources/url`；
   - 手机文件与照片 OCR 调用 `POST /api/sources/upload`；
   - 随手短笔记在手机端打包为 `.md` 文件调用 `POST /api/sources/upload`（或提供轻量文本入库接口），统一入库并触发 `Workflow` 切片、向量化与 AI 主题 Wiki 归档；
   - 任务状态通过 `GET /api/jobs` 查询，支持失败重试（`POST /api/jobs/{job_id}/retry`）。

---

## 主页面与 Obsidian 风格移动交互

严格遵循 [UI与交互规范](../../系统文档/UI与交互规范.md) 的同时，吸纳 **Obsidian 移动端** 的沉静阅读排版与单手高频操控习惯：

- **顶栏规范**：固定 `BackNavigationHeader`（左侧透明无边框返回箭头 + `知序 Vault` 标题，右侧纯图标透明操作按钮：`＋` 新增笔记/收藏、`⏳` AI 归档队列、`⚙️` 知序设置与分类管理，触控区 ≥ 44dp）；进入笔记详情页时顶栏右侧切换为 **「✏️ 编辑 / 📖 阅读」** 视图切换图标。服务地址与设备令牌编译期内置固化，不在手机上手动配置。
- **底部单手操作栏（Obsidian Mobile Bottom Bar）**：固定底栏 3 入口——**「库目录」**、**「问答快搜」**、**「待核查 (N)」**。当 PC 肌训练处于收起浮窗状态时，浮窗自动抬升至底栏上方，互不遮挡。
- **视觉克制原则**：目录与列表优先采用细线分隔与轻量层级留白，减少嵌套厚重边框；`[[双链]]`、标签胶囊与引用标号采用柔和紫罗兰高亮，主确认按钮统一复用系统强调色（全宽 48dp、圆角 14dp）。

### 1. 库目录（Obsidian Vault Explorer 风格，默认 Tab）

- **可折叠分类文件夹树**：每个启用分类即为一个可展开/折叠的文件夹节点（仅保留折叠箭头、颜色圆点、分类名与笔记计数，行尾不放置多余操作按钮）。
- **分类管理入口**：分类的编辑、停用与删除统一收归至顶栏右上角 **`⚙️` 知序设置与分类管理**（内附只读的内置服务与备份状态摘要），目录顶部同时保留 **`＋ 新建分类`** 快捷创建入口（严格校验 `未分类` 不可用于上传与删除）。
- **Markdown 文件行**：展开文件夹后列出对应 `.md` 主题笔记与状态标签（`已审核`、`AI 归档`、`草稿`、`AI 建议`），点击整行直达阅读视图。

### 2. 问答快搜（Quick Switcher + 限定范围 AI Copilot）

- **Quick Switcher 即时跳转**：输入关键词调用 `GET /api/global-search`，秒级列出匹配的笔记与原文片段，点击直达阅读视图。
- **范围限定胶囊**：支持选择「全库」或指定分类文件夹，作为检索与提问边界。
- **证据流式问答**：提问调用 `POST /api/ask/stream`，回答中的 `[1]` `[2]` 引用标号可点击弹出原文证据切片卡片，不复用旧缓存、不伪造无依据结论。

### 3. 收藏入库：速记 + 剪贴板自动识别 + 系统分享选分类

满足手机端三大高频收藏路径，并确保**每次入库都由用户明确选择保存分类**：

- **路径一：进入工具自动检测剪贴板链接**
  - 每次打开「知序知识库」或从后台切回该页面并获得焦点时，读取系统剪贴板文本；
  - 若识别到合法的 `http://` / `https://` 链接，且该链接不在本地「本次已导入 / 已忽略」去重队列中，自动弹出轻量确认弹窗：
    - 展示识别到的完整 URL（可手动微调）；
    - 提供知识库分类单选网格（默认高亮「手机收集箱」等首个可上传分类，点选切换）；
    - 操作区底部右对齐单行排列透明文字按钮：左「取消（本次不再提示该链接）」、右「确认导入并 AI 归档」。
- **路径二：Android 系统分享面板「存入知序」（`ACTION_SEND`）**
  - 在 `app/src/main/AndroidManifest.xml` 注册接收 `text/plain`（网页链接/摘录文本）与常见文档/图片 MIME 类型（PDF、Word、TXT、Markdown、PNG/JPG）；
  - 用户在微信、公众号或系统浏览器点击「分享 → 存入知序」时，拉起轻量分享接收弹窗（无需进入主页重加载），展示链接或文件名预览，选择分类后提交至 Mac 后端，成功后给出 Snackbar 提示并自动返回原应用。
- **路径三：顶栏右上角 `＋`（新增笔记 / 收藏）**
  - 点击顶栏右上角 `＋` 按钮打开面板，支持切换「随手笔记（Markdown）」「网页链接」「本地文件」，选定分类后提交入库。
- **弹窗内即建分类**：由于后端禁止将新资料直接上传至系统保留的 `未分类`（`categories.py` 强制校验已启用分类），在剪贴板导入、系统分享及手动收藏的分类网格末尾均提供 **`＋ 新建分类`** 入口。用户可在不离开导入流程的情况下快速填写分类名称、标识色与可选 AI 整理重点，调用 `POST /api/categories` 创建后自动选中该分类继续提交。

### 4. 主题笔记阅读与 Markdown 编辑（二级页）

- **Obsidian 阅读模式**：
  - 顶部面包屑路径（`分类 / 笔记名.md`）与大号标题，下方提供可折叠的 **「笔记属性 Properties」**（标签 `#tag`、状态与修订号 `vN`、更新时间、所属分类）；
  - 若存在待处理的 AI 更新建议，以 Obsidian **Callout 提示块**（左竖线提醒块）内联呈现在正文上方，支持一键「应用建议为草稿」或「忽略」；
  - 正文支持 Markdown 排版、`[[双链]]` 点击跳转到对应笔记，文末提供可折叠的 **「反向链接 Backlinks」**。
- **Obsidian 编辑模式（顶栏右上角一键切换）**：
  - 支持编辑标题、标签（逗号分隔）与 Markdown 正文，携带当前 `revision` 并发乐观锁校验（调用 `PATCH /api/wiki/{wiki_id}`）；
  - 编辑器上方内置 **Markdown 快捷工具条**（`H2`、`- [ ]`、`[[]]`、`**B**`、`` `code` ``、`>`），方便手机单手快速排版与插入双链；
  - 底部提供全宽主按钮「保存并发布已审核版本」（`publish = true`）与次按钮「保存为草稿」（`publish = false`）；遇到 `409` 版本冲突明确提示刷新后重试。

### 5. 待核查事项（与后台归档队列）

- **待核查列表**：汇总 `Wiki 更新建议`、`资料比较`、`章节关系`、`NAS Wiki 修改` 与 `问题反馈`，Tab 标题旁实时显示待处理角标数。
- **核查详情二级页**：
  - 展示「当前内容 / 依据 A」与「建议更新 / 依据 B」的对比块及涉及来源依据；
  - 底部提供全宽主按钮「采纳并应用更新 / 确认并记录比对结果」与次按钮「忽略 / 驳回」，分别调用 `POST /api/wiki/{id}/suggestions/{pos}/apply`、`dismiss` 或 `PATCH /api/reviews/{id}`，处理后同步更新 NAS 上的 Wiki 文件。
- **AI 归档队列（顶栏 `⏳` 入口）**：
  - 展示通过手机投喂或后台扫描触发的 `ingest` / `wiki` / `compare` 任务状态（排队中、AI 归档中、已完成、失败），失败任务支持一键重试。

---

## 异常处理与零配置连接

- **零配置内置连接**：服务地址在模块中固化为 `https://kb.wjlhm.top`（与「每日简报」固化 `briefing.wjlhm.top` 一致），移动端设备 Bearer Token 在本地构建时从 `.gitignore` 忽略的 `secrets.properties` 自动注入 `BuildConfig`，手机安装后直接可用，无需人工填写地址或令牌。
- **Mac 关机 / 休眠 / 断网容错**：
  - 当接口返回超时、`502`、`503` 或网络不可达时，展示清晰的原生离线占位卡，说明「知序 Mac 服务当前不可用，请确认 Mac 已开机或唤醒后重试」，提供「重新检测连接」主按钮，并保留本地已填写的连接/草稿状态。
- **令牌失效（`401`）容错**：
  - 提示「移动端设备令牌无效或已轮换，请使用最新本地 Token 重新构建安装包」。

---

## 原型截图

以下预览图基于统一原型容器（`vivo X200 Pro mini` 视口）生成，完整可交互流程见 [交互原型](../../系统文档/prototypes/index.html#page-knowledge-base)：

<img src="./screenshots/01_home_with_kb.png" width="270" alt="生活助手首页知序卡片" /> <img src="./screenshots/04_kb_wiki_list.png" width="270" alt="Obsidian风格Vault分类目录树" /> <img src="./screenshots/02_kb_qa_home.png" width="270" alt="Quick Switcher与证据问答" /> <img src="./screenshots/03_kb_clipboard_import.png" width="270" alt="剪贴板链接自动识别选分类导入" /> <img src="./screenshots/04b_kb_wiki_detail.png" width="270" alt="Obsidian阅读模式含Properties与Callout" /> <img src="./screenshots/05_kb_wiki_edit.png" width="270" alt="Markdown编辑模式含快捷工具条" /> <img src="./screenshots/06_kb_reviews_inbox.png" width="270" alt="待核查事项列表" /> <img src="./screenshots/08_kb_categories.png" width="270" alt="分类目录管理页" /> <img src="./screenshots/07_kb_offline.png" width="270" alt="Mac关机或离线占位状态" />

---

## 边界与非目标（本版本不做）

1. **不做手机端本地 AI 引擎与本地数据库**：所有切片、OCR、向量召回、LLM 问答与 AI Wiki 归纳均由 Mac 后端执行。
2. **不做桌面重管理台功能**：模型供应商/API Key 配置、检索评估题库编辑、知识关系力导向大图编辑与费用账单管理保留在 Mac 网页端。
3. **不做 NAS 离线 Wiki 同步缓存**：Mac 关机即按预期提示服务不可用，离线只读缓存留待后续版本按需扩展。

---

## 验收清单

- [ ] **Mac 常驻、开机自启与数据冷备**：Mac 重启后 `postgresql@17`、`knowledgebase-backend (8766)`、`knowledgebase-web (5174)` 与 `cloudflared` 自动就绪；手动 kill 进程后 60 秒内由 `launchd` / watchdog 自动拉起；`https://kb.wjlhm.top/health` 可访问；定时备份任务能将 PG、向量索引与主密钥完整校验备份至 NAS。
- [ ] **移动端网关鉴权**：未携带有效 Token 请求 `/api/*` 返回 `401`；携带移动端 Bearer Token 的 `GET` / `POST` / `PATCH` 请求正常透传至 `8766`，且网页端邮箱登录不受影响。
- [ ] **首页底座与无锁进入**：生活助手首页正确展示「知序知识库」卡片，支持工具管理隐藏与排序；点击卡片直接进入，不弹出生物识别锁；开启首页隐私遮罩时隐藏敏感计数。
- [ ] **剪贴板自动识别**：复制 `https://` 链接后首次进入工具，自动弹窗展示链接并允许选分类提交入库；取消或导入后同一链接不重复弹出。
- [ ] **系统分享「存入知序」**：在系统浏览器或微信分享链接/文件到生活助手「存入知序」，弹出轻量选分类弹窗并成功触发后端 AI 归档。
- [ ] **移动端分类创建与管理**：在导入弹窗内点击「＋ 新建分类」可即建即选；在分类管理二级页支持新建、编辑分类及 AI 整理重点并同步校验 `revision`，空分类可删且「未分类」不可用于上传或删除。
- [ ] **问答与证据溯源**：提交提问后流式显示结果，点击 `[1]` 引用编号弹窗展示真实原文切片与来源位置。
- [ ] **Wiki 浏览、编辑与版本保护**：支持分类筛选、阅读 `[[双链]]` 跳转、编辑标题/标签/Markdown 正文并保存草稿或发布；模拟 `revision` 过期时提示版本冲突。
- [ ] **待核查闭环与队列追踪**：待核查列表可逐项查看对比并采纳/忽略，处理后角标计数与 NAS Wiki 同步更新；归档队列可查看运行中、已完成与失败重试状态。
- [ ] **浮窗共存与返回键栈**：PC 肌训练收起状态下进入知序各页面，右下角训练浮窗正常显示且不遮挡底部操作按钮；系统返回键逐级回退弹窗 → 二级页 → 首页，不误退 App。
- [ ] **离线容错**：Mac 关机或断网时展示清晰离线提示卡并支持一键重连，无崩溃或系统默认白屏。
