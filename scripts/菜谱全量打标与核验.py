#!/usr/bin/env python3
"""全量菜谱（857 道官方 JSON + 63 道详尽 Kotlin）内部标签、4 级风险与地域绑定审计/生成脚本。

用法：
  python3 scripts/菜谱全量打标与核验.py --dry-run   # 仅输出统计报表与抽样，不修改文件
  python3 scripts/菜谱全量打标与核验.py --apply     # 将规范化后的 goals / avoidTags 回写 JSON
"""
from __future__ import annotations

import argparse
import json
import re
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JSON_PATH = ROOT / "feature/feature-diet-guide/src/main/assets/official_ministry_recipes.json"

ALL_GOALS = [
    "减脂减肥",
    "控嘌呤/高尿酸",
    "脂肪肝防护",
    "控糖",
    "控盐/高血压",
    "增肌高蛋白",
    "养胃易消化",
    "均衡养生",
]

# 规则关键词（与 FoodNutrientTable.kt 对齐）
HIGH_PURINE = ("猪肝", "鸡肝", "鸭肝", "内脏", "牛肚", "肥肠", "腰花", "脑花", "浓肉汤", "牡蛎", "生蚝", "扇贝", "蛤蜊", "凤尾鱼", "沙丁鱼", "虾皮", "啤酒", "黄豆")
MEDIUM_PURINE = ("猪里脊", "瘦猪肉", "瘦肉", "猪肉", "鸡胸", "鸡肉", "鸭肉", "牛肉", "羊肉", "排骨", "鲈鱼", "鱼", "虾", "蟹", "口蘑", "平菇", "香菇", "金针菇", "北豆腐", "老豆腐")
HIGH_PURINE_SOY = ("干豆", "腐竹", "豆腐干", "豆干", "豆皮", "素鸡", "纳豆")
SOFT_SOY = ("嫩豆腐", "内酯豆腐", "豆浆", "豆腐", "tofu")
ALCOHOL = ("啤酒", "白酒", "黄酒", "料酒")
HIGH_FAT = ("五花肉", "肥肉", "扣肉", "猪油", "黄油", "油炸", "煎炸", "酥肉", "红烧肉", "肥牛", "油焖", "干煸", "香肠", "腊肉", "肥肠", "脑花")
HIGH_SUGAR = ("白糖", "冰糖", "红糖", "蜂蜜", "糖醋", "甜面酱", "红烧汁", "拔丝", "蜜汁", "糖水", "果酱", "炼乳")
HIGH_SODIUM = ("榨菜", "咸菜", "腊肉", "香肠", "虾皮", "腐乳", "豆豉", "咸鸭蛋", "咸蛋", "酱菜", "火腿", "培根")
MEDIUM_SODIUM = ("豆瓣酱", "蚝油", "甜面酱", "黄豆酱", "沙茶")
SPICY = ("辣椒", "小米辣", "泡椒", "麻辣", "红油", "水煮肉", "水煮鱼", "辣子", "尖椒", "剁椒")
RAW_COLD_HARD = ("凉拌", "冰镇", "生鱼片", "糯米", "年糕", "汤圆", "粽子", "油炸")
REFINED_CARB = ("白米粥", "白粥", "大米粥", "米饭", "挂面", "白面", "馒头", "花卷", "河粉", "米粉", "米线", "糯米", "年糕", "面包", "土豆泥")
PROTEIN_KW = ("蛋", "鸡", "鸭", "猪", "牛", "羊", "鱼", "虾", "肉", "豆腐", "豆干", "腐竹", "豆浆", "奶", "酸奶", "酪")
LIGHT_COOK_KW = ("蒸", "煮", "炖", "烩", "煲", "焯", "汤", "粥", "清炒", "白灼", "上汤")
WHOLE_GRAIN_KW = ("燕麦", "荞麦", "糙米", "黑米", "杂粮", "全麦", "玉米", "红薯", "紫薯", "山药", "土豆", "芋头", "小米", "高粱", "薏米", "红豆", "绿豆", "鹰嘴豆")
VEG_KW = ("菜", "瓜", "萝卜", "番茄", "西红柿", "芹", "西兰花", "木耳", "海带", "菌", "菇", "笋", "茄", "豆角", "扁豆", "蒜苗", "韭", "菠", "生菜", "莴笋", "秋葵", "芦笋", "莲藕", "藕", "洋葱")

# 风险排序
RISK_RANK = {"LOW": 0, "MEDIUM": 1, "HIGH": 2, "BLOCKED": 3}

