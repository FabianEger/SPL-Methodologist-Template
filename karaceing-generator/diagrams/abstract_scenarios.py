"""The abstract inconsistency scenarios (F. Eger, "Variability Inconsistency Scenarios in Multi-Model Domains",
2026-10-20) as checkable step patterns, and the evidence matrix: which concrete scenario runs show which step.

Every step of an abstract sub-scenario (the stakeholder actions and the inconsistencies "introduced from the following
step onward") is a predicate over the evidence of a concrete run (evidence.json, see evidence.py). A predicate returns
the effects (or dialogs, VitruvOCL results) that show the step in the run; an empty result means the run does not show
the step. Domain 1 is the role whose stakeholder made the first change; domain 2 is any other role (the BOM is a
shared model, not a domain).

Run:  python3 abstract_scenarios.py      (after evidence.py)   writes abstract_evidence.json and docs/SCENARIO_EVIDENCE.md
"""
import json, os, re

HERE = os.path.dirname(os.path.abspath(__file__))
TEMPLATE = os.path.abspath(os.path.join(HERE, '..', '..'))
SHARED = ('BOM', 'VE', '', '?')


# ------------------------------------------------------------------ effect predicates
def eff(ev, space, dom=None, by=None, kinds=None, frole=None, text=None):
    """Effects of the run in the space; dom 1 = domain 1, 2 = any other domain (not the shared BOM)."""
    d1 = ev['domain1']
    out = []
    for step, sp, role, b, kind, what, fr in ev['effects']:
        if sp != space or (by and b != by) or (kinds and kind not in kinds):
            continue
        if dom == 1 and role != d1 and not (sp == 'NOTE' and role == 'VE'):
            continue
        if dom == 2 and (role == d1 or role in SHARED):
            continue
        if frole == 'same' and fr != role:            # trace link to a feature of the artefact's own domain
            continue
        if text and text not in what:
            continue
        out.append(f"step {step}: {sp}{'' if sp in ('CFG', 'OCL') else ('(' + role + ')')} {kind} {what}" + (f" (by {b})" if sp in ('PS', 'SS') else ''))
    return out


def dialogs(ev, *fragments, answer=None, dom=None):
    """Dialogs of the reverse FCPRs / Feature CPRs whose question contains all fragments (and the answer)."""
    out = []
    for dl in ev['dialogs']:
        q = dl['q'] or ''
        if not all(f in q for f in fragments) or (answer and not (dl['a'] or '').startswith(answer)):
            continue
        m = re.search(r'in the (\w+) model', q)
        role = m.group(1) if m else None
        if dom == 1 and role != ev['domain1'] or dom == 2 and (role is None or role == ev['domain1'] or role == 'KA'):
            continue
        out.append(f"step {dl['step']}: dialog “{q[:110]}…” → {dl['a']}")
    return out


def ocl(ev, kind):
    """VitruvOCL: 'invalid' = a configuration violates a constraint after the change that it did not violate before;
    'valid' = a configuration violated a constraint before the change and does not any more; 'outdated' = the final
    check reports a configuration (deprecated selected feature, unselected mandatory child, ...)."""
    checks = ev.get('ocl_checks') or []
    if kind == 'outdated':
        return [f"VitruvOCL after the scenario: {v}" for v in (ev.get('ocl_violated') or [])
                if re.search(r'D1_|T3_|T4_', v)]
    if len(checks) < 2:
        return []
    before, after = set(checks[-2]['violations']), set(checks[-1]['violations'])
    diff = after - before if kind == 'invalid' else before - after
    return [f"VitruvOCL {'newly violated' if kind == 'invalid' else 'no longer violated'}: {v}" for v in sorted(diff)]


def either(*lists):
    out = []
    for l in lists:
        out += l
    return out


def mapped_to_existing(ev, dom):
    """Trace links to a feature of the artefact's own domain that existed before the run (not added by it)."""
    added = {w for _, sp, _, _, k, w, _ in ev['effects'] if sp == 'PS' and k == 'add'}
    return [e for e in eff(ev, 'MAP', dom, kinds=('map',), frole='same') if e.split(' map ')[1].split(' - ')[0] not in added]


def kept_trace_feature(ev, dom):
    """A trace link of a removed artefact was removed while its feature stays (it has other realisations)."""
    removed_features = {w for _, sp, _, _, k, w, _ in ev['effects'] if sp == 'PS' and k == 'remove'}
    return [e for e in eff(ev, 'MAP', dom, kinds=('unmap',), frole='same')
            if e.split(' unmap ')[1].split(' - ')[0] not in removed_features]


