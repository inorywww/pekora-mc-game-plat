"""盘点本机项目目录。默认只读，确认前须复核范围，禁止把其他路径作为清理输入。"""
import argparse
from contextlib import ExitStack
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import stat
import sys
import zlib

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts/playtest"))
import scenes

MAPPINGS = ("createMcpToSrg/output.tsrg", "extractSrg/output.srg",
            "downloadMcpConfig/output.zip", "reobfJar/mappings.tsrg")
SCENE = re.compile(r"(color_cards|doudizhu)-[a-zA-Z0-9_-]{1,32}")
RUN = re.compile(r"\d{8}-\d{6}-[a-z0-9_]{8}")
# 只识别当前自动化模板产生的世界文件。手动添加的资料和其他模组数据留待人工核对。
WORLD_DIR = re.compile(
    r"\.|serverconfig|advancements|stats|playerdata|datapacks|DIM-?1|(?:DIM-?1/)?(?:data|region|entities|poi)")
WORLD_FILE = re.compile(
    r"level\.dat(?:_old)?|session\.lock|icon\.png|serverconfig/forge-server\.toml"
    r"|(?:advancements|stats)/[a-f0-9-]{36}\.json|playerdata/[a-f0-9-]{36}\.dat(?:_old)?"
    r"|(?:DIM-?1/)?(?:data/(?:capabilities|random_sequences|raids|raids_end)\.dat|(?:region|entities|poi)/r\.-?\d+\.-?\d+\.mca)")


def size(path):
    """逻辑字节数。链接、特殊文件和挂载点不计入。"""
    info = path.lstat()
    if stat.S_ISREG(info.st_mode):
        return info.st_size
    if not stat.S_ISDIR(info.st_mode) or path.is_mount():
        return 0
    return sum(size(child) for child in path.iterdir())


def inventory(root):
    groups = {}
    for base in ("run", ".local", "build", "engine/build", ".gradle", "out", "bin", "logs"):
        folder = root / base
        if folder.resolve() != folder or not folder.is_dir() or folder.is_mount():
            continue
        if base not in ("run", ".local"):
            groups[base] = size(folder)
            continue
        for child in folder.iterdir():
            key = child.relative_to(root).as_posix()
            if base == ".local" and child.name not in ("checks", "delivery", "PekoraPlay", "phase7pair"):
                key = ".local/其他"
            if key == "run/automation" and not child.is_symlink() and child.is_dir() and not child.is_mount():
                for part in child.iterdir():
                    groups[str(part.relative_to(root))] = size(part)
            else:
                groups[key] = groups.get(key, 0) + size(child)
    return groups


def regular(path):
    if path.resolve() != path:
        raise ValueError(f"路径含链接 {path.name}")
    info = path.lstat()
    if not stat.S_ISREG(info.st_mode) or info.st_nlink != 1:
        raise ValueError(f"非独立普通文件 {path.name}")
    return info


def digest(path):
    regular(path)
    with path.open("rb") as stream:
        value = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            value.update(chunk)
        return value.hexdigest()


def identity(info):
    return (info.st_dev, info.st_ino, info.st_size, info.st_mtime_ns, info.st_ctime_ns)


def world_entries(folder):
    yield folder
    for item in folder.iterdir():
        if item.is_symlink() or item.is_mount() or item.name == ".keep":
            raise ValueError("世界含链接、挂载点或保留标记")
        if item.is_dir():
            yield from world_entries(item)
        else:
            yield item


