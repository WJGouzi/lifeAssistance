# lifeAssistance — Git 仓库与路径规划 (`Git工作流与版本记录.md`)

> **远程仓库**：`https://github.com/WJGouzi/lifeAssistance.git`
>
> **文档路径**：`/docs/系统文档/Git工作流与版本记录.md`

---

## 1. 本地与远程仓库映射

- **本地工作区**：`/Users/wangjun/Desktop/work/my/lifeTools`
- **Git 远程仓库**：`origin` → `https://github.com/WJGouzi/lifeAssistance.git`
- **默认主分支**：`main`

---

## 2. 仓库目录与忽略规则规划

### 2.1 统一目录结构
```text
lifeAssistance/
├── docs/
│   ├── README.md               # 文档总目录
│   ├── 系统文档/                # 系统 PRD、共享服务、工作流和全流程原型
│   └── 工具文档/
│       ├── PC肌训练/            # 工具 PRD、专题审核和工具截图
│       ├── 每日简报/            # 工具 PRD（V1.1.0）
│       ├── 肩颈保健/            # 工具 PRD、教案、保养手册和截图（V1.2.1）
│       └── 知序知识库/          # 工具 PRD 与界面截图（V1.2.2.2）
├── assets-src/                 # 应用图标源文件和语音包资源
├── app/                        # Android 壳工程
├── core/                       # 底座核心模块
├── feature/                    # 独立业务工具模块
├── gradle/                     # Gradle Version Catalog (libs.versions.toml)
├── .gitignore
└── README.md
```

### 2.2 `.gitignore` 重点保护项
由于涉及个人隐私数据、签名密钥与绿联 NAS 连接信息，以下内容**严禁提交到 GitHub**：
- `local.properties`（本地 SDK 路径及私有配置）
- `*.jks` / `*.keystore` / `signing.properties`（Android 签名证书）
- `secrets.properties` / `nas_config.json`（绿联 NAS WebDAV 账号密码等敏感信息）
- `.gradle/`、`build/`、`.idea/`、`*.iml`、`*.apk`、`*.aab`

---

## 3. 分支管理策略 (Git Flow 精简版)

### 3.1 Git 路径图

```text
main        ──●──────────────────────────────────────●────────────────▶
              │ v1.2.3.2（上一已封版稳定主线）         ▲ v1.2.4（封版合入并打标签）
              │                                      │
develop     ──●──●──────────────────────●────────────●──●─────────────▶
                 │ V1.2.4 开发中         ▲               └─ 切出下一开发版本
                 └───●────●─────────────┘                  （下个开发节奏依次类推）
                     所有开发对话基于 develop（V1.2.4）切出
                     feat/*、fix/*、docs/*，封版时全部合入 develop
```

- `main` 始终停留在最近一次已封版的稳定版本（当前为 `v1.2.3.2`），严禁直接在 `main` 上开发。
- `develop` 始终代表当前正在开发的版本（当前为 `V1.2.4`）。**所有正在进行的开发对话和 `feat/*`、`fix/*`、`docs/*` 分支都必须基于最新的 `develop`（当前开发版）切出**；开工前先核对基线与 `app/build.gradle.kts` 版本号，禁止在历史旧分支上继续改代码。
- 收到「封版」指令后，先将所有待纳入分支全部归集合入 `develop`（当前开发版），再将 `develop` 合入 `main` 并打上对应 `vX.Y.Z` 标签；最后同步回 `develop` 并推进到下一开发版本，下一轮开发节奏依次类推。**每次封版必须同步更新上方「3.1 Git 路径图」中的已封版版本号、当前开发版本号及下一开发版本号，保持路径图与实际分支状态一致。**

### 3.2 分支职责

| 分支 | 用途 | 规则 |
| :--- | :--- | :--- |
| `main` | **稳定发布分支** | 始终保持可编译、可安装运行的状态；每次发版打标签（如 `v1.0.0`） |
| `develop` | **日常开发集成分支** | 新功能与修复合入此分支联调，测试通过后合并至 `main` |
| `feat/<module>-<desc>` | **功能开发分支** | 如 `feat/core-notify`、`feat/pc-trainer-3d` |
| `fix/<desc>` | **问题修复分支** | 如 `fix/headset-disconnect-pause` |
| `docs/<desc>` | **文档更新分支** | 如 `docs/prd-v1.0.0` |

