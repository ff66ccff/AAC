#!/usr/bin/env python3
"""Collect Minecraft library jars from a version JSON file."""

import argparse
import json
import os
import re
from pathlib import Path


def normalize_os(value):
    value = str(value).lower()
    if value in ("osx", "darwin", "mac"):
        return "macos"
    return value


def normalize_arch(value):
    value = str(value).lower()
    if value in ("amd64", "x64", "64", "x86-64"):
        return "x86_64"
    if value in ("i386", "i486", "i586", "i686", "32"):
        return "x86"
    return value


def default_os():
    if os.name == "nt":
        return "windows"
    try:
        system_name = os.uname().sysname.lower()
    except AttributeError:
        system_name = ""
    return "macos" if system_name.startswith("darwin") else "linux"


def default_arch():
    value = os.environ.get("PROCESSOR_ARCHITEW6432")
    if not value:
        value = os.environ.get("PROCESSOR_ARCHITECTURE")
    if value and "64" not in value:
        return "x86"
    return "x86_64"


def absolute_path(value):
    return os.path.abspath(os.path.normpath(os.fspath(value)))


def coordinate_path(name, classifier=None):
    parts = str(name).split(":")
    if len(parts) not in (3, 4) or any(not part for part in parts[:3]):
        raise ValueError("library name must be group:artifact:version[:classifier]: " + str(name))

    group, artifact, version = parts[:3]
    if classifier is None and len(parts) == 4:
        classifier = parts[3]

    filename = artifact + "-" + version
    if classifier:
        filename += "-" + classifier
    filename += ".jar"
    return os.path.join(group.replace(".", os.sep), artifact, version, filename)


def substitute_arch(classifier, arch):
    return str(classifier).replace("${arch}", "64" if arch == "x86_64" else "32")


def rule_matches(rule, current_os, current_arch):
    if not isinstance(rule, dict):
        return False
    os_rule = rule.get("os")
    if not isinstance(os_rule, dict):
        return True

    rule_os = os_rule.get("name")
    if rule_os is not None and normalize_os(rule_os) != current_os:
        return False

    rule_arch = os_rule.get("arch")
    if rule_arch is not None and normalize_arch(rule_arch) != current_arch:
        return False

    return True


def library_allowed(library, current_os, current_arch):
    rules = library.get("rules")
    if not rules:
        return True

    # A rule list starts denied. An OS-specific allow must match this OS.
    allowed = False
    for rule in rules:
        if rule_matches(rule, current_os, current_arch):
            allowed = rule.get("action") == "allow"
    return allowed


def version_libraries(version, patch_ids):
    if not patch_ids:
        return version.get("libraries", [])

    # HMCL keeps the original game libraries alongside each loader's additions.
    patches = {patch["id"]: patch for patch in version.get("patches", [])}
    libraries = []
    for patch_id in patch_ids:
        if patch_id not in patches:
            raise ValueError("version JSON has no patch: " + patch_id)
        libraries.extend(patches[patch_id]["libraries"])
    return libraries


def library_relative_path(library, use_downloads_path, arch):
    if use_downloads_path:
        downloads = library.get("downloads")
        if isinstance(downloads, dict):
            artifact = downloads.get("artifact")
            if isinstance(artifact, dict) and artifact.get("path"):
                return os.fspath(artifact["path"])
    return coordinate_path(library["name"])


def native_relative_path(library, current_os, arch):
    natives = library.get("natives")
    if not isinstance(natives, dict):
        return None

    classifier = natives.get(current_os)
    if classifier is None and current_os == "macos":
        classifier = natives.get("osx")
    if classifier is None:
        return None

    classifier = substitute_arch(classifier, arch)
    return coordinate_path(library["name"], classifier)


def warning_missing(path):
    print("WARN missing jar: " + path, file=os.sys.stderr)


def collect(args):
    version_json = Path(args.version_json)
    libraries_dir = absolute_path(args.libraries_dir)
    entries = []
    missing = 0
    total_bytes = 0
    included_libraries = 0
    natives = 0

    with version_json.open("r", encoding="utf-8-sig") as handle:
        version = json.load(handle)

    seen = set()
    for library in version_libraries(version, args.patch):
        if not isinstance(library, dict) or not library.get("name"):
            continue
        if not library_allowed(library, args.os_name, args.arch):
            continue

        relative_path = library_relative_path(library, args.use_downloads_path, args.arch)
        library_path = absolute_path(os.path.join(libraries_dir, relative_path))
        # Native platform entries can have only classifier jars installed.
        # In 1.8.9 even the advertised plain LWJGL platform jar is an empty ZIP.
        exists = os.path.isfile(library_path)
        if library_path not in seen and (exists or not library.get("natives")):
            seen.add(library_path)
            entries.append(library_path)
            included_libraries += 1
            if exists:
                total_bytes += os.path.getsize(library_path)
            else:
                warning_missing(library_path)
                missing += 1

        native_path = native_relative_path(library, args.os_name, args.arch)
        if native_path is not None:
            native_path = absolute_path(os.path.join(libraries_dir, native_path))
            entries.append("# natives " + native_path)
            natives += 1
            if os.path.isfile(native_path):
                total_bytes += os.path.getsize(native_path)
            else:
                warning_missing(native_path)
                missing += 1

    if args.client_jar:
        client_path = absolute_path(args.client_jar)
        entries.append(client_path)
        if os.path.isfile(client_path):
            total_bytes += os.path.getsize(client_path)
        else:
            warning_missing(client_path)
            missing += 1

    for extra in args.extra:
        extra_path = absolute_path(extra)
        entries.append(extra_path)
        if os.path.isfile(extra_path):
            total_bytes += os.path.getsize(extra_path)
        else:
            warning_missing(extra_path)
            missing += 1

    output_path = Path(args.out)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    with output_path.open("w", encoding="utf-8", newline="\n") as handle:
        for entry in entries:
            handle.write(entry + "\n")

    print(
        "included libraries: {0}, natives: {1}, missing: {2}, total bytes: {3}".format(
            included_libraries, natives, missing, total_bytes
        )
    )
    return 1 if args.strict and missing else 0


def build_parser():
    parser = argparse.ArgumentParser(description="Collect a Minecraft classpath from a version JSON file.")
    parser.add_argument("--version-json", required=True, help="path to the version JSON")
    parser.add_argument("--libraries-dir", required=True, help="Minecraft libraries directory")
    parser.add_argument("--client-jar", help="optional client jar")
    parser.add_argument("--out", required=True, help="classpath output file")
    parser.add_argument("--patch", action="append", default=[],
                        help="select an HMCL patch by id, repeat in classpath order (e.g. --patch game)")
    parser.add_argument("--os", dest="os_name", choices=("windows", "linux", "macos"), default=default_os())
    parser.add_argument("--arch", choices=("x86_64", "x86"), default=default_arch())
    parser.add_argument("--extra", action="append", default=[], help="extra jar; may be repeated")
    parser.add_argument("--use-downloads-path", action="store_true", help="prefer downloads.artifact.path")
    parser.add_argument("--strict", action="store_true", help="exit nonzero when any jar is missing")
    return parser


def main():
    parser = build_parser()
    args = parser.parse_args()
    try:
        return collect(args)
    except (KeyError, OSError, ValueError, json.JSONDecodeError, re.error) as error:
        print("ERROR: " + str(error), file=os.sys.stderr)
        return 2


if __name__ == "__main__":
    raise SystemExit(main())
