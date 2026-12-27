"""转盘与闪电原创拟音。沿用田园合成器，不读试听文件或游戏内的雷声。"""
from math import cos, exp, pi, sin

from orchard import RATE, blend, edge, finish, flap, mallet, mix, modes, noise, rng, tone, wood


def ratchet():
    # 每颗铆钉只触发一声短木拨片，声音本身不含循环或减速。
    return blend((wood(587,.013),0,.82), (wood(330,.015),.003,.54),
                 (modes(990,.012,[(1,.66,1),(2.33,.30,.4),(3.56,.13,.33)],.085),.001,.39),
                 (edge(1.06),0,.48), (noise(3800,1400,.023,1.1,.34,5),0,.64))


def lock_zero():
    return blend((wood(710,.019),0,.61), (mallet(917,.024),0,.92),
                 (wood(980,.022),.085,.56), (mallet(1390,.032),.085,.81),
                 (tone(722,.025,.001,1560,.022),.087,.36))


def lock_two():
    return blend((wood(422,.026),0,.94), (wood(698,.018),.004,.58), (edge(1.03),.003,.43),
                 (noise(2750,740,.048,1,.46,4.2),.003,.48))


def lock_four():
    return blend((wood(263,.045),0,.82), (wood(482,.026),.003,.63), (flap(),.001,.48),
                 (tone(318,.039,.0014,152,.018),.002,.73), (noise(940,238,.123,1,.6,4),.002,.59))


def lock_eight():
    return blend((wood(238,.049),0,.87), (wood(600,.032),.003,.49), (flap(),.003,.56),
                 (tone(191,.065,.0018,64,.014),0,1.18), (wood(139,.065),.002,.82),
                 (noise(280,90,.217,1.35,.75,4),.003,.53), (tone(343,.038,.0015,99,.013),0,.66),
                 (noise(740,193,.21,.82,.65,4),.002,.58))


def cloud():
    return blend((noise(390,1850,.333,.9,2.4),0,.58), (noise(218,1054,.351,.86,2.1),0,.76),
                 (noise(3800,1760,.313,.7,2.9),.007,.27))


def arc(duration, n):
    sparks = []
    for i in range(n):
        f = i/(n-1)
        spark = noise(rng.uniform(1700,6600),1520,rng.uniform(.002,.014),.94,.32,2)
        sparks.append((spark, duration*f, rng.uniform(.19,1)*(.4+.6*f)))
    return mix(*sparks)


def wind():
    # 两层低风和很轻的叶缘沙声。把预留的尾段交叉淡入开头，循环边界仍是相邻采样。
    size = 4 * RATE
    overlap = RATE // 2
    duration = (size + overlap) / RATE
    air = mix((noise(205, 372, duration, 1.28, .16, rough=.08), 0, .74),
              (noise(755, 240, duration, .82, .19, rough=.09), 0, .48),
              (noise(1840, 1170, duration, .76, .24, rough=.08), 0, .14))
    for i in range(overlap):
        a = pi * i / (2 * overlap)
        air[i] = air[size + i] * cos(a) + air[i] * sin(a)
    # 从过零点开始播放，避免首次入座或资源重载时的爆音。
    first = min(range(overlap, overlap + 1600), key=lambda i: abs(air[i]) + abs(air[i-1]))
    loop = air[first:size] + air[:first]
    gain = .18 / max(map(abs, loop))
    return [sample * gain for sample in loop]


def charge():
    rising = []
    for i in range(round(.216*RATE)):
        t = i/RATE
        rising.append(sin(2*pi*94*(exp(4.82*t)-1))*sin(148*t)*sin(pi*t/.216)**.7)
    return blend((noise(111,475,.243,2,1.24),0,.83), (noise(1130,4160,.218,1.8,1.38),.007,.62),
                 (arc(.210,49),.011,1.14), (rising,.008,.32))


def fizzle():
    return blend((noise(4100,520,.129,.82,.55,2.8),0,.76), (arc(.077,10),0,.37),
                 (tone(1210,.026,.001,442,.012),.002,.59), (edge(.85),.003,.3))


def bolt():
    # GF2 试听版的短促降频电弧，音高微颤只改变质感，不作判定提示。
    a = b = 0
    samples = []
    for i in range(round(.168*RATE)):
        t = i/RATE
        if i % 29 == 0:
            drift = rng.uniform(.93,1.086)
        hz = 143 + 1374*exp(-t/.038)
        a += hz*drift*2*pi/RATE
        b += hz*(1.48+.22*sin(200*t))*2*pi/RATE
        v = sin(a+1.02*sin(b))+.32*sin(a*2.03+sin(b*.33))
        env = (.65+.24*sin(542*t)+.14*sin(899*t))*min(1,t/.002,(.168-t)/.019)*exp(-t/.059)
        samples.append(v*env)
    return samples


def thunder(short=False):
    # 两版共用同一次电弧与劈落瞬态。转盘 +8 后的满威力只收短低频尾巴。
    crack = blend((arc(.163,48),0,.78), (bolt(),.004,1.17),
                  (noise(6100,390,.132,.79,.19,4.6,rough=.51),0,.94),
                  (noise(820,146,.215,.9,.4,3.7,rough=.6),.01,.94),
                  (noise(4280,495,.201,1.18,.43,1.78,rough=.83),.014,.91),
                  (tone(305,.031,.001,99,.013),.006,.6), (noise(1820,610,.148,1,.4,4),.047,.48),
                  (tone(1930,.032,.001,189,.015),.001,.29))
    bass = blend((noise(195,83,.436,1.32,.56,2.1,rough=.6),0,.95),
                 (noise(343,117,.369,1.1,.91,2.4),.014,.65), (tone(174,.066,.005,78,.025),0,.51))
    if short:
        bass = [v*min(1,(.164-i/RATE)/.094) for i,v in enumerate(bass[:round(.164*RATE)])]
    return mix((crack,0,1), (bass,.018,.91))


WIND = "storm_wind"


CUES = {
    "ratchet": (-30, ratchet),
    "lock_zero": (-25, lock_zero),
    "lock_two": (-24, lock_two),
    "lock_four": (-22.5, lock_four),
    "lock_eight": (-21, lock_eight),
    "cloud": (-29, cloud),
    WIND: (None, wind),
    "charge": (-27, charge),
    "fizzle": (-29, fizzle),
    "thunder": (-21, thunder),
    "thunder_short": (-21, lambda: thunder(True)),
}


def render(name):
    rng.seed("storm-v1-" + name.removesuffix("_short"))
    db, build = CUES[name]
    return build() if name == WIND else finish(build(), db)
