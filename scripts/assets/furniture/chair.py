"""红白格坐垫，顶面 28×24，侧边另取两行滚边。"""
from random import Random

from pixel import ASSETS, Pixels, tone


def cushion():
    rng = Random(613)
    pad = Pixels(32, 32, "b73a39")
    for y in range(26):
        for x in range(32):
            stripe = ((x + 2) // 4 % 2) + (y // 4 % 2)
            light = 12 if y in (0, 24) or x == 0 else -16 if x == 27 or y in (23, 25) else 0
            pad.rows[y][x] = tone(("ffecd3", "eb907b", "ba3235")[stripe], light + rng.randrange(-4, 5))
    return pad


if __name__ == "__main__":
    cushion().save(ASSETS / "block/game_chair_cushion.png")
