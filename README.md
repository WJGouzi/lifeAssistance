# lifeAssistance（生活助手）

内置 PC 肌、每日简报、肩颈保健与知序，支持角色与工具管理、主题、隐私、提醒和备份。

- 稳定版本 · V1.2.3（Git 标签 `v1.2.3`）
- 开发版本 · V1.2.3.1（`develop`）
- 技术栈 · Kotlin、Jetpack Compose、Material 3、Hilt、DataStore、Media3、Android WebView
- Android · 最低 API 28，编译和目标 API 35。基准机型为 vivo X200 Pro mini
- 应用包名 · 正式版 `com.wj.personalAssistance`，测试版 `com.wj.personalAssistance.debug`

## 文档

- [版本记录与 Git 工作流](./docs/系统文档/Git工作流与版本记录.md)
- [文档总目录](./docs/README.md)
- [生活助手系统 PRD](./docs/系统文档/PRD_V1.0.0.md)
- [PC 肌训练工具 PRD](./docs/工具文档/PC肌训练/PRD.md)
- [每日简报工具 PRD](./docs/工具文档/每日简报/PRD.md)
- [肩颈保健工具 PRD](./docs/工具文档/肩颈保健/PRD.md)
- [知序工具 PRD](./docs/工具文档/知序知识库/PRD.md)
- [交互式 HTML 原型](./docs/系统文档/prototypes/index.html)