def unmapped_feature_removed(ev, dom):
    removed_features = {w for _, sp, _, _, k, w, _ in ev['effects'] if sp == 'PS' and k == 'remove'}
    return [e for e in eff(ev, 'MAP', dom, kinds=('unmap',), frole='same')
            if e.split(' unmap ')[1].split(' - ')[0] in removed_features]


# ------------------------------------------------------------------ the abstract sub-scenarios
# (step, stakeholder, action / inconsistency, predicate)
S = {
    '1.1': [
        ('1', 'VE domain 1', 'adds a feature to the UVL model of domain 1', lambda e: eff(e, 'PS', 1, 'stakeholder', ('add',))),
        ('2a', 'SS engineer 1', 'mismatch PS / SS domain 1 (resolved: the Feature CPRs create or map the realising artefact)',
         lambda e: either(eff(e, 'SS', 1, 'CPR', ('add',)), dialogs(e, 'existing element', answer='Existing'))),
        ('2b', 'SS engineer 1', 'trace link missing (resolved: the Feature CPRs add it)', lambda e: eff(e, 'MAP', 1, kinds=('map',), frole='same')),
        ('2c', 'Configuration manager', 'earlier products do not reflect the feature (ConfigCPRs add it, not selected)', lambda e: eff(e, 'CFG', kinds=('add',))),
    ],
    '1.2': [
        ('1', 'VE domain 1', 'adds a feature to the UVL model of domain 1', lambda e: eff(e, 'PS', 1, 'stakeholder', ('add',))),
        ('2', 'SS engineer 1', 'implements the feature and adds the trace link', lambda e: eff(e, 'MAP', 1, kinds=('map',), frole='same')),
        ('3', 'SS engineer 2', 'has semantically overlapping artefacts but does not know the change (overlap CPRs notify or adapt)',
         lambda e: either(eff(e, 'NOTE', 2), eff(e, 'SS', 2, 'CPR'))),
    ],
    '1.3': [
        ('1', 'VE domain 1', 'adds a feature to the UVL model of domain 1', lambda e: eff(e, 'PS', 1, 'stakeholder', ('add',))),
        ('2', 'SS engineer 1', 'implements the feature and adds the trace link', lambda e: eff(e, 'MAP', 1, kinds=('map',), frole='same')),
        ('3', 'SS engineer 2', 'adapts the solution space of domain 2', lambda e: eff(e, 'SS', 2, 'stakeholder')),
        ('4a', 'PS engineer 2', 'the SS-2 change is not reflected in the UVL model of domain 2 (reverse FCPR: new feature in PS 2)',
         lambda e: either(eff(e, 'PS', 2, kinds=('add',)), dialogs(e, 'has no feature', answer='New feature', dom=2))),
        ('4b', 'PS engineer 2', 'the SS-2 change has a feature in PS 2 but no trace link (reverse FCPR: trace link to a feature of domain 2)',
         lambda e: mapped_to_existing(e, 2)),
    ],
    '1.4': [
        ('1', 'VE domain 1', 'adds a feature to the UVL model of domain 1', lambda e: eff(e, 'PS', 1, 'stakeholder', ('add',))),
        ('3', 'SS engineer 2', 'adapts the solution space of domain 2', lambda e: either(eff(e, 'SS', 2, 'stakeholder'), eff(e, 'SS', 2, 'CPR', ('add',)))),
        ('3′', 'PS engineer 2', 'adds a feature to the UVL model of domain 2', lambda e: eff(e, 'PS', 2, kinds=('add',))),
        ('4', 'Configuration manager', 'earlier products do not reflect the change', lambda e: [x for x in eff(e, 'CFG', kinds=('add',))]),
    ],
    '2.1': [
        ('1', 'VE domain 1', 'adds a constraint', lambda e: [c for c in (f"{c['op']} {c['id']}: {c['constraint']}" for c in e.get('constraint_changes', [])) if c.startswith('added')]),
        ('2c', 'Configuration manager', 'earlier products are no longer valid (VitruvOCL)', lambda e: ocl(e, 'invalid')),
    ],
    '3.1': [
        ('1', 'SS engineer 1', 'adds an artefact to the solution space of domain 1', lambda e: eff(e, 'SS', 1, 'stakeholder', ('add',))),
        ('2a/2b', 'VE domain 1', 'the artefact is not mapped to a feature (reverse FCPR: trace link)', lambda e: eff(e, 'MAP', 1, kinds=('map',), frole='same')),
        ('2c', 'SS engineer 2', 'overlapping artefacts in domain 2 (overlap CPRs notify or adapt)', lambda e: either(eff(e, 'NOTE', 2), eff(e, 'SS', 2, 'CPR'))),
    ],
    '3.2': [
        ('1', 'SS engineer 1', 'adds an artefact to the solution space of domain 1', lambda e: eff(e, 'SS', 1, 'stakeholder', ('add',))),
        ('2', 'SS engineer 2', 'adapts the solution space of domain 2', lambda e: eff(e, 'SS', 2, 'stakeholder')),
        ('3a', 'VE domain 2', 'the SS-2 artefact is not mapped to a PS-2 feature (reverse FCPR: trace link)', lambda e: mapped_to_existing(e, 2)),
        ('3b', 'VE domain 2', 'the SS-2 artefact has no feature in PS 2 (reverse FCPR: new feature)', lambda e: eff(e, 'PS', 2, 'CPR', ('add',))),
    ],
    '3.3': [
        ('1', 'SS engineer 1', 'adds an artefact to the solution space of domain 1', lambda e: eff(e, 'SS', 1, 'stakeholder', ('add',))),
        ('2', 'VE domain 1', 'adds a feature for it to the UVL model of domain 1', lambda e: eff(e, 'PS', 1, kinds=('add',))),
        ('3', 'Configuration manager', 'earlier products do not reflect the change', lambda e: either(eff(e, 'CFG', kinds=('add',)), ocl(e, 'outdated'))),
    ],
    '3.4': [
        ('1', 'SS engineer 1', 'adds an artefact to the solution space of domain 1', lambda e: eff(e, 'SS', 1, 'stakeholder', ('add',))),
        ('2', 'SS engineer 2', 'adapts the solution space of domain 2', lambda e: either(eff(e, 'SS', 2, 'stakeholder'), eff(e, 'SS', 2, 'CPR', ('add',)))),
        ('3', 'PS engineer 2', 'adds a feature to the UVL model of domain 2', lambda e: eff(e, 'PS', 2, kinds=('add',))),
        ('4', 'Configuration manager', 'earlier products do not reflect the change', lambda e: either(eff(e, 'CFG', kinds=('add',)), ocl(e, 'outdated'))),
    ],
    '4.1': [
        ('1', 'VE domain 1', 'removes a feature of domain 1', lambda e: eff(e, 'PS', 1, 'stakeholder', ('remove',))),
        ('2a/2b', 'SS engineer 1', 'realising artefacts / trace links of the removed feature (Feature CPR: delete or re-map)',
         lambda e: either(dialogs(e, 'was removed', dom=1), eff(e, 'MAP', 1, kinds=('unmap',)))),
        ('2c', 'Configuration manager', 'earlier products select the removed feature (ConfigCPR: deprecated, VitruvOCL D1)',
         lambda e: either(eff(e, 'CFG', kinds=('deprecate', 'remove')), ocl(e, 'outdated'))),
    ],
    '4.2': [
        ('1', 'VE domain 1', 'removes a feature of domain 1', lambda e: eff(e, 'PS', 1, 'stakeholder', ('remove',))),
        ('2', 'SS engineer 1', 'deletes the realising artefact', lambda e: eff(e, 'SS', 1, kinds=('remove',))),
        ('3', 'SS engineer 2', 'has overlapping artefacts, unaware of the removal (overlap CPRs notify or adapt)',
         lambda e: either(eff(e, 'NOTE', 2), eff(e, 'SS', 2, 'CPR', ('remove',)))),
    ],
    '4.3': [
        ('1', 'VE domain 1', 'removes a feature of domain 1', lambda e: eff(e, 'PS', 1, 'stakeholder', ('remove',))),
        ('2', 'SS engineer 1', 'deletes the realising artefact', lambda e: eff(e, 'SS', 1, kinds=('remove',))),
        ('3', 'SS engineer 2', 'adapts the solution space of domain 2', lambda e: eff(e, 'SS', 2, 'stakeholder', ('remove', 'change'))),
        ('4a/4b', 'PS engineer 2', 'trace link to the removed SS-2 artefact; the PS-2 feature has other realisations and stays (reverse FCPR removes the link)',
         lambda e: kept_trace_feature(e, 2)),
    ],
    '4.4': [
        ('1', 'VE domain 1', 'removes a feature of domain 1', lambda e: eff(e, 'PS', 1, 'stakeholder', ('remove',))),
        ('2', 'SS engineer 1', 'deletes the realising artefact', lambda e: eff(e, 'SS', 1, kinds=('remove',))),
        ('3', 'SS engineer 2', 'adapts the solution space of domain 2', lambda e: eff(e, 'SS', 2, 'stakeholder', ('remove', 'change'))),
        ('4', 'PS engineer 2', 'removes the PS-2 feature that has no other realisation', lambda e: eff(e, 'PS', 2, kinds=('remove',))),
        ('4′', 'Configuration manager', 'earlier products do not reflect the change', lambda e: either(eff(e, 'CFG', kinds=('deprecate', 'remove')), ocl(e, 'outdated'))),
    ],
    '5.1': [
        ('1', 'VE domain 1', 'removes a constraint', lambda e: [c for c in (f"{c['op']} {c['id']}: {c['constraint']}" for c in e.get('constraint_changes', [])) if c.startswith('removed')]),
        ('2c', 'Configuration manager', 'earlier invalid configurations are now valid (VitruvOCL)', lambda e: ocl(e, 'valid')),
    ],
    '6.1': [
        ('1', 'SS engineer 1', 'removes an artefact of domain 1', lambda e: eff(e, 'SS', 1, 'stakeholder', ('remove',))),
        ('2a', 'VE domain 1', 'trace link to the removed artefact (reverse FCPR removes it)', lambda e: eff(e, 'MAP', 1, kinds=('unmap',), frole='same')),
        ('2b', 'VE domain 1', 'the PS-1 feature has no other realisation (reverse FCPR asks: remove or keep)', lambda e: dialogs(e, 'has no realisation', dom=None) and [d for d in dialogs(e, 'has no realisation')]),
        ('2c', 'SS engineer 2', 'overlapping artefacts in domain 2 (overlap CPRs notify or adapt)', lambda e: either(eff(e, 'NOTE', 2), eff(e, 'SS', 2, 'CPR', ('remove',)))),
    ],
    '6.2': [
        ('1', 'SS engineer 1', 'removes an artefact of domain 1', lambda e: eff(e, 'SS', 1, 'stakeholder', ('remove',))),
        ('2', 'SS engineer 2', 'adapts the solution space of domain 2', lambda e: either(eff(e, 'SS', 2, 'stakeholder', ('remove', 'change')), eff(e, 'SS', 2, 'CPR', ('remove',)))),
        ('3a', 'VE domain 2', 'trace links still refer to the removed SS-2 artefact (reverse FCPR removes them)', lambda e: eff(e, 'MAP', 2, kinds=('unmap',), frole='same')),
        ('3b', 'VE domain 2', 'a PS-2 feature has no realisation any more (reverse FCPR asks; removed)', lambda e: unmapped_feature_removed(e, 2)),
    ],
    '6.3': [
        ('1', 'SS engineer 1', 'removes an artefact of domain 1', lambda e: eff(e, 'SS', 1, 'stakeholder', ('remove',))),
        ('2', 'VE domain 1', 'removes the corresponding feature of domain 1', lambda e: eff(e, 'PS', 1, kinds=('remove',))),
        ('3', 'Configuration manager', 'earlier products do not reflect the change', lambda e: either(eff(e, 'CFG', kinds=('deprecate', 'remove')), ocl(e, 'outdated'))),
    ],
    '6.4': [
        ('1', 'SS engineer 1', 'removes an artefact of domain 1', lambda e: eff(e, 'SS', 1, 'stakeholder', ('remove',))),
        ('2', 'SS engineer 2', 'adapts the solution space of domain 2', lambda e: eff(e, 'SS', 2, 'stakeholder', ('remove', 'change'))),
        ('3', 'PS engineer 2', 'removes the corresponding feature of domain 2', lambda e: eff(e, 'PS', 2, kinds=('remove',))),
        ('3′', 'Configuration manager', 'earlier products do not reflect the change', lambda e: either(eff(e, 'CFG', kinds=('deprecate', 'remove')), ocl(e, 'outdated'))),
    ],
}

