package com.lifeassistance.feature.dietguide

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 权威营养来源、预置选项、9 大常识类别（每类 3 条）及纯非 AI 本地营养规则引擎。
 */
object DietGuideCatalog {
    const val MAX_CUSTOM_LABEL_LEN = 8
    const val COOLDOWN_DAYS = 3L

    val SOURCES: Map<Int, DietSourceCitation> = mapOf(
        1 to DietSourceCitation(
            id = 1,
            org = "中国营养学会",
            year = "2022",
            title = "《中国居民膳食指南（2022）》",
            summary = "倡导食物多样、谷类为主、多吃蔬果奶类大豆、适量吃鱼禽蛋瘦肉、少盐少油控糖限酒。",
            url = "http://dg.cnsoc.org/",
        ),
        2 to DietSourceCitation(
            id = 2,
            org = "中国疾病预防控制中心营养与健康所",
            year = "2018",
            title = "《中国食物成分表（标准版）》第 6 版",
            summary = "提供常见食物能量、蛋白质、脂肪、钠及嘌呤等营养素参考值，用于本地规则筛选分级。",
            url = "https://www.chinanutri.cn/",
        ),
        3 to DietSourceCitation(
            id = 3,
            org = "国家卫生健康委员会办公厅",
            year = "2024",
            title = "《成人高尿酸血症与痛风食养指南（2024 年版）》",
            summary = "建议限制高嘌呤内脏、浓肉汤及部分贝类，鼓励多饮水、蔬果和低脂奶，肉类烹饪可焯水减嘌呤。",
            url = "http://www.nhc.gov.cn/",
        ),
        4 to DietSourceCitation(
            id = 4,
            org = "国家卫生健康委员会办公厅",
            year = "2024",
            title = "《成人肥胖食养指南（2024 年版）》",
            summary = "推荐控制总能量摄入、增加全谷物与深色蔬菜比例，合理安排一日三餐并减少油炸与精制糖。",
            url = "http://www.nhc.gov.cn/",
        ),
        5 to DietSourceCitation(
            id = 5,
            org = "国家卫生健康委员会 / 中华医学会肝病学分会相关规范",
            year = "2024",
            title = "非酒精性脂肪性肝病 / 脂肪肝饮食管理建议",
            summary = "强调戒酒、限制果糖/含糖饮料与饱和脂肪，控制体重并保证充足膳食纤维和优质蛋白。",
            url = "http://www.nhc.gov.cn/",
        ),
        6 to DietSourceCitation(
            id = 6,
            org = "国家卫生健康委员会办公厅",
            year = "2023",
            title = "《成人高血压 / 糖尿病食养指南（2023 年版）》",
            summary = "提倡减钠增钾（成人每日食盐 < 5g），主食粗细搭配，优先选择低血糖生成指数（GI）食物。",
            url = "http://www.nhc.gov.cn/sps/s7887k/202301/0e55a01df50c47d9a4a43db026e3afc3.shtml",
        ),
        7 to DietSourceCitation(
            id = 7,
            org = "中国营养学会",
            year = "2023",
            title = "《中国居民膳食营养素参考摄入量（2023 版）》（DRIs）",
            summary = "涵盖不同年龄段与特定人群的能量、宏量营养素、常量/微量元素及维生素参考摄入量。",
            url = "https://www.cnsoc.org/",
        ),
        8 to DietSourceCitation(
            id = 8,
            org = "国民营养健康指导委员会办公室 / 国家卫健委食品司",
            year = "2024",
            title = "《“减油、增豆、加奶”核心信息》（30 条）",
            summary = "针对国人油超标、豆奶不足现状，倡导烹调油 25–30g/日、大豆 15–25g/日、奶类 300–500ml/日。",
            url = "http://www.nhc.gov.cn/",
        ),
        9 to DietSourceCitation(
            id = 9,
            org = "国家卫生健康委员会办公厅",
            year = "2024",
            title = "《体重管理指导原则（2024 年版）》",
            summary = "结合“体重管理年”行动，规范科学减重目标、吃动平衡与生活方式综合干预。",
            url = "http://www.nhc.gov.cn/",
        ),
        10 to DietSourceCitation(
            id = 10,
            org = "国家卫生健康委员会办公厅",
            year = "2023",
            title = "《成人高脂血症食养指南（2023 年版）》",
            summary = "倡导控制总能量与饱和脂肪/反式脂肪，增加膳食纤维与植物甾醇，合理选择鱼类及植物油。",
            url = "http://www.nhc.gov.cn/sps/s7887k/202301/0e55a01df50c47d9a4a43db026e3afc3.shtml",
        ),
        11 to DietSourceCitation(
            id = 11,
            org = "国家卫生健康委员会办公厅",
            year = "2024",
            title = "《成人慢性肾脏病食养指南（2024 年版）》",
            summary = "根据分期精准调整优质低蛋白摄入，严格限盐并监测钾、磷与钙平衡（须在医师/营养师指导下执行）。",
            url = "http://www.nhc.gov.cn/",
        ),
        12 to DietSourceCitation(
            id = 12,
            org = "国家卫生健康委员会办公厅",
            year = "2023",
            title = "《儿童青少年生长迟缓食养指南（2023 年版）》",
            summary = "强调食物多样、小份多样、增加优质蛋白与微量营养素摄入，结合脾胃调理保障生长发育。",
            url = "http://www.nhc.gov.cn/sps/s7887k/202301/0e55a01df50c47d9a4a43db026e3afc3.shtml",
        ),
        13 to DietSourceCitation(
            id = 13,
            org = "国家卫生健康委员会办公厅",
            year = "2024",
            title = "《儿童青少年肥胖食养指南（2024 年版）》",
            summary = "倡导吃饭八分饱、控油糖与饮料、每日中高强度运动 ≥60 分钟，严禁过度节食影响发育。",
            url = "http://www.nhc.gov.cn/",
        ),
    )

    val BASE_OPTIONS: Map<DietProfileGroup, List<String>> = mapOf(
        DietProfileGroup.REGION to listOf(
            "四川地区", "重庆风味", "广粤风味", "江南清润",
            "北方家常", "湘赣风味", "闽台清鲜", "云贵酸辣",
            "西北面食", "鲁菜醇厚", "东北家常", "全国均衡",
        ),
        DietProfileGroup.GOALS to listOf(
            "减脂减肥", "控嘌呤/高尿酸", "脂肪肝防护", "控糖",
            "控盐/高血压", "增肌高蛋白", "养胃易消化", "均衡养生",
        ),
        DietProfileGroup.RESTRICTIONS to listOf(
            "不吃豆制品", "不吃海鲜", "不吃内脏", "不吃香菜", "不吃花生",
            "乳糖不耐", "不吃辣", "不吃牛羊肉", "少油少煎",
        ),
        DietProfileGroup.SERVINGS to listOf("1 人食", "2–4 人家庭", "4–6 人聚餐"),
    )

    val DEFAULT_TIPS: List<Triple<List<String>, String, Int>> = listOf(
        Triple(listOf("控嘌呤/高尿酸"), "肉类烹饪前建议先用沸水焯烫 1–2 分钟并倒掉焯水，可减少部分可溶性嘌呤。", 3),
        Triple(listOf("脂肪肝防护"), "减少含糖饮料与游离糖摄入，烹饪多用蒸、煮、快炒，比单纯吃素更能保护肝脏。", 5),
        Triple(listOf("减脂减肥"), "每餐先吃蔬菜再吃肉蛋、最后吃主食，有助于放慢进食速度并增强饱腹感。", 4),
        Triple(listOf("控盐/高血压"), "成人每日食盐建议控制在 5g 以内，家常菜可用蒜末、醋、鲜香菇提味减钠。", 6),
        Triple(emptyList(), "每天尽量保证 12 种以上常见食物，谷薯类、蔬菜和优质蛋白搭配更均衡。", 1),
    )

