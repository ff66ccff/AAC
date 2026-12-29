#!/usr/bin/env python3
"""Verify the contents and manifest of the AAC agent shadow JAR."""

from __future__ import annotations

import argparse
import re
import zipfile
from pathlib import Path


ROOT = Path(__file__).resolve().parent.parent
DEFAULT_JAR = ROOT / "modules" / "aac-agent" / "build" / "libs" / "aac-agent.jar"
EXPECTED_ENTRY_CLASS = "dev.aac.agent.AacAgent"
SOURCE_FILES = {
    "AacAgent": "modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java",
    "Hooks": "modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java",
    "GameRuntime": "modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java",
    "CoreBridge": "modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java",
    "VanillaBridge": "modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java",
    "CbBridge": "modules/aac-game/src/main/java/dev/aac/game/CbBridge.java",
}
TEST_CLASS_RE = re.compile(r"(?:^|/)[^/]*Test(?:\$[^/]*)?\.class$")


def parse_manifest(raw: bytes) -> dict[str, str]:
    """Parse a JAR manifest, including RFC 822-style continuation lines."""

    text = raw.decode("utf-8", errors="replace")
    fields: dict[str, str] = {}
    current_name: str | None = None
    for line in text.splitlines():
        if line.startswith(" ") and current_name is not None:
            fields[current_name] += line[1:]
            continue
        if not line or ":" not in line:
            current_name = None
            continue
        name, value = line.split(":", 1)
        current_name = name.strip()
        fields[current_name] = value.lstrip()
    return fields


def class_path_from_source(class_name: str, source_file: str) -> str:
    """Build the expected class entry from the package declaration in its source."""

    source_path = ROOT / source_file
    try:
        source = source_path.read_text(encoding="utf-8")
    except (OSError, UnicodeError):
        package = "dev.aac.agent" if class_name in {"AacAgent", "Hooks"} else "dev.aac.game"
        return f"{package.replace('.', '/')}/{class_name}.class"
    match = re.search(r"\bpackage\s+([A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)*)\s*;", source)
    if match is None:
        return f"{class_name}.class"
    return f"{match.group(1).replace('.', '/')}/{class_name}.class"


def verify_jar(jar_path: Path) -> int:
    if not jar_path.is_file():
        print(f"FAIL: JAR 不存在: {jar_path}")
        print("请先执行: .\\gradlew.bat :aac-agent:shadowJar")
        return 1

    failures: list[str] = []
    try:
        with zipfile.ZipFile(jar_path) as jar:
            names = jar.namelist()
            manifest_name = next(
                (name for name in names if name.upper() == "META-INF/MANIFEST.MF"),
                None,
            )
            manifest = parse_manifest(jar.read(manifest_name)) if manifest_name else {}

            for field in ("Premain-Class", "Agent-Class"):
                actual = manifest.get(field)
                if actual != EXPECTED_ENTRY_CLASS:
                    failures.append(
                        f"manifest {field} 缺失或错误: 期望 {EXPECTED_ENTRY_CLASS}，实际 {actual or '<缺失>'}"
                    )

            retransformation = manifest.get("Can-Retransform-Classes")
            if retransformation is None:
                print("INFO: manifest 未设置 Can-Retransform-Classes，按可选项跳过")
            elif retransformation.lower() != "true":
                failures.append(
                    "manifest Can-Retransform-Classes 错误: "
                    f"期望 true，实际 {retransformation}"
                )

            required_entries = [
                class_path_from_source(class_name, source_file)
                for class_name, source_file in SOURCE_FILES.items()
            ]
            missing_entries = [entry for entry in required_entries if entry not in names]
            for entry in missing_entries:
                failures.append(f"缺少类文件: {entry}")

            java_entries = sorted(name for name in names if name.lower().endswith(".java"))
            if java_entries:
                failures.append("JAR 包含 .java 源文件: " + ", ".join(java_entries))

            test_entries = sorted(name for name in names if TEST_CLASS_RE.search(name))
            if test_entries:
                failures.append("JAR 包含明显的 *Test.class: " + ", ".join(test_entries))
    except (OSError, zipfile.BadZipFile, KeyError) as exc:
        print(f"FAIL: 无法读取 JAR {jar_path}: {exc}")
        return 1

    if failures:
        print(f"FAIL: {jar_path}")
        for failure in failures:
            print(f"- {failure}")
        return 1

    print("PASS: agent JAR 验证通过")
    print(f"JAR: {jar_path}")
    print(f"大小: {jar_path.stat().st_size} bytes")
    print(f"条目数: {len(names)}")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="验证 AAC agent shadow JAR 的 manifest 和内容。")
    parser.add_argument(
        "--jar",
        type=Path,
        default=DEFAULT_JAR,
        help="待验证的 JAR 路径（默认: modules/aac-agent/build/libs/aac-agent.jar）",
    )
    args = parser.parse_args()
    jar_path = args.jar if args.jar.is_absolute() else (Path.cwd() / args.jar).resolve()
    return verify_jar(jar_path)


if __name__ == "__main__":
    raise SystemExit(main())