# Steps that are alternatives (an instance shows one of them) or conditional ("possibly", "if the feature has no other
# realisation"): an instance is complete without them; the sub-scenario needs at least one instance for each.
ALTERNATIVES = {'1.3': [('4a', '4b')], '3.2': [('3a', '3b')]}
CONDITIONAL = {'2.1': ['2c'], '5.1': ['2c'], '6.1': ['2b'], '6.2': ['3b']}

# the spaces each abstract scenario affects (Table 3.1 of the scenario document): PS2 = problem space of the other domain
AFFECTS_PS2 = {'1.3', '1.4', '3.2', '3.4', '4.3', '4.4', '6.2', '6.4'}


def main():
    ev = json.load(open(os.path.join(HERE, 'evidence.json')))
    runs = {}
    for folder, e in ev.items():
        m = re.match(r'Scenario\dTest\.scenario(\d)(\d)([A-Z])$', folder)
        if m:
            runs[f"{m.group(1)}.{m.group(2)}-{m.group(3)}"] = e
    matrix = {}
    for sub, steps in S.items():
        rows = []
        for sid, e in sorted(runs.items()):
            if not sid.startswith(sub + '-'):
                continue
            shown = {st: pred(e) for st, _, _, pred in steps}
            optional = set(CONDITIONAL.get(sub, [])) | {st for g in ALTERNATIVES.get(sub, []) for st in g}
            complete = all(v for st, v in shown.items() if st not in optional) and \
                all(any(shown[st] for st in g) for g in ALTERNATIVES.get(sub, []))
            rows.append(dict(instance=sid, shown=shown, complete=complete))
        # other runs that show the whole pattern as well (e.g. a 1.3 instance that also shows 1.4)
        also = [sid for sid, e in sorted(runs.items()) if not sid.startswith(sub + '-') and all(pred(e) for _, _, _, pred in steps)]
        uncovered = [st for st, _, _, _ in steps if not any(r['shown'][st] for r in rows)]
        matrix[sub] = dict(uncovered=uncovered, steps=[dict(step=st, who=who, what=what) for st, who, what, _ in steps], instances=rows, also=also,
                           affects_ps2=sub in AFFECTS_PS2)
    json.dump(matrix, open(os.path.join(HERE, 'abstract_evidence.json'), 'w'), indent=1)
    write_markdown(matrix)
    for sub, m in matrix.items():
        print(sub, 'UNCOVERED ' + ','.join(m['uncovered']) if m['uncovered'] else 'all steps shown', '|',
              ' '.join(f"{r['instance']}{'' if r['complete'] else '(incomplete: ' + ','.join(k for k, v in r['shown'].items() if not v) + ')'}" for r in m['instances']),
              '| also:', ' '.join(m['also']))


