#!/usr/bin/env python3
"""Launch CheatBreaker 1.8.9 directly (bypassing the Electron launcher) for AAC testing.

Reconstructs the class path from %APPDATA%\\CheatBreaker\\downloads (libraries from
versions/1.8.9/1.8.9.json + 1.8.9.patch), picks the launcher-installed Java 25 JRE and runs
the CB entry class `Start`. CheatBreaker ships with an Electron launcher that requires a
login/UI; for automated hook tests this script starts the game JVM straight away so that
`-javaagent` (premain) or an attach after startup can be tested.

Example:
  python tools/run_cb_1889.py --seconds 30 \
      --jvm-arg=-javaagent:E:\\AAC\\modules\\aac-agent\\build\\libs\\aac-agent.jar
"""
import argparse
import glob
import json
import os
import subprocess
import sys
import time


def cb_root():
    return os.path.join(os.environ.get('APPDATA', ''), 'CheatBreaker')


def find_java(downloads):
    settings = os.path.join(cb_root(), 'launcher', 'settings.json')
    if os.path.isfile(settings):
        with open(settings, 'r', encoding='utf-8') as f:
            s = json.load(f)
        for info in (s.get('jre_installs') or {}).values():
            p = info.get('path')
            if p and os.path.isfile(p):
                return p
        jre = s.get('jre_dir')
        if jre and os.path.isfile(jre):
            return jre
    for p in glob.glob(os.path.join(cb_root(), 'jres', '*', 'bin', 'java.exe')):
        return p
    return 'java'


def build_classpath(downloads, version):
    vdir = os.path.join(downloads, 'versions', version)
    with open(os.path.join(vdir, version + '.json'), 'r', encoding='utf-8') as f:
        meta = json.load(f)
    libs = os.path.join(downloads, 'libraries')
    cp = []
    for lib in meta['libraries']:
        art = (lib.get('downloads') or {}).get('artifact') or {}
        rel = art.get('path')
        if not rel:
            continue
        p = os.path.join(libs, rel)
        if os.path.isfile(p):
            cp.append(p)
    cp.append(os.path.join(vdir, version + '.patch'))
    return meta, cp


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--version', default='1.8.9')
    ap.add_argument('--username', default='Dev')
    ap.add_argument('--game-dir', default=r'D:\Minecraft\.minecraft')
    ap.add_argument('--jvm-arg', action='append', default=[])
    ap.add_argument('--seconds', type=int, default=30, help='0 = stay until the game exits')
    ap.add_argument('--native', action='store_true', help='with --seconds 0: native-inject the agent after --native-wait seconds')
    ap.add_argument('--native-wait', type=int, default=20, help='seconds to wait before native injection')
    ap.add_argument('--native-jar', default=os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'modules', 'aac-agent', 'build', 'libs', 'aac-agent.jar'))
    ap.add_argument('--log', default=os.path.join(os.environ.get('TEMP', '.'), 'cb_run.out'))
    args = ap.parse_args()

    downloads = os.path.join(cb_root(), 'downloads')
    meta, cp = build_classpath(downloads, args.version)
    java = find_java(downloads)
    assets = os.path.join(downloads, 'assets')
    natives = os.path.join(downloads, 'natives')
    cmd = [java,
           '-Xms256m', '-Xmx1536m',
           '-Djava.library.path=' + natives,
           # CB (Java 25) needs the same module opens the official launcher passes.
           '--add-opens=java.base/java.util=ALL-UNNAMED',
           '--add-opens=java.base/java.lang=ALL-UNNAMED',
           '--add-opens=java.base/java.lang.invoke=ALL-UNNAMED']
    cmd += args.jvm_arg
    cmd += ['-cp', os.pathsep.join(cp), meta.get('mainClass', 'Start'),
            '--username', args.username,
            '--gameDir', args.game_dir,
            '--assetsDir', assets,
            '--uuid', '00000000000040008000000000000000',
            '--accessToken', '0',
            '--userType', 'legacy',
            '--installationID', installation_id(),
            '--websocketToken', 'aac-dev',
            '--launcherVersion', '2026.11.0']
    print('java:', java)
    print('classpath entries:', len(cp))
    print('log:', args.log)
    with open(args.log, 'wb') as out:
        proc = subprocess.Popen(cmd, stdout=out, stderr=subprocess.STDOUT,
                                cwd=args.game_dir, env=clean_env())
        if args.seconds <= 0:
            print('pid=%d' % proc.pid)
            return 0
            if args.native:
                import time
                time.sleep(args.native_wait)
                sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
                import native_inject
                code, _ = native_inject.inject(proc.pid, args.native_jar)
                return code
            return 0
        try:
            proc.wait(timeout=args.seconds)
        except subprocess.TimeoutExpired:
            proc.kill()
        print('pid=%d exit=%s' % (proc.pid, proc.returncode))
    return 0


def installation_id(version='1.8.9'):
    """The launcher asks the game for --installationID; reuse the one in settings.json."""
    settings = os.path.join(cb_root(), 'launcher', 'settings.json')
    if os.path.isfile(settings):
        try:
            with open(settings, 'r', encoding='utf-8') as f:
                s = json.load(f)
            iid = s.get('installation_id')
            if iid:
                return iid
        except Exception:
            pass
    return 'aac00000000000000000000000000000'


def clean_env():
    env = dict(os.environ)
    # The Electron launcher turns into node when this is set (inherited from some shells).
    env.pop('ELECTRON_RUN_AS_NODE', None)
    return env


if __name__ == '__main__':
    sys.exit(main())
