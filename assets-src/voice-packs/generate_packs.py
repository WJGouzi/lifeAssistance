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

# 7 ALL-FEMALE Neural Voices (v5.1):
# - All 7 packs bundled directly in APK assets so preview & switching work 100% offline with zero 404 errors
# - Added `force_location` (explicit pelvic floor muscle location reminder)
# - Added `burst_intro` (pre-set guidance before 爆发训练) + ultra-short crisp cues (`quick_contract`, `quick_contract_2`, `relax_short`)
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
        "previewLine": "听我的口令，别分心。呼气慢慢上提，稳住呼吸节奏，很好，彻底放松。",
        "cues": {
            "session_start": "准备好了吗？放慢呼吸，听我的节奏开始。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "夹紧",
            "contract_2": "慢慢上提",
            "contract_3": "稳住收紧",
            "quick_contract": "快收",
            "quick_contract_2": "夹紧",
            "relax": "放松",
            "relax_2": "彻底松开",
            "relax_3": "缓缓下沉",
            "relax_short": "放松",
            "force_location": "记住发力位置，在盆底最深处向上提拉，像轻轻截断尿流那样，小腹别跟着硬。",
            "burst_intro": "接下来进入爆发训练，注意快提快放、每次彻底归零，跟紧我的短口令。",
            "hold_early_1": "保持呼吸均匀，专注盆底发力的位置。",
            "hold_early_2": "节奏很稳，肩膀和小腹都放轻松。",
            "hold_late_1": "后半程有点发酸很正常，稳住最后这几秒。",
            "hold_late_2": "快到终点了，别泄气，漂亮地撑完这一拍。",
            "anti_comp": "检查一下，小腹和臀部保持松软，不要借力。",
            "anti_comp_2": "注意别憋气，嘴唇微张缓缓吐气。",
            "halfway": "已经完成一半了，状态很稳，继续保持。",
            "last_rep": "这组最后一次，把动作做完整。",
            "long_hold_start": "进入长耐力保持，用五成柔和力气稳住，全程自然呼吸。",
            "rest": "这组完成得不错，休息一下，深呼吸调整状态。",
            "rest_2": "放松喘口气，让肌肉完全回位，马上继续。",
            "rest_chat_1": "趁着休息把肩膀彻底沉下去，跟着呼吸数三拍，调整好才配拿满分。",
            "rest_chat_2": "别分心看别处，感受一下盆底完全松开后的温热感，这才是有效训练。",
            "rest_ready": "调整好了吗？准备进入下一组。",
            "complete": "很棒，今天的训练全部完成了，记住这份掌控感。",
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
        "previewLine": "宝儿，准备好了莫得？跟到我慢慢提起来嘛，莫慌哦，要得，放轻松，巴适得很哟。",
        "cues": {
            "session_start": "宝儿，准备好了莫得？跟到我慢慢练，莫慌哈。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收紧哈",
            "contract_2": "轻轻提起来",
            "contract_3": "稳起哟",
            "quick_contract": "快收",
            "quick_contract_2": "夹紧",
            "relax": "放松哟",
            "relax_2": "彻底松开嘛",
            "relax_3": "安逸放松",
            "relax_short": "放松",
            "force_location": "宝儿找准位置哈，是盆底深处轻轻往上提，像憋尿那股劲儿，小肚子要软软的哟。",
            "burst_intro": "宝儿接下来是爆发训练哈，快提快放、每次彻底松开，跟紧我的短口令哟。",
            "hold_early_1": "慢慢找感觉嘛，呼吸要顺畅，巴适得很。",
            "hold_early_2": "节奏稳得很哟，小肚子放软莫紧绷哈。",
            "hold_late_1": "后半程有点酸胀是正常的哈，再稳几秒就安逸了。",
            "hold_late_2": "马上就搞定了宝儿，跟到呼吸稳起撑完嘛。",
            "anti_comp": "宝儿记到哈，小肚子和屁股都放软，莫借力哟。",
            "anti_comp_2": "莫憋气嘛，轻轻吐气，那样才舒服。",
            "halfway": "要得，已经练了一半咯，你今天状态好得很！",
            "last_rep": "这组最后一下咯，认认真真收个好尾嘛。",
            "long_hold_start": "下面要稳久一点哈，用一半力气轻轻托起，莫憋气哟。",
            "rest": "乖得很，先歇口气嘛，深呼吸放松一下，巴适。",
            "rest_2": "这组整得好安逸，歇一会儿我们接着来哈。",
            "rest_chat_1": "宝儿趁现在好好喘口气嘛，肩膀放塌、肚子放软，巴适得很哟。",
            "rest_chat_2": "嘿嘿，练得真乖，喝口水润润喉咙，放松好了我们再接着整起哈。",
            "rest_ready": "宝儿准备起哟，下一组马上开始咯。",
            "complete": "要得！今天的课表全部搞定咯，你真棒，给你点个赞哟！",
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
        "previewLine": "乖，戴好耳机了吗？跟着我的呼吸慢慢收紧，别着急，很好，现在彻底放松下来哦。",
        "cues": {
            "session_start": "乖，戴好耳机了吗？放松下来，慢慢跟着我哦。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "夹紧哦",
            "contract_2": "轻轻上提",
            "contract_3": "慢慢收紧",
            "quick_contract": "快收",
            "quick_contract_2": "夹紧",
            "relax": "放松啦",
            "relax_2": "彻底松开哦",
            "relax_3": "轻轻舒展",
            "relax_short": "放松",
            "force_location": "用心感受一下哦，发力的地方在盆底深处，轻轻向内向上收拢，别让小腹抢戏啦。",
            "burst_intro": "接下来是爆发训练哦，快提快放、每次彻底松开，只听我的短口令就好啦。",
            "hold_early_1": "不着急呀，顺着呼气慢慢感受发力的位置。",
            "hold_early_2": "做得很温柔呢，呼吸保持平稳就好。",
            "hold_late_1": "后半程有点酸了吧？再为我稳住最后几秒哦。",
            "hold_late_2": "就快完成啦，别放弃，跟着我慢慢撑完这一下。",
            "anti_comp": "小腹别绷那么紧呀，放松一点，只让那里悄悄用力。",
            "anti_comp_2": "记得轻轻吐气哦，不要偷偷憋着气呀。",
            "halfway": "哇，已经过半啦，你的节奏越来越稳了呢。",
            "last_rep": "这组最后一次啦，认真做完，等下好好夸夸你。",
            "long_hold_start": "接下来要坚持久一点哦，轻轻用一半力气，跟着我慢慢呼吸。",
            "rest": "辛苦啦，先喘口气歇一会儿，听着呼吸彻底放松下来。",
            "rest_2": "表现真好，先休息几秒，马上继续陪着你哦。",
            "rest_chat_1": "趁着休息闭上眼感受一下心跳嘛，我就在耳机里静静陪着你哦。",
            "rest_chat_2": "把全身的力气都卸下来呀，放松到位了，下一组才能更厉害呢。",
            "rest_ready": "乖，深吸一口气，准备开始下一组哦。",
            "complete": "太棒啦，全部完成了呢，今天的你真的超级认真哦。",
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
        "previewLine": "嗨！欢迎回来，调整呼吸跟着我的节拍收紧，动作非常标准，好，彻底放松！",
        "cues": {
            "session_start": "嗨！欢迎回来，调整好呼吸，跟着我的节拍开始！",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收紧",
            "contract_2": "向上提拉",
            "contract_3": "稳住发力",
            "quick_contract": "快收",
            "quick_contract_2": "夹紧",
            "relax": "放松",
            "relax_2": "完全归零",
            "relax_3": "彻底松开",
            "relax_short": "放松",
            "force_location": "找准发力点！核心在会阴与盆底深处向上提拉，就像中途截断尿流的感觉，臀部放软！",
            "burst_intro": "准备进入爆发训练！快提快放、每次彻底归零，跟紧我的短口令，走起！",
            "hold_early_1": "节奏太稳了！保持顺畅呼气，找准发力点。",
            "hold_early_2": "动作很标准，肩膀和腹部保持松软。",
            "hold_late_1": "后半程开始发酸很正常，顶住最后几秒就是进步！",
            "hold_late_2": "快到终点了！稳住核心，漂亮拿下这一拍！",
            "anti_comp": "检查一下核心！小腹松软、臀部不夹紧，非常棒！",
            "anti_comp_2": "别忘了均匀吐气，全程保持自然呼吸！",
            "halfway": "漂亮！已经完成一半了，节奏保持得太好了！",
            "last_rep": "这组最后一次！拿出最稳的状态完美收尾！",
            "long_hold_start": "长耐力挑战来啦！稳住五成柔和张力，均匀呼吸！",
            "rest": "完美拿下这组！深呼吸休息片刻，准备迎接下一组！",
            "rest_2": "干得漂亮！先彻底放松几秒，恢复精力继续！",
            "rest_chat_1": "趁组休抖抖肩膀、大口深呼吸，让血液循环起来，状态越来越棒！",
            "rest_chat_2": "每一次彻底放松都是为了下一次更稳的发力，你已经领先很多人啦！",
            "rest_ready": "休息倒计时，集中精力，准备下一组！",
            "complete": "太厉害了！今日课表全部通关，坚持下去效果肉眼可见！",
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
        "previewLine": "夜深了，放空思绪，顺着呼吸轻轻收紧片刻，然后把全身压力彻底放空。",
        "cues": {
            "session_start": "夜深了，放空思绪，顺着我的轻声引导慢慢开始。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "轻收",
            "contract_2": "柔和上提",
            "contract_3": "缓缓收拢",
            "quick_contract": "快收",
            "quick_contract_2": "轻提",
            "relax": "放空",
            "relax_2": "缓缓舒展",
            "relax_3": "彻底下沉",
            "relax_short": "放松",
            "force_location": "把注意力轻轻放回盆底深处，柔和地向内向上托起，让腹部和臀部保持安静。",
            "burst_intro": "接下来是轻快的爆发训练，干脆提拉后立刻归零放松，跟着短口令就好。",
            "hold_early_1": "慢慢来，顺着柔和的呼气，安静感受身体。",
            "hold_early_2": "不需要紧绷，让呼吸带着力量平稳停留。",
            "hold_late_1": "后半程若有一点微酸，顺着呼吸轻柔稳住就好。",
            "hold_late_2": "快结束了，温柔地撑完这几秒，随后彻底舒展。",
            "anti_comp": "松开眉心和小腹，把力气轻柔地收回到盆底中心。",
            "anti_comp_2": "让气息自然流动，不要屏住呼吸。",
            "halfway": "已经过半了，你的呼吸非常平稳，继续享受这份安静。",
            "last_rep": "这组最后一次了，轻轻提拉，随后彻底交还给放松。",
            "long_hold_start": "这是一段悠长的耐力保持，用最柔和的五成力，自然呼吸。",
            "rest": "很舒缓，现在闭上眼休息片刻，感受全身的压力散开。",
            "rest_2": "慢慢吸气再呼气，让身体完全松弛下来。",
            "rest_chat_1": "什么都不用想，只听着平稳的呼吸声，让盆底和腹部一起彻底柔软下来。",
            "rest_chat_2": "感受身体渐渐变暖、变轻，这份安静的自律本身就很治愈。",
            "rest_ready": "轻轻吸气，我们柔和地进入下一组。",
            "complete": "今天的练习结束了，愿你带着这份松弛，拥有一夜好眠。",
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
        "previewLine": "哈喽，我会一直在耳机里陪着你喔！跟着呼吸轻轻收紧，节奏好稳喔，彻底放松啰。",
        "cues": {
            "session_start": "哈喽，放轻松，我会一直在耳机里陪着你喔。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "夹紧喔",
            "contract_2": "轻轻提起来",
            "contract_3": "稳住收紧喔",
            "quick_contract": "快收",
            "quick_contract_2": "夹紧",
            "relax": "放松啰",
            "relax_2": "彻底松开喔",
            "relax_3": "慢慢舒展啰",
            "relax_short": "放松",
            "force_location": "要找对地方喔，是盆底里面轻轻往上吸住的感觉，就像憋尿那样，肚子放软就好啦。",
            "burst_intro": "接下来是爆发训练喔，快提快放、每次都要完全松开，跟着我的短口令来吧！",
            "hold_early_1": "节奏抓得好好喔，保持顺畅呼吸就好。",
            "hold_early_2": "慢慢感受发力的位置，不用急喔。",
            "hold_late_1": "后半段有点酸酸的对不对？再撑一下下就好，你超棒的啦！",
            "hold_late_2": "快到终点啰，跟着呼吸稳住最后几秒喔！",
            "anti_comp": "记得肚子要软软的喔，不要偷偷借力。",
            "anti_comp_2": "不要憋气喔，慢慢把气吐出来就好。",
            "halfway": "哇塞已经一半了耶，你的状态保持得超好的！",
            "last_rep": "这组最后一下下啰，集中精神完美收尾吧！",
            "long_hold_start": "接下来是长耐力挑战喔，轻轻稳住一半力气，自然呼吸就好。",
            "rest": "好厉害喔！先休息一下下，深呼吸放松，等下我们继续。",
            "rest_2": "做得很棒呢，先喘口气让肌肉归位喔。",
            "rest_chat_1": "趁休息晃一晃肩膀、把肚子彻底放软喔，你今天真的好认真呢！",
            "rest_chat_2": "慢慢呼吸不要急，我会一直在这里陪你把课表做完喔。",
            "rest_ready": "准备好了吗？马上进入下一组啰！",
            "complete": "耶，全部完成啰！今天也很自律呢，给你一个大大的赞！",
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
        "previewLine": "放轻松不用有压力，顺着呼气慢慢找准位置，节奏很稳，好，现在彻底放松。",
        "cues": {
            "session_start": "放轻松，不用有压力，我一步一步带你练。",
            "countdown_3": "三",
            "countdown_2": "二",
            "countdown_1": "一",
            "contract": "收紧",
            "contract_2": "稳稳上提",
            "contract_3": "轻轻夹紧",
            "quick_contract": "快收",
            "quick_contract_2": "夹紧",
            "relax": "放松",
            "relax_2": "彻底松开",
            "relax_3": "自然回落",
            "relax_short": "放松",
            "force_location": "提醒一下发力部位，集中在盆底深处向内向上提拉，肛门同步轻收，小腹和臀部放松。",
            "burst_intro": "下面进入爆发训练，注意快提快放、彻底归零，跟紧我的短口令。",
            "hold_early_1": "呼吸很稳，慢慢感受盆底向上托起的感觉。",
            "hold_early_2": "动作很扎实，保持肩膀和腹部放松。",
            "hold_late_1": "后半程感觉有点发酸很正常，再稳住这几秒就好。",
            "hold_late_2": "快练完了，跟着呼吸稳稳撑完这一拍。",
            "anti_comp": "留意一下小腹和臀部，让它们保持松软。",
            "anti_comp_2": "记得保持自然呼吸，千万不要屏气。",
            "halfway": "已经完成一半了，节奏很稳，继续保持这种专注。",
            "last_rep": "这组最后一次了，把动作做完整再放松。",
            "long_hold_start": "接下来是耐力保持，用五成力气稳稳托住，保持正常呼吸。",
            "rest": "做得很扎实，现在休息一下，深呼吸让盆底彻底回位。",
            "rest_2": "这组完成得很好，先放松歇几秒，准备下一组。",
            "rest_chat_1": "组间休息很重要哦，让小腹和臀部完全松弛下来，下一组才不会代偿。",
            "rest_chat_2": "趁这几秒调整一下坐姿或站姿，保持脊椎舒展，你做得非常稳。",
            "rest_ready": "休息快结束了，调整呼吸，准备下一组。",
            "complete": "太好了，今天的课程全部完成了，你又比昨天更强了一点。",
        },
    },
]

SEM = asyncio.Semaphore(4)


async def synth_one(text: str, voice: str, rate: str, pitch: str, out_path: Path):
    for attempt in range(4):
        try:
            async with SEM:
                comm = edge_tts.Communicate(text=text, voice=voice, rate=rate, pitch=pitch)
                await comm.save(str(out_path))
            return
        except Exception:
            if attempt == 3:
                raise
            await asyncio.sleep(1.2 * (attempt + 1))


async def build_pack(pack: dict) -> dict:
    pack_id = pack["id"]
    pack_dir = ROOT / "packs" / pack_id
    pack_dir.mkdir(parents=True, exist_ok=True)

    # Only synthesize missing or changed cues if needed; here regenerate new/updated cues cleanly
    tasks = []
    preview_path = pack_dir / "preview.mp3"
    if not preview_path.exists():
        tasks.append(synth_one(pack["previewLine"], pack["voice"], pack["rate"], pack["pitch"], preview_path))
    for cue_key, cue_text in pack["cues"].items():
        out_p = pack_dir / f"{cue_key}.mp3"
        # Always regenerate updated burst/location cues, reuse unchanged mp3s for speed!
        if cue_key in ("rest_chat_1", "rest_chat_2", "rest_ready") or not out_p.exists():
            tasks.append(synth_one(cue_text, pack["voice"], pack["rate"], pack["pitch"], out_p))
    if tasks:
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
        "description": f"内置离线 · {size_kb} KB · {pack['styleTag']}",
        "sizeMb": size_mb,
        "sampleUrl": f"{RAW_BASE}/packs/{pack_id}/preview.mp3",
        "downloadUrl": f"{RAW_BASE}/packs/{pack_id}.zip",
        "isBuiltIn": pack["isBuiltIn"],
        "isDownloaded": pack["isBuiltIn"],
        "previewLine": pack["previewLine"],
    }


async def main():
    packs_root = ROOT / "packs"
    packs_root.mkdir(parents=True, exist_ok=True)
    if APP_ASSETS_DIR.exists():
        shutil.rmtree(APP_ASSETS_DIR)
    APP_ASSETS_DIR.mkdir(parents=True, exist_ok=True)

    manifest_packs = []
    for p in PACKS:
        print(f"Updating v5.1 female voice pack: {p['id']} ({p['voice']})...")
        entry = await build_pack(p)
        manifest_packs.append(entry)

    manifest = {
        "version": 5,
        "updatedAt": "2026-12-07",
        "packs": manifest_packs,
    }
    (ROOT / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    print(f"Done! Bundled all {len(manifest_packs)} v5.1 female voice packs into APK assets.")


if __name__ == "__main__":
    asyncio.run(main())
