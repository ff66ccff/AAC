#!/usr/bin/env python3
"""Validate golden files against a small, reusable JSON baseline."""

from __future__ import annotations

import argparse
import hashlib
import json
import math
import re
from dataclasses import dataclass
from pathlib import Path
from typing import Any, Mapping


EXIT_PASS = 0
EXIT_GATE_FAILURE = 1
EXIT_CONFIG_ERROR = 2

_SHA256_RE = re.compile(r"^[0-9a-fA-F]{64}$")
_SIZE_KEYS = {"min", "max"}
_FILE_KEYS = {"sha256", "size", "metrics"}


class BaselineError(ValueError):
    """Raised when the baseline or checker inputs cannot be used."""


@dataclass(frozen=True)
class Finding:
    """One gate violation found while checking a golden file."""

    kind: str
    path: str
    detail: str


def _is_number(value: Any) -> bool:
    return (
        isinstance(value, (int, float))
        and not isinstance(value, bool)
        and math.isfinite(value)
    )


def _is_non_negative_integer(value: Any) -> bool:
    return isinstance(value, int) and not isinstance(value, bool) and value >= 0


def _validate_relative_path(value: Any, label: str) -> str:
    if not isinstance(value, str) or not value.strip():
        raise BaselineError(f"{label} must be a non-empty relative path")
    path = Path(value)
    if path.is_absolute() or path == Path(".") or ".." in path.parts:
        raise BaselineError(f"{label} must stay inside the golden directory")
    return value


def _validate_size_spec(value: Any, label: str) -> None:
    if _is_non_negative_integer(value):
        return
    if not isinstance(value, Mapping) or not value:
        raise BaselineError(f"{label} must be a non-negative integer or min/max object")
    unknown = set(value) - _SIZE_KEYS
    if unknown:
        raise BaselineError(f"{label} has unsupported keys: {', '.join(sorted(unknown))}")
    for key, bound in value.items():
        if not _is_non_negative_integer(bound):
            raise BaselineError(f"{label}.{key} must be a non-negative integer")
    if "min" in value and "max" in value and value["min"] > value["max"]:
        raise BaselineError(f"{label}.min cannot exceed {label}.max")


def _validate_threshold(value: Any, label: str) -> None:
    if _is_number(value):
        return
    if not isinstance(value, Mapping) or not value:
        raise BaselineError(f"{label} must be a number or min/max object")
    unknown = set(value) - _SIZE_KEYS
    if unknown:
        raise BaselineError(f"{label} has unsupported keys: {', '.join(sorted(unknown))}")
    for key, bound in value.items():
        if not _is_number(bound):
            raise BaselineError(f"{label}.{key} must be a finite number")
    if "min" in value and "max" in value and value["min"] > value["max"]:
        raise BaselineError(f"{label}.min cannot exceed {label}.max")


def _validate_baseline(value: Any) -> dict[str, Any]:
    if not isinstance(value, Mapping):
        raise BaselineError("top-level JSON value must be an object")
    files = value.get("files")
    if not isinstance(files, Mapping) or not files:
        raise BaselineError("baseline must contain a non-empty 'files' object")

    for relative_path, specification in files.items():
        relative_path = _validate_relative_path(relative_path, "file name")
        if not isinstance(specification, Mapping):
            raise BaselineError(f"files.{relative_path} must be an object")
        unknown = set(specification) - _FILE_KEYS
        if unknown:
            raise BaselineError(
                f"files.{relative_path} has unsupported keys: {', '.join(sorted(unknown))}"
            )
        if "sha256" in specification:
            digest = specification["sha256"]
            if not isinstance(digest, str) or not _SHA256_RE.fullmatch(digest):
                raise BaselineError(f"files.{relative_path}.sha256 must be 64 hex characters")
        if "size" in specification:
            _validate_size_spec(specification["size"], f"files.{relative_path}.size")
        metrics = specification.get("metrics", {})
        if not isinstance(metrics, Mapping):
            raise BaselineError(f"files.{relative_path}.metrics must be an object")
        for metric_path, threshold in metrics.items():
            if not isinstance(metric_path, str) or not metric_path.strip():
                raise BaselineError(f"files.{relative_path}.metrics has an invalid path")
            _validate_threshold(
                threshold,
                f"files.{relative_path}.metrics.{metric_path}",
            )

    return dict(value)


def load_baseline(path: str | Path) -> dict[str, Any]:
    """Load and validate a baseline JSON file for reuse by other checks."""

    baseline_path = Path(path)
    try:
        text = baseline_path.read_text(encoding="utf-8")
    except OSError as exc:
        raise BaselineError(f"cannot read baseline {baseline_path.name}: {exc}") from exc
    try:
        value = json.loads(text)
    except json.JSONDecodeError as exc:
        raise BaselineError(f"invalid JSON in baseline {baseline_path.name}: {exc.msg}") from exc
    return _validate_baseline(value)


def _resolve_artifact(golden_dir: Path, relative_path: str) -> Path:
    root = golden_dir.resolve()
    candidate = (root / relative_path).resolve()
    try:
        candidate.relative_to(root)
    except ValueError as exc:
        raise BaselineError(
            f"file {relative_path} resolves outside the golden directory"
        ) from exc
    return candidate