---

## 4. 提交规范

采用 **约定式提交（Conventional Commits）** 格式：`<type>(<scope>): <subject>`

- `docs`: 文档新增或修改（如 `docs(prd): add V1.0.0 product requirements`）
- `feat`: 新功能（如 `feat(pc-trainer): implement headset detection gate`）
- `fix`: 问题修复（如 `fix(notify): handle OriginOS exact alarm permission`）
- `refactor`: 重构（如 `refactor(core-ui): optimize dashboard for 6.31 inch screen`）
- `chore`: 构建脚本、依赖升级或工具配置

---

## 5. 版本与资源发布

### 5.1 版本记录

| 版本 | 状态 | 分支 | Git 标签 | `versionName` | `versionCode` |
| --- | --- | --- | --- | --- | --- |
| V1.0.0 | 2026-12-08 封版 | `main` | `v1.0.0` | `1.0.0` | `2` |
| V1.1.0 | 2026-12-08 封版 | `main` | `v1.1.0` | `1.1.0` | `3` |
| V1.2.0 | 2026-12-09 封版 | `main` | `v1.2.0` | `1.2.0` | `4` |
| V1.2.1 | 2026-12-12 封版 | `main` | `v1.2.1` | `1.2.1` | `5` |
| V1.2.2 | 2026-12-12 封版 | `main` | `v1.2.2` | `1.2.2` | `6` |
| V1.2.2.1 | 2026-12-12 封版 | `main` | `v1.2.2.1` | `1.2.2.1` | `7` |
| V1.2.2.2 | 2026-12-17 封版 | `main` | `v1.2.2.2` | `1.2.2.2` | `8` |
| V1.2.3 | 2026-12-18 封版 | `main` | `v1.2.3` | `1.2.3` | `9` |
| V1.2.3.1 | 2026-12-31 封版 | `main` | `v1.2.3.1` | `1.2.3.1` | `10` |
| V1.2.3.2 | 2026-12-31 封版 | `main` | `v1.2.3.2` | `1.2.3.2` | `11` |
| V1.2.4 | 开发中 | `develop` | 封版时创建 `v1.2.4` | `1.2.4` | `12` |

#### V1.1.0 迭代记录

