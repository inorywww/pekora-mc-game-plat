"""在独立 bpy 进程离线渲染四行序列帧。每个元素在正交相机下占 2×2 单位，保留透明边距。"""
from math import cos, sin, tau, pi
from pathlib import Path
from tempfile import TemporaryDirectory
import argparse

import bpy

from pixel import ASSETS

FRAMES, PIXELS = 16, 48
OUTPUT = ASSETS / "effect/color_cards/bloom.png"


class Sheet:
    """各帧共用一份网格和材质表，避免在交互场景中创建模型或改写当前工程。"""

    def __init__(self):
        self.points, self.faces, self.materials = [], [], []
        self.colors = {}
        self.origin = (0, 0)

    def polygon(self, color, vertices):
        x, y = self.origin
        start = len(self.points)
        self.points.extend((x + a, y + b, z) for a, b, z in vertices)
        self.faces.append(tuple(range(start, len(self.points))))
        self.materials.append(self.colors.setdefault(color, len(self.colors)))

    def oval(self, x, y, z, w, h, color, angle=0, sides=12):
        ax, ay = (cos(angle), sin(angle))
        contour = []
        for i in range(sides):
            u, v = w * cos(i * tau / sides), h * sin(i * tau / sides)
            contour.append((x + ax * u - ay * v, y + ay * u + ax * v, z))
        self.polygon(color, contour)

    def render(self, scene, dest):
        mesh = bpy.data.meshes.new("Frames")
        mesh.from_pydata(self.points, [], self.faces)
        for color in self.colors:
            material = bpy.data.materials.new(color)
            material.use_nodes = True
            tree = material.node_tree
            light = tree.nodes.new("ShaderNodeEmission")
            light.inputs["Color"].default_value = [linear(i / 255) for i in bytes.fromhex(color)] + [1]
            tree.links.new(light.outputs[0], tree.nodes.get("Material Output").inputs["Surface"])
            mesh.materials.append(material)
        for face, index in zip(mesh.polygons, self.materials):
            face.material_index = index
        mesh.update()
        scene.collection.objects.link(bpy.data.objects.new("Orchard", mesh))
        camera = bpy.data.cameras.new("Atlas")
        camera.type = "ORTHO"
        camera.ortho_scale = FRAMES * 2
        scene.camera = bpy.data.objects.new("Atlas", camera)
        scene.collection.objects.link(scene.camera)
        scene.camera.location = (0, 0, 5)
        settings = scene.render
        settings.engine = "CYCLES"
        settings.film_transparent = True
        settings.resolution_x, settings.resolution_y = FRAMES * PIXELS, 4 * PIXELS
        settings.resolution_percentage = 100
        settings.image_settings.file_format = "PNG"
        settings.image_settings.color_mode = "RGBA"
        settings.image_settings.color_depth = "8"
        settings.dither_intensity = 0
        settings.filter_size = .55
        scene.view_settings.view_transform = "Standard"
        scene.cycles.device = "CPU"
        scene.cycles.samples = 8
        scene.cycles.use_denoising = False
        settings.filepath = str(dest.resolve())
        bpy.ops.render.render(scene=scene.name, write_still=True)


def stable_png(data):
    """去掉 Blender 写入的日期、耗时与本机信息。保留像素、色彩描述和原始 CRC。"""
    offset = 8
    chunks = [data[:offset]]
    while offset < len(data):
        end = offset + 12 + int.from_bytes(data[offset:offset+4], "big")
        if end > len(data):
            raise ValueError("渲染输出不完整")
        if data[offset+4:offset+8] not in (b"tEXt", b"zTXt", b"iTXt"):
            chunks.append(data[offset:end])
        offset = end
    return b"".join(chunks)


def linear(c):
    return c / 12.92 if c < .04045 else ((c + .055) / 1.055) ** 2.4


