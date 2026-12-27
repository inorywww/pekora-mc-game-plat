"""在 Mac 源仓库只读检查文档。用 --compare 对照指定提交的旧入口。"""
import argparse
from collections import Counter, defaultdict
from dataclasses import dataclass, field
import os
from pathlib import Path, PurePosixPath
import posixpath
import runpy
import subprocess
import sys

from markdown_links import parse

ROOT = Path(__file__).resolve().parents[2]
HOME = "README.md"
IMAGES = {".png", ".svg", ".jpg", ".jpeg", ".gif", ".webp"}


@dataclass
class Report:
    errors: list[str] = field(default_factory=list)
    notes: list[str] = field(default_factory=list)
    exceptions: Counter = field(default_factory=Counter)

    def error(self, file, line, message):
        self.errors.append(f"{file}:{line}  {message}")

    def note(self, file, line, category, target):
        self.notes.append(f"{file}:{line}  {category}  {target}")
        self.exceptions[category] += 1


def entries(files):
    # 即使源码卷不区分大小写，也按 Git 中的实际拼写逐级检查目录。
    return files | {str(parent) for name in files for parent in PurePosixPath(name).parents}


def audit(docs, files, windows):
    report = Report()
    paths, synced = entries(files), entries(windows)
    spellings = {name.casefold(): name for name in sorted(paths)}
    edges = defaultdict(set)
    for file, doc in sorted(docs.items()):
        if file not in windows:
            report.error(file, 1, "文档不在 Windows 同步输入中")
        for link in doc.links:
            raw = link.path
            target = posixpath.normpath(posixpath.join(posixpath.dirname(file), raw)) if raw else file
            if (file == "docs/common/mchjong.md" and doc.optional and not link.image
                    and target.startswith("../../references/mchjong/") and target.endswith(".java")):
                report.note(file, link.line, "可选本机参考", target)
                continue
            if (target == ".." or target.startswith(("../", "/")) or "\\" in raw
                    or ":" in raw or not (raw or link.anchor)):
                report.error(file, link.line, f"无效或越界的相对路径 {raw!r}")
                continue
            if target not in paths:
                correct = spellings.get(target.casefold())
                reason = f"大小写不符，应为 {correct}" if correct else "目标不存在"
                kind = "图片" if link.image else "链接"
                report.error(file, link.line, f"{kind}{reason}  {target}")
                continue
            if link.image and (target not in files or PurePosixPath(target).suffix.lower() not in IMAGES):
                report.error(file, link.line, f"图片必须指向图像文件 {target}")
                continue
            if link.anchor and target in docs and link.anchor not in docs[target].headings:
                report.error(file, link.line, f"标题锚点不存在 {target}#{link.anchor}")
                continue
            if target not in synced:
                local = any((target + "/").startswith(prefix) for prefix in doc.local)
                if local and not link.image and target not in docs:
                    category = "源仓库文件" if target in files else "源仓库目录"
                    report.note(file, link.line, category, target)
                else:
                    report.error(file, link.line, f"目标未随 Windows 副本分发且未标注 {target}")
            if target in docs:
                edges[file].add(target)

    # 互相引用的小组也可能整体断开，不能只检查是否有入链。
    if HOME not in docs:
        report.error(HOME, 1, "缺少首页")
    pending = [HOME]
    seen = set(pending)
    while pending:
        for target in edges[pending.pop()] - seen:
            seen.add(target)
            pending.append(target)
    for file in sorted(docs.keys() - seen):
        report.error(file, 1, f"无法从 {HOME} 到达此文档")
    return report


def compare(report, docs, previous, revision):
    for file, old in sorted(previous.items()):
        if file not in docs:
            report.error(file, 1, f"{revision} 的文档入口已消失")
            continue
        for anchor, line in old.headings.items():
            if anchor not in docs[file].headings:
                report.error(file, line, f"{revision} 的标题入口已消失 #{anchor}（行号来自旧版）")


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT)


def workspace():
    names = os.fsdecode(git("ls-files", "-z", "--cached", "--others", "--exclude-standard"))
    files = {name for name in names.split("\0") if name and (ROOT / name).is_file()}
    # 仅调用输入清单，既不生成压缩包也不写共享。
    windows = set(runpy.run_path(str(ROOT / "scripts/lan/publish"))["inputs"]())
    docs = {}
    for name in sorted(files):
        if name.lower().endswith(".md"):
            path = ROOT / name
            if path.resolve() != path:
                raise ValueError(f"{name}:1  文档路径不能经过符号链接")
            docs[name] = parse(path.read_text(encoding="utf-8"))
    return docs, files, windows


def baseline(ref):
    commit = git("rev-parse", "--verify", "--end-of-options", ref + "^{commit}").decode().strip()
    names = os.fsdecode(git("ls-tree", "-r", "-z", "--name-only", commit))
    return {name: parse(git("show", f"{commit}:{name}").decode())
            for name in names.split("\0") if name.lower().endswith(".md")}


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--compare", metavar="提交", help="核对原路径和全部标题，包括当前没有入链的标题")
    parser.add_argument("--details", action="store_true", help="逐行列出源仓库专用资料与可选本机参考")
    args = parser.parse_args(argv)
    try:
        docs, files, windows = workspace()
        report = audit(docs, files, windows)
        if args.compare:
            old = baseline(args.compare)
            compare(report, docs, old, args.compare)
            print(f"对照 {args.compare}  {len(old)} 份旧文档，{sum(len(d.headings) for d in old.values())} 个旧标题")
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        print(f"读取仓库或同步输入失败  {error}", file=sys.stderr)
        return 2
    if args.details:
        for note in report.notes:
            print(note)
    for error in report.errors:
        print(error, file=sys.stderr)
    links = [link for doc in docs.values() for link in doc.links]
    print(f"{len(docs)} 份文档，{len(links)} 处本地引用，含 {sum(item.image for item in links)} 张内嵌图片，"
          f"{sum(bool(item.anchor) for item in links)} 处锚点，{len(report.errors)} 个错误")
    if report.notes:
        print("单列  " + "，".join(f"{key} {n} 处" for key, n in sorted(report.exceptions.items())))
    return int(bool(report.errors))


if __name__ == "__main__":
    sys.exit(main())