- 新增每日简报。首页显示当日阅读状态，工具内可浏览最新一期与归档，站外文章在二级阅读页打开，关闭后回到原阅读位置。 [每日简报 PRD](../工具文档/每日简报/PRD.md)
- PC 肌训练可在 App 内收起，由前台服务继续计时与播放。首页实时卡片和跨工具浮窗支持暂停、继续及展开同一场训练，完成后保留待打卡状态。 [收起功能验证记录](../工具文档/PC肌训练/PRD.md#收起功能验证记录)
- 新增女性专用训练计划，男女各有六套课表。生效计划与系统性别联动，并更新提醒和训练进度处理。 [训练计划总览](../工具文档/PC肌训练/训练计划总览.md)
- 调整 3D 教学和训练小窗的拖动方向及反向响应，小窗顶部用于移动位置，模型区域用于旋转。 [三维交互规则](../../AGENTS.md#三维交互规则)
- 更新七款内置 v5 语音包，新增吸气口令，优化节拍、语音调度及训练与试听的音频互斥。 [训练音频调度](../工具文档/PC肌训练/训练音频调度方案.md)
- 首页工具卡支持长按拖动排序并保存顺序，今日待办按本地日期判断训练是否已开始。

封版验证通过 Android Debug 与 Release 构建、每日简报 4 项导航单元测试，以及七款语音包的 ZIP、源文件和 APK 内置资源一致性检查。Android 15 模拟器已打开每日简报并验证三处内嵌教学的四向触摸。浏览器验证了独立演示、嵌入教学和训练小窗的鼠标与触摸拖动，并覆盖可翻转视角的反向和限位后回拖。真机耳机音频、实际通知点按和首页长列表滚动仍待验收。 [收起功能验证记录](../工具文档/PC肌训练/PRD.md#收起功能验证记录)

### 5.2 V1.2.0 迭代记录

- 优先补齐 V1.1.0 遗留真机验收。用 vivo X200 Pro mini 核对耳机断连与重连、切换应用和锁屏时的训练音频、通知点按回到同一场训练，以及首页长列表滚动时训练卡片与浮窗的切换。 [PC 肌训练验收](../工具文档/PC肌训练/PRD.md#验收)
- 系统设置增加工具管理和关于页。工具管理统一首页显示、拖动排序和图标，隐藏后暂停该工具的定时推送。关于页提供版本、简介和开源技术清单。 [系统 PRD](./PRD_V1.0.0.md)
- Debug APK 和单元测试通过。Android 15 模拟器验证排序、持久化、关于页及开源清单，以及任务锁定、定时闹钟撤销和恢复。 [验收记录](./PRD_V1.0.0.md#原型与验收)
- 工具管理的编辑态增加离页确认。Android 15 模拟器已验证保存、放弃、继续编辑和无改动退出，设备内测试已验证草稿恢复与忙碌工具的保存拦截。 [工具管理规格](./PRD_V1.0.0.md#工具管理)
- 首页通过 Wi-Fi 检测已配置的 NAS 目录可达性，调整首页和训练页的导航图标。 [NAS 备份](./本地导出与NAS备份.md) · [PC 肌训练界面验证](../工具文档/PC肌训练/PRD.md#验收)
- 2026-12-09，用户确认真机验收通过。应用内简介、README 首段和关于页原型在封版时同步。
- 封版构建通过 Debug、Release、Release Lint 和 4 项单元测试。两个 APK 均核对为 `1.2.0`（`versionCode=4`）。Release APK 为未签名产物，本地安装包使用已验证签名的 Debug APK。

#### V1.2.1 迭代记录

- 新增「肩颈保健」工具（`feature-shoulder-care`）与系统设置「角色」配置：支持三维骨骼与肌群解剖蒙皮示范、九项跟练课程、九章保养手册、多角色语音口令及左滑删除定时提醒，并沉淀《系统 UI 与交互规范》。 [肩颈保健 PRD](../工具文档/肩颈保健/PRD.md) · [UI 设计规范](./UI与交互规范.md)
- 优化 PC 肌训练体验：前台训练在失去音频焦点（如切出刷视频）时保持计时与状态运行；对齐提醒文案与当日已完成进度；统一 3D 盆底肌高亮为柔和蓝绿/珊瑚配色。 [PC 肌训练 PRD](../工具文档/PC肌训练/PRD.md)
- 修复每日简报 WebView `MATCH_PARENT` 布局参数，首页卡片与文档更新提示调整为「按计划更新」。 [每日简报 PRD](../工具文档/每日简报/PRD.md)
- 完善 Release 签名与独立 Debug 测试版（`com.wj.personalAssistance.debug`，带测试版角标）并存机制，并固化跨工作区打包与真机隔离调试规范。 [签名与覆盖安装](#54-签名与覆盖安装) · [真机调试](#56-真机调试)

#### V1.2.2 迭代记录

- 肩颈保健训练执行页新增 `BackHandler` 拦截，训练进行中禁止通过系统返回手势误退，完成结算后恢复正常返回。
- PC 肌训练与肩颈保健定时提醒顶栏右上角新增可点击周期标签（每天 / 工作日 / 自定义时间），支持按星期多选并结合时间与日期精准调度，闹钟触发时校验当前星期并自动预约下次符合条件的触发时间。
- 移除 PC 肌训练与肩颈保健定时提醒页底部提示语卡片，保持界面精简统一。
- 落实项目文档中文命名规范，将所有非 PRD 文档文件名与链接统一迁移为中文。

#### V1.2.2.1 迭代记录

- 增强肩颈保健三维解剖教学动画：提升躯体立体不透明度并保留目标肌群局部透视窗，适度放大 9 项动作的康复示范幅度与末端停顿，新增发力/回位三维轨迹方向箭头、呼吸节律肌群搏动高亮，并将全部动作受训部位校准至画布中心配合发力平滑推近对焦。
- 更新陪伴角色「许宁」全套 33 条训练与问候语音为沉稳知性音色，与「清晰稳健」人物设定一致。
- 校准陪伴角色「林舒」头像左右留白，确保在系统角色设置卡片与肩颈主页头像中人脸中轴正中对齐。
- 封版验证通过 Debug、已签名 Release 构建及全部单元测试，双产物包名、版本号（`1.2.2.1`，`versionCode=7`）与正式证书校验一致。

#### V1.2.2.2 迭代记录

- 新增「知序」工具模块（`feature-knowledge-base`），以 Obsidian 阅读排版与 Gemini 对话风格融入生活助手：
  - 底栏顺序确立为 **「问答快搜 / 库目录 / 待核查」**；
  - 「问答快搜」采用底部圆角单胶囊输入（输入法 `Send`/`Search` 确认，尾部轻量 `DropdownMenu` 静默切换 AI 提问/关键词快搜）、左侧滑出历史抽屉（保留未发送草稿并防空新建），多轮对话持久化并接入 `BackupContributor` 随「系统设置 → NAS 备份」同步归档（`知序问答/backup.json` 与 `backup.md`）；
  - 「库目录」采用两层级聚焦浏览（分类总览 → 单分类笔记）配合可搜索分类选择器，顶栏三按钮紧凑排布，首页卡片支持动态显示「内网直连」或 `kb.wjlhm.top`（不暴露端口号）；
  - 支持进入工具通过 `ClipDescription` 元数据预检自动识别剪贴板新链接弹窗选分类导入、Android 系统级分享「存入知序」（`ShareToKnowledgeActivity`）以及弹窗内即建分类，支持 Wiki 全文阅读、`[[双链]]`、引用 `[编号]` 证据溯源、Markdown 编辑（`revision` 并发保护）及待核查事项处理。
- 配套完成 `knowledgeBase` 网关 `serve.mjs` 改造（Bearer Token 鉴权、gzip 压缩、`/api/wiki?compact=true` 与 `/api/reviews?compact=true` 列表精简、局域网鉴权直连与 mDNS `_zhixu-kb._tcp` 广播）以及 Mac `launchd` 常驻、看门狗与 NAS 定时备份脚本。 [知序 PRD](../工具文档/知序知识库/PRD.md)
- 封版验证通过 `feature-knowledge-base`、`feature-daily-briefing`、`feature-shoulder-care` 单元测试、Debug 与已签名 Release 构建，并在 `vivo X200 Pro mini` 真机验证内网直连与 Cloudflare 隧道访问 409 篇真实笔记、软键盘抬升/点击空白收起、历史抽屉与两级目录等界面交互；部分边缘项（Mac 断电离线兜底、微信跨应用分享实测等）见 PRD 验收清单待补验记录。

#### V1.2.3 迭代记录

- 每日简报主页面移除原生顶栏与工具名称，保留系统安全区（`safeDrawingPadding()`）使 WebView 在页面全屏铺开；站外文章二级阅读页原生顶栏（关闭、标题/域名、复制链接、用浏览器打开）与系统返回键逐级回退/退出逻辑保持不变。 [每日简报 PRD](../工具文档/每日简报/PRD.md)
- 知序历史抽屉按当前激活模式隔离对话历史，并对齐全部工具 PRD 与界面截图。 [知序 PRD](../工具文档/知序知识库/PRD.md)
- 固化 Git Flow 分支基线与版本流转规范：明确 `main` 停留在最近已封版稳定版、`develop` 承载当前开发版、所有开发对话基于最新 `develop` 切出，封版时归集全部分支合入 `develop` → 合入 `main` 打标签 → 推进 `develop` 至下一开发版并同步更新「3.1 Git 路径图」。
- 封版验证通过全量单元测试、Debug 构建及已签名 Release 构建，核对正式版包名 `com.wj.personalAssistance`、版本号 `1.2.3`（`versionCode=9`）与正式签名证书一致。

#### V1.2.3.1 迭代记录

- 每日简报首页入口角标改为显示最近一期未读简报的计划时间（如「今天 19:00」），正文成功显示后或尚无记录时隐藏角标。 [每日简报 PRD](../工具文档/每日简报/PRD.md)
- PC 肌训练新增私有挑逗语音模式门控、慢节拍长语音训练方案（仅私有解锁可见）与离线语音生成脚本，私有方案命名为「许宁挑逗版」。
- 2026-12-21 独立简报站更新为[十二张指标卡循环滚动](../工具文档/每日简报/PRD.md#正式站四组指标验收)。新增成都机票、非华为系新车上市预告与 AI 工具周榜。生成器提交 `fa3fece`、`0d35fa9`，通过 15 项测试及 Android 模拟器线上验收。生活助手沿用原阅读页。
- 修复[每日简报分版阅读状态](../工具文档/每日简报/PRD.md#阅读状态验收)。同号早晚报分别识别，新一期通知到达时显示待阅，正文可见后才记已阅。通过 Debug 构建、35 项 Android 工程单元测试及隔离模拟器的同号早晚报、断网、旧快照和系统通知跳转验证。独立简报生成器同步上线九张指标卡、农历节气和休息日油价规则。
- 新增[简报组装完成通知](../工具文档/每日简报/PRD.md#组装完成通知)。Mac 核对线上归档，手机联网确认后发送本地通知。2026-12-20 通过 Debug 构建、32 项 Android 工程单元测试和 3 项发布脚本测试。vivo Android 16 真机连接 USB，允许后台耗电时全程熄屏样本从组装到入栏约 9.36 秒。已恢复测试前权限。
- PC 肌训练、肩颈保健、简报早晚报共用 [全局时间选择器](./PRD_V1.0.0.md#全局时间选择器)。简报页头按已保存的计划时刻显示。2026-12-20 通过 Debug 构建与 28 项单元测试。Android 15 模拟器验证两项训练提醒编辑、早晚报回填及取消、模拟保存失败后重试。两版网页使用隔离接口验证各自的页头。未写入线上计划。 [截图与原型](./prototypes/时间选择对照.html)
- 恢复肩颈训练常亮、后台暂停和语音节拍同步。肩颈与 PC 肌按请求编号分发提醒，应用升级后重排。知序增加本机共享凭据与缺失令牌检查。
- 引入[交付检查脚本](../../scripts/交付检查.py)，覆盖基线、暂存及所有工作区、指定提交、签名和知序 APK 配置。正式包覆盖升级与 Git 封版分别执行。

#### V1.2.3.2 迭代记录

- 新增第 5 个工具「膳食指南」（`feature-diet-guide`）：内置 13 份国家级权威膳食与营养指南（无删减引用 `[1]–[13]`）、63 道详尽步骤家常菜与 857 道卫健委食养指南原版菜谱（总计 **920 道**），支持取消慢速开盲盒直入推荐、14:00 后默认切晚餐、左右滑动切餐、隐藏前台内部 Tag、纯图标操作按钮、移除「烹饪难度」设置项。 [膳食指南 PRD](../工具文档/膳食指南/PRD.md)
- 完成全量 920 道菜谱内部标签审计脚本（[菜谱全量打标与核验.py](../../scripts/菜谱全量打标与核验.py)）与 4 级动态风险风控引擎（`LOW=100 / MEDIUM=35 / HIGH=兜底 / BLOCKED=0`，多诉求取最高风险），覆盖全部 8 大健康诉求并新增「不吃豆制品」严格忌口联动，修正 `黄豆芽` 误判。
- 建立 12 个用户地区 ↔ 卫健委食养大区映射，实现约 **70% 本地/大区 + 30% 跨区调剂**推荐与三道菜正餐蛋白/蔬菜核心类覆盖保障；健康常识搜索实现 14 组同义词归并（如搜「痛风」直归「控嘌呤/高尿酸」）及启动自动清理历史重复自定义类别。
- PC 肌训练合入多方案独立进度、训练历史与多轮完成展示（`9ea35fe`），修复语音包切换按钮文字换行错位（`aa0f3cb`），并按规范清理临时工作区 `lifeTools-pc-history` 与已合入分支。
- 系统设置「vivo OriginOS 推送保活自检」在首次完成全部适用项配置后永久隐藏（`e1ea7e8`）；正式版启动图标去黑底替换为 **1:1 原版尺寸极简白玉渐变**背景（`#FFFFFF → #EEF6F4 → #DDECF4`，`fd24b20`）。
- 封版验证通过 `testDebugUnitTest`、`:app:assembleDebug` 与已签名 `:app:assembleRelease` 构建（`835/835` 个任务），双包均通过包名、版本号（`1.2.3.2`，`versionCode=11`）、正式证书与知序配置校验。

### 5.3 封版流程

1. **全部分支归集到当前 `develop`**：扫描全部工作区与分支，将本版本（如 `V1.2.3`）所有待纳入分支的改动全部合入 `develop`。同时核对暂存、未提交改动和私有配置，验收前保留各源现场。
2. **版本核对与验证**：在 `develop` 核对 [Android 工程版本](../../app/build.gradle.kts)，同步 PRD、文档与版本记录，跑通单元测试、Debug 构建与已签名 Release 构建校验。
3. **合入 `main` 并打标签**：将验证通过的 `develop` 合入 `main`，在发布提交上创建小写 `v` 前缀的附注标签（如 `v1.2.3`），并推送 `main` 和标签。含知序设备令牌的 APK 仅供本人设备使用，禁止公开分发。
4. **切出下一开发版本并更新路径图**：将发布提交同步回 `develop`，单独提交下一版本的 `versionName` 并递增 `versionCode`（`chore(release): start vX.Y.Z development`），同步更新本文件第 **3.1 节「Git 路径图」** 与第 **5.1 节「版本记录」**，推送 `develop` 并确保主工作区位于最新 `develop`，下个开发节奏依次类推。

### 5.4 签名与覆盖安装

| 构建 | 应用包名 | 安装与更新 |
| --- | --- | --- |
| Release | `com.wj.personalAssistance` | 首次安装用正式版 APK。日常更新使用同一 Release 密钥覆盖安装 |
| Debug | `com.wj.personalAssistance.debug` | 独立安装，桌面以「测试版」角标标识 |
| 首次迁移 APK | `com.wj.personalAssistance` | 给仍使用原应用包名、签名为旧 Debug 证书的设备覆盖安装。从此使用正式版 APK 更新 |

Release 和首次迁移 APK 仅用于明确安排的正式安装、更新或迁移。真机调试统一安装独立的 Debug APK。 [真机调试步骤](#56-真机调试)

Release 签名读取仓库根目录的 `signing.properties`。也可用环境变量 `LIFETOOLS_SIGNING_PROPERTIES` 指定仓库外的文件。文件包含 `storeFile`、`storePassword` 和 `keyAlias`，可选 `storeType`（默认 `PKCS12`）和 `keyPassword`（默认与密钥库密码相同）。相对的 `storeFile` 路径以配置文件目录为准。私下备份密钥库和密码，后续每个正式版继续使用这把密钥。

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
export LIFETOOLS_SIGNING_PROPERTIES="$HOME/.android/lifetools/signing.properties"
python3 scripts/交付检查.py 盘点
python3 scripts/交付检查.py 打包 --包含 <本次归集提交号>
```

每项提交分别传入 `--包含`。对保留的独立现场按[交付流程](../../.agents/skills/tool-delivery-workflow/SKILL.md#跨工作区归集与打包)逐项传入 `--已核对`。正式包位于 `app/build/outputs/apk/release/app-release.apk`，缺少签名时停止正式打包。更换正式证书时须先核实升级兼容性，并同步更新脚本中固定的证书指纹。

**保留旧 Debug 数据。** 先从 App 导出一份 JSON 留存，再核对手机内旧 APK 与原 Debug 密钥库的证书 SHA-256 指纹。已安装 APK 的路径可用 `adb shell pm path com.wj.personalAssistance` 查询。将其中的 `base.apk` 拉到本地，用 `apksigner verify --print-certs` 查看指纹。用相同命令检查当初用该 Debug 密钥签出的 APK。若指纹不同，需要找回实际使用过的原密钥。当前 JSON 备份仅支持导出。 [本地导出与 NAS 备份](./本地导出与NAS备份.md)

用旧 Debug 密钥与新 Release 密钥创建一次签名谱系。保留旧证书的应用数据和权限能力，让 Android 保留私有数据并接受 AndroidX 的同名签名权限声明。禁止回退到旧证书。以下示例在 JDK 17、Android SDK Build Tools 35 和本机 PKCS12 密钥库上执行，密码可在构建工具提示时输入。

```bash
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/build-tools/35.0.0:$PATH"
signing_dir="$HOME/.android/lifetools"
apksigner rotate --out "$signing_dir/debug-to-release.lineage" \
    --old-signer --ks "$HOME/.android/debug.keystore" --ks-type PKCS12 \
    --ks-key-alias androiddebugkey --set-installed-data true --set-permission true \
    --set-shared-uid false --set-rollback false --set-auth false \
    --new-signer --ks "$signing_dir/release.keystore" --ks-type PKCS12 \
    --ks-key-alias lifetools-release

mkdir -p app/build/migration
apksigner sign --ks "$signing_dir/release.keystore" --ks-type PKCS12 \
    --ks-key-alias lifetools-release --lineage "$signing_dir/debug-to-release.lineage" \
    --rotation-min-sdk-version 28 --v1-signing-enabled false --v2-signing-enabled false \
    --v3-signing-enabled true --v4-signing-enabled false \
    --out app/build/migration/app-release-migration.apk \
    app/build/outputs/apk/release/app-release.apk
apksigner verify --verbose --print-certs app/build/migration/app-release-migration.apk
```

用 `adb install -r app/build/migration/app-release-migration.apk` 覆盖旧版。迁移包的 `versionCode` 应大于或等于已安装版本。安装失败时保留手机上的旧版，并检查错误原因。打开正式版确认训练记录与设置仍在，再安装独立的测试版。

2026-12-09 在 Android 15 模拟器验证 V1.2.1 旧 Debug 可覆盖迁移至签名 Release。迁移、日常覆盖更新及测试版卸载重装前后，正式版的模拟隐私设置和私有测试文件一致。两版均可启动，Debug 和 Release 构建、Release Lint 及 4 项单测通过。待用实际手机核对旧包证书并验证覆盖迁移。 [桌面图标对照](./PRD_V1.0.0.md#桌面入口与并存安装)

### 5.5 语音包资源发布

语音包 v5 清单和 ZIP 位于 [assets-src/voice-packs](../../assets-src/voice-packs)。更新清单时一并放置其引用的试听文件、压缩包和 APK 内置素材。应用当前优先读取 GitHub Raw 的 `main/assets-src/voice-packs/manifest.json`，jsDelivr 提供备用入口。

### 5.6 真机调试

从要验证的分支构建 Debug APK。确认 `adb devices -l` 中目标真机的状态是 `device`，将下面的序列号替换为该真机的序列号。使用 JDK 17，并将 Android SDK 的 `adb` 和 `apkanalyzer` 加入 `PATH`。

```bash
serial='<真机序列号>'
apk='app/build/outputs/apk/debug/app-debug.apk'

./gradlew :app:assembleDebug &&
  [ "$(apkanalyzer manifest application-id "$apk")" = 'com.wj.personalAssistance.debug' ] &&
  [ "$(apkanalyzer manifest debuggable "$apk")" = 'true' ] &&
  adb -s "$serial" install -r "$apk"
```

APK 校验未通过时停止安装。安装前后核对 `adb -s "$serial" shell pm path com.wj.personalAssistance`，确认已安装的正式版路径一致。安装完成后用 `adb -s "$serial" shell pm path com.wj.personalAssistance.debug` 确认测试版已安装，并打开「生活助手测试版」验收。
