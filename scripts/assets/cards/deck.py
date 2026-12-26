"""田园四色牌。角标在原始像素上对称，手牌缩至一半仍能看清。"""
import argparse
from random import Random

from cards.symbols import CORNERS, symbol
from pixel import APPLE, FRUIT, ASSETS, Pixels, tone

OUTPUT = ASSETS / "gui/color_cards"
PALETTE = {
    # 牌底、投影、角标
    "red": ("db3234", "83202b", "ca2931"),
    "yellow": ("f8b11a", "8a450c", "c6770e"),
    "green": ("439d35", "18542a", "36822c"),
    "blue": ("247bcb", "123b79", "1b68b2"),
    "none": ("403c40", "241c24", "42363a"),
}
COLORS = ("red", "yellow", "blue", "green")
NUMBERS = tuple(str(n) for n in range(10))
ACTIONS = ("reverse", "skip", "draw_two", "clear_color")
SPECIAL = ("wild", "wild_draw_four", "lightning", "shield", "wheel")
# 转盘与汽水均自由接色。旧局的防御护盾可以保留原色。
VARIANTS = ("wild", "wild_draw_four", "shield")


def paper(base=None):
    card = Pixels(72, 104, "53342a")
    rng = Random(614)
    for y in range(card.h):
        for x in range(card.w):
            u, v = min(x, 71-x), min(y, 103-y)
            edge = min(u, v)
            if edge < 2 or u+v < 7:
                continue
            if edge < 6 or u+v < 15:
                color = "fff1d8"
            elif base:
                grain = rng.randint(-3, 3)
                color = tone(base, grain + 6 - y // 8 - x // 16)
            else:
                check = ((x-4)//8 + 1) % 2 + ((y-4)//8 + 1) % 2
                color = tone(("ffe9c9", "e98a77", "b92f37")[check], rng.randint(-4, 4))
            card.rows[y][x] = color
    return card


def face(color, kind):
    base, shade, ink = PALETTE[color]
    card = paper(base)
    sign = CORNERS[kind]
    for y in range(2, 26):
        for x in range(2, 26):
            if 7 <= x+y < 39:
                card.rows[y][x] = "fff1d8"
    card.stamp(sign, {"#": ink}, 12-len(sign[0]), 6, 2)
    for y in range(26):
        for x in range(26):
            if x+y < 39:
                card.rows[103-y][71-x] = card.rows[y][x]
    symbol(card, kind, shade)
    return card


def back():
    card = paper()
    # 中央苹果加一圈米白滚边，与红格子隔开。
    for dx, dy in ((0, 4), (-2, 0), (2, 0), (0, -2), (0, 2)):
        outline = "76282b" if dy == 4 else "fff1d8"
        card.stamp(APPLE, dict.fromkeys(FRUIT, outline), 16+dx, 28+dy, 4)
    card.stamp(APPLE, FRUIT, 16, 28, 4)
    return card


def hidden():
    # 所有未知手牌共用同一张浅色纸面，不接受牌色或牌型参数。
    card = Pixels(72, 104, "bf9369")
    for y in range(card.h):
        for x in range(card.w):
            u, v = min(x, 71-x), min(y, 103-y)
            if min(u, v) >= 2 and u+v >= 7:
                card.rows[y][x] = "ecd4af" if min(u, v) in (5, 6) or u+v in (14, 15) else "fff4de"
    ink = dict.fromkeys(FRUIT, "f2dbbb")
    ink.update(s="dabc97", G="dbc9a3", g="e4d6af", d="e9cda7", e="e0bf96", h="fcf0d6")
    card.stamp(APPLE, ink, 16, 30, 4)
    return card


def images():
    for color in COLORS:
        for kind in NUMBERS + ACTIONS:
            yield f"cards/{color}/{kind}.png", face(color, kind)
    for kind in SPECIAL:
        yield f"cards/none/{kind}.png", face("none", kind)
    for kind in VARIANTS:
        for color in COLORS:
            yield f"cards/{color}/{kind}.png", face(color, kind)
    yield "card_back.png", back()
    yield "card_hidden.png", hidden()


def generate(check=False):
    paths = set()
    for name, image in images():
        if name in paths:
            raise ValueError(f"重复路径 {name}")
        paths.add(name)
        path = OUTPUT / name
        if check:
            if not path.is_file() or path.read_bytes() != image.png():
                raise ValueError(f"{path} 缺失或与生成结果不一致")
        else:
            image.save(path)
    if len(paths) != 61 + 12 + 2:
        raise ValueError(f"应有 61 张正面、12 张桌面变体、1 张格纹牌背和 1 张隐藏面，实际 {len(paths)} 张")
    if check:
        actual = {p.relative_to(OUTPUT).as_posix() for p in (OUTPUT / "cards").rglob("*.png")}
        if actual - paths:
            raise ValueError(f"多余的牌面贴图 {sorted(actual - paths)}")
    print(f"{'已核对' if check else '已生成'} {len(paths)} 张贴图")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="只核对生成结果，不写入文件")
    generate(parser.parse_args().check)
