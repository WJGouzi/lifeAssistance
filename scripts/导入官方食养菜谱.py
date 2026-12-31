#!/usr/bin/env python3
"""将国家卫健委/疾控中心官方食养指南 PDF 目录解析并合并进 App 内置 JSON 菜谱资产。

用法：
  python3 scripts/导入官方食养菜谱.py <PDF目录或单个PDF文件>

说明：
- 仅解析用户本地已合法下载的官方 PDF 文件，不访问或绕过任何站点反爬校验。
- 输出位置：feature/feature-diet-guide/src/main/assets/official_ministry_recipes.json
- 依赖：pypdf 或 pdfplumber（未安装时会提示安装命令）。
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT_JSON = ROOT / "feature/feature-diet-guide/src/main/assets/official_ministry_recipes.json"
REGIONS = ["东北地区", "华北地区", "西北地区", "华东地区", "华中地区", "西南地区", "华南地区"]
MEAL_MARKERS = [("早餐", "breakfast"), ("中餐", "main"), ("午餐", "main"), ("晚餐", "main")]


def extract_text_pages(pdf_path: Path) -> list[str]:
    try:
        from pypdf import PdfReader  # type: ignore

        reader = PdfReader(str(pdf_path))
        return [page.extract_text() or "" for page in reader.pages]
    except ImportError:
        pass
    try:
        import pdfplumber  # type: ignore

        with pdfplumber.open(str(pdf_path)) as pdf:
            return [page.extract_text() or "" for page in pdf.pages]
    except ImportError:
        raise SystemExit("缺少 PDF 解析库，请先执行：pip3 install pypdf")


def parse_pdf_recipes(pdf_path: Path) -> list[dict]:
    pages = extract_text_pages(pdf_path)
    source_name = pdf_path.stem
    current_region = "全国均衡"
    current_scope = "main"
    parsed: list[dict] = []
    seen_titles: set[str] = set()

    for page_idx, text in enumerate(pages, start=1):
        for region in REGIONS:
            if region in text:
                current_region = region
        for raw_line in text.splitlines():
            line = re.sub(r"\s+", " ", raw_line).strip()
            if not line or len(line) < 3:
                continue
            for marker, scope in MEAL_MARKERS:
                if line.startswith(marker):
                    current_scope = scope
                    line = line[len(marker):].lstrip("：:、 ")
                    break
            # 识别常见带克重菜名行，如“杂粮饭（大米50g，藜麦10g）”
            match = re.match(r"^([\u4e00-\u9fa5]{2,14})[（(]([^）)]{2,80})[）)]$", line)
            if not match:
                continue
            title, ing_raw = match.group(1), match.group(2)
            if title in seen_titles:
                continue
            seen_titles.add(title)
            ingredients = []
            for part in re.split(r"[，,、；;]", ing_raw):
                part = part.strip()
                if not part:
                    continue
                m_ing = re.match(r"^([^\d]+?)\s*(\d+[\d.\-~]*(?:g|ml|mL|克|毫升|个|片|根)?)$", part)
                if m_ing:
                    ingredients.append({"name": m_ing.group(1).strip(), "amount": m_ing.group(2).strip(), "group": "食材"})
                else:
                    ingredients.append({"name": part, "amount": "适量", "group": "食材"})
            parsed.append({
                "id": f"pdf-{pdf_path.stem[:6]}-p{page_idx}-{len(parsed)}",
                "mealScope": current_scope,
                "region": current_region,
                "title": title,
                "minutes": 20,
                "difficulty": "家常30–40分",
                "sourceLabel": f"{source_name} P{page_idx}",
                "imageUrl": "",
                "nutritionSummary": "",
                "tags": ["官方指南原版", current_region.replace("地区", "")],
                "goals": ["均衡养生"],
                "avoidTags": [],
                "cites": [1],
                "reason": f"提取自官方文件《{source_name}》第 {page_idx} 页附录食谱示例。",
                "ingredients": ingredients or [{"name": title, "amount": "按原文克重", "group": "主料"}],
                "steps": [f"按《{source_name}》推荐少油少盐蒸煮快炒方式烹调。"],
            })
    return parsed


def main() -> int:
    if len(sys.argv) < 2:
        print(__doc__)
        return 1
    target = Path(sys.argv[1]).expanduser().resolve()
    pdfs = [target] if target.is_file() else sorted(target.glob("*.pdf"))
    if not pdfs:
        print(f"未在 {target} 找到 PDF 文件。")
        return 1

    existing = json.loads(OUT_JSON.read_text(encoding="utf-8")) if OUT_JSON.is_file() else {"recipes": []}
    by_id = {r["id"]: r for r in existing.get("recipes", [])}
    added = 0
    for pdf in pdfs:
        for recipe in parse_pdf_recipes(pdf):
            if recipe["id"] not in by_id:
                by_id[recipe["id"]] = recipe
                added += 1

    OUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    OUT_JSON.write_text(json.dumps({"recipes": list(by_id.values())}, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"已写入 {OUT_JSON}：新增 {added} 道，累计 {len(by_id)} 道。")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
