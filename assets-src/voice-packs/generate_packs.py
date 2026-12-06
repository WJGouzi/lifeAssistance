#!/usr/bin/env python3
import asyncio
import json
import shutil
import zipfile
from pathlib import Path
import edge_tts

ROOT = Path(__file__).resolve().parent
APP_ASSETS_DIR = ROOT.parent.parent / "app" / "src" / "main" / "assets" / "voice_packs"
CDN_BASE = "https://cdn.jsdelivr.net/gh/WJGouzi/lifeAssistance@main/assets-src/voice-packs"

# 100% Female Chinese Neural Voices (Zero male voices)
PACKS = [
    {
        "id": "yujie_v1",
        "emoji": "💋",
        "name": "御姐风",
        "title": "御姐风 · 成熟磁性",
        "styleTag": "强节奏女声 · 真人神经音色",
        "voice": "zh-CN-XiaoxiaoNeural",
        "rate": "-4%",
        "pitch": "-8Hz",
        "isBuiltIn": True,
        "previewLine": "吸气准备，跟我一起用力夹紧上提，三、二、一，很好，彻底放松。",
    },
    {
        "id": "chunyu_v1",
        "emoji": "🌸",
        "name": "纯欲风",
        "title": "纯欲风 · 温柔贴耳",
        "styleTag": "轻柔女声 · 真人神经音色",
        "voice": "zh-CN-XiaoyiNeural",
        "rate": "-10%",
        "pitch": "+4Hz",
        "isBuiltIn": False,
        "previewLine": "慢慢吸气，把注意力放回核心，轻轻夹紧保持住，再温柔放松哦。",
    },
    {
        "id": "energetic_v1",
        "emoji": "🔥",
        "name": "活力女私教",
        "title": "活力女私教 · 清亮元气",
        "styleTag": "元气女私教 · 真人神经音色",
        "voice": "zh-CN-XiaoxiaoNeural",
        "rate": "+6%",
        "pitch": "+5Hz",
        "isBuiltIn": False,
        "previewLine": "准备好了吗？跟着我的节拍收紧核心，保持微笑别憋气，彻底放松！",
    },
    {
        "id": "midnight_v1",
        "emoji": "🌙",
        "name": "深夜助眠风",
        "title": "深夜助眠风 · 气声低语",
        "styleTag": "舒缓女声 · 真人神经音色",
        "voice": "zh-TW-HsiaoYuNeural",
        "rate": "-14%",
        "pitch": "-4Hz",
        "isBuiltIn": False,
        "previewLine": "放慢呼吸节奏，轻轻收紧，然后随着呼气把全身压力彻底放空。",
    },
    {
        "id": "taiwan_soft_v1",
        "emoji": "🧋",
        "name": "软糯台腔",
        "title": "软糯台腔 · 甜美陪伴",
        "styleTag": "甜美台腔女声 · 真人神经音色",
        "voice": "zh-TW-HsiaoChenNeural",
        "rate": "-4%",
        "pitch": "+2Hz",
        "isBuiltIn": False,
        "previewLine": "来，跟着我的节奏一起哦，轻轻往上提拉夹紧，很棒，现在慢慢放松。",
    },
    {
        "id": "cantonese_v1",
        "emoji": "🌿",
        "name": "温柔粤语",
        "title": "温柔粤语 · 港风私教",
        "styleTag": "温柔粤语女声 · 真人神经音色",
        "voice": "zh-HK-HiuMaanNeural",
        "rate": "-4%",
        "pitch": "-2Hz",
        "isBuiltIn": False,
        "previewLine": "准备开始啦，呼气用力向上收紧，保持住唔好借力，三、二、一，彻底放松。",
    },
    {
        "id": "hk_sunny_v1",
        "emoji": "✨",
        "name": "港风甜系",
        "title": "港风甜系 · 轻快陪伴",
        "styleTag": "清甜港风女声 · 真人神经音色",
        "voice": "zh-HK-HiuGaaiNeural",
        "rate": "-2%",
        "pitch": "+3Hz",
        "isBuiltIn": False,
        "previewLine": "好叻呀，保持均匀呼吸，呼气收紧核心，吸气慢慢放松，我陪你一起练。",
    },
    {
        "id": "shaanxi_warm_v1",
        "emoji": "🎀",
        "name": "邻家学姐",
        "title": "邻家学姐 · 亲切自然",
        "styleTag": "亲切女声 · 真人神经音色",
        "voice": "zh-CN-shaanxi-XiaoniNeural",
        "rate": "-4%",
        "pitch": "+0Hz",
        "isBuiltIn": False,
        "previewLine": "放松肩膀不要紧张，跟着节拍稳稳收紧，再彻底放松，节奏非常棒。",
    },
]

# Crisp short cues (< 0.55s for active transitions) to guarantee exact audio-visual sync
CUES = {
    "countdown_3": "三",
    "countdown_2": "二",
    "countdown_1": "一",
    "ready": "准备开始",
    "contract": "收紧",
    "quick_contract": "快收",
    "hold": "保持住",
    "relax": "放松",
    "rest": "组间休息，调整呼吸",
    "complete": "太棒了，今日训练圆满完成",
}


async def synth_one(text: str, voice: str, rate: str, pitch: str, out_path: Path):
    comm = edge_tts.Communicate(text=text, voice=voice, rate=rate, pitch=pitch)
    await comm.save(str(out_path))


async def build_pack(pack: dict) -> dict:
    pack_id = pack["id"]
    pack_dir = ROOT / "packs" / pack_id
    if pack_dir.exists():
        shutil.rmtree(pack_dir)
    pack_dir.mkdir(parents=True, exist_ok=True)

    tasks = [
        synth_one(pack["previewLine"], pack["voice"], pack["rate"], pack["pitch"], pack_dir / "preview.mp3")
    ]
    for cue_key, cue_text in CUES.items():
        tasks.append(
            synth_one(cue_text, pack["voice"], pack["rate"], pack["pitch"], pack_dir / f"{cue_key}.mp3")
        )
    await asyncio.gather(*tasks)

    zip_path = ROOT / "packs" / f"{pack_id}.zip"
    with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
        for mp3 in sorted(pack_dir.glob("*.mp3")):
            zf.write(mp3, arcname=mp3.name)

    size_kb = max(1, round(zip_path.stat().st_size / 1024))
    size_mb = round(zip_path.stat().st_size / (1024 * 1024), 2)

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
    # Clean old male voice packs if present
    for old_id in ["coach_male_v1", "pro_anchor_v1"]:
        old_dir = ROOT / "packs" / old_id
        old_zip = ROOT / "packs" / f"{old_id}.zip"
        if old_dir.exists():
            shutil.rmtree(old_dir)
        if old_zip.exists():
            old_zip.unlink()

    manifest_packs = []
    for p in PACKS:
        print(f"Generating female neural voice pack: {p['id']} ({p['voice']})...")
        entry = await build_pack(p)
        manifest_packs.append(entry)

    manifest = {
        "version": 3,
        "updatedAt": "2026-12-06",
        "packs": manifest_packs,
    }
    (ROOT / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    print(f"Done! Generated {len(manifest_packs)} all-female neural voice packs.")


if __name__ == "__main__":
    asyncio.run(main())
