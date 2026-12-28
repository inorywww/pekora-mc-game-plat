"""Mac 固定机位回归。每次新建客户端副本，也可只复查旧证据。"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import struct
import subprocess
import zlib

ROOT = Path(__file__).resolve().parents[2]
SCENES = ROOT / "run/automation/scenes"
GAMES = ("color_cards", "doudizhu")
SHOTS = ("room", "board", "decision", "folded", "restored")
DEAL_SHOTS = ("deal-early", "deal-late")
SETTINGS = "window=1920x1080 render=1920x1080 gui=3.0 fov=70 lang=zh_cn"


def original(path):
    """只接受客户端原生的 8 位 RGB/RGBA 非交错 PNG，检查完整数据和尺寸。"""
    data = path.read_bytes()
    if not data.startswith(b"\x89PNG\r\n\x1a\n"):
        raise ValueError(f"缺少 PNG 签名 {path}")
    offset = 8
    channels = 0
    pixels = bytearray()
    while offset + 12 <= len(data):
        size, tag = struct.unpack_from(">I4s", data, offset)
        end = offset + size + 12
        if end > len(data) or zlib.crc32(data[offset + 4:end - 4]) != int.from_bytes(data[end - 4:end], "big"):
            raise ValueError(f"PNG 截断或校验失败 {path}")
        body = data[offset + 8:end - 4]
        if tag == b"IHDR" and offset == 8 and len(body) == 13:
            width, height, depth, color, compression, filtering, interlace = struct.unpack(">IIBBBBB", body)
            if (width, height, depth, compression, filtering, interlace) != (1920, 1080, 8, 0, 0, 0) or color not in (2, 6):
                raise ValueError(f"原图规格不符 {width}×{height} {path}")
            channels = 3 if color == 2 else 4
        elif tag == b"IDAT" and channels:
            pixels.extend(body)
        elif tag == b"IEND" and not size and end == len(data) and pixels:
            decoder = zlib.decompressobj()
            stride = 1920 * channels + 1
            raw = decoder.decompress(pixels, 1080 * stride + 1)
            if (decoder.eof and not decoder.unused_data and len(raw) == 1080 * stride
                    and max(raw[::stride]) <= 4):
                return {"width": width, "height": height, "sha256": hashlib.sha256(data).hexdigest()}
            break
        elif not channels or tag in (b"IHDR", b"IEND"):
            break
        offset = end
    raise ValueError(f"PNG 数据不完整 {path}")


def deal_samples(events, scene):
    samples = [event for event in events if event.startswith("DEAL ")]
    if len(samples) != 2:
        raise ValueError("缺少发牌采样")
    result = {}
    total, targets = (4, (0, 2)) if scene.startswith("doudizhu-") else (21, (6, 16))
    last = -1
    for name, target, sample in zip(DEAL_SHOTS, targets, samples):
        match = re.fullmatch(rf"DEAL {name} elapsed=(\d+) launched=(\d+) landed=(\d+)", sample)
        if not match:
            raise ValueError(f"发牌记录不符 {sample}")
        elapsed, launched, landed = map(int, match.groups())
        if not (last < landed <= target < launched <= total):
            raise ValueError(f"发牌进度异常 {sample}")
        pos = events.index(sample)
        if events[pos + 1:pos + 2] != [f"SHOT {name} {SETTINGS}"]:
            raise ValueError(f"发牌记录与截图不对应 {sample}")
        result[name] = {"elapsed": elapsed, "launched": launched, "landed": landed}
        last = landed
    if result["deal-early"]["elapsed"] >= result["deal-late"]["elapsed"]:
        raise ValueError("发牌时钟倒退")
    return result


def evidence(folder, log, deal=False):
    scene = folder.name
    if (folder / ".pekora-scene").read_text() != scene:
        raise ValueError(f"场景标记错误 {folder}")
    prefix = f"[SCENE] {scene} "
    events = [line[len(prefix):] for line in log.splitlines() if line.startswith(prefix)]
    steps = [event for event in events if event.startswith(("SEATED", "SHOT", "START", "PASS", "FAILED"))]
    shots = SHOTS[:2] + DEAL_SHOTS + SHOTS[2:] if deal else SHOTS
    expected = [f"SHOT {name} {SETTINGS}" for name in shots]
    expected.insert(2, "START seed=20 chairs=3")
    if steps != ["SEATED chair=2", *expected, "PASS"]:
        raise ValueError(f"采样顺序、座位或显示配置异常 {steps}")
    after_pass = log.partition(prefix + "PASS")[2]
    if "BUILD FAILED" in log or "BUILD SUCCESSFUL" not in after_pass.partition("All dimensions are saved")[2]:
        raise ValueError(f"未确认场景完成和正常保存 {scene}")
    images = folder / "screenshots"
    if {p.stem for p in images.glob("*.png")} != set(shots):
        raise ValueError(f"缺图或多图 {images}")
    result = {"scene": scene, "settings": SETTINGS, "seed": 20,
              "images": {name: original(images / f"{name}.png") for name in shots}}
    if deal:
        result["deal"] = deal_samples(events, scene)
    return result


def run(game, name, check_only, deal=False):
    if game not in GAMES or not re.fullmatch(r"[A-Za-z0-9_-]{1,32}", name):
        raise ValueError("请使用 1～32 个英文字母、数字、下划线或连字符作为用例名")
    scene = f"{game}-{name}"
    folder = SCENES / scene
    log = SCENES / f"{scene}.log"
    manifest = folder / "captures.json"
    if folder.resolve() != folder or log.is_symlink():
        raise ValueError(f"拒绝链接 {folder}")
    if not check_only:
        if folder.exists():
            raise FileExistsError(f"请换新用例名 {scene}")
        SCENES.mkdir(parents=True, exist_ok=True)
        print(f"启动 {scene}，日志 {log}", flush=True)
        options = ["-PsceneDeal"] if deal else []
        with log.open("x") as out:
            subprocess.run(["./scripts/gradle17", "--offline", "--console=plain", "-Pautomation",
                            f"-Pscene={scene}", *options, "runClient"], cwd=ROOT, stdout=out,
                           stderr=subprocess.STDOUT, check=True, timeout=300)
    result = evidence(folder, log.read_text(), deal)
    if check_only:
        if result != json.loads(manifest.read_text()):
            raise ValueError(f"原图与记录不一致 {manifest}")
    else:
        with manifest.open("x") as out:
            json.dump(result, out, indent=2)
            out.write("\n")
    print(f"PASS {scene}，{len(result['images'])} 张 1920×1080 原图，{manifest}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("game", choices=(*GAMES, "both"))
    parser.add_argument("name")
    parser.add_argument("--check", action="store_true", help="只读复查，不启动客户端")
    parser.add_argument("--deal", action="store_true", help="附加发牌前后两帧及批次计数")
    args = parser.parse_args()
    try:
        for game in GAMES if args.game == "both" else (args.game,):
            run(game, args.name, args.check, args.deal)
    except (ValueError, OSError, zlib.error, subprocess.SubprocessError) as error:
        parser.exit(1, f"验证失败，请检查场景日志。{error}\n")
