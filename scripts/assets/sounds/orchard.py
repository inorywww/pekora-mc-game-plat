"""田园音色与四色牌操作音。每段使用独立种子，修改一段不会改变其他声音。"""
from math import cos, exp, pi, sin, sqrt, tanh
from random import Random

RATE = 44100
rng = Random()


def mix(*layers):
    result = []
    for samples, start, gain in layers:
        offset = round(start * RATE)
        result.extend([0.] * (offset + len(samples) - len(result)))
        for i, value in enumerate(samples):
            result[offset+i] += gain * value
    return result


def tone(hz, decay, attack=.002, end=None, glide=.024):
    target = end or hz
    result = []
    size = round(RATE * 6 * decay)
    for i in range(size):
        t = i / RATE
        cycles = target*t + (hz-target)*glide*(1-exp(-t/glide))
        envelope = min(1, (size-i)/100)*exp(-t/decay)*(1-exp(-t/attack))
        result.append(sin(2*pi*cycles)*envelope)
    return result


def modes(hz, decay, partials, drift):
    return mix(*[(tone(hz*p*(1+drift), decay*d, .00065, hz*p, .009), 0, gain)
                 for p, gain, d in partials if hz*p < 15000])


def noise(low, high, seconds, q, shape, tail=0, rough=.16):
    # 扫频带通噪声，用不同包络模拟纸张摩擦、木头撞击和电弧。
    size = round(seconds * RATE)
    samples = []
    z1 = z2 = jitter = 0.
    for i in range(size):
        t = i / size
        if i % 32 == 0:
            w = 2*pi*low*(high/low)**t/RATE
            a = sin(w)/(2*q)
            b, k, m = a/(1+a), 2*cos(w)/(1+a), (a-1)/(1+a)
            step = (rng.uniform(-1, 1)-jitter)/32
        jitter += step
        v = b*rng.uniform(-1, 1)
        y = v + z1
        z1, z2 = z2 + k*y, m*y - v
        samples.append(y*sin(pi*t)**shape*exp(-tail*t)*(1+jitter*rough))
    peak = max(map(abs, samples))
    return [v/peak for v in samples]


def wood(hz, decay):
    return mix((modes(hz, decay, [(1,.63,1), (1.53,.32,.85), (2.43,.36,.43),
                                  (4.04,.21,.32), (6.4,.09,.17)], .065), 0, 1),
               (noise(3400,550,.041,.9,.42,5), 0, .63), (noise(840,320,.065,1,.43,4), 0, .46))


def paper(p, duration):
    layers = [(noise(1080*p,3250*p,duration,1.15,1.62,rough=.45), 0, .68),
              (noise(4900*p,2400*p,duration*.8,.68,1.25,rough=.47), duration*.18, .47),
              (noise(660*p,390*p,duration*.78,1.1,1.3), duration*.21, .34)]
    for _ in range(22):
        t = rng.uniform(.12, .92)
        grain = noise(rng.uniform(1700,3900)*p,1400,rng.uniform(.002,.008),1.8,1)
        layers.append((grain, duration*t, rng.uniform(.06,.2)*sin(pi*t)))
    return mix(*layers)


def flap():
    return mix((noise(1100,230,.062,1.4,.48,5), 0, .88), (noise(4400,1400,.034,1,.33,5), 0, .53),
               (tone(705,.012,.0005,173,.004), 0, .36), (wood(174,.025), .003, .29),
               (noise(2600,680,.029,1,.56,4), .014, .33))


def mallet(hz, decay):
    return mix((modes(hz,decay,[(1,.86,1), (2,.066,.57), (3.98,.22,.3), (7.1,.057,.16)],.003), 0, 1),
               (noise(1950,950,.029,1.3,.75,4), 0, .16), (wood(hz*.56,.012), 0, .12))


def bell(hz):
    return modes(hz,.112,[(1,.78,1), (2.005,.285,.67), (2.77,.13,.3), (4.19,.076,.2)],.0005)


