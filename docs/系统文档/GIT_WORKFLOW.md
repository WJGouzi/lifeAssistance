# lifeAssistance — Git 仓库与路径规划 (`GIT_WORKFLOW.md`)

> **远程仓库**：`https://github.com/WJGouzi/lifeAssistance.git`
>
> **文档路径**：`/docs/系统文档/GIT_WORKFLOW.md`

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
│       └── PC肌训练/            # 工具 PRD、专题审核和工具截图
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
main        ──●──────────────────────────────────────●─────▶
              │ v1.0.0                               ▲ v1.1.0（计划）
              │                                      │
develop     ──●──●─────────────────────●─────────────●─────▶
                 │ V1.1.0 开发起点     ▲
                 │                     │
feat/*           └────●────●───────────┘
```

`main` 和 `develop` 共享 `v1.0.0` 封版提交，`develop` 随后进入 V1.1.0 开发。`feat/*`、`fix/*` 和 `docs/*` 从 `develop` 切出，验证后合回 `develop`。V1.1.0 联调通过后合入 `main` 并打标签。

### 3.2 分支职责

| 分支 | 用途 | 规则 |
| :--- | :--- | :--- |
| `main` | **稳定发布分支** | 始终保持可编译、可安装运行的状态；每次发版打 Tag（如 `v1.0.0`） |
| `develop` | **日常开发集成分支** | 新功能与修复合入此分支联调，测试通过后合并至 `main` |
| `feat/<module>-<desc>` | **功能开发分支** | 如 `feat/core-notify`、`feat/pc-trainer-3d` |
| `fix/<desc>` | **Bug 修复分支** | 如 `fix/headset-disconnect-pause` |
| `docs/<desc>` | **文档更新分支** | 如 `docs/prd-v1.0.0` |

---

## 4. Commit 提交规范

采用 **Conventional Commits** 格式：`<type>(<scope>): <subject>`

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
| V1.1.0 | 下一开发版本 | `develop` | 封版时创建 `v1.1.0` | `1.1.0` | `3` |

### 5.2 封版流程

1. 在 `develop` 核对 [Android 工程版本](../../app/build.gradle.kts)，更新版本记录，并验证调试构建、单元测试和 Release 构建。
2. 将验证通过的提交合入 `main`，在该提交上创建小写 `v` 前缀的附注标签，例如 `v1.0.0`，并推送 `main` 和标签。对应的签名 APK 可随 GitHub Releases 分发。
3. 将发布提交同步到 `develop`，单独提交下一版的 `versionName`，递增 `versionCode`，并推送 `develop`。

### 5.3 语音包资源发布

语音包 v5 清单和 ZIP 位于 [assets-src/voice-packs](../../assets-src/voice-packs)。更新清单时一并放置其引用的试听文件、压缩包和 APK 内置素材。应用当前优先读取 GitHub Raw 的 `main/assets-src/voice-packs/manifest.json`，jsDelivr 提供备用入口。
