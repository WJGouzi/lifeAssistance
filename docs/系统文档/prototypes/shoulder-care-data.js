const shoulderCoaches = {
  lin: {name: '林舒', style: '温和沉稳', greeting: '你好，我是林舒。慢一点，咱们稳稳地练。'},
  zhou: {name: '周晴', style: '明快轻盈', greeting: '嗨，我是周晴！准备好了就来，我们一起活动一下。'},
  xu: {name: '许宁', style: '清晰稳健', greeting: '你好，我是许宁。跟我的节奏，把每一下做稳。'}
};
const shoulderPacks = Object.entries(shoulderCoaches).map(([coach, info]) => ({
  id: 'shoulder-' + coach, coach, name: info.name, title: info.name + ' · ' + info.style, emoji: '🎙'
}));

const shoulderLessons = {
  chin: {title: '轻收下巴', view: '侧面', group: '颈前深层屈肌', action: '下巴轻收', release: '慢慢回正',
    sets: 2, reps: 6, move: 2, hold: 3, releaseSec: 2, settle: 1,
    setup: '目光平视，放松肩膀。', tip: '轻轻把下巴往后收并保持 3 秒，再回到自然位置。眼睛平视，避免明显低头或仰头。',
    caution: '出现头晕、刺痛、手臂串痛或手麻时立即停止。'},
  scap: {title: '肩胛轻收', view: '背面', group: '菱形肌与中下斜方肌', action: '肩胛轻收', release: '慢慢松开',
    sets: 2, reps: 6, move: 2, hold: 3, releaseSec: 2, settle: 1,
    setup: '坐稳，手臂自然放松。', tip: '看两侧肩胛轻轻向中间靠拢并保持 3 秒，再慢慢松开。留意肩膀高度，避免耸肩或挺腰。',
    caution: '出现刺痛、肩臂串痛或手麻时立即停止。'},
  chest: {title: '坐姿胸前舒展', view: '正面', group: '胸大肌与胸前肌群', action: '轻轻打开', release: '手臂放回',
    sets: 2, reps: 5, move: 2, hold: 4, releaseSec: 2, settle: 1,
    setup: '肩膀放松，双手抬到舒服的低位。', tip: '双手轻轻向两侧打开并保持轻柔牵拉 4 秒，再慢慢放回。避免耸肩、掀肋骨或过度后仰。',
    caution: '出现胸痛、压迫、气短或肩部疼痛时立即停止。'},
  roll: {title: '肩部慢绕', view: '正面', group: '上斜方肌与肩袖周边', action: '肩部慢绕', release: '回到自然位',
    sets: 2, reps: 6, rollSec: 3, rollSettle: 1.5,
    steps: ['两臂自然放松', '两肩轻轻向上、向后', '两肩回到自然位置'],
    tip: '从肩线看小幅连续绕动，手臂和头保持自然，避免快速甩动。',
    caution: '出现肩部刺痛、手臂串痛、麻木或胸部不适时立即停止。'},
  turn: {title: '轻柔左右转头', view: '正面', group: '颈侧肌群（胸锁乳突肌）', action: '轻轻转头', release: '慢慢回正',
    sets: 2, reps: 8, bilateral: true, move: 2, hold: 2, releaseSec: 2, settle: 1,
    steps: ['目光平视，肩线朝前', '转向一侧停 2 秒，回到正中', '停稳后换边，每组左右各 4 次'],
    tip: '用肩线作参照，留意头和肩的方向，两侧只做舒适范围。',
    caution: '出现头晕、眼花、恶心、刺痛或手麻时立即停止。'},
  back: {title: '坐姿上背转动', view: '斜前方', group: '胸椎旁与上背旋转肌群', action: '轻转上背', release: '慢慢回正',
    sets: 2, reps: 8, bilateral: true, move: 2, hold: 2, releaseSec: 2, settle: 1,
    steps: ['脚踩稳，手臂轻抱', '上半身和头一起转并停 2 秒', '回正停稳换边，每组左右各 4 次'],
    tip: '从正面观察骨盆和双膝是否稳定，上半身和头同步转动。',
    caution: '出现明显疼痛、胸部不适、手麻或头晕时立即停止。'},
  nod: {title: '靠墙轻点头', view: '侧面', group: '颈前深层屈肌', action: '轻轻点头', release: '慢慢回正',
    sets: 2, reps: 6, move: 2, hold: 3, releaseSec: 2, settle: 1,
    tip: '上背靠稳，后脑轻靠墙面或软垫。做小幅点头并保持 3 秒，再慢慢回正，保持肩膀放松。',
    caution: '引起颈痛加重、头晕、手臂串痛或新发手麻时立即停止。'},
  raise: {title: '交替向前抬臂', view: '斜前方', group: '三角肌前束', action: '手臂向前抬', release: '慢慢放下',
    sets: 2, reps: 8, bilateral: true, move: 2, hold: 1.5, releaseSec: 2, settle: 1,
    tip: '坐稳，空手交替向前抬臂，在舒适高度停 1.5 秒，最高到肩平，每组左右各 4 次。',
    caution: '抬臂引起明显夹痛、串痛或麻木时立即停止。'},
  wall: {title: '墙面俯卧撑', view: '侧面', group: '胸大肌与三角肌前束', action: '屈肘靠近', release: '轻轻推回',
    sets: 2, reps: 8, move: 2, hold: 1, releaseSec: 2, settle: 1,
    tip: '双手在胸口高度与肩同宽撑墙，双脚站稳。弯肘靠近墙面停 1 秒，再轻轻推回，头和躯干一起移动。',
    caution: '出现胸痛、压迫、异常气短或明显肩腕痛时立即停止。'}
};

