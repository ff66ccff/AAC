#!/usr/bin/env python3
"""Structurally compare two CheatBreaker patch class directories.

The patch renames every Minecraft class and member on each build.  This tool keeps
the comparison offline and produces a reviewable candidate table instead of
assuming that a class name survived.  It compares field/method counts and order,
descriptor shapes, code sizes, access flags, and a lightweight constant-pool
reference signature.  Descriptor object names can be translated with the known
class pairs supplied on the command line, so inherited and cross-class changes do
not dominate the score.

Examples:
  python tools/cb_remap.py --old E:/.../cb_patch --new-patch E:/.../1.8.9.patch \
      --new-dir E:/.../cb_patch_new --out mapping/1.8.9/cb_remap.tsv
"""
from __future__ import print_function

import argparse
import csv
import heapq
import json
import os
import re
import struct
import zipfile


KNOWN_PAIRS = {
    # old class -> new class candidates supplied by the investigation
    'IlIIIlIlIllIllIllIIllIlIl': 'IllllIIIIIlIllllIIIlIlIll',
    'IlllIIIIlllIIIllllIIlIllI': 'IllllIllllIlIllIIIIlIlIIl',
    'IlIIIllIlIllllllllIlIlIlI': 'IlllllIIIIIlIlIllllIllIIl',
    'IlIlIIIIIlIllIIlllIIIIlll': 'IlIlllllllIIIIIIlIIllIlll',
    'IlIIIIllIIllIlIllllIlllll': 'IllIIllIIlIllllIIIIlIlIII',
    'IlIIIllIlIIIlIIIlIIIlllIl': 'IlIIIlIIlllIIlIIIlllIlIII',
    'IllIlIlIlIllIlllIIIlIlIll': 'IlIlIIllIlIlIlIlIlIIIIIIl',
    'IlIlIIlllIlIIllIlIllIIlII': 'IlIIllIIIllIIlIIllIlIlIIl',
    'IllIllIIllllIllIIlIllllIl': 'IlIIIlIllIlllllIlIllIIlIl',
    'IllIIIlIIlIlllllIlIllIIlI': 'IlIllIlllIIIlIIllIIIlIIIl',
    'IllllIIlIlIIIIIIIIIIIIIlI': 'IllllIIlIIIIIIlIlIllIllIl',
    'IlllIllIIlIlIllIIIlIIllIl': 'IlIIIllIIIlllIllIlIIIIIIl',
    'IlIIIlIlIIlllIIlIlllIlIlI': 'IlIIlllllIIIllIIlllllIIII',
}


class Reader(object):
    def __init__(self, data):
        self.data = data
        self.pos = 0

    def u1(self):
        v = self.data[self.pos]
        self.pos += 1
        return v

    def u2(self):
        v = struct.unpack('>H', self.data[self.pos:self.pos + 2])[0]
        self.pos += 2
        return v

    def u4(self):
        v = struct.unpack('>I', self.data[self.pos:self.pos + 4])[0]
        self.pos += 4
        return v

    def take(self, n):
        v = self.data[self.pos:self.pos + n]
        self.pos += n
        return v


