import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import verify


class VerifyTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name).resolve()
        root = patch.object(verify, "ROOT", self.root)
        root.start()
        self.addCleanup(root.stop)
        self.folder = Path("build/test-results/test")

    def report(self, module="engine", tests=1, skipped=0):
        folder = self.root / module / self.folder
        folder.mkdir(parents=True, exist_ok=True)
        (folder / "TEST-Example.xml").write_text(
            f'<testsuite tests="{tests}" errors="0" failures="0" skipped="{skipped}"><testcase/></testsuite>')

    def test_no_clean_or_launch_and_fresh_is_isolated(self):
        for mode, task in verify.TASKS.items():
            args = verify.command(mode, self.root)
            self.assertEqual(["./scripts/gradle17", "--offline"], args[:2])
            self.assertEqual(task, args[-1])
            self.assertNotIn("clean", args)
            self.assertEqual(mode == "fresh", "--init-script" in args)
            self.assertEqual(mode == "fresh", "--no-build-cache" in args)

    def test_engine_never_counts_stale_root_reports(self):
        self.report()
        self.report("", tests=10)
        summary = verify.check("engine", self.root, "> Task :engine:test UP-TO-DATE")
        self.assertEqual({"engine": {"tests": 1, "state": "UP-TO-DATE"}}, summary)

    def test_missing_partial_or_skipped_reports_are_not_green(self):
        log = "> Task :engine:test\n> Task :test"
        self.report()
        for bad in ("missing", "partial", "skipped"):
            if bad != "missing":
                self.report("", tests=2 if bad == "partial" else 1, skipped=int(bad == "skipped"))
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                verify.check("test", self.root, log)

    def test_unexecuted_tasks_and_fresh_cache_hit_are_rejected(self):
        self.report()
        self.report("")
        for mode, suffix in (("test", " SKIPPED"), ("test", " NO-SOURCE"), ("fresh", " UP-TO-DATE"),
                             ("fresh", " FROM-CACHE")):
            with self.subTest(mode=mode, suffix=suffix), self.assertRaisesRegex(ValueError, ":test"):
                verify.check(mode, self.root, "> Task :engine:test\n> Task :test" + suffix)

    def test_per_run_logs_and_failure_has_no_success_record(self):
        self.report()

        def fake(args, cwd, stdout, stderr):
            stdout.write(b"> Task :engine:test\nBUILD SUCCESSFUL in 1s\n")
            return subprocess.CompletedProcess(args, status)

        with patch.object(subprocess, "run", side_effect=fake):
            status = 0
            verify.verify("engine")
            status = 1
            with self.assertRaises(ValueError):
                verify.verify("engine")
        parent = self.root / ".local/checks"
        self.assertEqual(2, len(list(parent.glob("*/gradle.log"))))
        summary, = parent.glob("*/result.json")
        self.assertEqual(1, json.loads(summary.read_text())["engine"]["tests"])

    def test_linked_output_rejected_before_launch(self):
        (self.root / ".local").symlink_to(self.root)
        with patch.object(subprocess, "run") as run, self.assertRaises(ValueError):
            verify.verify("fresh")
        run.assert_not_called()
