import contextlib
import io
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import recovery

COLORS = "00000000-0000-0000-0000-000000000001"
POKER = "00000000-0000-0000-0000-000000000002"
LEGACY = "00000000-0000-0000-0000-000000000003"


def sample(restart):
    flag = str(restart).lower()
    header = f"""Starting Minecraft server on 127.0.0.1:25566
[P2] LAYOUT restart={flag} colors=8 poker=4 independent=4
[P1] POKER_FINISH round={POKER} restart={flag} scoredOnce=3
"""
    legacy = f"[W-20] LEGACY v2 round={LEGACY} rematch=v3 replay={flag}\n"
    if restart:
        body = f"""[W-20] RESTORED_PAUSED round={COLORS} elapsedMs=1120 cards=13 scores=2+2
[W-20] TAKEOVER round={COLORS} hand=21 oldDenied=true winner=A
{legacy}[P2] REPLACED center=true edge=true neighbor=true
{recovery.PASS}
"""
    else:
        body = f"""[W-20] LEGACY v1 round={COLORS} rematch=v3 replay=false
{legacy}{recovery.READY} round={COLORS} elapsedMs=1120 cards=13
"""
    return header + body + "Stopping server\nAll dimensions are saved\nBUILD SUCCESSFUL\n"


class RecoveryTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name).resolve()
        self.folder = self.root / "automation-sample"
        replace = patch.object(recovery, "SERVER", self.root)
        replace.start()
        self.addCleanup(replace.stop)

    def write_evidence(self):
        world = self.folder / "world"
        world.mkdir(parents=True)
        (world / ".pekora-trio-test").write_text("sample")
        (world / "level.dat").touch()
        (self.folder / "poker-round").write_text(POKER)
        (self.folder / "checkpoint").write_text(f"table/{COLORS}/state")
        (self.folder / "complete").write_text(COLORS)
        (self.folder / "first.log").write_text(sample(False))
        (self.folder / "restart.log").write_text(sample(True))

    def test_recheck_and_cross_round_mismatch(self):
        self.write_evidence()
        with patch.object(recovery, "launch") as launch, contextlib.redirect_stdout(io.StringIO()):
            recovery.run("sample", True)
            for before, after in (("1120", "1121"), (LEGACY, POKER), (POKER, LEGACY), (COLORS, POKER)):
                (self.folder / "restart.log").write_text(sample(True).replace(before, after))
                with self.assertRaises(ValueError):
                    recovery.run("sample", True)
            launch.assert_not_called()

    def test_invalid_results(self):
        for key in ("127.0.0.1", "25566", "colors=8", "scoredOnce=3", "1120", "cards=13", "oldDenied=true",
                    "scores=2+2", "neighbor=true", "PASS", "Stopping server", "All dimensions", "BUILD SUCCESSFUL"):
            with self.subTest(key=key), self.assertRaises(ValueError):
                recovery.verify(sample(True).replace(key, "missing"), True)
        with self.assertRaises(ValueError):
            recovery.verify(sample(False) * 2, False)

    def test_busy_port_prevents_launch(self):
        with patch.object(recovery, "free_port", side_effect=OSError), patch.object(recovery, "launch") as launch:
            with self.assertRaises(OSError):
                recovery.run("sample", False)
            self.assertFalse(self.folder.exists())
            launch.assert_not_called()

    def test_marker_required(self):
        self.write_evidence()
        (self.folder / "world/.pekora-trio-test").write_text("other")
        with self.assertRaisesRegex(ValueError, "世界标记"):
            recovery.run("sample", True)

    def test_reject_reuse_links_and_invalid_names(self):
        self.folder.mkdir()
        (self.root / "automation-link").symlink_to(self.folder)
        with patch.object(recovery, "free_port"), patch.object(recovery, "launch") as launch:
            with self.assertRaises(FileExistsError):
                recovery.run("sample", False)
            for name in ("link", "a/b", "x" * 33, ""):
                with self.assertRaises(ValueError):
                    recovery.run(name, False)
            launch.assert_not_called()

    def test_timeout_stops_own_child(self):
        with patch.object(recovery, "free_port"), patch.object(recovery.subprocess, "Popen") as create:
            child = create.return_value
            child.poll.return_value = None
            with self.assertRaises(TimeoutError), contextlib.redirect_stdout(io.StringIO()):
                recovery.launch("sample", self.root / "test.log", recovery.READY, timeout=0)
            child.communicate.assert_called_once_with(input=b"stop\n", timeout=60)
