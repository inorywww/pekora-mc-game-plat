"""Mac 源仓库的离线构建验证。保留每次日志，不清理、启动游戏或发布。"""
import argparse
from datetime import datetime
import hashlib
import json
from pathlib import Path
import subprocess
import sys
from uuid import uuid4
import xml.etree.ElementTree as ET
from zipfile import BadZipFile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT / "scripts/assets"))
import verify_jar

TASKS = {"engine": ":engine:test", "test": "test", "build": "build", "fresh": "build"}


def command(mode, run):
    args = ["./scripts/gradle17", "--offline", "--console=plain"]
    if mode == "fresh":
        args += ["--no-build-cache", "--project-cache-dir", str(run / "cache"),
                 "--init-script", str(HERE / "fresh.gradle"), "-PverificationRun=" + run.name]
    return args + [TASKS[mode]]


def reports(folder):
    total = 0
    for path in sorted(folder.glob("TEST-*.xml")):
        suite = ET.parse(path).getroot()
        if suite.tag != "testsuite" or int(suite.attrib["tests"]) != len(suite.findall("testcase")):
            raise ValueError(f"测试报告不完整 {path}")
        if any(int(suite.attrib[k]) for k in ("failures", "errors", "skipped")) or any(
                suite.find(f"testcase/{tag}") is not None for tag in ("failure", "error", "skipped")):
            raise ValueError(f"测试失败或跳过 {path}")
        total += int(suite.attrib["tests"])
    if not total:
        raise ValueError(f"缺少测试结果 {folder}")
    return total


def check(mode, output, log):
    # 测试失败后之前的 XML 可能还留着。只有本轮成功执行或复用的任务才可计数。
    lines = set(log.splitlines())
    result = {}
    for name, task, base in (("engine", ":engine:test", output / "engine"), ("root", ":test", output)):
        if mode == "engine" and name == "root":
            continue
        states = ("",) if mode == "fresh" else ("", " UP-TO-DATE", " FROM-CACHE")
        state = next((s for s in states if f"> Task {task}{s}" in lines), None)
        if state is None:
            raise ValueError(f"未确认 {task} 执行结果")
        total = reports(base / "build/test-results/test")
        result[name] = {"tests": total, "state": state.strip() or "EXECUTED"}
        print(f"{name}  {total} 项通过  {result[name]['state']}")
    if mode in ("build", "fresh"):
        properties = dict(s.split("=", 1) for s in (ROOT / "gradle.properties").read_text().splitlines()
                          if s.startswith(("mod_", "minecraft_")))
        jar = output / "build/libs" / f"{properties['mod_id']}-{properties['mod_version']}.jar"
        if jar.parent != output / "build/libs" or jar.resolve() != jar or not jar.is_file():
            raise ValueError(f"构建产物缺失或含链接 {jar}")
        digest = hashlib.sha256(jar.read_bytes()).hexdigest()
        verify_jar.verify(jar, properties, output=output)
        if hashlib.sha256(jar.read_bytes()).hexdigest() != digest:
            raise ValueError("验证期间 JAR 发生变化")
        result["jar"] = {"path": str(jar.relative_to(ROOT)), "sha256": digest}
        print(f"{result['jar']['path']}  SHA-256 {digest}")
    return result


def verify(mode):
    parent = ROOT / ".local/checks"
    if parent.resolve() != parent:
        raise ValueError("验证目录含链接")
    parent.mkdir(parents=True, exist_ok=True)
    run = parent / (datetime.now().strftime("%Y%m%d-%H%M%S-") + uuid4().hex[:8])
    run.mkdir(mode=0o700)
    log = run / "gradle.log"
    print(f"完整日志 {log.relative_to(ROOT)}", flush=True)
    output = run / "output" if mode == "fresh" else ROOT
    args = command(mode, run)
    with log.open("xb") as stream:
        status = subprocess.run(args, cwd=ROOT, stdout=stream, stderr=subprocess.STDOUT)
    text = log.read_text(errors="replace")
    if status.returncode or "BUILD SUCCESSFUL" not in text:
        print("\n".join(text.splitlines()[-25:]), file=sys.stderr)
        raise ValueError(f"构建未通过，退出码 {status.returncode}")
    result = check(mode, output, text)
    with (run / "result.json").open("x") as out:
        json.dump({"mode": mode, **result}, out, indent=2)
        out.write("\n")
    print("验证通过", run.relative_to(ROOT))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mode", choices=TASKS, help="纯规则测试、两工程测试、增量构建或隔离全量构建")
    try:
        verify(parser.parse_args().mode)
    except (ValueError, KeyError, OSError, ET.ParseError, BadZipFile) as error:
        parser.exit(1, f"验证失败，{error}\n")
