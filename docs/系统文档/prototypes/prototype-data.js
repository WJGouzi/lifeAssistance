// 关于页根据当前版本与 releaseRuntimeClasspath 校对，Three.js 版本读取自内置脚本。
const previewAppVersion = '1.2.2.2';
const previewAppIntro = '内置 PC 肌、每日简报、肩颈保健与知序，支持角色与工具管理、主题、隐私、提醒和备份。';
const previewOpenSourceTechnologies = [
  ['Kotlin', '2.1.0'],
  ['Jetpack Compose', '1.7.6'],
  ['Material 3', '1.3.1'],
  ['AndroidX Activity Compose', '1.9.3'],
  ['AndroidX AppCompat', '1.7.0'],
  ['AndroidX Biometric', '1.1.0'],
  ['AndroidX Core KTX', '1.15.0'],
  ['AndroidX DataStore', '1.1.1'],
  ['AndroidX Lifecycle', '2.8.7'],
  ['AndroidX Navigation Compose', '2.8.5'],
  ['AndroidX WebKit', '1.12.1'],
  ['AndroidX WorkManager', '2.10.0'],
  ['Hilt', '2.54'],
  ['Hilt Navigation Compose', '1.2.0'],
  ['Kotlin Coroutines', '1.9.0'],
  ['Kotlin Serialization', '1.7.3'],
  ['Media3', '1.5.1'],
  ['OkHttp', '4.12.0'],
  ['Three.js', 'r179'],
];