const shoulderTrainingPlans = {
  neck: {name:'颈肩基础', lessons:['roll','scap','chin','turn','back','chest']},
  front: {name:'前侧肌群', lessons:['chin','nod','raise','wall','chest']},
  balanced: {name:'颈肩综合', lessons:['roll','scap','chin','turn','back','chest','nod','raise','wall']}
};

const shoulderTiming = {sets:2, reps:6, move:2, hold:3, release:2, settle:1, roll:3, rollSettle:1.5, rest:10, transition:10};


const shoulderHandbook = {
  desk: {
    group: '办公与屏幕', title: '把工位调顺手', summary: '屏幕、键鼠和前臂支撑',
    description: '先把常用屏幕放在正前方，再调桌椅和键鼠的位置。看屏幕时留意自己是否总在探头、侧转或耸肩。',
    tags: ['屏幕位置','前臂支撑','座椅'], photo: 'desk', points: [[88,29],[53,73],[14,57]],
    checks: [['先调屏幕','让视线自然落在屏幕上。字太小时可先调大字号。'],
      ['再调键鼠','把常用键鼠拿近，让前臂在舒服的位置有支撑。']],
    sources: [['北京市卫生健康委 · 北京清华长庚医院肩颈科普','https://wjw.beijing.gov.cn/bmfw_20143/jkzs/jksh/202204/t20220415_2678031.html']]
  },
  phone: {
    group: '办公与屏幕', title: '看手机时给手臂找支撑', summary: '托手肘与用支架',
    description: '把设备挪到看得清又舒服的位置。阅读时间较长时，可用桌面支架，或把手肘靠在桌边。',
    tags: ['托住手肘','用支架'], photo: 'phone', points: [[77,68],[29,76]],
    checks: [['留意肩膀','调整支撑，避免抬着肩膀长时间拿手机。'],
      ['换一种姿势','看完一段先放下设备，活动一下。']],
    sources: [['国家卫生健康委 · 久坐与低头人群的肩颈指导','https://public.zhengzhou.gov.cn/D3402Y/10161018.jhtml']]
  },
  break: {
    group: '办公与屏幕', title: '给久坐留个活动间隙', summary: '换姿势、起身和走动',
    description: '选一个容易记住的工作间隙，先换姿势，再起身或走几步。开会、通勤和伏案都可以找自己的节奏。',
    tags: ['换个姿势','起身','走几步'], photo: 'break', points: [[22,62],[48,64],[74,88]],
    checks: [['选个自然节点','例如读完一份文件或开完一次会，离开座位活动一下。'],
      ['分开设置提醒','在活动提醒里为方便中断久坐的时段分别设置。']],
    sources: [['北京市中医药管理局 · 如何减少久坐','https://zyj.beijing.gov.cn/sy/whkp/202511/t20251110_4267875.html']]
  },
  sleep: {
    group: '睡眠与恢复', title: '试着找合适的枕头支撑', summary: '对照仰卧和侧卧',
    description: '仰卧看头颈有没有舒服的承托。侧卧看枕头能否填上肩与头之间的空隙，让头颈和躯干大致连成一线。',
    tags: ['仰卧','侧卧','偏高'],
    checks: [['看压下去后的高度','把头枕上去再判断，床垫下陷和枕头软硬都会影响支撑。'],
      ['留意反复痛醒','颈肩痛反复痛醒、持续或加重时，可查看就医提示。']],
    sources: [['北京市卫生健康委 · 缓解颈肩痛选好枕头','https://wjw.beijing.gov.cn/bmfw_20143/jkzs/jksh/202310/t20231011_3275456.html']]
  },
  motion: {
    group: '认识肩颈与活动', title: '分清转头和上背转动', summary: '三维对照头部和肩线',
    description: '转头时主要看头部朝向。转身时肩线也会改变。用图示比较这两种动作。',
    tags: ['转头','转身'],
    checks: [['观察肩线','点「转头」或「转身」，看两边肩膀有没有一起转。'],
      ['保持轻柔','在舒适范围内轻柔活动。出现新发或明显加重的不适时先停练。']],
    sources: [['国家卫生健康委 · 肩颈放松与胸背舒展','https://public.zhengzhou.gov.cn/D3402Y/10161018.jhtml']]
  },
  front: {
    group: '认识肩颈与活动', title: '颈前、肩前和胸前怎么练', summary: '用三维示范看清点头、抬臂和推墙',
    description: '用侧面观察点头的幅度，用斜前方看抬臂时的肩线，再从侧面看推墙时头和躯干的位置。',
    checks: [['颈前深层屈肌',shoulderLessons.nod.tip],['三角肌前束',shoulderLessons.raise.tip],
      ['胸前肌群',shoulderLessons.wall.tip],
      ['出现不适','如果动作引起明显疼痛或症状加重，先停下。原因未明的胸前不适应先就医评估。']],
    sources: [
      ['济宁市体育局 · 颈前深层屈肌科普','https://sport.jining.gov.cn/art/2017/12/20/art_3809_293624.html'],
      ['国家体育总局 · 墙式俯卧撑','https://www.sport.gov.cn/n20001280/n20001265/n20066978/c24858452/content.html'],
      ['国家体育总局健身气功管理中心 · 前抬臂的肌肉参与','https://www.sport.gov.cn/qgzx/n5407/c775170/content.html']
    ]
  },
  upper: {
    group: '认识肩颈与活动', title: '辨别胸前舒展与胸部不适', summary: '看起始位、打开位和停止提示',
    description: '观察双手打开时的肘部和肩线。胸前不适原因未明，或走路、爬楼时反复胸闷，应先就医评估。',
    tags: ['起始位','打开位'],
    checks: [['看动作范围','示意图可来回切换，留意双肘和双手的位置。'],
      ['留意异常不适','出现胸痛、压迫感或异常气短时先停，按急救提示处理。']],
    sources: [['国家卫生健康委 · 放松肩颈和舒展胸背','https://public.zhengzhou.gov.cn/D3402Y/10161018.jhtml'],
      ['北京市卫生健康委 · 胸痛的识别与处置','https://wjw.beijing.gov.cn/bmfw_20143/jkzs/jzjj/202211/t20221102_2850165.html']]
  },
  myths: {
    group: '认识肩颈与活动', title: '遇到酸紧时先做哪些调整', summary: '换姿势、找支撑和放小幅度',
    description: '久坐后酸紧时先换姿势，观察哪种支撑更舒服。练习幅度从小开始，避免用力掰颈或快速扭头。',
    tags: ['换姿势','找支撑','放小幅度'],
    checks: [['先减小幅度','动作越做越不舒服时，停下来确认体感。'],
      ['持续或反复就医','出现手麻、串痛或活动明显受限，按手册的就医提示处理。']],
    sources: [['国家卫生健康委 · 日常肩颈活动注意事项','https://public.zhengzhou.gov.cn/D3402Y/10161018.jhtml']]
  },
  urgent: {
    group: '停练和求助', title: '什么情况要停下、就医或拨打 120', summary: '按症状判断下一步',
    description: '训练中出现新的不适先停下，按症状选择求助方式。',
    tags: ['停练','就医','紧急求助'],
    checks: [['停止本场','手麻、串痛、刺痛或头晕在练中出现或加重，先停止训练并就医评估。'],
      ['立即求助','突然嘴歪、说话不清、一侧无力，或明显胸部压迫伴气短、冷汗，请拨打 120。']],
    sources: [['国家卫生健康委 · 脑卒中快速识别','https://www.nhc.gov.cn/cms-search/downFiles/8b6cbb73fb2d49c2bab32f5f3325fafa.pdf#page=3'],
      ['首都之窗 · 正确拨打 120','https://www.beijing.gov.cn/fuwu/bmfw/sy/jrts/202607/t20260713_4759730.html']]
  }
};
