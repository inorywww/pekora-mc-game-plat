"""在干净构建后核对发布包与主工程、引擎的运行文件。只依赖 Python 标准库。"""
import json
from pathlib import Path
import re
import struct
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
RESOURCES = ROOT / "src/main/resources"
ARGUMENT = re.compile(r"%(?:(?P<literal>%)|(?:(?P<index>\d+)\$)?s|(?P<invalid>[\da-zA-Z$]))")


def unique_keys(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"JSON 重复键 {key}")
        result[key] = value
    return result


def arguments(key, value):
    if not isinstance(value, str) or not value.strip():
        raise ValueError(f"翻译为空或类型错误 {key}")
    # MC 的 %s 按出现顺序取参，%2$s 显式指定顺序。允许中英文调序和独立的百分号。
    indexes = []
    implicit = 0
    for match in ARGUMENT.finditer(value):
        if match["literal"]:
            continue
        if match["invalid"] or (match["index"] and int(match["index"]) == 0):
            raise ValueError(f"占位符错误 {key} {match[0]}")
        if match["index"] is None:
            implicit += 1
            indexes.append(implicit)
        else:
            indexes.append(int(match["index"]))
    return sorted(indexes)


def compare_languages(zh, en):
    diff = zh.keys() ^ en.keys()
    if diff:
        raise ValueError(f"中英文键不一致 {sorted(diff)}")
    for key in zh:
        if arguments(key, zh[key]) != arguments(key, en[key]):
            raise ValueError(f"中英文占位符不一致 {key}")


def check_names(actual, expected):
    if actual != expected:
        raise ValueError(f"发布包缺失 {sorted(expected - actual)}，多出 {sorted(actual - expected)}")


def verify(jar, properties, *, output=None):
    output = ROOT if output is None else output
    mod = properties["mod_id"]
    files = {p.relative_to(RESOURCES).as_posix(): p for p in RESOURCES.rglob("*") if p.is_file()}
    for name in files:
        if name.endswith((".bbmodel", ".psd", ".wav", ".py", ".java", ".class", ".zip")):
            raise ValueError(f"运行目录中含开发文件 {name}")
    # 仅允许正式源码，排除 -Ppair 的样稿和临时联机探针。内部类随外层类归属。
    sources = {p.relative_to(folder).with_suffix("").as_posix()
               for folder in (ROOT / "src/main/java", ROOT / "engine/src/main/java")
               for p in folder.rglob("*.java")}
    with ZipFile(jar) as archive:
        names = [n for n in archive.namelist() if not n.endswith("/")]
        if len(names) != len(set(names)) or archive.testzip() is not None:
            raise ValueError("发布包存在重复条目或损坏")
        classes = {n for n in names if n.endswith(".class")}
        compiled = {p.relative_to(folder).as_posix()
                    for folder in (output / "build/classes/java/main", output / "engine/build/classes/java/main")
                    for p in folder.rglob("*.class")}
        check_names(classes, compiled)
        check_names({n[:-6].split("$", 1)[0] for n in classes}, sources)
        check_names(set(names) - classes, set(files) | {"META-INF/MANIFEST.MF"})
        for side in ("card_hidden", "card_back", "cards/none/shield", "cards/none/wheel"):
            name = f"assets/{mod}/textures/gui/color_cards/{side}.png"
            if name not in files or archive.read(name)[16:24] != struct.pack(">II", 72, 104):
                raise ValueError(f"缺少 72×104 的牌图 {name}")
        languages = {}
        for name, path in files.items():
            expected = path.read_bytes()
            if name in ("pack.mcmeta", "META-INF/mods.toml"):
                text = re.sub(r"\$\{(\w+)\}", lambda m: properties[m[1]], expected.decode())
                expected = text.encode()
            data = archive.read(name)
            if data != expected:
                raise ValueError(f"发布包内容与源码不一致 {name}")
            if name.endswith((".json", ".mcmeta")):
                document = json.loads(data, object_pairs_hook=unique_keys)
                if name.startswith(f"assets/{mod}/lang/"):
                    languages[path.stem] = document
        compare_languages(languages["zh_cn"], languages["en_us"])
        # 准星也能指向没有物品的占位格。用方块状态文件发现两种语言同时漏掉的名称。
        states = f"assets/{mod}/blockstates/"
        block_keys = {f"block.{mod}." + name[len(states):-5].replace("/", ".")
                      for name in files if name.startswith(states) and name.endswith(".json")}
        missing = block_keys - languages["zh_cn"].keys()
        if missing:
            raise ValueError(f"缺少方块名称 {sorted(missing)}")
    print(f"{jar.name}  {jar.stat().st_size:,} 字节，{len(classes)} 个类，"
          f"{len(files)} 份资源，{len(languages['zh_cn'])} 对中英文键")
    if jar.stat().st_size > 5_000_000:
        print("文件超过 5 MB 软目标，请复查重复资源和贴图分辨率。")


if __name__ == "__main__":
    props = dict(line.split("=", 1) for line in (ROOT / "gradle.properties").read_text(
        encoding="utf-8").splitlines() if line.startswith("mod_") or line.startswith("minecraft_"))
    verify(ROOT / "build/libs" / f"{props['mod_id']}-{props['mod_version']}.jar", props)
