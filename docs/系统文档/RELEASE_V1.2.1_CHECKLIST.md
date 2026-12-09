# V1.2.1 待合并清单

2026-12-09 盘点了主工作区和 3 个附加 Git 工作区。V1.2.1 的应用代码基线为 `develop` 的 `5299da6`，`versionName = 1.2.1`，`versionCode = 5`。

## 待合并

| 改动 | 来源分支与提交 | 已有验证与打包时的核对项 |
| --- | --- | --- |
| 正式版签名配置、独立 Debug 包名和桌面「测试版」图标 | `fix/android-signing-and-debug-icon` · `04a6646` | 原分支记录了 Android 15 模拟器覆盖迁移、两版共存、Release Lint 和单测通过。打包时复核两个 APK 的包名、版本和签名。真机旧包证书与覆盖迁移待验。 |
| PC 肌训练在其他应用取得音频焦点时继续计时和推进组次 | `fix/pc-training-background-video` · `9a2eb01` | 原分支记录了模拟器短暂及永久失焦、手动暂停和继续验证。集成后复测后台音视频、训练通知和后续提示。真机耳机与第三方应用混播待验。 |
| 补充签名 APK 覆盖安装与后台视频连续播放回归记录 | `fix/pc-training-background-video` · `fee9654` | 该提交补记了模拟器上的覆盖安装及超过 90 秒的视频播放回归。回归记录保存在 [PC 肌训练 PRD](../工具文档/PC肌训练/PRD.md#后台音频验证记录)。 |

三个待合并提交都在 `fix/pc-training-background-video` 的历史上，按 `04a6646` → `9a2eb01` → `fee9654` 排列。归集时优先将这个分支一次合入 `develop`，合并前重新核对它相对 `develop` 的提交范围。主工作区的 `f813a0d` 与 `9a2eb01` 补丁等价，计为同一项。

## 工作区盘点

| 来源 | 盘点时的 HEAD | 归集结论 |
| --- | --- | --- |
| 主工作区 · `fix/pc-training-background-audio` | `f813a0d` | 音频修复由 `9a2eb01` 纳入。盘点时另有本地 `AGENTS.md` 和项目交付技能文档编辑。 |
| Android 签名与 Debug 图标 · `fix/android-signing-and-debug-icon` | `04a6646` | 工作区干净。通过后台视频分支纳入。 |
| NAS Wi-Fi 状态 · `fix/nas-wifi-status` | `bec1583` | 工作区干净。该提交已在 `develop` 的历史中。 |
| PC 肌训练后台视频 · `fix/pc-training-background-video` | `fee9654` | 工作区干净。包含上表三个待合并提交。 |

## 出包验收

- [ ] 重新扫描分支及工作区，核对本版改动范围和最终构建提交。
- [ ] 运行 Debug 单测、Debug 与 Release 构建，以及签名改动对应的 Release Lint。
- [ ] 核对正式包 `com.wj.personalAssistance`、测试包 `com.wj.personalAssistance.debug` 的版本和签名。用同一构建提交的产物回归适用的覆盖安装或并存场景。
- [ ] 回归后台视频与多次音频焦点切换，核对训练计时、组次、通知、提示及手动暂停。
- [ ] 记录构建提交号、可安装 APK 路径、验证结果与真机待验项。
