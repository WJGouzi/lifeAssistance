# lifeAssistance — Git 仓库与路径规划 (`GIT_WORKFLOW.md`)

> **远程仓库**：`https://github.com/WJGouzi/lifeAssistance.git`  
> **文档路径**：`/docs/GIT_WORKFLOW.md`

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
├── docs/                       # 所有 PRD、架构设计、Git 规范等文档统一存放于此
│   ├── PRD_V1.0.0.md
│   └── GIT_WORKFLOW.md
├── assets-src/                 # （可选）Lottie 源文件、语音包打包脚本及清单模板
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

适合个人独立开发与持续迭代的轻量分支模型：

| 分支 | 用途 | 规则 |
| :--- | :--- | :--- |
| `main` | **稳定发布分支** | 始终保持可编译、可安装运行的状态；每次发版打 Tag（如 `v1.0.0`） |
| `develop` | **日常开发集成分支** | 新功能与修复合入此分支联调，测试通过后合并至 `main` |
| `feat/<module>-<desc>` | **功能开发分支** | 如 `feat/core-notify`、`feat/pc-trainer-lottie` |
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

## 5. V1.0.0 版本发布与资源托管路径

1. **源码与文档归档**：
   - `V1.0.0` 开发完成后，合并 `develop` -> `main`，并创建 Annotated Tag：`v1.0.0`。
2. **GitHub Releases 产物**：
   - 上传 `lifeAssistance-v1.0.0-release.apk` 供手机直接安装。
   - **语音包静态清单与资源托管**：可在仓库的 `Release` 附件（或单独的 `voice-packs` Tag / 绿联 NAS）托管自然风格语音包压缩包（如 `voice-yujie-v1.zip`、`voice-chunyu-v1.zip`）及 `manifest.json`，App 内按清单拉取试听与下载。
