# 本地导出与 NAS 备份

## 配置与使用

1. 在「生活助手 → 系统设置 → 绿联 NAS WebDAV 备份」填写 WebDAV 目录，账号与密码另填。
2. 点「验证并保存 NAS 配置」。目录验证通过后，页面显示「已连接」、已保存目录、「立即备份」和「编辑连接」。
3. 点「立即备份」上传已接入备份的工具数据。界面在发布成功后更新上次成功备份时间。编辑并保存另一份连接配置后，该连接从「尚未备份」开始显示。
4. 点「导出本地备份 JSON」可通过 Android 文件选择器保存整份 JSON，「导入恢复备份」支持从本地或 NAS 恢复已接入工具的持久化数据。当前 App 提供本地导出导入与 NAS 上传恢复能力。

## 今日概览连接状态

已保存 NAS 配置时，进入首页、从后台返回首页或停留在首页时 Wi-Fi 连接发生变化，今日概览会检测 WebDAV 目录。检测请求只查询配置的目录，域名解析和连接都走 Wi-Fi。没有 Wi-Fi 时，角标置灰并显示「仅 Wi-Fi 下检测」。目录验证成功时用亮色显示 NAS，检测失败或超时时置灰并显示「NAS 不可达」。

## NAS 目录与文件

每个工具保留一组固定名称的最新备份。

```text
<配置的 WebDAV 目录>/
└── 生活助手/
    ├── PC肌训练/
    │   ├── backup.json
    │   └── backup.md
    └── 知序问答/
        ├── backup.json
        └── backup.md
```

| 文件 | 内容 |
| --- | --- |
| `backup.json` | 导出封装包含 `schemaVersion`、`exportedAtEpochMs`、`exportedAt` 和工具数据 `payloads`。NAS 文件中 `exportedAt` 采用带时区偏移的 ISO 时间。 |
| `backup.md` | 可直接阅读的工具摘要。文件开头记录备份时间，精确到秒并包含时区偏移。 |

- **PC 肌训练**（`PC肌训练/`）：保存当前计划和开始日期、完成日期、训练参数与体感调整、预置及自定义提醒时间、标题与开关，以及预置删除状态。
- **知序问答**（`知序问答/`）：由 [KnowledgeBaseBackupContributor.kt](../../feature/feature-knowledge-base/src/main/java/com/lifeassistance/feature/knowledgebase/KnowledgeBaseBackupContributor.kt) 接入（`key = "knowledge_base"`、`backupFolderName = "知序问答"`），保存「知序」多轮问答会话、提问内容、AI 回答、参考依据 `[n]`、范围分类、更新时间与未发送输入框草稿，并支持导出与导入恢复；Mac 端 PostgreSQL 与向量库冷/热备由 `knowledgeBase` 后台定时任务备份至 NAS 独立目录，与移动端对话记录备份互补。

设备连接凭证、主题、性别、角色、隐私偏好、语音配置和音频资源在备份范围之外。

首页卡片与 3D 浮窗展示训练服务的实时进度。备份读取已保存的计划和打卡，完成课表并提交体感后，本次打卡与节拍调整才会写入后续备份。 [收起训练与打卡](../工具文档/PC肌训练/PRD.md#app-内收起训练)

## 覆盖与故障处理

备份使用 WebDAV 目录锁。系统先上传临时文件并保存被替换文件的副本，再发布 `backup.json` 与 `backup.md`。写入或发布失败时会尝试恢复上一组，并保留界面上的上次成功时间。两份文件发布成功后，才尝试清理本工具目录内可识别的旧时间戳备份和临时文件。如果清理失败，界面提示备份成功且部分旧文件仍在。

- 连接验证使用 `PROPFIND`。实际写入还需要目录访问、创建、锁定、上传、复制、移动和删除能力。
- 历史时间戳文件可能使用半角或全角冒号。识别与清理限于当前工具目录内匹配旧命名的文件。
- 上次成功时间变化后，可在 NAS 中打开两份文件，比较工具数据和文件内的时间。出现失败提示时，先核对两份文件再重试。

共享流程由 [BackupManager.kt](../../core/core-backup/src/main/java/com/lifeassistance/core/backup/BackupManager.kt) 与 [NasConfigRepository.kt](../../core/core-backup/src/main/java/com/lifeassistance/core/backup/NasConfigRepository.kt) 实现。新工具通过 `BackupContributor` 提供唯一键、目录名、JSON 和 Markdown 摘要。

## 验证记录

2026-12-08 在绿联 NAS 确认工具目录内只保留 `backup.json` 和 `backup.md`，两份文件对应同一次备份。覆盖失败后的回滚也已验证。

2026-12-08 在 Android 15 模拟器使用测试 WebDAV 服务验证今日概览状态。未配置时隐藏角标。使用 Wi-Fi 时可识别目录可达及 HTTP 503。切到移动网络并返回首页后，服务端请求数不变。重新连接 Wi-Fi 后恢复检测。