def snapshot(folder, stack, saved):
    """在 Java 世界独占锁之外持有共享锁。锁文件不能再次打开关闭，否则会释放进程锁。"""
    if folder.is_mount() or folder.parent.is_mount():
        raise ValueError("拒绝挂载的世界目录")
    lock = folder / "session.lock"
    regular(lock)
    regular(folder / "level.dat")
    handle = stack.enter_context(lock.open("rb"))
    fcntl.lockf(handle, fcntl.LOCK_SH | fcntl.LOCK_NB)
    if not os.path.samestat(os.fstat(handle.fileno()), lock.lstat()):
        raise ValueError("世界锁已替换")
    files = {}
    for item in world_entries(folder):
        relative = item.relative_to(folder).as_posix()
        info = item.lstat()
        if max(info.st_mtime_ns, info.st_ctime_ns) > saved:
            raise ValueError("采样结束后世界有改动")
        if item.is_dir() and WORLD_DIR.fullmatch(relative):
            files[relative] = (identity(info), None)
        elif WORLD_FILE.fullmatch(relative):
            files[relative] = (identity(regular(item)), "locked" if item == lock else digest(item))
        else:
            raise ValueError(f"非模板文件 {relative}")
    return files


def verified_scene(folder):
    manifest = folder / "captures.json"
    log = folder.with_suffix(".log")
    for path in (manifest, log, folder / ".pekora-scene"):
        regular(path)
    if (folder / "screenshots").is_symlink():
        raise ValueError("截图目录含链接")
    for path in (folder / "screenshots").glob("*.png"):
        regular(path)
    expected = json.loads(manifest.read_text())
    deal = "deal" in expected
    if expected != scenes.evidence(folder, log.read_text(), deal):
        raise ValueError("清单与原图不符")
    if not (folder / "saves/Automation").exists():
        raise ValueError("原图与清单一致，已无世界副本")
    regular(folder / "saves/Automation/level.dat")
    return (folder.name.split("-")[0], deal), manifest.stat().st_mtime_ns


def verified_build(folder):
    source = folder / "result.json"
    regular(source)
    data = json.loads(source.read_text())
    if data["mode"] != "fresh":
        return None
    if any(data[module]["state"] != "EXECUTED" or data[module]["tests"] <= 0 for module in ("root", "engine")):
        raise ValueError("全量测试未通过")
    log = folder / "gradle.log"
    regular(log)
    if "BUILD SUCCESSFUL" not in log.read_text():
        raise ValueError("构建未完成")
    libs = folder / "output/build/libs"
    if libs.resolve() != libs:
        raise ValueError("隔离包目录含链接")
    jar, = libs.glob("*.jar")
    if data["jar"]["path"] != jar.relative_to(folder.parents[2]).as_posix() or digest(jar) != data["jar"]["sha256"]:
        raise ValueError("隔离包不符")
    return "fresh", source.stat().st_mtime_ns


def reason(error):
    if isinstance(error, BlockingIOError):
        return "世界正在使用"
    if isinstance(error, OSError):
        return f"文件不可用 {Path(error.filename).name if error.filename else error.errno}"
    return str(error).partition(" [")[0][:100]


def older(parent, pattern, verify, keep):
    if parent.resolve() != parent:
        raise ValueError(f"拒绝链接 {parent}")
    if parent.is_mount():
        raise ValueError(f"拒绝挂载目录 {parent}")
    if not parent.exists():
        return
    success = {}
    for folder in sorted(parent.iterdir()):
        if not pattern.fullmatch(folder.name):
            continue
        try:
            if folder.is_symlink() or not folder.is_dir() or folder.is_mount():
                raise ValueError("目录不安全")
            result = verify(folder)
            if result:
                group, stamp = result
                success.setdefault(group, []).append((stamp, folder))
        except (ValueError, OSError, TypeError, KeyError, RuntimeError, zlib.error) as error:
            keep[folder.name] = reason(error)
    for group in success.values():
        latest, newest = max(group)
        for stamp, folder in group:
            if stamp == latest:
                keep[folder.name] = "同类最新成功记录"
            elif (folder / ".keep").exists() or (folder / ".keep").is_symlink():
                keep[folder.name] = "已固定"
            else:
                yield folder, newest


