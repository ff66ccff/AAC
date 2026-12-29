"""Open the installed Windows launcher and print only the new game PID to stdout."""

import argparse
import math
import os
from pathlib import Path
import subprocess
import sys
import time

try:
    import psutil
except ImportError:
    psutil = None


PROFILE = "b8396065-74d2-4033-b3f9-406d54f062d2"
LUNAR = Path.home() / ".lunarclient"
MAIN_LOG = LUNAR / "logs/launcher/main.log"
JAVA_NAMES = {"java.exe", "javaw.exe"}


def launch_command(args):
    programs = Path(os.environ["LOCALAPPDATA"]) / "Programs"
    if args.launcher == "cb":
        exe = programs / "cheatbreaker/CheatBreaker.exe"
        flags = ["cheatbreaker://launch?version=1.8.9"]
    else:
        exe = programs / "Lunar Client/Lunar Client.exe"
        flags = ["--launch", PROFILE, "--show-window"]
        if args.lunar_ram_mb is not None:
            url = f"lunarclient://launch?profile={PROFILE}&ram={args.lunar_ram_mb}&showWindow=true"
            flags = ["--", url]
    return [exe] if args.manual else [exe, *flags]


def value(argv, option):
    try:
        return argv[argv.index(option) + 1]
    except (ValueError, IndexError):
        return ""


def lunar_matches(argv, pid):
    # On Windows Lunar can put -cp in CLASSPATH. The profile ID is in main.log,
    # while --launchId on the game command line identifies the launch session.
    session = value(argv, "--launchId")
    data_dir = f"-Dlunar.dataDir={LUNAR}".casefold()
    if not (
        session
        and value(argv, "--version") == "1.8.9"
        and Path(value(argv, "--classpathDir")) == LUNAR / "offline/multiver"
        and any(arg.casefold() == data_dir for arg in argv)
    ):
        return False
    try:
        log = MAIN_LOG.read_text(encoding="utf-8", errors="replace")
    except (FileNotFoundError, PermissionError):
        return False  # Log may be rotating or still being created.
    start = "[Launch] Starting new session (ID: "
    _, found, block = log.rpartition(f"{start}{session})")
    if not found:
        return False
    lines = block.partition(start)[0].splitlines()
    return (any(line.rstrip().endswith(f"* Profile ID: {PROFILE}") for line in lines)
            and any(line.rstrip().endswith(f"* PID: {pid}") for line in lines))


def cb_matches(argv):
    patch = Path(os.environ["APPDATA"]) / "CheatBreaker/downloads/versions/1.8.9/1.8.9.patch"
    try:
        start = argv.index("-cp") + 1
        cp, main_class = argv[start:start + 2]
    except ValueError:
        return False
    return (main_class == "Start" and bool(value(argv, "--launcherVersion"))
            and any(Path(entry) == patch for entry in cp.split(";")))


def java_processes():
    return {proc for proc in psutil.process_iter(["name"])
            if (proc.info["name"] or "").lower() in JAVA_NAMES}


def wait_for_game(launcher, exe, before, timeout):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        matches = []
        for proc in java_processes() - before:
            try:
                argv = proc.cmdline()  # Can contain credentials. Never print it.
                if launcher == "lunar":
                    matched = lunar_matches(argv, proc.pid)
                else:
                    # The offline CB runner uses the same patch. A second-instance
                    # link can be handled by a different, already open renderer.
                    parent = proc.parent() if cb_matches(argv) else None
                    matched = parent is not None and Path(parent.exe()) == exe
                if matched and proc.is_running():
                    matches.append(proc.pid)
            except (psutil.NoSuchProcess, psutil.AccessDenied):
                continue
        if len(matches) > 1:
            raise RuntimeError("Multiple new game JVMs matched. Run one launch at a time.")
        if matches:
            return matches[0]
        time.sleep(max(0, min(0.5, deadline - time.monotonic())))
    raise TimeoutError(f"No matching new {launcher} 1.8.9 JVM within {timeout:g}s. "
                       "Check sign-in, launcher logs and process permissions.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--launcher", required=True, choices=("lunar", "cb"))
    parser.add_argument("--wait-timeout", type=float, default=180, metavar="SECONDS",
                        help="time to wait after starting the launcher (default 180)")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--manual", action="store_true", help="open the UI and wait for you to press Play")
    mode.add_argument("--watch-only", action="store_true", help="only wait for a new official game JVM")
    mode.add_argument("--lunar-ram-mb", type=int, metavar="MB",
                      help="request this much RAM for one Lunar launch (default uses saved settings)")
    args = parser.parse_args()
    if not math.isfinite(args.wait_timeout) or args.wait_timeout <= 0:
        parser.error("--wait-timeout must be a positive, finite number of seconds")
    if args.lunar_ram_mb is not None and (args.launcher != "lunar" or args.lunar_ram_mb < 512):
        parser.error("--lunar-ram-mb requires Lunar and at least 512 MB")
    if sys.platform != "win32" or psutil is None:
        parser.error("Requires Windows and Python with psutil installed")
    if args.lunar_ram_mb and args.lunar_ram_mb > psutil.virtual_memory().total // (1024 * 1024):
        parser.error("--lunar-ram-mb exceeds installed memory")

    command = launch_command(args)
    exe = command[0]
    if not args.watch_only and not exe.is_file():
        parser.error(f"Launcher not found at {exe}")
    if args.launcher == "lunar" and not args.watch_only:
        available = psutil.virtual_memory().available // (1024 * 1024)
        heap = f"requesting {args.lunar_ram_mb} MB" if args.lunar_ram_mb else "using saved RAM settings"
        print(f"Lunar {heap} with {available} MiB available.", file=sys.stderr)
    before = java_processes()
    if not args.watch_only:
        subprocess.Popen(command, cwd=exe.parent, stdin=subprocess.DEVNULL,
                         stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    print(f"Waiting for a new {args.launcher} 1.8.9 JVM...", file=sys.stderr)
    print(wait_for_game(args.launcher, exe, before, args.wait_timeout))


if __name__ == "__main__":
    try:
        main()
    except (OSError, RuntimeError) as exc:
        sys.exit(str(exc))
    except KeyboardInterrupt:
        sys.exit(130)
