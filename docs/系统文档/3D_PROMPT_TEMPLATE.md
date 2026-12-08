# 三维交互 AI 提示词模板

在生活助手项目中新增三维演示时，复制下面的提示词并替换【】中的内容。把模型文件或素材路径一并提供给 AI。需要沿用特定视觉效果时，可以附上参考截图。

## 可复制的提示词

```text
参考本项目 PC 肌训练的三维查看器，做一个【展示对象】的交互演示，放在【页面或小窗】。使用我提供的【模型文件或素材】。先实现【部件 A 怎么动、部件 B 怎么动、是否循环】，再添加【标注或高亮】。沿用现有的 Three.js 渲染和 WebView 本地加载方式。遵守仓库的三维交互规则，鼠标和触摸上下左右拖动时，模型跟着手势转，拖动中换向也要跟上，并提供重置视角。先在浏览器做出可操作的预览，验证后再接入 App。
```

[三维交互规则](../../AGENTS.md#三维交互规则) · [现有渲染与交互代码](../../feature/feature-pc-trainer/src/main/assets/pelvic-floor/training.js) · [Android WebView 接入](../../feature/feature-pc-trainer/src/main/java/com/lifeassistance/feature/pctrainer/ui/PelvicFloorWebView.kt)
