#!/usr/bin/env python3
"""Run the repository's lightweight documentation, profile, i18n, and Java checks."""

from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path


ROOT = Path(__file__).resolve().parent.parent
GRADLE_TEST_TASKS = (
    ":aac-api:test",
    ":aac-core:test",
    ":aac-mapping:test",
    ":aac-agent:test",
    ":aac-game:test",
    ":aac-launcher:test",
)
JAVA_ROOT = ROOT / "modules/aac-core/src/main/java"
MODULES_FILE = JAVA_ROOT / "dev/aac/core/modules/Modules.java"
MODULES_TEST_FILE = ROOT / "modules/aac-core/src/test/java/dev/aac/core/modules/ModulesTest.java"
IDS_METHOD_RE = re.compile(r"\bids\s*\(\s*\)\s*\{(.*?)\}", re.DOTALL)
CREATE_ALL_RE = re.compile(r"\bcreateAll\s*\(\s*\)\s*\{(.*?)\n\s*\}", re.DOTALL)
SPEC_RE = re.compile(r"\{\s*\"([^\"]+)\"\s*,\s*\"([^\"]+)\"\s*\}")
JAVA_STRING_RE = re.compile(r'"([^"\\]*(?:\\.[^"\\]*)*)"')
NEW_MODULE_RE = re.compile(r"\bnew\s+([A-Za-z_$][\w$]*)\s*\(\s*\)")
CATEGORY_RE = re.compile(r"\breturn\s+Category\.([A-Z_]+)\s*;")
MODULE_ID_RE = re.compile(r"\breturn\s+\"([^\"]+)\"\s*;")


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


def run_tool_tests() -> bool:
    label = "test_tools.py"
    print(f"\n== {label} ==", flush=True)
    try:
        result = subprocess.run(
            [sys.executable, str(ROOT / "tools" / label)],
            cwd=ROOT,
            check=False,
            text=True,
            capture_output=True,
        )
    except OSError as exc:
        print(f"FAIL: 无法启动 {label}: {exc}")
        print(f"{label}: FAIL")
        return False

    output = "\n".join(part.strip() for part in (result.stdout, result.stderr) if part.strip())
    if result.returncode == 0:
        summary = next(
            (line for line in output.splitlines() if line.startswith("Ran ")),
            "测试完成",
        )
        print(summary)
        status = next(
            (
                line
                for line in output.splitlines()
                if re.fullmatch(r"OK(?: \(skipped=\d+\))?", line)
            ),
            "OK",
        )
        print("test_tools.py: " + status)
        print(f"{label}: PASS (exit {result.returncode})")
        return True

    if output:
        print(output)
    print(f"{label}: FAIL (exit {result.returncode})")
    return False


def run_detection_scan() -> bool | None | str:
    label = "scan_detection.py（报告模式）"
    agent_jar = ROOT / "modules" / "aac-agent" / "build" / "libs" / "aac-agent.jar"
    print(f"\n== {label} ==", flush=True)
    if not agent_jar.is_file():
        print(f"{label}: SKIP（JAR 不存在）")
        return None

    try:
        result = subprocess.run(
            [sys.executable, str(ROOT / "tools" / "scan_detection.py"), "--json"],
            cwd=ROOT,
            check=False,
            text=True,
            capture_output=True,
        )
    except OSError as exc:
        print(f"FAIL: 无法启动 scan_detection.py: {exc}")
        return False

    if result.returncode != 0:
        detail = result.stderr.strip() or result.stdout.strip()
        if detail:
            print(detail)
        print(f"{label}: FAIL (exit {result.returncode})")
        return False

    try:
        report = json.loads(result.stdout)
        counts = report["counts"]
        total = report["total"]
        accepted_risk = report["accepted_risk"]
        needs_processing = report["needs_processing"]
        category_summary = ", ".join(f"{name}: {counts[name]}" for name in counts)
    except (json.JSONDecodeError, KeyError, TypeError) as exc:
        print(f"FAIL: 无法读取 scan_detection.py 报告: {exc}")
        return False

    print(f"检测项: {category_summary}")
    print(f"总计: {total}; 已接受风险: {accepted_risk}; 需处理: {needs_processing}")
    print(f"{label}: PASS-INFO (exit {result.returncode})")
    return "PASS-INFO"


