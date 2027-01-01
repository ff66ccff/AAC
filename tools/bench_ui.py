#!/usr/bin/env python3
"""Run the headless UI frame benchmark and optionally check a saved baseline."""

from __future__ import annotations

import argparse
import json
import math
import os
import platform
import subprocess
import sys
import tempfile
from datetime import datetime, timezone
from pathlib import Path
from statistics import median


ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "tools/bench/UiBenchmark.java"
JAVA_FLAGS = ["-Djava.awt.headless=true", "-Xms256m", "-Xmx256m"]
THRESHOLDS = {"timePercent": 25, "allocationPercent": 15, "allocationFloorBytes": 16}
FORMAT = "ui-frame-v1"


def run_java(ops: int, warmup: int, samples: int) -> str:
    sources = os.pathsep.join(str(ROOT / f"modules/aac-{m}/src/main/java") for m in ("core", "api"))
    with tempfile.TemporaryDirectory(prefix="bench-ui-", dir=ROOT) as out:
        subprocess.run(
            ["javac", "--release", "8", "-Xlint:-options", "-proc:none", "-encoding", "UTF-8",
             "-sourcepath", sources, "-cp", out, "-d", out, str(SOURCE)],
            check=True,
        )
        return subprocess.run(
            ["java", *JAVA_FLAGS, "-cp", out, "UiBenchmark", str(ops), str(warmup), str(samples)],
            stdout=subprocess.PIPE, text=True, check=True,
        ).stdout


def cpu_name() -> str:
    if sys.platform == "win32":
        import winreg
        try:
            with winreg.OpenKey(winreg.HKEY_LOCAL_MACHINE,
                                r"HARDWARE\DESCRIPTION\System\CentralProcessor\0") as cpu:
                return winreg.QueryValueEx(cpu, "ProcessorNameString")[0].strip()
        except OSError:
            pass
    return platform.processor() or platform.machine()


def summarize(rows: list[tuple[int, int, int]], ops: int, samples: int) -> dict:
    if len(rows) != samples or len({checksum for _, _, checksum in rows}) != 1:
        raise ValueError("missing samples or inconsistent checksums")
    times = [elapsed / ops for elapsed, _, _ in rows]
    if min(times) <= 0:
        raise ValueError("invalid duration; increase --iterations")
    center = median(times)
    mad = median(abs(t - center) for t in times)
    allocations = [size / ops for _, size, _ in rows if size >= 0]
    measured = len(allocations) == samples
    return {
        "checksum": rows[0][2],
        "nsPerOp": round(center, 3),
        "minNsPerOp": round(min(times), 3),
        "maxNsPerOp": round(max(times), 3),
        "madPercent": round(100 * mad / center, 3),
        "bytesPerOp": round(median(allocations), 3) if measured else None,
        "minBytesPerOp": round(min(allocations), 3) if measured else None,
        "maxBytesPerOp": round(max(allocations), 3) if measured else None,
    }


def benchmark(ops: int, warmup: int, samples: int) -> dict:
    header, *lines = run_java(ops, warmup, samples).splitlines()
    runtime, vm = header.split("\t")
    groups = {}
    for line in lines:
        name, elapsed, size, checksum = line.split("\t")
        groups.setdefault(name, []).append((int(elapsed), int(size), int(checksum)))
    if not groups:
        raise ValueError("no benchmark results")
    return {
        "format": FORMAT,
        "recordedUtc": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "environment": {
            "os": platform.system(), "osVersion": platform.version(),
            "arch": platform.machine(), "cpu": cpu_name(), "python": platform.python_version(),
            "javaRuntime": runtime, "vm": vm, "javaFlags": JAVA_FLAGS,
            "allocationSource": "ThreadMXBean.getThreadAllocatedBytes (current thread)",
        },
        "config": {"opsPerSample": ops, "warmupRounds": warmup, "samples": samples},
        "thresholds": THRESHOLDS.copy(),
        "metrics": {name: summarize(rows, ops, samples) for name, rows in groups.items()},
    }


def nonnegative(value: float) -> float:
    if type(value) not in (float, int) or not math.isfinite(value) or value < 0:
        raise ValueError("expected a finite nonnegative number in baseline")
    return value


def compare(current: dict, baseline: dict) -> bool:
    """Report one-sided regressions. Missing allocation counters never imply zero."""
    if baseline["format"] != FORMAT or baseline["config"] != current["config"]:
        raise ValueError("incompatible baseline format or sampling configuration")
    old = baseline["metrics"]
    if not isinstance(old, dict) or old.keys() != current["metrics"].keys():
        raise ValueError("workloads differ from baseline")
    if baseline["environment"] != current["environment"]:
        print("WARNING: benchmark environments differ", file=sys.stderr)
    limits = {key: nonnegative(baseline["thresholds"][key]) for key in THRESHOLDS}
    regressed = False
    for name, metric in current["metrics"].items():
        reference = old[name]
        if reference["checksum"] != metric["checksum"]:
            raise ValueError(f"{name}: checksum differs from baseline")
        previous = nonnegative(reference["nsPerOp"])
        if previous == 0:
            raise ValueError(f"{name}: baseline time must be positive")
        elapsed = metric["nsPerOp"]
        if elapsed > previous + previous * limits["timePercent"] / 100:
            print(f"WARNING: {name} {previous} -> {elapsed} ns/op", file=sys.stderr)
            regressed = True
        size, prior_size = metric["bytesPerOp"], reference["bytesPerOp"]
        if size is None or prior_size is None:
            print(f"WARNING: {name} allocation comparison unavailable", file=sys.stderr)
            continue
        delta = max(limits["allocationFloorBytes"],
                    nonnegative(prior_size) * limits["allocationPercent"] / 100)
        if size > prior_size + delta:
            print(f"WARNING: {name} {prior_size} -> {size} B/op", file=sys.stderr)
            regressed = True
    return regressed


def positive_int(raw: str) -> int:
    value = int(raw)
    if not 1 <= value <= 2**31 - 1:
        raise argparse.ArgumentTypeError("expected a positive Java int")
    return value


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--iterations", type=positive_int, default=8192, help="operations per round")
    parser.add_argument("--warmup", type=positive_int, default=6, help="untimed rounds per workload")
    parser.add_argument("--samples", type=positive_int, default=9, help="measured rounds per workload")
    parser.add_argument("--output", type=Path, help="write the complete JSON report")
    parser.add_argument("--baseline", type=Path, help="compare using this report's thresholds")
    args = parser.parse_args(argv)
    try:
        if args.baseline and args.output and args.output.exists() and args.output.samefile(args.baseline):
            parser.error("--output must not overwrite --baseline")
        if args.baseline:
            baseline = json.loads(args.baseline.read_text(encoding="utf-8"))
        report = benchmark(args.iterations, args.warmup, args.samples)
        for name, metric in report["metrics"].items():
            print(json.dumps({"name": name, **metric}))
        if args.baseline:
            regressed = compare(report, baseline)
            report["thresholds"] = {key: baseline["thresholds"][key] for key in THRESHOLDS}
        else:
            regressed = False
            if any(m["bytesPerOp"] is None for m in report["metrics"].values()):
                print("WARNING: allocation counter unavailable", file=sys.stderr)
        if args.output:
            args.output.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
        return int(regressed)
    except (OSError, subprocess.CalledProcessError, ValueError, KeyError, TypeError, OverflowError) as exc:
        print(f"bench_ui: {exc}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    raise SystemExit(main())