def notes(frequencies, step, decay):
    return mix(*[(mallet(f, decay), i*step, 1-.04*i) for i, f in enumerate(frequencies)])


def shield():
    return mix((wood(176,.064), 0, 1), (wood(289,.048), .007, .53),
               (modes(547,.076,[(1,.33,.76), (1.59,.21,.98), (2.8,.11,.51)],.004), .002, .81),
               (flap(), 0, .43), (wood(223,.034), .064, .19))


def blend(*parts):
    # GF2.1 样音按各层峰值配比，保留纸声与短滑音之间的轻重关系。
    return mix(*[(samples, start, gain/max(map(abs, samples))) for samples, start, gain in parts])


def edge(p):
    # 用短促的高频擦边替代试听时的纸片采样，导出时不依赖本机试听文件。
    return mix((noise(3380*p,1350*p,.035,1.1,.75,3.4), 0, .86),
               (noise(810*p,285*p,.040,1.4,.58,4.1), .004, .58),
               (noise(1910*p,4180*p,.015,.94,.5,2.1), .006, .42))


def riffle():
    # 整串只有一个柔和底声，轻拨间隔略有变化，避免鼠标快速移动时听成连点。
    tips = [(edge(.91+i*.036), t, gain)
            for i, (t, gain) in enumerate(((0,.48), (.038,.62), (.072,.70), (.107,.58), (.152,.40)))]
    return blend((paper(1.05,.202), 0, .79), *tips)


def select_card():
    return blend((paper(1,.071), .001, .82), (edge(1.04), .002, .69),
                  (tone(605,.021,.00055,1030,.007), .009, .685), (wood(520,.014), .002, .47))


def press():
    return blend((wood(485*.91,.017), 0, .85), (wood(814*.91,.012), .006, .38),
                  (noise(4000,1050,.025,.84,.38,4), 0, .54))


def whip():
    return blend((noise(1720,295,.198,.9,2.4),0,.58), (noise(963,168,.198,.86,2.1),0,.76),
                 (noise(3800,1760,.198,.7,2.9),.007,.27), (paper(1.2,.132),.042,.52))


def swat(heavy):
    # 风声与触桌分开，碰撞直接起音。最后一拍加木桌低频和一小段纸边回弹。
    pitch = .85 if heavy else 1.25
    layers = [(edge(pitch),0,.78), (flap(),.002,.82),
              (wood(158 if heavy else 520, .026 if heavy else .017),.002,.60),
              (tone(330,.038,.001,89,.010),.003,.42 if heavy else .13),
              (noise(3300,620,.09,1,.45,5),.007,.25)]
    if heavy:
        layers += [(tone(292,.065,.0018,98,.014),0,.47), (wood(213,.065),.002,.37),
                   (noise(280,90,.217,1.35,.75,4),.003,.23), (flap(),.061,.17)]
    return blend(*layers)


def deal():
    # 最快每 50 ms 一张，主要能量在前 40 ms 收住，避免连续截掉摩擦声的中段。
    return blend((paper(1.08,.042),0,.78), (edge(1),.001,.87),
                 (wood(439,.011),.002,.42), (flap(),0,.24))


def stack():
    return blend((paper(.75,.049),0,.83), (edge(.83),0,.68), (edge(.69),.012,.44),
                 (noise(1140,290,.060,1.35,.6,2.4),0,.62), (flap(),.001,.32),
                 (wood(264,.013),.004,.49))


def recycle():
    return blend((paper(.84,.236),0,.92), (paper(1.18,.179)[::-1],.09,.76),
                 (flap(),.226,.54), (edge(.96),.249,.38), (wood(274,.027),.252,.36))


