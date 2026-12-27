"""导出 Blockbench 单色方块特效。示例：在 scripts/assets 执行 python3 -B blockbench_effect.py --check。"""
import argparse
import base64
import json
import math
from pathlib import Path
import struct
import zlib

from pixel import ASSETS


def swatch(texture):
    """每个材质是一颗不透明像素。取实际颜色，重命名和重新压缩不会改变结果。"""
    png = base64.b64decode(texture["source"].removeprefix("data:image/png;base64,"), validate=True)
    if not png.startswith(b"\x89PNG\r\n\x1a\n\0\0\0\rIHDR"):
        raise ValueError("需要内嵌 PNG 材质")
    w, h, depth, mode, compression, filtering, interlace = struct.unpack(">IIBBBBB", png[16:29])
    if (w, h, depth, compression, filtering, interlace) != (1, 1, 8, 0, 0, 0) or mode not in (2, 6):
        raise ValueError(f'{texture["name"]} 需要 1×1 的 8 位 RGB 或 RGBA 色片')
    data = bytearray()
    pos = 8
    while pos < len(png):
        length, kind = struct.unpack_from(">I4s", png, pos)
        end = pos + 8 + length
        if end + 4 > len(png) or zlib.crc32(png[pos+4:end]) != struct.unpack_from(">I", png, end)[0]:
            raise ValueError(f'{texture["name"]} 的 PNG 数据已损坏')
        if kind == b"IDAT":
            data.extend(png[pos + 8:end])
        if kind == b"tRNS":
            raise ValueError("色片不能包含透明色")
        pos = end + 4
    # 仅有一颗像素，左边和上边均为零，五种 PNG 滤波器的预测值均为零。
    decoder = zlib.decompressobj()
    raw = decoder.decompress(data, 5)
    if not decoder.eof or len(raw) != (5 if mode == 6 else 4) or raw[0] > 4 or (mode == 6 and raw[4] != 255):
        raise ValueError("色片像素无效或不透明度不足")
    return raw[1:4].hex().upper()


def point(coords):
    # 与 Blockbench 的 16 单位方块对齐，固定底面中心为摆动支点。
    if len(coords) != 3 or not all(type(v) in (int, float) and math.isfinite(v) for v in coords):
        raise ValueError(f"非法坐标 {coords}")
    return [round((v - pivot) / 16, 6) for v, pivot in zip(coords, (8, 0, 8))]


def cuboids(project):
    for group in project.get("groups", ()):
        if any(group.get("rotation", ())) or not group.get("export", True):
            raise ValueError("导出前请消除分组旋转，并在元素上设置是否导出")
    colors = [swatch(texture) for texture in project["textures"]]
    parts = []
    for cube in project["elements"]:
        if not cube.get("export", True):
            continue
        if cube["type"] != "cube" or any(cube.get("rotation", ())) or cube.get("inflate", 0):
            raise ValueError(f'{cube["name"]} 需要无旋转、无膨胀的长方体')
        faces = cube["faces"]
        material = faces.get("north", {}).get("texture")
        if (faces.keys() != {"north", "south", "west", "east", "up", "down"}
                or type(material) is not int or not 0 <= material < len(colors)
                or any(face.get("texture") != material for face in faces.values())):
            raise ValueError(f'{cube["name"]} 的六个面须使用同一色片')
        start, end = point(cube["from"]), point(cube["to"])
        if any(a >= b for a, b in zip(start, end)):
            raise ValueError(f'{cube["name"]} 尺寸无效')
        parts.append({"from": start, "to": end, "color": colors[material]})
    if not parts:
        raise ValueError("工程里没有可导出的方块")
    return parts


def export(category, name, check):
    root = Path(__file__).resolve().parents[2]
    source = root / "artwork" / category / "effect" / f"{name}.bbmodel"
    target = ASSETS.parent / "models/effect" / category / f"{name}.json"
    parts = cuboids(json.loads(source.read_text(encoding="utf-8")))
    rows = ",\n    ".join(json.dumps(part, separators=(",", ":")) for part in parts)
    result = ('{\n  "cuboids": [\n    ' + rows + '\n  ]\n}\n').encode()
    if check:
        if target.read_bytes() != result:
            raise ValueError(f"{target.name} 与 {source.name} 不一致，请重新导出")
    else:
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(result)
    print(f"{source.name} → {target.name}，共 {len(parts)} 个方块")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="只校验，不写入文件")
    export("color_cards", "wheat", parser.parse_args().check)
