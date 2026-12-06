#!/usr/bin/env python3
import asyncio
import json
import shutil
import zipfile
from pathlib import Path
import edge_tts

ROOT = Path(__file__).resolve().parent
APP_ASSETS_DIR = ROOT.parent.parent / "app" / "src" / "main" / "assets" / "voice_packs"
RAW_BASE = "https://raw.githubusercontent.com/WJGouzi/lifeAssistance/main/assets-src/voice-packs"

# 8 ALL-FEMALE Neural Voices with distinct personality scripts (v4 IDs to guarantee zero stale male cache)
PACKS = [
    {
        "id": "yujie_v4",
        "emoji": "💋",
        "name": "御姐风",
        "title": "御姐风 · 成熟磁性",
        "styleTag": "酷飒掌控女声 · 角色专属交互",
        "voice": "zh-CN-XiaoxiaoNeural",
        "rate": "-4%",
        "pitch": "-8Hz",
        "isBuiltIn": True,
        "previewLine": "听我的口令，别分心。吸气准备，跟我一起用力夹紧，再坚持两秒，很好，彻底放松。",
        "cues": {
            "session_start": "准备好了吗？听我的口令，别分心，今天我要看到你的专注。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "夹紧",
            "quick_contract": "快收",
            "relax": "放松",
            "hold_mid": "别想偷懒，我知道你快酸了，再给我顶住两秒。",
            "anti_comp": "小腹和臀部给我松开，别用蛮力借力，要精准。",
            "halfway": "不错，已经过半了，保持这个掌控感。",
            "last_rep": "最后一次了，别松劲，做到极致。",
            "long_hold_start": "进入长耐力挑战，用五成力稳住，保持呼吸，不许憋气。",
            "rest": "干得漂亮，休息十五秒，深呼吸调整好，下一组继续。",
            "complete": "很棒，今天的表现我很满意，记住这种掌控自己的感觉。",
        },
    },
    {
        "id": "chunyu_v4",
        "emoji": "🌸",
        "name": "纯欲风",
        "title": "纯欲风 · 温柔贴耳",
        "styleTag": "轻柔挑逗女声 · 角色专属交互",
        "voice": "zh-CN-XiaoyiNeural",
        "rate": "-10%",
        "pitch": "+4Hz",
        "isBuiltIn": False,
        "previewLine": "乖，戴好耳机了吗？是不是快坚持不住啦？再为我忍一下下嘛，马上就放松哦。",
        "cues": {
            "session_start": "乖，戴好耳机了吗？接下来只听我的声音，慢慢跟着我哦。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "夹紧哦",
            "quick_contract": "快收呀",
            "relax": "放松啦",
            "hold_mid": "是不是快坚持不住啦？再为我忍一下下嘛，马上就好咯。",
            "anti_comp": "小腹别绷那么紧呀，放松一点，只让那里悄悄用力就好。",
            "halfway": "哇，已经坚持一半啦，你比我想象中还要厉害呢。",
            "last_rep": "最后一次啦，认真做完，等下好好夸夸你哦。",
            "long_hold_start": "接下来要坚持久一点哦，轻轻用一半的力气，跟着我慢慢呼吸。",
            "rest": "辛苦啦，先喘口气歇一会儿，听着呼吸放松下来，马上继续陪你。",
            "complete": "太棒啦，全部完成了呢，今天的你真的超级迷人哦。",
        },
    },
    {
        "id": "energetic_f_v4",
        "emoji": "🔥",
        "name": "活力女私教",
        "title": "活力女私教 · 清亮元气",
        "styleTag": "热血元气女声 · 角色专属交互",
        "voice": "zh-CN-XiaoxiaoNeural",
        "rate": "+6%",
        "pitch": "+6Hz",
        "isBuiltIn": False,
        "previewLine": "嗨！欢迎回来，跟着我的节拍收紧核心，顶住顶住别松懈，漂亮，彻底放松！",
        "cues": {
            "session_start": "嗨！欢迎回来，今天状态拉满，跟着我的节拍冲起来！",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收紧",
            "quick_contract": "快收",
            "relax": "放松",
            "hold_mid": "顶住顶住！酸胀感就是进步的信号，千万别松！",
            "anti_comp": "注意检查核心！小腹松软、臀部不夹紧，动作非常标准！",
            "halfway": "漂亮！已经过半了，节奏太稳了，继续加油！",
            "last_rep": "最后一次冲刺！拿出你最稳的状态，搞定它！",
            "long_hold_start": "耐力挑战来啦！稳住五成张力，均匀呼吸，你能行！",
            "rest": "完美拿下这组！休息十五秒喝口气，准备迎接下一组！",
            "complete": "太厉害了！今日课表全部通关，坚持下去效果肉眼可见！",
        },
    },
    {
        "id": "midnight_v4",
        "emoji": "🌙",
        "name": "深夜助眠风",
        "title": "深夜助眠风 · 气声低语",
        "styleTag": "舒缓治愈女声 · 角色专属交互",
        "voice": "zh-TW-HsiaoYuNeural",
        "rate": "-14%",
        "pitch": "-4Hz",
        "isBuiltIn": False,
        "previewLine": "夜深了，放空思绪，顺着呼吸轻轻收紧片刻，然后把全身压力彻底放空。",
        "cues": {
            "session_start": "夜深了，放空思绪，跟着我的轻声引导，安静地感受身体。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "轻收",
            "quick_contract": "微提",
            "relax": "放空",
            "hold_mid": "慢慢来，不需要紧绷，顺着呼吸再轻柔地稳住片刻。",
            "anti_comp": "松开眉心和小腹，把力气轻柔地收回到盆底中心。",
            "halfway": "已经过半了，你的呼吸非常平稳，继续享受这份安静。",
            "last_rep": "最后一次了，轻轻提拉，随后彻底交还给放松。",
            "long_hold_start": "这是一段悠长的耐力保持，用最柔和的五成力，自然呼吸。",
            "rest": "很舒缓，现在闭上眼休息片刻，感受全身的压力散开。",
            "complete": "今天的练习结束了，愿你带着这份松弛，拥有一夜好眠。",
        },
    },
    {
        "id": "taiwan_soft_v4",
        "emoji": "🧋",
        "name": "软糯台腔",
        "title": "软糯台腔 · 甜美陪伴",
        "styleTag": "甜美夸夸女声 · 角色专属交互",
        "voice": "zh-TW-HsiaoChenNeural",
        "rate": "-4%",
        "pitch": "+2Hz",
        "isBuiltIn": False,
        "previewLine": "哈喽，我会一直在耳机里陪着你喔！有点酸的话再撑一下下，你超棒的啦！",
        "cues": {
            "session_start": "哈喽，准备好要开始了吗？我会一直在耳机里陪着你喔。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "夹紧喔",
            "quick_contract": "快收喔",
            "relax": "放松啰",
            "hold_mid": "哎呀是不是有点酸了？再撑一下下就好，你超棒的啦！",
            "anti_comp": "记得肚子要软软的喔，不要偷偷憋气，慢慢吐气就好。",
            "halfway": "哇塞已经一半了耶，你的节奏抓得好好喔！",
            "last_rep": "最后一下下啰，集中精神，完美收尾吧！",
            "long_hold_start": "接下来是长耐力挑战喔，轻轻稳住一半力气，不要紧张。",
            "rest": "好厉害喔！先休息一下下，深呼吸放松，等下我们继续。",
            "complete": "耶，全部完成啰！今天也很自律呢，给你一个大大的赞！",
        },
    },
    {
        "id": "cantonese_v4",
        "emoji": "🌿",
        "name": "温柔粤语",
        "title": "温柔粤语 · 港风私教",
        "styleTag": "温柔粤语女声 · 角色专属交互",
        "voice": "zh-HK-HiuMaanNeural",
        "rate": "-4%",
        "pitch": "-2Hz",
        "isBuiltIn": False,
        "previewLine": "准备开始啦，顶住呀，知你有啲攰啦，再坚持多两秒就得，好叻呀，彻底放松。",
        "cues": {
            "session_start": "准备开始啦，放松心情，跟住我嘅节奏一齐练。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收紧",
            "quick_contract": "快收",
            "relax": "放松",
            "hold_mid": "顶住呀，知你有啲攰啦，再坚持多两秒就得！",
            "anti_comp": "记住肚腩同臀部要放松，唔好借力，保持自然呼吸。",
            "halfway": "好叻呀，已经过咗一半啦，继续保持！",
            "last_rep": "最后一次啦，俾心机做好佢！",
            "long_hold_start": "而家进入长耐力挑战，用五成力稳住，千祈唔好闭气。",
            "rest": "做得好好呀，休息十五秒抖下气，阵间继续。",
            "complete": "好叻呀！今日全部完成晒啦，记得听日继续坚持呀。",
        },
    },
    {
        "id": "hk_sunny_v4",
        "emoji": "✨",
        "name": "港风甜系",
        "title": "港风甜系 · 轻快陪伴",
        "styleTag": "清甜港风女声 · 角色专属交互",
        "voice": "zh-HK-HiuGaaiNeural",
        "rate": "-2%",
        "pitch": "+3Hz",
        "isBuiltIn": False,
        "previewLine": "Hello 呀，今日状态几好喔，加油呀就快掂啦，一齐轻松搞掂今日嘅训练！",
        "cues": {
            "session_start": "Hello 呀，今日状态几好喔，一齐轻松搞掂今日嘅训练！",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "夹紧",
            "quick_contract": "快收",
            "relax": "放松",
            "hold_mid": "加油呀，就快掂啦，唔好放手呀！",
            "anti_comp": "肩膀同肚仔松一松呀，净系集中喺核心就够啦。",
            "halfway": "已经一半啦，节奏好靓呀！",
            "last_rep": "最后一下冲刺啦，加油！",
            "long_hold_start": "耐力挑战开始啦，用一半力稳住，慢慢呼气吸气。",
            "rest": "歇一歇十五秒，顺顺气，好快开始下一组。",
            "complete": "搞掂晒！今日表现满分，为你鼓掌呀！",
        },
    },
    {
        "id": "shaanxi_warm_v4",
        "emoji": "🎀",
        "name": "邻家学姐",
        "title": "邻家学姐 · 亲切自然",
        "styleTag": "知心学姐女声 · 角色专属交互",
        "voice": "zh-CN-shaanxi-XiaoniNeural",
        "rate": "-4%",
        "pitch": "+0Hz",
        "isBuiltIn": False,
        "previewLine": "放轻松不用有压力，感觉有点发酸说明找准位置了，再稳住一下，然后彻底放松。",
        "cues": {
            "session_start": "放轻松，不用有压力，我一步一步带你完成今天的训练。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收紧",
            "quick_contract": "快收",
            "relax": "放松",
            "hold_mid": "感觉有点发酸很正常，说明找准位置了，再稳住一下。",
            "anti_comp": "留意一下小腹和臀部，让它们保持松软，不要屏住呼吸。",
            "halfway": "已经完成一半了，节奏很稳，继续保持这种专注。",
            "last_rep": "这组最后一次了，把动作做完整再放松。",
            "long_hold_start": "接下来是耐力保持，用五成力气稳稳托住，保持正常呼吸。",
            "rest": "做得很扎实，现在休息十五秒，深呼吸让盆底彻底回位。",
            "complete": "太好了，今天的课程全部完成了，你又比昨天更强了一点。",
        },
    },
]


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
    for cue_key, cue_text in pack["cues"].items():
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
        if APP_ASSETS_DIR.exists():
            shutil.rmtree(APP_ASSETS_DIR)
        shutil.copytree(pack_dir, APP_ASSETS_DIR / pack_id)

    return {
        "id": pack_id,
        "emoji": pack["emoji"],
        "name": pack["name"],
        "title": pack["title"],
        "styleTag": pack["styleTag"],
        "description": f"{size_kb} KB · {pack['styleTag']}",
        "sizeMb": size_mb,
        "sampleUrl": f"{RAW_BASE}/packs/{pack_id}/preview.mp3",
        "downloadUrl": f"{RAW_BASE}/packs/{pack_id}.zip",
        "isBuiltIn": pack["isBuiltIn"],
        "isDownloaded": pack["isBuiltIn"],
        "previewLine": pack["previewLine"],
    }


async def main():
    packs_root = ROOT / "packs"
    if packs_root.exists():
        shutil.rmtree(packs_root)
    packs_root.mkdir(parents=True, exist_ok=True)

    manifest_packs = []
    for p in PACKS:
        print(f"Generating v4 persona female voice pack: {p['id']} ({p['voice']})...")
        entry = await build_pack(p)
        manifest_packs.append(entry)

    manifest = {
        "version": 4,
        "updatedAt": "2026-12-06",
        "packs": manifest_packs,
    }
    (ROOT / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    print(f"Done! Generated {len(manifest_packs)} v4 all-female interactive persona voice packs.")


if __name__ == "__main__":
    asyncio.run(main())
