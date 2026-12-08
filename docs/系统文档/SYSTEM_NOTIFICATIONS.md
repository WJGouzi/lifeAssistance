# 系统通知与定时提醒

生活助手通过 Android 的系统闹钟触发本地提醒，再把通知交给系统通知栏。调度、通知发布、权限自检和诊断由 `core-notify` 统一维护，整条链路可离线运行。各工具负责提醒时间、启用条件及通知文案。PC 肌训练是目前使用这套能力的工具。当前 App 的提醒链路为纯本地实现，应用依赖中已移除友盟、vivo 厂商推送组件和极光 SDK。

## 系统设置与日常使用

| 设置 | 影响 |
| --- | --- |
| 通知权限 | 允许生活助手把通知发布到系统通知栏。Android 13 起由用户授权。 |
| 精确闹钟 | 允许系统在设定时间触发提醒。精确权限不可用时，应用使用可在闲置时执行的非精确定时，实际触发时间可能延后。 |
| vivo「允许后台耗电」 | 影响 App 留在后台时的运行。真机对照测试中，开启后的两条提醒都准时入栏。 |
| vivo「自启动」 | 允许系统在 App 进程已经退出时将其唤起。真机日志曾记录自启动未放行时跳过闹钟广播。 |
| 通知渠道、锁屏与铃声 | 系统通知设置及厂商规则决定锁屏显示、亮屏、响铃和震动。确认通知进入通知栏与确认响铃是独立的验证步骤。 |