def reverse():
    # 两道风交错折返，第二道带走几片擦过桌沿的叶子。
    return blend((noise(360,2200,.210,1.7,1.9),0,.84), (noise(210,1260,.207,1.2,1.8),0,.54),
                 (noise(2620,315,.296,1.6,2.0),.131,1), (noise(1350,182,.292,1.2,2),.134,.66),
                 (paper(1.08,.093),.141,.32), (edge(.87),.277,.21), (edge(1.22),.326,.16))


def stamp():
    # 硬木底座和印面同时着桌，回弹只有一小段上滑的木腔余振。
    return blend((wood(234,.046),0,.92), (wood(362,.026),.002,.76),
                 (noise(2050,280,.086,1,.37,4.2),.001,.69),
                 (tone(188,.048,.0007,102,.008),.002,.72), (edge(.73),.004,.43),
                 (tone(290,.027,.006,526,.031),.061,.17))


def bloom():
    return blend((edge(1.23),0,.53), (mallet(1180,.043),.002,.75),
                 (tone(790,.039,.002,1810,.021),.003,.62), (paper(.97,.17),.008,.44),
                 (noise(1330,5400,.208,1.34,1.65),.012,.32), (mallet(1810,.049),.044,.33))


def swirl():
    # 启风后加速卷起。三档由客户端调音高和增益，拍下时切断风，不预混第二次拍桌。
    return blend((noise(170,565,.529,1.45,.76),0,.87), (noise(380,1420,.503,1.7,.92),0,.67),
                 (noise(572,2530,.176,1.36,1.7),0,.62), (noise(2030,410,.235,1.5,1.65),.090,.81),
                 (noise(456,2750,.235,1.65,1.6),.254,.83), (paper(.93,.176),.023,.42),
                 (paper(.77,.144),.221,.35), (edge(1.16),.359,.24))


def tension():
    # 松带由低到高拉紧，不再敲一次桌面。最短的直接接受也能听见绷紧的起音。
    return blend((tone(116,.059,.005,588,.048),0,.91), (tone(264,.044,.002,1020,.023),.002,.46),
                 (noise(370,1670,.118,1.25,1.5),0,.64), (paper(.91,.128),0,.43),
                 (edge(1.12),.063,.26))


def thud(pitch=1):
    return blend((tone(246*pitch,.034,.0008,103*pitch,.015),0,.93),
                 (wood(259*pitch,.027),.002,.67), (noise(840,198,.105,1.18,.5,3.2),0,.72),
                 (flap(),.002,.52), (tone(156*pitch,.025,.002,495*pitch,.012),.021,.42))


def clasp():
    # 同一个瞬态叠出沉重牌摞和金属搭扣。达到上限只触发这一个事件。
    return blend((thud(.76),0,1), (edge(1.3),.003,.45),
                 (modes(1790,.026,[(1,.74,1),(1.52,.53,.76),(2.14,.19,.61)],.09),.006,.75),
                 (noise(4800,1820,.058,1.25,.4,3.8),.005,.59), (wood(812,.017),.004,.63))


def compress():
    return blend((noise(710,220,.411,2.1,1.5),0,.75), (noise(2400,470,.357,1.16,1.1),.010,.36),
                 (tone(628,.066,.027,144,.064),0,.74), (paper(.8,.179),0,.45),
                 (tone(128,.043,.012,246,.017),.212,.35), (edge(.67),.175,.15))


def rebound():
    return blend((thud(.88),0,.67), (tone(161,.056,.001,685,.022),.001,.96),
                 (tone(321,.033,.001,1230,.014),.003,.49), (noise(270,1920,.228,1.6,1.77),.002,.7),
                 (noise(580,232,.154,1.2,.6,1.7),0,.46), (edge(1.19),.005,.42))


def vault():
    return blend((noise(220,1830,.257,1.52,1.45),0,.93), (noise(490,3520,.195,1.68,1.6),.038,.57),
                 (tone(210,.047,.003,930,.058),0,.45), (paper(.95,.113),.012,.36))


