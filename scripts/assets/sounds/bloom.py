"""四色确认拟音。起点为公开显色，动作重音按 800 ms 原始动画时间轴合成。"""
from orchard import blend, edge, finish, mix, modes, noise, rng, tone, wood


def fire():
    # 引燃时空气内吸，150 ms 后短促爆燃，余烬的爆裂随时间衰减。
    embers = []
    for _ in range(38):
        t = rng.random()
        grain = noise(rng.uniform(2600, 7300), 1100, rng.uniform(.003, .018), 1.4, .38, 3)
        embers.append((grain, .16 + t*.47, (.95 - .8*t) * rng.uniform(.4, 1)))
    return blend((noise(490, 1970, .16, 1.9, 1.1), 0, .32),
                 (noise(1450, 148, .34, .7, .35, 3.8, .5), .14, .95),
                 (noise(270, 72, .38, 1, .45, 3.5), .14, .88),
                 (tone(220, .051, .003, 65, .023), .15, .7),
                 (noise(4900, 1700, .25, .75, .68, 2.4, .6), .145, .28),
                 (mix(*embers), 0, .39))


def harvest():
    # 单次清铃，麦浪过桌时掠过不同深度的草梗和穗尖。
    grains = []
    for _ in range(45):
        t = rng.random()
        rustle = noise(rng.uniform(1900, 5400), 1630, rng.uniform(.012, .038), 2, .84)
        grains.append((rustle, .25 + .35*t, rng.uniform(.15, .54)))
    chime = modes(1130, .083, [(1, .68, 1), (2.06, .24, .74), (3.35, .11, .41)], .001)
    return blend((noise(1200, 5300, .15, 1.5, 1.1), 0, .16),
                 (chime, .12, .82), (edge(1.11), .119, .28),
                 (noise(330, 1130, .427, 1.6, 1.1), .217, .21),
                 (mix(*grains), 0, .31))


def water():
    # 先落一颗大水滴，再叠加随机大小的气泡，水冠回落时密度降低。
    drops = []
    for _ in range(42):
        t = rng.random()
        hz = rng.uniform(740, 2600)
        bubble = tone(hz, rng.uniform(.005, .016), .0008, hz*1.5, .007)
        drops.append((bubble, .325 + t*.29, rng.uniform(.2, .9) * (1-.63*t)))
    return blend((noise(2400, 620, .31, 2, 1.9), 0, .17),
                 (tone(1180, .036, .001, 1620, .016), .017, .21),
                 (tone(345, .049, .0006, 760, .017), .32, .96),
                 (noise(1800, 410, .18, .86, .42, 3), .316, .69),
                 (noise(5300, 1820, .26, .72, .8, 2.4), .325, .44),
                 (mix(*drops), 0, .71))


def sprout():
    # 嫩芽弹开，茎叶交错舒展，430 ms 用一声向上滑的轻响收束。
    leaves = []
    for i in range(9):
        t = .154 + .034*i + rng.uniform(-.009, .009)
        leaves.append((noise(880, 3800, .08, 1.5, 1.55, rough=.6), t, rng.uniform(.3, .7)))
        leaves.append((wood(rng.uniform(540, 940), .008), t+.035, .32))
    return blend((noise(940, 2100, .12, 1.6, .8), 0, .19),
                 (wood(387, .024), .10, .78), (tone(360, .028, .002, 830, .015), .103, .45),
                 (mix(*leaves), 0, .57),
                 (tone(670, .043, .004, 1350, .038), .43, .69),
                 (noise(3640, 1980, .19, 1.4, .8), .43, .22))


CUES = {"bloom_red": fire, "bloom_yellow": harvest, "bloom_blue": water, "bloom_green": sprout}


def render(name):
    rng.seed("bloom-v1-" + name)
    return finish(CUES[name](), -26)
