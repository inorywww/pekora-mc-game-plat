"""从田园试听 v1 提取的原创合成器。每段使用独立种子，修改一段不会改变其他声音。"""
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
    # 扫频带通噪声，用不同包络模拟纸张摩擦、木头撞击和气泡。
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


def soda():
    # 只合成开盖和短促的喷发，摇瓶及安全判定保持安静。
    layers = [(noise(3100,800,.042,.7,.45,4.5), 0, .67), (tone(218,.029,.0008,728,.008), .001, .79),
              (tone(477,.019,.0005,1260,.007), .002, .33), (noise(870,360,.078,2,.54,3), .002, .78),
              (noise(3200,5300,.32,.61,.53,2.4), .048, .60), (noise(1450,510,.3,.95,.68,2.75), .058, .58)]
    for _ in range(94):
        t, f = rng.uniform(.001,.32), 530*2**rng.uniform(0,2.15)
        bubble = tone(f,.017*(530/f)**.43,.0005,f*rng.uniform(1.14,1.57),.012)
        layers.append((bubble, t+.06, rng.uniform(.03,.24)*(1-.7*t/.32)))
    return mix(*layers)


def shield():
    return mix((wood(176,.064), 0, 1), (wood(289,.048), .007, .53),
               (modes(547,.076,[(1,.33,.76), (1.59,.21,.98), (2.8,.11,.51)],.004), .002, .81),
               (flap(), 0, .43), (wood(223,.034), .064, .19))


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
    "soda": (-21, soda),
    "shield": (-22, shield),
    "turn": (-21, lambda: mallet(659.25,.087)),
    "respond": (-21, lambda: notes([784,987.77],.113,.073)),
    "warning": (-23, lambda: mix((mallet(587,.058),0,1), (bell(1174),.004,.24))),
    "announce": (-25, lambda: mix((bell(1174.66),0,.78), (bell(1568),.134,.66))),
    "win": (-22, lambda: mix((notes([523.25,659.25,784,1046.5],.107,.085),0,.8),
                             (mallet(1318.5,.083),.50,.55), (mallet(784,.081),.50,.4))),
    "end": (-23, lambda: mix((mallet(392,.096),0,.6), (mallet(587.33,.09),.02,.5),
                             (mallet(784,.079),.04,.24))),
}


def render(name):
    rng.seed("orchard-v1-" + name)
    db, build = CUES[name]
    return finish(build(), db)
