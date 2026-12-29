#!/usr/bin/env python3
"""Check current module and localization totals in AAC documentation."""

from __future__ import annotations

import argparse
import json
import re
import sys
from collections.abc import Iterator
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "modules/aac-core/src/main"
MODULES = MAIN / "java/dev/aac/core/modules/Modules.java"
EN_US = MAIN / "resources/assets/aac/lang/en_us.json"
HISTORY = ("CHANGELOG.md", "VERIFICATION_LOG.md")

# Match registry claims, not counts of enabled, wired or documented subsets.
MODULE_RULES = (
    r"(?:(?:当前|目前)\s*(?:源码|项目|版本|AAC)?\s*(?:共|已)?(?:创建并)?"
    r"(?:注册|登记|包含|内置|有|计)?|现有|全部|共注册|源码注册|已注册|共登记|共计)了?\s*"
    r"(\d+)\s*个\s*(?:唯一|内置|注册)?模块(?!键|已接线|待接线|已启用)",
    r"(\d+)\s*个\s*(?:内置模块|注册\s*ID|(?:唯一|互不重复的)模块\s*ID)",
    r"(\d+)\s*个\s*注册模块中",
    r"(?:ids|createAll)\(\)\s*(?:按注册顺序)?(?:列出|创建|包含|返回|中有|中的|对应|为)\s*"
    r"(\d+)\s*个\s*(?:注册模块|模块(?!键)|唯一\s*ID)",
    r"(?:模块总数|内置模块数|注册模块数|当前模块数)\s*(?:应?为|是|[：:=])\s*(?:modules=)?(\d+)",
    r"\|\s*已注册模块\s*\|\s*(\d+)\s*\|",
    r"\b(\d+)\s+built-in modules?\b",
    r"\b(?:all|registers?)\s+(\d+)\s+modules\b",
)
KEY_RULES = (
    r"(\d+)\s*个?\s*(?:顶层\s*(?:本地化|翻译)?|i18n)\s*(?:键|keys?(?![a-z]))",
    r"(?:当前|目前|各有|共含|共有|共计|en_us\.json|语言文件|语言资源|中英文|i18n)"
    r"\s*(?:共有|包含|各|共|有|为|[：:])?\s*(\d+)\s*个?\s*(?:键(?!绑定|位|码|盘)|keys?(?![a-z]))",
    r"^\s*(\d+)\s*个?\s*键\s*$",
    r"(?:当前|顶层|语言|翻译|本地化|i18n)\s*键数\s*(?:为|是|[：:=])\s*(\d+)",
)


def source_counts() -> tuple[int, int]:
    source = MODULES.read_text(encoding="utf-8")
    source = re.sub(r"//[^\n]*|/\*.*?\*/", "", source, flags=re.S)
    ids = re.search(r"\bids\s*\(\s*\)\s*\{[^{}]*?Arrays\.asList\s*\(([^()]*)\)", source)
    if not ids:
        raise ValueError("cannot find Modules.ids() in Modules.java")
    # The Java argument list consists of quoted strings separated by commas.
    modules = json.loads("[" + ids.group(1) + "]")
    if not modules or not all(isinstance(item, str) for item in modules):
        raise ValueError("expected string IDs in Modules.ids()")
    locale = json.loads(EN_US.read_text(encoding="utf-8"))
    if not isinstance(locale, dict):
        raise ValueError("expected a JSON object in en_us.json")
    return len(modules), len(locale)


def claims(lines: list[str], readme: bool = False) -> Iterator[tuple[int, str, int]]:
    checks = {"modules": MODULE_RULES}
    if not readme:
        checks["keys"] = KEY_RULES
    category_table = False
    module_table = False
    for number, raw in enumerate(lines, 1):
        line = raw.replace("**", "").replace("`", "").strip()
        # A generic 合计 row is meaningful only in a module category table.
        if not line.startswith("|"):
            category_table = module_table = False
        elif re.match(r"\|\s*分类\s*\|\s*(?:数量|注册数)\s*\|", line):
            category_table = True
            module_table = False
        elif category_table and re.match(r"\|\s*(?:Combat|战斗)\s*\|", line):
            module_table = True
        elif module_table:
            total = re.match(r"\|\s*合计\s*\|\s*(\d+)\s*\|", line)
            if total:
                yield number, "modules", int(total[1])

        for clause in re.split(r"[。；，！？]", line):
            if re.search(r"历史数字|旧文档|旧版本|曾经|此前", clause):
                continue
            for label, rules in checks.items():
                for rule in rules:
                    for match in re.finditer(rule, clause, re.I):
                        yield number, label, int(match[1])


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--readme", action="store_true", help="also check README.md module totals")
    parser.add_argument(
        "--exclude", action="append", default=[], metavar="NAME",
        help="skip an additional docs filename (repeatable)",
    )
    args = parser.parse_args()
    excluded = set(HISTORY).union(args.exclude)
    try:
        modules, keys = source_counts()
        expected = {"modules": modules, "keys": keys}
        paths = sorted(p for p in (ROOT / "docs").glob("*.md") if p.name not in excluded)
        if not paths:
            raise ValueError("no docs/*.md files to check")
        readme = ROOT / "README.md"
        if args.readme:
            paths.append(readme)
        print(f"Modules.ids(): {modules}, en_us.json: {keys} keys, files: {len(paths)}")
        issues = 0
        for path in paths:
            lines = path.read_text(encoding="utf-8").splitlines()
            for number, label, value in sorted(set(claims(lines, path == readme))):
                if value != expected[label]:
                    issues += 1
                    print(
                        f"{path.relative_to(ROOT).as_posix()}:{number}: {lines[number - 1].strip()}"
                        f" [{label}: {value}, expected {expected[label]}]"
                    )
    except (OSError, ValueError) as exc:
        print(f"ERROR: {exc}")
        print("result: FAIL")
        return 1
    print(f"result: {'FAIL' if issues else 'PASS'} ({issues} issues)")
    return int(bool(issues))


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    sys.exit(main())
