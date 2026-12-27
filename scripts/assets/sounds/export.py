"""导出或逐项解码校验。只在素材制作时使用 soundfile，不参与 Gradle 构建。"""
import argparse
from array import array
from io import BytesIO
import json
from math import log10
from pathlib import Path
import zlib

import soundfile as sf

import crown
import doudizhu
import orchard
import storm
from orchard import RATE

ROOT = Path(__file__).resolve().parents[3]
MOD = next(s.split("=", 1)[1] for s in (ROOT / "gradle.properties").read_text().splitlines()
           if s.startswith("mod_id="))
ASSETS = ROOT / "src/main/resources/assets" / MOD
WORLD = {"place", "draw", "shield", "whip", "tap", "slam", "deal", "stack", "catch", "recycle",
         "reverse", "stamp", "bloom", "swirl", "tension", "thud", "clasp", "compress", "rebound", "vault", "snap",
         *storm.CUES}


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
    if not 0.1*RATE <= len(samples) == frames <= limit*RATE:
        raise ValueError(f"音频长度异常 {path}")
    level = 20*log10(max(map(abs, samples)))
    if not -30 <= level <= -5 or max(abs(samples[0]), abs(samples[-1])) > .015:
        raise ValueError(f"峰值或首尾采样异常 {path} {level:.2f} dBFS")
    print(f"{path.stem:10} {len(samples)*1000/RATE:6.1f} ms  {level:6.2f} dBFS")


def export(check, game="color_cards"):
    banks = (doudizhu,) if game == "doudizhu" else (orchard, storm, crown)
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
        if game == "doudizhu" or name in WORLD:
            entry["attenuation_distance"] = 8
        # 开局连续发牌和起始牌重拍紧跟入座，首次异步解码可能导致集中起音或重拍错位。
        if game == "color_cards" and name in {"deal", "slam"}:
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
    parser.add_argument("--game", choices=("color_cards", "doudizhu"), default="color_cards")
    args = parser.parse_args()
    export(args.check, args.game)
