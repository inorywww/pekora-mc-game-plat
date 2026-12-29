"""德州 T1 固定时间线。自动录制、只读验收和手动切换机位使用独立模式。"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import zlib

from scenes import ROOT, SCENES, SETTINGS, original

VIEWS = {"long": 5, "end": 3, "corner": 6}
TIMES = range(0, 16801, 200)
PANELS = (("long-amount", 3200, 5), ("long-confirm", 4800, 5))


def schedule():
    yield from PANELS
    for view, chair in VIEWS.items():
        for ms in TIMES:
            yield f"{view}-{ms:05d}", ms, chair


def checked(path):
    if path.resolve() != path or path.is_symlink():
        raise ValueError(f"拒绝链接 {path}")
    return path


def evidence(folder, log):
    scene = folder.name
    if checked(folder / ".pekora-scene").read_text() != scene:
        raise ValueError("德州副本标记错误")
    prefix = f"[T1] {scene} "
    events = [line[len(prefix):] for line in log.splitlines() if line.startswith(prefix)]
    steps = [e for e in events if e.startswith(("SHOT", "PASS", "FAILED"))]
    expected = [f"SHOT {name} ms={ms} chair={chair} {SETTINGS}" for name, ms, chair in schedule()]
    expected.append("PASS")
    for i, event in enumerate(expected):
        if i >= len(steps) or steps[i] != event:
            raise ValueError(f"第 {i+1} 条记录缺失或错位，预期 {event}，实测 {steps[i:i+1]}")
    if len(steps) != len(expected):
        raise ValueError("完成后多余记录")
    after_pass = log.partition(prefix + "PASS")[2]
    if "BUILD FAILED" in log or "BUILD SUCCESSFUL" not in after_pass.partition("All dimensions are saved")[2]:
        raise ValueError("未确认保存退出和构建成功")
    images = checked(folder / "screenshots")
    actual = {p.stem for p in images.glob("*.png")}
    required = {name for name, _, _ in schedule()}
    if actual != required:
        raise ValueError(f"原图缺失或多余 {sorted(actual ^ required)[:4]}")
    shots = {name: dict(ms=ms, chair=chair, **original(checked(images / f"{name}.png")))
             for name, ms, chair in schedule()}
    if shots["long-amount"]["sha256"] == shots["long-confirm"]["sha256"]:
        raise ValueError("金额栏与确认帧完全相同")
    for ms in TIMES:
        if len({shots[f"{view}-{ms:05d}"]["sha256"] for view in VIEWS}) != len(VIEWS):
            raise ValueError(f"同一时点机位画面重复 {ms}")
    for view in VIEWS:
        # 允许动作之间的静止帧，发牌、翻牌、收池的代表画面不能相同。
        if len({shots[f"{view}-{ms:05d}"]["sha256"] for ms in (800, 8800, 15800)}) != 3:
            raise ValueError(f"关键画面重复 {view}")
    return {"scene": scene, "settings": SETTINGS, "images": shots}


def clips(folder, check_only):
    videos = {}
    for view in VIEWS:
        output = checked(folder / f"{view}.mp4")
        if not check_only:
            if output.exists():
                raise FileExistsError(output)
            frames = [folder / "screenshots" / f"{view}-{ms:05d}.png" for ms in TIMES]
            subprocess.run(["swift", Path(__file__).with_name("holdem_clip.swift"), output, *frames],
                           check=True, timeout=120)
        if output.stat().st_size == 0:
            raise ValueError(f"空视频 {output}")
        videos[view] = {"fps": 5, "frames": len(TIMES), "sha256": hashlib.sha256(output.read_bytes()).hexdigest()}
    return videos


def run(name, check_only=False, play=False):
    if not re.fullmatch(r"[A-Za-z0-9_-]{1,32}", name):
        raise ValueError("用例名限 1～32 个英文字母、数字、下划线或连字符")
    scene = f"holdem-{name}"
    folder = checked(SCENES / scene)
    log = checked(SCENES / f"{scene}.log")
    manifest = checked(folder / "captures.json")
    if not check_only:
        if folder.exists() or log.exists():
            raise FileExistsError(f"请换新用例名 {scene}")
        SCENES.mkdir(parents=True, exist_ok=True)
        print(f"启动 {scene}，日志 {log}", flush=True)
        options = ["-PholdemPlay"] if play else []
        with log.open("x") as out:
            subprocess.run(["./scripts/gradle17", "--offline", "--console=plain", "-Pautomation",
                            f"-Pscene={scene}", *options, "runClient"], cwd=ROOT, stdout=out,
                           stderr=subprocess.STDOUT, check=True, timeout=None if play else 420)
        if play:
            print("手动体验已退出，玩家反馈另记")
            return
    info = evidence(folder, log.read_text())
    info["clips"] = clips(folder, check_only)
    if check_only:
        if info != json.loads(manifest.read_text()):
            raise ValueError(f"原图或短片与记录不一致 {manifest}")
    else:
        with manifest.open("x") as out:
            json.dump(info, out, indent=2)
            out.write("\n")
    print(f"PASS {scene}，{len(info['images'])} 张 1920×1080 原图，三段 5 fps 短片，{manifest}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("name")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--play", action="store_true", help="显示窗口供玩家操作，不采图")
    mode.add_argument("--check", action="store_true", help="只读复查，不启动客户端")
    args = parser.parse_args()
    try:
        run(args.name, args.check, args.play)
    except (OSError, ValueError, subprocess.SubprocessError, zlib.error) as error:
        parser.exit(1, f"T1 验证失败，请检查场景日志。{error}\n")