    // 常识类别同义词归并表：搜索“痛风”直接归入“控嘌呤/高尿酸”，避免产生重复分类
    private val TOPIC_SYNONYMS: List<Pair<String, List<String>>> = listOf(
        "控嘌呤/高尿酸" to listOf("痛风", "尿酸", "高尿酸", "嘌呤", "控嘌呤", "降尿酸"),
        "脂肪肝防护" to listOf("脂肪肝", "护肝", "养肝", "肝脂肪"),
        "减脂控糖" to listOf("糖尿病", "血糖", "控糖", "降糖", "高血糖", "减脂", "减肥", "瘦身"),
        "控盐护心" to listOf("高血压", "血压", "降压", "控盐", "低盐", "低钠", "护心", "心血管"),
        "高脂血症防护" to listOf("高血脂", "血脂", "胆固醇", "甘油三酯", "高脂血症"),
        "养胃护肠" to listOf("养胃", "护胃", "胃炎", "胃溃疡", "胃胀", "护肠", "肠道", "便秘", "消化"),
        "补铁与营养" to listOf("缺铁", "补铁", "贫血"),
        "骨骼与钙质" to listOf("补钙", "缺钙", "骨质疏松", "骨骼", "补维d"),
        "熬夜与免疫" to listOf("熬夜", "免疫", "免疫力", "抵抗力"),
        "科学体重管理" to listOf("体重", "肥胖", "超重", "减重"),
        "慢性肾脏病提示" to listOf("肾病", "肾脏", "慢性肾", "护肾", "肌酐", "蛋白尿"),
        "儿童青少年营养" to listOf("儿童", "孩子", "青少年", "长高", "发育", "生长迟缓"),
        "减油增豆加奶" to listOf("大豆", "豆制品", "牛奶", "乳制品", "增豆", "加奶", "减油"),
        "膳食指南" to listOf("膳食指南", "中国居民膳食指南", "平衡膳食", "八准则", "宝塔", "餐盘"),
    )

    fun resolveKnowledgeTopic(rawQuery: String, existingTopics: Set<String>): String? {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return null
        // 1. 精确命中现有类别
        existingTopics.firstOrNull { it.equals(rawQuery.trim(), ignoreCase = true) }?.let { return it }
        // 2. 命中内置同义词表（且目标类别存在）
        for ((canonical, keywords) in TOPIC_SYNONYMS) {
            if (canonical in existingTopics && keywords.any { q.contains(it.lowercase()) || it.lowercase().contains(q) }) {
                return canonical
            }
        }
        // 3. 模糊包含命中任意已有类别
        return existingTopics.firstOrNull { it.lowercase().contains(q) || q.contains(it.lowercase()) }
    }

    /** 清理历史上已保存的、与内置标准类别同义重复的自定义常识条目（保留真正的新主题）。 */
    fun removeDuplicateCustomKnowledge(custom: List<DietKnowledgeItem>): List<DietKnowledgeItem> {
        val defaultTopics = DEFAULT_KNOWLEDGE.map { it.topic }.toSet()
        return custom.filter { resolveKnowledgeTopic(it.topic, defaultTopics) == null }
    }

