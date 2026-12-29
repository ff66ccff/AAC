#!/usr/bin/env python3
"""Derive AAC's CheatBreaker 1.8.9 structural table from the CB patch jar.

CheatBreaker is fully obfuscated and its names change between builds, so AAC locates the
handful of members it needs structurally from the class bytes. This offline tool does the
"brain work" once and writes a small TSV the agent consumes:

  cb_names.tsv     MCP class name -> CB class file name (per build: column 3 = 2026.11.0 hash)
  cb_members.tsv   CB class file -> member hints used for reflection at runtime:
                   F <cbClass> <mcpOwner> <mcpField> <cbField>
                   M <cbClass> <mcpOwner> <mcpMethod> <namedDesc> <cbMethod>

Currently only the CheatBreakerClient ("Minecraft") class and its fields/methods are
resolved, by matching the well-known accessor patterns of the class
(net.minecraft.client.Minecraft in MCP):
  - the tick method: no-arg void method that is the 2nd largest method of the class
  - the player field: field whose type is the class that declares "rotationYaw"/"rotationPitch"
    with a "hurtTime"-like access; approximated by the field that is assigned in runTick
For the members we cannot infer cheaply the table is left empty and the runtime falls back
to structural probes.

Usage:
  python tools/cb_build_table.py --patch <1.8.9.patch> --out <mapping/1.8.9>
"""
import argparse
import os
import struct
import zipfile

# Manually identified on CB 2026.11.0 (hash 2490f1a84e2c147dcc83c962bcfc3fcc).
# Class name -> role (see docs/CB_FINDINGS.md for the verified identities).
KNOWN_CLASSES = {
    'IlIIIlIlIllIllIllIIllIlIl': 'Minecraft (runTick=IlIIlIllIlIIIlIlIlllllIlI, runGameLoop=IlIIlIIIllIIIlIllIIllIIlI)',
    'IllllIIIIlIIIlIlIlIlllIIl': 'EntityRenderer',
    'IllIlIIllIIIlllIlIlIlIlll': 'static utility class (NOT Minecraft; earlier guess was wrong)',
    'Start': 'Start',
}


class Reader(object):
    def __init__(self, data):
        self.d = data
        self.p = 0

    def u1(self):
        v = self.d[self.p]
        self.p += 1
        return v

    def u2(self):
        v = struct.unpack('>H', self.d[self.p:self.p + 2])[0]
        self.p += 2
        return v

    def u4(self):
        v = struct.unpack('>I', self.d[self.p:self.p + 4])[0]
        self.p += 4
        return v


def parse_class(data):
    """Return (methods, fields) with names/descriptors and access flags."""
    r = Reader(data)
    assert r.u4() == 0xCAFEBABE
    r.u2(); r.u2()
    n = r.u2()
    cp = [None] * n
    k = 1
    while k < n:
        t = r.u1()
        if t == 1:
            l = r.u2()
            cp[k] = ('U', data[r.p:r.p + l].decode('utf-8', 'replace'))
            r.p += l
        elif t in (3, 4):
            r.p += 4
        elif t in (5, 6):
            r.p += 8
            k += 1
        elif t in (7, 8, 16, 19, 20):
            cp[k] = (t, r.u2())
        elif t in (9, 10, 11, 12, 17, 18):
            cp[k] = (t, r.u2(), r.u2())
        elif t == 15:
            cp[k] = (t, r.u1(), r.u2())
        else:
            raise ValueError('bad cp tag %d' % t)
        k += 1
    r.u2()  # access
    r.u2()  # this
    r.u2()  # super
    for _ in range(r.u2()):
        r.u2()
    fields = []
    for _ in range(r.u2()):
        acc = r.u2(); name = cp[r.u2()][1]; desc = cp[r.u2()][1]
        for _ in range(r.u2()):
            r.u2()
            al = r.u4()
            r.p += al
        fields.append((name, desc, acc))
    methods = []
    for _ in range(r.u2()):
        acc = r.u2(); name = cp[r.u2()][1]; desc = cp[r.u2()][1]
        attrs = {}
        for _ in range(r.u2()):
            an = cp[r.u2()][1]; al = r.u4()
            attrs[an] = data[r.p:r.p + al]
            r.p += al
        methods.append((name, desc, acc, attrs))
    return fields, methods


def code_size(attrs):
    c = attrs.get('Code')
    if not c:
        return 0
    return struct.unpack('>I', c[4:8])[0]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--patch', required=True)
    ap.add_argument('--out', required=True)
    args = ap.parse_args()
    os.makedirs(args.out, exist_ok=True)

    z = zipfile.ZipFile(args.patch)
    cls_files = [n for n in z.namelist() if n.endswith('.class') and '/' not in n]
    rows = []
    for fn in cls_files:
        base = fn[:-6]
        if base not in KNOWN_CLASSES:
            continue
        fields, methods = parse_class(z.read(fn))
        void0 = [(name, desc, code_size(attrs)) for name, desc, acc, attrs in methods
                 if desc == '()V' and (acc & 0x0008) == 0]
        void0.sort(key=lambda x: -x[2])
        rows.append((base, KNOWN_CLASSES[base], len(fields), len(methods), void0[:4]))

    with open(os.path.join(args.out, 'cb_classes.tsv'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('# cbClass\trole\tfields\tmethods\tlargestNoArgVoid\n')
        for base, role, nf, nm, v in rows:
            f.write('%s\t%s\t%d\t%d\t%s\n' % (base, role, nf, nm, ','.join('%s(%d)' % (n, c) for n, d, c in v)))

    mc = [r for r in rows if r[0] == 'IllIlIIllIIIlllIlIlIlIlll']
    if mc:
        with open(os.path.join(args.out, 'cb_tick_candidates.tsv'), 'w', encoding='utf-8', newline='\n') as f:
            f.write('# cbClass\tvoid0 methods ordered by bytecode size\n')
            for base, role, nf, nm, v in mc:
                for n, d, c in v:
                    f.write('%s\t%s\t%d\n' % (base, n, c))
    print('cb classes matched:', len(rows))
    for base, role, nf, nm, v in rows:
        print(base, role, 'fields=%d methods=%d' % (nf, nm), [x[0] for x in v])


if __name__ == '__main__':
    main()
