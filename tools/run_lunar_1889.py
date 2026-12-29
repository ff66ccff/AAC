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
Use the last matching 1.8 profile's ichor-boot.log for the ordered classpath,
external data, UI and native paths. A copied cache can use the 1.8.9 defaults.
"""
import argparse
import os
import re
import subprocess
import sys
from pathlib import Path

# Ordered fallback for a copied cache without the launcher's profile log.
# multiver also contains old bridges and mods for other Minecraft versions.
DEFAULT_JARS = (
    "common-0.1.0-SNAPSHOT-all-nomappings.jar",
    "lunar-platform-mappings-v1_8.jar",
    "optifine-0.1.0-SNAPSHOT-all.jar",
    "genesis-0.1.0-SNAPSHOT-all.jar",
    "legacy-0.1.0-SNAPSHOT-all-nomappings.jar",
    "lunar-lang.jar",
    "lunar.jar",
)


def default_dir():
    return os.path.join(os.environ.get("USERPROFILE", os.path.expanduser("~")),
                        ".lunarclient", "offline", "multiver")


def profile_log(data_dir, version):
    log = data_dir / "profiles" / "1.8" / "logs" / "ichor-boot.log"
    try:
        boot = log.read_text(encoding="utf-8", errors="replace")
    except OSError:
        return ""
    return boot if f"Launching Minecraft {version} v1_8 " in boot else ""


def launch_files(m, boot):
    # Genesis records the effective classpath in order. Only accept local jars
    # from a complete bootstrap, never JVM options or account data from logs.
    paths = [Path(p) for p in re.findall(r"Found classpath URL: (.+) with checksum ", boot)]
    jars = tuple(p.name for p in paths)
    count = len(jars)
    # A mapped jar next to its -nomappings replacement adds obsolete mixins.
    mapped = {name.replace("-nomappings.jar", ".jar") for name in jars
              if name.endswith("-nomappings.jar")}
    if (not re.search(rf"Bootstrap#Prelaunch: .*over {count}/{count} urls", boot)
            or not {"lunar.jar", "lunar-platform-mappings-v1_8.jar"}.issubset(jars)
            or mapped.intersection(jars)
            or any(p.parent != m or p.suffix != ".jar" or not p.is_file() for p in paths)):
        jars = DEFAULT_JARS

    # The actual OptiFine jar is an external input to the class cache. Only
    # Lunar's optifine adapter belongs on the JVM and Ichor classpaths.
    external = ["OptiFine_v1_8.jar"]
    missing = [name for name in (*jars, *external) if not (m / name).is_file()]
    if missing:
        raise ValueError(f"Missing Lunar 1.8.9 files in {m}: {', '.join(missing)}")
    for name in re.findall(r"Found external file: (.+\.json)$", boot, re.MULTILINE):
        path = Path(name)
        if not path.anchor and ".." not in path.parts and (m / path).is_file():
            external.append(name)
    return jars, external


def resource_dir(base, boot, label, required):
    match = re.search(rf"Found {label} dir: (.+)", boot)
    if match:
        path = Path(match[1])
        if path.parent == base and (path / required).is_file():
            return path
    # Multiple UI builds or extracted natives can coexist after updates.
    files = [p for p in base.glob(f"*/{required}") if p.is_file()]
    return max(files, key=lambda p: p.stat().st_mtime).parent if files else base


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", default=default_dir())
    ap.add_argument("--java", default=os.path.join(os.environ.get("JAVA_HOME", r"D:\jdk17"), "bin", "java.exe"))
    ap.add_argument("--version", default="1.8.9")
    ap.add_argument("--username", default="Dev")
    ap.add_argument("--game-dir", default=r"D:\Minecraft\.minecraft")
    ap.add_argument("--assets")
    ap.add_argument("--asset-index", default="1.8")
    ap.add_argument("--natives", default="")
    ap.add_argument("--jvm-arg", action="append", default=[])
    ap.add_argument("--seconds", type=int, default=40, help="0 = print the PID and leave the game running")
    ap.add_argument("--log", default=os.path.join(os.environ.get("TEMP", "."), "lunar_run.out"))
    args = ap.parse_args()

    m = Path(args.dir).absolute()
    data_dir = m.parent.parent
    boot = profile_log(data_dir, args.version)
    try:
        jars, external = launch_files(m, boot)
    except ValueError as error:
        ap.error(str(error))
    natives = (Path(args.natives).absolute() if args.natives else
               resource_dir(m / "natives", boot, "webosr", "lwjgl64.dll"))
    ui = resource_dir(data_dir / "ui", boot, "ui", "index.html")
    cmd = [args.java,
           "-Dlog4j2.formatMsgNoLookups=true",
           "-Dlunar.webosr.url=file:index.html",
           f"-Dlunar.dataDir={data_dir}",
           f"-Djava.library.path={natives}"]
    cmd += args.jvm_arg
    cmd += ["-cp", os.pathsep.join(str(m / name) for name in jars),
            "com.moonsworth.lunar.genesis.Genesis",
            "--classpathDir", str(m),
            "--workingDirectory", str(m),
            "--ichorClassPath", ",".join(jars),
            "--ichorExternalFiles", ",".join(external),
            "--uiDir", str(ui),
            "--webosrDir", str(natives),
            "--version", args.version,
            "--username", args.username,
            "--gameDir", args.game_dir,
            "--assetsDir", args.assets or str(data_dir / "shared" / "assets"),
            "--assetIndex", args.asset_index,
            "--uuid", "00000000000040008000000000000000",
            "--accessToken", "0",
            "--userType", "legacy"]
    print("java:", args.java)
    print("lunar dir:", m)
    print("classpath:", ",".join(jars))
    print("natives:", natives)
    print("ui:", ui)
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
            print("pid=%d reached %ds, stopping" % (proc.pid, args.seconds))
            return 0
        finally:
            if proc.poll() is None:
                proc.kill()
            proc.wait()
        print("pid=%d exit=%s" % (proc.pid, proc.returncode))
        return proc.returncode


if __name__ == "__main__":
    sys.exit(main())