    val DEFAULT_KNOWLEDGE: List<DietKnowledgeItem> = listOf(
        // 膳食指南
        DietKnowledgeItem("膳食指南", "普通家庭一日三餐怎么搭最省心？", "每天食物多样、合理搭配：早餐有谷物+蛋/奶+果蔬，午晚餐灵活搭配蔬果、优质蛋白与主食，每周平均摄入 25 种以上常见食材。", listOf(1)),
        DietKnowledgeItem("膳食指南", "每日饮水量与餐次时间节奏", "温和气候下成年人低身体活动水平建议每天饮水 1500–1700ml，少量多次主动饮水（白开水或淡茶）；三餐规律、尽量减少睡前加餐。", listOf(1)),
        DietKnowledgeItem("膳食指南", "烹调油与添加糖的控制底线", "成年人每天烹调油 25–30g、添加糖不超过 50g（最好控制在 25g 以下），家常做菜优先蒸、煮、白灼、快炒，少用油炸与重芡。", listOf(1)),
        DietKnowledgeItem("膳食指南", "2022 平衡膳食八准则速览", "①食物多样合理搭配 ②吃动平衡健康体重 ③多吃蔬果奶类全谷大豆 ④适量吃鱼禽蛋瘦肉 ⑤少盐少油控糖限酒 ⑥规律进餐足量饮水 ⑦会烹会选会看标签 ⑧公筷分餐杜绝浪费。", listOf(1)),
        DietKnowledgeItem("膳食指南", "分年龄层膳食核心要点", "儿童青少年保障奶类、钙与户外活动；中青年控油盐糖并保持规律运动；65 岁以上老年人宜软烂多样、足量优质蛋白防肌少；孕期注重叶酸/铁/钙并严格禁酒。", listOf(1)),
        // 控嘌呤/高尿酸
        DietKnowledgeItem("控嘌呤/高尿酸", "高尿酸人群买菜与做饭的 3 个铁律", "避开动物内脏、浓肉汤及高嘌呤贝类；日常优选鸡蛋、低脂奶与新鲜蔬菜；肉类切薄片先焯水再炒。豆制品需分品种与阶段：干黄豆、腐竹、豆干嘌呤偏高需严格限量；嫩豆腐缓解期可适量，急性发作期或遵循医嘱忌豆者建议避开。", listOf(3, 2)),
        DietKnowledgeItem("控嘌呤/高尿酸", "豆制品怎么选？分清干豆与嫩豆腐", "干黄豆与浓缩豆制品（腐竹、豆皮、豆干）嘌呤偏高需控制；嫩豆腐/内酯豆腐加工后部分可溶性嘌呤流失，缓解期可少量替代红肉。若正处痛风急性期或医生建议严格忌豆，可在「设置 → 忌口」一键勾选「不吃豆制品」。", listOf(3, 2)),
        DietKnowledgeItem("控嘌呤/高尿酸", "饮品避坑：果糖饮料同样推高尿酸", "奶茶、果汁饮料等含大量游离果糖，会加速体内尿酸生成并抑制排泄；日常首选白开水、淡茶水或无糖苏打水。", listOf(3)),
        // 脂肪肝防护
        DietKnowledgeItem("脂肪肝防护", "脂肪肝不是“只靠饿”，重点在控糖控油", "戒酒并远离含糖饮料，减少油炸食品和精制白米面比例，每周保持适度运动并稳步减重。保证鱼、去皮禽肉、蛋、豆制品等优质蛋白有助于修复。", listOf(5, 1)),
        DietKnowledgeItem("脂肪肝防护", "优质脂肪来源怎么选更护肝？", "减少猪油、肥肉、反式脂肪，适量选择清蒸鱼类、植物油（菜籽油、橄榄油等轮换）与少量原味坚果。", listOf(5, 1)),
        DietKnowledgeItem("脂肪肝防护", "稳步减重比突击节食更安全", "快速节食可能加重肝脏代谢负担；建议配合饮食结构调整与规律有氧/抗阻运动，循序渐进改善体重与腰围。", listOf(5, 4)),
        // 减脂控糖
        DietKnowledgeItem("减脂控糖", "把一半精白米换成杂粮或薯类", "米饭里掺入燕麦、糙米、黑米或蒸红薯/玉米，既能保留饱腹感，又能显著增加膳食纤维、延缓餐后血糖波动。", listOf(4, 6)),
        DietKnowledgeItem("减脂控糖", "调整进食顺序帮助平稳餐后血糖", "尝试按「先吃蔬菜 → 再吃肉蛋豆制品 → 最后吃主食」的顺序进餐，放慢速度并细嚼慢咽，更容易产生自然饱腹感。", listOf(4, 6)),
        DietKnowledgeItem("减脂控糖", "警惕“隐形糖”家常调味品", "红烧汁、沙拉酱、甜面酱、部分番茄沙司含糖量较高，居家做饭尽量用新鲜番茄、姜蒜和天然香料提味。", listOf(1, 6)),
        // 控盐护心
        DietKnowledgeItem("控盐护心", "川味家常菜怎么做到好吃又少盐？", "成人每日烹调盐不超过 5g。少放重咸豆瓣酱和复合料包，改用青蒜苗、姜蒜末、少量花椒、陈醋和菌菇提香。", listOf(6, 1)),
        DietKnowledgeItem("控盐护心", "认清隐形高钠调味品", "普通生抽、蚝油、榨菜、腌菜和方便汤料钠含量都偏高；建议换用低钠/薄盐生抽，且起锅前再放盐更易尝出咸味。", listOf(6)),
        DietKnowledgeItem("控盐护心", "增加富钾蔬果助力血压平稳", "在肾功能正常前提下，日常多吃香蕉、菠菜、小白菜、蘑菇、土豆等富钾常见食材，有助于平衡高钠饮食。", listOf(6, 2)),
        // 养胃护肠
        DietKnowledgeItem("养胃护肠", "消化偏弱时的三餐温润策略", "减少过烫、过辣、生冷与暴饮暴食，主食可适当选择软烂米粥、面条或蒸山药，细嚼慢咽，避免睡前 2 小时内进食。", listOf(1)),
        DietKnowledgeItem("养胃护肠", "膳食纤维要循序渐进补充", "突然大量吃粗粮或生蔬菜易引起腹胀，建议煮软烂后少量开始，同时保证饮水帮助肠道顺畅蠕动。", listOf(1)),
        DietKnowledgeItem("养胃护肠", "减少刺激性饮品空腹摄入", "浓茶、冰饮、咖啡及高度酒尽量避免空腹饮用；餐后温水或淡饮更利于保持胃肠舒适。", listOf(1)),
        // 补铁与营养
        DietKnowledgeItem("补铁与营养", "日常家常怎么兼顾补铁与吸收？", "适量瘦红肉、动物瘦肉搭配富含维生素 C 的深色蔬菜（如西兰花、青椒、番茄）一起食用，有助于提高铁的吸收效率。", listOf(1, 2)),
        DietKnowledgeItem("补铁与营养", "饭后立刻喝浓茶会干扰铁吸收", "茶水中的鞣酸可能降低植物性铁的吸收，建议正餐与浓茶、咖啡间隔 1 小时左右。", listOf(1)),
        DietKnowledgeItem("补铁与营养", "深色绿叶菜与豆制品搭配互补", "菠菜、油菜先焯水去部分草酸，搭配肉丝或豆腐家常清炒，既补铁又兼顾蛋白质与维生素摄入。", listOf(2, 1)),
        // 骨骼与钙质
        DietKnowledgeItem("骨骼与钙质", "奶、豆制品与绿叶菜的补钙组合", "每天摄入足量奶及奶制品（乳糖不耐可选酸奶/低乳糖奶），搭配北豆腐、小白菜、油菜等常见家常食材。", listOf(1, 2)),
        DietKnowledgeItem("骨骼与钙质", "适量晒太阳促进维生素 D 合成", "单纯补钙不够，日常适度户外日照（避免暴晒）有助于维生素 D 合成，帮助钙更好地沉积到骨骼。", listOf(1)),
        DietKnowledgeItem("骨骼与钙质", "减少过量高盐与高磷饮料摄入", "重咸饮食会增加尿钙排出，长期大量饮用碳酸饮料也不利于骨健康；保持清淡饮食与适量负重运动更可靠。", listOf(1, 6)),
        // 熬夜与免疫
        DietKnowledgeItem("熬夜与免疫", "加班熬夜后次日怎么吃更容易恢复？", "避免用重油重辣宵夜或含糖饮料提神，次日优先补充优质蛋白、全谷物与新鲜蔬果，多喝温水并尽快恢复规律作息。", listOf(1, 4)),
        DietKnowledgeItem("熬夜与免疫", "保证优质蛋白和维生素摄入", "鸡蛋、鱼虾、瘦肉、奶类和新鲜果蔬是支持身体正常免疫功能的基础，规律三餐比盲目吃补品更实在。", listOf(1)),
        DietKnowledgeItem("熬夜与免疫", "午后减少咖啡因以免影响当晚睡眠", "咖啡因代谢时间较长，建议下午 2–3 点后避免浓茶与咖啡，改喝温水或无咖啡因花草茶。", listOf(1)),
        // 国家专项与重点人群权威指南（全量收录）
        DietKnowledgeItem("减油增豆加奶", "每天 25–30g 油：改掉“重油宽油”", "我国居民烹调油平均超标 1/3 以上，建议使用带刻度控油壶，多采用蒸、煮、白灼、快炒，少吃油炸和高油零食。", listOf(8, 1)),
        DietKnowledgeItem("减油增豆加奶", "每天 15–25g 大豆：补优质植物蛋白", "约相当于 300g 豆浆或 60g 北豆腐/100g 嫩豆腐，富含不饱和脂肪酸与钙，与肉类互补更健康。", listOf(8, 7)),
        DietKnowledgeItem("减油增豆加奶", "每天 300–500ml 奶类：补足钙与蛋白", "绝大多数居民奶类摄入不足；乳糖不耐受人群可优先选择酸奶、奶酪或低乳糖牛奶。", listOf(8, 1)),
        DietKnowledgeItem("科学体重管理", "“体重管理年”核心：吃动平衡不走极端", "控制总能量摄入（一般成人减重不低于 1200 kcal/日），配合每周 ≥150 分钟中等强度运动，拒绝极端节食。", listOf(9, 4)),
        DietKnowledgeItem("高脂血症防护", "控饱和脂肪与反式脂肪、增膳食纤维", "减少肥肉、猪油、动物内脏与油炸甜点，日常轮换使用植物油，每周吃鱼 ≥2 次，多吃全谷物与深色蔬菜。", listOf(10, 1)),
        DietKnowledgeItem("慢性肾脏病提示", "优质低蛋白、控钠并留意钾磷（遵医嘱）", "慢性肾脏病不同分期对蛋白、钾、磷与饮水要求差异较大，本工具仅提供日常科普参考，须在肾内科医师或临床营养师指导下定制饮食。", listOf(11, 7)),
        DietKnowledgeItem("儿童青少年营养", "生长迟缓：食物多样、小份足蛋白", "每天 12 种以上、每周 25 种以上食物，保证鱼禽蛋奶豆等优质蛋白和铁、锌、钙摄入，规律吃好早餐。", listOf(12, 7)),
        DietKnowledgeItem("儿童青少年营养", "儿童肥胖：八分饱且严禁过度节食", "减少含糖饮料与油炸快餐，保证每天 ≥60 分钟中高强度户外活动，在不影响身高发育前提下稳步控重。", listOf(13, 9)),
    )

