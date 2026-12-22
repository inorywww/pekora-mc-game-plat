"""在临时目录验证快照与接收脚本，不操作实际共享和试玩存档。"""
import hashlib
from pathlib import Path
import runpy
import subprocess
import tempfile
from zipfile import ZipFile

HERE = Path(__file__).resolve().parent


def test(folder):
    share = folder / "PekoraPlay"
    home = folder / "测试 目录"
    project = home / "game_plat"
    publish = runpy.run_path(str(HERE / "publish"))["publish"]
    publish.__globals__["SHARE"] = share
    publish()
    assert {p.name for p in share.iterdir()} == {"Sync.cmd", "Sync.java", "latest.txt", "snapshot.zip"}
    archive = share / "snapshot.zip"
    with ZipFile(archive) as z:
        items = {name: z.read(name) for name in z.namelist()}
    for name in items:
        assert not set(Path(name).parts).intersection({".git", ".vscode", ".gradle", ".local", "build", "run", "bin"})
    for script in (items["Play.cmd"], (share / "Sync.cmd").read_bytes()):
        assert b"\n" not in script.replace(b"\r\n", b"")
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", folder, share / "Sync.java"], check=True)

    def sync(error=None):
        r = subprocess.run(["java", "-cp", folder, "Sync", share, home],
                           capture_output=True, text=True)
        if error:
            assert r.returncode and error in r.stderr, r.stderr
        else:
            assert not r.returncode, r.stderr

    def repack():
        with ZipFile(archive, "w") as z:
            for name, data in items.items():
                z.writestr(name, data)
        (share / "latest.txt").write_text(hashlib.sha256(archive.read_bytes()).hexdigest())

    project.mkdir(parents=True)
    (project / "keep").write_text("not a managed project")
    sync("Not a managed play copy")
    project.rename(home / "preserved")
    sync()
    for name, data in items.items():
        assert (project / name).read_bytes() == data
    options = project / "run/pair/a/options.txt"
    assert options.read_text().strip() == "lang:zh_cn"
    assert not (project / "run/pair/server/eula.txt").exists()
    sentinels = [options, project / "run/pair/server/world/level.dat",
                 project / "engine/build/example", project / ".gradle/state"]
    for p in sentinels:
        p.parent.mkdir(exist_ok=True, parents=True)
        p.write_text("only here")
    sync()
    items["试玩 说明.v1.md"] = b"notes"
    items["src/test/example.json"] = b"{}"
    items["README.md"] = b"new"
    repack()
    sync()
    assert (project / "README.md").read_bytes() == b"new"
    assert (project / "试玩 说明.v1.md").read_bytes() == b"notes"
    del items["试玩 说明.v1.md"]
    del items["src/test/example.json"]
    repack()
    sync()
    assert not (project / "src/test/example.json").exists()
    assert not (project / "试玩 说明.v1.md").exists()
    archive.write_bytes(b"broken")
    sync("Incomplete or changed")
    items["src/../run/corrupt"] = b"bad"
    repack()
    sync("Invalid path")
    del items["src/../run/corrupt"]
    repack()
    (project / "README.md").write_text("my edit")
    sync("Local changes detected")
    assert (project / "README.md").read_text() == "my edit"
    assert all(p.read_text() == "only here" for p in sentinels)
    assert not (project / "run/corrupt").exists()
    assert (home / "preserved/keep").read_text() == "not a managed project"
    print("OK: export, install, repeat, update, removal, local data, foreign folder, corruption, traversal, local edits")


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as tmp:
        test(Path(tmp).resolve())
