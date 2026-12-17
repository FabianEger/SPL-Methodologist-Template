"""Compare the end states of two KA-RaceIng snapshot runs (DRAFT, AI-written, Claude, 2026-12-17).

Usage: python3 compare_snapshots.py <snapshots A> <snapshots B> [--dialogs]

For every test folder present in A or B it compares
  * the feature model: feature name -> (parent feature, group kind),
  * the feature links per artefact: artefact label -> set of feature names (untagged and "trace" separately),
  * the correspondences: multiset of (tag, label, label), labels by name path, not by position,
  * with --dialogs: the dialogs (message -> answer), and their order.
Elements are labelled by model file and the chain of names (name, id or instanceName) of their containers, so a
different position in a list is no difference. Prints one line per test and a summary.
"""
import os, re, sys, json, collections
import xml.etree.ElementTree as ET

XSI = '{http://www.w3.org/2001/XMLSchema-instance}type'
NAMES = ('name', 'id', 'instanceName')


class Models:
    def __init__(self, folder):
        self.folder = folder
        self.roots = {}

    def root(self, file):
        if file not in self.roots:
            path = os.path.join(self.folder, file)
            self.roots[file] = ET.parse(path).getroot() if os.path.exists(path) else None
        return self.roots[file]

    def resolve(self, href):
        if not href or href.startswith('http'):
            return None
        file, frag = href.split('#', 1)
        file = os.path.basename(file)
        node = self.root(file)
        chain = [node]
        for seg in frag.strip('/').split('/'):
            if not seg or node is None:
                continue
            m = re.match(r'@(\w+)(?:\.(\d+))?$', seg)
            if not m:
                return (file, None, None)
            kids = [c for c in node if c.tag == m.group(1)]
            i = int(m.group(2) or 0)
            node = kids[i] if i < len(kids) else None
            chain.append(node)
        return (file, node, chain)

    def label(self, href):
        r = self.resolve(href)
        if r is None:
            return 'external:' + str(href)
        file, node, chain = r
        if node is None:
            return file + ':?' + href.split('#', 1)[-1]
        names = []
        for n in chain:
            if n is None:
                continue
            nm = next((n.get(a) for a in NAMES if n.get(a)), None)
            kind = (n.get(XSI) or n.tag).split('}')[-1].split(':')[-1]
            names.append('%s %s' % (kind, nm) if nm else kind)
        return file + ':' + '/'.join(names)


def feature_model(models):
    root = models.root('karaceing.uvl')
    result = {}
    if root is None:
        return result

    def walk(node, parent, group):
        for c in node:
            if c.get('name') is not None and c.tag in ('feature', 'root'):
                result[c.get('name')] = (parent, group)
                walk(c, c.get('name'), None)
            elif c.tag == 'children':
                walk(c, parent, (c.get(XSI) or 'group').split(':')[-1])
            else:
                walk(c, parent, group)
    walk(root, None, None)
    return result


def state(folder):
    models = Models(folder)
    corr = collections.Counter()
    links = collections.defaultdict(set)
    path = os.path.join(folder, 'vsum', 'correspondences.correspondence')
    for c in ET.parse(path).getroot():
        tag = c.get('tag') or ''
        left = [e.get('href') for e in c if e.tag == 'leftEObjects']
        right = [e.get('href') for e in c if e.tag == 'rightEObjects']
        L = tuple(models.label(h) for h in left)
        R = tuple(models.label(h) for h in right)
        corr[(tag,) + tuple(sorted([L, R]))] += 1
        for a, b in ((L, R), (R, L)):
            if len(a) == 1 and a[0].startswith('karaceing.uvl:') and len(b) == 1 and not b[0].startswith('karaceing.uvl:'):
                links[(b[0], tag or 'mapping')].add(a[0].split('/')[-1])
    return feature_model(Models(os.path.join(folder))), dict(links), corr


def dialogs(folder):
    p = os.path.join(folder, 'propagation.json')
    if not os.path.exists(p):
        return []
    out = []
    for entry in json.load(open(p)):
        for pc in (entry['hops'] if isinstance(entry, dict) else entry):
            for i in pc.get('interactions', []):
                ch = i.get('choices') or []
                if ch and 'selectedIndex' in i:
                    out.append((i['message'], ch[int(i['selectedIndex'])]))
    return out


def main():
    a, b = sys.argv[1], sys.argv[2]
    with_dialogs = '--dialogs' in sys.argv
    tests = sorted(set(os.listdir(a)) | set(os.listdir(b)))
    same = 0
    differing = []
    for t in tests:
        fa, fb = os.path.join(a, t), os.path.join(b, t)
        if not os.path.isdir(os.path.join(fa, 'vsum')) or not os.path.isdir(os.path.join(fb, 'vsum')):
            print('%-60s only in %s' % (t, 'A' if os.path.isdir(fa) else 'B'))
            differing.append(t)
            continue
        fmA, lA, cA = state(fa)
        fmB, lB, cB = state(fb)
        notes = []
        fm = [k for k in set(fmA) | set(fmB) if fmA.get(k) != fmB.get(k)]
        if fm:
            notes.append('feature model: %d features differ, e.g. %s' % (len(fm), '; '.join(
                '%s A=%s B=%s' % (k, fmA.get(k), fmB.get(k)) for k in sorted(fm)[:3])))
        lk = [k for k in set(lA) | set(lB) if lA.get(k) != lB.get(k)]
        if lk:
            notes.append('feature links: %d artefacts differ, e.g. %s' % (len(lk), '; '.join(
                '%s [%s] A=%s B=%s' % (k[0], k[1], sorted(lA.get(k, [])), sorted(lB.get(k, []))) for k in sorted(lk)[:3])))
        dc = (cA - cB) + (cB - cA)
        if dc:
            notes.append('correspondences: %d only in A, %d only in B' % (sum((cA - cB).values()), sum((cB - cA).values())))
        if with_dialogs:
            dA, dB = dialogs(fa), dialogs(fb)
            if collections.Counter(dA) != collections.Counter(dB):
                xa = collections.Counter(dA) - collections.Counter(dB)
                xb = collections.Counter(dB) - collections.Counter(dA)
                notes.append('dialogs: %d only in A, %d only in B, e.g. A: %s | B: %s' % (
                    sum(xa.values()), sum(xb.values()),
                    next(iter(xa), ('', ''))[0][:90], next(iter(xb), ('', ''))[0][:90]))
            elif dA != dB:
                notes.append('dialogs: same dialogs, other order')
        if notes:
            differing.append(t)
            print('%-60s DIFFERENT\n    ' % t + '\n    '.join(notes))
        else:
            same += 1
            print('%-60s same' % t)
    print('\n%d tests compared: %d same, %d different' % (len(tests), same, len(differing)))


if __name__ == '__main__':
    main()