    // 基线真实家常菜结构池（多数据源联网拉取时会合并/替换并携带每道菜的真实成品菜实拍图 URL）
    val FALLBACK_RECIPES: List<DietRecipe> = listOf(
        DietRecipe(
            id = "b-sc-1", mealScope = "breakfast", region = "四川地区", title = "杂粮南瓜粥配水煮蛋",
            minutes = 20, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            nutritionSummary = "约 310 kcal · 蛋白 14g · 脂肪 8g · 碳水 46g",
            tags = listOf("家常", "低嘌呤", "少油控脂"),
            goals = listOf("减脂减肥", "控嘌呤/高尿酸", "脂肪肝防护", "养胃易消化"),
            cites = listOf(1, 3, 4),
            reason = "大米搭配小米与燕麦增加膳食纤维，嫩南瓜清甜无需加糖，水煮蛋补充优质蛋白。",
            ingredients = listOf(
                DietIngredient("老南瓜", "150g"), DietIngredient("大米+小米", "60g"),
                DietIngredient("燕麦片", "20g", "辅料"), DietIngredient("鸡蛋", "2 个"),
                DietIngredient("清水", "800ml", "常用"), DietIngredient("食盐", "0.5g", "调味"),
            ),
            steps = listOf(
                "大米、小米淘洗干净，提前浸泡 10 分钟更易煮出绵密米油。",
                "南瓜去皮去籽切 2cm 小块，鸡蛋洗净冷水下锅。",
                "水开后下米和南瓜，转小火熬煮 15 分钟，中途搅动 2 次防粘底。",
                "倒入燕麦片再煮 3–5 分钟至浓稠，关火焖 2 分钟即可。",
                "鸡蛋水开后煮 8 分钟捞出过凉水剥壳，配粥食用。",
            ),
        ),
        DietRecipe(
            id = "b-sc-2", mealScope = "breakfast", region = "四川地区", title = "青菜菌菇清汤挂面",
            minutes = 12, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            imageUrl = "https://www.themealdb.com/images/media/meals/ip5xtp1769779958.jpg",
            nutritionSummary = "约 340 kcal · 蛋白 15g · 脂肪 9g · 碳水 49g",
            tags = listOf("快手", "清淡少油", "护肝"),
            goals = listOf("脂肪肝防护", "控盐/高血压", "控糖", "均衡养生"),
            avoidTags = listOf("不吃香菜"),
            cites = listOf(1, 5, 6),
            reason = "用新鲜菌菇提鲜替代重油高盐汤底，搭配小白菜和荷包蛋，控盐少油不油腻。",
            ingredients = listOf(
                DietIngredient("挂面（建议全麦）", "120g"), DietIngredient("小白菜", "150g"),
                DietIngredient("口蘑/平菇", "80g", "辅料"), DietIngredient("鸡蛋", "2 个"),
                DietIngredient("植物油", "5g", "调味"), DietIngredient("低钠生抽", "1 勺", "调味"),
            ),
            steps = listOf(
                "小白菜洗净沥干，口蘑切片；锅中刷少许油小火煎荷包蛋备用。",
                "锅中加 700ml 清水烧开，先下菌菇煮 2 分钟吊出鲜味。",
                "下面条煮约 4 分钟至刚断生，放入小白菜烫 30 秒。",
                "加 1 勺低钠生抽、少许白胡椒粉和葱花调味，盛出放上荷包蛋。",
            ),
        ),
        DietRecipe(
            id = "m-sc-1", mealScope = "main", region = "四川地区", title = "蒜苗炒瘦肉（先焯水版）",
            minutes = 20, difficulty = "家常30–40分", sourceLabel = "权威食养基线",
            nutritionSummary = "约 220 kcal · 蛋白 24g · 脂肪 9g · 碳水 8g",
            tags = listOf("川味家常", "肉先焯水", "少油"),
            goals = listOf("控嘌呤/高尿酸", "脂肪肝防护", "减脂减肥", "增肌高蛋白"),
            cites = listOf(1, 3, 5),
            reason = "猪里脊先焯水减少部分嘌呤与浮沫，少油快炒蒜苗提香，兼顾川味与轻负担。",
            ingredients = listOf(
                DietIngredient("猪里脊肉", "160g"), DietIngredient("青蒜苗", "150g"),
                DietIngredient("大蒜", "3 瓣", "调味"), DietIngredient("植物油", "6g", "调味"),
                DietIngredient("生抽", "1 勺", "调味"),
            ),
            steps = listOf(
                "猪里脊逆纹切薄片，冷水下锅加 2 片姜焯水 1.5 分钟，捞出洗净浮沫沥干。",
                "蒜苗蒜白拍松斜切段，蒜叶另放备用。",
                "热锅放 6g 油，爆香蒜末与蒜白，倒入肉片大火翻炒 1 分钟，淋 1 勺生抽。",
                "下蒜叶快炒 30 秒出锅，不加豆瓣酱以控钠。",
            ),
        ),
        DietRecipe(
            id = "m-sc-2", mealScope = "main", region = "四川地区", title = "番茄嫩豆腐烩鸡丝",
            minutes = 22, difficulty = "家常30–40分", sourceLabel = "权威食养基线",
            imageUrl = "https://www.themealdb.com/images/media/meals/rwvw8q1765660071.jpg",
            nutritionSummary = "约 245 kcal · 蛋白 28g · 脂肪 8g · 碳水 12g",
            tags = listOf("酸甜开胃", "高蛋白", "低脂"),
            goals = listOf("减脂减肥", "脂肪肝防护", "增肌高蛋白", "养胃易消化"),
            cites = listOf(1, 4, 5),
            reason = "去皮鸡胸肉低脂高蛋白，番茄天然酸甜不用放糖，嫩豆腐补充植物蛋白。",
            ingredients = listOf(
                DietIngredient("鸡胸肉", "180g"), DietIngredient("番茄", "2 个"),
                DietIngredient("嫩豆腐", "200g"), DietIngredient("姜蒜末", "适量", "调味"),
                DietIngredient("植物油", "8g", "调味"), DietIngredient("食盐", "2g", "调味"),
            ),
            steps = listOf(
                "鸡胸肉切细丝加姜丝料酒抓匀；番茄去皮切丁。",
                "嫩豆腐切小块，淡盐开水轻烫 1 分钟去豆腥并定型。",
                "少油爆香姜蒜，下番茄丁中小火压炒出红沙，加 350ml 温水煮开。",
                "放入豆腐块和鸡丝小火烩 4 分钟至熟透，加 2g 盐和葱花出锅。",
            ),
        ),
        DietRecipe(
            id = "m-sc-3", mealScope = "main", region = "四川地区", title = "清蒸鲈鱼",
            minutes = 18, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            tags = listOf("优质蛋白", "护肝", "蒸制少油"),
            goals = listOf("脂肪肝防护", "减脂减肥", "控糖", "增肌高蛋白"),
            avoidTags = listOf("不吃海鲜"),
            cites = listOf(1, 2, 5),
            reason = "蒸制保留鱼肉不饱和脂肪酸且几乎不额外用油，适合轻负担蛋白补充。",
            ingredients = listOf(
                DietIngredient("鲜鲈鱼（中段）", "300g"), DietIngredient("姜丝、葱丝", "适量", "调味"),
                DietIngredient("蒸鱼豉油", "1.5 勺", "调味"), DietIngredient("植物油", "5g", "调味"),
            ),
            steps = listOf(
                "鲈鱼处理干净斜切花刀，盘底垫姜片和葱段去腥。",
                "水完全烧开后再放鱼盘，大火加盖蒸 8 分钟，关火虚蒸 2 分钟。",
                "倒掉盘中腥水，重新铺上新鲜葱丝，沿盘边淋 1.5 勺蒸鱼豉油即可。",
            ),
        ),
        DietRecipe(
            id = "v-sc-1", mealScope = "main", region = "四川地区", title = "白灼生菜",
            minutes = 6, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            tags = listOf("少油控盐", "低嘌呤", "高纤维"),
            goals = listOf("控嘌呤/高尿酸", "减脂减肥", "脂肪肝防护", "控盐/高血压"),
            cites = listOf(1, 3),
            reason = "保留清脆口感且几乎零负担，每餐补足绿叶蔬菜。",
            ingredients = listOf(
                DietIngredient("生菜", "300g"), DietIngredient("蒜末", "2 瓣", "调味"),
                DietIngredient("薄盐生抽", "1 勺", "调味"), DietIngredient("植物油", "3g", "调味"),
            ),
            steps = listOf(
                "生菜掰片洗净沥干。",
                "锅中水开滴 3g 油，下生菜焯烫 35–40 秒捞出摆盘。",
                "蒜末淋极少许薄盐生抽与温水调匀，浇在生菜上即可。",
            ),
        ),
        DietRecipe(
            id = "v-sc-2", mealScope = "main", region = "四川地区", title = "凉拌木耳黄瓜",
            minutes = 10, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            imageUrl = "https://www.themealdb.com/images/media/meals/93iok31766436070.jpg",
            nutritionSummary = "约 95 kcal · 蛋白 3g · 脂肪 5g · 碳水 10g",
            tags = listOf("川式凉拌", "高纤维", "低升糖"),
            goals = listOf("控糖", "减脂减肥", "脂肪肝防护", "控盐/高血压"),
            avoidTags = listOf("不吃香菜", "不吃辣"),
            cites = listOf(1, 4, 6),
            reason = "黑木耳富含膳食纤维，搭配黄瓜清爽解腻，醋香提味可减少用盐。",
            ingredients = listOf(
                DietIngredient("泡发木耳", "150g"), DietIngredient("黄瓜", "1 根"),
                DietIngredient("蒜末", "2 瓣", "调味"), DietIngredient("香醋", "1.5 勺", "调味"),
                DietIngredient("香油", "4g", "调味"), DietIngredient("小米辣（可选）", "1 个", "调味"),
            ),
            steps = listOf(
                "木耳沸水焯烫 2 分钟捞出过凉开水；黄瓜拍碎切段。",
                "混合后加蒜末、香醋、半勺生抽、4g 香油及少量小米辣拌匀（忌辣可省）。",
            ),
        ),
        DietRecipe(
            id = "v-sc-3", mealScope = "main", region = "四川地区", title = "蒜蓉清炒西兰花",
            minutes = 10, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            imageUrl = "https://www.themealdb.com/images/media/meals/m0p0j81765568742.jpg",
            nutritionSummary = "约 110 kcal · 蛋白 5g · 脂肪 6g · 碳水 11g",
            tags = listOf("抗氧化", "护肝", "低嘌呤"),
            goals = listOf("脂肪肝防护", "减脂减肥", "控嘌呤/高尿酸", "控糖"),
            cites = listOf(1, 2, 5),
            reason = "先焯水再快炒减少吸油量，提供丰富维生素 C 与膳食纤维。",
            ingredients = listOf(
                DietIngredient("西兰花", "300g"), DietIngredient("大蒜", "3 瓣", "调味"),
                DietIngredient("植物油", "6g", "调味"), DietIngredient("食盐", "1.5g", "调味"),
            ),
            steps = listOf(
                "西兰花切小朵，淡盐水浸泡 5 分钟后冲洗。",
                "沸水焯烫 1 分钟捞出沥干。",
                "热 6g 油爆香蒜末，倒入西兰花大火翻炒 45 秒，加 1.5g 盐出锅。",
            ),
        ),
        DietRecipe(
            id = "s-sc-1", mealScope = "main", region = "四川地区", title = "冬瓜海带清汤（少盐版）",
            minutes = 15, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            tags = listOf("低嘌呤", "清润解腻", "低钠"),
            goals = listOf("控嘌呤/高尿酸", "减脂减肥", "控盐/高血压"),
            avoidTags = listOf("不吃海鲜"),
            cites = listOf(1, 3, 6),
            reason = "冬瓜含水量高且嘌呤极低，不熬浓肉汤，清淡顺口帮助补充水分。",
            ingredients = listOf(
                DietIngredient("冬瓜", "280g"), DietIngredient("泡发海带结", "80g", "辅料"),
                DietIngredient("生姜", "2 片", "调味"), DietIngredient("食盐", "1.5g", "调味"),
            ),
            steps = listOf(
                "冬瓜去皮切薄片，海带结洗净。",
                "锅中加 750ml 清水和姜片烧开，下海带结煮 5 分钟。",
                "放入冬瓜片再煮 6 分钟至透明软糯，加 1.5g 盐和葱花出锅。",
            ),
        ),
        DietRecipe(
            id = "s-sc-2", mealScope = "main", region = "四川地区", title = "丝瓜蛋花汤",
            minutes = 10, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            imageUrl = "https://www.themealdb.com/images/media/meals/1529446137.jpg",
            nutritionSummary = "约 105 kcal · 蛋白 7g · 脂肪 6g · 碳水 6g",
            tags = listOf("低嘌呤", "温润快手", "少油"),
            goals = listOf("控嘌呤/高尿酸", "脂肪肝防护", "养胃易消化", "减脂减肥"),
            cites = listOf(1, 3, 5),
            reason = "丝瓜清甜嫩滑，鸡蛋提供温和优质蛋白，一碗热汤暖胃又控量。",
            ingredients = listOf(
                DietIngredient("丝瓜", "1 根"), DietIngredient("鸡蛋", "1–2 个"),
                DietIngredient("香油", "2g", "调味"), DietIngredient("食盐", "1.5g", "调味"),
            ),
            steps = listOf(
                "丝瓜去皮切滚刀块；鸡蛋打散。",
                "锅中少油略炒丝瓜至微微发软，加 650ml 沸水煮 3 分钟。",
                "关小火沿圈淋入蛋液，待蛋花浮起加 1.5g 盐与 2g 香油即可。",
            ),
        ),
        // === 国家卫健委食养指南 · 西南地区官方参考食谱示例 ===
        DietRecipe(
            id = "nhc-sw-b1", mealScope = "breakfast", region = "四川地区", title = "煮玉米脱脂奶配煮蛋",
            minutes = 15, difficulty = "快手≤20分", sourceLabel = "卫健委食养指南示例",
            tags = listOf("西南示例", "低脂", "低嘌呤"),
            goals = listOf("减脂减肥", "控嘌呤/高尿酸", "脂肪肝防护"),
            avoidTags = listOf("乳糖不耐"),
            cites = listOf(3, 4, 1),
            reason = "参考国家卫健委食养指南西南地区早餐示例：全谷物玉米+脱脂奶+水煮蛋，控能且利尿酸排泄。",
            ingredients = listOf(
                DietIngredient("煮玉米（带棒）", "150g"), DietIngredient("脱脂牛奶", "250ml"),
                DietIngredient("鸡蛋", "1 个"),
            ),
            steps = listOf(
                "玉米洗净冷水下锅煮 12 分钟；鸡蛋同锅或另锅水开煮 8 分钟。",
                "脱脂牛奶温热或直接饮用，搭配玉米与剥壳鸡蛋即可。",
            ),
        ),
        DietRecipe(
            id = "nhc-sw-m1", mealScope = "main", region = "四川地区", title = "三鲜米粉（西南食养示例）",
            minutes = 18, difficulty = "快手≤20分", sourceLabel = "卫健委食养指南示例",
            tags = listOf("西南示例", "清淡", "低脂"),
            goals = listOf("减脂减肥", "脂肪肝防护", "控盐/高血压"),
            avoidTags = listOf("不吃海鲜"),
            cites = listOf(4, 1, 2),
            reason = "参考国家卫健委食养指南西南地区中餐示例：米粉搭配草鱼、小白菜、木耳与海带，少油清爽。",
            ingredients = listOf(
                DietIngredient("干米粉", "35g"), DietIngredient("草鱼", "65g"),
                DietIngredient("小白菜", "200g"), DietIngredient("水发木耳", "25g", "辅料"),
                DietIngredient("湿海带", "25g", "辅料"), DietIngredient("食盐", "1.5g", "调味"),
            ),
            steps = listOf(
                "米粉提前泡软；草鱼切片加姜丝略腌去腥。",
                "锅中烧开清水，先下海带、木耳和米粉煮软。",
                "放入草鱼片煮至变白熟透，最后下小白菜烫 30 秒，加 1.5g 盐调味出锅。",
            ),
        ),
        DietRecipe(
            id = "nhc-sw-m2", mealScope = "main", region = "四川地区", title = "芹菜炒牛柳（西南改良）",
            minutes = 20, difficulty = "家常30–40分", sourceLabel = "卫健委食养指南示例",
            imageUrl = "https://www.themealdb.com/images/media/meals/1529443236.jpg",
            nutritionSummary = "约 230 kcal · 蛋白 25g · 脂肪 9g · 碳水 10g",
            tags = listOf("西南改良", "少油", "高纤维"),
            goals = listOf("减脂减肥", "脂肪肝防护", "增肌高蛋白", "控糖"),
            avoidTags = listOf("不吃牛羊肉"),
            cites = listOf(4, 3, 1),
            reason = "保留川渝喜欢的芹菜与姜蒜香气，选用瘦牛柳少油快炒，控油盐且补足膳食纤维。",
            ingredients = listOf(
                DietIngredient("瘦牛柳", "120g"), DietIngredient("芹菜", "200g"),
                DietIngredient("姜蒜末", "适量", "调味"), DietIngredient("植物油", "6g", "调味"),
                DietIngredient("薄盐生抽", "1 勺", "调味"),
            ),
            steps = listOf(
                "牛柳切条，可先快速焯水或少许淀粉抓匀；芹菜去老筋切段。",
                "热 6g 油爆香姜蒜，大火快炒牛柳变色后下芹菜翻炒 1.5 分钟，淋薄盐生抽即出锅。",
            ),
        ),
        DietRecipe(
            id = "nhc-sw-v1", mealScope = "main", region = "四川地区", title = "青椒炒香菇（西南改良）",
            minutes = 12, difficulty = "快手≤20分", sourceLabel = "卫健委食养指南示例",
            tags = listOf("西南改良", "自然鲜香", "少油"),
            goals = listOf("脂肪肝防护", "减脂减肥", "控盐/高血压"),
            cites = listOf(4, 1, 2),
            reason = "鲜香菇自带天然鲜味减少盐分依赖，搭配青椒补足维生素 C 与膳食纤维。",
            ingredients = listOf(
                DietIngredient("鲜香菇", "180g"), DietIngredient("青椒", "150g"),
                DietIngredient("蒜末", "2 瓣", "调味"), DietIngredient("植物油", "5g", "调味"),
                DietIngredient("食盐", "1.5g", "调味"),
            ),
            steps = listOf(
                "香菇洗净切片焯水 1 分钟；青椒去籽切块。",
                "热 5g 油爆香蒜末，先炒香菇出鲜，再下青椒大火快炒 1 分钟，加 1.5g 盐出锅。",
            ),
        ),
        DietRecipe(
            id = "nhc-sw-s1", mealScope = "main", region = "四川地区", title = "薏苡仁藕香汤",
            minutes = 35, difficulty = "家常30–40分", sourceLabel = "卫健委食养指南示例",
            tags = listOf("西南示例", "药食同源", "低嘌呤"),
            goals = listOf("控嘌呤/高尿酸", "脂肪肝防护", "控盐/高血压"),
            cites = listOf(3, 4, 1),
            reason = "融入西南食养指南推荐的薏苡仁与莲藕，清润健脾、低嘌呤低钠。",
            ingredients = listOf(
                DietIngredient("莲藕", "220g"), DietIngredient("薏苡仁", "30g"),
                DietIngredient("姜片", "2 片", "调味"), DietIngredient("食盐", "1g", "调味"),
            ),
            steps = listOf(
                "薏苡仁提前浸泡 30 分钟；莲藕去皮切滚刀块。",
                "锅中加 800ml 清水、姜片与薏苡仁大火烧开转小火炖 20 分钟。",
                "加入莲藕块再煮 15 分钟至粉糯，加 1g 盐即可出锅。",
            ),
        ),
        // === 覆盖全部 8 大健康诉求的真实实拍图家常菜 ===
        DietRecipe(
            id = "b-gut-1", mealScope = "breakfast", region = "全国均衡", title = "鸡丝青菜软烂粥",
            minutes = 25, difficulty = "家常30–40分", sourceLabel = "权威食养基线",
            imageUrl = "https://www.themealdb.com/images/media/meals/1529446352.jpg",
            nutritionSummary = "约 280 kcal · 蛋白 18g · 脂肪 4g · 碳水 42g",
            tags = listOf("养胃", "温润低脂", "易消化"),
            goals = listOf("养胃易消化", "减脂减肥", "均衡养生", "脂肪肝防护"),
            cites = listOf(1, 4),
            reason = "软烂大米粥搭配去皮鸡丝与嫩青菜，低脂低刺激，适合胃肠偏弱或清淡减脂早餐。",
            ingredients = listOf(
                DietIngredient("大米", "60g"), DietIngredient("鸡胸肉", "80g"),
                DietIngredient("青菜叶", "80g", "辅料"), DietIngredient("姜丝", "适量", "调味"),
                DietIngredient("食盐", "1g", "调味"),
            ),
            steps = listOf(
                "鸡胸肉冷水下锅煮熟撕成细丝；大米淘洗浸泡 15 分钟。",
                "水开下米转小火熬 20 分钟至开花软烂。",
                "加入鸡丝与切碎青菜叶煮 2 分钟，加少许姜丝与 1g 盐即可。",
            ),
        ),
        DietRecipe(
            id = "m-fat-1", mealScope = "main", region = "全国均衡", title = "西兰花炒瘦牛肉（高蛋白）",
            minutes = 15, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            imageUrl = "https://www.themealdb.com/images/media/meals/m0p0j81765568742.jpg",
            nutritionSummary = "约 265 kcal · 蛋白 29g · 脂肪 9g · 碳水 12g",
            tags = listOf("减脂增肌", "低GI", "高纤维"),
            goals = listOf("减脂减肥", "增肌高蛋白", "控糖", "均衡养生"),
            avoidTags = listOf("不吃牛羊肉"),
            cites = listOf(4, 1, 2),
            reason = "瘦牛肉优质蛋白与铁含量高，西兰花低卡高纤维，是减脂期与增肌期的经典黄金搭配。",
            ingredients = listOf(
                DietIngredient("牛里脊/牛腱瘦肉", "140g"), DietIngredient("西兰花", "220g"),
                DietIngredient("蒜末", "2 瓣", "调味"), DietIngredient("植物油", "6g", "调味"),
                DietIngredient("薄盐生抽", "1 勺", "调味"),
            ),
            steps = listOf(
                "牛肉逆纹切片加少许黑胡椒腌制；西兰花沸水焯 1 分钟沥干。",
                "热 6g 油大火快炒牛肉至变色，下西兰花与蒜末翻炒 1 分钟，淋薄盐生抽即成。",
            ),
        ),
        DietRecipe(
            id = "m-fat-2", mealScope = "main", region = "广粤风味", title = "荷兰豆炒鲜虾仁",
            minutes = 12, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            imageUrl = "https://www.themealdb.com/images/media/meals/fpl3mv1766433431.jpg",
            nutritionSummary = "约 185 kcal · 蛋白 23g · 脂肪 5g · 碳水 9g",
            tags = listOf("超低脂", "高蛋白", "控卡"),
            goals = listOf("减脂减肥", "增肌高蛋白", "控糖", "脂肪肝防护"),
            avoidTags = listOf("不吃海鲜"),
            cites = listOf(4, 1, 2),
            reason = "虾仁脂肪含量极低、蛋白密度高，荷兰豆脆嫩低糖，减脂期吃得饱又没负担。",
            ingredients = listOf(
                DietIngredient("鲜虾仁", "150g"), DietIngredient("荷兰豆", "160g"),
                DietIngredient("蒜片", "2 瓣", "调味"), DietIngredient("植物油", "5g", "调味"),
                DietIngredient("食盐", "1.5g", "调味"),
            ),
            steps = listOf(
                "虾仁去虾线洗净；荷兰豆撕去老筋焯水 30 秒。",
                "热 5g 油爆香蒜片，下虾仁炒至粉红卷曲，倒入荷兰豆大火快炒 1 分钟加 1.5g 盐出锅。",
            ),
        ),
        DietRecipe(
            id = "v-sc-4", mealScope = "main", region = "四川地区", title = "川味少油干煸豇豆",
            minutes = 15, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            imageUrl = "https://www.themealdb.com/images/media/meals/i0610h1765659464.jpg",
            nutritionSummary = "约 115 kcal · 蛋白 4g · 脂肪 6g · 碳水 12g",
            tags = listOf("四川家常", "高纤维", "少油版"),
            goals = listOf("减脂减肥", "控糖", "控盐/高血压", "均衡养生"),
            cites = listOf(1, 4, 6),
            reason = "传统干煸油炸热量高，改用先焯水再少油煸干，保留川菜咸香口感的同时大幅减油。",
            ingredients = listOf(
                DietIngredient("豇豆", "250g"), DietIngredient("蒜末、干辣椒（可选）", "适量", "调味"),
                DietIngredient("植物油", "6g", "调味"), DietIngredient("薄盐生抽", "1 勺", "调味"),
            ),
            steps = listOf(
                "豇豆摘段沸水煮 3 分钟至断生捞出控干。",
                "热 6g 油小火煸香蒜末，倒入豇豆中火煸至表皮微皱，淋薄盐生抽翻匀出锅。",
            ),
        ),
        DietRecipe(
            id = "v-tofu-1", mealScope = "main", region = "全国均衡", title = "麻酱薄盐凉拌嫩豆腐",
            minutes = 8, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            imageUrl = "https://www.themealdb.com/images/media/meals/j9nray1765657692.jpg",
            nutritionSummary = "约 155 kcal · 蛋白 12g · 脂肪 8g · 碳水 7g",
            tags = listOf("清淡", "养胃", "植物蛋白"),
            goals = listOf("控嘌呤/高尿酸", "养胃易消化", "控盐/高血压", "均衡养生"),
            avoidTags = listOf("不吃豆制品"),
            cites = listOf(1, 3, 2),
            reason = "嫩豆腐软滑控盐凉拌几乎零油烟；痛风缓解期可适量，急性发作期或医嘱忌豆/胃寒者建议避开或改温热蒸蛋。",
            ingredients = listOf(
                DietIngredient("嫩豆腐", "250g"), DietIngredient("薄盐生抽", "1 勺", "调味"),
                DietIngredient("香油/芝麻酱（少量）", "5g", "调味"), DietIngredient("葱花", "适量", "调味"),
            ),
            steps = listOf(
                "嫩豆腐开水轻烫 1 分钟去豆腥后沥干装盘。",
                "淋上薄盐生抽、少量香油和葱花即可食用。",
            ),
        ),
        DietRecipe(
            id = "v-cabbage-1", mealScope = "main", region = "全国均衡", title = "清润上汤娃娃菜",
            minutes = 12, difficulty = "快手≤20分", sourceLabel = "权威食养基线",
            imageUrl = "https://www.themealdb.com/images/media/meals/9nh4dl1766435484.jpg",
            nutritionSummary = "约 80 kcal · 蛋白 4g · 脂肪 3g · 碳水 10g",
            tags = listOf("低卡", "养胃", "富钾低钠"),
            goals = listOf("控盐/高血压", "养胃易消化", "减脂减肥", "控嘌呤/高尿酸"),
            cites = listOf(1, 6, 3),
            reason = "娃娃菜软嫩甘甜、含钾丰富且热量极低，清煮少盐不油腻，老人孩子都爱吃。",
            ingredients = listOf(
                DietIngredient("娃娃菜", "300g"), DietIngredient("姜片、蒜瓣", "适量", "调味"),
                DietIngredient("清水", "450ml", "常用"), DietIngredient("食盐", "1.5g", "调味"),
            ),
            steps = listOf(
                "娃娃菜洗净对半切开；蒜瓣拍松。",
                "少油略煎蒜瓣出香，加清水煮开后放入娃娃菜中火煮 5 分钟至软糯，加 1.5g 盐出锅。",
            ),
        ),
    ) + DietGuideExtraRecipes.ALL

