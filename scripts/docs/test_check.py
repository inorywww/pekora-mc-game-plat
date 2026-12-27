"""用内存样例验证文档检查，避免破坏真实入口或依赖本机的参考仓库。"""
import unittest
from contextlib import redirect_stdout, redirect_stderr
from io import StringIO
from unittest.mock import patch

import check
from check import HOME, audit, compare
from markdown_links import parse


def scan(home, pages=None, files=(), exclude=()):
    docs = {name: parse(text) for name, text in {HOME: home, **(pages or {})}.items()}
    paths = set(docs).union(files)
    return audit(docs, paths, paths.difference(exclude))


class MarkdownTest(unittest.TestCase):
    def test_code_examples_are_ignored_but_live_link_survives(self):
        doc = parse("""````md
# 假标题
```
[示例](fake)
````
> ~~~
> ![图](fake)
> ~~~
    [示例](fake)
`[代码](fake)` 和 `` `[代码](fake)` `` [`文档`](real.md)
""")
        self.assertEqual({}, doc.headings)
        self.assertEqual([(10, "real.md")], [(l.line, l.path) for l in doc.links])

    def test_duplicates_chinese_punctuation_and_suffix_collision(self):
        doc = parse("# 1. 规则 · A（试用）！\n## 牌\n## 牌-1\n## 牌\n## 牌")
        self.assertEqual({"1-规则--a试用": 1, "牌": 2, "牌-1": 3, "牌-2": 4, "牌-3": 5}, doc.headings)
        self.assertFalse(scan("## 牌\n## 牌\n[重名](#牌-1)").errors)
        self.assertIn("README.md:3", scan("## 牌\n## 牌\n[缺失](#牌-2)").errors[0])

    def test_chinese_fragments_and_relative_paths(self):
        pages = {"docs/接 手.md": "## 讨论、记录！\n[返回](../README.md#首页)"}
        home = '# 首页\n[跳转](docs/接%20手.md?raw=1#%E8%AE%A8%E8%AE%BA记录 "标题")'
        self.assertFalse(scan(home, pages).errors)
        errors = scan(home.replace("记录", "记录！"), pages).errors
        self.assertIn("标题锚点不存在", errors[0])

    def test_linked_heading_and_inline_code(self):
        doc = parse("## [ABC](file.md) 的 `F-1` ###")
        self.assertEqual({"abc-的-f-1": 1}, doc.headings)

    def test_quoted_urls_images_and_remote_links(self):
        body = ('[文档](https://example.com/a) [邮件](mailto:a@example.com) '
                '![图](<pics/样 例.png>) ![图](pics/demo(1).png)')
        self.assertFalse(scan(body, files=["pics/样 例.png", "pics/demo(1).png"]).errors)

    def test_bad_case_is_not_accepted_even_on_case_insensitive_volumes(self):
        report = scan("[目录](Pics)\n![图](pics/logo.png)", files=["pics/Logo.png"])
        self.assertEqual(2, len(report.errors))
        self.assertIn("大小写不符", report.errors[0])
        self.assertIn("README.md:2", report.errors[1])
        self.assertIn("pics/Logo.png", report.errors[1])

    def test_missing_or_invalid_image(self):
        self.assertFalse(scan("![图](icons/a.svg)", files=["icons/a.svg"]).errors)
        for target in ("unknown.png", "README.md", "icons", ""):
            with self.subTest(target=target):
                report = scan(f"![图]({target})", files=["icons/a.svg"])
                self.assertIn("README.md:1", report.errors[0])

    def test_moved_file_and_wrong_fragment_are_reported_at_inbound_lines(self):
        report = scan("[移动前](old.md)\n[移动后](new.md)\n[失效](new.md#old)",
                      {"new.md": "## New"})
        self.assertEqual(2, len(report.errors))
        self.assertIn("README.md:1  链接目标不存在  old.md", report.errors)
        self.assertIn("README.md:3  标题锚点不存在 new.md#old", report.errors)

    def test_unreachable_cycle(self):
        pages = {"a.md": "[下](b.md)", "b.md": "[上](a.md)"}
        self.assertEqual(2, len(scan("[首页](README.md)", pages).errors))
        self.assertFalse(scan("[入口](a.md)", pages).errors)

    def test_baseline_keeps_unreferenced_headings(self):
        current = {HOME: parse("# A")}
        report = scan("# A")
        compare(report, current, current, "base")
        self.assertFalse(report.errors)
        compare(report, current, {HOME: parse("# A\n## B"), "old.md": parse("")}, "base")
        self.assertIn("README.md:2", report.errors[0])
        self.assertIn("old.md:1", report.errors[1])


