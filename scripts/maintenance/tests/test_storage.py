"""仅在临时最小工程内演练确认和删除，不接受外部工程路径。"""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import time
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import storage
from storage import scenes
sys.path.insert(0, str(Path(scenes.__file__).parent / "tests"))
from test_scenes import png


def put(path, data=b"test"):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)
    return path


class StorageTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name).resolve()
        self.stamp = time.time() + 60

    def mark(self, path, data):
        put(path, json.dumps(data).encode())
        self.stamp += 1
        os.utime(path, (self.stamp, self.stamp))

    def scene(self, name):
        folder = self.root / "run/automation/scenes" / name
        world = folder / "saves/Automation"
        put(world / "level.dat")
        put(world / "session.lock")
        put(world / "region/r.0.0.mca")
        data = png()
        for shot in scenes.SHOTS:
            put(folder / "screenshots" / f"{shot}.png", data)
        put(folder / ".pekora-scene", name.encode())
        events = [f"SHOT {shot} {scenes.SETTINGS}" for shot in scenes.SHOTS]
        events.insert(2, "START seed=20 chairs=3")
        log = "".join(f"[SCENE] {name} {line}\n" for line in ["SEATED chair=2", *events, "PASS"])
        log += "All dimensions are saved\nBUILD SUCCESSFUL\n"
        put(folder.with_suffix(".log"), log.encode())
        self.mark(folder / "captures.json", scenes.evidence(folder, log))
        return world

    def build(self, index):
        folder = self.root / ".local/checks" / f"20261228-12000{index}-abcdefgh"
        build = folder / "output/build"
        jar = put(build / "libs/product.jar")
        put(folder / "gradle.log", b"BUILD SUCCESSFUL")
        results = {"state": "EXECUTED", "tests": 3}
        self.mark(folder / "result.json", {"mode": "fresh", "engine": results, "root": results,
                  "jar": {"path": str(jar.relative_to(self.root)), "sha256": hashlib.sha256(b"test").hexdigest()}})
        for name in storage.MAPPINGS:
            put(build / name)
        return build

    def check(self, scope="all", confirm=None):
        return storage.manage(self.root, scope, confirm)

    def test_preserve_failed_newest_and_protected_and_recheck_originals(self):
        old = self.scene("color_cards-old")
        current = self.scene("color_cards-current")
        poker = self.scene("doudizhu-last")
        failed = self.scene("color_cards-broken")
        put(failed.parents[1] / "screenshots/room.png", b"broken")
        protected = [put(self.root / name / "level.dat") for name in (
            "run/play/saves/Playground", "run/automation/saves/Automation", "run/pair/server/world",
            "run/trio/server/automation-a/world", ".local/delivery", ".local/phase7pair/diagnostic/minecraft")]
        before = self.check()
        self.assertEqual([str(old.relative_to(self.root))], list(before["candidates"]))
        self.assertTrue(old.is_dir())
        self.assertEqual(before["confirmation"], self.check()["confirmation"])
        self.assertTrue(self.check(confirm=before["confirmation"])["removed"])
        self.assertFalse(old.exists())
        self.assertIn("已无世界副本", self.check()["retained"]["color_cards-old"])
        self.assertTrue(all(p.exists() for p in [current, poker, failed, *protected]))
        folder = old.parents[1]
        self.assertEqual(json.loads((folder / "captures.json").read_text()),
                         scenes.evidence(folder, folder.with_suffix(".log").read_text()))
        with self.assertRaises(ValueError):
            self.check(confirm=before["confirmation"])

    def test_only_matching_intermediates_and_correct_scope(self):
        old, recent = self.build(1), self.build(2)
        put(recent / storage.MAPPINGS[0], b"other")
        extra = put(old / "reobfJar/output.jar")
        proposal = self.check("build")
        self.assertEqual(3, len(proposal["candidates"]))
        for code, scope in ((proposal["confirmation"][:6], "build"), (proposal["confirmation"], "all")):
            with self.assertRaises(ValueError):
                self.check(scope, code)
        self.check("build", proposal["confirmation"])
        self.assertTrue((old / storage.MAPPINGS[0]).exists())
        self.assertTrue(extra.exists())
        for build in (old, recent):
            self.assertTrue((build / "libs/product.jar").exists())
            self.assertTrue((build.parents[1] / "result.json").exists())
        self.assertFalse(self.check()["candidates"])

    def test_changed_files_or_pin_invalidate_whole_plan(self):
        old = self.scene("doudizhu-a")
        self.scene("doudizhu-b")
        build = self.build(1)
        self.build(2)
        plan = self.check()
        put(old / "level.dat", b"edit")
        with self.assertRaises(ValueError):
            self.check(confirm=plan["confirmation"])
        self.assertTrue((build / storage.MAPPINGS[0]).is_file())
        put(old.parents[1] / ".keep")
        put(build.parents[1] / ".keep")
        self.assertFalse(self.check()["candidates"])

    def test_marker_unknown_content_and_world_newer_than_capture(self):
        world = self.scene("color_cards-a")
        self.scene("color_cards-b")
        marker = world.parents[1] / ".pekora-scene"
        put(marker, b"color_cards-b")
        self.assertFalse(self.check()["candidates"])
        put(marker, b"color_cards-a")
        note = put(world / "personal.txt")
        self.assertFalse(self.check()["candidates"])
        note.unlink()
        os.utime(world / "level.dat", (self.stamp + 20, self.stamp + 20))
        self.assertFalse(self.check()["candidates"])

    def test_replacement_by_links_and_external_directory(self):
        world = self.scene("color_cards-a")
        self.scene("color_cards-b")
        proposal = self.check()
        target = put(self.root / "run/play/saves/Playground/level.dat")
        level = world / "level.dat"
        level.unlink()
        level.symlink_to(target)
        with self.assertRaises(ValueError):
            self.check(confirm=proposal["confirmation"])
        level.unlink()
        os.link(target, level)
        self.assertFalse(self.check()["candidates"])
        self.assertEqual(b"test", target.read_bytes())
        (self.root / ".local").symlink_to(self.root / "run/play")
        with self.assertRaises(ValueError):
            self.check()

    def test_busy_session_is_not_a_candidate(self):
        world = self.scene("color_cards-old")
        self.scene("color_cards-new")
        program = ("import sys,fcntl; f=open(sys.argv[1],'rb+'); fcntl.lockf(f,fcntl.LOCK_EX); "
                   "print('locked',flush=True); sys.stdin.read()")
        with subprocess.Popen([sys.executable, "-B", "-c", program, world / "session.lock"],
                              stdin=subprocess.PIPE, stdout=subprocess.PIPE) as child:
            try:
                self.assertEqual(b"locked\n", child.stdout.readline())
                self.assertFalse(self.check()["candidates"])
            finally:
                child.communicate(timeout=5)
        self.assertTrue(self.check()["candidates"])
