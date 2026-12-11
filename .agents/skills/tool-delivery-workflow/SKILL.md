---
name: tool-delivery-workflow
description: >-
  End-to-end delivery SOP for the lifeAssistance (lifeTools) Android project,
  with tiered lanes for new tools, feature iterations, UI/UX tweaks, bug fixes,
  doc sync, and Git releases. Use whenever the user pitches a new tool idea,
  iterates on an existing tool, fixes bugs or tweaks behavior that may require
  verification/doc sync, asks to build an APK, or prepares a version release.
---

# 生活助手（lifeTools）工具端到端交付标准

本技能定义本项目的分层交付流程。开始任务前，先按改动规模选择对应路径，再严格执行该路径下的阶段与闸门。

用户说「打包」时，直接执行下方「跨工作区归集与打包」。收到封版指令时，先归集，再执行阶段 6 和阶段 7。

## 改动分级路由

| 改动级别 | 典型场景 | 执行路径 |
| --- | --- | --- |
| **完整路径** | 新增工具、重大功能迭代 | 完整执行 **阶段 1 → 7**，严格遵守阶段 3 编码前确认闸门 |
| **局部迭代路径** | 已有工具新增开关/局部 UI 调整/交互路径变化 | **精简阶段 1**（对齐改动范围）→ **阶段 2/3**（仅更新受影响的 PRD 小节与 HTML 原型/截图并确认）→ **阶段 4 → 7** |
| **轻量修复路径** | 纯修 Bug、文案/样式微调、性能或设备兼容修复（不改变页面结构与核心交互） | **跳过阶段 1–3**，直接执行 **阶段 4/5**（定位修复 + 构建/真机验证）→ **阶段 6**（仅同步受影响的 PRD/验收记录/原型）→ 按 `fix(...)` 提交（封版时再走阶段 7） |

> 若「轻量修复路径」在排查中发现必须改动 UI 布局或交互路径，立即触发下方的**突发阻塞与方案回溯机制**，升级为「局部迭代路径」并先获用户确认。

## 阶段 1：需求澄清与边界确认（Idea → Scope）

1. 明确工具定位、核心使用场景与目标体验（基准设备：`vivo X200 Pro mini`，Android API 28–35）。
2. 与用户逐项确认**底座集成清单**：
   - 工具标识：模块名（`feature/feature-<name>`）、工具 ID、中文名称、卡片副标题、图标类型（`ToolIconType`）。
   - 首页卡片：卡片样式（是否展示进度条、右上角状态角标、底部节奏/说明）、本地状态计算方式。
   - 隐私与安全：默认隐私锁状态（`defaultLocked`）、开启首页隐私遮罩时的中性展示文案。
   - 共享底座接入：是否接入 `core-notify`（定时提醒）、`core-audio`（语音/节拍）、`core-backup`（本地导出与 NAS 备份）。
   - 浮窗共存：PC 肌训练收起后，工具主页面及二级页如何与跨页面训练浮窗共存。
   - 边界与非目标：明确本版本**不做**的内容，防止需求蔓延。
3. 存在设计分歧或未决项时，先向用户提问对齐，再进入阶段 2。

## 阶段 2：PRD 文档、UI 截图与交互式 HTML 原型

1. **编写 PRD**：
   - 新工具创建 `docs/工具文档/<工具中文名>/PRD.md`（结构参考 `docs/工具文档/每日简报/PRD.md`：产品定位、首页卡片与底座集成、主页面与二级页规格、与训练浮窗共存、边界与非目标、验收清单）。
   - 若影响系统壳或共享能力，同步更新 `docs/系统文档/PRD_V1.0.0.md` 或对应系统文档（如 `SYSTEM_NOTIFICATIONS.md`、`PUSH_COPY_OPS_REVIEW.md`、`NAS_BACKUP.md`）。
   - 若含复杂文案、音频脚本或课表策略，按需补充专题审核文档（如 `REMINDER_COPY.md`、`*_REVIEW.md`）。
2. **搭建交互式 HTML 原型**（产出驱动，工具解耦）：
   - 在 `docs/系统文档/prototypes/`（`index.html`、`prototype.js`、`prototype-data.js`）中补齐首页入口卡片、工具主页面、二级页、异常/断网容错态及与训练浮窗共存态的可点击流转。
   - 本地可从仓库根目录通过 `python3 -m http.server 8765` 启动预览，并在浏览器中打开供用户交互体验。
