#!/usr/bin/env python3
import asyncio
import json
import os
import shutil
import zipfile
from pathlib import Path
import edge_tts

ROOT = Path(__file__).resolve().parent
APP_ASSETS_DIR = ROOT.parent.parent / "app" / "src" / "main" / "assets" / "voice_packs"
CDN_BASE = "https://cdn.jsdelivr.net/gh/WJGouzi/lifeAssistance@main/assets-src/voice-packs"

PACKS = [
    {
        "id": "yujie_v1",
        "emoji": "💋",
        "name": "御姐风",
        "title": "御姐风 · 成熟磁性",
        "styleTag": "强节奏倒计时 · 真人神经音色",
        "voice": "zh-CN-XiaoxiaoNeural",
        "rate": "-6%",
        "pitch": "-8Hz",
        "isBuiltIn": True,
        "previewLine": "吸气准备，跟我一起用力夹紧上提，三、二、一，很好，彻底放松。",
    },
    {
        "id": "chunyu_v1",
        "emoji": "🌸",
        "name": "纯欲风",
        "title": "纯欲风 · 温柔贴耳",
        "styleTag": "轻柔呼吸引导 · 真人神经音色",
        "voice": "zh-CN-XiaoyiNeural",
        "rate": "-12%",
        "pitch": "+4Hz",
        "isBuiltIn": False,
        "previewLine": "慢慢吸气，把注意力放回核心，轻轻夹紧保持住，再温柔放松哦。",
    },
    {
        "id": "energetic_v1",
        "emoji": "🔥",
        "name": "活力私教风",
        "title": "活力私教风 · 清亮干练",
        "styleTag": "高频激励口令 · 真人神经音色",
        "voice": "zh-CN-YunxiNeural",
        "rate": "+6%",
        "pitch": "+2Hz",
        "isBuiltIn": False,
        "previewLine": "准备好了吗？呼气用力收紧，稳住核心别借力，漂亮，彻底放松！",
    },
    {
        "id": "midnight_v1",
        "emoji": "🌙",
        "name": "深夜助眠风",
        "title": "深夜助眠风 · 气声低语",
        "styleTag": "舒缓放松节奏 · 真人神经音色",
        "voice": "zh-TW-HsiaoYuNeural",
        "rate": "-16%",
        "pitch": "-4Hz",
        "isBuiltIn": False,
        "previewLine": "放慢呼吸节奏，轻轻收紧三秒，然后随着呼气把全身压力彻底放空。",
    },
    {
        "id": "coach_male_v1",
        "emoji": "💪",
        "name": "硬核男私教",
        "title": "硬核男私教 · 力量节奏",
        "styleTag": "运动爆发口令 · 真人神经音色",
        "voice": "zh-CN-YunjianNeural",
        "rate": "+4%",
        "pitch": "-4Hz",
        "isBuiltIn": False,
        "previewLine": "专注发力点，呼气瞬间向上提拉，保持住不要松懈，三、二、一，放松！",
    },
    {
        "id": "taiwan_soft_v1",
        "emoji": "🧋",
        "name": "软糯台腔",
        "title": "软糯台腔 · 甜美陪伴",
        "styleTag": "自然亲切陪伴 · 真人神经音色",
        "voice": "zh-TW-HsiaoChenNeural",
        "rate": "-6%",
        "pitch": "+2Hz",
        "isBuiltIn": False,
        "previewLine": "来，跟着我的节奏一起哦，轻轻往上提拉夹紧，很棒，现在慢慢放松。",
    },
    {
        "id": "cantonese_v1",
        "emoji": "🌿",
        "name": "温柔粤语",
        "title": "温柔粤语 · 港风私教",
        "styleTag": "地道粤语引导 · 真人神经音色",
        "voice": "zh-HK-HiuMaanNeural",
        "rate": "-5%",
        "pitch": "-2Hz",
        "isBuiltIn": False,
        "previewLine": "准备开始啦，呼气用力向上收紧，保持住唔好借力，三、二、一，彻底放松。",
    },
    {
        "id": "pro_anchor_v1",
        "emoji": "🎙️",
        "name": "专业播音",
        "title": "专业播音 · 沉稳科学",
        "styleTag": "清晰标准节拍 · 真人神经音色",
        "voice": "zh-CN-YunyangNeural",
        "rate": "-2%",
        "pitch": "-2Hz",
        "isBuiltIn": False,
        "previewLine": "现在开始盆底肌节拍训练，呼气时向上收紧，吸气时充分放松。",
    },
]

CUES = {
    "countdown_3": "三",
    "countdown_2": "二",
    "countdown_1": "一",
    "ready": "准备开始，保持均匀呼吸",
    "contract": "呼气，用力夹紧上提",
    "quick_contract": "快收，夹紧！",
    "hold": "稳住核心，保持住",
    "relax": "吸气，彻底放松下沉",
    "complete": "太棒了，本次训练圆满完成",
}


async def synth_one(text: str, voice: str, rate: str, pitch: str, out_path: Path):
    comm = edge_tts.Communicate(text=text, voice=voice, rate=rate, pitch=pitch)
    await comm.save(str(out_path))


async def build_pack(pack: dict) -> dict:
    pack_id = pack["id"]
    pack_dir = ROOT / "packs" / pack_id
    pack_dir.mkdir(parents=True, exist_ok=True)

    tasks = [
        synth_one(pack["previewLine"], pack["voice"], pack["rate"], pack["pitch"], pack_dir / "preview.mp3")
    ]
    for cue_key, cue_text in CUES.items():
        tasks.append(
            synth_one(cue_text, pack["voice"], pack["rate"], pack["pitch"], pack_dir / f"{cue_key}.mp3")
        )
    await asyncio.gather(*tasks)

    # Create downloadable ZIP for the voice pack
    zip_path = ROOT / "packs" / f"{pack_id}.zip"
    with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
        for mp3 in sorted(pack_dir.glob("*.mp3")):
            zf.write(mp3, arcname=mp3.name)

    size_kb = max(1, round(zip_path.stat().st_size / 1024))
    size_mb = round(zip_path.stat().st_size / (1024 * 1024), 2)

    # Bundle built-in pack into Android app assets
    if pack["isBuiltIn"]:
        dest = APP_ASSETS_DIR / pack_id
        if dest.exists():
            shutil.rmtree(dest)
        shutil.copytree(pack_dir, dest)

    return {
        "id": pack_id,
        "emoji": pack["emoji"],
        "name": pack["name"],
        "title": pack["title"],
        "styleTag": pack["styleTag"],
        "description": f"{size_kb} KB · {pack['styleTag']}",
        "sizeMb": size_mb,
        "sampleUrl": f"{CDN_BASE}/packs/{pack_id}/preview.mp3",
        "downloadUrl": f"{CDN_BASE}/packs/{pack_id}.zip",
        "isBuiltIn": pack["isBuiltIn"],
        "isDownloaded": pack["isBuiltIn"],
        "previewLine": pack["previewLine"],
    }


async def main():
    manifest_packs = []
    for p in PACKS:
        print(f"Generating neural human voice pack: {p['id']} ({p['voice']})...")
        entry = await build_pack(p)
        manifest_packs.append(entry)

    manifest = {
        "version": 2,
        "updatedAt": "2026-12-06",
        "packs": manifest_packs,
    }
    (ROOT / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    print(f"Done! Generated {len(manifest_packs)} neural human voice packs.")


if __name__ == "__main__":
    asyncio.run(main())
