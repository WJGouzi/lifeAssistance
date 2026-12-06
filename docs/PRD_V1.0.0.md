# lifeAssistance（生活助手）— 产品需求文档 (PRD V1.0.0)

| 项目属性 | 说明 |
| :--- | :--- |
| **App 首页标题** | `生活助手`（工程代号 `lifeAssistance`） |
| **文档版本** | `V1.0.0`（完整定稿版） |
| **仓库地址** | `https://github.com/WJGouzi/lifeAssistance.git` |
| **目标平台** | Android 原生（Kotlin + Jetpack Compose + Material 3 + Hilt + Room + DataStore） |
| **基准设备** | vivo X200 Pro mini（6.31" 1.5K LTPO OLED / 120Hz / OriginOS 5 / Android 15） |
| **可交互 HTML 原型** | [**点击打开 `docs/prototypes/index.html`**](./prototypes/index.html)（含全部页面跳转、主题换肤、长按终止与动效演示） |

---

## 1. 产品定位与系统/工具归属边界

### 1.1 产品定位
`生活助手` 是一款面向个人日常使用的可扩展 Android 工具箱。采用 **“统一底座 + 插件化工具模块”** 架构：
- **首页定位**：纯粹的工具入口集合与今日状态概览，不耦合具体业务操作（如“开始训练”按钮必须留在 PC 肌模块内）。
- **扩展性**：后续新增任何生活工具，只需新建 `feature-*` 模块并实现 `ToolPlugin` 注册到 Hilt `ToolRegistry`，即可自动接入首页网格、隐私锁、本地通知与备份体系。

### 1.2 底座系统级能力（`⚙️ 系统设置`）
1. **主题与全局配色**：支持预设主题（深邃暗夜 / 极简浅色 / 跟随系统）与全局主题色（翡翠绿、科技蓝、琥珀金、紫罗兰等），切换后全 App 实时生效。
2. **vivo OriginOS 推送保活自检**：统一在系统设置内检测 `POST_NOTIFICATIONS`、`SCHEDULE_EXACT_ALARM` 及 OriginOS 后台高耗电/自启动白名单。
3. **系统自然语音包管理（`06 在线语音包广场`，支持联网选择）**：
   - **在线语音广场（联网获取）**：通过静态远程清单（`manifest.json`，托管于 GitHub Releases / 个人 OSS）联网拉取最新自然语音包列表（御姐风、纯欲风、活力私教风、深夜助眠风等），支持手动刷新清单、3 秒样音在线试听、带进度条下载缓存。
   - **本地缓存与导入**：内置 1 套默认离线教练包，支持从手机存储导入自定义语音包 ZIP；所有工具共享此语音库。
4. **隐私与防社死**：工具级 `BiometricPrompt`（指纹/面容）锁开关；通知文案脱敏开关（默认开启，锁屏仅显示中性提醒如 `“今日习惯打卡时间到了”`）。
5. **数据存储与绿联 NAS WebDAV 备份**：Room + DataStore；**默认隐藏 NAS 同步状态与按钮，仅在配置并验证绿联 NAS WebDAV 地址后才激活生效**；另提供本地加密 JSON/ZIP 导出导入兜底。

### 1.3 工具专属级能力（`feature-pc-trainer` 内）
1. **PC 肌主页**：以 **「▶ 开始今日训练」大圆环** 占据绝大多数核心版面；`📅 切换计划` 与 `⏰ 定时提醒` 收口在顶部入口进入二级页。
2. **音色快速切换**：在 PC 肌主页点击音色标签（`🎙 御姐风 ▾`）时，仅弹出**底部半屏音色选择弹窗**；**训练执行过程中不支持切换音色**。
3. **工具内定时推送**：早中晚及自定义本地推送开关归属本工具内部设置。

---

## 2. 仓库与文档路径规划

```text
lifeAssistance/
├── docs/                              # 【文档与原型统一目录】
│   ├── PRD_V1.0.0.md                  # V1.0.0 产品需求文档（本文档）
│   ├── GIT_WORKFLOW.md                # Git 仓库、分支与发布路径规划
│   └── prototypes/
│       ├── index.html                 # 真实可交互 HTML 原型
│       ├── anatomy_reference.jpg      # 男性盆底矢状面解剖视觉基准图
│       └── screenshots/               # 同步导出的全部 8 页高清原型截图
├── app/                               # 壳工程：主入口、首页 Dashboard、系统设置
├── core/                              # 底座公共能力模块
│   ├── core-ui/                       # Material 3 主题、小屏单手热区、动效规范组件
│   ├── core-tool-api/                 # 插件注册协议 (ToolPlugin, ToolRegistry, BackupContributor)
│   ├── core-audio/                    # 耳机检测门禁、Media3/SoundPool 音频引擎
│   ├── core-notify/                   # 纯本地精准定时推送 & OriginOS 保活自检
│   ├── core-security/                 # 工具级生物识别锁、通知文案脱敏
│   └── core-backup/                   # 本地 JSON/ZIP 导出 & 绿联 NAS WebDAV 同步
└── feature/                           # 业务工具模块（可无限横向扩展）
    └── feature-pc-trainer/            # V1.0.0 首期工具：男士 PC 肌训练
```

