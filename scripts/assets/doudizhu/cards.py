"""麦田丰收扑克。角标只占左侧 20 像素，整张牌为 64×96。"""
from pixel import Pixels, tone
from doudizhu.figures import portrait

RED, BLACK = "b32922", "26252b"
RANKS = {
    "2": ("01110", "10001", "00001", "00011", "00110", "01100", "11111"),
    "3": ("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    "4": ("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    "5": ("11111", "10000", "10000", "11110", "00001", "00001", "11110"),
    "6": ("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
    "7": ("11111", "00001", "00011", "00010", "00110", "00100", "00100"),
    "8": ("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    "9": ("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
    "10": ("01000110", "11001001", "01001001", "01001001", "01001001", "01001001", "11100110"),
    "j": ("00111", "00010", "00010", "00010", "00010", "10010", "01100"),
    "q": ("01110", "10001", "10001", "10001", "10101", "10010", "01101"),
    "k": ("10001", "10011", "10110", "11100", "10110", "10011", "10001"),
    "a": ("01110", "11011", "10001", "10001", "11111", "10001", "10001"),
    "big": ("00011000", "00011000", "11111111", "00011000",
            "00011000", "00100100", "01000010", "10000001"),
    "small": ("00011000", "00011000", "01011010", "01011010",
              "01011010", "10011001", "00011000", "00111000"),
    "joker": ("11111111", "00011000", "00011000", "01111110",
              "00011000", "00011000", "00011000", "11111111"),
}

SUITS = {
    "spades": ("00011000", "00111100", "01111110", "11111111", "11111111", "01111110", "00011000", "00111100"),
    "hearts": ("01100110", "11111111", "11111111", "11111111", "11111111", "01111110", "00111100", "00011000"),
    "clubs": ("00011000", "00111100", "00111100", "01011010", "11111111", "11111111", "01011010", "00111100"),
    "diamonds": ("00011000", "00111100", "01111110", "11111111", "11111111", "01111110", "00111100", "00011000"),
}


def glyph(img, rows, x, y, ink, dx=2, dy=2):
    # 2.5 倍点阵按网格边界取整，相邻色块共用边界，仍保留清晰的像素边缘。
    for j, row in enumerate(rows):
        for i, mark in enumerate(row):
            if mark == "1":
                img.rect(x + round(i * dx), y + round(j * dy),
                         x + round((i + 1) * dx), y + round((j + 1) * dy), ink)


def paper():
    card = Pixels(64, 96, "00000000")
    for y in range(96):
        for x in range(64):
            # 顶面暖白，底边略带黄褐。切角之外留透明像素。
            d = min(x, y, 63-x, 95-y)
            corner = min(x, 63-x) + min(y, 95-y)
            if corner < 4:
                continue
            if d < 2 or corner < 7:
                c = "553d32"
            elif d == 2 or corner < 9:
                c = "cfaa78"
            elif d == 3:
                c = "fffcea"
            else:
                c = tone("fff6df", 2-y//17)
            card.rows[y][x] = c
    return card


def corner(card, rank, ink, suit=None):
    if suit:
        glyph(card, RANKS[rank], 4, 5, ink, 2 if rank == "10" else 3, 3)
        glyph(card, SUITS[suit], 4, 28, ink)
    else:
        glyph(card, RANKS[rank], 4, 6, ink)
        glyph(card, RANKS["joker"], 4, 25, ink)
    for y in range(4, 44):
        for x in range(4, 20):
            if card.rows[y][x] == ink:
                card.rows[95-y][63-x] = ink


def center_pip(img, suit, rank, ink):
    # 与角标共用花色和墨色。两侧各留至少 20 像素，密排时仍然只露完整角标。
    size = 24 if rank == "a" else 20
    glyph(img, SUITS[suit], (img.w - size) // 2, (img.h - size) // 2, ink, size / 8, size / 8)


def faces():
    for suit in SUITS:
        red = suit in ("hearts", "diamonds")
        ink = RED if red else BLACK
        for rank in ("a", "2", "3", "4", "5", "6", "7", "8", "9", "10", "j", "q", "k"):
            img = paper()
            if rank in ("j", "q", "k"):
                portrait(img, rank, red)
            else:
                center_pip(img, suit, rank, ink)
            corner(img, rank, ink, suit)
            yield f"{suit}_{rank}", img
    for kind, ink in (("big", RED), ("small", BLACK)):
        img = paper()
        portrait(img, kind, kind == "big")
        corner(img, kind, ink)
        yield f"{kind}_joker", img