3. **沉淀 UI 预览图**（产出驱动，工具解耦）：
   - 优先选用当前环境可用的设计/出图工具（如 HTML 原型截图、Figma、Mobbin、图像生成或其他已安装插件），产出关键页面 UI 图存入 `docs/工具文档/<工具中文名>/screenshots/`（系统级页面存入 `docs/系统文档/prototypes/screenshots/`），并在 PRD 中以 `<img src="..." width="270" />` 嵌入。
   - 本技能只约定**产出物与存放路径**，不写死特定 UI 工具或插件版本。

## 阶段 3：交互细节确认（编码前强制闸门）

- **强制检查点**：向用户展示 PRD、UI 截图与可交互 HTML 原型，重点确认页面跳转、系统返回键行为、异常兜底态、隐私遮罩、手势/3D 交互等细节。
- 若用户提出修改意见，先修订原型、UI 图和 PRD，直至用户明确确认「可以开始开发」。
- **禁止**在交互细节未定稿前编写正式业务代码。

## 阶段 4：分支创建与代码实现

1. **分支规范**（遵循 `docs/系统文档/GIT_WORKFLOW.md`）：
   - 基于 `develop` 切出 `feat/<module>-<desc>` 分支（小型调整按需使用 `fix/*` 或 `docs/*`）。
2. **工程接入与开发**：
   - 独立工具新建 `feature/feature-<name>` 模块，并在 `settings.gradle.kts` 与 `app/build.gradle.kts` 中完成注册与 Hilt 绑定。
   - 严格 1:1 还原已定稿的 HTML 原型与 UI 图；复用 `core-ui` 主题与自定义强调色。
   - 如涉及 3D 视图，严格遵守 `AGENTS.md` 中的「三维交互规则」。
   - 严禁将敏感文件纳入 Git（`local.properties`、`*.jks`、`*.keystore`、`signing.properties`、`secrets.properties`、`nas_config.json`）。

## 阶段 5：构建验证、联调与 Bug 修复

1. **本地构建与单测**（macOS 使用 JDK 17）：
   ```bash
   export JAVA_HOME=$(/usr/libexec/java_home -v 17)
   ./gradlew :app:assembleDebug
   ./gradlew testDebugUnitTest
   ```
