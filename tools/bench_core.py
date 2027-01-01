#!/usr/bin/env python3
"""Compile and run the standalone AAC core microbenchmarks."""

from __future__ import annotations

import argparse
import datetime as dt
import json
import os
import platform
import statistics
import subprocess
import sys
import tempfile
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
CLASSES = [
    ROOT / "modules/aac-core/build/classes/java/main",
    ROOT / "modules/aac-api/build/classes/java/main",
    ROOT / "modules/aac-core/build/resources/main",
]
SOURCE = ROOT / "tools/bench/Benchmark.java"


def summarize_metrics(sample_sets: list[list[dict]]) -> list[dict]:
    """Return one median-based metric record for each benchmark metric."""
    if not sample_sets:
        raise ValueError("benchmark produced no samples")

    first = sample_sets[0]
    if not first:
        raise ValueError("benchmark produced no metrics")

    summaries = []
    for metric in first:
        name = metric.get("name")
        if not isinstance(name, str) or not name:
            raise ValueError("benchmark metric has no valid name")
        values = []
        checksum = metric.get("checksum")
        ops = metric.get("ops")
        for sample in sample_sets:
            matches = [item for item in sample if item.get("name") == name]
            if len(matches) != 1:
                raise ValueError("metric " + name + " is missing or duplicated")
            current = matches[0]
            if current.get("ops") != ops:
                raise ValueError("metric " + name + " changed its operation count")
            if current.get("checksum") != checksum:
                raise ValueError("metric " + name + " changed its checksum")
            value = current.get("nsPerOp")
            if not isinstance(value, (int, float)):
                raise ValueError("metric " + name + " has no numeric nsPerOp")
            values.append(float(value))

        ordered = sorted(values)
        median = float(statistics.median(ordered))
        minimum = ordered[0]
        maximum = ordered[-1]
        spread = ((maximum - minimum) / median * 100.0) if median else 0.0
        summaries.append({
            "name": name,
            "ops": ops,
            "samples": len(values),
            "nsPerOp": median,
            "medianNsPerOp": median,
            "minNsPerOp": minimum,
            "maxNsPerOp": maximum,
            "spreadPercent": spread,
            "msPerOp": median / 1000000.0,
            "checksum": checksum,
            "sampleNsPerOp": values,
        })

    expected_names = {metric.get("name") for metric in first}
    for sample in sample_sets[1:]:
        actual_names = {metric.get("name") for metric in sample}
        if actual_names != expected_names:
            raise ValueError("benchmark samples produced different metric sets")
    return summaries


