#!/usr/bin/env python3
"""Tests for the golden-file quality gate checker."""

import hashlib
import io
import json
import sys
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import check_gates


class CheckGatesTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.golden = self.root / "golden"
        self.golden.mkdir()
        self.baseline = self.root / "baseline.json"

    def write_baseline(self, value):
        self.baseline.write_text(json.dumps(value), encoding="utf-8")

    def run_check(self, *extra_args):
        output = io.StringIO()
        errors = io.StringIO()
        with redirect_stdout(output), redirect_stderr(errors):
            status = check_gates.main(
                [
                    "--golden-dir",
                    str(self.golden),
                    "--baseline",
                    str(self.baseline),
                    *extra_args,
                ]
            )
        return status, output.getvalue(), errors.getvalue()

    def test_passes_hash_size_and_numeric_thresholds(self):
        payload = b"golden payload"
        artifact = self.golden / "artifact.bin"
        artifact.write_bytes(payload)
        metrics = self.golden / "metrics.json"
        metrics.write_text(
            json.dumps({"metrics": {"latency_ms": 12.5, "score": 0.98}}),
            encoding="utf-8",
        )
        self.write_baseline(
            {
                "files": {
                    "artifact.bin": {
                        "sha256": hashlib.sha256(payload).hexdigest(),
                        "size": len(payload),
                    },
                    "metrics.json": {
                        "metrics": {
                            "metrics.latency_ms": {"max": 15},
                            "metrics.score": {"min": 0.95, "max": 1},
                        }
                    },
                }
            }
        )

        status, output, errors = self.run_check()

        self.assertEqual(status, 0, errors + output)
        self.assertIn("result: PASS", output)
        self.assertIn("2 file(s)", output)

    def test_reports_hash_size_and_threshold_failures(self):
        artifact = self.golden / "artifact.bin"
        artifact.write_bytes(b"changed")
        metrics = self.golden / "metrics.json"
        metrics.write_text(json.dumps({"latency_ms": 42}), encoding="utf-8")
        self.write_baseline(
            {
                "files": {
                    "artifact.bin": {"sha256": "0" * 64, "size": 99},
                    "metrics.json": {"metrics": {"latency_ms": {"max": 10}}},
                }
            }
        )

        status, output, errors = self.run_check()

        self.assertEqual(status, 1, errors + output)
        self.assertIn("HASH artifact.bin", output)
        self.assertIn("SIZE artifact.bin", output)
        self.assertIn("LIMIT metrics.json", output)
        self.assertIn("result: FAIL", output)

    def test_warn_only_reports_failures_and_returns_success(self):
        artifact = self.golden / "artifact.bin"
        artifact.write_bytes(b"actual")
        self.write_baseline(
            {"files": {"artifact.bin": {"sha256": "f" * 64, "size": 999}}}
        )

        status, output, errors = self.run_check("--warn-only")

        self.assertEqual(status, 0, errors + output)
        self.assertIn("WARN HASH artifact.bin", output)
        self.assertIn("WARN SIZE artifact.bin", output)
        self.assertIn("warn-only", output)

    def test_reports_missing_file_as_gate_failure(self):
        self.write_baseline({"files": {"missing.bin": {"size": 1}}})

        status, output, errors = self.run_check()

        self.assertEqual(status, 1, errors + output)
        self.assertIn("MISSING missing.bin", output)
        self.assertIn("result: FAIL", output)

    def test_reports_corrupt_json_as_gate_failure(self):
        metrics = self.golden / "metrics.json"
        metrics.write_text('{"latency_ms":', encoding="utf-8")
        self.write_baseline(
            {"files": {"metrics.json": {"metrics": {"latency_ms": {"max": 10}}}}}
        )

        status, output, errors = self.run_check()

        self.assertEqual(status, 1, errors + output)
        self.assertIn("CORRUPT metrics.json", output)
        self.assertIn("invalid JSON", output)

    def test_invalid_baseline_json_is_configuration_error(self):
        self.baseline.write_text('{"files":', encoding="utf-8")

        status, output, errors = self.run_check()

        self.assertEqual(status, 2, errors + output)
        self.assertIn("CONFIG ERROR", output)
        self.assertIn("invalid JSON", output)


if __name__ == "__main__":
    unittest.main()