2. **真机 / 模拟器验收**：
   - 真机调试和验收只安装当前调试分支构建的 Debug APK。先核对 APK 包名为 `com.wj.personalAssistance.debug` 且 `debuggable=true`，再指定设备序列号安装。保留手机上的 Release 包及其数据，安装后核对两版共存。 [真机调试规则](../../../AGENTS.md#真机调试规则)
   - 逐项核对 PRD 中的「验收清单」，覆盖正常流程、返回键栈、断网/异常态、隐私遮罩与训练浮窗共存。
3. **Bug 修复与回归**：
   - 发现问题后定位根因、修复并复测，按 Conventional Commits（`fix(<scope>): <subject>`）提交；如交互行为因技术约束有微调，记录待同步至文档。
4. **跨聊天交接**。验证后提交本任务的代码及相关文档，在交付回复中说明改动、来源分支与提交号、验证结果和待验项。进行中的工作在回复中说明当前状态。

## 突发阻塞与方案回溯机制（开发/联调中触发）

当阶段 4（编码）或阶段 5（联调/修 Bug）发现先前约定的诉求无可靠技术解法、触发系统/设备硬限制或体验严重受损时，按以下闭环处理：

1. **暂停并上报**：停止强行绕过，**禁止擅自改动 UI 或悄悄砍功能**。向用户说明阻塞根因，并提供 2–3 个备选方案（如「调整 UI/交互」「替换技术方案/降级实现」「延期至下版本」），写明各自的体验影响与代价。
2. **分级回溯**：
   - **轻量微调**（不改变页面结构与核心交互，仅换底层方案或调整提示文案）：用户确认后直接继续开发，阶段 6 统一回写 PRD。
   - **结构性变更**（涉及 UI 布局整改、交互路径调整或功能裁剪）：**回退至阶段 2/3**，先更新受影响的 HTML 原型、UI 截图与 PRD 对应小节，获用户再次确认后再继续编码。
3. **变更留痕**：阶段 6 同步文档时，确保原型、截图与 PRD 全部对齐最终方案，并在验收/迭代记录中简述变更原因。

## 阶段 6：过程文档与原型同步

在封版前，确保「代码 = 原型 = 文档」三方一致：

- [ ] 更新 `docs/工具文档/<工具中文名>/PRD.md`：回写实现细节变更，更新验收清单与实测/遗留验收记录。
- [ ] 更新 UI 截图与 `docs/系统文档/prototypes/` 原型（若开发中调整了界面或交互）。
- [ ] 更新 `docs/README.md`：补充新工具的 PRD、专题文档与原型锚点链接。
- [ ] 更新根目录 `README.md`：同步模块职责表与版本说明。
- [ ] 更新 `docs/系统文档/GIT_WORKFLOW.md`：补全当前版本迭代记录与验证摘要。

## 跨工作区归集与打包

盘点、待合并项和构建核对在当前任务内跟踪，仓库中不留打包中间文档。最终构建信息随 APK 交付，正式封版记录按阶段 6 和阶段 7 同步。

1. **确定范围**。从 `develop` 的 `app/build.gradle.kts` 读取当前开发版本，结合各工作区的实际改动确定待归集项。用户明确指定版本、分支或改动范围时，以用户指令为准。
2. **扫描全部工作区**。运行 `git worktree list --porcelain`，对每个工作区运行 `git status --short --branch --untracked-files=all`，检查已暂存、未暂存和未跟踪的项目文件。检查相关本地分支、远端跟踪分支及分离 HEAD 上相对 `develop` 的提交。对每项改动核对来源、验证状态和是否属于本版。遇到未提交改动时检查具体差异，核对它是否已在别处提交，以及是否仍在进行。
3. **归集到 `develop`**。在干净的集成工作区优先合并范围明确的分支。只需要其中部分提交时，按依赖顺序选取提交。用 `git log --left-right --cherry-mark --oneline <分支A>...<分支B>` 或 `git cherry` 识别经拣选产生的等价补丁，已包含或等价的改动只纳入一次。属于本版且已完成的未提交改动可在集成工作区按变更范围整理提交，保留来源工作区及其索引。排除进行中的工作、私有配置、签名密钥和构建产物。按既有需求处理常规合并冲突，涉及功能取舍或范围不明时再请用户决定。
4. **核对构建提交**。逐项记录改动在集成提交中的对应关系。对直接合并的提交用 `git merge-base --is-ancestor <改动提交> <构建提交>` 核验。经拣选或合并冲突调整的改动，核对等价补丁或最终代码差异并执行对应回归。构建前确认工作区干净、版本号正确，本版应纳入的改动缺口先处理。
5. **重新构建并核验产物**。从已核对的提交使用 JDK 17 运行 `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleRelease`，按实际变更执行针对性回归。有可用 Release 签名时核验正式包签名，缺少签名时提供可安装的 Debug APK 并说明 Release 状态。用 Android SDK 工具核对 APK 的包名、版本与签名。优先交付本次构建的可安装 APK，在回复中附绝对路径、构建提交号、已包含项、测试结果和待验项。

## 阶段 7：封版与 Git 提交发布

收到封版指令后，先完成「跨工作区归集与打包」中的范围确认、扫描与归集，并同步阶段 6 文档，再按以下顺序执行（遵循 `docs/系统文档/GIT_WORKFLOW.md` 第 5.3 节）：

1. **更新 App 简介（50 字以内）**：
   - 同步更新项目 App 简介（`README.md` 首段简介；若应用内后续新增简介/关于页文案一并同步），严格控制在 **50 字以内**，精简概括当前版本已包含的全部工具与核心功能。
2. **版本核对、测试与本地重新打包**：
   - 在 `develop` 核对 `app/build.gradle.kts` 的 `versionName` 与 `versionCode`，确认阶段 6 文档与 App 简介已全部提交。
   - 按「跨工作区归集与打包」核对最终构建提交已包含当次盘点中确定的本版改动。
   - 在本地重新跑通单元测试与打包（使用 JDK 17）：
     ```bash
     export JAVA_HOME=$(/usr/libexec/java_home -v 17)
     ./gradlew testDebugUnitTest :app:assembleDebug :app:assembleRelease
     ```
   - 确保本地产出最新、可直接拿去安装使用的 APK（优先给出已签名的 Release APK；若未配置 Release 签名，则明确给出可直接安装的 `app/build/outputs/apk/debug/app-debug.apk` 路径）。
3. **合并发布与打 Tag**：
   - 将验证通过的提交合并至 `main`，在发布提交上创建小写 `v` 前缀的附注标签（如 `git tag -a v1.2.0 -m "Release v1.2.0"`），并推送 `main` 与标签。
4. **同步下一开发版本**：
   - 将发布提交同步回 `develop`，单独提交下一版本的 `versionName` 并递增 `versionCode`（`chore(release): start vX.Y.Z development`），推送 `develop`。
5. **输出交付总结**：
   - 向用户汇报版本标签、更新后的 App 简介（含字数）、核心变更、测试结果、**本地可直接使用的 APK 文件路径**，以及（如有）待真机补验项。
