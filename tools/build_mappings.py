#!/usr/bin/env python3
"""Generate AAC remap tables for one Minecraft version.

Inputs (see tools/README.md):
  --mcp   directory with methods.csv + fields.csv (MCP stable mappings)
  --srg   joined.srg (contains obf <-> SRG/named)
  --jar   obfuscated client jar (for class hierarchy rows)  [optional]
  --out   output directory

Outputs (TSV, UTF-8):
  mcp_to_srg.tsv   MCP names -> SRG runtime names (Forge / LaunchWrapper runtime)
  mcp_to_obf.tsv   MCP names -> obfuscated packaged names (vanilla)
  mcp_to_cb.tsv    (written by tools/cb_map.py, not here)

Row format:
  C <tab> named/internal/Class <tab> runtime/internal/Class
  T <tab> named/internal/Class <tab> namedSuper | "" <tab> namedIface1,namedIface2
  M <tab> named/owner <tab> mcpName <tab> namedDesc <tab> runtimeName
  F <tab> named/owner <tab> mcpName <tab> namedDesc(or *) <tab> runtimeName
"""
import argparse
import csv
import os
import struct


def read_csv(path):
    out = {}
    with open(path, newline='', encoding='utf-8') as f:
        for row in csv.DictReader(f):
            srg = (row.get('searge') or '').strip()
            name = (row.get('name') or '').strip()
            if srg and name and srg != name:
                out[srg] = name
    return out


def scan_hierarchy(jar_path):
    """Return {internalName: (superInternal, [interfaces])} for every class in a jar."""
    import zipfile
    out = {}
    with zipfile.ZipFile(jar_path) as z:
        for info in z.infolist():
            name = info.filename
            if not name.endswith('.class') or name.startswith('META-INF/') or name.endswith('module-info.class'):
                continue
            data = z.read(info)
            if data[:4] != b'\xca\xfe\xba\xbe':
                continue
            n = struct.unpack('>H', data[8:10])[0]
            i = 10
            k = 1
            utf = {}
            cls = {}
            while k < n:
                t = data[i]
                i += 1
                if t == 1:
                    l = struct.unpack('>H', data[i:i + 2])[0]
                    i += 2
                    utf[k] = data[i:i + l].decode('utf-8', 'replace')
                    i += l
                elif t in (3, 4):
                    i += 4
                elif t in (5, 6):
                    i += 8
                    k += 1
                elif t in (7, 8, 16, 19, 20):
                    cls[k] = struct.unpack('>H', data[i:i + 2])[0]
                    i += 2
                elif t in (9, 10, 11, 12, 17, 18):
                    i += 4
                elif t == 15:
                    i += 3
                else:
                    break
                k += 1
            # access_flags, this_class, super_class, interfaces_count
            pos = i + 2
            super_idx = struct.unpack('>H', data[pos + 2:pos + 4])[0]
            iface_count = struct.unpack('>H', data[pos + 4:pos + 6])[0]
            pos += 6
            sup = None
            if super_idx:
                sup = utf.get(cls.get(super_idx, -1))
            ifaces = []
            for _ in range(iface_count):
                idx = struct.unpack('>H', data[pos:pos + 2])[0]
                pos += 2
                nm = utf.get(cls.get(idx, -1))
                if nm:
                    ifaces.append(nm)
            out[name[:-6]] = (sup, ifaces)
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--mcp', required=True)
    ap.add_argument('--srg', required=True)
    ap.add_argument('--jar', default='')
    ap.add_argument('--out', required=True)
    args = ap.parse_args()

    methods = read_csv(os.path.join(args.mcp, 'methods.csv'))
    fields = read_csv(os.path.join(args.mcp, 'fields.csv'))
    os.makedirs(args.out, exist_ok=True)

    cl = {}
    fd, md = [], []
    with open(args.srg, encoding='utf-8', errors='replace') as f:
        for line in f:
            line = line.rstrip('\n')
            if line.startswith('CL: '):
                _, obf, named = line.split(' ')
                cl[named] = obf
            elif line.startswith('FD: '):
                _, obf, named = line.split(' ')
                fd.append((named.rsplit('/', 1)[0], named.rsplit('/', 1)[1], obf.rsplit('/', 1)[1]))
            elif line.startswith('MD: '):
                parts = line.split(' ')
                if len(parts) != 5:
                    continue
                _, obf_full, _obf_desc, named_full, named_desc = parts
                md.append((named_full.rsplit('/', 1)[0], named_full.rsplit('/', 1)[1], named_desc, obf_full.rsplit('/', 1)[1]))

    srg, obf = [], []
    seen = set()
    for owner, name, obf_name in fd:
        mcp = fields.get(name)
        if not mcp:
            continue
        key = ('F', owner, mcp)
        if key in seen:
            continue
        seen.add(key)
        srg.append(('F', owner, mcp, '*', name))
        obf.append(('F', owner, mcp, '*', obf_name))
    seen = set()
    for owner, name, named_desc, obf_name in md:
        mcp = methods.get(name)
        if not mcp or name.startswith('<'):
            continue
        key = ('M', owner, mcp, named_desc)
        if key in seen:
            continue
        seen.add(key)
        srg.append(('M', owner, mcp, named_desc, name))
        obf.append(('M', owner, mcp, named_desc, obf_name))

    hierarchy = []
    if args.jar and os.path.exists(args.jar) and cl:
        raw = scan_hierarchy(args.jar)
        obf_to_named = {v: k for k, v in cl.items()}
        for obf_cls, (sup, ifaces) in sorted(raw.items()):
            named_cls = obf_to_named.get(obf_cls)
            if not named_cls:
                continue
            nsup = obf_to_named.get(sup, '') if sup else ''
            nif = ','.join(obf_to_named.get(x, '') for x in ifaces if obf_to_named.get(x))
            hierarchy.append(('T', named_cls, nsup, nif))
        hierarchy.sort()

    for fname, rows in (('mcp_to_srg.tsv', srg), ('mcp_to_obf.tsv', obf)):
        with open(os.path.join(args.out, fname), 'w', encoding='utf-8', newline='\n') as f:
            for named, obf_cls in sorted(cl.items()):
                f.write('C\t%s\t%s\n' % (named, obf_cls))
            for r in hierarchy:
                f.write('\t'.join(r) + '\n')
            for r in rows:
                f.write('\t'.join(r) + '\n')
    print('classes(obf)=%d hierarchy=%d fields=%d methods=%d' % (
        len(cl), len(hierarchy), sum(1 for r in srg if r[0] == 'F'), sum(1 for r in srg if r[0] == 'M')))
    for fname in ('mcp_to_srg.tsv', 'mcp_to_obf.tsv'):
        p = os.path.join(args.out, fname)
        print('wrote', p, os.path.getsize(p))


if __name__ == '__main__':
    main()
