import json
import struct
import sys
import tempfile
import unittest
import zlib
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import scenes


def chunk(tag, body):
    return struct.pack(">I", len(body)) + tag + body + struct.pack(">I", zlib.crc32(tag + body))


def png(width=1920, height=1080):
    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    pixels = zlib.compress(bytes((width * 3 + 1) * height), 1)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", pixels) + chunk(b"IEND", b"")


class SceneTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.folder = Path(temporary.name).resolve() / "color_cards-a"
        self.images = self.folder / "screenshots"
        self.images.mkdir(parents=True)
        (self.folder / ".pekora-scene").write_text(self.folder.name)
        events = [f"SHOT {name} {scenes.SETTINGS}" for name in scenes.SHOTS]
        events.insert(2, "START seed=20 chairs=3")
        events.insert(0, "SEATED chair=2")
        events.append("PASS")
        self.log = "".join(f"[SCENE] color_cards-a {event}\n" for event in events)
        self.log += "All dimensions are saved\nBUILD SUCCESSFUL\n"

    def test_capture(self):
        data = png()
        for name in scenes.SHOTS:
            (self.images / f"{name}.png").write_bytes(data)
        info = scenes.evidence(self.folder, self.log)
        self.assertEqual(5, len(info["images"]))
        self.assertEqual(1920, info["images"]["room"]["width"])
        (self.images / "extra.png").write_bytes(data)
        with self.assertRaises(ValueError):
            scenes.evidence(self.folder, self.log)

    def test_extra_deal_frames_must_match_their_samples(self):
        data = png()
        for name in scenes.SHOTS + scenes.DEAL_SHOTS:
            (self.images / f"{name}.png").write_bytes(data)
        prefix = "[SCENE] color_cards-a "
        before = prefix + "SHOT decision"
        extra = (f"{prefix}DEAL deal-early elapsed=423 launched=9 landed=4\n"
                 f"{prefix}SHOT deal-early {scenes.SETTINGS}\n"
                 f"{prefix}DEAL deal-late elapsed=897 launched=18 landed=13\n"
                 f"{prefix}SHOT deal-late {scenes.SETTINGS}\n")
        log = self.log.replace(before, extra + before)
        info = scenes.evidence(self.folder, log, deal=True)
        self.assertEqual(7, len(info["images"]))
        self.assertEqual(4, info["deal"]["deal-early"]["landed"])
        with self.assertRaises(ValueError):
            scenes.evidence(self.folder, log)
        for old, new in (("DEAL deal-early", "missing"), ("launched=9", "launched=6"),
                         ("landed=13", "landed=17"), ("elapsed=897", "elapsed=423"),
                         ("SHOT deal-late", "STEP other\n" + prefix + "SHOT deal-late")):
            with self.subTest(old=old), self.assertRaisesRegex(ValueError, "发牌"):
                scenes.evidence(self.folder, log.replace(old, new), deal=True)

    def test_poker_records_batches_instead_of_individual_cards(self):
        events = ["DEAL deal-early elapsed=508 launched=1 landed=0",
                  f"SHOT deal-early {scenes.SETTINGS}",
                  "DEAL deal-late elapsed=1255 launched=3 landed=2",
                  f"SHOT deal-late {scenes.SETTINGS}"]
        self.assertEqual(2, scenes.deal_samples(events, "doudizhu-a")["deal-late"]["landed"])
        events[2] = "DEAL deal-late elapsed=1255 launched=5 landed=2"
        with self.assertRaisesRegex(ValueError, "发牌进度"):
            scenes.deal_samples(events, "doudizhu-a")

    def test_check_only_detects_replaced_image(self):
        data = png()
        for name in scenes.SHOTS:
            (self.images / f"{name}.png").write_bytes(data)
        with patch.object(scenes, "SCENES", self.folder.parent), patch.object(scenes.subprocess, "run") as launch:
            (self.folder.parent / "color_cards-a.log").write_text(self.log)
            info = scenes.evidence(self.folder, self.log)
            info["images"]["board"]["sha256"] = "0" * 64
            (self.folder / "captures.json").write_text(json.dumps(info))
            with self.assertRaisesRegex(ValueError, "原图与记录不一致"):
                scenes.run("color_cards", "a", True)
            launch.assert_not_called()

    def test_missing_or_invalid_frames(self):
        with self.assertRaises(ValueError):
            scenes.evidence(self.folder, self.log)
        path = self.images / "room.png"
        data = png()
        for bad in (data[:32], data[:-1], data[:80] + b"!" + data[81:], png(960, 540), data + data):
            path.write_bytes(bad)
            with self.assertRaises(ValueError):
                scenes.original(path)

    def test_gradle_success_is_insufficient(self):
        for before, after in (("PASS", "FAILED"), ("All dimensions are saved", ""),
                              ("render=1920", "render=3840"), ("window=1920", "window=960"),
                              ("color_cards-a", "doudizhu-a"), ("seed=20", "seed=7")):
            with self.subTest(before=before), self.assertRaisesRegex(ValueError, "场景|采样"):
                scenes.evidence(self.folder, self.log.replace(before, after))

    def test_no_run_outside_new_directory(self):
        with patch.object(scenes, "SCENES", self.folder.parent), patch.object(scenes.subprocess, "run") as launch:
            for name in ("", "../x", "a!", "a" * 33):
                with self.assertRaises(ValueError):
                    scenes.run("color_cards", name, False)
            with self.assertRaises(FileExistsError):
                scenes.run("color_cards", "a", False)
            launch.assert_not_called()
