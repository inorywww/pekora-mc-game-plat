"""16 列原画，帽檐、发型、眼眉、衣领分别组装。放大两倍使用，不依赖字体。"""

HATS = {
    "j": (
        "............ggg.", "...........ghhg.", "..........ghag..",
        ".....ddddgaag...", "...ddrrrrdag....", "..drrttrrrrd....",
        "..drtrrrrsssd...", "..drrrrrsssssd..", "...dgggghggggd..",
        "..dssrrrrrrrrrd.", "..ddddddddddddd.",
    ),
    "q": (
        ".......oo.......", "......ohho......", "...o..oggo..o...",
        "..ohooojaoooho..", "..oggggjjggggo..", "..oaghgggghgao..",
        "...oaaaaaaaao...", "...ddggggggdd...", "..dhlhhlllllld..",
        "..dlhhhlllllld..", "..dllllddllllmd.",
    ),
    "k": (
        ".......hh.......", "......oggo......", "..oo..oggo..oo..",
        "..ogoooggooogo..", "..ohggojjoggho..",
        "..oggggjjggggo..", "..oaggggggggao..", "..oaaaaaaaaaao..",
        "..ohhggghhgggo..", "..oooooooooooo..", "..dmmmmmmmmmmd..",
    ),
    "big": (
        ".......ddd......", "......drrrd.....", ".....drrrrrd....",
        "....drrdttrd.dd.", "...dtrd.ddrddrrd", "...drddd.ddrrrsd",
        "...dddrrdrdssssd", "..dgdrtrrrddddgd", ".dghdrtrrssssdgg",
        "..gddrrrsssssdg.", "....dgggggggd...",
    ),
    "small": (
        ".........dd.....", "......dddrrd....", ".....drrrttrd...",
        "....drrrddrrd...", "...drrtd..drd...", "...drrd...dgd...",
        "..drtrd..dgghd..", "..drtrrdd.dggd..", "..drrrsssd.dd...",
        "...drrrssssd....", "...daahhhhhaad..",
    ),
}

FACES = {
    "j": (
        "..dmmlmmlmllmd..", "..dmlppplpppmd..", "..dlppppppppmd..",
        ".dplppddppddlpd.", ".dspppddppddpsd.",
        "..dppppppppppd..", "...dpbbppppbd...", "....dppddddpd...",
        "....dppppppd....", ".....dvvvvd.....",
    ),
    "q": (
        "..dllldppdllld..", "..dlldppppdlld..", ".dllpppppppplld.",
        ".dllpdddppdddld.", ".dllppddppddlld.", ".dglpppppppplgd.",
        ".dhldbbppbbdlhd.", "..dlldprrpdlld..", ".dllldppppdllld.",
        ".dlldddvvdddlld.",
    ),
    "k": (
        "..dmmpvvvvpmmd..", "..dmppppppppmd..", "..dlpdddppddld..",
        ".dvlpppppppplvd.", ".dvlppddppddlvd.",
        "..dlppddppddld..", "..dmmppppppmmd..", "..dmmlmddmlmmd..",
        "...dmmdppdmmd...", "....dmmmmlmd....", ".....dmllmd.....", "......dddd......",
    ),
    "big": (
        "...dmppppppmd...", "..dmppppppppmd..", ".dpppdpppppdppd.",
        ".dppdddppdddppd.", ".dppppprrpppppd.",
        "..dpbbprrpbbpd..", "..dpdppppppdpd..", "...dpddddddpd...",
        "....dprrrrpd....", ".....dppppd.....",
    ),
    "small": (
        "...dmppppppmd...", "..dmppppppppmd..", ".dppddppppppppd.",
        ".dppppppppddppd.", ".dppddppppppppd.", "..dpddpsspddpd..",
        "..dpprpppprppd..", "...dpprrrrppd...", "....dppppppd....", ".....ddppdd.....",
    ),
}

ROBES = {
    "j": (
        "..dddwwppwwddd..", ".dtrrdwwwwdrrd..", ".drrrsgwwgsrrd..",
        ".drsrrsggsrrsd..", ".dgsrrsagsrrgd..", ".ddgrrsggsrgdd..",
        "...dggssssggd...", "....ddggggdd....", "......dddd......",
    ),
    "q": (
        "..dddwwddwwddd..", ".drgggwwwwgggd..", ".dtrrggwwggrrd..",
        ".dtrrrggggrrsd..", ".dgrrrgjjgrsgd..", "..dsrrghhgrsd...",
        "...dsrrggrsd....", "....dsggggd.....", ".....dddddd.....",
    ),
    "k": (
        "..dddmmmmmmddd..", ".dwwddmmmmdwwd..", ".dwgwwddddwgwd..",
        ".drggwwwwwggrd..", ".drrrggjjggrrd..", ".dgsrrghhgrsgd..",
        "..dgsrsggsrgd...", "...dggssssggd...", "....dddddddd....",
    ),
    "joker": (
        ".dddwwdppdwwdd..", ".drrdwwddwwdrd..", ".dgrrdwwwwdggd..",
        ".dghrrdwwdgggd..", ".daghrdggdggrd..", "..dagddhhddrd...",
        "...ddddggddd....", "......dddd......",
    ),
}


def portrait(card, kind, red):
    # 深色组用靛蓝衣料和朱砂宝石，红色组用茜红衣料和蓝绿宝石。
    palette = dict(d="392a31", w="fffbde", p="ffdab0", v="d88b64", b="e68e71",
                   m="64392a", l="a65b30", h="fff3a4", g="f7bf40", a="be681d", o="713c21")
    if red:
        palette.update(r="c73329", t="f36541", s="802534", j="117b87")
    else:
        palette.update(r="303f5b", t="5b7c9a", s="1f263a", j="d34233")
    if kind == "q":
        palette.update(l="cb762e", m="874329")
    if kind == "small":
        palette.update(r="333344", t="717787", s="252033", g="b4bec3", h="fcf7e4", a="778494")
    joker = kind in ("big", "small")
    if joker:
        palette.update(p="fff7e1", b="ffae8c")
    # 中间八列放大两倍，保留眼睛和帽饰的细节。两侧各四列等宽，避开角标。
    sprite = HATS[kind] + FACES[kind] + ROBES["joker" if joker else kind]
    for row, line in enumerate(sprite):
        assert len(line) == 16
        y = 15 + 2*row
        left = 20
        for col, mark in enumerate(line):
            width = 2 if 4 <= col < 12 else 1
            if mark != ".":
                card.rect(left, y, left+width, y+2, palette[mark])
            left += width