def flame(s, t):
    # 让每层火舌的尖端独立偏移，外层叉开，内焰始终较亮。
    for i, (x, height, width) in enumerate([(-.31, 1.27, .31), (.30, 1.18, .29), (0, 1.64, .44)]):
        for j, color in enumerate(("CF1926", "FF451A", "FF9624", "FFDE40", "FFF9B0")):
            h = (height + .11 * sin(tau * t + 2*i)) * (1 - .136*j)
            w = width * (1 - .163*j)
            levels = []
            for k in range(13):
                u = k / 12
                cx = x + u * (.175 * sin(6*u + tau*t + 1.9*i) + x * .22)
                r = w * (1-u)**.74 * (.62 + .67 * sin(min(1, u*2) * pi*.83))
                y, z = -.85 + .024*j + h*u, i*.1 + j*.01
                levels.append(((cx-r, y, z), (cx+r, y, z)))
            for (a, b), (c, d) in zip(levels, levels[1:]):
                s.polygon(color, [a, b, d, c] if c != d else [a, b, d])


def sun(s, t):
    for i in range(12):
        a = i * tau/12 + t*.6
        r = .89 if i % 2 else .76
        for j, color in enumerate(("F28415", "FFEF72")):
            s.oval(r*.77*cos(a), r*.77*sin(a), .01*j, r*.26-j*.032, .11-j*.046, color, a, 4)
    for j, color in enumerate(("E68015", "FFB416", "FFDE47", "FFF48C", "FFFFD9")):
        s.oval(0, .032*j, .1+j*.02, .555-.065*j, .555-.065*j, color, sides=20)


def drop(s, t):
    # 分面水滴，随下坠拉长，亮面沿截面转动。
    palette = ["154798", "175FE2", "1C8CFF", "14BBFF", "3FE3FF", "85F8FF", "E3FFFF"]
    sections = []
    for k in range(17):
        v = k / 16
        r = .69 * (sin(v*pi)**.6) * (1 - v*.83) * (1.22-.18*t)
        y = (v-.5) * (1.34+.43*t)
        sections.append([(r*cos(i*tau/24), y, r*sin(i*tau/24)) for i in range(24)])
    for row, (low, high) in enumerate(zip(sections, sections[1:])):
        for i in range(24):
            j = (i+1) % 24
            f = sin(i*tau/24 + .75*t - .65)
            tone = min(6, max(0, round(1.6 + row*.13 - 2.5*f + 2.6*max(0, 1-row/4))))
            s.polygon(palette[tone], [low[i], low[j], high[j], high[i]])
    s.oval(-.20+.08*t, .065, .86, .086, .19, "EDFFFF", -.31)
    s.oval(-.26+.08*t, -.21, .86, .055, .058, "B1FFFF")


def flower(s, t):
    for i in range(5):
        a = i*tau/5 + .16*t + pi/2
        for j, color in enumerate(("2A8437", "A7E657", "FFFBD1", "FFFFFF")):
            r = .47
            s.oval(r*cos(a), r*sin(a), .01*j, .455-j*.041, .323-j*.044, color, a)
    for i, color in enumerate(("D37917", "FFBA13", "FFE657", "FFF9BD")):
        s.oval(0, .041*i, .2+i*.02, .31-i*.07, .31-i*.07, color)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=OUTPUT)
    parser.add_argument("--check", action="store_true", help="重新渲染并核对图集，不写入项目")
    args = parser.parse_args()
    sheet = Sheet()
    for row, build in enumerate((flame, sun, drop, flower)):
        for frame in range(FRAMES):
            sheet.origin = (1-FRAMES + frame*2, 3-row*2)
            build(sheet, frame/(FRAMES-1))
    with TemporaryDirectory() as directory:
        target = Path(directory) / "atlas.png"
        sheet.render(bpy.data.scenes.new("ColorBloom"), target)
        png = stable_png(target.read_bytes())
    if args.check:
        if args.output.read_bytes() != png:
            raise ValueError("序列帧与渲染结果不一致")
    else:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_bytes(png)
