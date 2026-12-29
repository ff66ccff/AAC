#!/usr/bin/env python3
"""Report obvious AAC detection markers in the agent JAR and optional Java source."""

from __future__ import annotations

import argparse
import json
import re
import sys
import zipfile
from pathlib import Path


ROOT = Path(__file__).resolve().parent.parent
DEFAULT_JAR = ROOT / "modules/aac-agent/build/libs/aac-agent.jar"
SOURCE_ROOTS = (
    ROOT / "modules/aac-agent/src/main/java",
    ROOT / "modules/aac-game/src/main/java",
)
PROPERTY_RE = re.compile(r"\baac\.[A-Za-z0-9_.-]+\b")
MARKER_RE = re.compile(
    r"(?<![A-Za-z0-9_$])dev[./]aac(?:[./][A-Za-z0-9_$.-]+)+|"
    r"(?<![A-Za-z0-9_$])aac(?:[./][A-Za-z0-9_$.-]+)+|"
    r"\bAac[A-Za-z0-9_$]*|"
    r"\bAAC\b|\[AAC\]",
    re.IGNORECASE,
)
PROPERTY_KEYS = {
    "aac.runtime",
    "aac.chat",
    "aac.blockCancel",
    "aac.nolog",
    "aac.home",
    "aac.extendClassPath",
    "aac.cbprobe",
    "aac.debug",
}
def add_finding(findings: dict[tuple[str, str, str], dict[str, str]], category: str,
                value: str, location: str) -> None:
    value = " ".join(value.split())
    if not value:
        return
    status = "需处理" if category == "property keys" else "已接受风险"
    key = (category, value, location)
    findings[key] = {
        "category": category,
        "value": value,
        "location": location,
        "status": status,
    }


def add_text_findings(findings: dict[tuple[str, str, str], dict[str, str]],
                      text: str, location: str) -> None:
    for match in PROPERTY_RE.finditer(text):
        value = match.group(0)
        if value in PROPERTY_KEYS:
            add_finding(findings, "property keys", value, location)
    for match in MARKER_RE.finditer(text):
        value = match.group(0)
        if value in PROPERTY_KEYS:
            continue
        category = "log strings" if value.upper() == "[AAC]" else "class paths"
        add_finding(findings, category, value, location)


def scan_jar(path: Path, findings: dict[tuple[str, str, str], dict[str, str]]) -> int:
    with zipfile.ZipFile(path) as jar:
        names = jar.namelist()
        for name in names:
            if MARKER_RE.search(name):
                add_finding(findings, "class paths", name, "JAR entry")
            if name.lower().endswith(".class"):
                raw = jar.read(name)
                # AAC markers and Java property keys are ASCII in class constants.
                for match in re.finditer(rb"[\x20-\x7e]{3,}", raw):
                    add_text_findings(findings, match.group(0).decode("ascii"), name)

        manifest_name = next((n for n in names if n.upper() == "META-INF/MANIFEST.MF"), None)
        if manifest_name:
            fields: dict[str, str] = {}
            current = None
            for line in jar.read(manifest_name).decode("utf-8", errors="replace").splitlines():
                if line.startswith(" ") and current:
                    fields[current] += line[1:]
                elif ":" in line:
                    current, value = line.split(":", 1)
                    fields[current.strip()] = value.lstrip()
                    current = current.strip()
                else:
                    current = None
            for key, value in fields.items():
                if MARKER_RE.search(key) or MARKER_RE.search(value) or key in {
                    "Premain-Class", "Agent-Class", "Can-Retransform-Classes"
                }:
                    add_finding(findings, "manifest attrs", f"{key}: {value}", manifest_name)
        return len(names)


def scan_sources(findings: dict[tuple[str, str, str], dict[str, str]]) -> int:
    count = 0
    for root in SOURCE_ROOTS:
        if not root.is_dir():
            continue
        for path in sorted(root.rglob("*.java")):
            count += 1
            try:
                content = path.read_text(encoding="utf-8")
            except (OSError, UnicodeError):
                continue
            rel = path.relative_to(ROOT).as_posix()
            for line_no, line in enumerate(content.splitlines(), 1):
                if MARKER_RE.search(line) or PROPERTY_RE.search(line):
                    add_text_findings(findings, line, f"{rel}:{line_no}")
    return count


def main() -> int:
    parser = argparse.ArgumentParser(description="扫描 AAC JAR/源码中的明显检测特征。")
    parser.add_argument("--jar", type=Path, default=DEFAULT_JAR,
                        help="待扫描 JAR（默认 modules/aac-agent/build/libs/aac-agent.jar）")
    parser.add_argument("--source", action="store_true",
                        help="同时扫描 aac-agent 与 aac-game 的 Java 主源码")
    parser.add_argument("--json", action="store_true", help="以 JSON 输出结果")
    parser.add_argument("--strict", action="store_true",
                        help="发现明文 property key 时以退出码 1 结束")
    args = parser.parse_args()
    jar_path = args.jar if args.jar.is_absolute() else (Path.cwd() / args.jar).resolve()
    findings: dict[tuple[str, str, str], dict[str, str]] = {}
    entry_count = 0
    if not jar_path.is_file():
        print(f"ERROR: JAR 不存在: {jar_path}", file=sys.stderr)
        print("请先执行: .\\gradlew.bat :aac-agent:shadowJar", file=sys.stderr)
        return 2
    try:
        entry_count = scan_jar(jar_path, findings)
    except (OSError, zipfile.BadZipFile) as exc:
        print(f"ERROR: 无法读取 JAR {jar_path}: {exc}", file=sys.stderr)
        return 2

    source_files = scan_sources(findings) if args.source else 0
    rows = sorted(findings.values(), key=lambda item: (item["category"], item["location"], item["value"]))
    counts = {category: sum(row["category"] == category for row in rows) for category in
              ("property keys", "class paths", "log strings", "manifest attrs")}
    result = {
        "jar": str(jar_path),
        "jar_entries": entry_count,
        "source_mode": args.source,
        "source_files": source_files,
        "findings": rows,
        "counts": counts,
        "total": len(rows),
        "accepted_risk": sum(row["status"] == "已接受风险" for row in rows),
        "needs_processing": sum(row["status"] == "需处理" for row in rows),
    }
    if args.json:
        print(json.dumps(result, ensure_ascii=False, indent=2))
    else:
        print(f"AAC detection scan: {jar_path}")
        if args.source:
            print(f"源码扫描: {source_files} 个 Java 文件")
        for category in counts:
            category_rows = [row for row in rows if row["category"] == category]
            print(f"\n{category} ({len(category_rows)}):")
            for row in category_rows[:60]:
                print(f"  [{row['status']}] {row['value']} — {row['location']}")
            if len(category_rows) > 60:
                print(f"  ... 另有 {len(category_rows) - 60} 条；使用 --json 查看完整清单")
        print("\n总计:")
        for category, count in counts.items():
            print(f"  {category}: {count}")
        print(f"  findings: {len(rows)}; 已接受风险: {result['accepted_risk']}; 需处理: {result['needs_processing']}")
    return 1 if args.strict and counts["property keys"] else 0


if __name__ == "__main__":
    raise SystemExit(main())