def java_environment(java: str) -> str:
    result = subprocess.run([java, "-version"], capture_output=True, text=True)
    version = (result.stderr or result.stdout).splitlines()
    return version[0] if version else "unknown"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("legacy_iterations", nargs="?", type=int,
                        help="module tick measurement operations (legacy positional form)")
    parser.add_argument("--iterations", type=int,
                        help="module tick measurement operations (default: 200000)")
    parser.add_argument("--samples", type=int, default=5,
                        help="independent JVM samples per metric (default: 5)")
    parser.add_argument("--output", type=Path, help="save timestamped JSON results to FILE")
    parser.add_argument("--baseline", type=Path, help="compare results with a prior JSON FILE")
    parser.add_argument("--threshold", type=float, default=20.0,
                        help="regression warning/failure threshold in percent (default: 20)")
    parser.add_argument("--gradle", action="store_true",
                        help="run :aac-core:classes :aac-api:classes before compiling")
    parser.add_argument("--java", default="java", help="java executable")
    parser.add_argument("--javac", default="javac", help="javac executable")
    args = parser.parse_args()
    if args.legacy_iterations is not None and args.iterations is not None:
        parser.error("use either the positional iteration count or --iterations, not both")
    iterations = args.iterations if args.iterations is not None else args.legacy_iterations
    iterations = 200000 if iterations is None else iterations
    if iterations <= 0:
        parser.error("iterations must be positive")
    if args.samples <= 0:
        parser.error("samples must be positive")
    if args.threshold < 0:
        parser.error("threshold must not be negative")

    if args.gradle:
        wrapper = ROOT / ("gradlew.bat" if sys.platform == "win32" else "gradlew")
        if not wrapper.is_file():
            print("Gradle wrapper not found: " + str(wrapper), file=sys.stderr)
            return 1
        result = subprocess.run([str(wrapper), ":aac-core:classes", ":aac-api:classes"], cwd=ROOT)
        if result.returncode:
            return result.returncode

    missing = [path for path in CLASSES if not path.is_dir()]
    if missing:
        print("AAC class output is missing. Run gradle :aac-core:classes :aac-api:classes first, "
              "or pass --gradle.", file=sys.stderr)
        for path in missing:
            print("  " + str(path), file=sys.stderr)
        return 2

    classpath = os.pathsep.join(str(path) for path in CLASSES)
    with tempfile.TemporaryDirectory(prefix="aac-bench-") as temp_dir:
        output_dir = Path(temp_dir)
        compile_cmd = [args.javac, "-source", "8", "-target", "8", "-Xlint:-options",
                       "-encoding", "UTF-8", "-cp", classpath, "-d", str(output_dir), str(SOURCE)]
        result = subprocess.run(compile_cmd, cwd=ROOT)
        if result.returncode:
            return result.returncode

        runtime_cp = os.pathsep.join([str(output_dir), classpath])
        benchmark_cmd = [args.java, "-cp", runtime_cp, "dev.aac.bench.Benchmark",
                         str(iterations)]
        sample_sets = []
        for sample_number in range(args.samples):
            result = subprocess.run(benchmark_cmd, cwd=ROOT, capture_output=True, text=True)
            if result.returncode:
                sys.stderr.write(result.stderr)
                sys.stderr.write(result.stdout)
                return result.returncode
            try:
                sample = [json.loads(line) for line in result.stdout.splitlines() if line.strip()]
            except json.JSONDecodeError as exc:
                print("Benchmark sample " + str(sample_number + 1)
                      + " emitted invalid JSON: " + str(exc), file=sys.stderr)
                return 1
            sample_sets.append(sample)
        try:
            metrics = summarize_metrics(sample_sets)
        except ValueError as exc:
            print("Could not summarize benchmark samples: " + str(exc), file=sys.stderr)
            return 1
    for metric in metrics:
        print(json.dumps(metric, separators=(",", ":")))

    record = {
        "timestamp": dt.datetime.now(dt.timezone.utc).isoformat(),
        "environment": {
            "platform": platform.platform(),
            "machine": platform.machine(),
            "processor": platform.processor(),
            "python": platform.python_version(),
            "java": java_environment(args.java),
        },
        "iterations": iterations,
        "samples": args.samples,
        "metrics": metrics,
    }
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(record, indent=2) + "\n", encoding="utf-8")

    if args.baseline:
        try:
            baseline = json.loads(args.baseline.read_text(encoding="utf-8"))
            previous = {metric["name"]: metric for metric in baseline["metrics"]}
            comparisons = []
            regressed = False
            for metric in metrics:
                old = previous[metric["name"]]["nsPerOp"]
                change = ((metric["nsPerOp"] - old) / old * 100.0) if old else None
                degraded = change is not None and change > args.threshold
                regressed = regressed or degraded
                comparisons.append({"name": metric["name"], "baselineNsPerOp": old,
                                    "currentNsPerOp": metric["nsPerOp"],
                                    "changePercent": change,
                                    "regressed": degraded})
        except (OSError, ValueError, KeyError, TypeError) as exc:
            print("Could not read/compare baseline: " + str(exc), file=sys.stderr)
            return 2
        for comparison in comparisons:
            print(json.dumps({"comparison": comparison}, separators=(",", ":")))
        if regressed:
            print("WARNING: one or more metrics regressed by more than "
                  + str(args.threshold) + "%", file=sys.stderr)
            return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
