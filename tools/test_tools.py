#!/usr/bin/env python3
"""Regression tests for the AAC repository checks."""

import io
import json
import os
import subprocess
import sys
import tempfile
import unittest
import zipfile
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

with patch.object(sys, "dont_write_bytecode", True):
    if __package__:
        from . import cb_remap, check_all, check_i18n, check_links, native_inject, verify_cb_mapping
    else:
        import cb_remap
        import check_all
        import check_i18n
        import check_links
        import native_inject
        import verify_cb_mapping


TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
AGENT_JAR = ROOT / "modules/aac-agent/build/libs/aac-agent.jar"


class TemporaryRepoTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def write(self, path, content):
        path = self.root / path
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")
        return path


class CheckAllTests(TemporaryRepoTest):
    def test_run_gradle_uses_wrapper_and_all_module_test_tasks(self):
        wrapper_name = "gradlew.bat" if os.name == "nt" else "gradlew"
        wrapper = self.write(wrapper_name, "")
        completed = subprocess.CompletedProcess([], 0)
        output = io.StringIO()
        with (
            patch.object(check_all, "ROOT", self.root),
            patch.object(check_all.subprocess, "run", return_value=completed) as run,
            redirect_stdout(output),
        ):
            self.assertTrue(check_all.run_gradle())

        command = run.call_args.args[0]
        self.assertEqual(command[0], str(wrapper))
        self.assertEqual(command[1], "--no-daemon")
        self.assertEqual(command[2:], list(check_all.GRADLE_TEST_TASKS))
        self.assertIn("Gradle 子模块测试: PASS (exit 0)", output.getvalue())

    def test_run_gradle_reports_nonzero_exit(self):
        wrapper_name = "gradlew.bat" if os.name == "nt" else "gradlew"
        self.write(wrapper_name, "")
        output = io.StringIO()
        with (
            patch.object(check_all, "ROOT", self.root),
            patch.object(
                check_all.subprocess,
                "run",
                return_value=subprocess.CompletedProcess([], 17),
            ),
            redirect_stdout(output),
        ):
            self.assertFalse(check_all.run_gradle())

        self.assertIn("Gradle 子模块测试: FAIL (exit 17)", output.getvalue())

    def test_run_tool_tests_preserves_skipped_count_in_summary(self):
        completed = subprocess.CompletedProcess(
            [], 0, stdout="Ran 30 tests in 1.0s\n\nOK (skipped=2)\n", stderr=""
        )
        output = io.StringIO()
        with patch.object(check_all.subprocess, "run", return_value=completed), redirect_stdout(output):
            self.assertTrue(check_all.run_tool_tests())

        self.assertIn("test_tools.py: OK (skipped=2)", output.getvalue())

    def test_main_returns_one_and_marks_failed_gradle_step(self):
        output = io.StringIO()
        with (
            patch.object(sys, "argv", ["check_all.py", "--run-gradle"]),
            patch.object(check_all, "check_python_syntax", return_value=True),
            patch.object(check_all, "run_tool_tests", return_value=True),
            patch.object(check_all, "run_script", return_value=True),
            patch.object(check_all, "check_java_source", return_value=(True, 0)),
            patch.object(check_all, "run_detection_scan", return_value=None),
            patch.object(check_all, "run_gradle", return_value=False),
            redirect_stdout(output),
        ):
            self.assertEqual(check_all.main(), 1)

        summary = output.getvalue()
        self.assertIn("FAIL  Gradle 子模块测试", summary)
        self.assertIn("结果: FAIL", summary)


