"""导出或逐项解码校验。只在素材制作时使用 soundfile，不参与 Gradle 构建。"""
import argparse
from array import array
from io import BytesIO
import json
from math import log10
from pathlib import Path
import zlib

import soundfile as sf

import bloom
import crown
import doudizhu
import holdem
import orchard
import storm
from orchard import RATE

ROOT = Path(__file__).resolve().parents[3]
MOD = next(s.split("=", 1)[1] for s in (ROOT / "gradle.properties").read_text().splitlines()
           if s.startswith("mod_id="))
ASSETS = ROOT / "src/main/resources/assets" / MOD
BANKS = {"color_cards": (orchard, storm, crown, bloom), "doudizhu": (doudizhu,), "texas_holdem": (holdem,)}
WORLD = {"place", "draw", "shield", "whip", "tap", "slam", "deal", "stack", "catch", "recycle",
         "reverse", "stamp", "bloom", "swirl", "tension", "thud", "clasp", "compress", "rebound", "vault", "snap",
         *storm.CUES, *bloom.CUES} - {storm.WIND}


def stable_pages(data, name):
    # 编码器随机分配 Ogg 流序号。固定后按 Ogg 页格式更新校验值，避免重复导出产生无关差异。
    serial = zlib.crc32(name.encode()).to_bytes(4, "little")
    start = 0
    while start < len(data):
        if data[start:start+4] != b"OggS":
            raise ValueError(name)
        header = start + 27 + data[start+26]
        end = header + sum(data[start+27:header])
        data[start+14:start+18] = serial
        data[start+22:start+26] = bytes(4)
        crc = 0
        for b in data[start:end]:
            crc ^= b << 24
            for _ in range(8):
                crc = ((crc << 1) ^ (0x04c11db7 if crc & 0x80000000 else 0)) & 0xffffffff
        data[start+22:start+26] = crc.to_bytes(4, "little")
        start = end
    return bytes(data)


def encode(name, samples):
    out = BytesIO()
    with sf.SoundFile(out, "w", RATE, 1, format="OGG", subtype="VORBIS", compression_level=.60) as f:
        f.buffer_write(array("f", samples), "float32")
    return stable_pages(bytearray(out.getvalue()), name)


def verify(path, frames):
    with sf.SoundFile(path) as f:
        if (f.format, f.subtype, f.samplerate, f.channels) != ("OGG", "VORBIS", RATE, 1):
            raise ValueError(f"错误格式 {path}")
        samples = array("f", bytes(f.buffer_read(-1, "float32")))
    limit = 1.5 if path.stem in {"win", "finish"} else 1.2
    if path.stem == storm.WIND:
        limit = 4
        if len(samples) != limit * RATE or abs(samples[0] - samples[-1]) > .01:
            raise ValueError(f"循环风声接缝异常 {path}")
    # 800 ms 显色中留出最后 100 ms，避免刻间起音延迟挤压摸四的传罚声。
    if path.stem in bloom.CUES:
        limit = .7
    if not 0.1*RATE <= len(samples) == frames <= limit*RATE:
        raise ValueError(f"音频长度异常 {path}")
    level = 20*log10(max(map(abs, samples)))
    if not -30 <= level <= -5 or max(abs(samples[0]), abs(samples[-1])) > .015:
        raise ValueError(f"峰值或首尾采样异常 {path} {level:.2f} dBFS")
    if path.parent.name == "texas_holdem" and path.stem == "check":
        # 对照桌面两圈波纹，过牌采样在 0 和 240 ms 分别起音，中间能听清停顿。
        second = round(.240 * RATE)
        width = round(.020 * RATE)
        if (any(max(map(abs, samples[start:start+width])) < .05 for start in (0, second))
                or max(map(abs, samples[round(.21 * RATE):second])) > .01):
            raise ValueError(f"过牌双敲异常 {path}")
    print(f"{path.stem:10} {len(samples)*1000/RATE:6.1f} ms  {level:6.2f} dBFS")


def export(check, game="color_cards"):
    banks = BANKS[game]
    catalog = {name: bank.render for bank in banks for name in bank.CUES}
    if len(catalog) != sum(len(bank.CUES) for bank in banks):
        raise ValueError("音源名称重复")
    dest = ASSETS / "sounds" / game
    manifest = ASSETS / "sounds.json"
    sounds = json.loads(manifest.read_text(encoding="utf-8")) if manifest.exists() else {}
    # 只管理本游戏的命名空间，为后续游戏保留其他资源键。
    expected = {k: v for k, v in sounds.items() if not k.startswith(game + ".")}
    if not check:
        dest.mkdir(parents=True, exist_ok=True)
    for name, render in catalog.items():
        entry = {"name": f"{MOD}:{game}/{name}"}
        if (game == "doudizhu" or game == "color_cards" and name in WORLD
                or game == "texas_holdem" and name not in holdem.PRIVATE):
            entry["attenuation_distance"] = 8
        # 重载或靠近进行中的牌桌后，任一短音效都可能先响。避免甩风首次解码晚于落桌重拍。
        if game in ("color_cards", "texas_holdem"):
            entry["preload"] = True
        event = {"sounds": [entry]}
        if game == "doudizhu":
            event["subtitle"] = f"subtitles.{MOD}.{game}.{name}"
        expected[f"{game}.{name}"] = event
        samples = render(name)
        path = dest / (name + ".ogg")
        data = encode(name, samples)
        if check:
            if path.read_bytes() != data:
                raise ValueError(f"导出内容不符 {name}，请核对 libsndfile 版本")
        else:
            path.write_bytes(data)
        verify(path, len(samples))
    if set(p.stem for p in dest.glob("*.ogg")) != set(catalog):
        raise ValueError("音源目录含未登记条目")
    if not check:
        # 重做其中一款时，保留其他游戏在清单中的原来位置。
        ordered = {k: expected[k] for k in sounds if k in expected}
        ordered.update(expected)
        manifest.write_text(json.dumps(ordered, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
    elif sounds != expected:
        raise ValueError("sounds.json 与音源清单不符")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--game", choices=tuple(BANKS), default="color_cards")
    args = parser.parse_args()
    export(args.check, args.game)
