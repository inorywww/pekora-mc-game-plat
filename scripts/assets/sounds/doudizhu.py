"""麦田丰收四段原创短音效。使用田园合成器的滤波噪声与冲击包络，未采样录音。"""
from math import pi, sin

from orchard import finish, flap, mix, noise, paper, rng, tone


def airplane():
    # 纸翼轻弹后由近至远掠过，气流和纸缘的窄带风啸一同降调。
    return mix((flap(), 0, .32), (paper(1.22, .16), 0, .53),
               (noise(2900, 480, .45, 2.4, 1.4), .025, .93),
               (noise(1100, 320, .44, 4.2, 1.65), .045, .57),
               (noise(3600, 6700, .27, .8, 1.6), .095, .23))


def bomb():
    # 短促低爆，主体在普通扬声器上仍能听到，尾部只剩闷响。
    return mix((noise(1700, 310, .082, .8, .38, 4), 0, .73),
               (tone(290, .078, .003, 94, .019), .004, .61),
               (noise(440, 75, .39, .78, .67, 4.8), .006, 1.05),
               (noise(135, 86, .37, 2.6, .6, 3.4), .027, .47),
               (noise(1200, 400, .25, .75, 1.2, 2.6), .045, .31))


def rocket():
    # 同一次爆破中，短促的高频裂响先行，随后纸屑散落。
    layers = [(noise(5700, 900, .081, .65, .45, 3.7), 0, 1.1),
              (noise(1300, 220, .24, .86, .41, 4.8), .002, .85),
              (tone(550, .041, .001, 148, .011), .004, .55),
              (noise(310, 110, .34, .84, .61, 3.2), .008, .75)]
    for _ in range(35):
        t = rng.random()
        crackle = noise(rng.uniform(2100, 6900), 1300, rng.uniform(.009, .029), 1, .45, 4)
        layers.append((crackle, .055 + .38*t, .37*(1-t)))
    return mix(*layers)


def spring():
    # 麦秆摩擦声随风从远处涌近，花苞绽开用疏密不一的小弹响。
    layers = [(noise(940, 3700, .59, 1.24, 1.63, rough=.4), 0, .57),
              (noise(3000, 720, .61, 1.52, 1.42, rough=.36), .25, .52)]
    for _ in range(58):
        t = rng.random()
        rustle = noise(rng.uniform(2400, 6400), 1700, rng.uniform(.018, .062), 1.13, .84)
        layers.append((rustle, .78*t, .31*sin(pi*t)))
    for t in (.265, .358, .389, .525, .648):
        freq = rng.uniform(540, 960)
        layers.append((tone(freq, .021, .002, freq*1.87, .014), t, rng.uniform(.14, .28)))
    return mix(*layers)


CUES = {"airplane": (-24, airplane), "bomb": (-21, bomb), "rocket": (-22, rocket), "spring": (-25, spring)}


def render(name):
    rng.seed("harvest-v1-" + name)
    db, build = CUES[name]
    return finish(build(), db)