class I18nTests(TemporaryRepoTest):
    def test_module_ids_in_registry_order(self):
        path = self.write(
            "Modules.java",
            'String other = "ignored";\n'
            'public static List<String> ids() {\n'
            '    return Collections.unmodifiableList(Arrays.asList(\n'
            '        "zoom", "auto_run"));\n'
            '}',
        )
        self.assertEqual(check_i18n.parse_module_ids(path), ["zoom", "auto_run"])

    def test_setting_ids_ignore_comments_and_keep_line_numbers(self):
        self.write(
            "Zoom.java",
            '// Setting.bool("ignored", true);\n'
            '/* Setting.text("unused", "");\n'
            ' */ Setting.number("level", 2, 1, 5, 1);\n',
        )
        self.assertEqual(check_i18n.scan_setting_ids(self.root), {"level": ["Zoom.java:3"]})

    def check_locales(self, en, zh):
        main = Path("modules/aac-core/src/main")
        self.write(
            main / "java/dev/aac/core/modules/Modules.java",
            'public static List<String> ids() {\n'
            '    return Collections.unmodifiableList(Arrays.asList("zoom"));\n'
            '}',
        )
        lang = main / "resources/assets/aac/lang"
        self.write(lang / "en_us.json", json.dumps(en))
        self.write(lang / "zh_cn.json", json.dumps(zh))
        # main() derives the repository root from its own script path.
        output = io.StringIO()
        with patch.object(check_i18n, "__file__", self.root / "tools/check_i18n.py"):
            with redirect_stdout(output):
                status = check_i18n.main()
        return status, output.getvalue()

    def test_matching_keys_with_different_translations(self):
        status, output = self.check_locales(
            {"module.zoom.name": "Zoom", "module.zoom.desc": "Zoom in"},
            {"module.zoom.name": "缩放", "module.zoom.desc": "放大"},
        )
        self.assertEqual(status, 0, output)
        self.assertIn("result: PASS", output)

    def test_missing_and_extra_translation_keys_with_equal_totals(self):
        status, output = self.check_locales(
            {"module.zoom.name": "Zoom", "module.zoom.desc": "Zoom in"},
            {"module.zoom.name": "缩放", "obsolete": "旧键"},
        )
        self.assertEqual(status, 1, output)
        self.assertIn("missing in zh_cn: module.zoom.desc", output)
        self.assertIn("extra in zh_cn: obsolete", output)

    def test_required_module_key_missing_in_both_locales(self):
        keys = {"module.zoom.name": "Zoom"}
        status, output = self.check_locales(keys, keys)
        self.assertEqual(status, 1, output)
        self.assertIn("missing module keys in en_us: module.zoom.desc", output)

    def test_reject_non_object_locale(self):
        status, output = self.check_locales({}, [])
        self.assertEqual(status, 1, output)
        self.assertIn("zh_cn.json must contain a JSON object", output)


class LinkTests(TemporaryRepoTest):
    def check_links(self, readme, guide=""):
        self.write("README.md", readme)
        self.write("docs/guide.md", guide)
        output = io.StringIO()
        with patch.object(check_links, "ROOT", self.root), redirect_stdout(output):
            status = check_links.main()
        return status, output.getvalue().splitlines()

    def test_ignore_code_and_resume_checking_real_links(self):
        status, lines = self.check_links(
            "```markdown\n[example](fenced.md)\n```\n"
            "`[example](inline.md)` [guide](docs/guide.md)"
        )
        self.assertEqual(status, 0, lines)
        self.assertIn("链接总数: 1", lines)

    def test_skip_external_links_and_local_anchors(self):
        status, lines = self.check_links(
            "[web](http://example.org) [secure](https://example.org) "
            "[mail](mailto:test@example.org) [section](#intro)"
        )
        self.assertEqual(status, 0, lines)
        self.assertIn("链接总数: 0", lines)

    def test_image_path_with_spaces_and_title(self):
        self.write("docs/images/sample image.svg", "<svg/>")
        status, lines = self.check_links("", '![sample](<images/sample image.svg> "title")')
        self.assertEqual(status, 0, lines)
        self.assertIn("链接总数: 1", lines)

    def test_relative_paths_and_missing_target_location(self):
        status, lines = self.check_links(
            "[guide](docs/guide.md#intro)",
            "[home](../README.md)\n[broken](missing.md#details)",
        )
        self.assertEqual(status, 1, lines)
        self.assertIn("docs/guide.md:2 -> missing.md#details", lines)
        self.assertIn("链接总数: 3", lines)
        self.assertIn("缺失链接: 1", lines)


