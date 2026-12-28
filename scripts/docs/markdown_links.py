"""识别项目使用的 Markdown 标题、单行链接与图片，保留源文件行号。"""
from dataclasses import dataclass, field
import re
from urllib.parse import unquote


@dataclass(frozen=True)
class Link:
    line: int
    path: str
    anchor: str
    image: bool


@dataclass
class Document:
    headings: dict[str, int] = field(default_factory=dict)
    links: list[Link] = field(default_factory=list)
    local: set[str] = field(default_factory=set)
    optional: bool = False


FENCE = re.compile(r"^ {0,3}(`{3,}|~{3,})")
HEADING = re.compile(r"^ {0,3}#{1,6}[ \t]+(.+)")
CODE = re.compile(r"(?<![`\\])(`+)(?!`)(.*?)(?<!`)\1(?!`)")
# 允许标题文字含行内代码，目标可用 <...>、百分号编码或一层配对括号。
INLINE = re.compile(
    r'(?<!\\)(!?)\[((?:\\.|[^\[\]\\]|\[[^\[\]]*\])*)\]\(\s*'
    r'(?:<([^<>]+)>|((?:[^\s()]|\([^\s()]*\))*))'
    r'''(?:\s+(?:"[^"]*"|'[^']*'))?\s*\)''')
REMOTE = re.compile(r"^(?:https?://|//|mailto:)", re.I)
LOCAL_ROOTS = ("artwork/", "scripts/assets/", "scripts/playtest/", "scripts/maintenance/")


def slug(title):
    title = re.sub(r"\s+#+\s*$", "", title)
    title = INLINE.sub(r"\2", title)
    # 中文标点和居中圆点会去掉。圆点两侧的两个空格分别变为连字符。
    title = title.strip().lower().replace(" ", "-")
    return "".join(c for c in title if c.isalnum() or c in "_-")


def parse(text):
    doc = Document()
    fence = None
    for number, line in enumerate(text.splitlines(), 1):
        line = re.sub(r"^(?: {0,3}>[ \t]?)+", "", line)
        if fence:
            if fence.fullmatch(line):
                fence = None
            continue
        if match := FENCE.match(line):
            delimiter = match[1]
            # 围栏内允许出现更短或不同字符的示例围栏。
            fence = re.compile(rf" {{0,3}}{delimiter[0]}{{{len(delimiter)},}}\s*")
            continue
        if line.startswith(("    ", "\t")) and not line.lstrip().startswith(("- ", "* ", "+ ")):
            continue
        if line.startswith("**仅源仓库**"):
            doc.local.update(root for root in LOCAL_ROOTS if f"`{root}`" in line)
        if line.startswith("**可选本机参考**") and "`../../references/mchjong/`" in line:
            doc.optional = True
        if match := HEADING.match(line):
            base = anchor = slug(match[1])
            suffix = 0
            while anchor in doc.headings:
                suffix += 1
                anchor = f"{base}-{suffix}"
            doc.headings[anchor] = number

        # 示例中的链接不计入，链接文字里的代码不会遮住真实目标。
        for match in INLINE.finditer(CODE.sub("…", line)):
            href = match[3] or match[4]
            if REMOTE.match(href):
                continue
            path, _, anchor = href.partition("#")
            doc.links.append(Link(number, unquote(path.partition("?")[0]),
                                  unquote(anchor), bool(match[1])))
    return doc
