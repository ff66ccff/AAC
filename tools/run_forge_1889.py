#!/usr/bin/env python3
"""Launch the local Forge 1.8.9 + OptiFine instance (HMCL/PCL style) with AAC on the class path.

Command line shape (same as HMCL):
  java ... -cp <jars> net.minecraft.launchwrapper.Launch
       --tweakClass FMLTweaker --tweakClass OptiFineTweaker
       --version 1.8.9-Forge-OptiFine --gameDir <dir> --assetsDir <assets>
       --username Dev --uuid ... --accessToken 0 --userProperties {} --userType legacy --assetIndex 1.8

Usage:
  python tools/run_forge_1889.py --cp cp.txt --assets <assets dir> --game-dir <dir> --natives <dir>
"""
import argparse
import os
import subprocess
import threading
import time

JAVA8 = r"D:\JDK8\bin\java.exe"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--cp', required=True)
    ap.add_argument('--assets', required=True)
    ap.add_argument('--game-dir', required=True)
    ap.add_argument('--natives', required=True)
    ap.add_argument('--java', default=JAVA8)
    ap.add_argument('--seconds', type=int, default=60)
    ap.add_argument('--log', default='')
    ap.add_argument('--jvm-arg', action='append', default=[])
    ap.add_argument('--optifine', action='store_true')
    args = ap.parse_args()

    with open(args.cp, encoding='utf-8') as f:
        jars = [l.strip() for l in f if l.strip() and not l.startswith('#')]
    jars = [j for j in jars if os.path.exists(j)]
    cp = os.pathsep.join(jars)

    cmd = [args.java,
           '-Xmx2G', '-Xms512M',
           '-Djava.library.path=' + args.natives,
           '-Dfml.ignorePatchDiscrepancies=true',
           '-Dfml.ignoreInvalidMinecraftCertificates=true',
           '-Dlog4j.configurationFile=' + os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'etc', 'log4j2.xml')]
    cmd += args.jvm_arg
    cmd += ['-cp', cp, 'net.minecraft.launchwrapper.Launch',
            '--username', 'Dev', '--version', '1.8.9-Forge-OptiFine',
            '--gameDir', args.game_dir, '--assetsDir', args.assets,
            '--assetIndex', '1.8', '--uuid', '00000000000040008000000000000000',
            '--accessToken', '0', '--userProperties', '{}', '--userType', 'legacy',
            '--tweakClass', 'net.minecraftforge.fml.common.launcher.FMLTweaker']
    if args.optifine:
        cmd += ['--tweakClass', 'optifine.OptiFineTweaker']
    print('java:', args.java, '| jars:', len(jars))
    logf = open(args.log, 'wb') if args.log else None
    p = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, cwd=args.game_dir)
    out = []

    def pump():
        for raw in iter(p.stdout.readline, b''):
            line = raw.decode('utf-8', 'replace').rstrip()
            if logf:
                logf.write(raw)
            out.append(line)
            if len(out) > 800:
                del out[:200]

    t = threading.Thread(target=pump, daemon=True)
    t.start()
    if args.seconds <= 0:
        print('PID', p.pid)
        return
    t0 = time.time()
    while p.poll() is None and time.time() - t0 < args.seconds:
        time.sleep(0.5)
    alive = p.poll() is None
    if alive:
        p.terminate()
        try:
            p.wait(10)
        except Exception:
            p.kill()
    if logf:
        logf.close()
    print('---- exit after %.1fs, alive_at_timeout=%s ----' % (time.time() - t0, alive))
    for l in out[-35:]:
        print(l)


if __name__ == '__main__':
    main()
