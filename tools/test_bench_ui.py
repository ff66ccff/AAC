"""Regression tests for the standalone headless UI benchmark."""

import copy
import io
import json
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path
from unittest.mock import patch

if __package__:
    from . import bench_ui
else:
    import bench_ui


class SampleTests(unittest.TestCase):
    def test_per_operation_medians_ranges_and_relative_mad(self):
        rows = [(20, 40, 7), (24, 20, 7), (200, 60, 7)]
        self.assertEqual(bench_ui.summarize(rows, 2, 3), {
            "checksum": 7, "nsPerOp": 12, "minNsPerOp": 10, "maxNsPerOp": 100,
            "madPercent": 16.667, "bytesPerOp": 20, "minBytesPerOp": 10, "maxBytesPerOp": 30,
        })

    def test_missing_counter_does_not_report_zero(self):
        result = bench_ui.summarize([(10, 0, 1), (12, -1, 1)], 2, 2)
        for key in ("bytesPerOp", "minBytesPerOp", "maxBytesPerOp"):
            self.assertIsNone(result[key])

    def test_invalid_rounds_are_rejected(self):
        for rows in ([(1, 0, 7)], [(1, 0, 7), (1, 0, 8)], [(0, 0, 7), (1, 0, 7)]):
            with self.subTest(rows=rows), self.assertRaises(ValueError):
                bench_ui.summarize(rows, 1, 2)


class ComparisonTests(unittest.TestCase):
    def setUp(self):
        self.baseline = {
            "format": bench_ui.FORMAT, "environment": {}, "config": {"opsPerSample": 1},
            "thresholds": {"timePercent": 10, "allocationPercent": 20, "allocationFloorBytes": 8},
            "metrics": {"ui.frame": {"checksum": 9, "nsPerOp": 100, "bytesPerOp": 200}},
        }
        self.current = copy.deepcopy(self.baseline)
        self.frame = self.current["metrics"]["ui.frame"]

    def test_only_strict_increases_beyond_saved_limits_warn(self):
        for ns, size, warning in [(110, 240, ""), (50, 0, ""), (111, 0, "ns/op"), (50, 241, "B/op")]:
            with self.subTest(ns=ns, size=size), redirect_stderr(io.StringIO()) as err:
                self.frame.update(nsPerOp=ns, bytesPerOp=size)
                self.assertEqual(bench_ui.compare(self.current, self.baseline), bool(warning))
                if warning:
                    self.assertIn(warning, err.getvalue())
                else:
                    self.assertEqual(err.getvalue(), "")

    def test_zero_allocation_baseline_uses_absolute_floor(self):
        self.baseline["metrics"]["ui.frame"]["bytesPerOp"] = 0
        with redirect_stderr(io.StringIO()):
            self.frame["bytesPerOp"] = 8
            self.assertFalse(bench_ui.compare(self.current, self.baseline))
            self.frame["bytesPerOp"] = 9
            self.assertTrue(bench_ui.compare(self.current, self.baseline))

    def test_unavailable_counter_does_not_hide_time_regression(self):
        self.frame.update(nsPerOp=120, bytesPerOp=None)
        with redirect_stderr(io.StringIO()) as err:
            self.assertTrue(bench_ui.compare(self.current, self.baseline))
        self.assertIn("unavailable", err.getvalue())
        self.assertIn("ns/op", err.getvalue())

    def test_incompatible_or_invalid_baselines_fail(self):
        for key, value in (("format", "other"), ("config", {}), ("metrics", {})):
            with self.subTest(key=key), self.assertRaises(ValueError):
                bench_ui.compare(self.current, {**self.baseline, key: value})
        for key, value in (("checksum", 8), ("nsPerOp", 0), ("bytesPerOp", -1)):
            old = copy.deepcopy(self.baseline)
            old["metrics"]["ui.frame"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                bench_ui.compare(self.current, old)
        self.baseline["thresholds"]["timePercent"] = float("nan")
        with self.assertRaises(ValueError):
            bench_ui.compare(self.current, self.baseline)

    def test_cli_guards_input_then_writes_regressed_report_separately(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(
            bench_ui, "benchmark", return_value=self.current
        ) as run, redirect_stderr(io.StringIO()), redirect_stdout(io.StringIO()):
            old = Path(tmp) / "old.json"
            new = Path(tmp) / "new.json"
            old.write_text(json.dumps(self.baseline), encoding="utf-8")
            for args in (["--output", str(old)], ["--iterations", "0"], ["--samples", "-1"]):
                with self.assertRaises(SystemExit) as error:
                    bench_ui.main(["--baseline", str(old), *args])
                self.assertEqual(error.exception.code, 2)
            run.assert_not_called()
            self.frame["nsPerOp"] = 120
            self.current["thresholds"] = bench_ui.THRESHOLDS.copy()
            self.assertEqual(bench_ui.main(["--baseline", str(old), "--output", str(new)]), 1)
            saved = json.loads(new.read_text(encoding="utf-8"))
            self.assertEqual(saved["thresholds"], self.baseline["thresholds"])
            self.assertEqual(saved["metrics"], self.current["metrics"])
            self.assertEqual(json.loads(old.read_text(encoding="utf-8")), self.baseline)


class HeadlessTests(unittest.TestCase):
    def test_checked_in_baseline_is_comparable(self):
        path = bench_ui.ROOT / "tools/bench/ui-baseline.json"
        baseline = json.loads(path.read_text(encoding="utf-8"))
        self.assertFalse(bench_ui.compare(baseline, baseline))
        self.assertEqual(len(baseline["metrics"]), 6)
        for metric in baseline["metrics"].values():
            self.assertLessEqual(metric["minNsPerOp"], metric["nsPerOp"])
            self.assertLessEqual(metric["nsPerOp"], metric["maxNsPerOp"])

    def test_real_jvm_across_scroll_cycle(self):
        # A partial second cycle leaves the scroll position nonzero at each round boundary.
        report = bench_ui.benchmark(65, 1, 3)
        self.assertIn("-Djava.awt.headless=true", report["environment"]["javaFlags"])
        checksums = {name: m["checksum"] for name, m in report["metrics"].items()}
        self.assertEqual(checksums, {
            "clickgui.list_scroll": -12629208,
            "hud.layout": -630827148,
            "hud.measure_truncate": -1906445045,
            "render.project_2d": -665171724,
            "render.rect_batch": -1518771200,
            "ui.frame": -438877029,
        })
        for metric in report["metrics"].values():
            self.assertGreater(metric["nsPerOp"], 0)
            if metric["bytesPerOp"] is not None:
                self.assertGreaterEqual(metric["bytesPerOp"], 0)


if __name__ == "__main__":
    unittest.main()