REGION_GROUPS = {
    "四川地区": ("四川地区", ("西南地区",), ("内陆地区",)),
    "重庆风味": ("重庆风味", ("西南地区",), ("内陆地区",)),
    "云贵酸辣": ("云贵酸辣", ("西南地区",), ("内陆地区",)),
    "广粤风味": ("广粤风味", ("华南地区",), ("沿海地区",)),
    "江南清润": ("江南清润", ("华东地区",), ("沿海地区",)),
    "闽台清鲜": ("闽台清鲜", ("华东地区", "华南地区"), ("沿海地区",)),
    "北方家常": ("北方家常", ("华北地区",), ()),
    "鲁菜醇厚": ("鲁菜醇厚", ("华北地区",), ()),
    "湘赣风味": ("湘赣风味", ("华中地区",), ("内陆地区",)),
    "西北面食": ("西北面食", ("西北地区",), ("高原地区",)),
    "东北家常": ("东北家常", ("东北地区",), ()),
}


def has_any(text: str, kws: tuple[str, ...]) -> bool:
    return any(k in text for k in kws)


def analyze_recipe(r: dict) -> tuple[list[str], dict[str, str], list[str]]:
    title = r.get("title", "")
    ing_text = " ".join(i.get("name", "") for i in r.get("ingredients", []))
    hay = f"{title} {ing_text}".lower()
    hay_no_sprout = hay.replace("黄豆芽", "")

    has_high_purine = has_any(hay_no_sprout, HIGH_PURINE)
    has_med_purine = has_any(hay, MEDIUM_PURINE)
    has_dried_soy = has_any(hay, HIGH_PURINE_SOY)
    has_soft_soy = has_any(hay, SOFT_SOY)
    has_soy = has_dried_soy or has_soft_soy
    has_alcohol = has_any(hay, ALCOHOL)
    has_high_fat = has_any(hay, HIGH_FAT)
    has_high_sugar = has_any(hay, HIGH_SUGAR)
    has_high_sodium = has_any(hay, HIGH_SODIUM)
    has_med_sodium = has_any(hay, MEDIUM_SODIUM)
    has_spicy = has_any(hay, SPICY)
    has_raw_cold = has_any(hay, RAW_COLD_HARD)
    has_refined = has_any(hay, REFINED_CARB)
    has_protein = has_any(hay, PROTEIN_KW)
    has_light_cook = has_any(title, LIGHT_COOK_KW)
    has_whole_grain = has_any(hay, WHOLE_GRAIN_KW)
    has_veg = has_any(hay, VEG_KW)

    risk: dict[str, str] = {}

    # 1. 控嘌呤/高尿酸
    if has_high_purine:
        risk["控嘌呤/高尿酸"] = "BLOCKED"
    elif has_dried_soy:
        risk["控嘌呤/高尿酸"] = "HIGH"
    elif has_med_purine or has_soft_soy:
        risk["控嘌呤/高尿酸"] = "MEDIUM"
    else:
        risk["控嘌呤/高尿酸"] = "LOW"

    # 2. 脂肪肝防护
    if has_alcohol or has_high_fat:
        risk["脂肪肝防护"] = "BLOCKED"
    elif has_high_sugar:
        risk["脂肪肝防护"] = "HIGH"
    elif has_refined:
        risk["脂肪肝防护"] = "MEDIUM"
    else:
        risk["脂肪肝防护"] = "LOW"

    # 3. 减脂减肥
    if has_high_sugar or (has_high_fat and "油炸" in hay):
        risk["减脂减肥"] = "BLOCKED"
    elif has_high_fat:
        risk["减脂减肥"] = "HIGH"
    elif has_refined and not has_whole_grain:
        risk["减脂减肥"] = "MEDIUM"
    else:
        risk["减脂减肥"] = "LOW"

    # 4. 控糖
    if has_high_sugar:
        risk["控糖"] = "BLOCKED"
    elif has_refined and not (has_whole_grain or has_veg):
        risk["控糖"] = "HIGH"
    elif has_refined:
        risk["控糖"] = "MEDIUM"
    else:
        risk["控糖"] = "LOW"

    # 5. 控盐/高血压
    if has_alcohol:
        risk["控盐/高血压"] = "BLOCKED"
    elif has_high_sodium:
        risk["控盐/高血压"] = "HIGH"
    elif has_med_sodium:
        risk["控盐/高血压"] = "MEDIUM"
    else:
        risk["控盐/高血压"] = "LOW"

    # 6. 增肌高蛋白
    if has_protein:
        risk["增肌高蛋白"] = "LOW"
    elif has_veg:
        risk["增肌高蛋白"] = "HIGH"
    else:
        risk["增肌高蛋白"] = "MEDIUM"

    # 7. 养胃易消化
    if has_spicy:
        risk["养胃易消化"] = "BLOCKED"
    elif has_high_fat or has_alcohol:
        risk["养胃易消化"] = "HIGH"
    elif has_raw_cold:
        risk["养胃易消化"] = "MEDIUM"
    else:
        risk["养胃易消化"] = "LOW"

    # 8. 均衡养生
    if has_high_sugar or has_high_sodium or (has_high_fat and "油炸" in hay):
        risk["均衡养生"] = "HIGH"
    elif has_high_fat or has_med_sodium:
        risk["均衡养生"] = "MEDIUM"
    else:
        risk["均衡养生"] = "LOW"

    # 为该菜生成标准化适合诉求列表（LOW 直接适合推荐；MEDIUM 仅对基础池补充，不冒充“优选”）
    goals = [g for g in ALL_GOALS if risk[g] == "LOW"]
    if not goals:
        goals = [g for g in ALL_GOALS if risk[g] == "MEDIUM"] or ["均衡养生"]
    # 若菜品主打清淡蒸煮或富含蛋白，保留精确匹配
    if has_protein and risk["增肌高蛋白"] == "LOW" and "增肌高蛋白" not in goals:
        goals.append("增肌高蛋白")
    if has_light_cook and risk["养胃易消化"] == "LOW" and "养胃易消化" not in goals:
        goals.append("养胃易消化")

    # 标准化 avoidTags（仅供后台忌口硬过滤）
    avoid = list(r.get("avoidTags") or [])
    def add_avoid(tag: str) -> None:
        if tag not in avoid:
            avoid.append(tag)
    if has_soy:
        add_avoid("不吃豆制品")
    if has_high_purine and any(k in hay for k in ("猪肝", "鸡肝", "鸭肝", "内脏", "牛肚", "肥肠", "腰花", "脑花")):
        add_avoid("不吃内脏")
    if any(k in hay for k in ("鱼", "虾", "蟹", "贝", "牡蛎", "生蚝", "扇贝", "蛤蜊", "海参", "鱿鱼", "紫菜", "海带")):
        add_avoid("不吃海鲜")
    if "香菜" in hay:
        add_avoid("不吃香菜")
    if "花生" in hay:
        add_avoid("不吃花生")
    if any(k in hay for k in ("牛奶", "酸奶", "奶酪", "黄油")):
        add_avoid("乳糖不耐")
    if has_spicy:
        add_avoid("不吃辣")
    if any(k in hay for k in ("牛", "羊")):
        add_avoid("不吃牛羊肉")
    if has_high_fat or "煎" in title or "炸" in title:
        add_avoid("少油少煎")

    return goals, risk, avoid


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--dry-run", action="store_true")
    parser.add_argument("--apply", action="store_true")
    args = parser.parse_args()

    payload = json.loads(JSON_PATH.read_text(encoding="utf-8"))
    recipes = payload["recipes"]
    print(f"=== 全量审计：{len(recipes)} 道官方 JSON 菜谱 ===")

    before_goals = Counter(g for r in recipes for g in r.get("goals", []))
    after_goals: Counter[str] = Counter()
    risk_matrix: dict[str, Counter[str]] = {g: Counter() for g in ALL_GOALS}
    blocked_samples: dict[str, list[str]] = {g: [] for g in ALL_GOALS}
    region_counts = Counter(r.get("region", "") for r in recipes)

    for r in recipes:
        goals, risk, avoid = analyze_recipe(r)
        after_goals.update(goals)
        for g, lvl in risk.items():
            risk_matrix[g][lvl] += 1
            if lvl == "BLOCKED" and len(blocked_samples[g]) < 4:
                blocked_samples[g].append(r["title"])
        if args.apply:
            r["goals"] = goals
            r["avoidTags"] = avoid

    print("\n--- 1. 健康诉求候选池变化（更新前 → 更新后）---")
    for g in ALL_GOALS:
        print(f"  {g:<10s} : {before_goals[g]:>3d} → {after_goals[g]:>3d}")

    print("\n--- 2. 各诉求 4 级风险分布 ---")
    for g in ALL_GOALS:
        c = risk_matrix[g]
        print(f"  {g:<10s} : LOW={c['LOW']:>3d}  MED={c['MEDIUM']:>3d}  HIGH={c['HIGH']:>3d}  BLOCKED={c['BLOCKED']:>3d}")
        if blocked_samples[g]:
            print(f"               拦截示例: {', '.join(blocked_samples[g])}")

    print("\n--- 3. 地区绑定覆盖（按大区映射统计）---")
    for ui_region, (exact, primary, secondary) in REGION_GROUPS.items():
        ex_c = region_counts[exact]
        pr_c = sum(region_counts[x] for x in primary)
        sc_c = sum(region_counts[x] for x in secondary)
        print(f"  {ui_region:<6s} : 同名={ex_c:>2d}  主大区={pr_c:>3d}  关联区={sc_c:>3d}  合计={ex_c + pr_c + sc_c:>3d}")

    if args.apply:
        JSON_PATH.write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"\n已回写：{JSON_PATH}")
    else:
        print("\n[dry-run] 未修改任何文件。")


if __name__ == "__main__":
    main()
