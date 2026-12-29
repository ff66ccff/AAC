"""Shared launch and timed cleanup for the local Minecraft 1.8.9 clients."""

import argparse
import os
import subprocess
import tempfile
import time
from collections import deque
from pathlib import Path


JAVA8 = r"D:\JDK8\bin\java.exe"
LOG_CONFIG = Path(__file__).resolve().parents[1] / "etc" / "log4j2.xml"


def run_client(cmd, game_dir, seconds, log):
    # Let the child write directly so the last lines survive shutdown and
    # --seconds 0 doesn't leave the game writing to an abandoned pipe.
    if log:
        Path(log).parent.mkdir(parents=True, exist_ok=True)
    with (open(log, "w+b") if log else tempfile.TemporaryFile()) as output:
        start = time.monotonic()
        process = subprocess.Popen(cmd, cwd=game_dir, stdout=output, stderr=subprocess.STDOUT)
        print("PID", process.pid, flush=True)
        if seconds <= 0:
            return 0

        timed_out = False
        try:
            process.wait(timeout=seconds)
        except subprocess.TimeoutExpired:
            timed_out = True
        finally:
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait()

        print("---- exit after %.1fs, alive_at_timeout=%s ----" % (time.monotonic() - start, timed_out))
        output.seek(0)
        for line in deque(output, maxlen=35):
            print(line.decode("utf-8", "replace").rstrip())
        return 0 if timed_out else process.returncode


def launch(*, forge):
    parser = argparse.ArgumentParser()
    parser.add_argument("--cp", required=True, type=Path)
    parser.add_argument("--assets", required=True, type=Path)
    parser.add_argument("--game-dir", required=True, type=Path)
    parser.add_argument("--natives", required=True, type=Path)
    parser.add_argument("--java", default=JAVA8)
    parser.add_argument("--seconds", type=int, default=60)
    parser.add_argument("--log")
    parser.add_argument("--version", default="1.8.9-Forge-OptiFine" if forge else "1.8.9")
    parser.add_argument("--main-class")
    parser.add_argument("--optifine", action="store_true", help="launch with OptiFineTweaker")
    parser.add_argument("--offline", action="store_true",
                        help="route Java HTTP(S) and Minecraft proxy requests to loopback port 1")
    parser.add_argument("--jvm-arg", action="append", default=[])
    args = parser.parse_args()

    for directory in (args.assets, args.natives):
        if not directory.is_dir():
            parser.error("missing directory: " + str(directory))
    jars = []
    for line in args.cp.read_text(encoding="utf-8-sig").splitlines():
        entry = line.strip()
        if entry and not entry.startswith("#"):
            if not Path(entry).exists():
                parser.error("missing classpath entry: " + entry)
            jars.append(os.path.abspath(entry))
    if not jars:
        parser.error("empty classpath: " + str(args.cp))

    args.game_dir.mkdir(parents=True, exist_ok=True)
    main = args.main_class or ("net.minecraft.launchwrapper.Launch" if forge or args.optifine
                               else "net.minecraft.client.main.Main")
    cmd = [args.java, "-Xmx2G", "-Xms512M", "-Djava.library.path=" + str(args.natives.resolve()),
           "-Dlog4j.configurationFile=" + str(LOG_CONFIG)]
    cmd += args.jvm_arg
    if args.offline:
        # OptiFine's version checker uses URL.openConnection independently of Minecraft.
        cmd += ["-Dhttp.proxyHost=127.0.0.1", "-Dhttp.proxyPort=1",
                "-Dhttps.proxyHost=127.0.0.1", "-Dhttps.proxyPort=1"]
    cmd += ["-cp", os.pathsep.join(jars), main,
            "--username", "Dev", "--version", args.version,
            "--gameDir", str(args.game_dir.resolve()), "--assetsDir", str(args.assets.resolve()),
            "--assetIndex", "1.8", "--uuid", "00000000000040008000000000000000",
            "--accessToken", "0", "--userProperties", "{}", "--userType", "legacy"]
    if args.offline:
        cmd += ["--proxyHost", "127.0.0.1", "--proxyPort", "1"]
    if forge:
        cmd += ["--tweakClass", "net.minecraftforge.fml.common.launcher.FMLTweaker"]
    if args.optifine:
        # FML already forwards the game arguments. The standalone tweaker
        # would repeat them and Main rejects duplicate proxy options.
        cmd += ["--tweakClass", "optifine.OptiFineForgeTweaker" if forge else "optifine.OptiFineTweaker"]

    print("java:", args.java, "| jars:", len(jars), "| main:", main)
    return run_client(cmd, args.game_dir, args.seconds, args.log)
