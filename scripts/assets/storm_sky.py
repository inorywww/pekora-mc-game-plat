"""生成两张全景纹理、头顶积云图集和头像小雷云。体积采样只在导出时进行。"""
import argparse
import numpy as np

from pixel import ASSETS, Pixels
from storm_billow import atlas


def ramp(x):
    t = np.clip(x, 0, 1)
    return t * t * (3 - 2 * t)


def volume(seed, threshold):
    # 周期性三维噪声使云层可跨越方位角零点。低频控制积云分布，高频切出云边。
    size, depth = 256, 72
    rng = np.random.default_rng(seed)
    a = np.fft.fftfreq(size).astype('f') * size
    b = np.fft.fftfreq(depth).astype('f') * depth
    radius = a[None, :, None] ** 2 + a[None, None, :size//2+1] ** 2 + (b[:, None, None] * 3.5) ** 2
    noise = rng.standard_normal((depth, size, size), dtype='f')
    noise = np.fft.irfftn(np.fft.rfftn(noise) * (radius + 13) ** -1.05)
    z = np.linspace(-1, 1, depth, dtype='f')[:, None, None]
    density = ramp(noise / noise.std() * .77 + threshold - 4.8 * z ** 2)
    # 沿侧上方累积光程，背光处仍保留天空散射。
    shadow = np.zeros_like(density)
    for i in range(depth - 2, -1, -1):
        shadow[i] = np.roll(shadow[i + 1] + density[i + 1], (1, -1), axis=(0, 1))
    lighting = .095 + .19 * (z + .6) + .73 * np.exp(-.095 * shadow)
    return density, lighting


def sample(volume_map, x, y, z):
    # 三线性采样消除从天顶发散的条纹。只有水平两轴可以循环。
    col, row, plane = (np.floor(c).astype('i') for c in (x, y, z))
    u, v, w = x - col, y - row, z - plane

    def layer(k):
        def line(j):
            return (1 - u) * volume_map[k, j % 256, col % 256] + u * volume_map[k, j % 256, (col + 1) % 256]
        return (1 - v) * line(row) + v * line(row + 1)
    return (1 - w) * layer(plane) + w * layer(plane + 1)


def panorama(near):
    density, lighting = volume(597 if near else 163, -.35 if near else 1.12)
    height = 256 if near else 384
    pitch, yaw = np.mgrid[0:height, 0:height*4].astype('f')
    yaw *= np.pi / (height * 2)
    # 将远云压向地平线。水平方向按方位角取样，贴图左右没有拼接线。
    v = 1 - pitch / height
    rise = np.tan(.019 + v * 1.33)
    dx, dy = np.cos(yaw), np.sin(yaw)
    light = np.zeros_like(v)
    trans = np.ones_like(v)
    base = 16 if near else 24
    # 近处步幅更小。视线逐层穿过云体，积累透射率和受光颜色。
    for distance in np.geomspace(7, 415, 180, dtype='f'):
        z = distance * rise - base
        valid = (z >= 0) & (z < len(density) - 1) & (trans > .01)
        xyz = dx[valid] * distance + 128, dy[valid] * distance + 128, z[valid]
        alpha = 1 - np.exp(-sample(density, *xyz) * distance * .006)
        haze = .63 * ramp((distance - 55) / 340)
        shade = sample(lighting, *xyz) * (1 - haze) + .65 * haze
        light[valid] += trans[valid] * alpha * shade
        trans[valid] *= 1 - alpha
    value = light / np.maximum(1 - trans, .003)
    if near:
        value *= .61
    else:
        value = light + trans * (.72 - .36 * v)
    # 暮色的低饱和冷灰，云缝保留明亮天光。近层只绘制游离的碎云。
    stops = np.array([[23, 31, 43], [46, 60, 78], [77, 92, 111], [125, 142, 162],
                      [188, 200, 212], [226, 230, 230]])
    rgb = [np.interp(value, [0, .16, .32, .49, .72, 1], c) for c in stops.T]
    coverage = ramp((v - .035) / .106) * ramp((1 - v) / .14)
    if near:
        coverage *= 1 - trans
    return np.stack([*rgb, 255 * coverage], axis=2).astype('uint8')


def badge():
    image = Pixels(12, 12, '00000000')
    image.stamp((
        '....dddd....',
        '...dwwlhd...',
        '..dhhlmmsd..',
        '.dlmmsmmhhd.',
        'dhmsssmssmhd',
        'dssssbbbbssd',
        '.dddbggbddb.',
        '....bgyb....',
        '...bywwgb...',
        '...bbgyb....',
        '....byb.....',
        '....bb......',
    ), dict(w='EDF1F6FF', l='BFCFDBFF', h='98A8B9FF', m='778699FF', s='475569FF',
            d='273443FF', b='563A17FF', g='FFCC31FF', y='FFEB80FF'), 0, 0)
    return image


def export(path, texture, check):
    if check:
        if path.read_bytes() != texture.png():
            raise ValueError(f'{path.name} 需要重新导出')
    else:
        texture.save(path)
    print(path.name, texture.w, texture.h)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    for key in ['billow', 'banks', 'scud']:
        rgba = atlas() if key == 'billow' else panorama(key == 'scud')
        h, w, _ = rgba.shape
        image = Pixels(w, h, '00000000')
        image.rows = [[bytes(px).hex() for px in row] for row in rgba]
        export(ASSETS / f'effect/color_cards/storm_{key}.png', image, args.check)
    export(ASSETS / 'gui/common/storm.png', badge(), args.check)
