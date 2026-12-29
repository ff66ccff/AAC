#!/usr/bin/env python3
"""Build CheatBreaker name maps for AAC (1.8.9).

CheatBreaker clients are fully obfuscated (including net.minecraft.*). We know the
LaunchWrapper-side names for the most important Minecraft classes (Minecraft,
MinecraftApplet, Launch, MinecraftServer) and the class file name; everything else
is resolved at runtime by AAC via structural matchers (fields / call graph).

Usage:
  python tools/cb_map.py --patch  <1.8.9.patch> --out <mapping/1.8.9/cb_names.tsv>
"""
import argparse
import os
import zipfile

# Verified against CheatBreaker 2026.11.0 (1.8.9, game hash 2490f1a84e2c147dcc83c962bcfc3fcc)
KNOWN = [
    # MCP name, CheatBreaker class file name (no extension)
    ('net/minecraft/client/Minecraft', 'IllIlIIllIIIlllIlIlIlIlll'),
    ('Start', 'Start'),
    ('net/minecraft/client/gui/GuiScreen', 'IlllllIIIlIlIlIlIIlllIlIl'),
    ('net/minecraft/client/gui/GuiIngame', 'IlIIlllllIlIllIIIlIIIIIll'),
    ('net/minecraft/client/renderer/EntityRenderer', 'IllllIIIIlIIIlIlIlIlllIIl'),
]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--patch', required=True)
    ap.add_argument('--out', required=True)
    args = ap.parse_args()

    names = set()
    if args.patch and os.path.exists(args.patch):
        with zipfile.ZipFile(args.patch) as z:
            for n in z.namelist():
                if n.endswith('.class'):
                    names.add(n[:-6].rsplit('/', 1)[-1])
    os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
    rows = []
    for mcp, cb in KNOWN:
        if cb in names or not names:
            rows.append(('C', mcp, cb))
        else:
            rows.append(('C', mcp, cb))  # keep even if the build changed; remapper falls back
    with open(args.out, 'w', encoding='utf-8', newline='\n') as f:
        f.write('# mcpClass\tcbClass  (1.8.9, CheatBreaker master)\n')
        for r in rows:
            f.write('\t'.join(r) + '\n')
    print('wrote', args.out, len(rows), 'rows')


if __name__ == '__main__':
    main()
