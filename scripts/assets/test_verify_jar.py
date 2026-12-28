"""使用临时最小工程验证发布检查，不依赖本机的 Gradle 产物。"""
import tempfile
import unittest
from contextlib import redirect_stdout
from io import StringIO
from pathlib import Path
from unittest.mock import patch
from zipfile import ZipFile

import verify_jar


class LanguageTest(unittest.TestCase):
    def test_numbered_reordering_and_literal_percent(self):
        verify_jar.compare_languages({"a": "%s / %s", "b": "胜率"},
                                     {"a": "%2$s / %1$s", "b": "Win %"})
        self.assertEqual([1], verify_jar.arguments("a", "%%s %1$s"))

    def test_invalid_arguments_or_keys(self):
        for text in ["%2$s", "%s %s", "%0$s", "%1$d", "%1$", ""]:
            with self.subTest(text=text), self.assertRaises(ValueError):
                verify_jar.compare_languages({"a": "%s"}, {"a": text})
        with self.assertRaises(ValueError):
            verify_jar.compare_languages({"a": "甲"}, {"b": "A"})
        with self.assertRaises(ValueError):
            verify_jar.unique_keys([("a", "1"), ("a", "2")])


class ReleaseTest(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name)
        resources = self.root / "src/main/resources"
        mock = patch.multiple(verify_jar, ROOT=self.root, RESOURCES=resources)
        mock.start()
        self.addCleanup(mock.stop)
        self.entries = {"META-INF/MANIFEST.MF": b""}
        for name in ("assets/example/lang/zh_cn.json", "assets/example/lang/en_us.json"):
            self.write(resources / name, b'{"name":"%1$s"}')
            self.entries[name] = b'{"name":"%1$s"}'
        for side in ("card_hidden", "card_back", "cards/none/shield", "cards/none/wheel"):
            name = f"assets/example/textures/gui/color_cards/{side}.png"
            self.entries[name] = bytes(16) + bytes.fromhex("0000004800000068")
            self.write(resources / name, self.entries[name])
        self.write(resources / "pack.mcmeta", b'{"name":"${mod_id}"}')
        self.entries["pack.mcmeta"] = b'{"name":"example"}'
        for project, cls in (("", "Client"), ("engine", "Rules")):
            self.write(self.root / project / f"src/main/java/{cls}.java")
            self.add_class(project, cls)
        self.add_class("", "Client$Entry")

    @staticmethod
    def write(path, data=b""):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)

    def add_class(self, project, cls):
        self.write(self.root / project / f"build/classes/java/main/{cls}.class")
        self.entries[cls + ".class"] = b""

    def check(self):
        jar = self.root / "test.jar"
        with ZipFile(jar, "w") as archive:
            for name, content in self.entries.items():
                archive.writestr(name, content)
        with redirect_stdout(StringIO()):
            verify_jar.verify(jar, {"mod_id": "example"})

    def test_isolated_verification_never_falls_back_to_default_classes(self):
        self.check()
        with self.assertRaisesRegex(ValueError, "发布包"):
            verify_jar.verify(self.root / "test.jar", {"mod_id": "example"}, output=self.root / "empty")

    def test_complete_jar_and_missing_nested_class(self):
        self.check()
        del self.entries["Client$Entry.class"]
        with self.assertRaises(ValueError):
            self.check()

    def test_unexpected_class_even_when_compiled(self):
        self.add_class("", "Probe")
        with self.assertRaises(ValueError):
            self.check()

    def test_missing_hidden_surface_in_both_jar_and_resources(self):
        name = "assets/example/textures/gui/color_cards/card_hidden.png"
        del self.entries[name]
        (self.root / "src/main/resources" / name).unlink()
        with self.assertRaisesRegex(ValueError, "card_hidden"):
            self.check()

    def test_both_shield_and_wheel_must_be_present_at_card_size(self):
        for face in ("wheel", "shield"):
            name = f"assets/example/textures/gui/color_cards/cards/none/{face}.png"
            original = self.entries.pop(name)
            path = verify_jar.RESOURCES / name
            path.unlink()
            with self.assertRaisesRegex(ValueError, face):
                self.check()
            self.entries[name] = bytes(24)
            self.write(path, self.entries[name])
            with self.assertRaisesRegex(ValueError, face):
                self.check()
            self.entries[name] = original
            self.write(path, original)

    def test_corrupt_or_extra_resource(self):
        self.entries["notes.txt"] = b""
        with self.assertRaises(ValueError):
            self.check()
        del self.entries["notes.txt"]
        self.entries["assets/example/lang/en_us.json"] = b"{}"
        with self.assertRaises(ValueError):
            self.check()

    def test_block_without_item_still_needs_a_display_name(self):
        # Jade 能指向没有物品的桌面占位格。两种语言同时漏键时，单纯比较键集合会漏报。
        block = "assets/example/blockstates/table_space.json"
        self.entries[block] = b"{}"
        self.write(verify_jar.RESOURCES / block, self.entries[block])
        with self.assertRaisesRegex(ValueError, "block.example.table_space"):
            self.check()
        for language in ("zh_cn", "en_us"):
            name = f"assets/example/lang/{language}.json"
            self.entries[name] = b'{"block.example.table_space":"Card Table"}'
            self.write(verify_jar.RESOURCES / name, self.entries[name])
        self.check()


if __name__ == "__main__":
    unittest.main()
