"""用真实 JDK 测试隔离目录，替换进程内 LOCALAPPDATA，不访问实际游戏目录。"""
from contextlib import redirect_stdout
import io
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

from publish import META, publish

HERE = Path(__file__).resolve().parent


class CandidateTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.build = tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.build.cleanup)
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", cls.build.name,
                        HERE / "Candidate.java"], check=True)

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.base = Path(tmp.name).resolve()
        self.local = self.base / "用户 目录"
        self.home = self.local / "PekoraPlay"
        self.home.mkdir(parents=True)
        self.root = self.home / "phase7"
        self.share = self.base / "只读 共享"
        self.share.mkdir()
        self.remote = self.share / "Candidates"
        self.received = self.root / "received"
        self.name = "sample-1.0-SNAPSHOT.jar"

    def send(self, data):
        source = {"commit": "a" * 40, "build_inputs": "clean", "workspace": "modified"}
        with redirect_stdout(io.StringIO()):
            return publish(self.share, self.name, data, source)

    def receive(self, error=None):
        return self.run_candidate("receive", self.remote, error=error)

    def run_candidate(self, *args, error=None):
        result = subprocess.run(["java", "-cp", self.build.name, "Candidate", *args],
                                cwd=self.base, env=dict(os.environ, LOCALAPPDATA=str(self.local)),
                                capture_output=True, text=True)
        if error:
            self.assertNotEqual(result.returncode, 0)
            self.assertIn(error, result.stderr)
        else:
            self.assertEqual(result.returncode, 0, result.stderr)
        return result.stdout

    def test_separate_games_and_rerun(self):
        dev = self.home / "game_plat/run/pair/server/world"
        dev.mkdir(parents=True)
        (dev / "level.dat").write_bytes(b"keep")
        self.run_candidate("prepare")
        for name in ("clean/client-a/saves", "clean/client-b/saves", "clean/server17/world",
                     "clean/server21/world", "pack/control/saves", "pack/test/saves"):
            self.assertEqual(list((self.root / name).iterdir()), [])
        options = self.root / "clean/client-b/options.txt"
        self.assertEqual(options.read_text(), "lang:zh_cn\n")
        options.write_text("lang:zh_cn\nfov:0.5\n")
        saved = self.root / "clean/server17/world/level.dat"
        saved.write_bytes(b"test")
        self.run_candidate("prepare")
        self.assertEqual(saved.read_bytes(), b"test")
        self.assertIn("fov:0.5", options.read_text())
        self.assertEqual((dev / "level.dat").read_bytes(), b"keep")
        self.assertFalse(list(self.root.rglob("eula.txt")))
        self.assertFalse(list(self.root.rglob("mods")))

    def test_unmanaged_root_refused(self):
        self.root.mkdir()
        self.run_candidate("prepare", error="Not a managed test directory")
        self.assertEqual(list(self.root.iterdir()), [])

    def test_linked_instance_refused(self):
        self.run_candidate("prepare")
        original = self.base / "original"
        target = self.root / "pack/test"
        target.rename(original)
        target.symlink_to(original, target_is_directory=True)
        self.run_candidate("prepare", error="Not an isolated directory")
        self.assertEqual(list((original / "saves").iterdir()), [])

    def test_receive_repeat_upgrade_and_rollback(self):
        dev = self.home / "game_plat/run/client/mods"
        dev.mkdir(parents=True)
        (dev / self.name).write_bytes(b"do not change")
        first = self.send(b"first")
        self.assertIn("Received:", self.receive())
        path = self.received / first / self.name
        before = path.stat().st_mtime_ns
        self.assertIn("Already verified:", self.receive())
        self.assertEqual(before, path.stat().st_mtime_ns)
        second = self.send(b"second")
        self.receive()
        self.assertEqual((self.received / "latest.txt").read_text().strip(), second)
        self.assertEqual(path.read_bytes(), b"first")
        self.assertEqual((self.received / second / self.name).read_bytes(), b"second")
        self.send(b"first")
        self.receive()
        self.assertEqual((self.received / "latest.txt").read_text().strip(), first)
        self.assertEqual((dev / self.name).read_bytes(), b"do not change")
        self.assertFalse(list(self.root.rglob("mods")))
        self.assertFalse(list(self.received.glob(".incoming-*")))

    def test_bad_remote_keeps_last_good(self):
        first = self.send(b"first")
        self.receive()
        second = self.send(b"second")
        remote = self.remote / second / self.name
        remote.write_bytes(b"broken")
        self.receive("SHA-256 mismatch")
        remote.write_bytes(b"bad")
        self.receive("Invalid JAR or size")
        self.assertFalse((self.received / second).exists())
        self.assertEqual((self.received / "latest.txt").read_text().strip(), first)

    def test_damaged_local_copy_not_overwritten(self):
        digest = self.send(b"first")
        self.receive()
        path = self.received / digest / self.name
        path.write_bytes(b"other")
        self.receive("SHA-256 mismatch")
        self.assertEqual(path.read_bytes(), b"other")
        self.assertFalse(list(self.received.glob(".incoming-*")))

    def test_reject_bad_pointer_metadata_and_redirects(self):
        digest = self.send(b"first")
        pointer = self.remote / "latest.txt"
        pointer.write_text("../somewhere")
        self.receive("Invalid version pointer")
        pointer.write_text(digest)
        meta = self.remote / digest / META
        original = meta.read_text()
        for old, new in ((self.name, "../outside.jar"), (self.name, "test-1\\x.jar"),
                         (digest, "f" * 64), ("size=5", "size=-1")):
            meta.write_text(original.replace(old, new))
            self.receive("Invalid metadata")
        meta.write_text(original)
        self.received.symlink_to(self.home, target_is_directory=True)
        self.receive("Not an isolated directory")
        self.assertFalse((self.home / digest).exists())

    def test_shared_source_launcher(self):
        sha = self.send(b"first")
        cmd = (self.remote / "Receive.cmd").read_bytes()
        self.assertNotIn(b"\n", cmd.replace(b"\r\n", b""))
        self.assertIn(b'"%~dp0Candidate.java" receive "%~dp0."', cmd)
        subprocess.run(["java", "-Dfile.encoding=UTF-8", "--source", "17",
                        self.remote / "Candidate.java", "receive", self.remote],
                       env=dict(os.environ, LOCALAPPDATA=str(self.local)), cwd=self.base, check=True)
        self.assertEqual((self.received / sha / self.name).read_bytes(), b"first")


if __name__ == "__main__":
    unittest.main()