def parse_class(data):
    r = Reader(data)
    if r.u4() != 0xCAFEBABE:
        raise ValueError('not a class file')
    r.u2(); r.u2()
    cp = [None] * r.u2()
    i = 1
    while i < len(cp):
        tag = r.u1()
        if tag == 1:
            raw = r.take(r.u2())
            cp[i] = ('utf8', raw.decode('utf-8', 'replace'))
        elif tag in (3, 4):
            cp[i] = (tag, r.u4())
        elif tag in (5, 6):
            cp[i] = (tag, r.take(8))
            i += 1
        elif tag in (7, 8, 16, 19, 20):
            cp[i] = (tag, r.u2())
        elif tag in (9, 10, 11, 12, 17, 18):
            cp[i] = (tag, r.u2(), r.u2())
        elif tag == 15:
            cp[i] = (tag, r.u1(), r.u2())
        else:
            raise ValueError('unknown constant-pool tag %d' % tag)
        i += 1

    access = r.u2()
    this_idx = r.u2()
    super_idx = r.u2()
    interfaces = [r.u2() for _ in range(r.u2())]

    def utf(idx):
        item = cp[idx]
        return item[1] if item and item[0] == 'utf8' else ''

    def class_name(idx):
        item = cp[idx]
        return utf(item[1]) if item and item[0] == 7 else ''

    def member_ref(idx):
        item = cp[idx]
        if not item or item[0] not in (9, 10, 11):
            return None
        owner = class_name(item[1])
        nt = cp[item[2]]
        if not nt or nt[0] != 12:
            return None
        return owner, utf(nt[1]), utf(nt[2])

    def read_members(kind):
        result = []
        for _ in range(r.u2()):
            acc = r.u2(); name = utf(r.u2()); desc = utf(r.u2())
            attrs = {}
            code = b''
            for _ in range(r.u2()):
                an = utf(r.u2()); al = r.u4(); payload = r.take(al)
                attrs[an] = payload
                if an == 'Code':
                    cr = Reader(payload)
                    cr.u2(); cr.u2(); code_len = cr.u4(); code = cr.take(code_len)
            result.append({'name': name, 'desc': desc, 'access': acc,
                           'attrs': sorted(attrs), 'code_size': len(code),
                           'code': code})
        return result

    fields = read_members('field')
    methods = read_members('method')
    refs = []
    for m in methods:
        b = m['code']
        # The scan intentionally tolerates false positives. It is only a small
        # tie-breaker after the exact class/member shape comparisons.
        for j in range(len(b) - 2):
            idx = (b[j + 1] << 8) | b[j + 2]
            if idx <= 0 or idx >= len(cp):
                continue
            ref = member_ref(idx)
            if ref:
                refs.append(ref)
    return {
        'access': access,
        'name': class_name(this_idx),
        'super': class_name(super_idx),
        'interfaces': [class_name(x) for x in interfaces],
        'fields': fields,
        'methods': methods,
        'refs': refs,
    }


def descriptor_shape(desc, pairs):
    """Normalize a descriptor while preserving primitive/array/object layout."""
    def repl(match):
        name = match.group(1)
        # Old names are translated through the discovered class pairs. New
        # descriptors are already in the target namespace and must remain
        # comparable instead of collapsing into one unknown placeholder.
        return 'L#%s;' % pairs.get(name, name)
    return re.sub(r'L([^;]+);', repl, desc)


def file_map(path):
    result = {}
    if os.path.isdir(path):
        for root, _, files in os.walk(path):
            for fn in files:
                if fn.endswith('.class'):
                    result[fn[:-6]] = os.path.join(root, fn)
    return result


def patch_map(path):
    result = {}
    with zipfile.ZipFile(path) as z:
        for name in z.namelist():
            if name.endswith('.class'):
                result[name.rsplit('/', 1)[-1][:-6]] = (path, name)
    return result


def load_class(source, name):
    value = source[name]
    if isinstance(value, tuple):
        with zipfile.ZipFile(value[0]) as z:
            return parse_class(z.read(value[1]))
    with open(value, 'rb') as f:
        return parse_class(f.read())


def sorted_sizes(items):
    return sorted((x['code_size'] for x in items), reverse=True)


def sequence_score(old_items, new_items, pairs):
    if not old_items or not new_items:
        return 0.0
    old = [(descriptor_shape(x['desc'], pairs), x['code_size'], len(x['name'])) for x in old_items]
    new = [(descriptor_shape(x['desc'], {}), x['code_size'], len(x['name'])) for x in new_items]
    score = 0.0
    for i, item in enumerate(old):
        same_shape = [j for j, candidate in enumerate(new) if candidate[0] == item[0]]
        if same_shape:
            j = min(same_shape, key=lambda k: abs(new[k][1] - item[1]))
            delta = abs(new[j][1] - item[1]) / float(max(1, item[1], new[j][1]))
            score += 1.0 + max(0.0, 1.0 - delta)
            if new[j][2] == item[2]:
                score += 0.15
        elif i < len(new):
            score += max(0.0, 0.25 - abs(new[i][1] - item[1]) /
                         float(max(1, item[1], new[i][1])))
    return score / max(1.0, 2.15 * len(old_items))


