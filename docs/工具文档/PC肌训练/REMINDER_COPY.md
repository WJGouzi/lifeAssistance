# PC 肌训练提醒文案

工具 ID 为 `pc_trainer`。文案审核状态为待审核。预置与自定义提醒共用同一列表，可各自编辑、关闭或删除。隐私开启时使用「生活助手」，隐私关闭时优先显示用户保存的标题。测试版在标题前加「测试版 · 」。下表列出正式版的默认标题。

[工具 PRD](./PRD.md) · [系统通知规则](../../系统文档/SYSTEM_NOTIFICATIONS.md) · [运营审核规范](../../系统文档/PUSH_COPY_OPS_REVIEW.md)

下表用于用户设置的定时提醒。开练后供用户返回同一场训练的通知由播放服务发布，使用「训练进行状态」渠道和通用状态文案。 [训练进行状态通知](../../系统文档/SYSTEM_NOTIFICATIONS.md#pc-肌训练进行状态通知)

- **代码实现位置**：`feature/feature-pc-trainer/src/main/java/com/lifeassistance/feature/pctrainer/data/PcTrainerReminderCoordinator.kt`
- **触发前置条件**：仅当用户启用与系统性别一致的计划且提醒条目已启用时通知。系统性别未设置、已保存计划与系统性别不符或尚未确认旧通用计划时，静默跳过。
- **动态变量说明**：
  - `{planName}`：用户当前选中的训练计划名称（如「男性 · 零基础入门」「女性 · 14天激活计划」）
  - `{completedDays}/{totalDays}`：当前应用内的计划已打卡天数和计划总天数，与训练主页一致。

| 场景 ID | 触发时机 | 隐私模式标题（默认） | 隐私模式正文（锁屏防社死） | 常规模式标题 | 常规模式正文（定制激励） | 运营审核状态 | 备注 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `pc_morning` | 早间预置（默认 08:00，支持修改） | 生活助手 | 早安，今日晨间节奏打卡时间到了 | PC 肌训练 · 早间唤醒 | 「{planName}」已打卡 {completedDays}/{totalDays} 天，先来一组晨间仰卧激活 | 待审核 | 对应 `CODE_MORNING = 1001` |
| `pc_noon` | 午间预置（默认 12:30，支持修改） | 生活助手 | 午间小憩片刻，花几分钟完成今日习惯 | PC 肌训练 · 午间训练 | 「{planName}」已打卡 {completedDays}/{totalDays} 天，坐姿即可轻松完成午间训练 | 待审核 | 对应 `CODE_NOON = 1002` |
| `pc_night` | 晚间预置（默认 22:00，支持修改） | 生活助手 | 睡前放松时刻，完成今日最后一组习惯打卡 | PC 肌训练 · 晚间耐力 | 「{planName}」已打卡 {completedDays}/{totalDays} 天，睡前巩固耐力并做好逆向放松 | 待审核 | 对应 `CODE_NIGHT = 1003` |
| `pc_custom` | 用户自定义任意时间点 | 生活助手 | 你预约的今日习惯打卡时间到了 | PC 肌训练 · 定时提醒 | 「{planName}」已打卡 {completedDays}/{totalDays} 天，预约的训练时间到了 | 待审核 | 对应 `CODE_CUSTOM_BASE + h*60 + m` |