def snap():
    return blend((noise(6450,1460,.032,1.05,.42,3),0,.77), (noise(1680,250,.086,1.3,.48,4),0,.88),
                 (tone(1020,.023,.00042,154,.008),.001,.86), (tone(455,.029,.001,109,.009),.002,.62),
                 (edge(1.14),.003,.62), (paper(.91,.106),.004,.37))


# 最响的 55 ms 控制短时响度，峰值另留叠放余量。
def finish(source, db):
    out = mix((source,0,1), (source,.0143,.064), (source,.0251,-.046), (source,.0438,.042))
    prev = hp = lp = 0.
    for i, x in enumerate(out):
        hp, prev = (x-prev)+.991*hp, x
        lp += .70*(hp-lp)
        out[i] = lp
    peak = max(map(abs, out))
    while abs(out[-1]) < peak*.00048:
        out.pop()
    width = round(RATE*.055)
    current = best = sum(x*x for x in out[:width])
    for i in range(width, len(out)):
        current += out[i]**2-out[i-width]**2
        best = max(current, best)
    gain = min(.56/peak, 10**(db/20)/sqrt(best/width))
    return [.70*tanh(gain*x/.70)*min(1,i/18,(len(out)-i-1)/140) for i,x in enumerate(out)]


CUES = {
    "draw": (-24, lambda: paper(1.05,.186)),
    "place": (-23, lambda: mix((paper(1,.112),0,.45), (flap(),.094,.97), (flap(),.128,.15))),
    "shield": (-22, shield),
    "turn": (-21, lambda: mallet(659.25,.087)),
    "respond": (-21, lambda: notes([784,987.77],.113,.073)),
    "warning": (-23, lambda: mix((mallet(587,.058),0,1), (bell(1174),.004,.24))),
    "end": (-23, lambda: mix((mallet(392,.096),0,.6), (mallet(587.33,.09),.02,.5),
                             (mallet(784,.079),.04,.24))),
    # 按客户端配套基础音量对齐试听版。落键及选中均低于回合木琴，快划和归位再收轻。
    "hover": (-33, lambda: blend((paper(.93,.069),0,.62), (edge(.85),.004,.71))),
    "riffle": (-32, riffle),
    "select": (-29, select_card),
    "deselect": (-29.5, lambda: blend((paper(.84,.079)[::-1],0,.83), (edge(.78),.034,.56),
                                     (tone(750,.015,.002,385,.010),.012,.37))),
    "invalid": (-27.5, lambda: blend((wood(173,.020),0,.71), (tone(213,.026,.001,116,.011),0,.80),
                                    (noise(748,265,.061,1.4,.48,4),.002,.52))),
    "press": (-30.5, press),
    "petal": (-29.5, lambda: blend((mallet(1130,.026),0,.78), (edge(1.13),0,.47),
                                  (tone(1460,.020,.001,1710,.013),.002,.34))),
    "settle": (-33, lambda: paper(.77,.092)),
    # GF3 每次只导出一个落点，逐张节奏由公开飞牌帧驱动，支持跨洗牌和压缩播放。
    "whip": (-29, whip),
    "tap": (-26, lambda: swat(False)),
    "slam": (-21, lambda: swat(True)),
    "deal": (-30, deal),
    "stack": (-29, stack),
    "catch": (-25, lambda: blend((edge(.96),0,.61), (flap(),.001,.49),
                                (wood(375,.011),.002,.45), (paper(1,.044),0,.64))),
    "recycle": (-27, recycle),
    "reverse": (-26, reverse),
    "stamp": (-22, stamp),
    "bloom": (-26, bloom),
    "swirl": (-24, swirl),
    "tension": (-25, tension),
    "thud": (-23, thud),
    "clasp": (-22, clasp),
    "compress": (-28, compress),
    "rebound": (-22, rebound),
    "vault": (-26, vault),
    "snap": (-23, snap),
}


def render(name):
    rng.seed("orchard-v1-" + name)
    db, build = CUES[name]
    return finish(build(), db)