def write_markdown(matrix):
    lines = ['# Evidence of the abstract inconsistency scenarios', '',
             'Generated by `karaceing-generator/diagrams/abstract_scenarios.py` from the change-propagation logs of the concrete',
             'scenario runs (`evidence.py`). For every step of an abstract sub-scenario the table lists what the run shows',
             '(effect, dialog of a consistency rule, VitruvOCL result). Domain 1 is the role whose stakeholder makes the first',
             'change; "PS 2" is the subtree of the feature model of another role. A step written by "CPR" was resolved by a',
             'consistency rule (after the stakeholder answered its dialog, if it asked).', '']
    for sub, m in matrix.items():
        lines.append(f"## Scenario {sub}" + (' (affects the problem space of domain 2)' if m['affects_ps2'] else ''))
        lines.append('')
        insts = m['instances']
        lines.append('| Step | Stakeholder | Action / inconsistency | ' + ' | '.join(r['instance'] for r in insts) + ' |')
        lines.append('|---|---|---|' + '---|' * len(insts))
        for st in m['steps']:
            cells = []
            for r in insts:
                shown = r['shown'][st['step']]
                cells.append(('✓ ' + '<br>'.join(x.replace('|', '/') for x in shown[:2]) + (' …' if len(shown) > 2 else '')) if shown else '✗')
            lines.append(f"| {st['step']} | {st['who']} | {st['what']} | " + ' | '.join(cells) + ' |')
        lines.append('')
        lines.append('All steps are shown by at least one instance.' if not m['uncovered'] else 'Not shown: ' + ', '.join(m['uncovered']) + '.')
        if m['also']:
            lines.append('')
            lines.append('Other concrete scenarios that show all steps of this pattern as well: ' + ', '.join(m['also']) + '.')
        lines.append('')
    out = os.path.join(TEMPLATE, 'docs', 'SCENARIO_EVIDENCE.md')
    open(out, 'w').write('\n'.join(lines))


if __name__ == '__main__':
    main()
