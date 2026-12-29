#!/usr/bin/env python3
"""Compile and run the small Java Attach API helper for a running JVM."""

import argparse
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys


TOOLS_DIR = Path(__file__).resolve().parent
REPO_ROOT = TOOLS_DIR.parent
SOURCE = TOOLS_DIR / "attach" / "Attach.java"
BUILD_DIR = TOOLS_DIR / "attach" / "build"
DEFAULT_JAR = REPO_ROOT / "modules" / "aac-agent" / "build" / "libs" / "aac-agent.jar"
DEFAULT_JAVA = Path(r"D:\jdk17\bin\java.exe")


def executable_path(value):
    path = Path(value)
    if path.parent != Path('.') or path.is_absolute():
        return path if path.is_file() else None
    found = shutil.which(str(path))
    return Path(found) if found else None


def tools_jar(java):
    java_path = executable_path(java)
    if not java_path:
        return None
    candidate = java_path.parent.parent / "lib" / "tools.jar"
    return candidate if candidate.is_file() else None


def pid_exists(pid):
    if pid <= 0:
        return False
    if os.name == "nt":
        try:
            result = subprocess.run(
                ["tasklist", "/FI", "PID eq %d" % pid, "/FO", "CSV", "/NH"],
                capture_output=True,
                text=True,
                encoding="mbcs",
                errors="replace",
                check=False,
            )
            if result.returncode == 0:
                return bool(re.search(r'^"[^"]+","%d",' % pid, result.stdout, re.MULTILINE))
        except OSError:
            pass
    try:
        os.kill(pid, 0)
        return True
    except PermissionError:
        return True
    except (ProcessLookupError, OSError):
        return False


def resolve_executable(value, label):
    resolved = executable_path(value)
    if not resolved:
        print("error: %s executable not found: %s" % (label, value), file=sys.stderr)
        return None
    return resolved


def compile_needed():
    # Always recompile when javac is available: a stale Attach.class built by a newer JDK
    # fails on the older java launcher with UnsupportedClassVersionError.
    return True


def compile_helper(javac, java):
    BUILD_DIR.mkdir(parents=True, exist_ok=True)
    command = [str(javac)]
    java_tools = tools_jar(java)
    if java_tools:
        command += ["-cp", str(java_tools)]
    command += ["-d", str(BUILD_DIR), str(SOURCE)]
    print("compiling:", " ".join(command), flush=True)
    try:
        result = subprocess.run(command, cwd=str(REPO_ROOT), check=False)
    except OSError as exc:
        print("error: failed to start javac: %s" % exc, file=sys.stderr)
        return 1
    if result.returncode != 0:
        print("compile failed (exit code %d)" % result.returncode, file=sys.stderr)
    return result.returncode


def main(argv=None):
    parser = argparse.ArgumentParser(description="Hot-attach the AAC agent to a running JVM.")
    parser.add_argument("--pid", type=int, required=True, help="target JVM process ID")
    parser.add_argument("--jar", default=str(DEFAULT_JAR), help="agent JAR path")
    parser.add_argument("--java", default=str(DEFAULT_JAVA), help="Java executable used to run Attach")
    parser.add_argument("--javac", default=None, help="javac executable; defaults beside --java")
    parser.add_argument("--args", default=None, help="optional agent arguments")
    parser.add_argument("--native", action="store_true",
                        help="skip the Attach API and use the native JVMTI injector directly")
    parser.add_argument("--no-native", action="store_true",
                        help="do not fall back to the native JVMTI injector when the Attach API is disabled")
    args = parser.parse_args(argv)

    if not pid_exists(args.pid):
        print("error: process does not exist: %d" % args.pid, file=sys.stderr)
        return 2

    agent_jar = Path(args.jar).expanduser().resolve()
    if not agent_jar.is_file():
        print("error: agent JAR does not exist: %s" % agent_jar, file=sys.stderr)
        return 2

    java = resolve_executable(args.java, "java")
    if not java:
        return 2
    javac_value = args.javac or str(java.with_name("javac.exe" if os.name == "nt" else "javac"))
    javac = resolve_executable(javac_value, "javac")
    if not javac:
        return 2

    if args.native:
        sys.path.insert(0, str(TOOLS_DIR))
        import native_inject
        code, _ = native_inject.inject(args.pid, agent_jar)
        return code

    if not SOURCE.is_file():
        print("error: Attach.java does not exist: %s" % SOURCE, file=sys.stderr)
        return 2
    if compile_needed():
        compile_code = compile_helper(javac, java)
        if compile_code:
            return compile_code

    classpath = [str(BUILD_DIR)]
    java_tools = tools_jar(java)
    if java_tools:
        classpath.append(str(java_tools))
    command = [str(java), "-cp", os.pathsep.join(classpath), "Attach", str(args.pid), str(agent_jar)]
    if args.args is not None:
        command.append(args.args)
    print("running:", " ".join(command), flush=True)
    try:
        result = subprocess.run(command, cwd=str(REPO_ROOT), check=False,
                                capture_output=True, text=True,
                                encoding="mbcs" if os.name == "nt" else "utf-8", errors="replace")
    except OSError as exc:
        print("error: failed to start java: %s" % exc, file=sys.stderr)
        return 1
    if result.stdout:
        print(result.stdout.rstrip(), flush=True)
    if result.stderr:
        print(result.stderr.rstrip(), file=sys.stderr)
    print("attach helper exit code: %d" % result.returncode, flush=True)
    text = (result.stdout or "") + (result.stderr or "")
    attach_disabled = ("AttachNotSupportedException" in text
                       or "does not support the attach mechanism" in text)
    if result.returncode != 0 and attach_disabled and not args.no_native:
        print("Attach API rejected by target JVM; falling back to native JVMTI injection", flush=True)
        sys.path.insert(0, str(TOOLS_DIR))
        import native_inject
        code, _ = native_inject.inject(args.pid, agent_jar)
        return code
    return result.returncode


if __name__ == "__main__":
    sys.exit(main())
