"""德州扑克原创接触音。以木材、纸张与筹码的共振和滤波噪声合成，不使用录音。"""
from math import cos, exp, pi, sin, sqrt
from random import Random

from orchard import RATE

MS = RATE / 1000
PI2 = pi * 2
# 各动作最响的 40 ms 片段标称振幅。相对于桌面声，私人提示保持短而轻。
TARGET = {
    "deal": .092, "flip": .105, "fold": .084, "check": .142, "dealer": .108,
    "call": .110, "bet": .119, "raise": .128, "allin": .148, "collect": .112,
    "refund": .110, "turn": .084, "warning": .100, "click": .064, "upgrade": .076,
}
CUES = tuple(TARGET)
PRIVATE = {"turn", "warning", "click", "upgrade"}


def strongest(x, width=round(40 * MS)):
    return max(sqrt(sum(v*v for v in x[j:j+width]) / width)
               for j in range(0, len(x), width // 2))


class Sound:
    def __init__(self, seed):
        self.r = Random(seed)
        self.x = [0.] * RATE

    def strike(self, start, gain, modes, scale=1., attack=.38):
        """敲击产生若干独立衰减的材料共振。每次接触略微改变振动位置。"""
        offset = round(start*MS)
        for hz, decay, amplitude in modes:
            g = gain*amplitude*self.r.uniform(.82, 1.14)
            freq = hz*scale*self.r.uniform(.992, 1.008)
            a = PI2*freq/RATE
            k = exp(-1/(decay*MS))
            # 二阶振子，极点半径确定余振长度。
            p, q = 2*k*cos(a), -k*k
            v, prev = 0., -sin(a)*g/k
            rise = attack*MS
            for n in range(min(len(self.x)-offset, round(decay*MS*6))):
                self.x[offset+n] += v if n >= rise else v*n/rise
                prev, v = v, p*v + q*prev

    def rustle(self, start, duration, gain, hz, q=.74, shape=.3, grain=.15):
        """短带通纹理，纸面滑动和绒布摩擦使用不同频带与包络。"""
        at, length = round(start*MS), round(duration*MS)
        a = PI2*hz/RATE
        alpha = sin(a)/(2*q)
        b, c, d = alpha/(1+alpha), 2*cos(a)/(1+alpha), (alpha-1)/(1+alpha)
        gain *= sqrt(3/b)
        prev = pprev = yp = ypp = 0.
        noise = self.r.random
        texture = new = 1.
        for n in range(min(length, len(self.x)-at)):
            if n % 107 == 0:
                texture, new = new, 1+grain*(noise()*2-1)
            x = noise()*2-1
            y = b*(x-pprev) + c*yp + d*ypp
            f = n/length
            env = f/shape if f < shape else (1-f)/(1-shape)
            amp = env*env*(3-2*env)*(texture+(new-texture)*(n%107)/107)
            self.x[at+n] += y*amp*gain
            pprev, prev = prev, x
            ypp, yp = yp, y

    def wood(self, at, amp, pitch):
        self.strike(at, amp, [(143, 26, .6), (239, 18, .77), (425, 14, .48),
                              (732, 8, .16), (1368, 5, .08)], pitch, .65)
        self.rustle(at, 16, amp*.35, 711*pitch, .82, .075)
        self.rustle(at, 7, amp*.17, 2460, .67, .13)
        self.rustle(at, 45, amp*.12, 255, .88, .1)

    def paper(self, at, amp, flip=False):
        pitch = self.r.uniform(.92, 1.12)
        # 纸边受力后弹开，末尾留一个较低的落桌声。
        if flip:
            self.rustle(at, 68, amp*.14, 2430*pitch, .7, .62, .36)
            at += 27
            self.strike(at, amp, [(535, 10, .35), (1488, 5, .25), (2490, 4, .13)], pitch, .22)
            self.rustle(at, 18, amp*.36, 2650*pitch, .71, .15)
        else:
            self.rustle(at, 22, amp*.16, 3980*pitch, .8, .16)
        self.rustle(at+2, 104, amp*.11, 1280*pitch, .82, .31, .42)
        self.rustle(at+10, 85, amp*.088, 4540*pitch, .76, .45, .5)
        self.rustle(at+29, 103, amp*.10, 665*pitch, .8, .53, .35)
        self.wood(at+84, amp*.29, 1.38*pitch)
        self.rustle(at+83, 26, amp*.18, 3300*pitch, .79, .13)
        self.rustle(at+90, 53, amp*.089, 1532*pitch, .6, .2)

    def chip(self, at, amp, pitch):
        self.strike(at, amp, [(808, 6, .26), (1575, 5, .41), (2680, 7, .47),
                             (3690, 3.5, .36), (5620, 3, .15)], pitch, .16)
        self.rustle(at, 12, amp*.18, 3420*pitch, .76, .1)
        self.rustle(at, 21, amp*.15, 825*pitch, .86, .16)

    def chips(self, kind):
        count, arrive = {'call': (3, 147), 'bet': (5, 176), 'raise': (7, 204),
                        'allin': (19, 386), 'collect': (12, 245), 'refund': (8, 229)}[kind]
        # 起推与落稳各有独立撞击，中间是筹码沿桌面滑动的细响。
        self.wood(0, .44, .94)
        self.chip(6, .70, .93)
        self.rustle(0, arrive+35, .076, 575, .68, .32, .36)
        self.rustle(13, arrive, .041, 2410, .69, .55, .45)
        for j in range(count):
            t = (j+self.r.uniform(.12, .90))/count
            amp = (.28+.58*abs(2*t-1))*self.r.uniform(.6, 1.)
            self.chip(13+t*(arrive-20), amp, self.r.uniform(.87, 1.21))
        self.wood(arrive, .69, .85)
        self.chip(arrive+2, 1., .9)
        self.chip(arrive+14, .64, 1.09)
        for j in range(2+count//4):
            self.chip(arrive+34+j*21+self.r.uniform(0, 12), .49*.78**j, self.r.uniform(.91, 1.22))

    def synth(self, name):
        if name == 'check':
            # 两次接触合在一个采样内，低帧率和音效去重不会漏掉第二敲。
            self.wood(0, 1., 1.)
            self.wood(240, .84, 1.077)
        elif name == 'dealer':
            self.wood(0, .55, .94)
            self.rustle(1, 181, .105, 710, .77, .45, .27)
            self.wood(157, .86, .72)
            self.chip(157, .54, .68)
        elif name in ('deal', 'flip'):
            self.paper(0, 1., name == 'flip')
        elif name == 'fold':
            self.paper(0, .73)
            self.paper(37, .59)
            self.rustle(30, 245, .12, 1100, .95, .55, .48)
            self.rustle(39, 230, .067, 3150, .7, .51, .49)
        elif name == 'click':
            self.wood(0, .46, 2.32)
            self.chip(6, .46, .85)
        elif name in ('turn', 'warning', 'upgrade'):
            hz, tail = {'turn': (835, 52), 'warning': (485, 35), 'upgrade': (1182, 71)}[name]
            self.wood(0, .24, 1.55)
            self.strike(0, .62, [(hz, tail, .76), (hz*2.62, tail*.42, .26),
                              (hz*4.82, tail*.16, .09)], attack=2.1)
            if name == 'warning':
                self.rustle(7, 110, .074, 940, .9, .28)
        else:
            self.chips(name)
        # 轻微的桌边反射。末端保留静音，避免额外尾噪。
        end = next(i for i in range(len(self.x) - 1, 0, -1) if self.x[i] != 0) + 1
        dry = self.x[:end]
        for ms, gain in [(6.3, .096), (11.1, .082), (17.5, .063), (26.8, .044), (41, .023)]:
            k = round(ms * MS)
            for j, v in enumerate(dry):
                self.x[k+j] += v * gain
        data = self.x[:end + round(41 * MS)]
        scale = min(TARGET[name] / strongest(data), .44 / max(map(abs, data)))
        return [0.] * round(3 * MS) + [x * scale for x in data] + [0.] * round(6 * MS)


def render(name):
    # 保留动态稿第一次播放的随机种子，重新导出时纸张和筹码的细节不变。
    return Sound(CUES.index(name) * 100).synth(name)