class DistributionTest(unittest.TestCase):
    def test_sync_requires_all_docs_and_images(self):
        report = scan("[入口](guide.md)", {"guide.md": "![图](a.png)"}, ["a.png"], ["guide.md", "a.png"])
        self.assertTrue(any("文档不在" in error for error in report.errors))
        self.assertTrue(any("guide.md:1" in error and "a.png" in error for error in report.errors))

    def test_local_marker_must_match_existing_development_paths(self):
        files = ["scripts/assets/tool.py"]
        marker = "> **仅源仓库**　`scripts/assets/`\n"
        links = "[工具](scripts/assets/tool.py) [目录](scripts/assets)"
        ok = scan(marker + links, files=files, exclude=files)
        self.assertFalse(ok.errors)
        self.assertEqual(2, len(ok.notes))
        for wrong in ("", "> **仅源仓库**　`artwork/`\n", "```\n" + marker + "```\n"):
            with self.subTest(wrong=wrong):
                self.assertEqual(2, len(scan(wrong + links, files=files, exclude=files).errors))
        self.assertIn("不存在", scan(marker + links).errors[0])

    def test_unmarked_and_wrong_scope_references_are_not_exempt(self):
        file = "docs/common/mchjong.md"
        note = "> **可选本机参考**　`../../references/mchjong/`\n"
        ref = "[索引](../../../../references/mchjong/Example.java)"
        ok = scan(f"[入口]({file})", {file: note + ref})
        self.assertFalse(ok.errors)
        self.assertEqual(1, len(ok.notes))
        for path, text in [(file, ref), ("docs/common/other.md", note + ref),
                           (file, note + ref.replace("Example.java", "../other/Example.java")),
                           (file, note + "!" + ref), (file, note + ref.replace(".java", ".md"))]:
            with self.subTest(path=path, text=text):
                self.assertIn("越界", scan(f"[入口]({path})", {path: text}).errors[0])

    def test_absolute_paths_and_escaped_traversal(self):
        for dest in ["/tmp/a", "file:///tmp/x", "C:/foo", "%2E%2E/outside.md"]:
            with self.subTest(dest=dest):
                self.assertIn("越界", scan(f"[x]({dest})").errors[0])


class CommandTest(unittest.TestCase):
    def test_exit_codes_and_read_only_comparison(self):
        docs = {HOME: parse("# 当前")}
        before = {HOME: parse("# 已删标题")}
        out, err = StringIO(), StringIO()
        with patch.object(check, "workspace", return_value=(docs, set(docs), set(docs))), \
                patch.object(check, "baseline", return_value=before), \
                redirect_stdout(out), redirect_stderr(err):
            self.assertEqual(0, check.main([]))
            self.assertEqual(1, check.main(["--compare", "old"]))
        self.assertIn("README.md:1", err.getvalue())
        self.assertIn("#已删标题", err.getvalue())
        self.assertEqual({HOME: parse("# 当前")}, docs)
        with patch.object(check, "workspace", side_effect=ValueError("缺少输入")), redirect_stderr(err):
            self.assertEqual(2, check.main([]))


if __name__ == "__main__":
    unittest.main()
