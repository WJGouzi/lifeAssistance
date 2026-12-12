# PC 肌教案三维动画复用指南与提示词

在 Codex 或 Antigravity 中打开本仓库后，给出**部位、动作、想让用户看清的结构**，并引用本指南。已有模型可以直接给文件路径，可用截图指定材质、光线和机位。需要新部位时，可以让助手查找许可明确的分部位三维素材。

## 原版动画是怎么做的

1. **准备解剖网格。** 男性模型取自 BodyParts3D，女性盆底和器官取自 Female Pelvic Floor Visualiser。原版截取所需区域并简化网格，保留骨骼、器官和肌肉各自的顶点、三角面及部位标识。「找准发力感」把压缩模型数据内嵌进 HTML，「防代偿自检」和「呼吸配合」从本地 `technique-data.js` 加载数据。 [模型与动作来源](../../feature/feature-pc-trainer/src/main/assets/pelvic-floor/pelvic-floor-training.html#pelvic-floor-training) · [教案网格加载代码](../../feature/feature-pc-trainer/src/main/assets/pelvic-floor/technique.js)
2. **分层布光和着色。** Three.js 把每个部位建成独立网格，逐层设置颜色、粗糙度、透明度和绘制顺序。透明层需要一起核对深度写入和绘制顺序，免得骨骼或器官把目标肌肉挡住。PC 肌的质感来自冷色主光、偏紫的轮廓光、正交相机和浅青色肌肉高亮。复现某张截图时，连同材质、灯光和机位一起对照。 [「找准发力感」渲染代码](../../feature/feature-pc-trainer/src/main/assets/pelvic-floor/training.js)
3. **用动作阶段驱动网格。** 盆底肌示范用代码按「收提 → 保持 → 回落 → 放松」计算进度，按顶点权重产生局部变形，同时改变目标肌肉的颜色和自发光。位移和节奏作为教学示意。关节主导的动作可以用骨骼绑定驱动，并把显示的骨骼和肌肉对齐到同一套坐标，再按动作阶段同步。 [盆底形变代码](../../feature/feature-pc-trainer/src/main/assets/pelvic-floor/training.js) · [呼吸与防代偿形变代码](../../feature/feature-pc-trainer/src/main/assets/pelvic-floor/technique.js)
4. **在本地实时渲染。** 先用浏览器确认模型、动作和交互。接入 Android 时沿用项目内置 `vendor.js` 和 `WebViewAssetLoader`，把 HTML、脚本和网格一起放进本地资源。 [Android WebView 接入](../../feature/feature-pc-trainer/src/main/java/com/lifeassistance/feature/pctrainer/ui/PelvicFloorWebView.kt) · [三维交互规则](../../AGENTS.md#三维交互规则)

复用同一部位时，沿用原网格，按新教案改动作阶段、镜头和标注。换到新部位时，沿用渲染、交互和动画驱动方式，为新部位准备独立网格。以肩颈为例，MakeHuman 可以提供带骨骼绑定的人体外壳，医学分层展示还需要独立的肩胛骨、锁骨和目标肌肉网格。表面区域高亮可用来指出大致位置，单独展示肌肉需要对应的三维几何。 [BodyParts3D 素材归档](https://dbarchive.biosciencedbc.jp/en/bodyparts3d/download.html) · [BodyParts3D 许可](https://dbarchive.biosciencedbc.jp/en/bodyparts3d/lic.html)

人体外壳和解剖网格来自不同模型时，先在同一静止姿势核对正、侧、背三面的轮廓，再做骨骼绑定。跨关节的肌肉需要多个骨骼影响和连续的顶点权重。以肩部慢绕为例，颈背和肩带应各自驱动相邻部分。先查看完整动作的贴合情况，再调外壳透明度和肌肉高亮。 [肩颈网格配准与蒙皮实现](prototypes/shoulder-care-rig.js)

## 可直接发给 Codex 或 Antigravity

简短写法适合已经知道要展示什么时使用。

```text
按 docs/系统文档/3D_PROMPT_TEMPLATE.md 复用 PC 肌教案的三维动画方案。
我要做【部位】的【动作】，让用户看清【结构及它怎么动】。
画面参考【PC 肌原版／附图】。先交付可交互的浏览器 HTML 原型。
```

动作、素材或交互有明确要求时，复制下面的完整版。

```text
阅读 docs/系统文档/3D_PROMPT_TEMPLATE.md，参考 PC 肌教案的本地网格、Three.js 和动作驱动方式，制作以下教学动画。

教案与入口　【课名、用途、单项教案／跟练／小窗】
动作　【起始体位、动作方向、左右是否分开、保持与回位、循环或单次】
解剖层　【需要独立显示的骨骼、肌肉或器官；哪些随动作变形，哪些只作参照】
素材　【本地路径或来源；待选时查找许可清楚且按部位拆分的网格】
视觉　【PC 肌原版或参考截图；指定要沿用的背景、材质、灯光、机位和裁切】
交互　【是否允许拖动旋转、重置视角、播放与暂停；跟练是否随节拍和机位同步】

先盘点当前工作区能读取的素材，列出模型来源、可独立显示的结构和缺件。截图用于对齐画面，独立解剖结构用对应网格实现。对齐各网格的朝向、比例和位置，按动作阶段同步形变、姿势和高亮。缺件时先从可用来源查找，仍缺失就指出具体结构，并说明可先验证哪些画面和动作。

交付一个可操作的本地 HTML 原型，用原版资源或注明来源的网格。用截图或参考页面核对起始姿势、发力帧和回位帧。有外壳时，隐藏外壳后目标结构应能单独显示。支持暂停时，暂停保留当前帧，继续接上原进度。可旋转的页面遵循 AGENTS.md 的同向拖动、反向和复位规则。涉及新工具或较大功能迭代时，先交 PRD、截图和 HTML 原型，确认交互后接入 App。
```

## 示例 · 坐姿肩部慢绕

```text
按 docs/系统文档/3D_PROMPT_TEMPLATE.md 做「坐姿肩部慢绕」单项教案的 HTML 原型。
画面沿用附件里的深蓝灰背景、蓝灰人体外壳、青色轮廓光和偏侧面机位。坐姿下演示肩部向上、向后、回到自然位，头和手臂自然保持。肩胛骨、锁骨作为解剖参照，上斜方肌单独成网格并随阶段高亮。暂停保留当前姿势，允许拖动观察和重置视角。隐藏外壳后仍能查看目标肌肉。
已有肩颈原型时，查看 docs/系统文档/prototypes/index.html 引用的 shoulder-care-media/rig-data.js、shoulder-care-rig.js 和 shoulder-care-training.js，沿用材质、机位和骨骼动作。若当前工作区缺少这些文件，从保存原型的工作区读取。新增解剖层要与外壳和骨架对齐，并记录素材来源。
```

## 本地对照与验收

从仓库根目录运行 `python3 -m http.server --bind 127.0.0.1 8765`，然后在浏览器打开表中的地址。页面会从同一个本地服务加载模型和脚本。

| 对照内容 | 原版入口 |
| --- | --- |
| 找准发力感，比较男女模型、分层材质和收提循环 | [盆底训练动画](http://127.0.0.1:8765/feature/feature-pc-trainer/src/main/assets/pelvic-floor/pelvic-floor-training.html) |
| 防代偿自检，比较盆底、臀部和大腿的联动 | [防代偿动画](http://127.0.0.1:8765/feature/feature-pc-trainer/src/main/assets/pelvic-floor/compensation.html) |
| 呼吸配合，比较膈肌、下肋和盆底的联动 | [呼吸配合动画](http://127.0.0.1:8765/feature/feature-pc-trainer/src/main/assets/pelvic-floor/breathing.html) |

- 对照截图检查关键帧里的主体大小、机位、轮廓光和透明层。关闭外壳后，核对目标解剖结构的名称、形状、位置及与动作的对齐。
- 检查起始、发力、回位、循环接缝和暂停恢复。跟练入口同时核对动作进度和机位切换。
- 有旋转入口时，分别检查触摸和鼠标的四向拖动、连续反向和视角重置。支持越过顶部或底部的视图要检查翻转后左右拖动，有限位的视图要检查反向能立即离开限位。全屏、嵌入和小窗分别检查手势能送达模型，浮窗移动和模型旋转各走自己的手势区域。 [三维交互规则](../../AGENTS.md#三维交互规则)