def check_python_syntax() -> bool:
    label = "Python 语法检查"
    print(f"\n== {label} ==", flush=True)
    python_files = sorted((ROOT / "tools").rglob("*.py"))
    checker = (
        "import sys\n"
        "for name in sys.argv[1:]:\n"
        "    try:\n"
        "        with open(name, 'rb') as source_file:\n"
        "            compile(source_file.read(), name, 'exec')\n"
        "    except (OSError, SyntaxError, UnicodeError) as exc:\n"
        "        print(f'{name}: {exc}')\n"
        "        sys.exit_code = 1\n"
        "raise SystemExit(getattr(sys, 'exit_code', 0))\n"
    )
    try:
        result = subprocess.run(
            [sys.executable, "-c", checker, *(str(path) for path in python_files)],
            cwd=ROOT,
            check=False,
            text=True,
            capture_output=True,
        )
    except OSError as exc:
        print(f"FAIL: 无法启动 Python 语法检查: {exc}")
        return False
    if result.stdout:
        print(result.stdout, end="" if result.stdout.endswith("\n") else "\n")
    if result.stderr:
        print(result.stderr, end="" if result.stderr.endswith("\n") else "\n")
    passed = result.returncode == 0
    print(f"检查 Python 文件: {len(python_files)}")
    print(f"{label}: {'PASS' if passed else 'FAIL'} (exit {result.returncode})")
    return passed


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
        test_source = MODULES_TEST_FILE.read_text(encoding="utf-8")
        ids_method = IDS_METHOD_RE.search(modules_source)
        create_method = CREATE_ALL_RE.search(modules_source)
        spec_start = test_source.find("SPEC = {")
        spec_end = test_source.find("\n    };", spec_start)
        if ids_method is None:
            failures.append(f"无法在 {MODULES_FILE.relative_to(ROOT)} 中找到 ids() 方法体")
        if create_method is None:
            failures.append(f"无法在 {MODULES_FILE.relative_to(ROOT)} 中找到 createAll() 方法体")
        if spec_start < 0 or spec_end < 0:
            failures.append(f"无法在 {MODULES_TEST_FILE.relative_to(ROOT)} 中找到 SPEC 数组")

        if ids_method is not None:
            ids = JAVA_STRING_RE.findall(ids_method.group(1))
            seen: set[str] = set()
            duplicates: list[str] = []
            for module_id in ids:
                if module_id in seen and module_id not in duplicates:
                    duplicates.append(module_id)
                seen.add(module_id)
            if duplicates:
                failures.append("Modules.ids() 存在重复 ID: " + ", ".join(duplicates))

        if create_method is not None and ids_method is not None and spec_start >= 0 and spec_end >= 0:
            module_classes = NEW_MODULE_RE.findall(create_method.group(1))
            ids = JAVA_STRING_RE.findall(ids_method.group(1))
            spec = SPEC_RE.findall(test_source[spec_start:spec_end])
            if len(module_classes) != len(ids):
                failures.append(
                    f"createAll() 模块数量 ({len(module_classes)}) 与 ids() 数量 ({len(ids)}) 不相等"
                )
            if len(module_classes) != len(spec):
                failures.append(
                    f"createAll() 模块数量 ({len(module_classes)}) 与 ModulesTest SPEC 数量 ({len(spec)}) 不相等"
                )
            if len(ids) != len(spec):
                failures.append(
                    f"ids() 数量 ({len(ids)}) 与 ModulesTest SPEC 数量 ({len(spec)}) 不相等"
                )

            for index, (module_class, (expected_id, expected_category)) in enumerate(
                zip(module_classes, spec)
            ):
                if index < len(ids) and ids[index] != expected_id:
                    failures.append(
                        f"顺序 {index}: ids() 为 {ids[index]!r}，SPEC 为 {expected_id!r}"
                    )
                module_path = JAVA_ROOT / "dev/aac/core/modules" / f"{module_class}.java"
                try:
                    module_source = module_path.read_text(encoding="utf-8")
                except (OSError, UnicodeError) as exc:
                    failures.append(f"无法读取 {module_path.relative_to(ROOT)}: {exc}")
                    continue
                module_id = MODULE_ID_RE.search(module_source)
                category = CATEGORY_RE.search(module_source)
                if module_id is None:
                    failures.append(f"{module_class}.id() 中未找到字符串返回值")
                elif module_id.group(1) != expected_id:
                    failures.append(
                        f"顺序 {index}: {module_class}.id() 为 {module_id.group(1)!r}，SPEC 为 {expected_id!r}"
                    )
                if category is None:
                    failures.append(f"{module_class}.category() 中未找到 return Category.X")
                elif category.group(1) != expected_category:
                    failures.append(
                        f"顺序 {index}: {module_class} 类别为 {category.group(1)}，SPEC 为 {expected_category}"
                    )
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
    print("Modules.createAll()/ids()/SPEC 顺序与类别检查: PASS")
    print("Java 源码静态检查: PASS" + ("（非 ASCII 仅警告）" if non_ascii else ""))
    return True, len(non_ascii)


