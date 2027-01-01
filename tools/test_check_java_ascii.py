"""Command-line tests for the Java ASCII check."""

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


SCRIPT = Path(__file__).resolve().with_name("check_java_ascii.py")


class JavaAsciiTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def run_check(self, *args, expected_exit=0):
        result = subprocess.run(
            [sys.executable, "-B", SCRIPT, *args],
            cwd=self.root,
            capture_output=True,
            text=True,
        )
        output = result.stdout + result.stderr
        self.assertEqual(result.returncode, expected_exit, output)
        return output

    def test_default_checks_core_from_any_working_directory(self):
        self.assertIn("result: PASS", self.run_check())

    def test_accepts_java_escapes_and_ignores_other_files(self):
        (self.root / "Example.java").write_bytes(b'// OK\nString s = "\\u4E2D";\n')
        (self.root / "notes.txt").write_bytes(b"\xff")
        self.assertIn("result: PASS", self.run_check("."))

    def test_reports_first_column_per_line_in_path_order_without_source(self):
        (self.root / "test").mkdir()
        (self.root / "test/B.java").write_bytes(b"class B {}\r\n// \xff\r\n")
        (self.root / "main").mkdir()
        (self.root / "main/A.java").write_bytes(
            '// example \u2192\u2192\rString s = "\u4e2d";'.encode("utf-8")
        )
        output = self.run_check(".", expected_exit=1)
        self.assertEqual(
            [line for line in output.splitlines() if ".java:" in line],
            [
                "main/A.java:1:12: non-ASCII",
                "main/A.java:2:13: non-ASCII",
                "test/B.java:2:4: non-ASCII",
            ],
        )
        self.assertNotIn("example", output)
        self.assertIn("result: FAIL", output)

    def test_detects_utf8_bom(self):
        (self.root / "Example.java").write_bytes(b"\xef\xbb\xbfclass Example {}\n")
        self.assertIn("Example.java:1:1:", self.run_check(".", expected_exit=1))

    def test_missing_or_empty_directory_cannot_pass(self):
        for directory in ("missing", "."):
            with self.subTest(directory=directory):
                self.assertIn("result: FAIL", self.run_check(directory, expected_exit=1))


if __name__ == "__main__":
    unittest.main()
