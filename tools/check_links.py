#!/usr/bin/env python3
"""Check relative Markdown links in the repository's main documentation."""

from __future__ import annotations

import re
from pathlib import Path, PureWindowsPath


ROOT = Path(__file__).resolve().parent.parent
MARKDOWN_LINK_RE = re.compile(r"!?\[[^\]]*\]\(\s*(?:<([^>]+)>|([^\s)]+))[^)]*\)")
INLINE_CODE_RE = re.compile(r"(`+).*?\1")


def without_inline_code(line: str) -> str:
    """Remove inline code spans while preserving the rest of a line."""
    return INLINE_CODE_RE.sub("", line)


def is_absolute_target(target: str) -> bool:
    return target.startswith(("/", "\\")) or PureWindowsPath(target).is_absolute()


def main() -> int:
    files = [ROOT / "README.md", *sorted((ROOT / "docs").glob("*.md"))]
    missing: list[tuple[str, int, str]] = []
    link_count = 0

    for markdown_file in files:
        in_fence = False
        for line_number, original_line in enumerate(
            markdown_file.read_text(encoding="utf-8").splitlines(), start=1
        ):
            if re.match(r"^\s*```", original_line):
                in_fence = not in_fence
                continue
            if in_fence:
                continue

            line = without_inline_code(original_line)
            for match in MARKDOWN_LINK_RE.finditer(line):
                target = match.group(1) or match.group(2) or ""
                if (
                    not target
                    or target.startswith(("http://", "https://", "mailto:"))
                    or target.startswith("#")
                    or is_absolute_target(target)
                ):
                    continue

                link_count += 1
                target_path = target.split("#", 1)[0]
                if not target_path:
                    continue
                resolved = (markdown_file.parent / target_path).resolve()
                if not resolved.exists():
                    missing.append((markdown_file.relative_to(ROOT).as_posix(), line_number, target))

    for relative_file, line_number, target in missing:
        print(f"{relative_file}:{line_number} -> {target}")
    print(f"链接总数: {link_count}")
    if missing:
        print(f"缺失链接: {len(missing)}")
        return 1
    print("缺失链接: 0")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