// 男女课表对应 Android 训练计划。内置音色对应 voice-packs/manifest.json。
const planTemplates = [
  {
    "id": "beginner",
    "tabLabel": "零基础",
    "name": "零基础入门",
    "headline": "从仰卧屈膝到坐姿，熟悉收紧与放松",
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
            "relax": 3,
            "rest": 15
          },
          {
            "name": "基础慢收定位",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 8,
            "contract": 4,
            "relax": 4,
            "rest": 20
          },
          {
            "name": "轻度爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 8,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "逆向凯格尔深呼吸",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 4,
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
            "relax": 4,
            "rest": 15
          },
          {
            "name": "仰卧爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 8,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "稳定慢收耐力",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 8,
            "contract": 5,
            "relax": 5,
            "rest": 20
          },
          {
            "name": "逆向凯格尔深呼吸",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 4,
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
            "relax": 4,
            "rest": 15
          },
          {
            "name": "坐姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "慢肌进阶保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 8,
            "contract": 5,
            "relax": 5,
            "rest": 20
          },
          {
            "name": "逆向凯格尔深呼吸",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "练习等长节拍",
        "detail": "慢收默认收放等长。每次完全松开后再开始下一次，跟不上时可暂停并降低节拍。"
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
    "headline": "从仰卧到坐姿、站姿，逐步练习快收和慢收",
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
            "relax": 4,
            "rest": 15
          },
          {
            "name": "仰卧爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "慢肌耐力主训",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 9,
            "contract": 5,
            "relax": 5,
            "rest": 20
          },
          {
            "name": "逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 4,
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
            "relax": 4,
            "rest": 15
          },
          {
            "name": "坐姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "坐姿抗重力耐力",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 9,
            "contract": 6,
            "relax": 6,
            "rest": 20
          },
          {
            "name": "逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 4,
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
            "relax": 4,
            "rest": 15
          },
          {
            "name": "坐姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "深度耐力保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 8,
            "contract": 7,
            "relax": 7,
            "rest": 25
          },
          {
            "name": "深度逆向放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "先爆发后耐力排序",
        "detail": "先在神经精力充沛时完成快肌「爆发训练」，再进入慢肌耐力主训，留意快收后能否完全松开。"
      },
      {
        "title": "每周 5–6 练节奏",
        "detail": "建议每练 5–6 天安排 1 天纯逆向呼吸放松日，出现疼痛或反复难以松开时暂停主动收缩。"
      }
    ]
  },
  {
    "id": "month_challenge",
    "tabLabel": "1个月挑战",
    "name": "1个月挑战",
    "headline": "从坐姿到站姿，结合快收、慢收和日常动作",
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
            "relax": 4,
            "rest": 15
          },
          {
            "name": "坐姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "稳定慢收耐力",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 9,
            "contract": 6,
            "relax": 6,
            "rest": 20
          },
          {
            "name": "逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 4,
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
            "relax": 4,
            "rest": 15
          },
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "抗重力耐力",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 8,
            "contract": 7,
            "relax": 7,
            "rest": 25
          },
          {
            "name": "逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 4,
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
            "relax": 4,
            "rest": 15
          },
          {
            "name": "高频爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "高耐力保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 8,
            "contract": 8,
            "relax": 8,
            "rest": 25
          },
          {
            "name": "逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 24,
        "end": 30,
        "title": "第四阶段 · 站姿综合与耐力保持",
        "posture": "站姿",
        "exercises": [
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "金字塔递增保持",
            "kind": "PYRAMID",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 6,
            "contract": 9,
            "relax": 9,
            "rest": 25
          },
          {
            "name": "稳态保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 2,
            "contract": 10,
            "relax": 10,
            "rest": 30
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "在腹压增加前轻提",
        "detail": "可在咳嗽或打喷嚏前轻提一下盆底，动作结束后松开。"
      },
      {
        "title": "安排休息日",
        "detail": "每连续训练 5–6 天建议安排 1 天纯逆向呼吸放松日，疲劳时可减少次数。"
      }
    ]
  },
  {
    "id": "endurance_challenge",
    "tabLabel": "耐力挑战",
    "name": "耐力挑战",
    "headline": "21 天耐力进阶，从 6 秒过渡到 10 秒",
    "totalDays": 21,
    "stages": [
      {
        "start": 1,
        "end": 7,
        "title": "第一阶段 · 耐力建立",
        "posture": "仰卧/坐姿",
        "exercises": [
          {
            "name": "呼吸热身唤醒",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 8,
            "contract": 4,
            "relax": 4,
            "rest": 15
          },
          {
            "name": "爆发训练神经激活",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "坐姿耐力保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 3,
            "contract": 6,
            "relax": 6,
            "rest": 25
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 8,
        "end": 14,
        "title": "第二阶段 · 耐力进阶",
        "posture": "坐姿/站姿",
        "exercises": [
          {
            "name": "阶梯呼吸预热",
            "kind": "LADDER",
            "sets": 1,
            "reps": 8,
            "contract": 5,
            "relax": 5,
            "rest": 15
          },
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "站姿耐力进阶",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 3,
            "contract": 8,
            "relax": 8,
            "rest": 30
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 15,
        "end": 21,
        "title": "第三阶段 · 稳定保持",
        "posture": "站姿",
        "exercises": [
          {
            "name": "耐力呼吸热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 8,
            "contract": 5,
            "relax": 5,
            "rest": 15
          },
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "站姿耐力保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 2,
            "contract": 10,
            "relax": 10,
            "rest": 30
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "保持时自然呼吸",
        "detail": "用能稳定维持、随时能松开的力度。需要屏气或夹紧臀部时，缩短保持时间。"
      },
      {
        "title": "按当前能力进阶",
        "detail": "在当前保持时长下能自然呼吸、每次都能完全松开，再进入下一阶段。"
      }
    ]
  },
  {
    "id": "long_term",
    "tabLabel": "长期巩固",
    "name": "长期巩固计划",
    "headline": "站姿耐力与日常动作巩固",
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
            "relax": 5,
            "rest": 15
          },
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 8,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "站姿耐力保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 8,
            "contract": 8,
            "relax": 8,
            "rest": 30
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 21,
        "end": 40,
        "title": "进阶巩固期（每周 3–4 练）",
        "posture": "站姿",
        "exercises": [
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "金字塔耐力组",
            "kind": "PYRAMID",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 6,
            "contract": 10,
            "relax": 10,
            "rest": 30
          },
          {
            "name": "稳态保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 2,
            "contract": 10,
            "relax": 10,
            "rest": 30
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 4,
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
            "relax": 5,
            "rest": 15
          },
          {
            "name": "站姿爆发训练",
            "kind": "QUICK_PULSE",
            "sets": 3,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "耐力维持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 2,
            "contract": 10,
            "relax": 10,
            "rest": 30
          },
          {
            "name": "深度逆向凯格尔放松",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 6,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "每周 3–4 练",
        "detail": "可隔日训练。保持动作稳定、每次完全松开，疲劳时适当减少次数。"
      },
      {
        "title": "出现不适时暂停",
        "detail": "若出现盆腔或会阴疼痛、排尿困难或反复无法松开，暂停主动收缩，咨询医生或盆底康复治疗师。"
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
            "adjustableByFeedback": true,
            "sets": 4,
            "reps": 10,
            "contract": 6,
            "relax": 6,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "体感调整",
        "detail": "收放设为等长时，体感反馈可在基础节拍上微调。手动保存新的秒数后，以新设定为基础。"
      },
      {
        "title": "动作自检",
        "detail": "保持自然呼吸，小腹和臀腿放松。盆腔疼痛或盆底相关术后，请先向医生或盆底康复治疗师咨询。"
      }
    ]
  }
];
const femalePlanTemplates = [
  {
    "id": "beginner",
    "tabLabel": "零基础",
    "name": "零基础入门",
    "headline": "先练轻提和完全松开，再加入坐姿快收",
    "totalDays": 7,
    "stages": [
      {
        "start": 1,
        "end": 2,
        "title": "仰卧定位与松开",
        "posture": "仰卧屈膝",
        "exercises": [
          {
            "name": "呼吸与轻提",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 5,
            "contract": 3,
            "relax": 3,
            "rest": 15
          },
          {
            "name": "基础慢收",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 6,
            "contract": 3,
            "relax": 3,
            "rest": 20
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 1,
            "reps": 5,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 3,
        "end": 4,
        "title": "坐姿慢收与快收入门",
        "posture": "坐姿",
        "exercises": [
          {
            "name": "呼吸热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 3,
            "relax": 3,
            "rest": 15
          },
          {
            "name": "坐姿慢收",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 7,
            "contract": 4,
            "relax": 4,
            "rest": 20
          },
          {
            "name": "坐姿快收",
            "kind": "QUICK_PULSE",
            "sets": 1,
            "reps": 6,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 1,
            "reps": 5,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 5,
        "end": 7,
        "title": "坐姿快慢交替",
        "posture": "坐姿",
        "exercises": [
          {
            "name": "坐姿热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 3,
            "relax": 3,
            "rest": 15
          },
          {
            "name": "坐姿快收",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 6,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "稳定慢收",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 8,
            "contract": 4,
            "relax": 4,
            "rest": 20
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 1,
            "reps": 6,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "练习等长节拍",
        "detail": "慢收默认收放等长。每次完全松开后再开始下一次，跟不上时可暂停并降低节拍。"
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
    "headline": "从坐姿过渡到站姿，练习在下一次发力前松开",
    "totalDays": 14,
    "stages": [
      {
        "start": 1,
        "end": 4,
        "title": "坐姿快慢配合",
        "posture": "坐姿",
        "exercises": [
          {
            "name": "呼吸热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 3,
            "relax": 3,
            "rest": 15
          },
          {
            "name": "坐姿快收",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 8,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "坐姿慢收",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 8,
            "contract": 4,
            "relax": 4,
            "rest": 20
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 4,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 5,
        "end": 9,
        "title": "坐姿到扶站",
        "posture": "坐姿／扶站",
        "exercises": [
          {
            "name": "坐姿热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 4,
            "relax": 4,
            "rest": 15
          },
          {
            "name": "扶站快收",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 8,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "扶站慢收",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 8,
            "contract": 5,
            "relax": 5,
            "rest": 20
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 4,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 10,
        "end": 14,
        "title": "站姿收放",
        "posture": "站姿",
        "exercises": [
          {
            "name": "站姿热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 4,
            "relax": 4,
            "rest": 15
          },
          {
            "name": "站姿快收",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 9,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "站姿慢收",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 8,
            "contract": 6,
            "relax": 6,
            "rest": 20
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "先爆发后耐力排序",
        "detail": "先在神经精力充沛时完成快肌「爆发训练」，再进入慢肌耐力主训，留意快收后能否完全松开。"
      },
      {
        "title": "每周 5–6 练节奏",
        "detail": "建议每练 5–6 天安排 1 天纯逆向呼吸放松日，出现疼痛或反复难以松开时暂停主动收缩。"
      }
    ]
  },
  {
    "id": "month_challenge",
    "tabLabel": "1个月挑战",
    "name": "1个月挑战",
    "headline": "把坐姿轻提带到起身与站稳的动作中",
    "totalDays": 30,
    "stages": [
      {
        "start": 1,
        "end": 7,
        "title": "坐姿控制",
        "posture": "坐姿",
        "exercises": [
          {
            "name": "坐姿热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 7,
            "contract": 4,
            "relax": 4,
            "rest": 15
          },
          {
            "name": "坐姿慢收",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 8,
            "contract": 5,
            "relax": 5,
            "rest": 20
          },
          {
            "name": "坐姿快收",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 8,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 8,
        "end": 15,
        "title": "扶站与重心稳定",
        "posture": "扶站",
        "exercises": [
          {
            "name": "扶站热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 4,
            "relax": 4,
            "rest": 15
          },
          {
            "name": "扶站快收",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 9,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "扶站耐力",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 8,
            "contract": 6,
            "relax": 6,
            "rest": 20
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 16,
        "end": 23,
        "title": "站姿耐力",
        "posture": "站姿",
        "exercises": [
          {
            "name": "站姿热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 7,
            "contract": 4,
            "relax": 4,
            "rest": 15
          },
          {
            "name": "站姿快收",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 10,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "站姿保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 8,
            "contract": 7,
            "relax": 7,
            "rest": 25
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 24,
        "end": 30,
        "title": "站姿综合与起身应用",
        "posture": "坐姿／站姿",
        "exercises": [
          {
            "name": "坐姿快收",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 9,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "起身前轻提练习",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 4,
            "relax": 4,
            "rest": 15
          },
          {
            "name": "站姿耐力保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 6,
            "contract": 8,
            "relax": 8,
            "rest": 25
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "在腹压增加前轻提",
        "detail": "可在咳嗽或打喷嚏前轻提一下盆底，动作结束后松开。"
      },
      {
        "title": "安排休息日",
        "detail": "每连续训练 5–6 天建议安排 1 天纯逆向呼吸放松日，疲劳时可减少次数。"
      }
    ]
  },
  {
    "id": "endurance_challenge",
    "tabLabel": "耐力挑战",
    "name": "耐力挑战",
    "headline": "21 天耐力进阶，从 5 秒过渡到 9 秒",
    "totalDays": 21,
    "stages": [
      {
        "start": 1,
        "end": 7,
        "title": "坐姿耐力保持",
        "posture": "坐姿",
        "exercises": [
          {
            "name": "耐力热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 3,
            "relax": 3,
            "rest": 15
          },
          {
            "name": "坐姿耐力保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 5,
            "contract": 5,
            "relax": 5,
            "rest": 20
          },
          {
            "name": "坐姿快收",
            "kind": "QUICK_PULSE",
            "sets": 1,
            "reps": 8,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 4,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 8,
        "end": 14,
        "title": "扶站耐力保持",
        "posture": "扶站",
        "exercises": [
          {
            "name": "扶站热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 4,
            "relax": 4,
            "rest": 15
          },
          {
            "name": "扶站耐力保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 5,
            "contract": 7,
            "relax": 7,
            "rest": 25
          },
          {
            "name": "扶站快收",
            "kind": "QUICK_PULSE",
            "sets": 1,
            "reps": 8,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 4,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 15,
        "end": 21,
        "title": "站姿耐力保持",
        "posture": "站姿",
        "exercises": [
          {
            "name": "站姿热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 4,
            "relax": 4,
            "rest": 15
          },
          {
            "name": "站姿耐力保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 4,
            "contract": 9,
            "relax": 9,
            "rest": 25
          },
          {
            "name": "站姿快收",
            "kind": "QUICK_PULSE",
            "sets": 1,
            "reps": 8,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "保持时自然呼吸",
        "detail": "用能稳定维持、随时能松开的力度。需要屏气或夹紧臀部时，缩短保持时间。"
      },
      {
        "title": "按当前能力进阶",
        "detail": "在当前保持时长下能自然呼吸、每次都能完全松开，再进入下一阶段。"
      }
    ]
  },
  {
    "id": "long_term",
    "tabLabel": "长期巩固",
    "name": "长期巩固计划",
    "headline": "坐姿与站姿交替，巩固轻提、放松和日常动作",
    "totalDays": 60,
    "stages": [
      {
        "start": 1,
        "end": 20,
        "title": "坐姿与站姿巩固",
        "posture": "坐姿／站姿",
        "exercises": [
          {
            "name": "坐姿热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 4,
            "relax": 4,
            "rest": 15
          },
          {
            "name": "坐姿快收",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 8,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "站姿慢收",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 7,
            "contract": 7,
            "relax": 7,
            "rest": 25
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 4,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 21,
        "end": 40,
        "title": "起身控制与耐力",
        "posture": "坐姿／站姿",
        "exercises": [
          {
            "name": "起身前轻提练习",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 4,
            "relax": 4,
            "rest": 15
          },
          {
            "name": "站姿快收",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 8,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "站姿耐力保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 6,
            "contract": 8,
            "relax": 8,
            "rest": 25
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      },
      {
        "start": 41,
        "end": 60,
        "title": "站姿保持与放松",
        "posture": "站姿",
        "exercises": [
          {
            "name": "站姿热身",
            "kind": "SLOW_HOLD",
            "sets": 1,
            "reps": 6,
            "contract": 4,
            "relax": 4,
            "rest": 15
          },
          {
            "name": "站姿快收",
            "kind": "QUICK_PULSE",
            "sets": 2,
            "reps": 8,
            "contract": 1,
            "relax": 1,
            "rest": 15
          },
          {
            "name": "长期耐力保持",
            "kind": "SLOW_HOLD",
            "adjustableByFeedback": true,
            "sets": 2,
            "reps": 5,
            "contract": 9,
            "relax": 9,
            "rest": 25
          },
          {
            "name": "呼吸舒展",
            "kind": "REVERSE_RELAX",
            "sets": 2,
            "reps": 5,
            "contract": 2,
            "relax": 4,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "每周 3–4 练",
        "detail": "可隔日训练。保持动作稳定、每次完全松开，疲劳时适当减少次数。"
      },
      {
        "title": "出现不适时暂停",
        "detail": "若出现盆腔或会阴疼痛、排尿困难或反复无法松开，暂停主动收缩，咨询医生或盆底康复治疗师。"
      }
    ]
  },
  {
    "id": "custom",
    "tabLabel": "自定义",
    "name": "自定义节拍计划",
    "headline": "按自己的收紧和放松能力编排秒数与组次",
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
            "adjustableByFeedback": true,
            "sets": 3,
            "reps": 8,
            "contract": 5,
            "relax": 5,
            "rest": 15
          }
        ]
      }
    ],
    "tutorials": [
      {
        "title": "体感调整",
        "detail": "收放设为等长时，体感反馈可在基础节拍上微调。手动保存新的秒数后，以新设定为基础。"
      },
      {
        "title": "动作自检",
        "detail": "保持自然呼吸，小腹和臀腿放松。盆腔疼痛或盆底相关术后，请先向医生或盆底康复治疗师咨询。"
      }
    ]
  }
];
const planGuidance = {
  "male": {
    "beginner": {
      "title": "男性发力定位",
      "detail": "轻提肛门周围，感受阴茎根部轻微内收或阴囊轻抬，放松时回到原位。"
    },
    "week_activate": {
      "title": "男性坐姿和站姿自检",
      "detail": "从仰卧换到坐站姿时，保持阴茎根部轻微内收的感觉，留意臀部和大腿有没有跟着夹紧。"
    },
    "month_challenge": {
      "title": "男性站姿自检",
      "detail": "站起时轻提会阴，站稳后完全松开。咳嗽前可练习一次轻提。"
    },
    "endurance_challenge": {
      "title": "男性耐力自检",
      "detail": "用阴茎根部轻微内收确认上提，注意保持自然呼吸，结束时会阴能完全松开。"
    },
    "long_term": {
      "title": "男性日常巩固",
      "detail": "回到熟悉的会阴轻提感，把站姿练熟后再练习起身时轻提、站稳后松开。"
    },
    "custom": {
      "title": "男性自定义起步",
      "detail": "用熟悉的阴茎根部轻微内收或会阴轻提感定位，从能自然呼吸并完全松开的节拍开始。"
    }
  },
  "female": {
    "beginner": {
      "title": "女性发力定位",
      "detail": "感觉阴道口和肛门周围轻轻向内、向上提，放松时回到原位。"
    },
    "week_activate": {
      "title": "女性坐姿和站姿自检",
      "detail": "换到坐站姿时，留意阴道口向内上提的感觉，小腹、臀部和大腿保持放松。"
    },
    "month_challenge": {
      "title": "女性站姿自检",
      "detail": "在起身或咳嗽前轻提阴道口和肛门周围，动作结束后完全松开。"
    },
    "endurance_challenge": {
      "title": "女性耐力自检",
      "detail": "保持阴道口向内、向上轻提的感觉，自然呼吸，结束时留意阴道口和肛门周围是否放松。"
    },
    "long_term": {
      "title": "女性日常巩固",
      "detail": "保持熟悉的盆底上提感，练习起身时轻提、站稳后松开。出现持续漏尿或下坠感时可寻求专业评估。"
    },
    "custom": {
      "title": "女性自定义起步",
      "detail": "先找到阴道口和肛门周围轻提、放松的感觉，从节拍内能轻松完成的时长开始。"
    }
  }
};
const planAudiences = {male: '男性', female: '女性'};
const trainingPlans = Object.entries(planAudiences).flatMap(([audience, label]) =>
  (audience === 'female' ? femalePlanTemplates : planTemplates).map(plan => ({
    ...plan,
    id: audience + '_' + plan.id,
    familyId: plan.id,
    name: label + ' · ' + plan.name,
    audience,
    tutorials: [planGuidance[audience][plan.id], ...plan.tutorials]
  }))
);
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
const flirtBuiltInVoices = [
  {
    "id": "xu_ning_flirt_v6",
    "emoji": "🖤",
    "name": "许宁 · 撩人版",
    "title": "许宁 · 反差低语",
    "styleMode": "flirt",
    "avatarRole": "xu",
    "desc": "PC 肌专用 · 只读复用许宁音色参考"
  },
  {
    "id": "yujie_flirt_v6",
    "emoji": "💋",
    "name": "御姐风 · 撩人版",
    "title": "御姐风 · 强支配掌控",
    "styleMode": "flirt"
  },
  {
    "id": "chunyu_flirt_v6",
    "emoji": "🌸",
    "name": "纯欲风 · 撩人版",
    "title": "纯欲风 · 贴耳粘人",
    "styleMode": "flirt"
  },
  {
    "id": "sichuan_sweet_flirt_v6",
    "emoji": "🌶️",
    "name": "甜美川妹子 · 撩人版",
    "title": "甜美川妹子 · 泼辣撩骚",
    "styleMode": "flirt"
  },
  {
    "id": "energetic_f_flirt_v6",
    "emoji": "🔥",
    "name": "活力女私教 · 撩人版",
    "title": "活力女私教 · 狂野激将",
    "styleMode": "flirt"
  },
  {
    "id": "midnight_flirt_v6",
    "emoji": "🌙",
    "name": "深夜助眠风 · 撩人版",
    "title": "深夜助眠风 · 暗夜耳语",
    "styleMode": "flirt"
  },
  {
    "id": "taiwan_soft_flirt_v6",
    "emoji": "🧋",
    "name": "软糯台腔 · 撩人版",
    "title": "软糯台腔 · 嗲甜诱惑",
    "styleMode": "flirt"
  },
  {
    "id": "shaanxi_warm_flirt_v6",
    "emoji": "🎀",
    "name": "邻家学姐 · 撩人版",
    "title": "邻家学姐 · 反差闷骚",
    "styleMode": "flirt"
  }
];
