"""共享界面素材。底板中央只拉伸一行和一列，边角始终保持原始尺寸。"""
import argparse

from pixel import ASSETS, Pixels
from ui import icons

ROOT = ASSETS / "gui/common"
# 内部、亮边、阴影、轮廓。面板底色保留透明度。
FRAMES = {
    "linen": ("fff0cfe9", "fff5d8", "ca8947", "734026"),
    "cocoa": ("382219e4", "f3c684", "af693d", "542f1d"),
    "honey": ("ffbe38", "ffe699", "c7741d", "67351b"),
    "wood": ("70422a", "ba8051", "482718", "341c14"),
    "apple": ("ae3733", "ed8270", "782226", "541d1e"),
    "disabled": ("77665a", "968373", "51453f", "44352c"),
}


def frame(name, palette):
    fill, light, shade, edge = palette
    panel = name in ("linen", "cocoa")
    result = Pixels(11, 11, "00000000")
    for y in range(11):
        for x in range(11):
            u, v = min(x, 10-x), min(y, 10-y)
            if u+v < 3:
                continue
            if not min(u, v) or u+v == 3:
                color = edge
            elif min(u, v) == 1 or u+v == 4:
                color = shade if y == 9 or x == 9 else light
            elif y == 8 and not panel:
                color = shade
            elif panel and min(u, v) == 2:
                color = "e6ac66" if name == "linen" else "935631"
            else:
                color = fill
            result.rows[y][x] = color if len(color) == 8 else color+"ff"
    return result


def images():
    for name, palette in FRAMES.items():
        yield name, frame(name, palette)
    yield from icons.images()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="校验导出结果，不写入文件")
    check = parser.parse_args().check
    for name, image in images():
        path = ROOT / (name + ".png")
        if not check:
            image.save(path)
        elif not path.is_file() or path.read_bytes() != image.png():
            raise ValueError(f"{path} 缺失或与模板不符")
    print("界面素材校验通过" if check else "已导出界面素材")
