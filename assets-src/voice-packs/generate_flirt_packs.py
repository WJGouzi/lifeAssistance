#!/usr/bin/env python3
"""PC 肌训练「挑逗互动」8 款语音包统一生成脚本（支持 IndexTTS 2 与 edge-tts 占位回退）。

特点：
- 不修改肩颈保健模块任何文件；xu_ning_flirt_v6 仅只读读取 xu_greeting.mp3 作为音色参考。
- 不覆盖原有专业私教 v5 语音包与 manifest.json；单独输出到 manifest_flirt_v6.json 与 *_flirt_v6 目录。
- 所有音频经统一 ffmpeg 后处理：24kHz 单声道、首尾静音裁剪、短口令 ≤ 0.45s（保证绝不抢拍）、响度归一化（-19 dBFS RMS / -2 dBFS 峰值）。
"""
from __future__ import annotations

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

ROOT = Path(__file__).resolve().parent
REPO_ROOT = ROOT.parent.parent
APP_ASSETS_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "voice_packs"
CONFIG_PATH = ROOT / "scripts_flirt_v6.json"
MANIFEST_OUT = ROOT / "manifest_flirt_v6.json"
RAW_BASE = "https://raw.githubusercontent.com/WJGouzi/lifeAssistance/main/assets-src/voice-packs"

SAMPLE_RATE = 24_000
ACTION_CUES = {
    "contract", "contract_2", "contract_3", "quick_contract", "quick_contract_2",
    "inhale", "relax", "relax_2", "relax_3", "relax_short",
}


def load_config() -> dict:
    return json.loads(CONFIG_PATH.read_text(encoding="utf-8"))


