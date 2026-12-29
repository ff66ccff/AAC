#!/usr/bin/env python3
"""Check AAC module and setting localization coverage."""

from __future__ import annotations

import json
import re
import sys
from pathlib import Path


SETTING_CALL_RE = re.compile(
    r'Setting\.(?:bool|number|mode|key|color|text)\s*\(\s*"([^"]+)"'
)
MODULE_IDS_RE = re.compile(
    r"public\s+static\s+List<String>\s+ids\s*\(\s*\)\s*\{"
    r".*?Arrays\.asList\s*\((.*?)\)\s*\)",
    re.DOTALL,
)
STRING_RE = re.compile(r'"([^"\\]*(?:\\.[^"\\]*)*)"')


def load_json(path: Path) -> dict[str, object]:
    with path.open("r", encoding="utf-8") as handle:
        value = json.load(handle)
    if not isinstance(value, dict):
        raise ValueError(f"{path} must contain a JSON object")
    return value


def parse_module_ids(path: Path) -> list[str]:
    source = path.read_text(encoding="utf-8")
    match = MODULE_IDS_RE.search(source)
    if match is None:
        raise ValueError(f"could not find ids() list in {path}")
    return [item for item in STRING_RE.findall(match.group(1))]


def strip_java_comments(source: str) -> str:
    """Mask Java comments while preserving source length and line breaks."""
    result = list(source)
    state = "code"
    index = 0
    while index < len(source):
        char = source[index]
        next_char = source[index + 1] if index + 1 < len(source) else ""
        if state == "code":
            if char == '"':
                state = "string"
            elif char == "'":
                state = "char"
            elif char == "/" and next_char == "/":
                result[index] = result[index + 1] = " "
                state = "line_comment"
                index += 1
            elif char == "/" and next_char == "*":
                result[index] = result[index + 1] = " "
                state = "block_comment"
                index += 1
        elif state == "string":
            if char == "\\":
                index += 1
            elif char == '"':
                state = "code"
        elif state == "char":
            if char == "\\":
                index += 1
            elif char == "'":
                state = "code"
        elif state == "line_comment":
            if char == "\n":
                state = "code"
            elif char != "\r":
                result[index] = " "
        elif state == "block_comment":
            if char == "*" and next_char == "/":
                result[index] = result[index + 1] = " "
                state = "code"
                index += 1
            elif char not in "\r\n":
                result[index] = " "
        index += 1
    return "".join(result)


def scan_setting_ids(root: Path) -> dict[str, list[str]]:
    locations: dict[str, list[str]] = {}
    for path in sorted(root.rglob("*.java")):
        source = path.read_text(encoding="utf-8")
        scan_source = strip_java_comments(source)
        for match in SETTING_CALL_RE.finditer(scan_source):
            line = source.count("\n", 0, match.start()) + 1
            locations.setdefault(match.group(1), []).append(
                f"{path.relative_to(root)}:{line}"
            )
    return locations


def print_items(label: str, items: list[str]) -> None:
    if items:
        print(f"  {label}: {', '.join(items)}")


def main() -> int:
    repo_root = Path(__file__).resolve().parent.parent
    en_path = (
        repo_root
        / "modules/aac-core/src/main/resources/assets/aac/lang/en_us.json"
    )
    zh_path = (
        repo_root
        / "modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json"
    )
    modules_path = (
        repo_root
        / "modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java"
    )
    modules_root = repo_root / "modules/aac-core/src/main/java/dev/aac/core/modules"

    try:
        en = load_json(en_path)
        zh = load_json(zh_path)
        module_ids = parse_module_ids(modules_path)
        setting_locations = scan_setting_ids(modules_root)
    except (OSError, ValueError, json.JSONDecodeError) as exc:
        print(f"ERROR: {exc}")
        return 1

    en_keys = set(en)
    zh_keys = set(zh)
    missing_in_zh = sorted(en_keys - zh_keys)
    extra_in_zh = sorted(zh_keys - en_keys)

    missing_module_keys = sorted(
        key
        for module_id in module_ids
        for key in (f"module.{module_id}.name", f"module.{module_id}.desc")
        if key not in en_keys
    )

    setting_ids = sorted(setting_locations)
    missing_setting_keys = [
        setting_id
        for setting_id in setting_ids
        if f"setting.{setting_id}" not in en_keys
    ]

    language_ok = not missing_in_zh and not extra_in_zh
    modules_ok = not missing_module_keys
    settings_ok = not missing_setting_keys
    passed = language_ok and modules_ok and settings_ok

    print("AAC i18n check")
    print(
        f"- language keys: en_us={len(en_keys)}, zh_cn={len(zh_keys)} "
        f"({'OK' if language_ok else 'FAIL'})"
    )
    print_items("missing in zh_cn", missing_in_zh)
    print_items("extra in zh_cn", extra_in_zh)
    print(
        f"- module ids: {len(module_ids)}, required keys: {len(module_ids) * 2} "
        f"({'OK' if modules_ok else 'FAIL'})"
    )
    print_items("missing module keys in en_us", missing_module_keys)
    print(
        f"- setting ids: {len(setting_ids)}, missing: {len(missing_setting_keys)} "
        f"({'OK' if settings_ok else 'FAIL'})"
    )
    if missing_setting_keys:
        print("  missing setting keys in en_us:")
        for setting_id in missing_setting_keys:
            locations = ", ".join(setting_locations[setting_id])
            print(f"    setting.{setting_id} ({locations})")

    print(f"result: {'PASS' if passed else 'FAIL'}")
    return 0 if passed else 1


if __name__ == "__main__":
    sys.exit(main())
