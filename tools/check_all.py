#!/usr/bin/env python3
"""Run the repository's lightweight profile, i18n, and Java source checks."""

from __future__ import annotations

import argparse
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path


ROOT = Path(__file__).resolve().parent.parent
JAVA_ROOT = ROOT / "modules/aac-core/src/main/java"
MODULES_FILE = JAVA_ROOT / "dev/aac/core/modules/Modules.java"
IDS_METHOD_RE = re.compile(r"\bids\s*\(\s*\)\s*\{(.*?)\}", re.DOTALL)
JAVA_STRING_RE = re.compile(r'"([^"\\]*(?:\\.[^"\\]*)*)"')


def run_script(label: str, script: str) -> bool:
    print(f"\n== {label} ==", flush=True)
    try:
        result = subprocess.run(
            [sys.executable, str(ROOT / "tools" / script)],
            cwd=ROOT,
            check=False,
        )
    except OSError as exc:
        print(f"FAIL: 无法启动 {script}: {exc}")
        return False
    status = result.returncode == 0
    print(f"{label}: {'PASS' if status else 'FAIL'} (exit {result.returncode})")
    return status


def check_java_source() -> tuple[bool, int]:
    print("\n== Java 源码静态检查 ==", flush=True)
    failures: list[str] = []
    non_ascii: list[tuple[str, int]] = []

    try:
        java_files = sorted(JAVA_ROOT.rglob("*.java"))
        for path in java_files:
            source = path.read_text(encoding="utf-8")
            relative = path.relative_to(ROOT).as_posix()
            for line_number, line in enumerate(source.splitlines(), start=1):
                if any(ord(char) > 127 for char in line):
                    non_ascii.append((relative, line_number))

        modules_source = MODULES_FILE.read_text(encoding="utf-8")
        method = IDS_METHOD_RE.search(modules_source)
        if method is None:
            failures.append(f"无法在 {MODULES_FILE.relative_to(ROOT)} 中找到 ids() 方法体")
        else:
            ids = JAVA_STRING_RE.findall(method.group(1))
            seen: set[str] = set()
            duplicates: list[str] = []
            for module_id in ids:
                if module_id in seen and module_id not in duplicates:
                    duplicates.append(module_id)
                seen.add(module_id)
            if duplicates:
                failures.append("Modules.ids() 存在重复 ID: " + ", ".join(duplicates))
    except (OSError, UnicodeError) as exc:
        failures.append(f"源码读取失败: {exc}")

    print(f"Java 文件: {len(java_files) if 'java_files' in locals() else 0}")
    if non_ascii:
        print(f"WARN: 发现 {len(non_ascii)} 条含非 ASCII 字符的源码行（最多显示 20 条）")
        for path, line_number in non_ascii[:20]:
            print(f"  {path}:{line_number}")
        if len(non_ascii) > 20:
            print(f"  ... 另有 {len(non_ascii) - 20} 条未显示")
    else:
        print("非 ASCII 字符: 未发现")

    if failures:
        for failure in failures:
            print(f"FAIL: {failure}")
        print("Java 源码静态检查: FAIL")
        return False, len(non_ascii)
    print("Modules.ids() 重复检查: PASS")
    print("Java 源码静态检查: PASS" + ("（非 ASCII 仅警告）" if non_ascii else ""))
    return True, len(non_ascii)


def run_gradle() -> bool:
    configured = os.environ.get("GRADLE")
    command = [configured] if configured else ["gradle"]
    executable = command[0] if command else ""
    if not executable or (shutil.which(executable) is None and not Path(executable).is_file()):
        print("FAIL: 找不到 Gradle。请将 GRADLE 环境变量设为 Gradle 可执行文件路径后重试。")
        return False

    print("\n== Gradle :aac-core:test ==", flush=True)
    try:
        result = subprocess.run(command + [":aac-core:test"], cwd=ROOT, check=False)
    except OSError as exc:
        print(f"FAIL: 无法启动 Gradle: {exc}")
        return False
    passed = result.returncode == 0
    print(f"Gradle :aac-core:test: {'PASS' if passed else 'FAIL'} (exit {result.returncode})")
    return passed


def main() -> int:
    parser = argparse.ArgumentParser(description="运行 AAC 的轻量检查汇总。")
    gradle_group = parser.add_mutually_exclusive_group()
    gradle_group.add_argument("--skip-gradle", action="store_true", help="跳过 Gradle 测试（默认）")
    gradle_group.add_argument("--run-gradle", action="store_true", help="运行 gradle :aac-core:test")
    args = parser.parse_args()

    results: list[tuple[str, bool]] = []
    results.append(("verify_profiles.py", run_script("verify_profiles.py", "verify_profiles.py")))
    results.append(("check_i18n.py", run_script("check_i18n.py", "check_i18n.py")))
    static_ok, _ = check_java_source()
    results.append(("Java 源码静态检查", static_ok))

    if args.run_gradle:
        results.append(("Gradle :aac-core:test", run_gradle()))
    else:
        print("\nGradle :aac-core:test: SKIP（默认跳过；使用 --run-gradle 启用）")

    print("\n== 汇总 ==")
    for label, passed in results:
        print(f"{'PASS' if passed else 'FAIL'}  {label}")
    overall = all(passed for _, passed in results)
    print(f"结果: {'PASS' if overall else 'FAIL'}")
    return 0 if overall else 1


if __name__ == "__main__":
    raise SystemExit(main())
