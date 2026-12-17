"""Run / failed / errors / skipped per test class from Surefire reports, and the tests whose outcome differs
(DRAFT, AI-written, Claude, 2026-12-17).

Usage: python3 surefire_summary.py <reports A> [<reports B>]
A reports folder is a copy of <module>/target/surefire-reports (TEST-*.xml).
"""
import glob, os, sys
import xml.etree.ElementTree as ET


def load(folder):
    classes, cases = {}, {}
    for f in sorted(glob.glob(os.path.join(folder, 'TEST-*.xml'))):
        suite = ET.parse(f).getroot()
        name = suite.get('name').split('.')[-1]
        classes[name] = tuple(int(suite.get(k, 0)) for k in ('tests', 'failures', 'errors', 'skipped'))
        for case in suite.iter('testcase'):
            outcome = 'passed'
            for kind in ('failure', 'error', 'skipped'):
                el = case.find(kind)
                if el is not None:
                    outcome = kind + ': ' + (el.get('message') or '').split('\n')[0][:160]
                    break
            cases[name + '.' + case.get('name')] = outcome
    return classes, cases


def table(title, classes):
    print('%s\n%-40s %5s %7s %6s %7s' % (title, 'class', 'run', 'failed', 'errors', 'skipped'))
    tot = [0, 0, 0, 0]
    for name, v in sorted(classes.items()):
        print('%-40s %5d %7d %6d %7d' % ((name,) + v))
        tot = [a + b for a, b in zip(tot, v)]
    print('%-40s %5d %7d %6d %7d\n' % (('total',) + tuple(tot)))


a = load(sys.argv[1])
table('A: ' + sys.argv[1], a[0])
for k, v in sorted(a[1].items()):
    if v != 'passed':
        print('A  %s  %s' % (k, v))
if len(sys.argv) > 2:
    b = load(sys.argv[2])
    table('\nB: ' + sys.argv[2], b[0])
    for k, v in sorted(b[1].items()):
        if v != 'passed':
            print('B  %s  %s' % (k, v))
    print('\nOutcome differs:')
    for k in sorted(set(a[1]) | set(b[1])):
        if a[1].get(k) != b[1].get(k):
            print('  %s\n    A: %s\n    B: %s' % (k, a[1].get(k, '(not run)'), b[1].get(k, '(not run)')))