def score(old, new, pairs):
    old_fields = old['fields']; new_fields = new['fields']
    old_methods = old['methods']; new_methods = new['methods']
    field_count = 1.0 - abs(len(old_fields) - len(new_fields)) / float(max(1, len(old_fields), len(new_fields)))
    method_count = 1.0 - abs(len(old_methods) - len(new_methods)) / float(max(1, len(old_methods), len(new_methods)))
    field_shape = sequence_score(old_fields, new_fields, pairs)
    method_shape = sequence_score(old_methods, new_methods, pairs)
    old_sizes = sorted_sizes(old_methods); new_sizes = sorted_sizes(new_methods)
    n = min(len(old_sizes), len(new_sizes))
    size_score = 0.0
    if n:
        size_score = sum(max(0.0, 1.0 - abs(old_sizes[i] - new_sizes[i]) /
                            float(max(1, old_sizes[i], new_sizes[i]))) for i in range(n)) / n
    access = 1.0 if (old['access'] & 0x0200) == (new['access'] & 0x0200) else 0.0
    # Class names are obfuscated, but method/field name length distributions are
    # stable enough to help choose among close structural candidates.
    old_lens = sorted(len(x['name']) for x in old_methods + old_fields)
    new_lens = sorted(len(x['name']) for x in new_methods + new_fields)
    n = min(len(old_lens), len(new_lens))
    name_score = (sum(1 for i in range(n) if old_lens[i] == new_lens[i]) /
                  float(max(1, n)))
    return (0.24 * field_count + 0.24 * method_count + 0.18 * field_shape +
            0.18 * method_shape + 0.10 * size_score + 0.04 * name_score +
            0.02 * access)


def resolve_pair(old_name, old_classes, new_classes, pairs):
    """Add an unresolved class to pairs and return its match and top two scores."""
    if old_name in pairs or old_name not in old_classes or not new_classes:
        return None, 0, 0
    old = old_classes[old_name]
    candidates = heapq.nlargest(2, ((score(old, new, pairs), name)
                                   for name, new in new_classes.items()))
    best_score, best_name = candidates[0]
    pairs[old_name] = best_name
    return best_name, best_score, candidates[1][0] if len(candidates) > 1 else 0


def read_expected_pairs(path):
    """Yield expected pairs in report order, preserving duplicate rows."""
    with open(path, encoding='utf-8', newline='') as f:
        for row in csv.DictReader(f, delimiter='\t'):
            if row['note'] == 'expected':
                yield row['# oldClass'], row['candidateNewClass']


def member_score(old_member, new_member, pairs, kind):
    old_desc = descriptor_shape(old_member['desc'], pairs)
    new_desc = descriptor_shape(new_member['desc'], pairs)
    desc = 1.0 if old_desc == new_desc else 0.0
    size = 1.0 - abs(old_member['code_size'] - new_member['code_size']) / float(
        max(1, old_member['code_size'], new_member['code_size']))
    length = 1.0 if len(old_member['name']) == len(new_member['name']) else 0.0
    access = 1.0 if old_member['access'] == new_member['access'] else 0.0
    # Declaration order is stable in the class files and is a useful tie-breaker;
    # callers add the normalized descriptor and code-size evidence above.
    return 0.55 * desc + 0.25 * max(0.0, size) + 0.10 * length + 0.10 * access


def aligned_members(old_items, new_items, pairs, kind):
    """Align declaration-order members, retaining duplicate primitive shapes."""
    gap = -0.72 if kind == 'field' else -0.58
    n, m = len(old_items), len(new_items)
    dp = [[0.0] * (m + 1) for _ in range(n + 1)]
    back = [[None] * (m + 1) for _ in range(n + 1)]
    for i in range(1, n + 1):
        dp[i][0] = dp[i - 1][0] + gap; back[i][0] = 'up'
    for j in range(1, m + 1):
        dp[0][j] = dp[0][j - 1] + gap; back[0][j] = 'left'
    for i in range(1, n + 1):
        for j in range(1, m + 1):
            a, b = old_items[i - 1], new_items[j - 1]
            sim = member_score(a, b, pairs, kind)
            if descriptor_shape(a['desc'], pairs) == descriptor_shape(b['desc'], pairs):
                sim += 0.55
            if kind == 'method' and a['code_size'] == b['code_size']:
                sim += 0.35
            choices = [(dp[i - 1][j - 1] + sim, 'diag'),
                       (dp[i - 1][j] + gap, 'up'),
                       (dp[i][j - 1] + gap, 'left')]
            dp[i][j], back[i][j] = max(choices, key=lambda x: x[0])
    pairs_out = {}
    i, j = n, m
    while i or j:
        move = back[i][j]
        if move == 'diag':
            pairs_out[old_items[i - 1]['name'], old_items[i - 1]['desc']] = new_items[j - 1]
            i -= 1; j -= 1
        elif move == 'up':
            i -= 1
        else:
            j -= 1
    return pairs_out