class CbRemapTests(unittest.TestCase):
    @staticmethod
    def make_class(desc):
        method = {"name": "m", "desc": desc, "code_size": 4}
        return {"access": 0, "fields": [], "methods": [method]}

    def test_resolve_pair_uses_known_descriptors_and_returns_runner_up(self):
        old = {"A": self.make_class("([LB;)V")}
        new = {
            "Z": self.make_class("([LOther;)V"),
            "W": {"access": 0, "fields": [], "methods": []},
            "X": self.make_class("([LY;)V"),
        }
        pairs = {"B": "Y"}
        expected = cb_remap.score(old["A"], new["X"], pairs)
        runner_up = cb_remap.score(old["A"], new["Z"], pairs)
        name, best, second = cb_remap.resolve_pair("A", old, new, pairs)
        self.assertEqual((name, best, second), ("X", expected, runner_up))
        self.assertGreater(best, second)
        self.assertEqual(pairs, {"B": "Y", "A": "X"})

    def test_resolve_pair_translates_only_old_descriptors(self):
        old = {"A": self.make_class("([LB;)V")}
        for pairs, other in [({"B": "Y"}, "B"), ({"B": "Y", "Y": "Q"}, "Q")]:
            with self.subTest(pairs=pairs, other=other):
                new = {"X": self.make_class("([LY;)V"), "Z": self.make_class(f"([L{other};)V")}
                name, best, second = cb_remap.resolve_pair("A", old, new, pairs)
                self.assertEqual(name, "X")
                self.assertGreater(best, second)

    def test_resolve_pair_single_candidate(self):
        cls = self.make_class("()V")
        result = cb_remap.resolve_pair("A", {"A": cls}, {"X": cls}, {})
        self.assertEqual(result, ("X", cb_remap.score(cls, cls, {}), 0))

    def test_resolve_pair_tied_scores(self):
        cls = self.make_class("()V")
        name, best, second = cb_remap.resolve_pair("A", {"A": cls}, {"X": cls, "Y": cls}, {})
        self.assertEqual(name, "Y")
        self.assertEqual(best, second)

    def test_resolve_pair_skips_known_or_missing_classes(self):
        old = {"A": self.make_class("()V")}
        new = {"X": self.make_class("()V")}
        for name, candidates, pairs in [("A", new, {"A": "Y"}), ("B", new, {}), ("A", {}, {})]:
            with self.subTest(name=name, candidates=candidates, pairs=pairs):
                before = pairs.copy()
                self.assertEqual(cb_remap.resolve_pair(name, old, candidates, pairs), (None, 0, 0))
                self.assertEqual(pairs, before)

    def test_expected_pairs_are_unique(self):
        path = ROOT / "mapping/1.8.9/cb_remap.tsv"
        pairs = list(cb_remap.read_expected_pairs(path))
        self.assertTrue(pairs)
        self.assertEqual(len({old for old, new in pairs}), len(pairs))
        self.assertEqual(len({new for old, new in pairs}), len(pairs))
        for old, new in pairs:
            self.assertEqual(cb_remap.KNOWN_PAIRS[old], new)

    def test_source_literals_requires_quoted_eight_character_il_literal(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "Source.java"
            path.write_text(
                'String a = "IlIlIlIl"; String b = "IlIlIl"; '
                'String c = IlIlIlIl; String d = "IIIIllll";',
                encoding="utf-8",
            )
            self.assertEqual(
                cb_remap.source_literals([str(path)]),
                {"IlIlIlIl", "IIIIllll"},
            )

    def test_class_literal_report_excludes_confirmed_and_ranks_top_three(self):
        known = next(iter(cb_remap.KNOWN_PAIRS))
        old = {
            "A": self.make_class("([LB;)V"),
            known: self.make_class("()V"),
        }
        new = {
            "X": self.make_class("([LY;)V"),
            "Z": self.make_class("([LOther;)V"),
            "W": {"access": 0, "fields": [], "methods": []},
        }
        rows = cb_remap.build_class_literal_report(
            old, new, {"B": "Y"}, {"A", "IlIlIlIl", known},
            {"IlIlIlIl": ["Source.java:1"]},
        )
        classes = [row for row in rows if row["role"] == "class"]
        self.assertEqual(len(classes), 1)
        self.assertEqual(classes[0]["old_owner"], "A")
        self.assertEqual(classes[0]["new_owner"], "X")
        self.assertEqual(classes[0]["confidence"], "high")
        self.assertIn("X:", classes[0]["evidence"])
        self.assertIn("Z:", classes[0]["evidence"])
        self.assertIn("W:", classes[0]["evidence"])
        members = [row for row in rows if row["role"] == "member-literal"]
        self.assertEqual(len(members), 1)
        self.assertIn("Source.java:1", members[0]["evidence"])

    def test_class_literal_report_marks_no_candidates_missing(self):
        rows = cb_remap.build_class_literal_report(
            {"A": self.make_class("()V")}, {}, {}, {"A"}, {}
        )
        self.assertEqual(rows[0]["confidence"], "missing")
        self.assertIn("no new class candidates", rows[0]["evidence"])


class ToolCliTests(unittest.TestCase):
    def run_tool(self, script, *args, expected_exit=0):
        result = subprocess.run(
            [sys.executable, "-B", TOOLS / script, *args],
            cwd=ROOT,
            env={**os.environ, "PYTHONIOENCODING": "utf-8"},
            capture_output=True,
            encoding="utf-8",
        )
        self.assertEqual(result.returncode, expected_exit, result.stdout + result.stderr)
        return result.stdout

    def test_repository_docs_pass(self):
        self.assertIn("result: PASS", self.run_tool("check_docs.py"))

    def test_repository_links_pass(self):
        self.assertIn("缺失链接: 0", self.run_tool("check_links.py"))

    def test_five_repository_profiles_pass(self):
        # The CLI prints Chinese even when the parent requests ASCII output.
        with patch.dict(os.environ, PYTHONIOENCODING="ascii"):
            lines = self.run_tool("verify_profiles.py").splitlines()
        profiles = sorted((ROOT / "config/profiles").glob("*.json"))
        self.assertEqual(len(profiles), 5)
        for profile in profiles:
            self.assertIn(f"{profile.name}：通过", lines)
        self.assertIn("汇总：5 个档案全部通过", lines)

    @unittest.skipUnless((TOOLS / "scan_detection.py").is_file(), "scan_detection.py absent")
    def test_scan_detection_json(self):
        with tempfile.TemporaryDirectory() as temp:
            jar = Path(temp) / "sample.jar"
            with zipfile.ZipFile(jar, "w") as archive:
                archive.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\n\r\n")
            report = json.loads(self.run_tool("scan_detection.py", "--jar", jar, "--json"))
            self.assertEqual(report["jar_entries"], 1)
            self.assertEqual(report["total"], len(report["findings"]))

    def test_scan_detection_help(self):
        self.assertIn("--strict", self.run_tool("scan_detection.py", "--help"))

    def test_scan_detection_agent_json(self):
        if not AGENT_JAR.is_file():
            self.skipTest("aac-agent.jar absent")
        report = json.loads(self.run_tool("scan_detection.py", "--json"))
        self.assertEqual(Path(report["jar"]), AGENT_JAR)
        self.assertIsInstance(report["findings"], list)
        self.assertEqual(report["total"], len(report["findings"]))
        property_keys = [
            row["value"] for row in report["findings"] if row["category"] == "property keys"
        ]
        self.assertEqual(report["counts"]["property keys"], len(property_keys))
        self.assertEqual(report["needs_processing"], len(property_keys))
        for key in property_keys:
            self.assertTrue(key.startswith("aac."), key)

    def test_scan_detection_strict_agent_exit(self):
        if not AGENT_JAR.is_file():
            self.skipTest("aac-agent.jar absent")
        report = json.loads(self.run_tool("scan_detection.py", "--json"))
        count = report["counts"]["property keys"]
        output = self.run_tool("scan_detection.py", "--strict", expected_exit=1 if count else 0)
        self.assertIn(f"property keys ({count}):", output)

    def test_verify_cb_mapping_table(self):
        output = self.run_tool("verify_cb_mapping.py")
        self.assertIn("PASS", output)

    def test_native_inject_module_paths(self):
        self.assertTrue(native_inject.DLL_SRC.is_file())
        self.assertTrue(native_inject.EXE_SRC.is_file())
        self.assertTrue(native_inject.GUI_SRC.is_file())
        self.assertTrue(native_inject.USAGE_SRC.is_file())
        self.assertFalse(native_inject.pid_exists(0))
        self.assertIn("aac", str(native_inject.DEFAULT_JAR).lower())

    def test_cb_mapping_table_rows_are_well_formed(self):
        rows = verify_cb_mapping.read_tsv(str(ROOT / "mapping/1.8.9/cb_2026_12_3.tsv"))
        self.assertGreater(len(rows), 50)
        by_role = {r["role"]: r for r in rows}
        self.assertEqual(by_role["Minecraft"]["new_name"], "IllllIIIIIlIllllIIIlIlIll")
        self.assertEqual(by_role["runTick"]["old_name"], "IlIIlIllIlIIIlIlIlllllIlI")
        for row in rows:
            self.assertTrue(row["old_name"])
            self.assertTrue(row["new_name"])

    def test_scan_detection_strict_distinguishes_property_keys(self):
        with tempfile.TemporaryDirectory() as temp:
            jar = Path(temp) / "sample.jar"
            for marker, expected_exit in [("aac.unknown", 0), ("aac.home", 1)]:
                with self.subTest(marker=marker):
                    with zipfile.ZipFile(jar, "w") as archive:
                        archive.writestr("Example.class", marker)
                    self.run_tool(
                        "scan_detection.py", "--jar", jar, "--strict", expected_exit=expected_exit
                    )


if __name__ == "__main__":
    unittest.main()
