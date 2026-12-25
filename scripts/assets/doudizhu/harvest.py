"""麦田桌、身份图标、牌背与中性隐藏面。所有色值均为 sRGB。"""
from random import Random
from pixel import Pixels, tone
from doudizhu.cards import paper

CROWN = (
    "................", ".......dd.......", "......dhhd......", "......dggd......",
    ".dd..ddggdd..dd.", "dhgd.dghhgd.dghd", "dggddghyyhgddggd", ".dghggyyyygghgd.",
    ".dgyyyojjeyyygd.", ".dyyyojrrjoyyyd.", "..dogyojjoygod..", "..dooooooooood..",
    "..dhhggggggggd..", "..dyyooooooood..", "...dddddddddd...", "................",
)
WHEAT = (
    "............ddd.", "...........dhgd.", "........d.dhggd.", ".......dgddgyd..",
    ".......dhgdod...", ".....d.dggddddd.", "....dgddydygggd.", "....dhgdodhhgd..",
    "..d.dggdydddd...", ".dgddydoyggd....", ".dhgdydhhgd.....", ".dgddodddd......",
    "..doyggd........", ".dodhhd.........", "dyd.dd..........", ".d..............",
)
METAL = dict(d="653727", o="aa5c21", y="df8e23", g="ffcb40", h="fff2a1",
             j="a4342a", e="b6662c", r="f56342")


def icon(sprite):
    art = Pixels(16, 16, "00000000")
    art.stamp(sprite, METAL, 0, 0)
    return art


def crossed(img, x, y, scale, palette):
    # 两枝对向交叉，麦粒错落分开，秆部向下延伸。小图仍能看出两根麦穗的轮廓。
    grid = Pixels(24, 24, ".")
    for mirror in (False, True):
        ear = Pixels(24, 24, ".")
        for row in range(3, 23):
            col = (row*3)//5 + 1
            ear.rect(col, row, col+2, row+1, "g")
        for off in (0, 4, 8):
            col = off//2
            ear.stamp(("ggg.", ".ygg", "..yy"), dict(g="g", y="y"), col+1, 6+off)
            ear.stamp(("h.", "gg", "yg", ".y"), dict(h="h", g="g", y="y"), col+6, 3+off)
        ear.stamp(("hg.", "hgg", ".yg", "..y"), dict(h="h", g="g", y="y"), 2, 1)
        lines = [row[::-1] if mirror else row for row in ear.rows]
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            grid.stamp(lines, dict.fromkeys(palette, "d"), dx, dy)
        grid.stamp(lines, dict(zip(palette, palette)), 0, 0)
    img.stamp(grid.rows, palette, x, y, scale)


def reverse_cards():
    back = paper()
    hidden = paper()
    for y in range(5, 91):
        for x in range(5, 59):
            u, v = min(x, 63-x)-5, min(y, 95-y)-5
            if u+v < 3:
                continue
            stripe = (x//8 % 2) + (y//8 % 2)
            c = ("c1d7e3", "829fc2", "496c9d")[stripe]
            if min(u, v) == 0 or u+v == 3:
                c = "375981"
            elif (u == 2 or v == 2) and (u+v) % 5 < 3:
                c = "fff0c4"
            back.rows[y][x] = c
            if min(u, v) in (0, 2):
                hidden.rows[y][x] = "dfc49a"
    crossed(back, 8, 24, 2, METAL)
    crossed(hidden, 20, 36, 1, dict(d="dec399", o="e7cea7", y="ead4af", g="efdcb9", h="f5e3c1"))
    return back, hidden


def oak():
    rng = Random(811)
    wood = Pixels(32, 32, "e8b370")
    for y in range(32):
        x = 0
        while x < 32:
            end = min(x + rng.randint(3, 11), 32)
            base = ("ffdc96", "f7c886", "ecb46c", "f0bf77", "f7ca80", "ebb170", "dd994d", "ac6631")[y % 8]
            wood.rect(x, y, end, y+1, tone(base, rng.randint(-10, 10)))
            x = end
    # 腿套与下沿由 27 至 30 行采样，铜色细边夹蓝灰珐琅。
    for y, color in enumerate(("8c512d", "ffdb7a", "557592", "ffcb5b", "a06636"), 27):
        wood.rect(0, y, 32, y+1, color)
    # 角扣顶面采样右下六像素，中央两像素铆钉。
    wood.stamp(("oooooo", "ohhhgy", "ohgggy", "ohgdgy", "ogggyy", "oyyyyo"), METAL, 26, 26)
    return wood


def linen(wood, inventory=False):
    # 方块顶面只采样左上 88×88 区域，横纵 2 像素对应一个模型单位。
    rng = Random(829)
    cloth = Pixels(128, 128, "abc2d7")
    for y in range(88):
        for x in range(88):
            dx, dy = min(x, 87-x), min(y, 87-y)
            depth = min(dx, dy)
            t = y if dx < dy else x
            if depth < 4:
                c = wood.rows[depth][t % 32] if depth < 3 else "b16f3a"
            elif depth < 7:
                c = ("537395", "7494b3", "9eb5cf")[depth-4]
            elif depth in (7, 10) and (t + depth) % 5 < 3:
                c = "fff3cd"
            else:
                c = tone("a1bad2", rng.randint(-4, 4) + (x%4 == 0)*4 - (y%4 == 2)*5)
            cloth.rows[y][x] = c
    # 四个角的麦穗都向桌心倾斜，避免覆盖中央出牌区。
    if inventory:
        crossed(cloth, 8, 8, 3, METAL)
    else:
        for x in (12, 60):
            for y in (12, 60):
                lines = [row[::-1] for row in WHEAT] if x == 60 else WHEAT
                cloth.stamp(lines if y == 60 else lines[::-1], METAL, x, y)
        cloth.stamp(("...g...g...", "...hgygh...", ".....g....."), METAL, 38, 6)
    return cloth