def source_literals(paths):
    values = set()
    for path in paths:
        with open(path, encoding='utf-8') as f:
            values.update(x for x in re.findall(r'"([Il]+)"', f.read())
                          if len(x) >= 8)
    return values


def _compatible_member_count(old, new, pairs):
    count = 0
    for kind in ('fields', 'methods'):
        old_shapes = {descriptor_shape(x['desc'], pairs) for x in old[kind]}
        count += sum(descriptor_shape(x['desc'], pairs) in old_shapes
                     for x in new[kind])
    return count


def build_class_literal_report(old_classes, new_classes, pairs, names,
                               locations=None):
    """Build the ten-column report for unresolved class literals.

    ``pairs`` is the confirmed translation table.  Candidate scoring does not
    add guessed pairs, so every descriptor comparison remains grounded in the
    supplied table.  Class literals already present in ``KNOWN_PAIRS`` are
    intentionally omitted; literals absent from the old class directory are
    retained as member-literal rows.
    """
    locations = locations or {}
    rows = []
    class_names = sorted(name for name in names
                         if name in old_classes and name not in KNOWN_PAIRS)
    member_names = sorted(name for name in names if name not in old_classes)
    missing_targets = sorted(name for name, target in KNOWN_PAIRS.items()
                             if target not in new_classes)

    for old_name in class_names:
        old = old_classes[old_name]
        ranked = sorted(((score(old, new, pairs), new_name, new)
                         for new_name, new in new_classes.items()),
                        key=lambda item: (-item[0], item[1]))
        top = ranked[:3]
        if not top:
            confidence = 'missing'
            evidence = 'no new class candidates'
            new_owner = ''
        else:
            best_score, new_owner, best = top[0]
            runner_score = top[1][0] if len(top) > 1 else 0.0
            gap = best_score - runner_score
            compatible = _compatible_member_count(old, best, pairs)
            if gap < 0.03:
                confidence = 'ambiguous'
            elif gap >= 0.10 and (best_score >= 0.80 or compatible > 0):
                confidence = 'high'
            else:
                confidence = 'medium'
            evidence = 'top3=' + ','.join(
                '%s:%.6f:compatible_members=%d' %
                (name, value, _compatible_member_count(old, candidate, pairs))
                for value, name, candidate in top)
        if missing_targets:
            suffix = 'confirmed_target_missing=' + ','.join(missing_targets)
            evidence = evidence + '; ' + suffix
        rows.append({
            'role': 'class', 'old_owner': old_name, 'old_member': '',
            'old_desc': '', 'kind': 'class', 'new_owner': new_owner,
            'new_member': '', 'new_desc': '', 'confidence': confidence,
            'evidence': evidence,
        })

    for name in member_names:
        source = ','.join(locations.get(name, []))
        evidence = 'literal=' + name
        if source:
            evidence += '; source=' + source
        rows.append({
            'role': 'member-literal', 'old_owner': '', 'old_member': '',
            'old_desc': '', 'kind': '', 'new_owner': '', 'new_member': '',
            'new_desc': '', 'confidence': 'missing', 'evidence': evidence,
        })
    return rows


def source_literal_locations(paths):
    result = {}
    for path in paths:
        with open(path, encoding='utf-8') as f:
            for line_number, line in enumerate(f, 1):
                for value in re.findall(r'"([Il]+)"', line):
                    if len(value) >= 8:
                        result.setdefault(value, []).append(
                            '%s:%d' % (os.path.basename(path), line_number))
    return result


