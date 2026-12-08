#!/usr/bin/env python3
import argparse
import asyncio
import json
import math
import shutil
import subprocess
import tempfile
import zipfile
from array import array
from datetime import date
from pathlib import Path
import edge_tts

ROOT = Path(__file__).resolve().parent
APP_ASSETS_DIR = ROOT.parent.parent / "app" / "src" / "main" / "assets" / "voice_packs"
RAW_BASE = "https://raw.githubusercontent.com/WJGouzi/lifeAssistance/main/assets-src/voice-packs"

# Seven built-in voices share the same short action words and keep their own coaching lines.
PACKS = [
    {
        "id": "yujie_v5",
        "emoji": "💋",
        "name": "御姐风",
        "title": "御姐风 · 成熟磁性",
        "styleTag": "酷飒掌控女声 · 分阶段自然交互",
        "voice": "zh-CN-XiaoxiaoNeural",
        "rate": "-4%",
        "pitch": "-8Hz",
        "isBuiltIn": True,
        "previewLine": "听好节拍。收，轻轻上提。放，慢慢松开。保持自然呼吸。",
        "cues": {
            "session_start": "准备好了吗？放慢呼吸，听我的节奏开始。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收",
            "contract_2": "收",
            "contract_3": "收",
            "quick_contract": "收",
            "quick_contract_2": "收",
            "inhale": "轻吸",
            "relax": "放",
            "relax_2": "放",
            "relax_3": "放",
            "relax_short": "放",
            "force_location": "发力时轻提盆底，保持小腹和臀部放松。",
            "burst_intro": "接下来进入爆发训练，注意快提快放、每次彻底归零，跟紧我的短口令。",
            "hold_early_1": "保持呼吸均匀，专注盆底发力的位置。",
            "hold_early_2": "节奏很稳，肩膀和小腹都放轻松。",
            "hold_late_1": "稳住，呼吸放匀。",
            "hold_late_2": "保持上提，小腹放松。",
            "anti_comp": "检查一下，小腹和臀部保持松软，不要借力。",
            "anti_comp_2": "别憋气，保持自然呼吸。",
            "halfway": "节奏很稳，接着来。",
            "last_rep": "下一次是这组最后一下。",
            "long_hold_start": "进入耐力段，稳住，照常呼吸。",
            "rest": "这组完成得不错，休息一下，深呼吸调整状态。",
            "rest_2": "放松喘口气，让肌肉完全回位，马上继续。",
            "rest_chat_1": "趁着休息把肩膀彻底沉下去，跟着呼吸数三拍，调整好才配拿满分。",
            "rest_chat_2": "别分心看别处，感受一下盆底完全松开后的温热感，这才是有效训练。",
            "rest_ready": "准备下一组。",
            "complete": "本次训练任务全部完成",
        },
    },
    {
        "id": "sichuan_sweet_v5",
        "emoji": "🌶️",
        "name": "甜美川妹子",
        "title": "甜美川妹子 · 温柔四川话",
        "styleTag": "甜糯成都妹子 · 亲切陪伴交互",
        "voice": "zh-CN-XiaoyiNeural",
        "rate": "-5%",
        "pitch": "+5Hz",
        "isBuiltIn": True,
        "previewLine": "宝儿，跟到节拍哈。收，轻轻提。放，松开嘛。",
        "cues": {
            "session_start": "宝儿，准备好了莫得？跟到我慢慢练，莫慌哈。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收",
            "contract_2": "收",
            "contract_3": "收",
            "quick_contract": "收",
            "quick_contract_2": "收",
            "inhale": "轻吸",
            "relax": "放",
            "relax_2": "放",
            "relax_3": "放",
            "relax_short": "放",
            "force_location": "宝儿，盆底轻轻往上提，小肚子放软哈。",
            "burst_intro": "宝儿接下来是爆发训练哈，快提快放、每次彻底松开，跟紧我的短口令哟。",
            "hold_early_1": "慢慢找感觉嘛，呼吸要顺畅，巴适得很。",
            "hold_early_2": "节奏稳得很哟，小肚子放软莫紧绷哈。",
            "hold_late_1": "稳到哈，呼吸莫慌。",
            "hold_late_2": "小肚子放软，慢慢来嘛。",
            "anti_comp": "宝儿记到哈，小肚子和屁股都放软，莫借力哟。",
            "anti_comp_2": "莫憋气，照常呼吸哈。",
            "halfway": "要得，节奏稳得很。",
            "last_rep": "下一下就收尾咯。",
            "long_hold_start": "这一段稳久点哈，呼吸莫停。",
            "rest": "乖得很，先歇口气嘛，深呼吸放松一下，巴适。",
            "rest_2": "这组整得好安逸，歇一会儿我们接着来哈。",
            "rest_chat_1": "宝儿趁现在好好喘口气嘛，肩膀放塌、肚子放软，巴适得很哟。",
            "rest_chat_2": "嘿嘿，练得真乖，喝口水润润喉咙，放松好了我们再接着整起哈。",
            "rest_ready": "宝儿，准备下一组。",
            "complete": "本次训练任务全部完成",
        },
    },
    {
        "id": "chunyu_v5",
        "emoji": "🌸",
        "name": "纯欲风",
        "title": "纯欲风 · 温柔贴耳",
        "styleTag": "轻柔贴耳女声 · 分阶段自然交互",
        "voice": "zh-CN-XiaoyiNeural",
        "rate": "-10%",
        "pitch": "+3Hz",
        "isBuiltIn": True,
        "previewLine": "跟着我慢慢来哦。收，轻轻上提。放，把力气松开。",
        "cues": {
            "session_start": "乖，戴好耳机了吗？放松下来，慢慢跟着我哦。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收",
            "contract_2": "收",
            "contract_3": "收",
            "quick_contract": "收",
            "quick_contract_2": "收",
            "inhale": "轻吸",
            "relax": "放",
            "relax_2": "放",
            "relax_3": "放",
            "relax_short": "放",
            "force_location": "找找盆底轻轻向上提的感觉，小腹松开哦。",
            "burst_intro": "接下来是爆发训练哦，快提快放、每次彻底松开，只听我的短口令就好啦。",
            "hold_early_1": "不着急呀，顺着呼气慢慢感受发力的位置。",
            "hold_early_2": "做得很温柔呢，呼吸保持平稳就好。",
            "hold_late_1": "再稳一会儿哦。",
            "hold_late_2": "肩膀放软，呼吸慢慢来。",
            "anti_comp": "小腹别绷那么紧呀，放松一点，只让那里悄悄用力。",
            "anti_comp_2": "记得照常呼吸哦。",
            "halfway": "节奏稳住啦，继续哦。",
            "last_rep": "下一次就是最后一下啦。",
            "long_hold_start": "这一段要稳久一点哦，慢慢呼吸。",
            "rest": "辛苦啦，先喘口气歇一会儿，听着呼吸彻底放松下来。",
            "rest_2": "表现真好，先休息几秒，马上继续陪着你哦。",
            "rest_chat_1": "趁着休息闭上眼感受一下心跳嘛，我就在耳机里静静陪着你哦。",
            "rest_chat_2": "把全身的力气都卸下来呀，放松到位了，下一组才能更厉害呢。",
            "rest_ready": "准备好啦，下一组。",
            "complete": "本次训练任务全部完成",
        },
    },
    {
        "id": "energetic_f_v5",
        "emoji": "🔥",
        "name": "活力女私教",
        "title": "活力女私教 · 清亮元气",
        "styleTag": "热血元气女声 · 分阶段自然交互",
        "voice": "zh-CN-XiaoxiaoNeural",
        "rate": "+5%",
        "pitch": "+5Hz",
        "isBuiltIn": True,
        "previewLine": "听好节拍！收，向上提。放，完全松开。就这个节奏！",
        "cues": {
            "session_start": "嗨！欢迎回来，调整好呼吸，跟着我的节拍开始！",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收",
            "contract_2": "收",
            "contract_3": "收",
            "quick_contract": "收",
            "quick_contract_2": "收",
            "inhale": "轻吸",
            "relax": "放",
            "relax_2": "放",
            "relax_3": "放",
            "relax_short": "放",
            "force_location": "盆底向上轻提，保持小腹和臀部放松！",
            "burst_intro": "准备进入爆发训练！快提快放、每次彻底归零，跟紧我的短口令，走起！",
            "hold_early_1": "节奏太稳了！保持顺畅呼气，找准发力点。",
            "hold_early_2": "动作很标准，肩膀和腹部保持松软。",
            "hold_late_1": "保持呼吸，稳住！",
            "hold_late_2": "小腹放松，节奏稳住！",
            "anti_comp": "检查一下核心！小腹松软、臀部不夹紧，非常棒！",
            "anti_comp_2": "别憋气，照常呼吸！",
            "halfway": "节奏很稳，继续！",
            "last_rep": "下一下就收尾，稳住！",
            "long_hold_start": "耐力段来了！稳住，保持呼吸。",
            "rest": "完美拿下这组！深呼吸休息片刻，准备迎接下一组！",
            "rest_2": "干得漂亮！先彻底放松几秒，恢复精力继续！",
            "rest_chat_1": "趁组休抖抖肩膀、大口深呼吸，让血液循环起来，状态越来越棒！",
            "rest_chat_2": "每一次彻底放松都是为了下一次更稳的发力，你已经领先很多人啦！",
            "rest_ready": "准备，下一组！",
            "complete": "本次训练任务全部完成",
        },
    },
    {
        "id": "midnight_v5",
        "emoji": "🌙",
        "name": "深夜助眠风",
        "title": "深夜助眠风 · 气声低语",
        "styleTag": "舒缓治愈女声 · 分阶段自然交互",
        "voice": "zh-TW-HsiaoYuNeural",
        "rate": "-14%",
        "pitch": "-4Hz",
        "isBuiltIn": True,
        "previewLine": "跟着轻柔的节拍。收，柔和上提。放，缓缓松开。",
        "cues": {
            "session_start": "夜深了，放空思绪，顺着我的轻声引导慢慢开始。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收",
            "contract_2": "收",
            "contract_3": "收",
            "quick_contract": "收",
            "quick_contract_2": "收",
            "inhale": "轻吸",
            "relax": "放",
            "relax_2": "放",
            "relax_3": "放",
            "relax_short": "放",
            "force_location": "让盆底柔和地向上托起，把小腹和臀部放松。",
            "burst_intro": "接下来是轻快的爆发训练，干脆提拉后立刻归零放松，跟着短口令就好。",
            "hold_early_1": "慢慢来，顺着柔和的呼气，安静感受身体。",
            "hold_early_2": "不需要紧绷，让呼吸带着力量平稳停留。",
            "hold_late_1": "顺着呼吸，柔和稳住。",
            "hold_late_2": "松开肩膀，让气息流动。",
            "anti_comp": "松开眉心和小腹，把力气轻柔地收回到盆底中心。",
            "anti_comp_2": "让气息自然流动。",
            "halfway": "这个节奏很好，慢慢继续。",
            "last_rep": "下一次是最后一下。",
            "long_hold_start": "轻柔地稳住，让气息自然流动。",
            "rest": "很舒缓，现在闭上眼休息片刻，感受全身的压力散开。",
            "rest_2": "慢慢吸气再呼气，让身体完全松弛下来。",
            "rest_chat_1": "什么都不用想，只听着平稳的呼吸声，让盆底和腹部一起彻底柔软下来。",
            "rest_chat_2": "感受身体渐渐变暖、变轻，这份安静的自律本身就很治愈。",
            "rest_ready": "轻轻准备下一组。",
            "complete": "本次训练任务全部完成",
        },
    },
    {
        "id": "taiwan_soft_v5",
        "emoji": "🧋",
        "name": "软糯台腔",
        "title": "软糯台腔 · 甜美陪伴",
        "styleTag": "甜美夸夸女声 · 分阶段自然交互",
        "voice": "zh-TW-HsiaoChenNeural",
        "rate": "-4%",
        "pitch": "+2Hz",
        "isBuiltIn": True,
        "previewLine": "跟着节拍喔。收，轻轻往上提。放，慢慢松开啰。",
        "cues": {
            "session_start": "哈喽，放轻松，我会一直在耳机里陪着你喔。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收",
            "contract_2": "收",
            "contract_3": "收",
            "quick_contract": "收",
            "quick_contract_2": "收",
            "inhale": "轻吸",
            "relax": "放",
            "relax_2": "放",
            "relax_3": "放",
            "relax_short": "放",
            "force_location": "盆底轻轻往上提喔，肚子放软就好啦。",
            "burst_intro": "接下来是爆发训练喔，快提快放、每次都要完全松开，跟着我的短口令来吧！",
            "hold_early_1": "节奏抓得好好喔，保持顺畅呼吸就好。",
            "hold_early_2": "慢慢感受发力的位置，不用急喔。",
            "hold_late_1": "稳住就好喔。",
            "hold_late_2": "不要赶，保持呼吸喔。",
            "anti_comp": "记得肚子要软软的喔，不要偷偷借力。",
            "anti_comp_2": "照常呼吸喔。",
            "halfway": "节奏很好喔，继续。",
            "last_rep": "下一次是最后一下啰。",
            "long_hold_start": "这一段稳久一点喔，照常呼吸。",
            "rest": "好厉害喔！先休息一下下，深呼吸放松，等下我们继续。",
            "rest_2": "做得很棒呢，先喘口气让肌肉归位喔。",
            "rest_chat_1": "趁休息晃一晃肩膀、把肚子彻底放软喔，你今天真的好认真呢！",
            "rest_chat_2": "慢慢呼吸不要急，我会一直在这里陪你把课表做完喔。",
            "rest_ready": "准备下一组啰。",
            "complete": "本次训练任务全部完成",
        },
    },
    {
        "id": "shaanxi_warm_v5",
        "emoji": "🎀",
        "name": "邻家学姐",
        "title": "邻家学姐 · 亲切自然",
        "styleTag": "知心学姐女声 · 分阶段自然交互",
        "voice": "zh-CN-shaanxi-XiaoniNeural",
        "rate": "-4%",
        "pitch": "+0Hz",
        "isBuiltIn": True,
        "previewLine": "我带你跟节拍。收，稳稳上提。放，完全松开。",
        "cues": {
            "session_start": "放轻松，不用有压力，我一步一步带你练。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收",
            "contract_2": "收",
            "contract_3": "收",
            "quick_contract": "收",
            "quick_contract_2": "收",
            "inhale": "轻吸",
            "relax": "放",
            "relax_2": "放",
            "relax_3": "放",
            "relax_short": "放",
            "force_location": "感受盆底向上轻提，小腹和臀部放松。",
            "burst_intro": "下面进入爆发训练，注意快提快放、彻底归零，跟紧我的短口令。",
            "hold_early_1": "呼吸很稳，慢慢感受盆底向上托起的感觉。",
            "hold_early_2": "动作很扎实，保持肩膀和腹部放松。",
            "hold_late_1": "跟着呼吸，稳住动作。",
            "hold_late_2": "肩腹松软，保持节奏。",
            "anti_comp": "留意一下小腹和臀部，让它们保持松软。",
            "anti_comp_2": "自然呼吸，别屏气。",
            "halfway": "做得扎实，稳住节奏。",
            "last_rep": "下一次是这组最后一下。",
            "long_hold_start": "这一段稳稳托住，正常呼吸。",
            "rest": "做得很扎实，现在休息一下，深呼吸让盆底彻底回位。",
            "rest_2": "这组完成得很好，先放松歇几秒，准备下一组。",
            "rest_chat_1": "组间休息很重要哦，让小腹和臀部完全松弛下来，下一组才不会代偿。",
            "rest_chat_2": "趁这几秒调整一下坐姿或站姿，保持脊椎舒展，你做得非常稳。",
            "rest_ready": "准备开始下一组。",
            "complete": "本次训练任务全部完成",
        },
    },
]

