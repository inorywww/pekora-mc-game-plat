"""小尺寸像素素材的无依赖 PNG 输出。矩形采用左闭右开坐标。"""
from pathlib import Path
from struct import pack
import zlib

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/pekora_game_plat/textures"


def tone(color, delta):
    return "".join(f"{min(255, max(0, n + delta)):02x}" for n in bytes.fromhex(color))


class Pixels:
    def __init__(self, width, height, color):
        self.w = width
        self.h = height
        self.rows = [[color] * width for _ in range(height)]

    def rect(self, x, y, right, bottom, color):
        assert 0 <= x <= right <= self.w and 0 <= y <= bottom <= self.h
        for row in self.rows[y:bottom]:
            row[x:right] = [color] * (right - x)

    def stamp(self, lines, palette, x, y, scale=1):
        for row, line in enumerate(lines):
            for col, mark in enumerate(line):
                if mark != ".":
                    u, v = x + scale * col, y + scale * row
                    self.rect(u, v, u + scale, v + scale, palette[mark])

    def png(self):
        def chunk(kind, data):
            return pack(">I", len(data)) + kind + data + pack(">I", zlib.crc32(kind + data))

        channels = len(self.rows[0][0]) // 2
        assert channels in (3, 4)
        rgb = b"".join(b"\0" + bytes.fromhex("".join(row)) for row in self.rows)
        assert len(rgb) == (self.w * channels + 1) * self.h
        header = pack(">IIBBBBB", self.w, self.h, 8, 6 if channels == 4 else 2, 0, 0, 0)
        return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
                + chunk(b"IDAT", zlib.compress(rgb, 9)) + chunk(b"IEND", b""))

    def save(self, path):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(self.png())


APPLE = (
    "....s.gg..", ".....sgGG.", ".....s....", "..rrr.rrr.",
    ".rooorooor", "rphorrrood", "rphrrrrrrd", "rorrrrrrdd",
    ".rrrrrrrd.", ".drrrrddd.", "..dd.ded..",
)
FRUIT = dict(s="74412c", g="8baa37", G="477337", r="c73632", o="ed5040",
             p="ff8364", h="ffe4ae", d="882331", e="692431")
