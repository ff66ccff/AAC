#!/usr/bin/env python3
"""Launch Lunar Client 1.8.9 offline (Genesis) for AAC integration tests.

Lunar's online launcher requires an account and downloads a JRE; for automated checks the
cached offline "multiver" directory can be started directly with a JDK 17+ runtime:

  python tools/run_lunar_1889.py --seconds 40 \
      --jvm-arg=-javaagent:E:\\AAC\\modules\\aac-agent\\build\\libs\\aac-agent.jar

With ``--seconds 0`` the script prints the PID and returns while the game keeps running, so
the AAC launcher can hot-attach to it.

The cache location defaults to ``%USERPROFILE%\\.lunarclient\\offline\\multiver`` and can be
overridden with ``--dir``. ``--java`` defaults to ``%JAVA_HOME%\\bin\\java.exe``.
"""
import argparse
import os
import subprocess
import sys
import time

ICHOR_CLASS_PATH = ",".join([
    "lunar.jar",
    "legacy-0.1.0-SNAPSHOT-all-nomappings.jar",
    "lunar-lang.jar",
    "lunar-emote.jar",
    "lunar-platform-mappings-v1_8.jar",
    "common-0.1.0-SNAPSHOT-all-nomappings.jar",
    "common-0.1.0-SNAPSHOT-all.jar",
    "genesis-0.1.0-SNAPSHOT-all.jar",
    "optifine-0.1.0-SNAPSHOT-all.jar",
])


def default_dir():
    return os.path.join(os.environ.get("USERPROFILE", os.path.expanduser("~")),
                        ".lunarclient", "offline", "multiver")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", default=default_dir())
    ap.add_argument("--java", default=os.path.join(os.environ.get("JAVA_HOME", r"D:\jdk17"), "bin", "java.exe"))
    ap.add_argument("--version", default="1.8.9")
    ap.add_argument("--username", default="Dev")
    ap.add_argument("--game-dir", default=r"D:\Minecraft\.minecraft")
    ap.add_argument("--assets", default=r"C:\Users\66ccff\.lunarclient\shared\assets")
    ap.add_argument("--asset-index", default="1.8")
    ap.add_argument("--natives", default="")
    ap.add_argument("--jvm-arg", action="append", default=[])
    ap.add_argument("--seconds", type=int, default=40, help="0 = stay until the game exits")
    ap.add_argument("--log", default=os.path.join(os.environ.get("TEMP", "."), "lunar_run.out"))
    args = ap.parse_args()

    m = os.path.abspath(args.dir)
    natives = args.natives or find_natives(m)
    data_dir = os.path.dirname(os.path.dirname(m))  # ...\.lunarclient
    cmd = [args.java,
           "-Dlunar.dataDir=" + data_dir,
           "-Djava.library.path=" + natives]
    cmd += args.jvm_arg
    cmd += ["-cp", m + os.sep + "*", "com.moonsworth.lunar.genesis.Genesis",
            "--classpathDir", m,
            "--workingDirectory", m,
            "--ichorClassPath", ICHOR_CLASS_PATH,
            "--version", args.version,
            "--username", args.username,
            "--gameDir", args.game_dir,
            "--assetsDir", args.assets,
            "--assetIndex", args.asset_index,
            "--uuid", "00000000000040008000000000000000",
            "--accessToken", "0",
            "--userType", "legacy"]
    print("java:", args.java)
    print("lunar dir:", m)
    print("natives:", natives)
    print("log:", args.log)
    env = dict(os.environ)
    env.pop("ELECTRON_RUN_AS_NODE", None)
    with open(args.log, "wb") as out:
        proc = subprocess.Popen(cmd, stdout=out, stderr=subprocess.STDOUT, cwd=m, env=env)
        if args.seconds <= 0:
            print("pid=%d" % proc.pid)
            return 0
        try:
            proc.wait(timeout=args.seconds)
        except subprocess.TimeoutExpired:
            proc.kill()
        print("pid=%d exit=%s" % (proc.pid, proc.returncode))
    return 0


def find_natives(m):
    base = os.path.join(m, "natives")
    if os.path.isdir(base):
        for name in sorted(os.listdir(base)):
            if os.path.isdir(os.path.join(base, name)):
                return os.path.join(base, name)
    return base


if __name__ == "__main__":
    sys.exit(main())