---

## 3. UI 交互流转与高保真原型图

### 3.1 页面流转总图

```mermaid
flowchart LR
    Home["01 生活助手首页 (纯工具入口集合)"] -->|"点击工具卡片(若上锁)"| Bio["生物识别锁弹窗"]
    Bio -->|"验证通过"| PCHome["02 PC 肌主页 (大圆环开始训练)"]
    Home -->|"右上角 ⚙️"| SysSet["05 系统设置 (主题/保活/语音包/NAS配置)"]
    SysSet -->|"进入语音包管理"| VoiceHub["06 在线语音包广场 (联网拉取/试听/下载)"]

    PCHome -->|"顶部 📅 切换计划"| Plans["2B 计划维度与科学推荐教程"]
    PCHome -->|"顶部 ⏰ 定时提醒"| PcNotify["2C 工具内早中晚推送"]
    PCHome -->|"点击音色标签"| VoiceSheet["底部半屏音色选择弹窗"]
    PCHome -->|"零基础教学按钮"| Tutorial["03 发力教学 (同源解剖图 3 Tab 动效)"]
    PCHome -->|"点击大圆环开始训练"| Gate{"耳机佩戴检测"}

    Gate -->|"未佩戴"| GateModal["门禁拦截弹窗 (实时监听)"]
    GateModal -->|"连上耳机自动解锁"| Train["04 训练执行页 (无音色切换)"]
    Gate -->|"已佩戴"| Train

    Train -->|"长按 1.2s 终止按钮"| StopConfirm["确认终止训练弹窗"]
    Train -->|"中途断开耳机"| PauseMask["自动暂停 + 高斯模糊静音遮罩"]
    Train -->|"训练完成"| RPE["练后 3 选 1 体感反馈弹窗"]
```

### 3.2 各页面原型图与交互逻辑

#### 01 · 生活助手首页（底座 Dashboard）
- **交互逻辑**：顶部标题为 `生活助手`，无底部多余提示语、无训练开始按钮；`今日概览` 支持脱敏切换，NAS 未配置时不展示同步状态；点击带 `🔒` 工具卡片触发 `BiometricPrompt` 解锁后进入对应工具；右上角 `⚙️` 进入系统设置。

<img src="./prototypes/screenshots/01_home_dashboard.png" alt="01 生活助手首页" width="260" />

---

#### 02 · PC 肌训练主页
- **交互逻辑**：「▶ 开始今日训练」大圆环占据核心版面，单手拇指舒适可触达；点击顶部 `📅 切换计划` 进入 **2B 计划与推荐教程**；点击 `⏰` 进入 **2C 工具内定时提醒**；点击 `🎙 御姐风 ▾` 弹出底部半屏音色选择窗；底部实时监听并显示有线/蓝牙耳机状态。

<img src="./prototypes/screenshots/02_pc_home.png" alt="02 PC 肌训练主页" width="260" />

---

#### 2B · 训练计划与科学推荐教程
- **交互逻辑**：横向切换 `零基础 / 7天激活 / 1个月挑战 / 长期巩固 / 自定义` 5 个维度 Tab 时，下方同步刷新该阶段的科学推荐教程与负荷参数；点击「✓ 设为当前训练计划」回写主页。

<img src="./prototypes/screenshots/02b_plans_tutorials.png" alt="2B 训练计划与推荐教程" width="260" />

---

#### 2C · 工具内早中晚定时提醒
- **交互逻辑**：仅归属本工具的早/中/晚及自定义提醒时间开关，底层采用系统原生 `AlarmManager`（`setExactAndAllowWhileIdle` / `setAlarmClock`）+ `BOOT_COMPLETED` / `TIME_SET` 广播自恢复 + `WorkManager` 兜底，零第三方推送 SDK。

<img src="./prototypes/screenshots/02c_pc_notify.png" alt="2C 工具内定时提醒" width="260" />

---

#### 03 · 零基础发力教学页
- **交互逻辑**：移除顶部计数控件；`1. 找准发力感`、`2. 防代偿自检`、`3. 呼吸配合` 三个 Tab 统一以 `anatomy_reference.jpg` 男性盆底矢状面解剖图为基准，分别叠加“PC 肌悬吊带提拉脉冲”、“腹臀松弛与中心微动孤立对比”、“腹压-盆底吸沉呼提联动”动效；底部支持「跟着动画试练 1 次 (5秒)」。

<img src="./prototypes/screenshots/03_force_tutorial.png" alt="03 零基础发力教学页" width="260" />

---

#### 04 · 训练执行页
- **交互逻辑**：**训练中禁止切换音色**（已移除音色入口）；上半区为渐变进度环 + `tnum` 等宽倒计时 + 呼吸波形；下半区为本组 10 次动作序列点阵、下一拍动作预告、实时收缩方向指示卡与防代偿纠偏提示；终止按钮需 **长按 1.2 秒**（带蓄力填充进度条）后才弹出「确认终止训练」弹窗。

