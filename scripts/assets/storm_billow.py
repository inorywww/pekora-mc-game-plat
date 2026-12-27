"""为头顶云预积累透光与阴影。四个独立体积共用一张图集，不依赖客户端计算噪声。"""
import numpy as np


def turbulent_field(seed, shape):
    rng = np.random.default_rng(seed)
    z, h, w = shape
    freq = np.fft.fftfreq(h).astype('f') * h
    depth = np.fft.fftfreq(z).astype('f') * w * 1.6
    spectrum = (freq[None, :, None] ** 2 + freq[None, None, :w//2 + 1] ** 2
                + depth[:, None, None] ** 2 + 7) ** -.96
    noise = np.fft.irfftn(np.fft.rfftn(rng.standard_normal(shape, dtype='f')) * spectrum)
    return noise / noise.std()


def puff(seed, lobes):
    # 针对下方仰视的云底设计形状。视线从近到远穿过云层，按上方来光方向反算透射率。
    depth, size = 80, 384
    z, y, x = np.ogrid[-1:1:complex(depth), 1:-1:complex(size), -1:1:complex(size)]
    x, y, z = (t.astype('f') for t in (x, y, z))
    density = np.full((depth, size, size), -1, 'f')
    for cx, cy, cz, width, height in lobes:
        d = ((x - cx) / width) ** 2 + ((y - cy) / height) ** 2 + ((z - cz) * .71 / width) ** 2
        density = np.maximum(density, 1 - np.sqrt(d))
    turbulence = turbulent_field(seed, density.shape)
    feather = np.clip((.96 - np.maximum(np.abs(x), np.abs(y))) * 9, 0, 1)
    density = np.clip((density + .15 * turbulence + .024) * 2.8, 0, 1) ** 2 * feather
    shadow = np.zeros_like(density)
    # 逆光和斜上方散射。沿来光逐行累计，避免逐像素再做一次长距离积分。
    for row in range(1, size):
        previous = shadow[:, row-1] + density[:, row-1]
        shadow[:, row] = (.47 * previous + .27 * np.roll(previous, -1, 0)
                          + .26 * np.roll(previous, 1, 1))
    trans, light = np.ones((size, size), 'f'), np.zeros((size, size), 'f')
    for i in range(depth):
        a = 1 - np.exp(-density[i] * .23)
        direct = np.exp(-shadow[i] * .041)
        brightness = .095 + .17 * (y[0] + .65) + .70 * direct + .024 * turbulence[i]
        light += trans * a * brightness
        trans *= 1 - a
    coverage = 1 - trans
    value = light / np.maximum(.0001, coverage)
    stops = [[23, 32, 48], [61, 75, 98], [120, 139, 165], [203, 215, 228], [244, 248, 255]]
    rgb = [np.interp(value, [0, .16, .38, .7, 1], c) for c in np.array(stops).T]
    return np.stack([*rgb, 255 * coverage], axis=2).astype('uint8')


def atlas():
    body = puff(37, [(-.14, .21, .05, .38, .51), (.18, .02, -.19, .36, .48),
                     (-.33, -.18, -.03, .38, .39), (.03, -.28, .15, .50, .40),
                     (.50, -.23, .08, .28, .31), (-.57, .01, .13, .23, .25)])
    crown = puff(211, [(-.15, .10, .13, .46, .56), (.28, -.12, -.25, .39, .42),
                       (-.50, -.18, -.17, .23, .28), (.05, -.29, .02, .42, .34)])
    fringe = puff(317, [(-.34, .01, .11, .43, .29), (.31, .11, -.06, .39, .24),
                        (.0, -.12, -.18, .51, .30)])
    wisp = puff(141, [(-.29, -.19, .06, .37, .37), (.0, .0, .13, .42, .39),
                      (.39, .13, -.06, .29, .31)])
    return np.vstack((np.hstack((body, crown)), np.hstack((fringe, wisp))))