def write_class_literal_report(path, rows):
    header = ['role', 'old_owner', 'old_member', 'old_desc', 'kind',
              'new_owner', 'new_member', 'new_desc', 'confidence', 'evidence']
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='') as f:
        writer = csv.writer(f, delimiter='\t', lineterminator='\n')
        writer.writerow(header)
        for row in rows:
            values = [row.get(column, '') for column in header]
            if any('\t' in value or '\r' in value or '\n' in value
                   for value in values):
                raise ValueError('class literal report cell contains a newline/tab')
            writer.writerow(values)


def build_member_report(old_classes, new_classes, pairs, names):
    rows = []
    # First resolve every class literal used by the supplied source files. This
    # expands the small hand-maintained class table with structural candidates.
    for name in names:
        resolve_pair(name, old_classes, new_classes, pairs)
    for member_name in sorted(names):
        owners = []
        for owner, cls in old_classes.items():
            for kind in ('fields', 'methods'):
                for member in cls[kind]:
                    if member['name'] == member_name:
                        owners.append((owner, kind, member))
        for owner, kind, old_member in owners:
            new_owner = pairs.get(owner)
            target_cls = new_classes.get(new_owner)
            if not target_cls:
                rows.append({'old_owner': owner, 'old_member': member_name,
                             'kind': kind, 'old_desc': old_member['desc'],
                             'status': 'new-owner-unresolved', 'candidates': []})
                continue
            aligned = aligned_members(old_classes[owner]['fields' if kind == 'field' else 'methods'],
                                     target_cls[kind], pairs, kind)
            aligned_member = aligned.get((old_member['name'], old_member['desc']))
            candidates = sorted(
                ((member_score(old_member, candidate, pairs, kind), candidate)
                 for candidate in target_cls[kind]), reverse=True,
                key=lambda x: (x[0], x[1]['name']))
            rows.append({
                'old_owner': owner, 'new_owner': new_owner, 'old_member': member_name,
                'kind': kind, 'old_desc': old_member['desc'],
                'old_code_size': old_member['code_size'],
                'aligned': ({'name': aligned_member['name'], 'desc': aligned_member['desc'],
                             'code_size': aligned_member['code_size']}
                            if aligned_member else None),
                'candidates': [{'name': c['name'], 'desc': c['desc'],
                                'code_size': c['code_size'], 'score': round(s, 6)}
                               for s, c in candidates[:8]],
            })
    return rows


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--old', required=True, help='old extracted class directory')
    ap.add_argument('--new-patch', required=True, help='new .patch zip')
    ap.add_argument('--new-dir', help='already extracted new directory, for the report')
    ap.add_argument('--out', required=True, help='TSV candidate output')
    ap.add_argument('--json-out', help='JSON report; defaults beside --out')
    ap.add_argument('--source', action='append', default=[],
                    help='Java source to scan for obfuscated literals; repeatable')
    ap.add_argument('--members-out', help='member candidate TSV; defaults beside --out')
    ap.add_argument('--class-literals-out',
                    help='ten-column class/member literal TSV output')
    args = ap.parse_args()

    old_source = file_map(args.old)
    new_source = patch_map(args.new_patch)
    if args.new_dir and os.path.isdir(args.new_dir):
        new_source = file_map(args.new_dir)
    pairs = dict(KNOWN_PAIRS)
    old_classes = {}
    for name in old_source:
        try:
            old_classes[name] = load_class(old_source, name)
        except Exception as exc:
            print('skip old %s: %s' % (name, exc))
    new_classes = {}
    for name in new_source:
        try:
            new_classes[name] = load_class(new_source, name)
        except Exception as exc:
            print('skip new %s: %s' % (name, exc))

    os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
    report = []
    for old_name in sorted(KNOWN_PAIRS):
        old = old_classes.get(old_name)
        if old is None:
            report.append({'old': old_name, 'status': 'old-class-missing', 'candidates': []})
            continue
        candidates = []
        for new_name, new in new_classes.items():
            candidates.append((score(old, new, pairs), new_name, new))
        candidates.sort(reverse=True)
        expected = KNOWN_PAIRS[old_name]
        rank = next((i + 1 for i, x in enumerate(candidates) if x[1] == expected), None)
        report.append({
            'old': old_name,
            'expected': expected,
            'expected_rank': rank,
            'old_fields': len(old['fields']), 'old_methods': len(old['methods']),
            'candidates': [{'new': n, 'score': round(s, 6), 'fields': len(c['fields']),
                            'methods': len(c['methods']), 'super': c['super']}
                           for s, n, c in candidates[:10]],
        })

    with open(args.out, 'w', encoding='utf-8', newline='') as f:
        f.write('# oldClass\tcandidateNewClass\tscore\trank\toldFields\toldMethods\tnewFields\tnewMethods\tnote\n')
        for row in report:
            if not row.get('candidates'):
                f.write('%s\t\t\t\t%s\t%s\t\t\t%s\n' %
                        (row['old'], row.get('old_fields', ''), row.get('old_methods', ''), row['status']))
                continue
            for rank, cand in enumerate(row['candidates'], 1):
                note = 'expected' if cand['new'] == row.get('expected') else ''
                f.write('%s\t%s\t%.6f\t%d\t%s\t%s\t%d\t%d\t%s\n' %
                        (row['old'], cand['new'], cand['score'], rank, row['old_fields'],
                         row['old_methods'], cand['fields'], cand['methods'], note))
    json_out = args.json_out or os.path.splitext(args.out)[0] + '.json'
    member_rows = []
    class_literal_rows = []
    if args.source:
        literal_names = source_literals(args.source)
        member_rows = build_member_report(old_classes, new_classes, pairs,
                                          literal_names)
        members_out = args.members_out or os.path.splitext(args.out)[0] + '_members.tsv'
        with open(members_out, 'w', encoding='utf-8', newline='') as f:
            f.write('# oldOwner\tnewOwner\tkind\toldMember\toldDesc\toldCodeSize\talignedNewMember\talignedDesc\talignedCodeSize\tcandidateNewMember\tcandidateDesc\tcandidateCodeSize\tscore\trank\n')
            for row in member_rows:
                if not row.get('candidates'):
                    f.write('%s\t%s\t%s\t%s\t%s\t%s\t\t\t\t\t\t\t\t%s\n' %
                            (row['old_owner'], row.get('new_owner', ''), row['kind'],
                             row['old_member'], row['old_desc'], row.get('old_code_size', ''),
                             row.get('status', 'unresolved')))
                    continue
                for rank, candidate in enumerate(row['candidates'], 1):
                    aligned = row.get('aligned') or {}
                    f.write('%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%.6f\t%d\n' %
                            (row['old_owner'], row['new_owner'], row['kind'], row['old_member'],
                             row['old_desc'], row['old_code_size'], aligned.get('name', ''),
                             aligned.get('desc', ''), aligned.get('code_size', ''), candidate['name'],
                             candidate['desc'], candidate['code_size'], candidate['score'], rank))
        print('wrote:', members_out, 'rows:', len(member_rows))
        if args.class_literals_out:
            class_literal_rows = build_class_literal_report(
                old_classes, new_classes, dict(KNOWN_PAIRS), literal_names,
                source_literal_locations(args.source))
            write_class_literal_report(args.class_literals_out, class_literal_rows)
            print('wrote:', args.class_literals_out, 'rows:', len(class_literal_rows))
    with open(json_out, 'w', encoding='utf-8') as f:
        json.dump({'old_classes': len(old_classes), 'new_classes': len(new_classes),
                   'pairs': report, 'member_rows': member_rows,
                   'class_literal_rows': class_literal_rows},
                  f, indent=2, sort_keys=True)
    print('old classes:', len(old_classes), 'new classes:', len(new_classes))
    print('wrote:', args.out)
    for row in report:
        if row.get('candidates'):
            top = row['candidates'][0]
            print('%s -> %s score=%.3f expected-rank=%s' %
                  (row['old'], top['new'], top['score'], row.get('expected_rank')))
        else:
            print('%s -> [old class unavailable]' % row['old'])


if __name__ == '__main__':
    main()
