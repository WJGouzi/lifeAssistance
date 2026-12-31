// 膳食指南（diet-guide）交互原型脚本 · 纯非 AI 多数据源规则引擎演示
const dietGuide = (() => {
  const pageId = 'page-diet-guide';

  const SOURCES = {
    1: {
      org: '中国营养学会',
      year: '2022',
      title: '《中国居民膳食指南（2022）》',
      summary: '倡导食物多样、谷类为主、多吃蔬果奶类大豆、适量吃鱼禽蛋瘦肉、少盐少油控糖限酒。',
      url: 'http://dg.cnsoc.org/',
    },
    2: {
      org: '中国疾病预防控制中心营养与健康所',
      year: '2018',
      title: '《中国食物成分表（标准版）》第 6 版',
      summary: '提供常见食物能量、蛋白质、脂肪、钠及嘌呤等营养素参考值，用于本地规则筛选分级。',
      url: 'https://www.chinanutri.cn/',
    },
    3: {
      org: '国家卫生健康委员会办公厅',
      year: '2024',
      title: '《成人高尿酸血症与痛风食养指南（2024 年版）》',
      summary: '建议限制高嘌呤内脏、浓肉汤及部分贝类，鼓励多饮水、蔬果和低脂奶，肉类烹饪可焯水减嘌呤。',
      url: 'http://www.nhc.gov.cn/',
    },
    4: {
      org: '国家卫生健康委员会办公厅',
      year: '2024',
      title: '《成人肥胖食养指南（2024 年版）》',
      summary: '推荐控制总能量摄入、增加全谷物与深色蔬菜比例，合理安排一日三餐并减少油炸与精制糖。',
      url: 'http://www.nhc.gov.cn/',
    },
    5: {
      org: '国家卫生健康委员会 / 中华医学会肝病学分会相关规范',
      year: '2024',
      title: '非酒精性脂肪性肝病 / 脂肪肝饮食管理建议',
      summary: '强调戒酒、限制果糖/含糖饮料与饱和脂肪，控制体重并保证充足膳食纤维和优质蛋白。',
      url: 'http://www.nhc.gov.cn/',
    },
    6: {
      org: '国家卫生健康委员会办公厅',
      year: '2023',
      title: '《成人高血压 / 糖尿病食养指南（2023 年版）》',
      summary: '提倡减钠增钾（成人每日食盐 < 5g），主食粗细搭配，优先选择低血糖生成指数（GI）食物。',
      url: 'http://www.nhc.gov.cn/',
    },
  };

  const STORAGE_KEY = 'dg-profile-v2';
  const PHOTO_MAP = {
    'b-sc-1': 'diet-guide-media/breakfast-pumpkin-porridge.jpg',
    'm-sc-1': 'diet-guide-media/lunch-garlic-sprout-pork.jpg',
    'v-sc-1': 'diet-guide-media/lunch-blanched-lettuce.jpg',
  };
  const MAX_CUSTOM_LEN = 8;
  const BASE_REGIONS = [
    '四川地区', '重庆风味', '广粤风味', '江南清润',
    '北方家常', '湘赣风味', '闽台清鲜', '云贵酸辣',
    '西北面食', '鲁菜醇厚', '东北家常', '全国均衡',
  ];
  const BASE_GOALS = ['减脂减肥', '控嘌呤/高尿酸', '脂肪肝防护', '控糖', '控盐/高血压', '增肌高蛋白', '养胃易消化', '均衡养生'];
  const BASE_RESTRICTIONS = ['不吃海鲜', '不吃内脏', '不吃香菜', '不吃花生', '乳糖不耐', '不吃辣', '不吃牛羊肉', '少油少煎'];
  const BASE_SERVINGS = ['1 人食', '2–4 人家庭', '4–6 人聚餐'];
  const BASE_DIFFICULTIES = ['快手≤20分', '家常30–40分', '不限时长'];

  function loadPersistedProfile() {
    try {
      const raw = JSON.parse(localStorage.getItem(STORAGE_KEY) || 'null');
      if (raw && typeof raw === 'object') return raw;
    } catch (_) {}
    return null;
  }

  function savePersistedProfile() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify({
        profile: state.profile,
        custom: state.custom,
        removed: state.removed,
      }));
    } catch (_) {}
  }

  function allOptions(group) {
    const base = {
      region: BASE_REGIONS,
      goals: BASE_GOALS,
      restrictions: BASE_RESTRICTIONS,
      servings: BASE_SERVINGS,
      difficulties: BASE_DIFFICULTIES,
    }[group] || [];
    const removedSet = new Set(state.removed[group] || []);
    return [...new Set([...base, ...(state.custom[group] || [])])].filter(item => !removedSet.has(item));
  }

  const MEAL_META = {
    breakfast: { label: '早餐', time: '07:00–09:00' },
    lunch: { label: '午餐', time: '11:30–13:30' },
    dinner: { label: '晚餐', time: '18:00–20:00' },
  };

  // 午餐/晚餐每餐由多道菜组成（主菜 + 素菜 + 汤品/配菜）
  const DISH_SLOTS = {
    breakfast: ['主食/饮品'],
    lunch: ['主菜', '素菜', '汤品'],
    dinner: ['主菜', '素菜', '汤品'],
  };

  // 内置演示用家常菜池（按 slot 细分，模拟多数据源适配层返回并已通过本地规则引擎校验）
  const RECIPES = [
    // === 早餐 ===
    {
      id: 'b-sc-1', meal: 'breakfast', slot: '主食/饮品', region: '四川地区',
      title: '杂粮南瓜粥配水煮蛋',
      minutes: 20, difficulty: '快手', sourceLabel: '静态权威库',
      tags: ['四川家常', '低嘌呤', '少油控脂'],
      goals: ['减脂减肥', '控嘌呤/高尿酸', '脂肪肝防护'],
      avoidTags: [],
      cites: [1, 3, 4],
      reason: '大米搭配小米与燕麦增加膳食纤维，嫩南瓜清甜无需加糖，水煮蛋补充优质蛋白。',
      palette: ['#f59e0b', '#fef3c7', '#78350f'], emoji: '🥣',
      ingredients: [
        ['老南瓜', '150g', '主料'], ['大米+小米', '60g', '主料'],
        ['燕麦片', '20g', '辅料'], ['鸡蛋', '2 个', '主料'],
        ['清水', '800ml', '常用'], ['少许食盐', '0.5g', '调味'],
      ],
      steps: [
        '大米、小米淘洗干净，提前浸泡 10 分钟更易煮出绵密米油。',
        '南瓜去皮去籽切 2cm 小块，鸡蛋洗净冷水下锅。',
        '水开后下米和南瓜，转小火熬煮 15 分钟，中途搅动 2 次防粘底。',
        '倒入燕麦片再煮 3–5 分钟至浓稠，关火焖 2 分钟即可；全程不放白糖。',
        '鸡蛋水开后煮 8 分钟捞出过凉水剥壳，配粥食用。',
      ],
    },
    {
      id: 'b-sc-2', meal: 'breakfast', slot: '主食/饮品', region: '四川地区',
      title: '青菜菌菇清汤挂面',
      minutes: 12, difficulty: '快手', sourceLabel: '菜谱 API',
      tags: ['川味快手', '清淡少油', '护肝'],
      goals: ['脂肪肝防护', '控盐/高血压', '控糖'],
      avoidTags: ['不吃香菜'],
      cites: [1, 5, 6],
      reason: '用新鲜菌菇提鲜替代重油高盐汤底，搭配小白菜和荷包蛋，控盐少油不油腻。',
      palette: ['#10b981', '#d1fae5', '#065f46'], emoji: '🍜',
      ingredients: [
        ['挂面（建议全麦）', '120g', '主料'], ['小白菜', '150g', '主料'],
        ['口蘑/平菇', '80g', '辅料'], ['鸡蛋', '2 个', '主料'],
        ['植物油', '5g', '调味'], ['低钠生抽', '1 勺', '调味'],
      ],
      steps: [
        '小白菜洗净沥干，口蘑切片；锅中刷极少许油小火煎荷包蛋备用。',
        '锅中加入 700ml 清水烧开，先下菌菇煮 2 分钟吊出鲜味。',
        '下面条煮约 4 分钟至刚断生，放入小白菜烫 30 秒。',
        '加 1 勺低钠生抽、少许白胡椒粉和葱花调味，盛出放上荷包蛋。',
      ],
    },
    {
      id: 'b-sc-3', meal: 'breakfast', slot: '主食/饮品', region: '四川地区',
      title: '红薯燕麦牛奶配焯水菠菜',
      minutes: 15, difficulty: '快手', sourceLabel: '公开检索源',
      tags: ['低GI主食', '高钙', '低嘌呤'],
      goals: ['控嘌呤/高尿酸', '减脂减肥', '控糖'],
      avoidTags: ['乳糖不耐'],
      cites: [1, 2, 3],
      reason: '蒸红薯替代精白面点，低脂奶提供优质蛋白且利于尿酸排泄，菠菜焯水减少草酸。',
      palette: ['#fb923c', '#ffedd5', '#7c2d12'], emoji: '🍠',
      ingredients: [
        ['红薯', '220g', '主料'], ['纯牛奶（低脂）', '400ml', '主料'],
        ['即食燕麦', '40g', '辅料'], ['菠菜', '120g', '辅料'],
        ['芝麻油', '3g', '调味'],
      ],
      steps: [
        '红薯刷洗干净切段，冷水上锅蒸 12 分钟至筷子轻松戳透。',
        '菠菜洗净，沸水下锅焯烫 1 分钟后迅速捞出沥干水分。',
        '菠菜切段，滴少许芝麻油与几滴生抽拌匀。',
        '温牛奶冲泡燕麦片，搭配蒸红薯和焯水菠菜即可。',
      ],
    },
    // === 午/晚餐 主菜 ===
    {
      id: 'm-sc-1', meal: 'lunch', slot: '主菜', region: '四川地区',
      title: '蒜苗炒瘦肉（先焯水版）',
      minutes: 20, difficulty: '家常', sourceLabel: '静态权威库',
      tags: ['川味家常', '肉先焯水', '少油'],
      goals: ['控嘌呤/高尿酸', '脂肪肝防护', '减脂减肥'],
      avoidTags: [],
      cites: [1, 3, 5],
      reason: '猪里脊先焯水减少部分嘌呤与浮沫，少油快炒蒜苗提香，兼顾川味与轻负担。',
      palette: ['#059669', '#bbf7d0', '#14532d'], emoji: '🥩',
      ingredients: [
        ['猪里脊肉', '160g', '主料'], ['青蒜苗', '150g', '主料'],
        ['大蒜', '3 瓣', '调味'], ['植物油', '6g', '调味'],
        ['生抽', '1 勺', '调味'],
      ],
      steps: [
        '猪里脊逆纹切薄片，冷水下锅加 2 片姜焯水 1.5 分钟，捞出洗净浮沫沥干。',
        '蒜苗蒜白拍松斜切段，蒜叶另放备用。',
        '热锅放 6g 油，爆香蒜末与蒜白，倒入肉片大火翻炒 1 分钟，淋 1 勺生抽。',
        '下蒜叶快炒 30 秒出锅，不加豆瓣酱以控钠。',
      ],
    },
    {
      id: 'm-sc-2', meal: 'lunch', slot: '主菜', region: '四川地区',
      title: '番茄嫩豆腐烩鸡丝',
      minutes: 22, difficulty: '家常', sourceLabel: '菜谱 API',
      tags: ['酸甜开胃', '高蛋白', '低脂'],
      goals: ['减脂减肥', '脂肪肝防护', '增肌高蛋白'],
      avoidTags: [],
      cites: [1, 4, 5],
      reason: '去皮鸡胸肉低脂高蛋白，番茄天然酸甜不用放糖，嫩豆腐补充植物蛋白。',
      palette: ['#ef4444', '#fee2e2', '#7f1d1d'], emoji: '🍅',
      ingredients: [
        ['鸡胸肉', '180g', '主料'], ['番茄', '2 个', '主料'],
        ['嫩豆腐', '200g', '主料'], ['姜蒜末', '适量', '调味'],
        ['植物油', '8g', '调味'], ['食盐', '2g', '调味'],
      ],
      steps: [
        '鸡胸肉切细丝加姜丝料酒抓匀；番茄去皮切丁。',
        '嫩豆腐切小块，淡盐开水轻烫 1 分钟去豆腥并定型。',
        '少油爆香姜蒜，下番茄丁中小火压炒出红沙，加 350ml 温水煮开。',
        '放入豆腐块和鸡丝小火烩 4 分钟至熟透，加 2g 盐和葱花出锅。',
      ],
    },
    {
      id: 'm-sc-3', meal: 'dinner', slot: '主菜', region: '四川地区',
      title: '清蒸鲈鱼',
      minutes: 18, difficulty: '家常', sourceLabel: '静态权威库',
      tags: ['优质蛋白', '护肝', '蒸制少油'],
      goals: ['脂肪肝防护', '减脂减肥', '控糖', '增肌高蛋白'],
      avoidTags: ['不吃海鲜'],
      cites: [1, 2, 5],
      reason: '蒸制保留鱼肉 Omega-3 脂肪酸且几乎不额外用油，适合晚餐轻负担蛋白补充。',
      palette: ['#0284c7', '#e0f2fe', '#0c4a6e'], emoji: '🐟',
      ingredients: [
        ['鲜鲈鱼（中段）', '300g', '主料'], ['姜丝、葱丝', '适量', '调味'],
        ['蒸鱼豉油', '1.5 勺', '调味'], ['植物油', '5g', '调味'],
      ],
      steps: [
        '鲈鱼处理干净斜切花刀，盘底垫姜片和葱段去腥。',
        '水完全烧开后再放鱼盘，大火加盖蒸 8 分钟，关火虚蒸 2 分钟。',
        '倒掉盘中腥水，重新铺上新鲜葱丝，沿盘边淋 1.5 勺蒸鱼豉油即可。',
      ],
    },
    {
      id: 'm-sc-4', meal: 'dinner', slot: '主菜', region: '四川地区',
      title: '茄汁西葫芦炒蛋',
      minutes: 15, difficulty: '快手', sourceLabel: '菜谱 API',
      tags: ['素淡低嘌呤', '快手', '高纤维'],
      goals: ['控嘌呤/高尿酸', '脂肪肝防护', '减脂减肥'],
      avoidTags: [],
      cites: [1, 3, 4],
      reason: '鸡蛋属于低嘌呤优质蛋白，西葫芦热量低水分足，晚餐吃得清爽不压秤。',
      palette: ['#84cc16', '#ecfccb', '#365314'], emoji: '🥒',
      ingredients: [
        ['西葫芦', '250g', '主料'], ['鸡蛋', '3 个', '主料'],
        ['番茄', '1 个', '辅料'], ['植物油', '8g', '调味'],
        ['食盐', '2g', '调味'],
      ],
      steps: [
        '西葫芦切片，番茄切块；鸡蛋打散。',
        '少油热锅滑炒鸡蛋至刚凝固盛出。',
        '余油下番茄炒软出汁，放入西葫芦片大火翻炒 2 分钟。',
        '倒回鸡蛋加 2g 盐翻匀即可出锅。',
      ],
    },
    // === 午/晚餐 素菜 ===
    {
      id: 'v-sc-1', meal: 'lunch', slot: '素菜', region: '四川地区',
      title: '白灼生菜',
      minutes: 6, difficulty: '快手', sourceLabel: '静态权威库',
      tags: ['少油控盐', '低嘌呤', '高纤维'],
      goals: ['控嘌呤/高尿酸', '减脂减肥', '脂肪肝防护', '控盐/高血压'],
      avoidTags: [],
      cites: [1, 3],
      reason: '保留清脆口感且几乎零负担，每餐补足深色/浅色绿叶菜。',
      palette: ['#22c55e', '#dcfce7', '#14532d'], emoji: '🥬',
      ingredients: [
        ['生菜', '300g', '主料'], ['蒜末', '2 瓣', '调味'],
        ['薄盐生抽', '1 勺', '调味'], ['植物油', '3g', '调味'],
      ],
      steps: [
        '生菜掰片洗净沥干。',
        '锅中水开滴 3g 油，下生菜焯烫 35–40 秒捞出摆盘。',
        '蒜末淋极少许薄盐生抽与温水调匀，浇在生菜上即可。',
      ],
    },
    {
      id: 'v-sc-2', meal: 'lunch', slot: '素菜', region: '四川地区',
      title: '凉拌木耳黄瓜',
      minutes: 10, difficulty: '快手', sourceLabel: '公开检索源',
      tags: ['川式凉拌', '高纤维', '低升糖'],
      goals: ['控糖', '减脂减肥', '脂肪肝防护'],
      avoidTags: ['不吃香菜', '不吃辣'],
      cites: [1, 4, 6],
      reason: '黑木耳富含膳食纤维，搭配黄瓜清爽解腻，醋香提味可明显减少用盐。',
      palette: ['#0f766e', '#ccfbf1', '#134e4a'], emoji: '🥗',
      ingredients: [
        ['泡发木耳', '150g', '主料'], ['黄瓜', '1 根', '主料'],
        ['蒜末', '2 瓣', '调味'], ['香醋', '1.5 勺', '调味'],
        ['香油', '4g', '调味'], ['小米辣（可选）', '1 个', '调味'],
      ],
      steps: [
        '木耳沸水焯烫 2 分钟捞出过凉开水；黄瓜拍碎切段。',
        '混合后加蒜末、香醋、半勺生抽、4g 香油及少量小米辣拌匀（忌辣可省）。',
      ],
    },
    {
      id: 'v-sc-3', meal: 'dinner', slot: '素菜', region: '四川地区',
      title: '蒜蓉清炒西兰花',
      minutes: 10, difficulty: '快手', sourceLabel: '静态权威库',
      tags: ['抗氧化', '护肝', '低嘌呤'],
      goals: ['脂肪肝防护', '减脂减肥', '控嘌呤/高尿酸'],
      avoidTags: [],
      cites: [1, 2, 5],
      reason: '先焯水再快炒减少吸油量，提供丰富维生素 C 与膳食纤维。',
      palette: ['#16a34a', '#bbf7d0', '#166534'], emoji: '🥦',
      ingredients: [
        ['西兰花', '300g', '主料'], ['大蒜', '3 瓣', '调味'],
        ['植物油', '6g', '调味'], ['食盐', '1.5g', '调味'],
      ],
      steps: [
        '西兰花切小朵，淡盐水浸泡 5 分钟后冲洗。',
        '沸水焯烫 1 分钟捞出沥干。',
        '热 6g 油爆香蒜末，倒入西兰花大火翻炒 45 秒，加 1.5g 盐出锅。',
      ],
    },
    {
      id: 'v-sc-4', meal: 'dinner', slot: '素菜', region: '四川地区',
      title: '清炒儿菜/小白菜',
      minutes: 8, difficulty: '快手', sourceLabel: '菜谱 API',
      tags: ['四川时令', '清淡爽口', '低热量'],
      goals: ['控嘌呤/高尿酸', '控盐/高血压', '减脂减肥'],
      avoidTags: [],
      cites: [1, 3, 6],
      reason: '川渝常见应季蔬菜，少油快炒保留清甜水分，搭配晚餐主菜解腻又饱腹。',
      palette: ['#65a30d', '#ecfccb', '#365314'], emoji: '🌿',
      ingredients: [
        ['儿菜/小白菜', '300g', '主料'], ['姜片', '2 片', '调味'],
        ['植物油', '5g', '调味'], ['食盐', '1.5g', '调味'],
      ],
      steps: [
        '儿菜切片（或小白菜切段）洗净沥干。',
        '热 5g 油放姜片略炒，下青菜大火翻炒至变软断生，加 1.5g 盐出锅。',
      ],
    },
    // === 午/晚餐 汤品 ===
    {
      id: 's-sc-1', meal: 'lunch', slot: '汤品', region: '四川地区',
      title: '冬瓜海带清汤（少盐版）',
      minutes: 15, difficulty: '快手', sourceLabel: '静态权威库',
      tags: ['低嘌呤', '清润解腻', '低钠'],
      goals: ['控嘌呤/高尿酸', '减脂减肥', '控盐/高血压'],
      avoidTags: ['不吃海鲜'],
      cites: [1, 3, 6],
      reason: '冬瓜含水量高且嘌呤极低，不熬浓肉汤，清淡顺口帮助补充水分。',
      palette: ['#14b8a6', '#ccfbf1', '#115e59'], emoji: '🍲',
      ingredients: [
        ['冬瓜', '280g', '主料'], ['泡发海带结', '80g', '辅料'],
        ['生姜', '2 片', '调味'], ['食盐', '1.5g', '调味'],
      ],
      steps: [
        '冬瓜去皮切薄片，海带结洗净。',
        '锅中加 750ml 清水和姜片烧开，下海带结煮 5 分钟。',
        '放入冬瓜片再煮 6 分钟至透明软糯，加 1.5g 盐和葱花出锅。',
      ],
    },
    {
      id: 's-sc-2', meal: 'dinner', slot: '汤品', region: '四川地区',
      title: '丝瓜蛋花汤',
      minutes: 10, difficulty: '快手', sourceLabel: '菜谱 API',
      tags: ['低嘌呤', '温润快手', '少油'],
      goals: ['控嘌呤/高尿酸', '脂肪肝防护', '养胃易消化'],
      avoidTags: [],
      cites: [1, 3, 5],
      reason: '丝瓜清甜嫩滑，鸡蛋提供温和优质蛋白，晚餐一碗热汤暖胃又控量。',
      palette: ['#0ea5e9', '#e0f2fe', '#075985'], emoji: '🥚',
      ingredients: [
        ['丝瓜', '1 根', '主料'], ['鸡蛋', '1–2 个', '主料'],
        ['香油', '2g', '调味'], ['食盐', '1.5g', '调味'],
      ],
      steps: [
        '丝瓜去皮切滚刀块；鸡蛋打散。',
        '锅中少油略炒丝瓜至微微发软，加 650ml 沸水煮 3 分钟。',
        '关小火沿圈淋入蛋液，待蛋花浮起加 1.5g 盐与 2g 香油即可。',
      ],
    },
    {
      id: 's-sc-3', meal: 'lunch', slot: '汤品', region: '四川地区',
      title: '番茄豆腐菌菇汤',
      minutes: 14, difficulty: '快手', sourceLabel: '公开检索源',
      tags: ['自然提鲜', '控脂', '植物蛋白'],
      goals: ['脂肪肝防护', '减脂减肥', '控糖'],
      avoidTags: [],
      cites: [1, 4, 5],
      reason: '番茄与菌菇自带鲜味无需浓汤宝，搭配嫩豆腐清淡又有满足感。',
      palette: ['#f97316', '#ffedd5', '#9a3412'], emoji: '🍄',
      ingredients: [
        ['番茄', '1 个', '主料'], ['嫩豆腐', '150g', '主料'],
        ['平菇/口蘑', '80g', '辅料'], ['食盐', '1.5g', '调味'],
      ],
      steps: [
        '番茄去皮切丁，豆腐切小块，菌菇撕小朵。',
        '少油炒软番茄出汁，加 700ml 清水煮开。',
        '下菌菇和豆腐小火煮 5 分钟，加 1.5g 盐和葱花即可。',
      ],
    },
  ];

  const TIPS = [
    { goals: ['控嘌呤/高尿酸'], text: '肉类烹饪前建议先用沸水焯烫 1–2 分钟并倒掉焯水，可减少部分可溶性嘌呤。', cite: 3 },
    { goals: ['脂肪肝防护'], text: '减少含糖饮料与游离糖摄入，烹饪多用蒸、煮、快炒，比单纯吃素更能保护肝脏。', cite: 5 },
    { goals: ['减脂减肥'], text: '每餐先吃蔬菜再吃肉蛋、最后吃主食，有助于放慢进食速度并增强饱腹感。', cite: 4 },
    { goals: ['控盐/高血压'], text: '成人每日食盐建议控制在 5g 以内，川味家常菜可用蒜末、醋、鲜香菇提味减钠。', cite: 6 },
    { goals: [], text: '每天尽量保证 12 种以上常见食物，谷薯类、蔬菜和优质蛋白搭配更均衡。', cite: 1 },
  ];

  const KNOWLEDGE_STORAGE_KEY = 'dg-custom-knowledge-v1';

  function loadCustomKnowledge() {
    try {
      const raw = JSON.parse(localStorage.getItem(KNOWLEDGE_STORAGE_KEY) || '[]');
      return Array.isArray(raw) ? raw : [];
    } catch (_) {
      return [];
    }
  }

  function saveCustomKnowledge(items) {
    try {
      localStorage.setItem(KNOWLEDGE_STORAGE_KEY, JSON.stringify(items));
    } catch (_) {}
  }

  // 预置 9 大权威常识类别，每类包含 3 条实用科普（强制标注来源编号）
  const KNOWLEDGE = [
    // === 膳食指南（3 条）===
    {
      topic: '膳食指南', title: '普通家庭一日三餐怎么搭最省心？',
      body: '每天食物多样、合理搭配：早餐有谷物+蛋/奶+果蔬，午晚餐灵活搭配蔬果、优质蛋白与主食，每周平均摄入 25 种以上常见食材。',
      cites: [1],
    },
    {
      topic: '膳食指南', title: '每日饮水量与餐次时间节奏',
      body: '温和气候下成年人低身体活动水平建议每天饮水 1500–1700ml，少量多次主动饮水（白开水或淡茶）；三餐规律、尽量减少睡前加餐。',
      cites: [1],
    },
    {
      topic: '膳食指南', title: '烹调油与添加糖的控制底线',
      body: '成年人每天烹调油 25–30g、添加糖不超过 50g（最好控制在 25g 以下），家常做菜优先蒸、煮、白灼、快炒，少用油炸与重芡。',
      cites: [1],
    },
    // === 控嘌呤/高尿酸（3 条）===
    {
      topic: '控嘌呤/高尿酸', title: '高尿酸人群买菜与做饭的 3 个铁律',
      body: '避开动物内脏、浓肉汤及高嘌呤贝类；日常可优先选鸡蛋、低脂奶、嫩豆腐与常见蔬菜；肉类切薄片先焯水再炒，并保证充足饮水。',
      cites: [3, 2],
    },
    {
      topic: '控嘌呤/高尿酸', title: '常见蔬菜和豆制品其实不用过度忌口',
      body: '新鲜蔬菜与适量豆制品（如嫩豆腐、豆浆）不会显著升高血尿酸，反而有助均衡营养；真正需要严格控制的是浓汤、内脏、酒精和果糖饮料。',
      cites: [3, 2],
    },
    {
      topic: '控嘌呤/高尿酸', title: '饮品避坑：果糖饮料同样推高尿酸',
      body: '奶茶、果汁饮料等含大量游离果糖，会加速体内尿酸生成并抑制排泄；日常首选白开水、淡茶水或无糖苏打水。',
      cites: [3],
    },
    // === 脂肪肝防护（3 条）===
    {
      topic: '脂肪肝防护', title: '脂肪肝不是“只靠饿”，重点在控糖控油',
      body: '戒酒并远离含糖饮料，减少油炸食品和精制白米面比例，每周保持适度运动并稳步减重。保证鱼、去皮禽肉、蛋、豆制品等优质蛋白有助于修复。',
      cites: [5, 1],
    },
    {
      topic: '脂肪肝防护', title: '优质脂肪来源怎么选更护肝？',
      body: '减少猪油、肥肉、反式脂肪，适量选择清蒸鱼类、植物油（菜籽油、橄榄油等轮换）与少量原味坚果。',
      cites: [5, 1],
    },
    {
      topic: '脂肪肝防护', title: '稳步减重比突击节食更安全',
      body: '快速节食可能加重肝脏代谢负担；建议配合饮食结构调整与规律有氧/抗阻运动，循序渐进改善体重与腰围。',
      cites: [5, 4],
    },
    // === 减脂控糖（3 条）===
    {
      topic: '减脂控糖', title: '把一半精白米换成杂粮或薯类',
      body: '米饭里掺入燕麦、糙米、黑米或蒸红薯/玉米，既能保留饱腹感，又能显著增加膳食纤维、延缓餐后血糖波动。',
      cites: [4, 6],
    },
    {
      topic: '减脂控糖', title: '调整进食顺序帮助平稳餐后血糖',
      body: '尝试按「先吃蔬菜 → 再吃肉蛋豆制品 → 最后吃主食」的顺序进餐，放慢速度并细嚼慢咽，更容易产生自然饱腹感。',
      cites: [4, 6],
    },
    {
      topic: '减脂控糖', title: '警惕“隐形糖”家常调味品',
      body: '红烧汁、沙拉酱、甜面酱、部分番茄沙司含糖量较高，居家做饭尽量用新鲜番茄、姜蒜和天然香料提味。',
      cites: [1, 6],
    },
    // === 控盐护心（3 条）===
    {
      topic: '控盐护心', title: '川味家常菜怎么做到好吃又少盐？',
      body: '成人每日烹调盐不超过 5g。少放重咸豆瓣酱和复合料包，改用青蒜苗、姜蒜末、少量花椒、陈醋和菌菇提香。',
      cites: [6, 1],
    },
    {
      topic: '控盐护心', title: '认清隐形高钠调味品',
      body: '普通生抽、蚝油、榨菜、腌菜和方便汤料钠含量都偏高；建议换用低钠/薄盐生抽，且起锅前再放盐更易尝出咸味。',
      cites: [6],
    },
    {
      topic: '控盐护心', title: '增加富钾蔬果助力血压平稳',
      body: '在肾功能正常前提下，日常多吃香蕉、菠菜、小白菜、蘑菇、土豆等富钾常见食材，有助于平衡高钠饮食。',
      cites: [6, 2],
    },
    // === 养胃护肠（3 条）===
    {
      topic: '养胃护肠', title: '消化偏弱时的三餐温润策略',
      body: '减少过烫、过辣、生冷与暴饮暴食，主食可适当选择软烂米粥、面条或蒸山药，细嚼慢咽，避免睡前 2 小时内进食。',
      cites: [1],
    },
    {
      topic: '养胃护肠', title: '膳食纤维要循序渐进补充',
      body: '突然大量吃粗粮或生蔬菜易引起腹胀，建议煮软烂后少量开始，同时保证饮水帮助肠道顺畅蠕动。',
      cites: [1],
    },
    {
      topic: '养胃护肠', title: '减少刺激性饮品空腹摄入',
      body: '浓茶、冰饮、咖啡及高度酒尽量避免空腹饮用；餐后温水或淡饮更利于保持胃肠舒适。',
      cites: [1],
    },
    // === 补铁与营养（3 条）===
    {
      topic: '补铁与营养', title: '日常家常怎么兼顾补铁与吸收？',
      body: '适量瘦红肉、动物瘦肉搭配富含维生素 C 的深色蔬菜（如西兰花、青椒、番茄）一起食用，有助于提高铁的吸收效率。',
      cites: [1, 2],
    },
    {
      topic: '补铁与营养', title: '饭后立刻喝浓茶会干扰铁吸收',
      body: '茶水中的鞣酸可能降低植物性铁的吸收，建议正餐与浓茶、咖啡间隔 1 小时左右。',
      cites: [1],
    },
    {
      topic: '补铁与营养', title: '深色绿叶菜与豆制品搭配互补',
      body: '菠菜、油菜先焯水去部分草酸，搭配肉丝或豆腐家常清炒，既补铁又兼顾蛋白质与维生素摄入。',
      cites: [2, 1],
    },
    // === 骨骼与钙质（3 条）===
    {
      topic: '骨骼与钙质', title: '奶、豆制品与绿叶菜的补钙组合',
      body: '每天摄入足量奶及奶制品（乳糖不耐可选酸奶/低乳糖奶），搭配北豆腐、小白菜、油菜等常见家常食材。',
      cites: [1, 2],
    },
    {
      topic: '骨骼与钙质', title: '适量晒太阳促进维生素 D 合成',
      body: '单纯补钙不够，日常适度户外日照（避免暴晒）有助于维生素 D 合成，帮助钙更好地沉积到骨骼。',
      cites: [1],
    },
    {
      topic: '骨骼与钙质', title: '减少过量高盐与高磷饮料摄入',
      body: '重咸饮食会增加尿钙排出，长期大量饮用碳酸饮料也不利于骨健康；保持清淡饮食与适量负重运动更可靠。',
      cites: [1, 6],
    },
    // === 熬夜与免疫（3 条）===
    {
      topic: '熬夜与免疫', title: '加班熬夜后次日怎么吃更容易恢复？',
      body: '避免用重油重辣宵夜或含糖饮料提神，次日优先补充优质蛋白、全谷物与新鲜蔬果，多喝温水并尽快恢复规律作息。',
      cites: [1, 4],
    },
    {
      topic: '熬夜与免疫', title: '保证优质蛋白和维生素摄入',
      body: '鸡蛋、鱼虾、瘦肉、奶类和新鲜果蔬是支持身体正常免疫功能的基础，规律三餐比盲目吃补品更实在。',
      cites: [1],
    },
    {
      topic: '熬夜与免疫', title: '午后减少咖啡因以免影响当晚睡眠',
      body: '咖啡因代谢时间较长，建议下午 2–3 点后避免浓茶与咖啡，改喝温水或无咖啡因花草茶。',
      cites: [1],
    },
  ];

  const savedData = loadPersistedProfile();

  // 滑动防重复冷却窗口（默认 3 天：当天三餐内不重样 + 连续 1–2 天不重复，过期可自然回归）
  const COOLDOWN_DAYS = 3;

  // 原型状态
  const state = {
    activeTab: 'box', // box | knowledge | history
    subView: null,    // null | detail | profile
    openedToday: false,
    activeMeal: defaultMealByClock(),
    activeDishIdx: 0,
    todayPlan: null,  // { breakfast: [id], lunch: [id, id, id], dinner: [id, id, id] }
    recentHistory: new Map([
      // 模拟昨天（daysAgo=1）吃过的菜品，今天优先避开，但过 3 天后仍可正常推荐
      ['b-sc-2', 1],
      ['m-sc-2', 1],
      ['v-sc-2', 1],
      ['s-sc-3', 1],
    ]),
    favorites: new Set(['m-sc-1']),
    history: [
      { date: '12-30（昨天）', meals: { breakfast: ['b-sc-2'], lunch: ['m-sc-2', 'v-sc-2', 's-sc-3'], dinner: ['m-sc-4', 'v-sc-4', 's-sc-2'] } },
    ],
    detailRecipeId: null,
    checkedSteps: {},
    historyMode: 'days', // days | favs
    knowledgeFilter: '全部',
    drawerOpen: false,
    customKnowledge: loadCustomKnowledge(),
    drawerSearchQuery: '',
    offlineSim: false,
    imgFailSim: false,
    custom: {
      region: savedData?.custom?.region || [],
      goals: savedData?.custom?.goals || [],
      restrictions: savedData?.custom?.restrictions || [],
      servings: savedData?.custom?.servings || [],
      difficulties: savedData?.custom?.difficulties || [],
    },
    removed: {
      region: savedData?.removed?.region || [],
      goals: savedData?.removed?.goals || [],
      restrictions: savedData?.removed?.restrictions || [],
      servings: savedData?.removed?.servings || [],
      difficulties: savedData?.removed?.difficulties || [],
    },
    profile: {
      region: savedData?.profile?.region || '四川地区',
      goals: savedData?.profile?.goals || ['控嘌呤/高尿酸', '脂肪肝防护'],
      restrictions: savedData?.profile?.restrictions || ['不吃内脏'],
      servings: savedData?.profile?.servings || '2–4 人家庭',
      difficulty: savedData?.profile?.difficulty || '家常30–40分',
    },
  };

  function defaultMealByClock() {
    const h = new Date().getHours();
    if (h >= 5 && h < 11) return 'breakfast';
    if (h >= 11 && h < 16) return 'lunch';
    return 'dinner';
  }

  function el(id) { return document.getElementById(id); }

  function findRecipe(id) { return RECIPES.find(r => r.id === id); }

  function recipeSearchText(recipe) {
    const ings = recipe.ingredients.map(([n]) => n).join(' ');
    return `${recipe.title} ${recipe.region} ${recipe.tags.join(' ')} ${recipe.goals.join(' ')} ${recipe.reason} ${ings}`.toLowerCase();
  }

  function isAllowed(recipe) {
    const hay = recipeSearchText(recipe);
    return !state.profile.restrictions.some(tag => {
      if (recipe.avoidTags.includes(tag)) return true;
      const core = tag.replace(/^(不吃|忌|少吃|不要|过敏)/, '').trim();
      return core.length > 0 && hay.includes(core.toLowerCase());
    });
  }

  function scoreRecipe(recipe) {
    const hay = recipeSearchText(recipe);
    let score = 0;
    // 地区/口味匹配
    if (recipe.region === state.profile.region) score += 3;
    else {
      const rCore = state.profile.region.replace(/(地区|风味|家常|清润|清鲜|酸辣|醇厚|面食)$/g, '').trim();
      if (rCore && hay.includes(rCore.toLowerCase())) score += 2;
    }
    // 健康诉求多选综合匹配（含用户自定义诉求）
    for (const g of state.profile.goals) {
      if (recipe.goals.includes(g)) score += 3;
      else {
        const gCore = g.split('/')[0].trim();
        if (gCore && hay.includes(gCore.toLowerCase())) score += 2;
      }
    }
    // 烹饪难度/时长匹配
    if (state.profile.difficulty.includes('快手') && recipe.minutes <= 20) score += 2;
    else if (state.profile.difficulty.includes('家常') && recipe.minutes <= 40) score += 1;
    return score;
  }

  function isInCooldown(id) {
    const daysAgo = state.recentHistory.get(id);
    return daysAgo !== undefined && daysAgo < COOLDOWN_DAYS;
  }

  function pickForSlot(meal, slot, excludeIds = new Set()) {
    // 早餐只从 breakfast 选，午/晚餐的 主菜/素菜/汤品 可跨午晚餐池组合，保证一餐多菜且不重样
    let pool = RECIPES.filter(r =>
      r.slot === slot && (meal === 'breakfast' ? r.meal === 'breakfast' : r.meal !== 'breakfast') && isAllowed(r)
    );
    if (!pool.length) {
      pool = RECIPES.filter(r => r.slot === slot && (meal === 'breakfast' ? r.meal === 'breakfast' : r.meal !== 'breakfast'));
    }
    const notToday = pool.filter(r => !excludeIds.has(r.id));
    const cooledFresh = notToday.filter(r => !isInCooldown(r.id));
    const targetPool = cooledFresh.length ? cooledFresh : (notToday.length ? notToday : pool);
    const scored = targetPool.map(r => ({ r, score: scoreRecipe(r) })).sort((a, b) => b.score - a.score);
    const top = scored.slice(0, Math.min(2, scored.length));
    const chosen = top[Math.floor(Math.random() * top.length)].r;
    return chosen.id;
  }

  function buildMealPlan(meal, excludeIds = new Set()) {
    const used = new Set(excludeIds);
    // 灵活多菜搭配，不局限于固定「主菜/素菜/汤品」模板
    const count = meal === 'breakfast' ? 1 : 3;
    const pool = RECIPES.filter(r =>
      (meal === 'breakfast' ? r.meal === 'breakfast' : r.meal !== 'breakfast') && isAllowed(r)
    );
    const fallbackPool = RECIPES.filter(r =>
      meal === 'breakfast' ? r.meal === 'breakfast' : r.meal !== 'breakfast'
    );
    const sourcePool = pool.length >= count ? pool : fallbackPool;
    const list = [];
    for (let i = 0; i < count; i++) {
      const notUsed = sourcePool.filter(r => !used.has(r.id));
      const cooled = notUsed.filter(r => !isInCooldown(r.id));
      const candidates = cooled.length ? cooled : (notUsed.length ? notUsed : sourcePool);
      const scored = candidates.map(r => ({ r, score: scoreRecipe(r) + Math.random() * 1.6 }))
        .sort((a, b) => b.score - a.score);
      const chosen = scored[0].r;
      used.add(chosen.id);
      list.push(chosen.id);
    }
    return list;
  }

  function buildFullDayPlan(excludeIds = new Set()) {
    const used = new Set(excludeIds);
    const breakfast = buildMealPlan('breakfast', used);
    breakfast.forEach(id => used.add(id));
    const lunch = buildMealPlan('lunch', used);
    lunch.forEach(id => used.add(id));
    const dinner = buildMealPlan('dinner', used);
    return { breakfast, lunch, dinner };
  }

  function ensureTodayPlan() {
    if (!state.todayPlan) {
      state.todayPlan = buildFullDayPlan();
    }
  }

  function pickTip() {
    return TIPS.find(t => t.goals.some(g => state.profile.goals.includes(g))) || TIPS[TIPS.length - 1];
  }

  function renderDishArt(recipe) {
    if (state.imgFailSim) {
      return `
        <div class="dg-media-error">
          <div>🖼️ 配图加载失败（步骤仍可正常查看）</div>
          <button type="button" class="dg-action-icon-btn" aria-label="重试加载图片" title="重试" onclick="dietGuide.retryImages(event)">↻</button>
        </div>
      `;
    }
    const photoSrc = PHOTO_MAP[recipe.id];
    const [c1, c2, c3] = recipe.palette;
    const svgFallback = `
      <svg viewBox="0 0 320 168" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
        <defs>
          <linearGradient id="dg-g-${recipe.id}" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stop-color="${c1}" />
            <stop offset="100%" stop-color="${c3}" />
          </linearGradient>
        </defs>
        <rect width="320" height="168" fill="url(#dg-g-${recipe.id})" />
        <circle cx="272" cy="28" r="68" fill="${c2}" opacity="0.22" />
        <circle cx="160" cy="84" r="46" fill="#ffffff" opacity="0.92" />
        <circle cx="160" cy="84" r="39" fill="${c2}" opacity="0.6" />
        <text x="160" y="99" text-anchor="middle" font-size="40">${recipe.emoji}</text>
      </svg>
    `;
    const mediaHtml = photoSrc
      ? `<img src="${photoSrc}" alt="${recipe.title}" loading="lazy" onerror="this.outerHTML=\`${svgFallback.replace(/`/g, '').replace(/\n/g, '')}\`" />`
      : svgFallback;
    return `
      ${mediaHtml}
      <span class="dg-media-badge">${MEAL_META[recipe.meal].label} · ${recipe.minutes} 分钟</span>
      <span class="dg-media-source">${recipe.sourceLabel}</span>
    `;
  }

  function citeButtons(cites) {
    return cites.map(num =>
      `<button type="button" class="dg-cite-btn" title="查看权威出处" onclick="event.stopPropagation(); dietGuide.openSource(${num})">[${num}]</button>`
    ).join('');
  }

  function privacyMasked() {
    return typeof privateOverview !== 'undefined' && privateOverview;
  }

  function updateHomeBadge() {
    const badge = el('dg-status-badge');
    const sub = el('dg-home-sub');
    if (!badge || !sub) return;
    if (privacyMasked()) {
      badge.textContent = '今日已备';
      sub.textContent = '家常三餐 · 营养搭配';
      return;
    }
    if (state.offlineSim) {
      badge.textContent = '离线缓存';
    } else if (!state.openedToday) {
      badge.textContent = '待拆盲盒';
    } else {
      badge.textContent = `已开 · ${MEAL_META[state.activeMeal].label}`;
    }
    const g = state.profile.goals[0] ? ` · ${state.profile.goals[0].split('/')[0]}` : '';
    sub.textContent = `${state.profile.region.replace('地区', '')}${g}`;
  }

  function render() {
    const titleEl = el('dg-topbar-title');
    const bodyEl = el('dg-body');
    const navEl = el('dg-bottom-nav');
    const actionsEl = el('dg-topbar-actions');
    if (!titleEl || !bodyEl || !navEl) return;

    updateHomeBadge();

    if (state.subView === 'detail') {
      const r = findRecipe(state.detailRecipeId);
      titleEl.textContent = '详尽做法';
      navEl.hidden = true;
      actionsEl.innerHTML = `<button class="dg-icon-btn" type="button" aria-label="收藏菜谱" onclick="dietGuide.toggleFav('${r.id}')">${state.favorites.has(r.id) ? '❤️' : '🤍'}</button>`;
      bodyEl.innerHTML = renderDetailView(r);
      return;
    }

    if (state.subView === 'profile') {
      titleEl.textContent = '膳食档案';
      navEl.hidden = true;
      actionsEl.innerHTML = '';
      bodyEl.innerHTML = renderProfileView();
      return;
    }

    titleEl.textContent = '膳食指南';
    navEl.hidden = false;
    actionsEl.innerHTML = `
      <button class="dg-icon-btn" type="button" aria-label="膳食档案" title="膳食档案" onclick="dietGuide.openProfile()">⚙️</button>
    `;
    navEl.querySelectorAll('.dg-tab-btn').forEach(btn => {
      btn.classList.toggle('active', btn.dataset.tab === state.activeTab);
    });

    if (state.activeTab === 'box') {
      bodyEl.innerHTML = renderBoxTab();
      bindSwipeGestures();
    } else if (state.activeTab === 'knowledge') bodyEl.innerHTML = renderKnowledgeTab();
    else bodyEl.innerHTML = renderHistoryTab();
  }

  function renderOfflineBanner() {
    if (!state.offlineSim) return '';
    return `
      <div class="dg-offline-banner">
        <span>当前离线：展示已缓存盲盒与本地权威规则</span>
        <button type="button" onclick="dietGuide.toggleOffline()">重试联网</button>
      </div>
    `;
  }

  function renderRecipeDetailsBlocks(r) {
    const scale = state.profile.servings.startsWith('1') ? '（1 人食减半参考）' : '（2–4 人参考用量）';
    const stepsHtml = r.steps.map((s, idx) => {
      const key = `${r.id}-${idx}`;
      const done = !!state.checkedSteps[key];
      return `
        <div class="dg-step-item ${done ? 'done' : ''}" onclick="dietGuide.toggleStep('${key}')">
          <span class="dg-step-num">${done ? '✓' : idx + 1}</span>
          <span class="dg-step-text">${s}</span>
        </div>
      `;
    }).join('');
    return `
      <div class="card">
        <div class="dg-section-title">
          <span>食材清单</span>
          <span class="muted" style="font-size:11px;">${scale}</span>
        </div>
        <div class="dg-ing-list">
          ${r.ingredients.map(([n, q]) => `<div class="dg-ing-item"><span>${n}</span><span>${q}</span></div>`).join('')}
        </div>
      </div>
      <div class="card">
        <div class="dg-section-title">
          <span>详尽步骤</span>
          <span class="muted" style="font-size:11px;">轻点步骤打勾</span>
        </div>
        ${stepsHtml}
      </div>
      <div class="dg-disclaimer">提示：以上营养建议基于公开权威食养指南，仅供参考，不能替代临床医生诊断与治疗。${citeButtons(r.cites)}</div>
    `;
  }

  function renderBoxTab() {
    if (!state.openedToday) {
      const goalTags = privacyMasked()
        ? `<span class="dg-pill accent">家常三餐</span><span class="dg-pill">权威来源标注</span>`
        : [
            `<span class="dg-pill accent">${state.profile.region}</span>`,
            ...state.profile.goals.map(g => `<span class="dg-pill">${g}</span>`),
          ].join('');
      return `
        ${renderOfflineBanner()}
        <div class="dg-unopened-wrap">
          <div class="dg-blindbox-card" id="dg-blindbox-card" role="button" tabindex="0" onclick="dietGuide.openBlindBox()">
            <div class="dg-box-date">今日份 · 12 月 31 日</div>
            <div class="dg-box-emblem">🎁</div>
            <div class="dg-box-title">拆开今日三餐盲盒</div>
            <div class="dg-box-sub">午餐 / 晚餐多菜搭配 · 近 ${COOLDOWN_DAYS} 天防重复<br>基于《中国居民膳食指南》与多数据源规则筛选</div>
            <div class="dg-tag-row">${goalTags}</div>
            <div class="dg-box-cta">轻点拆开 ▸</div>
          </div>
          <div class="muted" style="text-align:center; font-size:11px;">近 ${COOLDOWN_DAYS} 天内不连吃重复菜 · 过冷却期可自然回归</div>
        </div>
      `;
    }

    ensureTodayPlan();
    const dishIds = state.todayPlan[state.activeMeal] || [];
    const safeIdx = Math.max(0, Math.min(state.activeDishIdx, dishIds.length - 1));
    state.activeDishIdx = safeIdx;
    const tip = pickTip();
    const mealsHtml = ['breakfast', 'lunch', 'dinner'].map(m => `
      <button type="button" class="dg-meal-btn ${state.activeMeal === m ? 'active' : ''}" onclick="dietGuide.selectMeal('${m}')">
        <span>${MEAL_META[m].label}</span>
        <small>${m === 'breakfast' ? '组合' : `${(state.todayPlan[m] || []).length} 道`}</small>
      </button>
    `).join('');

    const curRecipe = findRecipe(dishIds[safeIdx]);
    const dotsHtml = dishIds.length > 1
      ? `<div class="dg-dots-row" aria-label="左右滑动切换菜品">${dishIds.map((_, i) => `<span class="dg-dot-ind ${i === safeIdx ? 'active' : ''}" onclick="dietGuide.selectDish(${i})"></span>`).join('')}</div>`
      : '';

    const dishesHtml = curRecipe
      ? `
        <div class="dg-swipe-stage" id="dg-swipe-stage">
          <div class="dg-recipe-card">
            <div class="dg-dish-media">${renderDishArt(curRecipe)}</div>
            <div class="dg-recipe-body">
              <div class="dg-recipe-title-row">
                <div>
                  <div class="dg-recipe-title">${curRecipe.title}</div>
                  <div class="dg-recipe-meta">${state.profile.servings} · ${curRecipe.difficulty} · ${curRecipe.region}</div>
                </div>
                <div class="dg-pure-icon-actions">
                  <button type="button" class="dg-action-icon-btn" aria-label="换这道菜" title="换这道" onclick="dietGuide.swapDish('${state.activeMeal}', ${safeIdx})">🔄</button>
                  <button type="button" class="dg-action-icon-btn" aria-label="${state.favorites.has(curRecipe.id) ? '取消收藏' : '收藏做法'}" title="收藏" onclick="dietGuide.toggleFav('${curRecipe.id}')">${state.favorites.has(curRecipe.id) ? '❤️' : '🤍'}</button>
                </div>
              </div>
              <div class="dg-tag-row left">
                ${curRecipe.tags.map(t => `<span class="dg-pill accent">${t}</span>`).join('')}
              </div>
              <div class="dg-reason">${curRecipe.reason}${citeButtons(curRecipe.cites)}</div>
            </div>
          </div>
          ${dotsHtml}
          ${renderRecipeDetailsBlocks(curRecipe)}
        </div>
      `
      : '';

    return `
      ${renderOfflineBanner()}
      <div class="dg-meal-seg">${mealsHtml}</div>
      <div class="dg-tip-card">
        <div class="dg-tip-head">
          <span>💡 今日健康小贴士</span>
          <span>权威出处${citeButtons([tip.cite])}</span>
        </div>
        <div class="dg-tip-text">${tip.text}</div>
      </div>
      ${dishesHtml}
      <div class="dg-reroll-row">
        <span>近 ${COOLDOWN_DAYS} 天防重复 · 左右滑动换看</span>
        <button type="button" class="dg-action-icon-btn" style="width:34px;height:34px;" aria-label="整套重抽" title="整套重抽" onclick="dietGuide.confirmReroll()">↻</button>
      </div>
    `;
  }

  function renderDetailView(r) {
    return `
      ${renderOfflineBanner()}
      <div class="dg-recipe-card">
        <div class="dg-dish-media">${renderDishArt(r)}</div>
        <div class="dg-recipe-body">
          <div class="dg-recipe-title">${r.title}</div>
          <div class="dg-recipe-meta">${MEAL_META[r.meal].label} · 约 ${r.minutes} 分钟 · ${r.difficulty} · ${r.sourceLabel}</div>
          <div class="dg-tag-row left">${r.tags.map(t => `<span class="dg-pill accent">${t}</span>`).join('')}</div>
          <div class="dg-reason">${r.reason}${citeButtons(r.cites)}</div>
        </div>
      </div>
      ${renderRecipeDetailsBlocks(r)}
      <button type="button" class="dg-btn-primary" onclick="dietGuide.toggleFav('${r.id}')">${state.favorites.has(r.id) ? '已收藏到「我的收藏」' : '收藏这道家常做法'}</button>
    `;
  }

  function allKnowledge() {
    return [...KNOWLEDGE, ...state.customKnowledge];
  }

  function renderKnowledgeTab() {
    const items = allKnowledge();
    const topics = ['全部', ...new Set(items.map(k => k.topic))];
    const filtered = state.knowledgeFilter === '全部'
      ? items
      : items.filter(k => k.topic === state.knowledgeFilter);
    const drawerHtml = `
      <div class="dg-drawer-mask" ${state.drawerOpen ? '' : 'hidden'} onclick="dietGuide.toggleDrawer(false)">
        <div class="dg-drawer-panel" onclick="event.stopPropagation()">
          <div class="dg-drawer-head">
            <span>常识类别</span>
            <button type="button" class="dg-icon-btn" style="width:30px;height:30px;" aria-label="关闭抽屉" onclick="dietGuide.toggleDrawer(false)">✕</button>
          </div>
          <div class="dg-search-bar" style="padding:3px 4px 3px 10px; margin-bottom:2px;">
            <input type="text" id="dg-drawer-search-input" value="${state.drawerSearchQuery.replace(/"/g, '&quot;')}" maxlength="10" placeholder="联网搜类别，如：痛风"
                   onkeydown="if(event.key==='Enter') dietGuide.searchAndSaveCategory()" />
            <button type="button" class="dg-search-icon-btn" style="width:28px;height:28px;" aria-label="在线搜索并保存该类别到本地" onclick="dietGuide.searchAndSaveCategory()">🔍</button>
          </div>
          <div class="dg-drawer-scroll">
            ${topics.map(t => {
              const count = t === '全部' ? items.length : items.filter(k => k.topic === t).length;
              return `<button type="button" class="dg-drawer-item ${state.knowledgeFilter === t ? 'active' : ''}" onclick="dietGuide.selectKnowledgeTopic('${t.replace(/'/g, "\\'")}')">
                <span>${t}</span>
                <small class="muted">${count}</small>
              </button>`;
            }).join('')}
          </div>
        </div>
      </div>
    `;
    return `
      <div class="dg-knowledge-header">
        <div class="dg-knowledge-cat-label">
          <button type="button" class="dg-icon-btn" style="width:36px;height:36px;" aria-label="切换常识类别" title="切换类别" onclick="dietGuide.toggleDrawer(true)">☰</button>
          <span>${state.knowledgeFilter} <small class="muted" style="font-weight:500;">(${filtered.length})</small></span>
        </div>
      </div>
      ${filtered.map(k => `
        <div class="dg-knowledge-card">
          <div class="dg-tag-row left"><span class="dg-pill cyan">${k.topic}</span>${k.localSaved ? `<span class="dg-pill accent">已存本地</span>` : ''}</div>
          <div class="dg-knowledge-title">${k.title}</div>
          <div class="dg-knowledge-body">${k.body}</div>
          <div class="dg-reroll-row" style="padding-top:4px;">
            <span style="font-size:10.5px;">权威出处：${citeButtons(k.cites)}</span>
            <span style="font-size:10.5px;">仅供科普参考</span>
          </div>
        </div>
      `).join('')}
      <div class="dg-disclaimer">所有健康与膳食知识均注明正规发布机构与文档来源；如有急性发作或慢性病用药调整，请遵医嘱。</div>
      ${drawerHtml}
    `;
  }

  function renderHistoryTab() {
    const favList = [...state.favorites].map(id => findRecipe(id)).filter(Boolean);
    const body = state.historyMode === 'days'
      ? `
        <div class="card" style="display:flex; justify-content:space-between; align-items:center;">
          <div>
            <div style="font-size:13px; font-weight:700;">近期防重冷却：近 ${COOLDOWN_DAYS} 天</div>
            <div class="muted" style="font-size:11px;">避开当天与近 1–2 天吃过的菜，过冷却期可自然回归</div>
          </div>
          <button type="button" class="dg-text-link" onclick="dietGuide.resetSeen()">重置冷却</button>
        </div>
        ${state.history.map(h => `
          <div class="card" style="display:flex; flex-direction:column; gap:7px;">
            <div style="font-size:12px; font-weight:700; color:var(--accent);">${h.date}</div>
            ${['breakfast', 'lunch', 'dinner'].map(m => {
              const ids = Array.isArray(h.meals[m]) ? h.meals[m] : [h.meals[m]];
              return ids.map(id => {
                const r = findRecipe(id);
                if (!r) return '';
                return `<div class="dg-list-row" style="padding:8px 10px;" onclick="dietGuide.openDetail('${r.id}')">
                  <div class="dg-list-row-info">
                    <div class="dg-list-row-title">${r.emoji} ${r.title}</div>
                    <div class="dg-list-row-sub">${MEAL_META[m].label} · ${r.slot} · ${r.minutes} 分钟</div>
                  </div>
                  <span class="muted">›</span>
                </div>`;
              }).join('');
            }).join('')}
          </div>
        `).join('')}
      `
      : (favList.length
        ? favList.map(r => `
          <div class="dg-list-row" onclick="dietGuide.openDetail('${r.id}')">
            <div class="dg-list-row-info">
              <div class="dg-list-row-title">${r.emoji} ${r.title}</div>
              <div class="dg-list-row-sub">${MEAL_META[r.meal].label} · ${r.region} · ${r.sourceLabel}</div>
            </div>
            <button type="button" class="dg-text-link" style="color:var(--rose);" onclick="event.stopPropagation(); dietGuide.toggleFav('${r.id}')">移除</button>
          </div>
        `).join('')
        : `<div class="card" style="text-align:center; padding:26px 14px;" class="muted">还没有收藏的菜谱</div>`);

    return `
      <div class="dg-meal-seg" style="grid-template-columns:1fr 1fr;">
        <button type="button" class="dg-meal-btn ${state.historyMode === 'days' ? 'active' : ''}" onclick="dietGuide.setHistoryMode('days')">往日盲盒</button>
        <button type="button" class="dg-meal-btn ${state.historyMode === 'favs' ? 'active' : ''}" onclick="dietGuide.setHistoryMode('favs')">我的收藏 (${favList.length})</button>
      </div>
      ${body}
    `;
  }

  // 长按定时器，用于所有设置标签的长按删除（无右上角 × 角标）
  let longPressTimer = null;
  let longPressFired = false;

  function clearLongPress() {
    if (longPressTimer) {
      clearTimeout(longPressTimer);
      longPressTimer = null;
    }
  }

  function renderChip(group, label, isSelected, onClickExpr) {
    const safeLabel = label.replace(/'/g, "\\'");
    return `<button type="button" class="dg-opt-chip ${isSelected ? 'active' : ''}"
      onpointerdown="dietGuide.startChipPress('${group}', '${safeLabel}')"
      onpointerup="dietGuide.endChipPress()"
      onpointerleave="dietGuide.endChipPress()"
      onpointercancel="dietGuide.endChipPress()"
      oncontextmenu="event.preventDefault(); dietGuide.confirmDeleteLabel('${group}', '${safeLabel}');"
      onclick="if(dietGuide.consumeLongPress()) return; ${onClickExpr}">${label}</button>`;
  }

  function renderSectionHeader(title, group, hint = '') {
    return `
      <div class="dg-section-title" style="margin-bottom:8px;">
        <span>${title}${hint ? ` <small class="muted" style="font-weight:500;">${hint}</small>` : ''}</span>
        <button type="button" class="dg-section-add-btn" aria-label="新增${title}" title="新增" onclick="dietGuide.openAddModal('${group}', '${title}')">＋</button>
      </div>
    `;
  }

  function renderProfileView() {
    return `
      <div class="muted" style="font-size:11px; padding:0 2px;">轻点选中/取消 · 长按任意标签可删除 · 新增限 ${MAX_CUSTOM_LEN} 字</div>
      <div class="card">
        ${renderSectionHeader('地区 / 口味偏好', 'region')}
        <div class="dg-option-grid">
          ${allOptions('region').map(r => renderChip('region', r, state.profile.region === r, `dietGuide.setRegion('${r.replace(/'/g, "\\'")}')`)).join('')}
        </div>
      </div>
      <div class="card">
        ${renderSectionHeader('健康诉求', 'goals', '多选')}
        <div class="dg-option-grid">
          ${allOptions('goals').map(g => renderChip('goals', g, state.profile.goals.includes(g), `dietGuide.toggleGoal('${g.replace(/'/g, "\\'")}')`)).join('')}
        </div>
      </div>
      <div class="card">
        ${renderSectionHeader('忌口与过敏源', 'restrictions', '多选')}
        <div class="dg-option-grid">
          ${allOptions('restrictions').map(t => renderChip('restrictions', t, state.profile.restrictions.includes(t), `dietGuide.toggleRestriction('${t.replace(/'/g, "\\'")}')`)).join('')}
        </div>
      </div>
      <div class="card">
        ${renderSectionHeader('用餐人数', 'servings')}
        <div class="dg-option-grid">
          ${allOptions('servings').map(s => renderChip('servings', s, state.profile.servings === s, `dietGuide.setServings('${s.replace(/'/g, "\\'")}')`)).join('')}
        </div>
      </div>
      <div class="card">
        <div class="dg-section-title" style="margin-bottom:8px;"><span>烹饪难度</span></div>
        <div class="dg-option-grid">
          ${allOptions('difficulties').map(d => renderChip('difficulties', d, state.profile.difficulty === d, `dietGuide.setDifficulty('${d.replace(/'/g, "\\'")}')`)).join('')}
        </div>
      </div>
      <button type="button" class="dg-btn-primary" onclick="dietGuide.saveProfileAndBack()">保存并综合重新推荐</button>
    `;
  }

  function bindSwipeGestures() {
    const stage = el('dg-swipe-stage');
    if (!stage) return;
    let startX = 0;
    let startY = 0;
    let tracking = false;
    stage.addEventListener('pointerdown', (e) => {
      if (e.target.closest('button, input')) return;
      startX = e.clientX;
      startY = e.clientY;
      tracking = true;
    });
    stage.addEventListener('pointerup', (e) => {
      if (!tracking) return;
      tracking = false;
      const dx = e.clientX - startX;
      const dy = e.clientY - startY;
      if (Math.abs(dx) > 48 && Math.abs(dx) > Math.abs(dy) * 1.4) {
        if (dx < 0) dietGuide.stepDish(1);
        else dietGuide.stepDish(-1);
      }
    });
    stage.addEventListener('pointercancel', () => { tracking = false; });
  }

  function showModal({ title, body, url = null, confirmText = null, onConfirm = null, center = false }) {
    const mask = el('dg-modal-mask');
    if (!mask) return;
    mask.classList.toggle('center', center);
    mask.hidden = false;
    mask.innerHTML = `
      <div class="dg-modal-sheet" onclick="event.stopPropagation()">
        <div class="dg-modal-title">${title}</div>
        <div class="dg-modal-body">${body}</div>
        ${url ? `<div class="muted" style="font-size:11px; word-break:break-all;">原文参考：${url}</div>` : ''}
        <div class="dg-modal-actions">
          <button type="button" class="dg-modal-text-btn" onclick="dietGuide.closeModal()">${confirmText ? '取消' : '知道了'}</button>
          ${confirmText ? `<button type="button" class="dg-modal-text-btn primary" id="dg-modal-confirm">${confirmText}</button>` : ''}
        </div>
      </div>
    `;
    if (confirmText && onConfirm) {
      el('dg-modal-confirm').onclick = () => {
        closeModal();
        onConfirm();
      };
    }
  }

  function closeModal() {
    const mask = el('dg-modal-mask');
    if (mask) mask.hidden = true;
  }

  return {
    pageId,
    open() {
      state.subView = null;
      render();
    },
    back() {
      if (state.subView) {
        state.subView = null;
        render();
        return;
      }
      goTo('page-home');
    },
    setTab(tab) {
      state.activeTab = tab;
      state.subView = null;
      render();
    },
    openBlindBox() {
      const card = el('dg-blindbox-card');
      if (card) card.classList.add('opening');
      setTimeout(() => {
        state.openedToday = true;
        ensureTodayPlan();
        render();
        if (typeof showToast === 'function') showToast('已拆开今日早 / 中 / 晚三餐盲盒');
      }, 360);
    },
    resetBlindBox() {
      state.openedToday = false;
      state.todayPlan = null;
      state.activeTab = 'box';
      state.subView = null;
      goTo(pageId);
      render();
    },
    selectMeal(meal) {
      state.activeMeal = meal;
      state.activeDishIdx = 0;
      render();
    },
    selectDish(idx) {
      state.activeDishIdx = idx;
      render();
    },
    stepDish(delta) {
      const list = state.todayPlan?.[state.activeMeal] || [];
      if (list.length <= 1) return;
      const next = state.activeDishIdx + delta;
      if (next >= 0 && next < list.length) {
        state.activeDishIdx = next;
        render();
      }
    },
    swapDish(meal, idx) {
      if (state.offlineSim) {
        if (typeof showToast === 'function') showToast('当前离线，暂时无法联网换菜');
        return;
      }
      const list = state.todayPlan[meal];
      const curId = list[idx];
      const curDish = findRecipe(curId);
      const exclude = new Set([
        ...state.todayPlan.breakfast,
        ...state.todayPlan.lunch,
        ...state.todayPlan.dinner,
      ]);
      const next = pickForSlot(meal, curDish.slot, exclude);
      list[idx] = next;
      render();
      if (typeof showToast === 'function') showToast(`已更换${curDish.slot}为「${findRecipe(next).title}」`);
    },
    confirmReroll() {
      showModal({
        title: '重新抽取今日三餐？',
        body: `将按当前档案重新抽取早餐、午餐（3 道）与晚餐（3 道），并避开当天与近 1–2 天刚吃过的菜品。`,
        confirmText: '确认重抽',
        center: true,
        onConfirm: () => {
          const prev = new Set([
            ...state.todayPlan.breakfast,
            ...state.todayPlan.lunch,
            ...state.todayPlan.dinner,
          ]);
          state.todayPlan = buildFullDayPlan(prev);
          render();
          if (typeof showToast === 'function') showToast('已重抽今日三餐组合');
        },
      });
    },
    openDetail(id) {
      state.detailRecipeId = id;
      state.subView = 'detail';
      render();
    },
    openProfile() {
      state.subView = 'profile';
      render();
    },
    saveProfileAndBack() {
      savePersistedProfile();
      state.subView = null;
      if (state.openedToday) {
        state.todayPlan = buildFullDayPlan();
      }
      render();
      if (typeof showToast === 'function') showToast('膳食档案已保存并记忆');
    },
    toggleFav(id) {
      if (state.favorites.has(id)) state.favorites.delete(id);
      else state.favorites.add(id);
      render();
    },
    toggleStep(key) {
      state.checkedSteps[key] = !state.checkedSteps[key];
      render();
    },
    setKnowledgeFilter(topic) {
      state.knowledgeFilter = topic;
      render();
    },
    toggleDrawer(open) {
      state.drawerOpen = open;
      render();
    },
    selectKnowledgeTopic(topic) {
      state.knowledgeFilter = topic;
      state.drawerOpen = false;
      render();
    },
    searchAndSaveCategory() {
      const val = el('dg-drawer-search-input')?.value?.trim();
      if (!val) return;
      if (state.offlineSim) {
        if (typeof showToast === 'function') showToast('当前离线，无法联网搜索新类别');
        return;
      }
      state.drawerSearchQuery = '';
      const exists = allKnowledge().some(k => k.topic === val);
      if (!exists) {
        const added = [
          {
            topic: val,
            title: `「${val}」日常饮食核心原则（联网检索 · 本地已存）`,
            body: `以《中国居民膳食指南》为基础，优先保障日常食物多样与均衡配比，结合「${val}」相关权威食养规范合理安排三餐。`,
            cites: [1],
            localSaved: true,
          },
          {
            topic: val,
            title: `「${val}」家常食材选择与烹调建议`,
            body: '尽量使用常见新鲜食材，减少油炸、重盐与添加糖，多采用蒸、煮、快炒方式，并在必要时核对官方最新指南原文。',
            cites: [1, 2],
            localSaved: true,
          },
          {
            topic: val,
            title: `「${val}」常见误区与就医边界`,
            body: '饮食调理属于日常辅助管理，不能替代专业临床诊断与药物治疗；若症状持续或加重，请及时前往正规医院评估。',
            cites: [1],
            localSaved: true,
          },
        ];
        state.customKnowledge = [...state.customKnowledge, ...added];
        saveCustomKnowledge(state.customKnowledge);
        if (typeof showToast === 'function') showToast(`已联网获取「${val}」并保存至本地`);
      }
      state.knowledgeFilter = val;
      state.drawerOpen = false;
      render();
    },
    setHistoryMode(mode) {
      state.historyMode = mode;
      render();
    },
    setRegion(r) { state.profile.region = r; savePersistedProfile(); render(); },
    toggleGoal(g) {
      const i = state.profile.goals.indexOf(g);
      if (i >= 0) state.profile.goals.splice(i, 1);
      else state.profile.goals.push(g);
      savePersistedProfile();
      render();
    },
    toggleRestriction(t) {
      const i = state.profile.restrictions.indexOf(t);
      if (i >= 0) state.profile.restrictions.splice(i, 1);
      else state.profile.restrictions.push(t);
      savePersistedProfile();
      render();
    },
    setServings(s) { state.profile.servings = s; savePersistedProfile(); render(); },
    setDifficulty(d) { state.profile.difficulty = d; savePersistedProfile(); render(); },
    startChipPress(group, label) {
      clearLongPress();
      longPressFired = false;
      longPressTimer = setTimeout(() => {
        longPressFired = true;
        this.confirmDeleteLabel(group, label);
      }, 450);
    },
    endChipPress() {
      clearLongPress();
    },
    consumeLongPress() {
      if (longPressFired) {
        longPressFired = false;
        return true;
      }
      return false;
    },
    openAddModal(group, title) {
      showModal({
        title: `新增${title}`,
        body: `
          <div style="font-size:11.5px; color:var(--muted); margin-bottom:8px;">最多 ${MAX_CUSTOM_LEN} 个字，新增后自动选中并记忆</div>
          <input type="text" id="dg-modal-add-input" class="dg-add-input" style="width:100%;" maxlength="${MAX_CUSTOM_LEN}" placeholder="不超过 ${MAX_CUSTOM_LEN} 字"
                 onkeydown="if(event.key==='Enter') document.getElementById('dg-modal-confirm')?.click()" />
        `,
        confirmText: '确认新增',
        center: true,
        onConfirm: () => {
          const val = el('dg-modal-add-input')?.value?.trim().slice(0, MAX_CUSTOM_LEN);
          if (!val) return;
          if (!allOptions(group).includes(val)) {
            state.removed[group] = (state.removed[group] || []).filter(item => item !== val);
            if (!state.custom[group].includes(val)) state.custom[group].push(val);
          }
          if (group === 'region') state.profile.region = val;
          else if (group === 'goals' && !state.profile.goals.includes(val)) state.profile.goals.push(val);
          else if (group === 'restrictions' && !state.profile.restrictions.includes(val)) state.profile.restrictions.push(val);
          else if (group === 'servings') state.profile.servings = val;
          else if (group === 'difficulties') state.profile.difficulty = val;
          savePersistedProfile();
          render();
          if (typeof showToast === 'function') showToast(`已新增并记住「${val}」`);
        },
      });
      setTimeout(() => el('dg-modal-add-input')?.focus(), 60);
    },
    confirmDeleteLabel(group, val) {
      showModal({
        title: '删除该设置标签？',
        body: `确认移除「${val}」吗？删除后会从推荐偏好中移除并保持记忆。`,
        confirmText: '确认删除',
        center: true,
        onConfirm: () => {
          state.custom[group] = (state.custom[group] || []).filter(item => item !== val);
          if (!state.removed[group].includes(val)) state.removed[group].push(val);
          const fallback = allOptions(group);
          if (group === 'region' && state.profile.region === val) state.profile.region = fallback[0] || '';
          else if (group === 'goals') state.profile.goals = state.profile.goals.filter(item => item !== val);
          else if (group === 'restrictions') state.profile.restrictions = state.profile.restrictions.filter(item => item !== val);
          else if (group === 'servings' && state.profile.servings === val) state.profile.servings = fallback[0] || '';
          else if (group === 'difficulties' && state.profile.difficulty === val) state.profile.difficulty = fallback[0] || '';
          savePersistedProfile();
          render();
          if (typeof showToast === 'function') showToast(`已删除「${val}」`);
        },
      });
    },
    resetSeen() {
      showModal({
        title: '重置近 3 天防重复冷却？',
        body: '重置后昨天吃过的家常菜也会立刻回到候选池中。',
        confirmText: '确认重置',
        center: true,
        onConfirm: () => {
          state.recentHistory.clear();
          render();
        },
      });
    },
    openSource(num) {
      const s = SOURCES[num];
      if (!s) return;
      showModal({
        title: `权威来源 [${num}]`,
        body: `<strong style="color:var(--text);">${s.title}</strong><br>${s.org} · ${s.year}<br><br>${s.summary}`,
        url: s.url,
      });
    },
    closeModal,
    toggleOffline(btn) {
      state.offlineSim = !state.offlineSim;
      if (btn) btn.textContent = state.offlineSim ? '🌐 膳食网络：离线缓存' : '🌐 膳食网络：在线';
      render();
    },
    toggleImgFail(btn) {
      state.imgFailSim = !state.imgFailSim;
      if (btn) btn.textContent = state.imgFailSim ? '🖼️ 膳食配图：模拟失败' : '🖼️ 膳食配图：正常';
      render();
    },
    retryImages(e) {
      e?.stopPropagation();
      state.imgFailSim = false;
      const btn = el('sim-dg-img-btn');
      if (btn) btn.textContent = '🖼️ 膳食配图：正常';
      render();
    },
    syncHomeCard: updateHomeBadge,
  };
})();
