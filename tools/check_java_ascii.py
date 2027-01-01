#!/usr/bin/env python3
"""Check Java sources for non-ASCII bytes without printing source text."""

from __future__ import annotations

import argparse
import os
import re
import sys
from pathlib import Path


ROOT = Path(__file__).resolve().parent.parent
CORE_SRC = ROOT / "modules/aac-core/src"
NON_ASCII = re.compile(rb"[^\x00-\x7f]")


def raise_walk_error(error: OSError) -> None:
    # A partially scanned tree must not pass.
    raise error


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "directory",
        nargs="?",
        type=Path,
        default=CORE_SRC,
        help="source directory to scan recursively (default: modules/aac-core/src)",
    )
    directory = parser.parse_args().directory
    base = ROOT if directory == CORE_SRC else directory
    violations = 0
    try:
        files = sorted(
            Path(folder) / name
            for folder, _, names in os.walk(directory, onerror=raise_walk_error)
            for name in names
            if name.endswith(".java")
        )
        if not files:
            print("result: FAIL (no Java files found)", file=sys.stderr)
            return 1

        for path in files:
            # Scan bytes so a BOM or malformed UTF-8 cannot slip through.
            source = path.read_bytes()
            if source.isascii():
                continue
            relative = path.relative_to(base).as_posix()
            for number, line in enumerate(source.splitlines(), 1):
                match = NON_ASCII.search(line)
                if match:
                    print(f"{relative}:{number}:{match.start() + 1}: non-ASCII")
                    violations += 1
    except OSError as error:
        print(f"result: FAIL ({error.strerror})", file=sys.stderr)
        return 1

    print(f"Java files: {len(files)}, non-ASCII lines: {violations}")
    print("result: FAIL" if violations else "result: PASS")
    return 1 if violations else 0


if __name__ == "__main__":
    sys.exit(main())