「系统设置 → vivo OriginOS 推送保活自检」能自动查看通知、精确闹钟和 Android 电池优化状态。「自启动」和「允许后台耗电」卡片用灰点表示待确认，也能记录用户确认的状态。在 vivo 上，可在「设置 → 电池 → 后台耗电管理 → 生活助手」查看「允许后台耗电」，在系统设置中搜索「自启动」查看另一个开关。 [vivo 自启动与后台运行说明](https://kefu.vivo.com.cn/robot/imgmsgData/2616a9cd7cd64a5083a264d16e5767da/index_1.html)

Android 通知渠道 ID 为 `life_assistance_local_reminders_v2`，设备显示名称为「本地习惯定时提醒」。维护这一渠道的系统设置时，应保留与设备上已建立渠道一致的 ID。vivo 可能对未完成本地通知分类的渠道采用仅在下拉通知栏展示的规则。 [Android 通知渠道](https://developer.android.com/develop/ui/compose/notifications/channels) · [vivo 本地通知分类指南](https://dev.vivo.com.cn/documentCenter/doc/930)

## 调度与恢复

1. 工具保存用户选择的时间和启用状态。`LocalAlarmScheduler` 用稳定的 `requestCode` 登记、替换或取消闹钟。精确权限可用时采用 `AlarmManager.setAlarmClock()`，否则采用 `setAndAllowWhileIdle()`。 [Android 闹钟调度](https://developer.android.com/develop/background-work/services/alarms)
2. 到点后，系统把事件交给 `ReminderAlarmReceiver`。接收器检查该时段是否仍启用，登记次日提醒，并向 `ReminderDeliveryGuard` 读取当前可用的通知内容。关闭或取消的提醒会被跳过。工具尚未满足触发条件时，本次跳过，次日继续按启用状态判断。
3. 接收器检查通知权限和渠道状态，按请求编号、时刻及日期去重，再通过 `NotificationManager` 提交。`ReminderDiagnostics` 持久化闹钟登记及最近一次处理结果。`SUBMITTED` 表示应用已向系统提交，入栏、响铃和锁屏展示可按需分别核对。
4. App 启动、系统发出开机完成或应用更新事件、精确闹钟权限获准时，会根据用户配置重新登记提醒。在 Android 15 及以上，系统设置中的「强行停止」会清除已登记的闹钟触发，重新打开生活助手后恢复登记。 [Android 应用停止状态](https://developer.android.com/about/versions/15/behavior-changes-all?hl=zh-cn)

「系统设置 → 工具管理」中隐藏工具时，撤销该工具的定时提醒登记，保留原提醒标题、时刻和启用项。浏览态开关即时生效，编辑态以已保存的显示状态为准。恢复显示后从下一个有效时刻恢复登记。启动、重启和权限变化引发的重新登记也检查工具是否隐藏。提醒正在处理时，显示开关短暂锁定。已经过期且早于最近一次显示状态变更的提醒回调会被丢弃。PC 肌训练进行状态通知仍由训练服务管理。

## 工具接入

PC 肌训练的预置和自定义提醒在同一列表按时间从早到晚排列，都可独立开启、关闭、修改标题和时间或左滑删除。关闭会取消闹钟并保留提醒条目。新建自定义提醒默认为开启。用户填写的标题会在普通通知中使用，开启隐私模式时仍显示中性文案。

| 归属 | 接口与职责 |
| --- | --- |
| 系统通知模块 `core-notify` | `LocalAlarmScheduler` 和系统接收器负责闹钟登记、触发、去重、通知发布及诊断。 |
| 工具模块 `feature-*` | 管理时间与开关、分配稳定且跨工具唯一的 `requestCode`，定义发送条件和文案，并提供 `rescheduleAllReminders()` 所需的信息。 |
| 系统隐私设置 | 工具按用户的隐私模式选择普通或中性文案，避免锁屏暴露不必要的内容。 |

当前 Hilt 图绑定了一个 `ReminderDeliveryGuard`，实现是 `PcTrainerReminderCoordinator`。接入第二个提醒工具时，应使用一个按请求编号分派的统一实现，并由它调用各工具的重调度逻辑。工具界面和文案见 [PC 肌训练提醒](../工具文档/PC肌训练/PRD.md#训练定时提醒) 和 [本地通知文案审核规范](./PUSH_COPY_OPS_REVIEW.md)。

## PC 肌训练进行状态通知

开始训练后，媒体播放前台服务 `PcTrainingService` 使用独立渠道 `pc_training_playback`（「训练进行状态」）。通知静默、采用锁屏保密级，正文显示「训练进行中 · 点按返回」或「训练已暂停 · 点按返回」。收起训练、浏览其他工具或手动暂停时，状态通知随同一场训练保留。点通知打开该场训练的执行页。

播放服务结束时移除状态通知。课表完成后的待打卡入口显示在 App 内的训练卡片、浮窗或执行页。真机验收时分别检查进行中、暂停和耳机断开时的状态文案、点按返回同一会话，以及完成和终止后移除通知。 [服务实现](../../feature/feature-pc-trainer/src/main/java/com/lifeassistance/feature/pctrainer/training/PcTrainingService.kt) · [App 内收起训练](../工具文档/PC肌训练/PRD.md#app-内收起训练)

## 验证与排查

2026-12-07 在 vivo V2419A（Android 16）验证了下列 App 本地通知场景。对照依据是该本地渠道在系统里的入栏时间。

| 场景 | 真机结果 |
| --- | --- |
| App 在后台、熄屏、系统智能控制后台耗电 | 21:41 和 21:42 的闹钟准时入队。系统冻结了 App，回到前台后两条才进入通知栏。 |
| App 在后台、开启「允许后台耗电」 | 21:48、21:49 两条均在到点后不到 0.1 秒入栏。 |
| 进程退出、自启动关闭 | 21:52、21:53 两条均被系统以 `skip for auto start` 跳过。 |
| 进程退出、开启「自启动」和「允许后台耗电」 | 21:56、21:57 均由闹钟唤起进程，两条在半秒内入栏。 |
| 从最近任务手动划掉、开启上述两项设置 | 22:02 由系统重新启动进程，22:02、22:03 两条均在半秒内入栏。中途保持熄屏且没有手动打开 App。 |

移除云推送 SDK 后的调试 APK 已在 Android 15 模拟器复测。开启飞行模式、熄屏且 App 在后台时，22:23 的提醒在到点后约 0.17 秒进入了本地通知渠道。

过夜待机、重启恢复、铃声及锁屏亮屏列为独立验收项。过夜测试使用已登记的次日时刻，睡前断开 USB 与充电器并锁屏静置。到点后先查看锁屏或通知栏，再打开 App。记录预定时间及实际入栏时间。 [Android 待机模式测试](https://developer.android.com/training/monitoring-device-state/doze-standby)

排查时依次核对以下信息。

1. 系统闹钟列表有没有目标时间，登记是精确还是非精确。可使用 `adb shell dumpsys alarm` 核对。
2. 闹钟到点后，应用是否收到事件。可结合 `ReminderDelivery` 日志和 `adb shell dumpsys activity broadcasts history`，查看广播被延后、拦截还是已经交给接收器。
3. 接收器的结果是 `SUBMITTED`、`DISABLED`、`NO_CONTENT`、`DUPLICATE`、通知权限受限、渠道受限或出错。系统入栏可用通知栏或 `adb shell dumpsys notification` 核对。若已入栏但锁屏未显示，检查该应用的锁屏权限和通知渠道设置。
