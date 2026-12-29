#!/usr/bin/env python3
"""Compile and run the standalone AAC core microbenchmarks."""

from __future__ import annotations

import argparse
import subprocess
import sys
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
CLASSES = [
    ROOT / "modules/aac-core/build/classes/java/main",
    ROOT / "modules/aac-api/build/classes/java/main",
    ROOT / "modules/aac-core/build/resources/main",
]
SOURCE = ROOT / "tools/bench/Benchmark.java"
OUTPUT = ROOT / "tools/bench/build"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("iterations", nargs="?", type=int, default=20000,
                        help="module tick measurement operations (default: 20000)")
    parser.add_argument("--gradle", action="store_true",
                        help="run :aac-core:classes :aac-api:classes before compiling")
    parser.add_argument("--java", default="java", help="java executable")
    parser.add_argument("--javac", default="javac", help="javac executable")
    args = parser.parse_args()
    if args.iterations <= 0:
        parser.error("iterations must be positive")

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

    OUTPUT.mkdir(parents=True, exist_ok=True)
    classpath = str(CLASSES[0]) + ";" + str(CLASSES[1]) + ";" + str(CLASSES[2])
    compile_cmd = [args.javac, "-source", "8", "-target", "8", "-Xlint:-options", "-encoding", "UTF-8",
                   "-cp", classpath, "-d", str(OUTPUT), str(SOURCE)]
    result = subprocess.run(compile_cmd, cwd=ROOT)
    if result.returncode:
        return result.returncode

    runtime_cp = str(OUTPUT) + ";" + classpath
    result = subprocess.run([args.java, "-cp", runtime_cp, "dev.aac.bench.Benchmark",
                             str(args.iterations)], cwd=ROOT)
    return result.returncode


if __name__ == "__main__":
    raise SystemExit(main())
