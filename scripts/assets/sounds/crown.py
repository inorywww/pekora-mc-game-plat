"""报单与折纸皇冠。所有纸声、木扣、铃声均由项目合成，重拍归公共桌面，不混入本地结算。"""
from orchard import RATE, blend, edge, finish, mallet, mix, modes, noise, paper, rng, tone, wood

# 对齐 VictoryTiming。四次折叠的相对节奏沿用第三段样音，按 1.5 秒动画伸展。
LAND = .56 * 1.5


def fold(p):
    return blend((paper(p,.096),0,.71), (noise(2100*p,5400*p,.034,1.4,.72,2),.030,.49),
                 (edge(p),.049,.92), (wood(600*p,.009),.064,.27))


def chime(hz):
    return modes(hz,.063,[(1,.72,1), (2.008,.22,.66), (2.81,.11,.37)],.001)


def announce():
    return blend((fold(1.13),0,.61), (chime(1174.66),.056,1), (chime(1568),.177,.88))


def confetti():
    # 四簇同时绽放，只留一个起音。其余碎纸随后稀疏地散开。
    grains = [(noise(1800,4700,.011,.85,.59,2),rng.uniform(.012,.23),rng.uniform(.06,.35))
              for _ in range(74)]
    return blend((noise(2800,980,.12,.63,.48,4),0,.77), (noise(1150,390,.089,1.02,.4,4),.002,.48),
                 (edge(.94),0,.72), (mix(*grains),.002,.28), (paper(1.18,.30),.006,.20))


def closing(won):
    layers = [(noise(410,1840,.343,1.1,1.65),0,.29), (paper(.91,.285),.009,.27)]
    for i in range(4):
        layers.append((fold(.94+i*.095),.112+i*.165,.41+i*.053))
    clasp = blend((wood(480,.026),0,.96), (wood(858,.012),.007,.50), (edge(1.23),0,.47))
    layers.extend([(clasp,LAND,.81), (tone(330,.042,.002,785,.019),LAND+.072,.22),
                   (confetti(),LAND+.072,1), (paper(1.27,.35),LAND+.186,.13)])
    # 前段共享一套纸声，收尾才区分本人的胜利与其他在座参与者。
    if won:
        tail = mix((mallet(784,.079),0,.62), (mallet(1046.5,.09),.007,.79),
                   (chime(1568),.023,.37), (chime(2093),.067,.23), (mallet(1318.5,.075),.104,.78),
                   (chime(2637),.113,.175), (chime(2093),.212,.38), (mallet(1568,.068),.208,.635))
        layers.append((tail,LAND+.136,.76))
        for i, hz in enumerate([3136,4186,3520,3136,4698,3951,3136]):
            layers.append((tone(hz,.029,.003),LAND+.236+.045*i+rng.uniform(-.011,.011),.10-i*.006))
    else:
        tail = mix((mallet(392,.080),0,.64), (mallet(587.33,.077),.019,.54),
                   (mallet(784,.070),.043,.22))
        layers.append((tail,LAND+.136,.57))
    samples = blend(*layers)[:round(RATE*1.48)]
    return [v*min(1,(len(samples)-i)/(.055*RATE)) for i,v in enumerate(samples)]


CUES = {
    "announce": (-25, announce),
    "win": (-22, lambda: closing(True)),
    "finish": (-23, lambda: closing(False)),
}


def render(name):
    rng.seed("crown-v1-announce" if name == "announce" else "crown-v1-close")
    db, build = CUES[name]
    return finish(build(), db)
