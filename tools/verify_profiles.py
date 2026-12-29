#!/usr/bin/env python3
"""Validate profile module and setting ids against the Java module sources."""

import json
import re
import sys
from pathlib import Path


ROOT = Path(__file__).resolve().parent.parent
MODULES_DIR = ROOT / "modules/aac-core/src/main/java/dev/aac/core/modules"
PROFILES_DIR = ROOT / "config/profiles"

ID_PATTERN = re.compile(r'"([a-z_]+)"')
MODULE_CLASS_PATTERN = re.compile(r"new\s+([A-Za-z_$][\w$]*)\s*\(\s*\)")
SETTING_CALL_PATTERN = re.compile(
    r"Setting\.(?P<kind>bool|number|mode|key|color|text)\s*"
    r"\((?P<args>.*?)\)",
    re.DOTALL,
)

# KeyNames.java supports the unbound code, keyboard codes, and three mouse codes.
KEYBIND_RANGES = ((-1, -1), (0, 255), (1000, 1002))


def split_java_args(text):
    """Split a simple Java argument list while respecting quoted strings."""
    args = []
    start = 0
    in_string = False
    escaped = False
    for index, char in enumerate(text):
        if in_string:
            if escaped:
                escaped = False
            elif char == "\\":
                escaped = True
            elif char == '"':
                in_string = False
        elif char == '"':
            in_string = True
        elif char == ",":
            args.append(text[start:index].strip())
            start = index + 1
    args.append(text[start:].strip())
    return args


def parse_java_string(value):
    match = re.fullmatch(r'"([a-zA-Z0-9_ ]*)"', value.strip())
    return match.group(1) if match else None


def parse_java_number(value):
    value = value.strip().replace("D", "").replace("d", "")
    try:
        return float(value)
    except ValueError:
        return None


def parse_setting_definitions(source):
    settings = {}
    for match in SETTING_CALL_PATTERN.finditer(source):
        kind = match.group("kind")
        args = split_java_args(match.group("args"))
        if not args:
            continue
        setting_id = parse_java_string(args[0])
        if setting_id is None:
            continue

        definition = {"kind": kind}
        if kind == "number" and len(args) >= 5:
            minimum = parse_java_number(args[2])
            maximum = parse_java_number(args[3])
            if minimum is not None and maximum is not None:
                definition["min"] = minimum
                definition["max"] = maximum
        elif kind == "mode" and len(args) >= 2:
            modes = [parse_java_string(arg) for arg in args[2:]]
            if modes and all(mode is not None for mode in modes):
                definition["modes"] = modes
        settings[setting_id] = definition
    return settings


def is_number(value):
    return isinstance(value, (int, float)) and not isinstance(value, bool)


def is_integer(value):
    return isinstance(value, int) and not isinstance(value, bool)


def valid_keybind(value):
    return any(lower <= value <= upper for lower, upper in KEYBIND_RANGES)


def format_number(value):
    return str(int(value)) if value == int(value) else str(value)


def load_registry():
    source = (MODULES_DIR / "Modules.java").read_text(encoding="utf-8")
    ids_match = re.search(r"\bids\s*\(\s*\)\s*\{(.*?)\n\s*\}", source, re.DOTALL)
    if not ids_match:
        raise ValueError("无法在 Modules.java 中找到 ids() 列表")
    module_ids = ID_PATTERN.findall(ids_match.group(1))

    create_match = re.search(
        r"\bcreateAll\s*\(\s*\)\s*\{(.*?)\n\s*\}", source, re.DOTALL
    )
    if not create_match:
        raise ValueError("无法在 Modules.java 中找到 createAll() 模块列表")
    module_classes = MODULE_CLASS_PATTERN.findall(create_match.group(1))
    if len(module_ids) != len(module_classes):
        raise ValueError(
            f"Modules.ids() 有 {len(module_ids)} 个 id，createAll() 有 "
            f"{len(module_classes)} 个模块，无法按顺序映射"
        )
    if len(set(module_ids)) != len(module_ids):
        raise ValueError("Modules.ids() 中存在重复 id")

    settings_by_module = {}
    for module_id, class_name in zip(module_ids, module_classes):
        module_file = MODULES_DIR / f"{class_name}.java"
        if not module_file.is_file():
            raise ValueError(f"找不到模块源码：{module_file.name}")
        module_source = module_file.read_text(encoding="utf-8")
        settings_by_module[module_id] = parse_setting_definitions(module_source)
    return set(module_ids), settings_by_module