<img src="./prototypes/screenshots/04_training_active.png" alt="04 训练执行页" width="260" />

---

#### 05 · 系统设置页
- **交互逻辑**：包含「深邃暗夜 / 极简浅色 / 跟随系统」及 4 种全局主题色实时换肤、vivo OriginOS 推送保活自检、系统语音包入口，以及 **配置保存后才激活生效** 的绿联 NAS WebDAV 备份与本地 ZIP 导出。

<img src="./prototypes/screenshots/05_sys_settings.png" alt="05 系统设置页" width="260" />

---

#### 06 · 系统在线语音包广场
- **交互逻辑**：支持点击右上角 `[🔄 刷新清单]` 联网拉取 `manifest.json` 展示可用自然风格语音包（御姐风、纯欲风、活力私教风、深夜助眠风），支持 3 秒在线试听、进度条下载缓存，以及从手机导入本地语音包 ZIP。

<img src="./prototypes/screenshots/06_voice_hub.png" alt="06 在线语音包广场" width="260" />

---

## 4. 首期工具深度规格：男士 PC 肌训练 (`feature-pc-trainer`)

### 4.1 耳机佩戴检测门禁（硬性要求）
- **启动前拦截**：点击开始训练时，调用 `AudioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)` 检查是否存在有线耳机（USB-C/3.5mm）或蓝牙耳机（A2DP/HFP/BLE Audio）。未佩戴则弹窗拦截并注册 `AudioDeviceCallback` 实时监听，**连上耳机瞬间自动解锁开始**。
- **训练中断连保护**：训练中检测到耳机断开时，**0ms 立即静音**、冻结计时器，背景应用 Android 12+ `RenderEffect.blur(12.dp)` 高斯模糊并弹出警示遮罩，防止外放社死。

### 4.2 零基础直白发力引导与 Lottie 动画规范
- **直白生理体感指引**：禁用“收紧盆底”等笼统说法，明确引导：“想象小便到一半突然强行憋住、切断尿流的那股劲；发力瞬间阴茎根部轻微向内抽动、睾丸微微上提、肛门同步收紧；小腹、臀大肌、大腿内侧必须完全松软，严禁憋气。”
- **Lottie 逐帧同步 (`airbnb/lottie-android`)**：解剖矢量动画严格按 `anatomy_reference.jpg` 结构制作，将状态机（`CONTRACT -> HOLD -> RELAX`）映射为归一化进度 `progress ∈ [0f, 1f]` 绑定 `LottieAnimation`，同步误差 < 100ms。
- **触觉震动节拍**：发力起始点 `VibrationEffect.createOneShot(45, 220)`（短促强震），放松起始点 `VibrationEffect.createOneShot(80, 90)`（轻柔长震）。

### 4.3 语音引导架构（参考抖音“PC香蕉先生”节奏）
- 将训练流程拆解为标准化原子语音事件（`准备`、`吸气`、`用力夹紧`、`保持住`、`3-2-1`、`彻底放松`、`完成`）+ `SoundPool` 节拍滴答声，通过 `Media3 (ExoPlayer)` 混音实现零延迟、自然真人感（无 AI 机械味）的节奏引导。

### 4.4 科学循序渐进训练计划与自适应
结合 Mayo Clinic、Cleveland Clinic 与盆底肌物理治疗（PFMT / Reverse Kegel）指南：
1. **零基础入门（Day 1–3）**：仰卧屈膝位，3s 慢收 / 3s 彻底放松 × 10 次；学习 **1:1 放松法则** 与 **逆向凯格尔** 吸气下沉。
2. **短期激活（7 天）**：仰卧过渡坐姿，5s 慢肌耐力 + 1s 快肌爆发交替，强化神经肌肉连接。
3. **1 个月挑战（30 天）**：坐姿/站姿抗重力进阶，包含 **阶梯组合（The Ladder：3 次快闪 + 1 次 5~7s 长憋）** 与 **腹压反射（The Knack）**。
4. **长期巩固（9 周+）**：站姿 10s 巅峰耐力 + **金字塔递增组（2s-4s-6s-8s-10s）**，练后必做 2 分钟深呼吸逆向放松。
5. **自定义节拍器 & 练后自适应**：自由编排秒数与组数；每次练后通过 3 选 1 体感反馈（太轻松 / 刚刚好 / 有点吃力）自动微调下次强度。

---

## 5. V1.0.0 验收标准 (Acceptance Criteria)

1. **底座扩展与归属**：首页标题为 `生活助手`，无训练按钮与多余提示语；新增空壳 `feature-demo` 注册到 `ToolRegistry` 后自动展示在首页网格。
2. **防误触与耳机门禁**：训练页不可切换音色，终止需长按 1.2s 后二次确认；无耳机禁止开始，中途断连 1 秒内静音模糊。
3. **主题、语音与 NAS**：全局主题色实时换肤生效；在线语音包广场支持联网刷新清单、试听与下载；NAS 仅在配置保存后激活同步功能。
4. **本地推送**：飞行模式下早/中/晚本地闹钟在锁屏 30 分钟后仍准时弹出脱敏通知（零三方 SDK）。