    fun goalFocusSummary(goals: List<String>): String? {
        if (goals.isEmpty()) return null
        val notes = goals.mapNotNull { goal ->
            when {
                goal.contains("嘌呤") || goal.contains("尿酸") -> "控嘌呤（避内脏浓汤/肉先焯水）"
                goal.contains("脂肪肝") || goal.contains("护肝") -> "脂肪肝（禁酒控糖控脂）"
                goal.contains("减脂") -> "减脂（低油控卡/高饱腹）"
                goal.contains("控糖") -> "控糖（粗细搭配/低GI）"
                goal.contains("控盐") || goal.contains("高血压") -> "控盐（≤5g/富钾蔬果）"
                goal.contains("增肌") || goal.contains("高蛋白") -> "增肌（足量优质蛋白）"
                goal.contains("养胃") -> "养胃（温润软烂少刺激）"
                goal.contains("均衡") -> "均衡（谷薯/蔬果/蛋白多样）"
                else -> goal
            }
        }
        return notes.joinToString(" · ").takeIf { it.isNotBlank() }
    }

    fun optionsFor(group: DietProfileGroup, profile: DietProfile): List<String> {
        val base = BASE_OPTIONS[group].orEmpty()
        val custom = profile.customOptions[group.key].orEmpty()
        val removed = profile.removedOptions[group.key].orEmpty().toSet()
        return (base + custom).distinct().filterNot { it in removed }
    }

