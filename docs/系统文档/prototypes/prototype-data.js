// 课表取自 PcTrainerRepository，内置音色取自 voice-packs/manifest.json。
const trainingPlans = [
  {
    "id": "beginner",
    "tabLabel": "零基础",
    "name": "零基础入门",
    "headline": "仰卧屈膝过渡坐姿 · 建立盆底精准神经感知",
    "totalDays": 7,
    "stages": [
      {
        "start": 1,
        "end": 2,
        "title": "感知定位与神经募集",
        "posture": "仰卧屈膝",
        "exercises": [
          {
            "name": "呼吸热身唤醒",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 3,
            "relax": 5,
            "rest": 15
          },
          {
            "name": "基础慢收定位",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 8,
            "contract": 4,
            "relax": 6,
            "rest": 20
          },
          {
            "name": "轻度爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 8,
            "contract": 1,
            "relax": 3,
            "rest": 15
          },
          {
            "name": "逆向凯格尔深呼吸",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 8,
            "rest": 15
          }
        ]
      },
      {
        "start": 3,
        "end": 4,
        "title": "稳定节拍与呼吸配合",
        "posture": "仰卧屈膝",
        "exercises": [
          {
            "name": "呼吸热身唤醒",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 4,
            "relax": 5,
            "rest": 15
          },
          {
            "name": "仰卧爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 8,
            "contract": 1,
            "relax": 3,
            "rest": 15
          },
          {
            "name": "5s 稳定慢收耐力",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 8,
            "contract": 5,
            "relax": 6,
            "rest": 20
          },
          {
            "name": "逆向凯格尔深呼吸",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 8,
            "rest": 15
          }
        ]
      },
      {
        "start": 5,
        "end": 7,
        "title": "慢肌进阶与坐姿过渡",
        "posture": "仰卧/端坐",
        "exercises": [
          {
            "name": "呼吸热身唤醒",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 4,
            "relax": 5,
            "rest": 15
          },
          {
            "name": "坐姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 10,
            "contract": 1,
            "relax": 3,
            "rest": 15
          },
          {
            "name": "5s 慢肌进阶保持",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 8,
            "contract": 5,
            "relax": 7,
            "rest": 20
          },
          {
            "name": "逆向凯格尔深呼吸",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 8,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "专家审核 · 1:1.5 安全放松法则",
        "detail": "新手期收缩后必须配足 1.2–1.5 倍彻底放松时间，力度控制在 50–60%（RPE 5–6），严防盆底高张力。"
      },
      {
        "title": "爆发训练铁律",
        "detail": "爆发训练强调「快提快放、完全归零、绝不憋气」，严禁屏气向下推挤（Valsalva）。"
      },
      {
        "title": "逆向凯格尔安全口诀",
        "detail": "吸气时肋骨自然扩张，让盆底肌被动舒展下沉，零主动向下用力。"
      }
    ]
  },
  {
    "id": "week_activate",
    "tabLabel": "14天激活",
    "name": "14天激活计划",
    "headline": "仰卧→坐姿→站姿抗重力 · 快慢肌协同激活",
    "totalDays": 14,
    "stages": [
      {
        "start": 1,
        "end": 4,
        "title": "仰卧快慢肌协同建立",
        "posture": "仰卧",
        "exercises": [
          {
            "name": "呼吸热身唤醒",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 8,
            "contract": 4,
            "relax": 5,
            "rest": 15
          },
          {
            "name": "仰卧爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "5s 慢肌耐力主训",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 9,
            "contract": 5,
            "relax": 7,
            "rest": 20
          },
          {
            "name": "逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 8,
            "rest": 15
          }
        ]
      },
      {
        "start": 5,
        "end": 9,
        "title": "坐姿抗重力进阶",
        "posture": "端坐",
        "exercises": [
          {
            "name": "坐姿呼吸热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 8,
            "contract": 4,
            "relax": 5,
            "rest": 15
          },
          {
            "name": "坐姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "6s 坐姿抗重力耐力",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 9,
            "contract": 6,
            "relax": 8,
            "rest": 20
          },
          {
            "name": "逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 8,
            "rest": 15
          }
        ]
      },
      {
        "start": 10,
        "end": 14,
        "title": "站姿过渡与神经巩固",
        "posture": "坐姿/站姿",
        "exercises": [
          {
            "name": "阶梯呼吸预热",
            "kind": "LADDER",
            "sets": 1,
            "reps": 8,
            "contract": 4,
            "relax": 6,
            "rest": 15
          },
          {
            "name": "坐姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "7s 深度耐力保持",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 8,
            "contract": 7,
            "relax": 9,
            "rest": 25
          },
          {
            "name": "深度逆向放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 8,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "先爆发后耐力排序",
        "detail": "先在神经精力充沛时完成快肌「爆发训练」，再进入慢肌耐力主训，募集质量更高且不易代偿。"
      },
      {
        "title": "每周 5–6 练节奏",
        "detail": "建议每练 5–6 天安排 1 天纯逆向呼吸放松日，若出现会阴酸坠感或难以放松，应暂停收缩仅做呼吸舒展。"
      }
    ]
  },
  {
    "id": "month_challenge",
    "tabLabel": "1个月挑战",
    "name": "1个月挑战",
    "headline": "30 天超负荷进阶 · 坐姿/站姿抗重力全维度强化",
    "totalDays": 30,
    "stages": [
      {
        "start": 1,
        "end": 7,
        "title": "第一周 · 基础力量夯实",
        "posture": "坐姿",
        "exercises": [
          {
            "name": "呼吸热身唤醒",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 8,
            "contract": 4,
            "relax": 5,
            "rest": 15
          },
          {
            "name": "坐姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "6s 稳定慢收耐力",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 9,
            "contract": 6,
            "relax": 8,
            "rest": 20
          },
          {
            "name": "逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 8,
            "rest": 15
          }
        ]
      },
      {
        "start": 8,
        "end": 15,
        "title": "第二周 · 阶梯组合与抗重力",
        "posture": "坐姿/站姿",
        "exercises": [
          {
            "name": "阶梯组合预热",
            "kind": "LADDER",
            "sets": 2,
            "reps": 6,
            "contract": 4,
            "relax": 5,
            "rest": 15
          },
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "7s 抗重力耐力",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 8,
            "contract": 7,
            "relax": 9,
            "rest": 25
          },
          {
            "name": "逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 8,
            "rest": 15
          }
        ]
      },
      {
        "start": 16,
        "end": 23,
        "title": "第三周 · 高耐力与高频爆发",
        "posture": "站姿",
        "exercises": [
          {
            "name": "阶梯进阶激活",
            "kind": "LADDER",
            "sets": 2,
            "reps": 6,
            "contract": 4,
            "relax": 6,
            "rest": 15
          },
          {
            "name": "高频爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "8s 高耐力保持",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 8,
            "contract": 8,
            "relax": 10,
            "rest": 25
          },
          {
            "name": "逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 8,
            "rest": 15
          }
        ]
      },
      {
        "start": 24,
        "end": 30,
        "title": "第四周 · 巅峰综合与 20s 长耐力",
        "posture": "站姿",
        "exercises": [
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "金字塔递增保持",
            "kind": "PYRAMID",
            "sets": 3,
            "reps": 6,
            "contract": 9,
            "relax": 11,
            "rest": 25
          },
          {
            "name": "20s 亚极量长耐力",
            "kind": "SLOW_HOLD",
            "sets": 2,
            "reps": 2,
            "contract": 20,
            "relax": 25,
            "rest": 30
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 9,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "腹压反射 (The Knack)",
        "detail": "咳嗽、打喷嚏或搬重物前先用「爆发训练」瞬间预收 PC 肌，形成日常保护反射。"
      },
      {
        "title": "科学休息周期",
        "detail": "每连续训练 5–6 天建议安排 1 天纯逆向呼吸放松日；控制单课有效收缩 ≤65 次，质量优于堆量。"
      }
    ]
  },
  {
    "id": "endurance_challenge",
    "tabLabel": "耐力挑战",
    "name": "耐力挑战（30s专项）",
    "headline": "21 天长耐力进阶 · 从 15s 循序突破至 30s 稳定保持",
    "totalDays": 21,
    "stages": [
      {
        "start": 1,
        "end": 7,
        "title": "第一阶段 · 15s 亚极量耐力建立",
        "posture": "仰卧/坐姿",
        "exercises": [
          {
            "name": "呼吸热身唤醒",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 8,
            "contract": 4,
            "relax": 5,
            "rest": 15
          },
          {
            "name": "爆发训练神经激活",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "15s 持续耐力保持",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 3,
            "contract": 15,
            "relax": 20,
            "rest": 25
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 8,
            "rest": 15
          }
        ]
      },
      {
        "start": 8,
        "end": 14,
        "title": "第二阶段 · 20s 抗重力耐力进阶",
        "posture": "坐姿/站姿",
        "exercises": [
          {
            "name": "阶梯呼吸预热",
            "kind": "LADDER",
            "sets": 1,
            "reps": 8,
            "contract": 5,
            "relax": 6,
            "rest": 15
          },
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "20s 持续耐力保持",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 3,
            "contract": 20,
            "relax": 25,
            "rest": 30
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 9,
            "rest": 15
          }
        ]
      },
      {
        "start": 15,
        "end": 21,
        "title": "第三阶段 · 30s 巅峰长耐力突破",
        "posture": "站姿",
        "exercises": [
          {
            "name": "耐力呼吸热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 8,
            "contract": 5,
            "relax": 6,
            "rest": 15
          },
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "30s 巅峰等长耐力",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 2,
            "contract": 30,
            "relax": 35,
            "rest": 40
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 10,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "专家审核 · 30–50% 亚极量原则",
        "detail": "15s–30s 长耐力切忌 100% 死命夹紧，应严格控制在 30–50% 温和张力（RPE 5–6）并全程自然呼吸。"
      },
      {
        "title": "1:1.2+ 超长放松与微循环恢复",
        "detail": "每次 30s 保持后配足 35s 彻底放松与 40s 组休，确保盆底血流充分回流，课尾必做逆向凯格尔。"
      }
    ]
  },
  {
    "id": "long_term",
    "tabLabel": "长期巩固",
    "name": "长期巩固计划",
    "headline": "60 天隔日维持方案（每周 3–4 练）· 站姿耐力与弹性巩固",
    "totalDays": 60,
    "stages": [
      {
        "start": 1,
        "end": 20,
        "title": "耐力巩固期（每周 3–4 练）",
        "posture": "站姿",
        "exercises": [
          {
            "name": "呼吸激活热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 8,
            "contract": 5,
            "relax": 6,
            "rest": 15
          },
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 8,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "8s 站姿耐力保持",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 8,
            "contract": 8,
            "relax": 10,
            "rest": 30
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 9,
            "rest": 15
          }
        ]
      },
      {
        "start": 21,
        "end": 40,
        "title": "长耐力强化期（每周 3–4 练）",
        "posture": "站姿",
        "exercises": [
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "10s 金字塔耐力组",
            "kind": "PYRAMID",
            "sets": 3,
            "reps": 6,
            "contract": 10,
            "relax": 12,
            "rest": 30
          },
          {
            "name": "25s 亚极量长耐力",
            "kind": "SLOW_HOLD",
            "sets": 2,
            "reps": 2,
            "contract": 25,
            "relax": 30,
            "rest": 35
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 9,
            "rest": 15
          }
        ]
      },
      {
        "start": 41,
        "end": 60,
        "title": "长效维持与弹性巩固（每周 3–4 练）",
        "posture": "站姿/仰卧",
        "exercises": [
          {
            "name": "阶梯呼吸激活",
            "kind": "LADDER",
            "sets": 1,
            "reps": 8,
            "contract": 5,
            "relax": 6,
            "rest": 15
          },
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 2,
            "rest": 15
          },
          {
            "name": "30s 巅峰长耐力维持",
            "kind": "SLOW_HOLD",
            "sets": 3,
            "reps": 2,
            "contract": 30,
            "relax": 35,
            "rest": 40
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 10,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "专家审核 · 每周 3–4 练维持频率",
        "detail": "长期巩固期切忌连续 60 天天天高负荷硬练！建议隔日训练（每周 3–4 次），休息日可做 5 分钟纯呼吸放松。"
      },
      {
        "title": "高张力红旗预警",
        "detail": "若出现会阴坠胀酸痛、排尿迟缓或收缩后难以放松，请立即暂停主动收缩，切换为纯逆向凯格尔放松，必要时咨询盆底康复师。"
      }
    ]
  },
  {
    "id": "custom",
    "tabLabel": "自定义",
    "name": "自定义节拍计划",
    "headline": "自由编排收缩/放松秒数、次数与组数",
    "totalDays": 21,
    "stages": [
      {
        "start": 1,
        "end": 21,
        "title": "自定义节拍训练",
        "posture": "自由体位",
        "exercises": [
          {
            "name": "自定义节拍主训练",
            "kind": "SLOW_HOLD",
            "sets": 4,
            "reps": 10,
            "contract": 6,
            "relax": 7,
            "rest": 20
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "RPE 自适应联动",
        "detail": "每次练后反馈「太轻松」下次自动 +1s，「有点吃力」自动 -1s 降载。"
      },
      {
        "title": "防代偿铁律",
        "detail": "任何强度下都不可屏气、收紧腹肌或夹紧臀部；慢性盆腔痛或术后 6 周内请先咨询医生。"
      }
    ]
  }
];
const builtInVoices = [
  {
    "id": "yujie_v5",
    "emoji": "💋",
    "name": "御姐风",
    "title": "御姐风 · 成熟磁性"
  },
  {
    "id": "sichuan_sweet_v5",
    "emoji": "🌶️",
    "name": "甜美川妹子",
    "title": "甜美川妹子 · 温柔四川话"
  },
  {
    "id": "chunyu_v5",
    "emoji": "🌸",
    "name": "纯欲风",
    "title": "纯欲风 · 温柔贴耳"
  },
  {
    "id": "energetic_f_v5",
    "emoji": "🔥",
    "name": "活力女私教",
    "title": "活力女私教 · 清亮元气"
  },
  {
    "id": "midnight_v5",
    "emoji": "🌙",
    "name": "深夜助眠风",
    "title": "深夜助眠风 · 气声低语"
  },
  {
    "id": "taiwan_soft_v5",
    "emoji": "🧋",
    "name": "软糯台腔",
    "title": "软糯台腔 · 甜美陪伴"
  },
  {
    "id": "shaanxi_warm_v5",
    "emoji": "🎀",
    "name": "邻家学姐",
    "title": "邻家学姐 · 亲切自然"
  }
];