def candidates(root, scope, stack):
    targets, keep = {}, {}
    if scope in ("all", "scenes"):
        parent = root / "run/automation/scenes"
        for folder, _ in older(parent, SCENE, verified_scene, keep):
            world = folder / "saves/Automation"
            try:
                if world.resolve() != world or not world.is_dir():
                    raise ValueError("世界缺失或含链接")
                saved = (folder / "captures.json").stat().st_mtime_ns
                targets[str(world.relative_to(root))] = snapshot(world, stack, saved)
            except (OSError, ValueError, RuntimeError) as error:
                keep[folder.name] = reason(error)
    if scope in ("all", "build"):
        for folder, newest in older(root / ".local/checks", RUN, verified_build, keep):
            for name in MAPPINGS:
                path = folder / "output/build" / name
                try:
                    value = digest(path)
                    if digest(newest / "output/build" / name) == value:
                        targets[str(path.relative_to(root))] = {".": (identity(regular(path)), value)}
                except (OSError, ValueError, RuntimeError):
                    continue
    return targets, keep


def plan(root, scope, targets, keep):
    # 确认码覆盖具体文件及其内容、身份和时间，不读取外部清单作为删除指令。
    data = json.dumps([str(root), scope, targets], sort_keys=True).encode()
    token = hashlib.sha256(data).hexdigest() if targets else None
    counts = {name: sum(info[2] for info, value in files.values() if value is not None)
              for name, files in targets.items()}
    return dict(scope=scope, candidates=counts, total=sum(counts.values()), retained=keep, confirmation=token)


def remove(root, targets):
    # 不递归删除未知内容。使用父目录描述符，逐层拒绝跟随替换后的符号链接。
    flags = os.O_DIRECTORY | os.O_RDONLY | os.O_NOFOLLOW
    for base, entries in targets.items():
        for item in sorted(entries, key=lambda s: (len(Path(s).parts), s != "session.lock"), reverse=True):
            path = Path(base) / item
            expected, value = entries[item]
            with ExitStack() as stack:
                fd = os.open(root, flags)
                stack.callback(os.close, fd)
                for part in path.parts[:-1]:
                    fd = os.open(part, flags, dir_fd=fd)
                    stack.callback(os.close, fd)
                info = os.stat(path.name, dir_fd=fd, follow_symlinks=False)
                if value is None:
                    if identity(info)[:2] != expected[:2]:
                        raise ValueError(f"目录已变更 {path}")
                    os.rmdir(path.name, dir_fd=fd)
                elif identity(info) == expected:
                    os.unlink(path.name, dir_fd=fd)
                else:
                    raise ValueError(f"文件已变更 {path}")


def manage(root, scope, confirm=None):
    with ExitStack() as stack:
        targets, keep = candidates(root, scope, stack)
        report = plan(root, scope, targets, keep)
        if confirm is None:
            report["inventory"] = inventory(root)
        else:
            if not targets or report["confirmation"] != confirm:
                raise ValueError("范围、内容或确认码不符，请重新只读盘点并确认")
            remove(root, targets)
            report["removed"] = True
        return report


def display(report):
    for name, count in sorted(report.get("inventory", {}).items(), key=lambda x: -x[1]):
        if count:
            print(f"{count / 1048576:9.1f} MiB  {name}")
    for name, reason in report["retained"].items():
        print("保留", name, reason)
    print("已按确认范围清理" if report.get("removed") else "只读候选，未删除文件")
    for name, size_bytes in report["candidates"].items():
        print(f"{size_bytes:12,d}  {name}")
    print(f"合计 {report['total']:,} 逻辑字节，不代表实际释放空间")
    if report["confirmation"] and not report.get("removed"):
        print("确认码", report["confirmation"])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__, allow_abbrev=False)
    parser.add_argument("--scope", choices=("all", "scenes", "build"), default="all")
    parser.add_argument("--json", action="store_true")
    parser.add_argument("--apply", metavar="已确认的完整清单码", help="仅在玩家明确确认本次清单后使用")
    options = parser.parse_args()
    try:
        report = manage(ROOT, options.scope, options.apply)
        if options.json:
            print(json.dumps(report, ensure_ascii=False, indent=2))
        else:
            display(report)
    except (OSError, ValueError, RuntimeError) as error:
        parser.exit(1, f"已停止，请核对现场。{error}\n")
