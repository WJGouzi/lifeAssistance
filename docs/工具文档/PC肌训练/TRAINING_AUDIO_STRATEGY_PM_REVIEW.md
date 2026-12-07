# PC 肌训练音频调度和动作口令审核稿

更新于 2026-12-08。适用于训练执行页，产品听感及设备实测保留在审核清单。[语音角色脚本](./VOICE_PERSONA_SCRIPTS_PM_REVIEW.md) · [训练执行代码](../../../feature/feature-pc-trainer/src/main/java/com/lifeassistance/feature/pctrainer/ui/PcTrainingActiveScreen.kt) · [播放代码](../../../core/core-audio/src/main/java/com/lifeassistance/core/audio/VoicePreviewPlayer.kt)

## 阶段和优先级

| 优先级 | 现有实现 |
| --- | --- |
| P0 节拍提示音 | 阶段切换立即提交给 `AudioTrack`。收缩音 880 Hz / 80 ms，放松音 523.25 Hz / 95 ms，倒计时 659.25 Hz / 60 ms，组休与完成和弦 587.33 → 880 Hz / 140 ms。主训练使用声音提示，教学试练有独立的振动反馈。 |
| P1 动作口令 | 快收、快放、倒计时设置 55 ms 接入延迟，常规收缩与放松设置 75 ms，组休与完成设置 120 ms。上一句仍在播放时，先约 100 ms 淡出，实际接入可随之延后。 |
| P2 指导语音 | 在核心口令后等待。常规等待间隔 260 ms，阶段剩余需容纳实际音频时长及 600 ms 余量。组休尾声的 `rest_ready` 使用 150 ms 间隔和 450 ms 余量。素材时长不可读或剩余时间不足时跳过。 |

开场先播放 `session_start`，留 350 ms 间隔后进入 3、2、1，每拍 1 秒。如果首个动作是爆发训练，倒计时后先播放 `burst_intro`，留 300 ms 再开始。计时由 `SystemClock.elapsedRealtime()` 推进。耳机断开、终止和离开页面时使用对应的停止或清理路径。

## 动作和语音对应

| 动作或阶段 | 核心提示 | 可选语音 |
| --- | --- | --- |
| 慢速耐力、阶梯、金字塔收缩 | 常规轮换 `contract`、`contract_2`、`contract_3`。长耐力（≥15 秒）的起始拍可用 `long_hold_start`。 | 收缩 ≥6 秒时在中段判断。根据课表进度、长耐力组次和间隔，选择 `hold_early_1/2` 或 `hold_late_1/2`。 |
| 慢速耐力、阶梯、金字塔放松 | 先轮换 `relax`、`relax_2`、`relax_3`。 | 在首组第 3 次放松、动作过半或末次前的指定条件下择一安排 `anti_comp` 变体、`halfway` 或 `last_rep`，按剩余时间校验。 |
| 爆发训练 | 动作前可播放 `burst_intro`，执行时收缩用 `quick_contract`「快收」，放松用 `relax_short`。 | 依靠短口令推进节拍。v5 包内含 `quick_contract_2` 备选素材。 |
| 逆向凯格尔 | 准备阶段只播放轻提示音，界面显示「轻吸准备」。舒展阶段用 `relax_2` 或 `relax_3`。 | 第 1 或第 3 次舒展时可按预算追加 `anti_comp_2`。 |
| 组间休息 | 和弦加 `rest` 或 `rest_2`。切换到下一个爆发动作时，20 秒动作间休息的开场用 `burst_intro`。 | 休息时长至少 15 秒、剩余不超过 62% 且多于 7 秒时判断，优先首次 `force_location`，后续用 `rest_chat_1/2`。尾声剩余 1.5–4.5 秒时尝试 `rest_ready`。 |
| 完成 | 和弦及 `complete`，同时展示体感反馈。 | 提交体感后保存打卡。 |

## 审核清单

- [ ] 在耳机上听取提示音和人声衔接，验证倒计时、快收、快放和逆向放松。
- [ ] 使用短放松和长组休两类课表验证时长预算，核对首个可用的发力讲解和组休尾声。
- [ ] 验证连续试听只播放当前选择，训练中耳机断开后计时和语音停住，重新连接后继续。

2026-12-07 的产品审核稿记录了分级方案和口令设计。当前时序以代码中的实际参数为准。
