#!/usr/bin/env python3
"""Build and run the AAC native injector (JVMTI) for a running Java game process.

Use this when the Attach API is unavailable, e.g. a Lunar Home-launched JVM started with
-XX:+DisableAttachMechanism. The tool compiles tools/native_injector/aac_inject.cpp
(helper DLL) and injector.cpp (launcher exe) with MinGW g++ when sources are newer than
the binaries, then runs Injector.exe --pid <pid> --dll <dll> --jar <agent.jar>. The DLL
attaches with JNI_GetCreatedJavaVMs + JVMTI, appends the agent JAR to the bootstrap
search path, calls AacAgent.nativeAttach and retransforms the loaded target classes.

Examples:
  python tools/native_inject.py --pid 12345
  python tools/native_inject.py --pid 12345 --jar modules/aac-agent/build/libs/aac-agent.jar
  python tools/native_inject.py --build-only
"""
import argparse
import os
import shutil
import subprocess
import sys
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
REPO_ROOT = TOOLS_DIR.parent
SRC_DIR = TOOLS_DIR / "native_injector"
BUILD_DIR = SRC_DIR / "build"
DLL_SRC = SRC_DIR / "aac_inject.cpp"
EXE_SRC = SRC_DIR / "injector.cpp"
DLL = BUILD_DIR / "aac_inject.dll"
EXE = BUILD_DIR / "Injector.exe"
LOG = BUILD_DIR / "aac_inject.log"
DEFAULT_JAR = REPO_ROOT / "modules" / "aac-agent" / "build" / "libs" / "aac-agent.jar"
DEFAULT_GXX = os.environ.get("AAC_GXX", r"D:\mingw64\bin\g++.exe")
DEFAULT_JDK_INCLUDE = os.environ.get("AAC_JDK_INCLUDE", r"D:\jdk17\include")


def _find_gxx():
    candidate = Path(DEFAULT_GXX)
    if candidate.is_file():
        return candidate
    found = shutil.which("g++")
    return Path(found) if found else None


def _jdk_includes():
    inc = Path(DEFAULT_JDK_INCLUDE)
    if not (inc / "jni.h").is_file():
        # Try JAVA_HOME if the default is not present.
        java_home = os.environ.get("JAVA_HOME")
        if java_home and (Path(java_home) / "include" / "jni.h").is_file():
            inc = Path(java_home) / "include"
    return [str(inc), str(inc / "win32")]


def needs_build():
    if not DLL.is_file() or not EXE.is_file():
        return True
    dll_mtime = DLL.stat().st_mtime
    exe_mtime = EXE.stat().st_mtime
    return (DLL_SRC.stat().st_mtime > dll_mtime) or (EXE_SRC.stat().st_mtime > exe_mtime)


def build(force=False):
    """Compiles the helper DLL and injector exe. Returns (dll, exe) or raises RuntimeError."""
    if not force and not needs_build():
        return DLL, EXE
    gxx = _find_gxx()
    if not gxx:
        raise RuntimeError("g++ not found (set AAC_GXX or install MinGW-w64)")
    inc_jdk, inc_win = _jdk_includes()
    if not Path(inc_jdk, "jni.h").is_file():
        raise RuntimeError("JDK headers not found at %s (set AAC_JDK_INCLUDE)" % inc_jdk)
    BUILD_DIR.mkdir(parents=True, exist_ok=True)
    common = [str(gxx), "-O2", "-std=c++17", "-DUNICODE", "-D_UNICODE",
              "-static", "-static-libgcc", "-static-libstdc++"]
    dll_cmd = [str(gxx), "-shared", "-O2", "-std=c++17", "-DUNICODE", "-D_UNICODE",
               "-I", inc_jdk, "-I", inc_win, str(DLL_SRC), "-o", str(DLL),
               "-static", "-static-libgcc", "-static-libstdc++"]
    exe_cmd = common + ["-municode", str(EXE_SRC), "-o", str(EXE)]
    print("building:", " ".join(dll_cmd), flush=True)
    result = subprocess.run(dll_cmd, cwd=str(REPO_ROOT), check=False)
    if result.returncode != 0:
        raise RuntimeError("g++ failed to build %s (exit %d)" % (DLL, result.returncode))
    print("building:", " ".join(exe_cmd), flush=True)
    result = subprocess.run(exe_cmd, cwd=str(REPO_ROOT), check=False)
    if result.returncode != 0:
        raise RuntimeError("g++ failed to build %s (exit %d)" % (EXE, result.returncode))
    return DLL, EXE