    fun pickTip(goals: List<String>): Pair<String, Int> {
        val matched = DEFAULT_TIPS.firstOrNull { (tagGoals, _, _) ->
            tagGoals.any { it in goals }
        } ?: DEFAULT_TIPS.last()
        return matched.second to matched.third
    }
}

/**
 * 纯非 AI 营养规则引擎：硬性排除忌口 -> 综合地区/诉求/难度与真实配图加权 -> 3 天滑动冷却防重复。
 */
object DietRuleEngine {
    fun searchableText(recipe: DietRecipe): String = buildString {
        append(recipe.title).append(' ')
        append(recipe.region).append(' ')
        append(recipe.tags.joinToString(" ")).append(' ')
        append(recipe.goals.joinToString(" ")).append(' ')
        append(recipe.reason).append(' ')
        append(recipe.ingredients.joinToString(" ") { it.name })
    }.lowercase()

    fun isAllowed(recipe: DietRecipe, profile: DietProfile): Boolean {
        val audit = FoodNutrientTable.evaluateRecipe(recipe, profile)
        if (audit.blockedReason != null) return false
        if (profile.restrictions.isEmpty()) return true
        val hay = searchableText(recipe)
        return profile.restrictions.none { tag ->
            if (tag in recipe.avoidTags) {
                true
            } else {
                val core = tag.replace(Regex("^(不吃|忌|少吃|不要|过敏)"), "").trim().lowercase()
                core.isNotEmpty() && hay.contains(core)
            }
        }
    }