V1.1.0 的 PC 肌训练支持 App 内收起。训练继续时，可从首页训练卡或其他工具页右下角的浮窗暂停、继续和展开。浏览器原型的手机预览上方提供「模拟滑出视野」。 [训练收起交互](./docs/工具文档/PC肌训练/PRD.md#app-内收起训练)

V1.2.0 在系统设置中提供工具管理和关于页。工具管理支持首页显示、排序和图标设置，编辑离页前可选择保存或放弃修改。隐藏会暂停该工具的定时推送。关于页提供版本、简介和开源技术清单。首页通过 Wi-Fi 检测已配置的 NAS 目录是否可达。 [系统 PRD](./docs/系统文档/PRD_V1.0.0.md) · [NAS 备份](./docs/系统文档/本地导出与NAS备份.md)

V1.2.1 新增「肩颈保健」三维解剖跟练工具与系统设置「角色」配置，优化 PC 肌训练后台音频保活、进度提醒文案与 3D 盆底肌高亮视觉，修复每日简报 WebView 布局并调整更新提示文案，同时完善正式版签名与独立测试版并存构建。 [肩颈保健 PRD](./docs/工具文档/肩颈保健/PRD.md) · [版本记录](./docs/系统文档/Git工作流与版本记录.md#v121-迭代记录)

V1.2.2 优化训练与提醒交互并规范中文文档命名：肩颈训练执行中拦截系统返回手势防误退，PC 肌与肩颈定时提醒顶栏右上角新增周期选择（每天 / 工作日 / 自定义星期），精简提醒页底部提示语，并将仓库非 PRD 文档统一为中文命名。 [版本记录](./docs/系统文档/Git工作流与版本记录.md#v122-迭代记录)

V1.2.2.1 增强肩颈保健三维解剖教学动画与角色体验：提升躯体立体不透明度并保留目标肌群透视窗，放大九项动作示范幅度与末端停顿，新增三维运动轨迹方向箭头与呼吸节律肌群高亮，将全部受训部位校准至画布中心配合发力推近对焦；更新陪伴角色「许宁」为沉稳知性语音，并校准「林舒」头像人脸正中对齐。 [版本记录](./docs/系统文档/Git工作流与版本记录.md#v1221-迭代记录)

V1.2.2.2 新增「知序」工具模块（`feature-knowledge-base`）并配套 Mac 网关与常驻运维改造：提供「问答快搜 / 库目录 / 待核查」三页签，采用 Gemini 风格胶囊单输入、左侧抽屉对话历史（保留未发送草稿并接入系统 NAS 备份）、两级目录浏览与可搜索分类选择器、剪贴板链接元数据预检导入与系统分享「存入知序」，并支持 Wi-Fi 内网直连优先与 `https://kb.wjlhm.top` 公网隧道无感兜底。 [知序 PRD](./docs/工具文档/知序知识库/PRD.md) · [版本记录](./docs/系统文档/Git工作流与版本记录.md#v1222-迭代记录)

V1.2.3 优化每日简报与知序使用体验并固化 Git Flow 封版规范：移除每日简报主页面原生顶栏与工具名称，保留系统安全区使 WebView 全屏铺开（站外文章二级页顶栏与系统返回键逻辑不变）；知序历史抽屉按当前模式隔离展示；并固化 `main`/`develop` 分支基线与封版路径图同步规范。 [每日简报 PRD](./docs/工具文档/每日简报/PRD.md) · [版本记录](./docs/系统文档/Git工作流与版本记录.md#v123-迭代记录)

V1.2.3.1 开发中。PC 肌训练、肩颈保健和 App 内简报共用五行时分滚轮。简报页头显示对应早晚报已保存的计划时刻。Mac 核验当期线上归档后，手机联网检查并发出[简报完成通知](./docs/工具文档/每日简报/PRD.md#组装完成通知)。 [全局时间选择器](./docs/系统文档/PRD_V1.0.0.md#全局时间选择器) · [实测截图与原型对照](./docs/系统文档/prototypes/时间选择对照.html)

## 模块结构

| 模块 | 职责 |
| --- | --- |
| `app` | 应用壳、首页、系统设置、角色设置、工具布局、关于页、语音包管理、导航和跨页面训练浮窗 |
| `core-ui` / `core-tool-api` | 全局主题、角色和性别偏好、时分滚轮等公共界面组件、工具注册、可见状态与任务协调、备份协议 |
| `core-audio` / `core-security` | 耳机状态、节拍提示音与语音包，生物识别和隐私偏好 |
| `core-notify` / `core-backup` | Android 本地定时通知，本地 JSON 导出和手动 NAS WebDAV 备份 |
| `feature-pc-trainer` | 训练计划和打卡、3D 教学、训练会话与播放服务、工具提醒 |
| `feature-daily-briefing` | 每日简报阅读、归档浏览、站外文章二级阅读页、早晚报选时、页头同步、发布检查与本地通知 |
| `feature-shoulder-care` | 肩颈保健三维解剖跟练、九项教案、保养手册与定时提醒（V1.2.1） |
| `feature-knowledge-base` | 知序问答快搜、抽屉历史与 NAS 备份、两级目录、剪贴板/系统分享入库、Wiki 阅读编辑与内网优先选线（V1.2.2.2） |

## 本地构建

macOS 上使用 JDK 17、Python 3 和 Android SDK 35。开发前运行 `python3 scripts/交付检查.py 基线`。正式打包先运行 `python3 scripts/交付检查.py 盘点`，再按[交付流程](./.agents/skills/tool-delivery-workflow/SKILL.md#跨工作区归集与打包)在干净的 `develop` 构建和验收。

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
./gradlew :app:assembleDebug
```

真机调试只安装 `app/build/outputs/apk/debug/app-debug.apk`。安装前核对包名为 `com.wj.personalAssistance.debug` 且 APK 可调试。桌面显示「生活助手测试版」，与正式版共存。 [真机调试步骤](./docs/系统文档/Git工作流与版本记录.md#56-真机调试) · [签名与覆盖安装](./docs/系统文档/Git工作流与版本记录.md#54-签名与覆盖安装)

从仓库根目录运行 `python3 -m http.server 8765` 后，可通过浏览器打开原型，使用仓库内的 3D 和试听资源。 [原型使用说明](./docs/系统文档/PRD_V1.0.0.md#原型与验收)