SEM = asyncio.Semaphore(6)
SAMPLE_RATE = 24_000
ACTION_CUES = {
    "contract", "contract_2", "contract_3", "quick_contract", "quick_contract_2",
    "inhale", "relax", "relax_2", "relax_3", "relax_short",
}


def process_audio(source: Path, output: Path, short_cue: bool):
    raw = subprocess.check_output([
        "ffmpeg", "-nostdin", "-v", "error", "-i", str(source), "-ac", "1",
        "-ar", str(SAMPLE_RATE), "-f", "s16le", "pipe:1",
    ])
    samples = array("h", raw)
    frame = SAMPLE_RATE // 100
    threshold = (32768 * 10 ** (-46 / 20)) ** 2
    active = []
    for offset in range(0, len(samples), frame):
        window = samples[offset:offset + frame]
        energy = sum(sample * sample for sample in window)
        if energy > threshold * len(window):
            active.append((offset, energy, len(window)))
    if not active:
        raise ValueError(f"Empty voice clip: {output.name}")

    head_ms, tail_ms = (18, 35) if short_cue else (28, 65)
    start = max(0, active[0][0] - SAMPLE_RATE * head_ms // 1000)
    end = min(len(samples), active[-1][0] + frame + SAMPLE_RATE * tail_ms // 1000)
    seconds = (end - start) / SAMPLE_RATE
    tempo = max(1.0, seconds / 0.45) if short_cue else 1.0
    rms = math.sqrt(sum(row[1] for row in active) / sum(row[2] for row in active))
    peak = max(abs(sample) for sample in samples[start:end])
    gain = min(32768 * 10 ** (-19 / 20) / rms, 32768 * 10 ** (-2 / 20) / peak)
    filters = [f"volume={gain:.5f}", "afade=t=in:d=0.005", f"afade=t=out:st={seconds - 0.015:.5f}:d=0.015"]
    if tempo > 1.0:
        filters.append(f"atempo={tempo:.5f}")
    subprocess.run([
        "ffmpeg", "-nostdin", "-v", "error", "-y", "-f", "s16le", "-ar", str(SAMPLE_RATE),
        "-ac", "1", "-i", "pipe:0", "-af", ",".join(filters), "-c:a", "libmp3lame",
        "-b:a", "48k", str(output),
    ], input=samples[start:end].tobytes(), check=True)


async def synth_one(text: str, pack: dict, short_cue: bool, output: Path):
    source = output.with_suffix(".raw.mp3")
    rate = "+12%" if short_cue else pack["rate"]
    for attempt in range(4):
        try:
            async with SEM:
                comm = edge_tts.Communicate(text=text, voice=pack["voice"], rate=rate, pitch=pack["pitch"])
                await asyncio.wait_for(comm.save(str(source)), timeout=30)
                await asyncio.to_thread(process_audio, source, output, short_cue)
            source.unlink()
            return
        except Exception:
            if attempt == 3:
                raise
            await asyncio.sleep(1.2 * (attempt + 1))


async def build_pack(pack: dict, output_dir: Path, selected_cues: set[str] | None) -> dict:
    pack_id = pack["id"]
    print(f"Generating {pack_id}", flush=True)
    pack_dir = output_dir / pack_id
    pack_dir.mkdir()
    clips = {"preview": pack["previewLine"], **pack["cues"]}
    unique = {}
    aliases = []
    for cue, text in clips.items():
        path = pack_dir / f"{cue}.mp3"
        if selected_cues is not None and cue not in selected_cues:
            shutil.copyfile(ROOT / "packs" / pack_id / path.name, path)
            continue
        short_cue = cue in ACTION_CUES or cue.startswith("countdown_")
        key = (text, short_cue)
        if key in unique:
            aliases.append((unique[key], path))
        else:
            unique[key] = path
    await asyncio.gather(*(synth_one(text, pack, short, path) for (text, short), path in unique.items()))
    for source, dest in aliases:
        shutil.copyfile(source, dest)

    zip_path = output_dir / f"{pack_id}.zip"
    with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as archive:
        for mp3 in sorted(pack_dir.glob("*.mp3")):
            archive.write(mp3, arcname=mp3.name)
    size = zip_path.stat().st_size
    print(f"Ready {pack_id}", flush=True)
    return {
        "id": pack_id,
        "emoji": pack["emoji"],
        "name": pack["name"],
        "title": pack["title"],
        "styleTag": pack["styleTag"],
        "description": f"内置离线 · {round(size / 1024)} KB · {pack['styleTag']}",
        "sizeMb": round(size / (1024 * 1024), 2),
        "sampleUrl": f"{RAW_BASE}/packs/{pack_id}/preview.mp3",
        "downloadUrl": f"{RAW_BASE}/packs/{pack_id}.zip",
        "isBuiltIn": pack["isBuiltIn"],
        "isDownloaded": pack["isBuiltIn"],
        "previewLine": pack["previewLine"],
    }


async def main(selected_cues: set[str] | None):
    with tempfile.TemporaryDirectory(prefix="life-tools-voices-") as folder:
        output_dir = Path(folder)
        packs = await asyncio.gather(*(build_pack(pack, output_dir, selected_cues) for pack in PACKS))
        for pack in packs:
            pack_id = pack["id"]
            shutil.copytree(output_dir / pack_id, ROOT / "packs" / pack_id, dirs_exist_ok=True)
            shutil.copyfile(output_dir / f"{pack_id}.zip", ROOT / "packs" / f"{pack_id}.zip")
            if pack["isBuiltIn"]:
                shutil.copytree(output_dir / pack_id, APP_ASSETS_DIR / pack_id, dirs_exist_ok=True)
    manifest = {"version": 5, "updatedAt": date.today().isoformat(), "packs": packs}
    (ROOT / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Generate the seven built-in training voice packs")
    parser.add_argument(
        "--cues",
        nargs="+",
        choices=sorted({"preview", *PACKS[0]["cues"]}),
        help="Regenerate only these cues, reusing the existing audio for the other cues",
    )
    args = parser.parse_args()
    asyncio.run(main(set(args.cues) if args.cues else None))