def pid_exists(pid):
    if pid <= 0:
        return False
    if os.name == "nt":
        try:
            out = subprocess.run(["tasklist", "/FI", "PID eq %d" % pid, "/FO", "CSV", "/NH"],
                                 capture_output=True, text=True, encoding="mbcs", errors="replace")
            return ('"%d"' % pid) in out.stdout
        except OSError:
            pass
    try:
        os.kill(pid, 0)
        return True
    except OSError:
        return False


def inject(pid, jar=None, build_first=True, timeout=30):
    """Injects the agent into pid. Returns (exit_code, log_text)."""
    jar_path = Path(jar).expanduser().resolve() if jar else DEFAULT_JAR
    if not jar_path.is_file():
        print("error: agent JAR does not exist: %s" % jar_path, file=sys.stderr)
        return 2, ""
    if not pid_exists(pid):
        print("error: process does not exist: %d" % pid, file=sys.stderr)
        return 2, ""
    if build_first:
        try:
            dll, exe = build()
        except RuntimeError as exc:
            print("error: %s" % exc, file=sys.stderr)
            return 1, ""
    else:
        dll, exe = DLL, EXE
        if not dll.is_file() or not exe.is_file():
            print("error: native injector binaries missing; build first", file=sys.stderr)
            return 1, ""
    if LOG.is_file():
        try:
            LOG.unlink()
        except OSError:
            pass
    cmd = [str(exe), "--pid", str(pid), "--dll", str(dll), "--jar", str(jar_path)]
    print("running:", " ".join(cmd), flush=True)
    try:
        result = subprocess.run(cmd, cwd=str(REPO_ROOT), capture_output=True, text=True,
                                encoding="utf-8", errors="replace", timeout=timeout + 30)
    except subprocess.TimeoutExpired:
        print("error: Injector.exe timed out", file=sys.stderr)
        return 1, ""
    except OSError as exc:
        print("error: failed to start Injector.exe: %s" % exc, file=sys.stderr)
        return 1, ""
    if result.stdout:
        print(result.stdout.rstrip())
    if result.stderr:
        print(result.stderr.rstrip(), file=sys.stderr)
    log_text = LOG.read_text(encoding="utf-8", errors="replace") if LOG.is_file() else ""
    print("native injector exit code: %d" % result.returncode, flush=True)
    return result.returncode, log_text


def main(argv=None):
    ap = argparse.ArgumentParser(description="Native JVMTI injection for a running JVM (bypasses Attach API).")
    ap.add_argument("--pid", type=int, help="target JVM process id")
    ap.add_argument("--jar", default=str(DEFAULT_JAR), help="agent JAR path")
    ap.add_argument("--build-only", action="store_true", help="build the DLL and Injector.exe, then exit")
    ap.add_argument("--force-build", action="store_true", help="rebuild even when sources are unchanged")
    args = ap.parse_args(argv)
    if args.build_only:
        try:
            dll, exe = build(force=args.force_build)
        except RuntimeError as exc:
            print("error: %s" % exc, file=sys.stderr)
            return 1
        print("built: %s" % dll)
        print("built: %s" % exe)
        return 0
    if not args.pid:
        ap.error("--pid is required unless --build-only is given")
    code, _ = inject(args.pid, args.jar, build_first=True)
    return code


if __name__ == "__main__":
    sys.exit(main())
