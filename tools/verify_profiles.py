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
SETTING_PATTERN = re.compile(
    r'Setting\.(?:bool|number|mode|key|color|text)\s*\(\s*"([a-z_]+)"'
)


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
        settings_by_module[module_id] = set(SETTING_PATTERN.findall(module_source))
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
            if section == "settings":
                if not isinstance(settings, dict):
                    errors.append(f"moduleState.settings.{module_id} 必须是 JSON 对象")
                    continue
                for setting_id in settings:
                    if setting_id not in settings_by_module[module_id]:
                        errors.append(
                            f"unknown setting：moduleState.settings.{module_id}.{setting_id}"
                        )
    return errors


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
