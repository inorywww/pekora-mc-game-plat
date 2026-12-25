"""在 scripts/assets 下执行 python3 -B -m doudizhu.generate [--check] [--preview]。"""
import argparse
from pathlib import Path

from doudizhu.cards import faces
from doudizhu.harvest import CROWN, WHEAT, icon, linen, oak, reverse_cards
from pixel import ASSETS, Pixels

ROOT = Path(__file__).resolve().parents[3]
GUI = "gui/doudizhu"


def images():
    for key, card in faces():
        yield f"{GUI}/cards/{key}", card
    back, hidden = reverse_cards()
    yield f"{GUI}/cards/back", back
    yield f"{GUI}/cards/hidden", hidden
    yield f"{GUI}/crown", icon(CROWN)
    yield f"{GUI}/wheat", icon(WHEAT)
    wood = oak()
    yield "block/harvest_oak", wood
    yield "block/doudizhu_tablecloth", linen(wood)
    yield "item/doudizhu_table", linen(wood, inventory=True)


def paste(sheet, image, x, y, scale, size=None):
    for j, row in enumerate(image.rows[:size]):
        for i, color in enumerate(row[:size]):
            if color == "00000000":
                continue
            u, v = x+i*scale, y+j*scale
            sheet.rect(u, v, u+scale, v+scale, color[:6])


def preview(art):
    output = ROOT / ".local/doudizhu-art"
    output.mkdir(parents=True, exist_ok=True)
    sheet = Pixels(13*72+8, 5*104+8, "55758a")
    for i, (key, card) in enumerate(art.items()):
        if key.startswith(f"{GUI}/cards/"):
            paste(sheet, card, 8+i%13*72, 8+i//13*104, 1)
    for i, name in enumerate(("wheat", "crown")):
        paste(sheet, art[f"{GUI}/{name}"], 308+80*i, 440, 4)
    sheet.save(output / "deck.png")
    detail = Pixels(4*212+20, 2*308+20, "536d83")
    for i, name in enumerate(("spades_j", "hearts_q", "diamonds_k", "clubs_10",
                              "big_joker", "small_joker", "back", "hidden")):
        paste(detail, art[f"{GUI}/cards/{name}"], 20+i%4*212, 20+i//4*308, 3)
    detail.save(output / "detail.png")
    table = Pixels(752, 384, "694632")
    paste(table, art["block/doudizhu_tablecloth"], 16, 16, 4, 88)
    paste(table, art["item/doudizhu_table"], 384, 16, 4, 88)
    table.save(output / "table.png")
    hand = Pixels(964, 224, "553927")
    keys = ("big_joker", "small_joker", "clubs_2", "hearts_2", "clubs_a", "spades_k", "diamonds_k",
            "hearts_q", "clubs_j", "hearts_10", "spades_9", "diamonds_8", "clubs_8", "hearts_7",
            "clubs_6", "spades_5", "hearts_5", "diamonds_4", "clubs_3", "diamonds_3")
    for i, name in enumerate(keys):
        paste(hand, art[f"{GUI}/cards/{name}"], 16+42*i, 16, 2)
    hand.save(output / "hand.png")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="与现有资源逐字节比较，不覆盖文件")
    parser.add_argument("--preview", action="store_true", help="在 .local/doudizhu-art 下生成预览")
    args = parser.parse_args()
    art = dict(images())
    for name, img in art.items():
        if name.startswith(GUI):
            img.rows = [[c if len(c) == 8 else c+"ff" for c in row] for row in img.rows]
        path = ASSETS / f"{name}.png"
        if args.check:
            if path.read_bytes() != img.png():
                raise ValueError(f"贴图与脚本不一致 {name}")
        else:
            img.save(path)
    card_dir = ASSETS / GUI / "cards"
    if len(art) != 61 or len(list(card_dir.glob("*.png"))) != 56:
        raise ValueError("应有 54 张牌面、牌背、中性面、两个身份图标和三张桌子材质")
    if args.preview:
        preview(art)
    print(f"已{'核对' if args.check else '生成'} {len(art)} 张麦田丰收贴图")


if __name__ == "__main__":
    main()
