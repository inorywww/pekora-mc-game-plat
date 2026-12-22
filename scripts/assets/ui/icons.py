"""局部覆盖的像素图标。方向、倒计时和文字继续由客户端叠加。"""
from math import hypot

from pixel import Pixels, tone


def icon(rows, palette):
    size = len(rows)
    assert all(len(row) == size for row in rows)
    image = Pixels(size, size, "00000000")
    image.stamp(rows, {k: v+"ff" for k, v in palette.items()}, 0, 0)
    return image


def track():
    image = Pixels(92, 92, "00000000")
    for y in range(image.h):
        for x in range(image.w):
            offset = abs(hypot(x-45.5, y-45.5) - 42)
            if offset < 4:
                image.rows[y][x] = "dc9c60d8" if offset >= 3 else "412517cd"
    return image


def images():
    yield from medals()
    yield from room()
    yield from decisions()
    yield "turn_track", track()
    yield "soda", icon((
        "..#####..", "..#rrr#..", "..#www#..",
        "..#waw#..", "..#waa#..", ".#wyaaa#.",
        ".#wrrrw#.", ".#aaaaa#.", "..#####..",
    ), {"r": "e35039", "w": "fff2d3", "y": "ffd463", "a": "e88619", "#": "462414"})


def leaf(dx, dy, base, shadow):
    # 叶片内接原有扇区。圆弧缺口只作装饰，底层保留完整的可点区域和空心。
    image = Pixels(36, 36, "00000000")
    for y in range(36):
        for x in range(36):
            u = x + .5 if dx > 0 else 35.5 - x
            v = y + .5 if dy > 0 else 35.5 - y
            r = hypot(u, v)
            # 两个圆冠在对角线上相遇，叶柄指向圆心。
            rim = min(hypot(u-12, v-22), hypot(u-22, v-12))
            # 中央留出完整的形状标记区域，外端切出浅缺口。
            body = max(10.8-rim, 12.6-hypot(u-14, v-14))
            inset = min(35-r, r-13, min(u, v)-1, body, 31+abs(u-v)*.65-r)
            if inset < 0:
                continue
            color = "fff0cd" if inset < 1.4 else shadow if inset < 3 and y > 13 else tone(base, 12-y//2)
            image.rows[y][x] = color+"ff"
    return image


def decisions():
    ink = {"#": "53280e"}
    yield "reverse", icon((
        "......#....", "....####...", "..#######..", ".##.####...", ".#....#....",
        "...........", "....#....#.", "...####.##.", "..#######..", "...####....", "....#......",
    ), ink)
    yield "skip", icon((
        "...#####...", "..#######..", ".###...###.", "####....###", "##.##....##",
        "##..###..##", "##....##.##", "###....####", ".###...###.", "..#######..", "...#####...",
    ), ink)
    yield "stack", icon((
        ".######....", ".#....#....", ".#.#######.", ".#.#.....#.", ".#.#..#..#.",
        ".#.#..#..#.", ".#.#.###.#.", ".#.#..#..#.", ".###..#..#.", "...#.....#.", "...#######.",
    ), ink)
    yield "shield", icon((
        "....###....", "..#######..", ".###...###.", ".##.....##.", ".##.....##.",
        ".##.....##.", "..##...##..", "..##...##..", "...##.##...", "....###....", ".....#.....",
    ), ink)
    yield "leaf_red", leaf(-1, -1, "d63835", "96202b")
    yield "leaf_yellow", leaf(1, -1, "ffbe23", "b76c19")
    yield "leaf_blue", leaf(-1, 1, "247dd3", "124a84")
    yield "leaf_green", leaf(1, 1, "43a342", "275e28")


def room():
    yield "crown", icon((
        ".....b.....", "b...byb...b", "bb.byyyb.bb", "bybyyyybyyb",
        "byywyyywyyb", "byyyryryyyb", ".byyyyyyyb.", ".bbbbbbbbb.",
        ".bywwyyyob.", ".booooooob.", "..bbbbbbb..",
    ), dict(b="793b13", y="ffc437", o="e9871b", w="fff5ab", r="bf3125"))
    yield "ready", icon((
        "...........", ".........g.", "........ggg", ".......ggg.", "......ggg..",
        ".gg..ggg...", "ggggggg....", ".ggggg.....", "..ggg......", "...g.......", "...........",
    ), dict(g="33652b"))
    yield "waiting", icon((
        "...........", "...........", "...........", "....ooo....", "...ooooo...",
        "...ooooo...", "...ooooo...", "....ooo....", "...........", "...........", "...........",
    ), dict(o="87796d"))
    yield "gear", icon((
        "....ccc....", ".cc.ccc.cc.", ".ccccccccc.", "..cc...cc..", "ccc.....ccc",
        "ccc.....ccc", "ccc.....ccc", "..cc...cc..", ".ccccccccc.", ".cc.ccc.cc.", "....ccc....",
    ), dict(c="ffefc8"))


def medals():
    for name, metal, light in (("gold", "ffb828", "fff097"),
                               ("silver", "adbcca", "f2faff"),
                               ("bronze", "d27a3c", "ffca84")):
        yield name, icon((
            "..rr...rr..", "..rrr.rrr..", "...rr.rr...", "...#####...",
            "..#hhhmm#..", ".#hhmmmmm#.", ".#hmmmmmm#.", ".#mmmmmmm#.",
            "..#mmmmm#..", "...#####...", "...........",
        ), {"#": "613517", "r": "b43b33", "m": metal, "h": light})