def process_audio(
    source: Path,
    output: Path,
    short_cue: bool,
    sultry_pitch: float = 1.0,
    sultry_tempo: float = 1.0,
) -> float:
    """与 generate_packs.py 保持一致的音频后处理规则：仅去开头前摇，保留自然呼吸；轻量化贴耳润色（不闷不粗）；短口令 ≤ 0.42s。"""
    pre_chain = [
        # 只裁剪开头静音（去前摇），保留句中所有自然呼吸与停顿
        "silenceremove=start_periods=1:start_threshold=-34dB:start_silence=0.04",
        f"asetrate={SAMPLE_RATE}*{sultry_pitch:.4f}",
        f"aresample={SAMPLE_RATE}",
        f"atempo={sultry_tempo:.4f}",
        # 清透贴耳链：切掉低频闷浊，微提空气感，避免声音发粗、发闷或做作
        "highpass=f=95",
        "equalizer=f=280:width_type=o:width=1.2:g=1.0",
        "treble=g=1.8:f=7000",
        "acompressor=threshold=-20dB:ratio=2.2:attack=15:release=160",
    ]
    cmd = ["ffmpeg", "-nostdin", "-v", "error", "-i", str(source), "-ac", "1", "-ar", str(SAMPLE_RATE)]
    if not short_cue:
        cmd.extend(["-af", ",".join(pre_chain)])
    cmd.extend(["-f", "s16le", "pipe:1"])
    raw = subprocess.check_output(cmd)
    samples = array("h", raw)
    frame = SAMPLE_RATE // 100
    active = []
    # 长句使用更低的尾部能量阈值(-56 dB)并保留更长尾音，避免轻声/气声结尾被吞字
    thresholds = (-46, -60) if short_cue else (-56, -64)
    for threshold_db in thresholds:
        threshold = (32768 * 10 ** (threshold_db / 20)) ** 2
        active = []
        for offset in range(0, len(samples), frame):
            window = samples[offset:offset + frame]
            if not window:
                continue
            energy = sum(sample * sample for sample in window)
            if energy > threshold * len(window):
                active.append((offset, energy, len(window)))
        if active:
            break
    if not active:
        if not samples:
            raise ValueError(f"Empty voice clip: {output.name}")
        active = [(0, max(1, sum(sample * sample for sample in samples)), len(samples))]

    head_ms, tail_ms = (18, 35) if short_cue else (28, 260)
    start = max(0, active[0][0] - SAMPLE_RATE * head_ms // 1000)
    end = min(len(samples), active[-1][0] + frame + SAMPLE_RATE * tail_ms // 1000)
    seconds = (end - start) / SAMPLE_RATE
    tempo = max(1.0, seconds / 0.42) if short_cue else 1.0
    rms = math.sqrt(sum(row[1] for row in active) / sum(row[2] for row in active))
    peak = max(abs(sample) for sample in samples[start:end])
    gain = min(32768 * 10 ** (-19 / 20) / rms, 32768 * 10 ** (-2 / 20) / peak)
    fade_out_d = 0.015 if short_cue else 0.045
    filters = [
        f"volume={gain:.5f}",
        "afade=t=in:d=0.005",
        f"afade=t=out:st={max(0.01, seconds - fade_out_d):.5f}:d={fade_out_d:.3f}",
    ]
    if tempo > 1.0:
        filters.append(f"atempo={tempo:.5f}")
    subprocess.run([
        "ffmpeg", "-nostdin", "-v", "error", "-y", "-f", "s16le", "-ar", str(SAMPLE_RATE),
        "-ac", "1", "-i", "pipe:0", "-af", ",".join(filters), "-c:a", "libmp3lame",
        "-b:a", "48k", str(output),
    ], input=samples[start:end].tobytes(), check=True)
    return seconds / tempo


def create_indextts2_engine(model_dir: str, cfg_path: str):
    """按需加载 IndexTTS 2（默认走 ModelScope 国内镜像 + FP16，适配 M1 16GB 统一内存）。"""
    from indextts.utils import model_download  # type: ignore
    from indextts.infer_v2 import IndexTTS2  # type: ignore

    model_download._USING_MODELSCOPE = True
    return IndexTTS2(
        cfg_path=cfg_path,
        model_dir=model_dir,
        use_fp16=True,
        use_cuda_kernel=False,
        use_deepspeed=False,
    )


def synth_indextts2(tts, text: str, pack: dict, short_cue: bool, raw_out: Path) -> None:
    spk_ref = REPO_ROOT / pack["speakerRef"]
    if not spk_ref.exists():
        raise FileNotFoundError(f"缺少音色参考音频: {spk_ref}")

    emo_ref_rel = pack.get("emotionRef")
    emo_ref = (REPO_ROOT / emo_ref_rel) if emo_ref_rel else None
    kwargs = {
        "spk_audio_prompt": str(spk_ref),
        "text": text,
        "output_path": str(raw_out),
        "verbose": False,
    }
    if not short_cue:
        if emo_ref and emo_ref.exists():
            kwargs["emo_audio_prompt"] = str(emo_ref)
            kwargs["emo_alpha"] = float(pack.get("emoAlpha", 0.65))
        elif pack.get("emoVector"):
            kwargs["emo_vector"] = pack["emoVector"]
        elif pack.get("emoText"):
            kwargs["emo_vector"] = [0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, float(pack.get("emoAlpha", 0.65))]
    tts.infer(**kwargs)


async def synth_edge(text: str, pack: dict, short_cue: bool, raw_out: Path) -> None:
    import edge_tts

    rate = "+12%" if short_cue else pack["fallbackRate"]
    comm = edge_tts.Communicate(
        text=text,
        voice=pack["fallbackEdgeVoice"],
        rate=rate,
        pitch=pack["fallbackPitch"],
    )
    await asyncio.wait_for(comm.save(str(raw_out)), timeout=30)


def build_pack_manifest_entry(pack: dict, size_bytes: int) -> dict:
    pack_id = pack["id"]
    return {
        "id": pack_id,
        "emoji": pack["emoji"],
        "name": pack["name"],
        "title": pack["title"],
        "styleTag": pack["styleTag"],
        "styleMode": "flirt",
        "baseVoiceId": pack.get("baseVoiceId"),
        "avatarRole": pack.get("avatarRole"),
        "description": f"挑逗互动 · {round(size_bytes / 1024)} KB · {pack['styleTag']}",
        "sizeMb": round(size_bytes / (1024 * 1024), 2),
        "sampleUrl": f"{RAW_BASE}/packs/{pack_id}/preview.mp3",
        "downloadUrl": f"{RAW_BASE}/packs/{pack_id}.zip",
        "isBuiltIn": True,
        "isDownloaded": True,
        "previewLine": pack["previewLine"],
    }


def main():
    parser = argparse.ArgumentParser(description="生成 PC 肌「挑逗互动」8 款语音包")
    parser.add_argument("--engine", choices=["indextts2", "edge"], default="indextts2")
    parser.add_argument("--model-dir", default="checkpoints", help="IndexTTS 2 模型权重目录")
    parser.add_argument("--cfg-path", default="checkpoints/config.yaml", help="IndexTTS 2 配置文件路径")
    parser.add_argument("--packs", nargs="+", help="仅生成指定语音包 ID")
    parser.add_argument("--cues", nargs="+", help="仅重生成指定槽位，其余复用现有音频")
    parser.add_argument("--resume", action="store_true", help="跳过已存在的 MP3 断点续跑")
    parser.add_argument("--dry-run", action="store_true", help="仅校验文案槽位与参考音频，不调用模型")
    args = parser.parse_args()

    cfg = load_config()
    short_cues_map: dict[str, str] = cfg["shortCues"]
    selected_packs = set(args.packs) if args.packs else None
    selected_cues = set(args.cues) if args.cues else None
    packs = [p for p in cfg["packs"] if not selected_packs or p["id"] in selected_packs]
    if not packs:
        raise SystemExit("未匹配到任何语音包 ID")

    if args.dry_run:
        for pack in packs:
            spk = REPO_ROOT / pack["speakerRef"]
            emo_rel = pack.get("emotionRef")
            emo_exists = bool(emo_rel and (REPO_ROOT / emo_rel).exists())
            total = 1 + len(short_cues_map) + len(pack["cues"])
            print(
                f"[OK] {pack['id']}: {total} 条槽位 | "
                f"音色参考={'存在' if spk.exists() else '缺失'} ({pack['speakerRef']}) | "
                f"情感参考={'已放' if emo_exists else '使用内置情感文本'}"
            )
        return

    tts = create_indextts2_engine(args.model_dir, args.cfg_path) if args.engine == "indextts2" else None
    manifest_entries = []

    manifest_entries = []
    for pack in packs:
        pack_id = pack["id"]
        print(f"Generating {pack_id} via {args.engine}...", flush=True)
        pack_dir = ROOT / "packs" / pack_id
        pack_dir.mkdir(parents=True, exist_ok=True)
        clips = {"preview": pack["previewLine"], **short_cues_map, **pack["cues"]}
        unique: dict[tuple[str, bool], Path] = {}
        aliases: list[tuple[Path, Path]] = []

        for cue, text in clips.items():
            target = pack_dir / f"{cue}.mp3"
            if selected_cues is not None and cue not in selected_cues:
                continue
            if args.resume and target.exists() and target.stat().st_size > 0:
                continue
            is_short = cue in ACTION_CUES or cue.startswith("countdown_")
            key = (text, is_short)
            if key in unique:
                aliases.append((unique[key], target))
            else:
                unique[key] = target

        for (text, is_short), target in unique.items():
            raw_ext = ".wav" if args.engine == "indextts2" else ".raw.mp3"
            raw_path = target.with_suffix(raw_ext)
            if args.engine == "indextts2":
                synth_indextts2(tts, text, pack, is_short, raw_path)
            else:
                asyncio.run(synth_edge(text, pack, is_short, raw_path))
            dur = process_audio(
                raw_path,
                target,
                is_short,
                sultry_pitch=float(pack.get("sultryPitchFactor", 1.0)),
                sultry_tempo=float(pack.get("sultryTempo", 1.0)),
            )
            raw_path.unlink(missing_ok=True)
            print(f"  [OK] {pack_id}/{target.name} ({dur:.2f}s)", flush=True)
            if is_short and dur > 0.44:
                print(f"  [WARN] {pack_id}/{target.name} 时长偏长: {dur:.2f}s", flush=True)

        for src, dst in aliases:
            shutil.copyfile(src, dst)

        zip_path = ROOT / "packs" / f"{pack_id}.zip"
        with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
            for mp3 in sorted(pack_dir.glob("*.mp3")):
                zf.write(mp3, arcname=mp3.name)

        # 挑逗包不自动拷入 app/src/main/assets/，防止误打进外发 APK；仅生成离线目录与 ZIP 供本机私有导入
        manifest_entries.append(build_pack_manifest_entry(pack, zip_path.stat().st_size))
        print(f"Ready {pack_id} ({round(zip_path.stat().st_size / 1024)} KB)", flush=True)

    # 合并更新 manifest_flirt_v6.json（不动现有 manifest.json）
    merged = {}
    if MANIFEST_OUT.exists():
        for row in json.loads(MANIFEST_OUT.read_text(encoding="utf-8")).get("packs", []):
            merged[row["id"]] = row
    for row in manifest_entries:
        merged[row["id"]] = row
    manifest = {
        "version": 6,
        "styleMode": "flirt",
        "updatedAt": date.today().isoformat(),
        "packs": list(merged.values()),
    }
    MANIFEST_OUT.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"Updated {MANIFEST_OUT}", flush=True)


if __name__ == "__main__":
    main()
