import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import holdem


class HoldemCaptureTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name).resolve()
        self.folder = self.root / "holdem-sample"
        self.shots = self.folder / "screenshots"
        self.log = self.root / "holdem-sample.log"
        self.start_patch(patch.object(holdem, "SCENES", self.root))
        self.subprocess = self.start_patch(patch.object(holdem.subprocess, "run"))
        # 完整 PNG 解析由 test_scenes 覆盖。这里用文件内容替代摘要，集中验证 257 帧的归属。
        self.start_patch(patch.object(holdem, "original", side_effect=lambda p: {"sha256": p.read_text()}))

    def start_patch(self, replacement):
        self.addCleanup(replacement.stop)
        return replacement.start()

    def captured(self):
        self.shots.mkdir(parents=True)
        (self.folder / ".pekora-scene").write_text("holdem-sample")
        prefix = "[T1] holdem-sample "
        lines = []
        for name, ms, chair in holdem.schedule():
            (self.shots / (name + ".png")).write_text(name)
            lines.append(f"{prefix}SHOT {name} ms={ms} chair={chair} {holdem.SETTINGS}")
        return "\n".join([*lines, prefix + "PASS", "All dimensions are saved", "BUILD SUCCESSFUL"])

    def test_expected_views_and_timestamps(self):
        info = holdem.evidence(self.folder, self.captured())
        self.assertEqual(257, len(info["images"]))
        self.assertEqual(3200, info["images"]["long-amount"]["ms"])
        self.assertEqual(4800, info["images"]["long-confirm"]["ms"])
        for view, chair in (("long", 5), ("end", 3), ("corner", 6)):
            for ms in range(0, 16801, 200):
                image = info["images"][f"{view}-{ms:05d}"]
                self.assertEqual((ms, chair), (image["ms"], image["chair"]))

    def test_reject_wrong_view_time_order_and_display(self):
        log = self.captured()
        first, rest = log.split("\n", 1)
        for invalid in [rest, first + "\n" + log, log.replace("chair=6", "chair=3", 1),
                        log.replace("ms=16800", "ms=16000", 1), log.replace("render=1920", "render=1280", 1),
                        log.replace("All dimensions are saved", ""), log.replace("PASS", "FAILED"),
                        log.replace("BUILD SUCCESSFUL", "BUILD FAILED")]:
            with self.assertRaises(ValueError):
                holdem.evidence(self.folder, invalid)

    def test_reject_duplicated_or_missing_frames(self):
        log = self.captured()
        frame = self.shots / "long-00800.png"
        for value in ("corner-00800", "long-08800"):
            frame.write_text(value)
            with self.assertRaisesRegex(ValueError, "重复"):
                holdem.evidence(self.folder, log)
        frame.rename(self.shots / "extra.png")
        with self.assertRaisesRegex(ValueError, "缺失"):
            holdem.evidence(self.folder, log)

    def test_read_only_check_matches_hashes_on_images_and_movies(self):
        log = self.captured()
        self.log.write_text(log)
        for view in holdem.VIEWS:
            (self.folder / (view + ".mp4")).write_bytes(view.encode())
        info = holdem.evidence(self.folder, log)
        info["clips"] = holdem.clips(self.folder, True)
        manifest = self.folder / "captures.json"
        manifest.write_text(json.dumps(info))
        holdem.run("sample", check_only=True)
        for path in [self.folder / "corner.mp4", self.shots / "long-amount.png"]:
            before = path.read_bytes()
            path.write_bytes(b"altered")
            with self.assertRaisesRegex(ValueError, "不一致"):
                holdem.run("sample", check_only=True)
            path.write_bytes(before)
        self.subprocess.assert_not_called()
        self.assertEqual(info, json.loads(manifest.read_text()))

    def test_play_is_exclusive_without_capture_or_timeout(self):
        holdem.run("sample", play=True)
        self.subprocess.assert_called_once()
        command = self.subprocess.call_args.args[0]
        self.assertEqual(["./scripts/gradle17", "--offline", "--console=plain", "-Pautomation",
                          "-Pscene=holdem-sample", "-PholdemPlay", "runClient"], command)
        self.assertIsNone(self.subprocess.call_args.kwargs["timeout"])
        self.assertFalse((self.folder / "captures.json").exists())

    def test_never_reuse_existing_folder_or_follow_links(self):
        for name in ["", ".", "../other", "A" * 33]:
            with self.assertRaises(ValueError):
                holdem.run(name)
        self.folder.mkdir()
        with self.assertRaises(FileExistsError):
            holdem.run("sample")
        (self.root / "holdem-new").symlink_to(self.folder)
        with self.assertRaises(ValueError):
            holdem.run("new")
        self.subprocess.assert_not_called()


if __name__ == "__main__":
    unittest.main()
