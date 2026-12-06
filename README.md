# lifeAssistance（生活助手）

面向个人日常使用的可扩展 Android 原生工具箱，采用 **「统一底座 + 插件化工具模块」** 架构。

- **技术栈**：Kotlin · Jetpack Compose · Material 3 · Hilt · Room · DataStore · Media3
- **目标平台**：Android（`minSdk 28` / `targetSdk 35`，基准适配 vivo X200 Pro mini 6.31" 120Hz OriginOS 5）
- **核心文档**：
  - [产品需求文档 `docs/PRD_V1.0.0.md`](./docs/PRD_V1.0.0.md)
  - [Git 仓库与分支规范 `docs/GIT_WORKFLOW.md`](./docs/GIT_WORKFLOW.md)
  - [高保真交互原型 `docs/prototypes/index.html`](./docs/prototypes/index.html)

## 模块结构

```text
lifeAssistance/
├── app/                         # 壳工程：首页 Dashboard、导航、系统设置、在线语音包广场
├── core/
│   ├── core-ui/                 # Material 3 主题换肤（暗夜/浅色/跟随系统 + 多主题色）、基础组件
│   ├── core-tool-api/           # 插件注册协议（ToolPlugin、ToolRegistry、BackupContributor）
│   ├── core-audio/              # 耳机佩戴检测门禁、音频会话与语音包管理接口
│   ├── core-notify/             # 纯本地精准定时推送（AlarmManager + BootReceiver）与 OriginOS 保活自检
│   ├── core-security/           # 工具级生物识别锁（BiometricPrompt）、通知文案脱敏
│   └── core-backup/             # 本地 JSON/ZIP 导出导入 & 绿联 NAS WebDAV 同步（默认隐藏，配置后激活）
└── feature/
    └── feature-pc-trainer/      # V1.0.0 首期工具：男士 PC 肌训练
```

## 本地构建

```bash
export JAVA_HOME=/Users/wangjun/Library/Java/JavaVirtualMachines/corretto-17.0.18/Contents/Home
./gradlew assembleDebug
```
