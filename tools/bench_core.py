#!/usr/bin/env python3
"""Compile and run the standalone AAC core microbenchmarks."""

from __future__ import annotations

import argparse
import datetime as dt
import json
import os
import platform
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


def java_environment(java: str) -> str:
    result = subprocess.run([java, "-version"], capture_output=True, text=True)
    version = (result.stderr or result.stdout).splitlines()
    return version[0] if version else "unknown"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("legacy_iterations", nargs="?", type=int,
                        help="module tick measurement operations (legacy positional form)")
    parser.add_argument("--iterations", type=int,
                        help="module tick measurement operations (default: 20000)")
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
    iterations = 20000 if iterations is None else iterations
    if iterations <= 0:
        parser.error("iterations must be positive")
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
        result = subprocess.run([args.java, "-cp", runtime_cp, "dev.aac.bench.Benchmark",
                                 str(iterations)], cwd=ROOT, capture_output=True, text=True)
    if result.returncode:
        sys.stderr.write(result.stderr)
        sys.stderr.write(result.stdout)
        return result.returncode

    try:
        metrics = [json.loads(line) for line in result.stdout.splitlines() if line.strip()]
    except json.JSONDecodeError as exc:
        print("Benchmark emitted invalid JSON: " + str(exc), file=sys.stderr)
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
