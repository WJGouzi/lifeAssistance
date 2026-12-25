# 情感参考音频槽位（可选）

将 **5–15 秒、无背景音乐、干净单人女声** 的情感参考音频放到本目录后，运行 `generate_flirt_packs.py --engine indextts2` 会自动优先使用该文件控制情绪、气声、语速和贴耳感，而音色仍由 `scripts_flirt_v6.json` 中的 `speakerRef` 锁定。

| 文件名 | 对应语音包 | 音色参考（自动只读） |
| --- | --- | --- |
| `emo_xu_ning.wav` | `xu_ning_flirt_v6`（许宁） | `feature/feature-shoulder-care/.../xu_greeting.mp3`（**只读，不修改肩颈模块**） |
| `emo_yujie.wav` | `yujie_flirt_v6` | `packs/yujie_v5/preview.mp3` |
| `emo_chunyu.wav` | `chunyu_flirt_v6` | `packs/chunyu_v5/preview.mp3` |
| `emo_sichuan.wav` | `sichuan_sweet_flirt_v6` | `packs/sichuan_sweet_v5/preview.mp3` |
| `emo_energetic.wav` | `energetic_f_flirt_v6` | `packs/energetic_f_v5/preview.mp3` |
| `emo_midnight.wav` | `midnight_flirt_v6` | `packs/midnight_v5/preview.mp3` |
| `emo_taiwan.wav` | `taiwan_soft_flirt_v6` | `packs/taiwan_soft_v5/preview.mp3` |
| `emo_shaanxi.wav` | `shaanxi_warm_flirt_v6` | `packs/shaanxi_warm_v5/preview.mp3` |

若某个文件暂未放置，脚本会自动回退使用 `scripts_flirt_v6.json` 里配置的 `emoText` + `emoAlpha` 内置情感描述。