    // 用户地区 ↔ 卫健委食养大区映射（用于 ~70% 地域偏好推荐）
    private val REGION_GROUPS: Map<String, Pair<Set<String>, Set<String>>> = mapOf(
        "四川地区" to (setOf("四川地区", "西南地区") to setOf("内陆地区")),
        "重庆风味" to (setOf("重庆风味", "西南地区") to setOf("内陆地区")),
        "云贵酸辣" to (setOf("云贵酸辣", "西南地区") to setOf("内陆地区")),
        "广粤风味" to (setOf("广粤风味", "华南地区") to setOf("沿海地区")),
        "江南清润" to (setOf("江南清润", "华东地区") to setOf("沿海地区")),
        "闽台清鲜" to (setOf("闽台清鲜", "华东地区", "华南地区") to setOf("沿海地区")),
        "北方家常" to (setOf("北方家常", "华北地区") to emptySet()),
        "鲁菜醇厚" to (setOf("鲁菜醇厚", "华北地区") to emptySet()),
        "湘赣风味" to (setOf("湘赣风味", "华中地区") to setOf("内陆地区")),
        "西北面食" to (setOf("西北面食", "西北地区") to setOf("高原地区")),
        "东北家常" to (setOf("东北家常", "东北地区") to emptySet()),
    )