def run_gradle() -> bool:
    configured = os.environ.get("GRADLE")
    if configured:
        command = [configured]
        source = "GRADLE 环境变量"
    else:
        wrapper_name = "gradlew.bat" if os.name == "nt" else "gradlew"
        wrapper = ROOT / wrapper_name
        if wrapper.is_file():
            command = [str(wrapper)]
            source = "Gradle Wrapper"
        else:
            command = ["gradle"]
            source = "PATH 中的 Gradle"

    executable = command[0] if command else ""
    if not executable or (shutil.which(executable) is None and not Path(executable).is_file()):
        print("FAIL: 找不到 Gradle。请提交 Gradle Wrapper，或将 GRADLE 环境变量设为可执行文件路径后重试。")
        return False

    label = "Gradle 子模块测试"
    print(f"\n== {label} ==", flush=True)
    print(f"使用: {source}")
    try:
        result = subprocess.run(
            command + ["--no-daemon", *GRADLE_TEST_TASKS],
            cwd=ROOT,
            check=False,
        )
    except OSError as exc:
        print(f"FAIL: 无法启动 Gradle: {exc}")
        return False
    passed = result.returncode == 0
    print(f"{label}: {'PASS' if passed else 'FAIL'} (exit {result.returncode})")
    return passed


def main() -> int:
    parser = argparse.ArgumentParser(description="运行 AAC 的轻量检查汇总。")
    gradle_group = parser.add_mutually_exclusive_group()
    gradle_group.add_argument("--skip-gradle", action="store_true", help="跳过 Gradle 测试（默认）")
    gradle_group.add_argument(
        "--run-gradle",
        action="store_true",
        help="使用 Gradle Wrapper 运行所有子模块的 test 任务",
    )
    args = parser.parse_args()

    results: list[tuple[str, bool | None | str]] = []
    results.append(("Python 语法检查", check_python_syntax()))
    results.append(("test_tools.py", run_tool_tests()))
    results.append(("verify_profiles.py", run_script("verify_profiles.py", "verify_profiles.py")))
    results.append(("verify_cb_mapping.py", run_script("verify_cb_mapping.py", "verify_cb_mapping.py")))
    results.append(("check_i18n.py", run_script("check_i18n.py", "check_i18n.py")))
    results.append(("check_links.py", run_script("检查 Markdown 相对链接", "check_links.py")))
    results.append(("check_docs.py", run_script("check_docs.py", "check_docs.py")))
    static_ok, _ = check_java_source()
    results.append(("Java 源码静态检查", static_ok))
    detection_scan = run_detection_scan()
    results.append(("scan_detection.py（报告模式）", detection_scan))

    agent_jar = ROOT / "modules" / "aac-agent" / "build" / "libs" / "aac-agent.jar"
    if agent_jar.is_file():
        results.append(("verify_agent_jar.py", run_script("verify_agent_jar.py", "verify_agent_jar.py")))
    else:
        print("\nverify_agent_jar.py: SKIP（JAR 不存在；请先构建 :aac-agent:shadowJar）")
        results.append(("verify_agent_jar.py", None))

    if args.run_gradle:
        results.append(("Gradle 子模块测试", run_gradle()))
    else:
        print("\nGradle 子模块测试: SKIP（默认跳过；使用 --run-gradle 启用）")

    print("\n== 汇总 ==")
    for label, passed in results:
        if passed is None:
            status = "SKIP"
        elif passed is False:
            status = "FAIL"
        elif passed is True:
            status = "PASS"
        else:
            status = passed
        print(f"{status}  {label}")
    overall = all(passed is not False for _, passed in results)
    print(f"结果: {'PASS' if overall else 'FAIL'}")
    return 0 if overall else 1


if __name__ == "__main__":
    raise SystemExit(main())