def validate_profile(path, module_ids, settings_by_module):
    errors = []
    try:
        profile = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        return [f"JSON 读取失败：{exc}"]

    if not isinstance(profile, dict):
        return ["档案顶层必须是 JSON 对象"]
    module_state = profile.get("moduleState", {})
    if not isinstance(module_state, dict):
        return ["moduleState 必须是 JSON 对象"]

    for section in ("enabled", "keybinds", "settings"):
        values = module_state.get(section, {})
        if not isinstance(values, dict):
            errors.append(f"moduleState.{section} 必须是 JSON 对象")
            continue
        for module_id, settings in values.items():
            if module_id not in module_ids:
                errors.append(f"unknown module：moduleState.{section}.{module_id}")
                continue
            if section == "keybinds":
                if not is_integer(settings):
                    errors.append(
                        f"moduleState.keybinds.{module_id} 必须是整数"
                    )
                elif not valid_keybind(settings):
                    errors.append(
                        f"moduleState.keybinds.{module_id} 超出 KeyNames 支持范围"
                    )
            elif section == "settings":
                if not isinstance(settings, dict):
                    errors.append(f"moduleState.settings.{module_id} 必须是 JSON 对象")
                    continue
                for setting_id, value in settings.items():
                    definition = settings_by_module[module_id].get(setting_id)
                    if definition is None:
                        errors.append(
                            f"unknown setting：moduleState.settings.{module_id}.{setting_id}"
                        )
                        continue
                    errors.extend(
                        validate_setting_value(
                            module_id, setting_id, value, definition
                        )
                    )
    return errors


def validate_setting_value(module_id, setting_id, value, definition):
    path = f"moduleState.settings.{module_id}.{setting_id}"
    kind = definition["kind"]
    if kind == "bool":
        return [] if isinstance(value, bool) else [f"{path} 必须是布尔值"]
    if kind == "number":
        if not is_number(value):
            return [f"{path} 必须是数字"]
        if not (-float("inf") < float(value) < float("inf")):
            return [f"{path} 必须是有限数字"]
        minimum = definition.get("min")
        maximum = definition.get("max")
        if minimum is not None and maximum is not None and not minimum <= value <= maximum:
            return [
                f"{path} 超出范围 [{format_number(minimum)}, {format_number(maximum)}]"
            ]
        return []
    if kind == "mode":
        if is_integer(value):
            modes = definition.get("modes")
            if modes is not None and not 0 <= value < len(modes):
                return [f"{path} 的模式索引超出范围 [0, {len(modes) - 1}]"]
            return []
        if isinstance(value, str):
            modes = definition.get("modes")
            if modes is None or value in modes:
                return []
            return [f"{path} 不是已知模式：{value}"]
        return [f"{path} 必须是整数模式索引或字符串模式名"]
    if kind in ("key", "color"):
        return [] if is_integer(value) else [f"{path} 必须是整数"]
    if kind == "text":
        return [] if isinstance(value, str) else [f"{path} 必须是字符串"]
    return []


def main():
    try:
        module_ids, settings_by_module = load_registry()
    except (OSError, ValueError) as exc:
        print(f"模块注册表错误：{exc}", file=sys.stderr)
        return 1

    profiles = sorted(PROFILES_DIR.glob("*.json"))
    if not profiles:
        print(f"未找到档案：{PROFILES_DIR}", file=sys.stderr)
        return 1

    failed = 0
    total_errors = 0
    for path in profiles:
        errors = validate_profile(path, module_ids, settings_by_module)
        if errors:
            failed += 1
            total_errors += len(errors)
            print(f"{path.name}：{len(errors)} 个错误")
            for error in errors:
                print(f"  - {error}")
        else:
            print(f"{path.name}：通过")

    if failed:
        print(f"汇总：{len(profiles)} 个档案，{failed} 个未通过，共 {total_errors} 个错误")
        return 1
    print(f"汇总：{len(profiles)} 个档案全部通过")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