def _get_json_value(document: Any, path: str) -> Any:
    current = document
    for component in path.split("."):
        if isinstance(current, Mapping) and component in current:
            current = current[component]
        elif isinstance(current, list) and component.isdigit():
            index = int(component)
            if index >= len(current):
                raise KeyError(path)
            current = current[index]
        else:
            raise KeyError(path)
    return current


def _check_size(relative_path: str, actual: int, expected: Any) -> list[Finding]:
    if isinstance(expected, int):
        if actual != expected:
            return [Finding("SIZE", relative_path, f"expected={expected}, actual={actual}")]
        return []
    findings = []
    if "min" in expected and actual < expected["min"]:
        findings.append(
            Finding("SIZE", relative_path, f"actual={actual} below minimum={expected['min']}")
        )
    if "max" in expected and actual > expected["max"]:
        findings.append(
            Finding("SIZE", relative_path, f"actual={actual} above maximum={expected['max']}")
        )
    return findings


def _check_threshold(relative_path: str, metric_path: str, actual: Any, expected: Any) -> list[Finding]:
    if not _is_number(actual):
        return [
            Finding(
                "CORRUPT",
                relative_path,
                f"metric {metric_path} must be numeric, got {type(actual).__name__}",
            )
        ]
    if _is_number(expected):
        if actual != expected:
            return [
                Finding(
                    "LIMIT",
                    relative_path,
                    f"metric {metric_path} expected={expected}, actual={actual}",
                )
            ]
        return []
    findings = []
    if "min" in expected and actual < expected["min"]:
        findings.append(
            Finding(
                "LIMIT",
                relative_path,
                f"metric {metric_path} actual={actual} below minimum={expected['min']}",
            )
        )
    if "max" in expected and actual > expected["max"]:
        findings.append(
            Finding(
                "LIMIT",
                relative_path,
                f"metric {metric_path} actual={actual} above maximum={expected['max']}",
            )
        )
    return findings


def check_gates(golden_dir: str | Path, baseline: Mapping[str, Any]) -> list[Finding]:
    """Check the files described by a validated baseline and return violations."""

    root = Path(golden_dir)
    if not root.is_dir():
        raise BaselineError(f"golden directory does not exist: {root}")
    baseline = _validate_baseline(baseline)
    findings: list[Finding] = []

    for relative_path, specification in sorted(baseline["files"].items()):
        artifact = _resolve_artifact(root, relative_path)
        if not artifact.exists():
            findings.append(Finding("MISSING", relative_path, "file does not exist"))
            continue
        if not artifact.is_file():
            findings.append(Finding("CORRUPT", relative_path, "expected a regular file"))
            continue
        try:
            content = artifact.read_bytes()
        except OSError as exc:
            findings.append(Finding("CORRUPT", relative_path, f"cannot read file: {exc}"))
            continue

        if "sha256" in specification:
            actual_digest = hashlib.sha256(content).hexdigest()
            if actual_digest.lower() != specification["sha256"].lower():
                findings.append(
                    Finding(
                        "HASH",
                        relative_path,
                        f"expected={specification['sha256']}, actual={actual_digest}",
                    )
                )
        if "size" in specification:
            findings.extend(_check_size(relative_path, len(content), specification["size"]))

        metrics = specification.get("metrics", {})
        if not metrics:
            continue
        try:
            document = json.loads(content.decode("utf-8"))
        except UnicodeDecodeError:
            findings.append(Finding("CORRUPT", relative_path, "invalid UTF-8 JSON"))
            continue
        except json.JSONDecodeError as exc:
            findings.append(Finding("CORRUPT", relative_path, f"invalid JSON: {exc.msg}"))
            continue

        for metric_path, threshold in sorted(metrics.items()):
            try:
                actual = _get_json_value(document, metric_path)
            except KeyError:
                findings.append(
                    Finding("MISSING", relative_path, f"metric {metric_path} is missing")
                )
                continue
            findings.extend(_check_threshold(relative_path, metric_path, actual, threshold))

    return findings


def _build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        description="Check golden files against a JSON quality-gate baseline."
    )
    parser.add_argument("--golden-dir", required=True, type=Path, help="directory to scan")
    parser.add_argument("--baseline", required=True, type=Path, help="baseline JSON file")
    parser.add_argument(
        "--warn-only",
        action="store_true",
        help="report gate violations as warnings and return success",
    )
    return parser


def _print_report(
    findings: list[Finding], file_count: int, warn_only: bool
) -> None:
    print("Quality gates")
    print(f"- files checked: {file_count} file(s)")
    if findings:
        prefix = "WARN " if warn_only else ""
        for finding in findings:
            print(f"{prefix}{finding.kind} {finding.path}: {finding.detail}")
        if warn_only:
            print(f"result: PASS (warn-only, {len(findings)} warning(s))")
        else:
            print(f"result: FAIL ({len(findings)} issue(s))")
    else:
        print("result: PASS")


def main(argv: list[str] | None = None) -> int:
    parser = _build_parser()
    args = parser.parse_args(argv)
    try:
        baseline = load_baseline(args.baseline)
        findings = check_gates(args.golden_dir, baseline)
    except BaselineError as exc:
        print(f"CONFIG ERROR: {exc}")
        return EXIT_CONFIG_ERROR

    _print_report(findings, len(baseline["files"]), args.warn_only)
    if findings and not args.warn_only:
        return EXIT_GATE_FAILURE
    return EXIT_PASS


if __name__ == "__main__":
    raise SystemExit(main())
