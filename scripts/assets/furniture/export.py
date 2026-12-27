"""从 Blockbench 工程导出 1.20.1 家具方块模型。"""
import argparse
import base64
import json
from pathlib import Path

from pixel import ASSETS

ROOT = Path(__file__).resolve().parents[3]


def diagonal_part(part):
    # 保持椅面高度不变。水平边长 14 × 0.8，转 45° 后仍在一格内，与 ChairShape 对齐。
    def scale(coords):
        x, y, z = coords
        return [round(8 + (x - 8) * 0.8, 4), y, round(8 + (z - 8) * 0.8, 4)]

    return {"from": scale(part["from"]), "to": scale(part["to"]),
            "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": -45}, "faces": part["faces"]}


def export(name, category, check=False):
    project = ROOT / "artwork" / category / "furniture" / f"{name}.bbmodel"
    data = json.loads(project.read_text(encoding="utf-8"))
    materials = ("wood", "surface")
    wood, cloth = (Path(t["name"]).stem for t in data["textures"])
    if wood != "orchard_birch" or cloth != {"game_chair": "game_chair_cushion",
                                           "color_cards_table": "color_cards_tablecloth"}[name]:
        raise ValueError(f"{name} 的材质顺序应为木架、布面")
    if check:
        for texture in data["textures"]:
            path = ASSETS / "block" / texture["name"]
            source = texture["source"].removeprefix("data:image/png;base64,")
            if base64.b64decode(source, validate=True) != path.read_bytes():
                raise ValueError(f"{project.name} 内嵌的 {path.name} 与游戏资源不同，请同步原图")
    namespace = ASSETS.parent.name
    textures = {"wood": f"{namespace}:block/{wood}", "surface": f"{namespace}:block/{cloth}",
                "particle": "#wood"}
    parts = []
    for cube in data["elements"]:
        if not cube.get("export", True):
            continue
        if cube["type"] != "cube" or any(cube.get("rotation", [])):
            raise ValueError(f'需要补充导出逻辑，无法处理 {cube["name"]}')
        part = {key: cube[key] for key in ("from", "to")}
        part["faces"] = {
            side: {**face, "texture": "#" + materials[face["texture"]]}
            for side, face in cube["faces"].items() if face.get("texture") is not None
        }
        parts.append(part)

    # 每个部件占一行，避免导出文件中混入编辑器分组、路径和临时标识。
    model = {"parent": "minecraft:block/block", "textures": textures}
    if data.get("display"):
        model["display"] = data["display"]
    write_model(name, model, parts, project, check)
    if name == "game_chair":
        write_model("game_chair_diagonal", model, [diagonal_part(part) for part in parts], project, check)


def write_model(name, model, parts, project, check):
    header = json.dumps(model, ensure_ascii=False, indent=2).removesuffix("\n}")
    body = ",\n    ".join(json.dumps(part, separators=(",", ":")) for part in parts)
    output = ASSETS.parent / "models/block" / f"{name}.json"
    content = header + ',\n  "elements": [\n    ' + body + '\n  ]\n}\n'
    if check:
        if json.loads(output.read_text(encoding="utf-8")) != json.loads(content):
            raise ValueError(f"{output.name} 与 {project.name} 不一致，请重新导出")
        print(f"{name} 校验通过，共 {len(parts)} 个部件")
    else:
        output.write_text(content, encoding="utf-8")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="核对工程、内嵌贴图和模型，不写入文件")
    args = parser.parse_args()
    export("color_cards_table", "color_cards", args.check)
    export("game_chair", "common", args.check)