    /** 地域匹配层级：3=同名精确，2=主大区，1=关联大区，0=跨地区 */
    fun regionMatchTier(recipe: DietRecipe, userRegion: String): Int {
        if (userRegion.isBlank() || userRegion == "全国均衡") return 0
        if (recipe.region == userRegion) return 3
        val (primary, secondary) = REGION_GROUPS[userRegion] ?: return 0
        return when {
            recipe.region in primary -> 2
            recipe.region in secondary -> 1
            else -> 0
        }
    }

    fun scoreRecipe(recipe: DietRecipe, profile: DietProfile): Int {
        val hay = searchableText(recipe)
        var score = 0
        // 优先地域匹配（权重高于配图），但仍服从风险分级
        score += when (regionMatchTier(recipe, profile.region)) {
            3 -> 10
            2 -> 8
            1 -> 5
            else -> 0
        }
        if (recipe.imageUrl.isNotBlank()) score += 4
        for (goal in profile.goals) {
            if (goal in recipe.goals) {
                score += 3
            } else {
                val gCore = goal.substringBefore('/').trim().lowercase()
                if (gCore.isNotEmpty() && hay.contains(gCore)) score += 2
            }
        }
        return score
    }

    fun isInCooldown(
        recipeId: String,
        recentDishDates: Map<String, String>,
        today: LocalDate,
        cooldownDays: Long = DietGuideCatalog.COOLDOWN_DAYS,
    ): Boolean {
        val dateStr = recentDishDates[recipeId] ?: return false
        val lastDate = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return false
        val diff = ChronoUnit.DAYS.between(lastDate, today)
        return diff in 0 until cooldownDays
    }

    fun buildDayPlan(
        today: LocalDate,
        recipes: List<DietRecipe>,
        profile: DietProfile,
        recentDishDates: Map<String, String>,
        excludeIds: Set<String> = emptySet(),
    ): DietDayPlan {
        val used = excludeIds.toMutableSet()
        val breakfast = pickList(
            scope = "breakfast",
            count = 1,
            recipes = recipes,
            profile = profile,
            recentDishDates = recentDishDates,
            today = today,
            used = used,
        )
        val lunch = pickList(
            scope = "main",
            count = 3,
            recipes = recipes,
            profile = profile,
            recentDishDates = recentDishDates,
            today = today,
            used = used,
        )
        val dinner = pickList(
            scope = "main",
            count = 3,
            recipes = recipes,
            profile = profile,
            recentDishDates = recentDishDates,
            today = today,
            used = used,
        )
        return DietDayPlan(
            dateKey = today.toString(),
            opened = true,
            breakfastIds = breakfast,
            lunchIds = lunch,
            dinnerIds = dinner,
        )
    }

    fun pickReplacement(
        scope: String,
        today: LocalDate,
        recipes: List<DietRecipe>,
        profile: DietProfile,
        recentDishDates: Map<String, String>,
        excludeIds: Set<String>,
    ): String? = pickList(
        scope = scope,
        count = 1,
        recipes = recipes,
        profile = profile,
        recentDishDates = recentDishDates,
        today = today,
        used = excludeIds.toMutableSet(),
    ).firstOrNull()

    /** 地域推荐偏好比例：约 70% 优先本地/所属大区，约 30% 跨地区调剂 */
    const val REGION_PREFERENCE_PERCENT = 70

    private fun pickWeighted(candidates: List<Pair<DietRecipe, Int>>): DietRecipe {
        val total = candidates.sumOf { it.second.coerceAtLeast(1) }
        var roll = kotlin.random.Random.nextInt(total)
        for ((recipe, weight) in candidates) {
            roll -= weight.coerceAtLeast(1)
            if (roll < 0) return recipe
        }
        return candidates.last().first
    }

    private fun pickList(
        scope: String,
        count: Int,
        recipes: List<DietRecipe>,
        profile: DietProfile,
        recentDishDates: Map<String, String>,
        today: LocalDate,
        used: MutableSet<String>,
    ): List<String> {
        val scoped = recipes.filter { it.mealScope == scope }
        if (scoped.isEmpty()) return emptyList()
        val allowed = scoped.filter { isAllowed(it, profile) }.ifEmpty { scoped }
        val result = mutableListOf<String>()
        val coveredCategories = mutableSetOf<FoodCategory>()
        repeat(count) {
            val notUsed = allowed.filterNot { it.id in used }
            val cooled = notUsed.filterNot { isInCooldown(it.id, recentDishDates, today) }
            val basePool = when {
                cooled.isNotEmpty() -> cooled
                notUsed.isNotEmpty() -> notUsed
                else -> allowed
            }
            // 按 4 级风险分池：BLOCKED 已在 isAllowed 拦截；HIGH 默认不推（仅在 LOW/MEDIUM 均为空时兜底）
            val audited = basePool.map { it to FoodNutrientTable.evaluateRecipe(it, profile) }
            val safePool = audited.filter { it.second.riskLevel == RiskLevel.LOW || it.second.riskLevel == RiskLevel.MEDIUM }
            val effectivePool = safePool.ifEmpty { audited }

            // ~70% 地域匹配池 / ~30% 跨地区调剂池（若选“全国均衡”或另一侧为空则自动全池）
            val useRegionalPool = profile.region != "全国均衡" &&
                kotlin.random.Random.nextInt(100) < REGION_PREFERENCE_PERCENT
            val regional = effectivePool.filter { regionMatchTier(it.first, profile.region) >= 1 }
            val crossRegional = effectivePool.filter { regionMatchTier(it.first, profile.region) == 0 }
            val finalPool = when {
                useRegionalPool && regional.isNotEmpty() -> regional
                !useRegionalPool && crossRegional.isNotEmpty() -> crossRegional
                else -> effectivePool
            }

            // 优先补齐本餐尚未覆盖的核心类别（蛋白 / 蔬菜），确保每餐营养结构均衡
            val missingCore = setOf(FoodCategory.PROTEIN, FoodCategory.VEGETABLE) - coveredCategories
            val diversityPreferred = if (scope == "main" && missingCore.isNotEmpty()) {
                finalPool.filter { (_, audit) -> audit.categories.any { it in missingCore } }.ifEmpty { finalPool }
            } else {
                finalPool
            }

            // 权重 = 风险权重（LOW=100, MEDIUM=35, HIGH兜底=10）+ 多样性与地域细分加权
            val weighted = diversityPreferred.map { (recipe, audit) ->
                val riskW = when (audit.riskLevel) {
                    RiskLevel.LOW -> 100
                    RiskLevel.MEDIUM -> 35
                    else -> 10
                }
                val diversityBonus = audit.categories.count { it !in coveredCategories } * 20
                val regionBonus = regionMatchTier(recipe, profile.region) * 10
                val score = riskW + diversityBonus + regionBonus
                recipe to score
            }
            val chosen = pickWeighted(weighted)
            coveredCategories.addAll(FoodNutrientTable.evaluateRecipe(chosen, profile).categories)
            used.add(chosen.id)
            result.add(chosen.id)
        }
        return result
    }
}
