"""只在新建的本机 trioRecovery 世界中启动两次独立服，保留分轮日志。"""
import argparse
from pathlib import Path
import re
import socket
import subprocess
import time

ROOT = Path(__file__).resolve().parents[2]
SERVER = ROOT / "run/trio/server"
ADDRESS = ("127.0.0.1", 25566)
READY = "[W-20] RESTART_READY"
PASS = "[W-20] PASS batches=13,21 takeover=true dedup=true break=true"
UUID = r"[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def once(log, pattern):
    matches = re.findall(pattern + "$", log, re.MULTILINE)
    require(len(matches) == 1, f"缺少或重复的联调记录 {pattern}")
    return matches[0]


def verify(log, restart):
    flag = str(restart).lower()
    require(not re.search(r"/(?:ERROR|FATAL)\]|BUILD FAILED|\[TRIO\] ABORT", log), "联调异常")
    require(once(log, r"Starting Minecraft server on (\S+)") == "127.0.0.1:25566", "非本机测试端口")
    require(f"[P2] LAYOUT restart={flag} colors=8 poker=4 independent=4" in log, "桌椅布局未通过")
    poker = once(log, rf"\[P1\] POKER_FINISH round=({UUID}) restart={flag} scoredOnce=3")
    event = "RESTORED_PAUSED" if restart else "RESTART_READY"
    scores = r" scores=2\+2" if restart else ""
    colors, elapsed = once(log, rf"\[W-20\] {event} round=({UUID}) elapsedMs=(\d+) cards=13{scores}")
    require(1100 <= int(elapsed) < 1500, "暂停不在转盘第一批发牌的延长时段内")
    legacy = once(log, rf"\[W-20\] LEGACY v2 round=({UUID}) rematch=v3 replay={flag}")
    if restart:
        require(f"[W-20] TAKEOVER round={colors} hand=21 oldDenied=true winner=A" in log, "接替验证失败")
        require("[P2] REPLACED center=true edge=true neighbor=true" in log, "拆桌与邻桌验证失败")
    else:
        once(log, rf"\[W-20\] LEGACY v1 round=({UUID}) rematch=v3 replay=false")
    # 构建成功也可能是用户提前停服。要求同一轮先到达检查点，再正常停服和保存。
    tail = log
    for marker in (PASS if restart else READY, "Stopping server", "All dimensions are saved", "BUILD SUCCESSFUL"):
        _, found, tail = tail.partition(marker)
        require(found, f"未按顺序出现 {marker}")
    return colors, elapsed, poker, legacy


def verify_files(folder, name, result, restart):
    colors, _, poker, _ = result
    require((folder / "world/.pekora-trio-test").read_text() == name, "测试世界标记不匹配")
    require((folder / "world/level.dat").is_file(), "未保存世界")
    require((folder / "poker-round").read_text() == poker, "斗地主局号不符")
    require((folder / "checkpoint").read_text().split("/")[1:2] == [colors], "四色牌检查点不符")
    if restart:
        require((folder / "complete").read_text() == colors, "恢复完成标记不符")
    else:
        require(not (folder / "complete").exists(), "首轮已存在完成标记")


def free_port():
    with socket.socket() as probe:
        probe.bind(ADDRESS)


def launch(name, log, target, timeout=180):
    free_port()
    command = ["./scripts/gradle17", "--offline", "--console=plain", "-Ptrio", "-Ppair=server",
               f"-PtrioTest={name}", "-PtrioRecovery", "runServer"]
    print(f"启动 {name}，等待 {target}，日志 {log}", flush=True)
    with log.open("xb") as out, log.open("rb") as reader:
        # 只向自己创建的子进程发送 stop。即使中断或超时，也先走服务器的保存流程。
        process = subprocess.Popen(command, cwd=ROOT, stdin=subprocess.PIPE, stdout=out,
                                   stderr=subprocess.STDOUT, start_new_session=True)
        try:
            deadline = time.monotonic() + timeout
            pending = b""
            while True:
                pending += reader.read()
                if target.encode() in pending:
                    break
                require(process.poll() is None, f"服务端提前退出，见 {log}")
                if time.monotonic() >= deadline:
                    raise TimeoutError(f"等待 {target} 超时，见 {log}")
                pending = pending[-len(target):]
                time.sleep(0.25)
        finally:
            try:
                process.communicate(input=b"stop\n", timeout=60)
            except subprocess.TimeoutExpired:
                process.terminate()
                process.wait(timeout=15)
                raise
        require(process.returncode == 0, f"独立服退出码 {process.returncode}，见 {log}")


def run(name, check_only):
    require(re.fullmatch(r"[A-Za-z0-9_-]{1,32}", name), "用例名限 1～32 个英数字、下划线和连字符")
    folder = SERVER / f"automation-{name}"
    require(folder.resolve() == folder, "拒绝链接目录")
    if not check_only:
        free_port()
        folder.mkdir(parents=True, exist_ok=False)
    for restart, filename, target in ((False, "first.log", READY), (True, "restart.log", PASS)):
        log = folder / filename
        if not check_only:
            launch(name, log, target)
        require(folder.resolve() == folder and not any(path.is_symlink() for path in folder.rglob("*")),
                "测试目录含链接")
        result = verify(log.read_text(), restart)
        if not check_only or restart:
            verify_files(folder, name, result, restart)
        if restart:
            require(first == result, "重启前后局号、停针时间或旧局重放不符")
        else:
            first = result
    print(f"PASS {name}，四色牌 {first[0]} 暂停 {first[1]} ms，斗地主 {first[2]}，两轮均保存退出")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("name")
    parser.add_argument("--check", action="store_true", help="只读复查，不启动服务端")
    args = parser.parse_args()
    try:
        run(args.name, args.check)
    except (ValueError, OSError, subprocess.SubprocessError) as error:
        parser.exit(1, f"验证失败。{error}\n")
