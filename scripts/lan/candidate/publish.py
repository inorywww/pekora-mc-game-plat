"""只发布已验证的候选 JAR。版本以文件内容为准，独立于开发快照。"""
import hashlib
from pathlib import Path
import re
import runpy
import subprocess
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
SHARE = ROOT / ".local/PekoraPlay"
META = "artifact.properties"
FORMAT = "pekora-candidate-v1"
JAR_NAME = re.compile(r"[a-z][a-z0-9_]*-[0-9][A-Za-z0-9._+-]*\.jar")
ORIGIN = re.compile(rb"commit=[0-9a-f]{40}\nbuild_inputs=(clean|modified)\nworkspace=(clean|modified)\n")


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT).strip()


def revision():
    inputs = ["src/main", "engine/src/main", "build.gradle", "engine/build.gradle",
              "gradle.properties", "gradle", "settings.gradle"]
    # 不把本地 diff、文件名或账户信息写入共享。
    def state(*paths):
        return "modified" if git("status", "--porcelain", "-uall", "--", *paths) else "clean"

    return {"commit": git("rev-parse", "HEAD").decode("ascii"),
            "build_inputs": state(*inputs), "workspace": state()}


def checked_jar():
    properties = dict(line.split("=", 1) for line in (ROOT / "gradle.properties").read_text(
        encoding="utf-8").splitlines() if line.startswith(("mod_", "minecraft_")))
    name = f"{properties['mod_id']}-{properties['mod_version']}.jar"
    if not JAR_NAME.fullmatch(name):
        raise ValueError("候选文件名无效")
    jar = ROOT / "build/libs" / name
    if jar.resolve() != jar or not jar.is_file():
        raise ValueError("缺少正式构建文件，请先运行干净构建")
    data = jar.read_bytes()
    runpy.run_path(str(ROOT / "scripts/assets/verify_jar.py"))["verify"](jar, properties)
    if jar.read_bytes() != data:
        raise ValueError("验证期间 JAR 已变化")
    return name, data


def publish(share, name, data, source):
    dest = share / "Candidates"
    if not share.is_dir() or dest.resolve() != dest:
        raise ValueError("请先确认专用共享及其真实路径")
    if not JAR_NAME.fullmatch(name) or not data:
        raise ValueError("无效的发布文件")
    dest.mkdir(mode=0o700, exist_ok=True)
    digest = hashlib.sha256(data).hexdigest()
    target = dest / digest
    fields = {"format": FORMAT, "file": name, "size": len(data), "sha256": digest}
    header = "".join(f"{k}={v}\n" for k, v in fields.items()).encode("ascii")
    origin = "".join(f"{k}={source[k]}\n" for k in ("commit", "build_inputs", "workspace")).encode("ascii")
    if not ORIGIN.fullmatch(origin):
        raise ValueError("构建来源标识无效")
    info = header + origin
    # 在共享之外写完全部文件，再把完整目录移入。中断不改变当前版本。
    with tempfile.TemporaryDirectory(dir=share.parent) as temp:
        stage = Path(temp)
        if target.is_symlink():
            raise ValueError("版本目录不能是链接")
        if target.exists():
            # 重发同一内容保留首次构建来源，不用新的文档提交冒充原始构建。
            for file in [target / name, target / META]:
                if file.is_symlink() or not file.is_file():
                    raise ValueError("已有候选目录不完整")
            saved = (target / META).read_bytes()
            if ((target / name).read_bytes() != data or not saved.startswith(header)
                    or not ORIGIN.fullmatch(saved[len(header):])):
                raise ValueError("已有候选文件损坏，保留现场")
        else:
            new = stage / digest
            new.mkdir(mode=0o700)
            for filename, body in [(name, data), (META, info)]:
                path = new / filename
                path.write_bytes(body)
                path.chmod(0o600)
                if path.read_bytes() != body:
                    raise ValueError("暂存文件校验失败")
            new.rename(target)
        for script in ("Candidate.java", "Receive.cmd"):
            path = HERE / script
            if path.is_symlink():
                raise ValueError("接收工具不能是链接")
            content = path.read_bytes()
            if script.endswith(".cmd"):
                content = content.replace(b"\r\n", b"\n").replace(b"\n", b"\r\n")
            staged = stage / script
            staged.write_bytes(content)
            staged.chmod(0o600)
            staged.replace(dest / script)
        pointer = stage / "latest.txt"
        pointer.write_bytes((digest + "\n").encode("ascii"))
        pointer.chmod(0o600)
        pointer.replace(dest / pointer.name)
    print(f"Candidates/{digest[:12]}  {name}  {len(data)} bytes\nSHA-256 {digest}")
    return digest


if __name__ == "__main__":
    before = revision()
    filename, content = checked_jar()
    if before != revision():
        raise ValueError("验证期间源码状态已变化，请重新核对构建")
    publish(SHARE, filename, content, before)
