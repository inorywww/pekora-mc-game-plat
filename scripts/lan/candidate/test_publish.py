"""只在临时共享目录内验证候选交付，不触碰真实共享。"""
import hashlib
from pathlib import Path
import runpy
import tempfile
import unittest
from unittest.mock import patch

from publish import META, publish

NAME = "sample-1.0-SNAPSHOT.jar"
SOURCE = {"commit": "1" * 40, "build_inputs": "clean", "workspace": "modified"}


class PublishTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.share = Path(tmp.name).resolve() / "PekoraPlay"
        self.share.mkdir()
        self.dest = self.share / "Candidates"
        self.pointer = self.dest / "latest.txt"

    def test_release_keeps_snapshot_and_versions(self):
        for f in ("Sync.cmd", "Sync.java", "latest.txt", "snapshot.zip"):
            (self.share / f).write_bytes(b"dev")
        first = publish(self.share, NAME, b"first", SOURCE)
        self.assertEqual(first, hashlib.sha256(b"first").hexdigest())
        folder = self.dest / first
        self.assertEqual({f.name for f in folder.iterdir()}, {META, NAME})
        info = (folder / META).read_bytes()
        publish(self.share, NAME, b"first", dict(SOURCE, commit="2" * 40))
        self.assertEqual((folder / META).read_bytes(), info)
        second = publish(self.share, NAME, b"next", SOURCE)
        self.assertEqual(self.pointer.read_text(), second + "\n")
        self.assertEqual((folder / NAME).read_bytes(), b"first")
        self.assertEqual((self.dest / second / NAME).read_bytes(), b"next")
        for f in ("Sync.cmd", "Sync.java", "latest.txt", "snapshot.zip"):
            self.assertEqual((self.share / f).read_bytes(), b"dev")

    def test_interrupted_publish_and_retry(self):
        first = publish(self.share, NAME, b"first", SOURCE)
        with patch.object(Path, "replace", side_effect=OSError("interrupted")):
            with self.assertRaises(OSError):
                publish(self.share, NAME, b"next", SOURCE)
        self.assertEqual(self.pointer.read_text().strip(), first)
        second = publish(self.share, NAME, b"next", SOURCE)
        self.assertEqual(self.pointer.read_text().strip(), second)

    def test_refuse_corrupt_existing_version(self):
        first = publish(self.share, NAME, b"first", SOURCE)
        second = publish(self.share, NAME, b"next", SOURCE)
        (self.dest / first / NAME).write_bytes(b"wrong")
        with self.assertRaises(ValueError):
            publish(self.share, NAME, b"first", SOURCE)
        self.assertEqual(self.pointer.read_text().strip(), second)

    def test_no_redirect_or_traversal(self):
        for name in ("../bad.jar", "evil-1\\bad.jar", "my-mod.zip"):
            with self.assertRaises(ValueError):
                publish(self.share, name, b"wrong", SOURCE)
        self.dest.symlink_to(self.share.parent, target_is_directory=True)
        with self.assertRaises(ValueError):
            publish(self.share, NAME, b"wrong", SOURCE)
        self.assertFalse((self.share.parent / "latest.txt").exists())

    def test_reject_truncated_origin(self):
        digest = publish(self.share, NAME, b"first", SOURCE)
        path = self.dest / digest / META
        path.write_bytes(path.read_bytes().split(b"commit=")[0])
        with self.assertRaises(ValueError):
            publish(self.share, NAME, b"first", SOURCE)

    def test_dev_snapshot_refresh_preserves_candidate(self):
        export = runpy.run_path(str(Path(__file__).resolve().parents[1] / "publish"))["publish"]
        export.__globals__["SHARE"] = self.share
        publish(self.share, NAME, b"first", SOURCE)

        def contents():
            return {p.relative_to(self.dest): p.read_bytes() for p in self.dest.rglob("*") if p.is_file()}

        before = contents()
        export()
        self.assertEqual(contents(), before)
        self.assertEqual((self.share / "latest.txt").read_text().strip(),
                         hashlib.sha256((self.share / "snapshot.zip").read_bytes()).hexdigest())


if __name__ == "__main__":
    unittest.main()
