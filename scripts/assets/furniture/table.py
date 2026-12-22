"""在 scripts/assets 目录执行 python3 -m furniture.table。"""
from random import Random
from pixel import APPLE, FRUIT, ASSETS, Pixels, tone


def birch():
    rng = Random(512)
    wood = Pixels(32, 32, "e6b574")
    for y in range(32):
        x = 0
        while x < 32:
            end = min(32, x + rng.randrange(2, 11))
            base = ("e4b372", "efc387", "dba568", "eab878")[y // 8]
            wood.rect(x, y, end, y + 1, tone(base, rng.randrange(-9, 10)))
            x = end
    for y in (0, 8, 16, 24):
        wood.rect(0, y, 32, y + 1, "ffd699")
        wood.rect(0, y + 7, 32, y + 8, "b97948")
        for _ in range(6):
            x, v = rng.randrange(26), y + rng.randrange(1, 7)
            wood.rect(x, v, x + rng.randrange(2, 7), v + 1, rng.choice(["d79c5b", "f6cd92"]))
    # 窄铜色包边与角扣，位于木材图集右下角。
    wood.rect(0, 27, 32, 28, "995836")
    wood.rect(0, 28, 32, 29, "cb8441")
    wood.rect(0, 29, 32, 30, "e8a651")
    wood.rect(0, 30, 32, 31, "ffcf71")
    for i, c in enumerate(("98522b", "ffdc8c", "e79d43")):
        wood.rect(26+i, 26+i, 32-i, 32-i, c)
    return wood


def linen(wood):
    rng = Random(106)
    cloth = Pixels(128, 128, "f5e4c5")
    for y in range(88):
        for x in range(88):
            d = min(x, y, 87-x, 87-y)
            if d < 4:
                u, v = (x, y) if min(y, 87-y) == d else (y, x)
                c = wood.rows[v % 16][u % 32]
                if d == 3:
                    c = "af7041"
            else:
                # 织纹保留在低对比范围，牌堆背景保持清爽。
                c = tone("f8ebd1", rng.randint(-4, 3) - (x % 3 == y % 3) * 4)
                if d == 4:
                    c = "e2c398"
                if d == 5:
                    c = "fff6e3"
                if d in (7, 9):
                    t = y if x == d or 87 - x == d else x
                    c = "c53736" if (t + d - 7) % 5 < 3 else "f4cab0"
                if d == 8:
                    c = "eeaf94"
                if d == 11 and (x + y) % 2 == 0:
                    c = "e9d5b5"
            cloth.rows[y][x] = c
    for x in (11, 67):
        for y in (11, 66):
            cloth.stamp(APPLE, FRUIT, x, y)
    # 朝北的一边绣一对绿叶，用来区分桌子正面。
    cloth.stamp(("gg....gg", ".Gg..gG.", "..GGGG.."), FRUIT, 40, 6)
    return cloth


if __name__ == "__main__":
    wood = birch()
    wood.save(ASSETS / "block/orchard_birch.png")
    linen(wood).save(ASSETS / "block/color_cards_tablecloth.png")
