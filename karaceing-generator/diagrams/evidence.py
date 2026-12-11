"""Evidence of the abstract inconsistency scenarios in the concrete scenario runs.

For every concrete scenario (snapshot folder written with -Dkaraceing.snapshotDir) this script derives from the
change-propagation log which spaces were changed, in which domain, and by whom:

  * PS(role)  : features of the role's subtree of the feature model added / removed
  * SS(role)  : artefacts of the role's solution-space models added / removed / changed
  * MAP(role) : trace links (untagged correspondences feature <-> artefact of the role) added / removed
  * CFG       : configurations changed (feature added / removed / deprecated)
  * OCL       : cross-tree constraints of the feature model added / removed / changed
  * NOTE(role): notifications to the role's engineer (overlap CPRs)

"by" is the stakeholder (the change the test makes through a view) or the CPRs (consequential changes).
Domain 1 is the role of the first change of the scenario; every other role is a domain 2.

Run:  python3 evidence.py <snapdir>      writes evidence.json (used by build_explorer.py and by EVIDENCE.md)
"""
import json, os, re, sys
import xml.etree.ElementTree as ET

HERE = os.path.dirname(os.path.abspath(__file__))
TEMPLATE = os.path.abspath(os.path.join(HERE, '..', '..'))
INIT = os.path.join(TEMPLATE, 'vsum', 'src', 'test', 'resources', 'initialstate')

ROLE_OF_SUBTREE = {'ProjectAndRequirements': 'PRJ', 'DesignEngineering': 'DES', 'CrashStructure': 'CRASH',
                   'Kinematics': 'KIN', 'Aerodynamics': 'AERO', 'Thermodynamics': 'THERMO',
                   'ElectricalEngineering': 'ELEC', 'Simulation': 'SIM', 'Validation': 'VAL'}
ROLE_OF_FILE = {'prj.requirements': 'PRJ', 'des.cad': 'DES', 'des.brakesystem': 'DES', 'crash.cad': 'CRASH',
                'kin.cad': 'KIN', 'aero.cad': 'AERO', 'thermo.thermal': 'THERMO', 'elec.electrical': 'ELEC',
                'sim.simulink': 'SIM', 'val.testbench': 'VAL', 'karaceing.bom': 'BOM'}
ROLE_OF_ENGINEER = {'Project Manager': 'PRJ', 'Design Engineer': 'DES', 'Crash Structure Engineer': 'CRASH',
                    'Kinematics Engineer': 'KIN', 'Aerodynamics Engineer': 'AERO', 'Thermodynamics Engineer': 'THERMO',
                    'Electrical Engineer': 'ELEC', 'Simulation Engineer': 'SIM', 'Validation Engineer': 'VAL',
                    'Procurement Manager': 'BOM', 'Variability Engineer': 'VE', 'Product Line Engineer': 'VE'}
# value objects of the models: their changes count as a change of the containing artefact, not as an own artefact
VALUE_CLASSES = {'Material', 'LineSegment', 'Circle', 'Vector2', 'Parameter', 'TestStep', 'CarValue', 'ItemType',
                 'ParameterDefinition', 'StringParameterValue', 'DoubleParameterValue', 'IntegerParameterValue',
                 'BoolParameterValue', 'Pin', 'BusSignalMapping', 'IdentifierReference', 'LibraryLinkReference'}
CONSTRAINT_CLASSES = {'Constraint', 'Constraints', 'Reference', 'Negation', 'ParenthesisConst', 'BinaryConst',
                      'And', 'Or', 'Implication', 'Equivalence', 'Predicate', 'TermReference', 'Constant',
                      'ParenthesisExpression', 'BinaryExpression', 'Function'}


def feature_roles(uvl_file):
    """feature name -> role (subtree of the feature model it lies in)."""
    roles = {}
    if not os.path.exists(uvl_file):
        return roles
    root = ET.parse(uvl_file).getroot().find('tree/root/feature')

    def walk(f, role):
        roles[f.get('name')] = role
        for ch in f.findall('children'):
            for g in ch.findall('feature'):
                walk(g, role)
    for ch in root.findall('children'):
        for sub in ch.findall('feature'):
            walk(sub, ROLE_OF_SUBTREE.get(sub.get('name'), sub.get('name')))
    return roles


def config_state(config_file):
    """car -> {feature: (selected, deprecated)}"""
    out = {}
    if not os.path.exists(config_file):
        return out
    for c in ET.parse(config_file).getroot().iter():
        if c.tag.endswith('configuration') or c.get('name') and any(ch.tag == 'feature' for ch in c):
            feats = {}
            for f in c.findall('feature'):
                feats[f.get('name')] = (f.get('isSelected') == 'true', f.get('isDeprecated') == 'true')
            if feats:
                out[c.get('name')] = feats
    return out


def ocl_checks(folder):
    """The VitruvOCL checks recorded by the scenario (label, violated constraints per configuration)."""
    p = os.path.join(folder, 'constraints.json')
    if not os.path.exists(p):
        return [], []
    d = json.load(open(p))
    checks = [dict(label=c['label'], violations=sorted({f"{v['configuration']}: {v['constraint']}" for v in c['report'].get('violations', [])}))
              for c in d.get('checks', [])]
    return checks, d.get('changes', [])


def ocl_violations(folder):
    p = os.path.join(folder, 'ocl.json')
    if not os.path.exists(p):
        return None
    d = json.load(open(p))
    return sorted({f"{v['configuration']}: {v['constraint']}" for v in d.get('violations', [])})


class Effects:
    def __init__(self):
        self.items = []          # (step, space, role, by, kind, what, feature role of a trace link)

    def add(self, step, space, role, by, kind, what, frole=''):
        key = (step, space, role, by, kind, what, frole)
        if key not in self.items:
            self.items.append(key)


def classify(folder, init_roles):
    roles = dict(init_roles)
    roles.update(feature_roles(os.path.join(folder, 'karaceing.uvl')))
    log = json.load(open(os.path.join(folder, 'propagation.json')))
    eff = Effects()
    dialogs = []
    for step, entry in enumerate(log, 1):
        commit = entry['hops'] if isinstance(entry, dict) else entry
        for hop, pc in enumerate(commit):
            if 'error' in pc:
                continue
            # only the original change of the first hop is the stakeholder's; the originals of later hops are the
            # consequential changes of earlier ones
            for by, changes in (('stakeholder' if hop == 0 else 'CPR', pc['original']), ('CPR', pc['consequential'])):
                created = set()
                for c in changes:
                    t = c['type']
                    el = c.get('affectedElement') or {}
                    if t == 'CreateEObject':
                        created.add(json.dumps(el, sort_keys=True))
                        continue
                    f = el.get('file') if isinstance(el, dict) else None
                    nv, ov = c.get('newValue'), c.get('oldValue')
                    obj = nv if isinstance(nv, dict) else ov if isinstance(ov, dict) else el
                    cls = obj.get('cls') if isinstance(obj, dict) else None
                    name = obj.get('name') if isinstance(obj, dict) else None
                    kind = 'add' if t.startswith('Insert') and isinstance(nv, dict) and json.dumps(nv, sort_keys=True) in created else \
                        'remove' if (t.startswith('Remove') and isinstance(ov, dict)) or t == 'DeleteEObject' else 'change'
                    if t == 'ReplaceSingleValuedEAttribute' and json.dumps(el, sort_keys=True) in created:
                        continue
                    file = (obj.get('file') if isinstance(obj, dict) else None) or f
                    if file == 'karaceing.uvl' or (file is None and cls == 'Feature'):
                        if cls == 'Feature' and kind in ('add', 'remove'):
                            eff.add(step, 'PS', roles.get(name, '?'), by, kind, name)
                        elif cls in CONSTRAINT_CLASSES or (isinstance(el, dict) and el.get('cls') in CONSTRAINT_CLASSES):
                            eff.add(step, 'OCL', '', by, 'change', (el.get('name') if isinstance(el, dict) else '') or 'constraints')
                    elif file == 'karaceing.config':
                        if cls == 'Feature' or (isinstance(el, dict) and el.get('cls') == 'Feature'):
                            fe = name if cls == 'Feature' else el.get('name')
                            if t == 'ReplaceSingleValuedEAttribute' and c.get('affectedFeature') == 'isDeprecated':
                                eff.add(step, 'CFG', '', by, 'deprecate', fe)
                            elif t == 'ReplaceSingleValuedEAttribute' and c.get('affectedFeature') == 'isSelected':
                                eff.add(step, 'CFG', '', by, 'select' if nv in ('true', True) else 'deselect', fe)
                            elif kind in ('add', 'remove'):
                                eff.add(step, 'CFG', '', by, kind, fe)
                    elif file in ROLE_OF_FILE:
                        role = ROLE_OF_FILE[file]
                        if cls in VALUE_CLASSES or kind == 'change':
                            owner = el.get('name') if isinstance(el, dict) else name
                            eff.add(step, 'SS', role, by, 'change', owner)
                        else:
                            eff.add(step, 'SS', role, by, kind, name)
            for i in pc.get('interactions', []):
                ch = i.get('choices') or []
                idx = int(i['selectedIndex']) if 'selectedIndex' in i else None
                if not ch:
                    continue            # notification (no choices)
                ans = ch[idx] if idx is not None and 0 <= idx < len(ch) else None
                d = dict(step=step, q=i.get('message'), a=ans, choices=ch)
                if d not in dialogs:
                    dialogs.append(d)
        if isinstance(entry, dict):
            for kind, cs in (('map', entry.get('corrAdded', [])), ('unmap', entry.get('corrRemoved', []))):
                for c in cs:
                    if 'error' in c or c.get('tag', '') != '':
                        continue
                    l, r = c.get('left'), c.get('right')
                    ends = [x for x in (l, r) if isinstance(x, dict)]
                    feat = next((x for x in ends if x.get('cls') == 'Feature' and x.get('file') in ('karaceing.uvl', None)), None)
                    art = next((x for x in ends if x is not feat), None)
                    if feat is None or art is None or art.get('file') == 'karaceing.config':
                        continue
                    role = ROLE_OF_FILE.get(art.get('file')) or (feat and roles.get(feat.get('name'))) or '?'
                    # who: a correspondence is always set by a CPR; it is the stakeholder's if the stakeholder chose it in a dialog
                    eff.add(step, 'MAP', role, 'CPR', kind, f"{feat.get('name')} - {art.get('name')}", roles.get(feat.get('name'), '?'))
            for msg in entry.get('notifications', []):
                m = re.match(r'\[Notify → ([^\]]+)\] (.*)', msg, re.S)
                if m:
                    eff.add(step, 'NOTE', ROLE_OF_ENGINEER.get(m.group(1), m.group(1)), 'CPR', 'notify', m.group(2)[:160])
    return eff.items, dialogs


def attach_rationales(folder, dialogs):
    """The rationale the test recorded for the scripted answer (decisions.json): the first rule whose fragments are all in
    the question and whose choice is the answer. Scripted answers precede the defaults, as in TestUserInteraction."""
    p = os.path.join(folder, 'decisions.json')
    rules = json.load(open(p)) if os.path.exists(p) else []
    for d in dialogs:
        q, a = d['q'] or '', d['a'] or ''
        for r in rules:
            if all(f in q for f in r['fragments']) and (a.startswith(r['choice']) if r['prefix'] else a == r['choice']):
                d['rationale'] = r['rationale']
                d['default'] = r['default']
                break


def domain_one(items):
    for step, space, role, by, kind, what, _ in items:
        if by == 'stakeholder' and space in ('PS', 'SS') and role not in ('', '?', 'BOM'):
            return role
    for step, space, role, by, kind, what, _ in items:
        if by == 'stakeholder' and space == 'OCL':
            return None
    return None


def summary(items, d1):
    """space key (PS1, SS1, MAP1, SS2, PS2, MAP2, CFG, OCL, NOTE2, BOM) -> {by: [what]}"""
    out = {}
    for step, space, role, by, kind, what, _ in items:
        if space in ('CFG', 'OCL'):
            key = space
        elif role == 'BOM':
            key = 'BOM'
        elif role in ('VE', ''):
            key = space + '1'
        else:
            key = space + ('1' if role == d1 else '2')
        out.setdefault(key, {}).setdefault(by, []).append(f"{kind} {what}" + ('' if key.endswith('1') or key in ('CFG', 'OCL', 'BOM') else f" [{role}]"))
    return out


def main(snap_dir):
    init_roles = feature_roles(os.path.join(INIT, 'karaceing.uvl'))
    init_cfg = config_state(os.path.join(INIT, 'karaceing.config'))
    result = {}
    for folder in sorted(os.listdir(snap_dir)):
        m = re.match(r'(Scenario\d|ReportScenario)Test\.(\w+)$', folder)
        if not m:
            continue
        path = os.path.join(snap_dir, folder)
        if not os.path.exists(os.path.join(path, 'propagation.json')):
            continue
        items, dialogs = classify(path, init_roles)
        d1 = domain_one(items)
        attach_rationales(path, dialogs)
        cfg = config_state(os.path.join(path, 'karaceing.config'))
        cfg_delta = []
        for car in sorted(set(init_cfg) | set(cfg)):
            a, b = init_cfg.get(car, {}), cfg.get(car, {})
            for fe in sorted(set(a) | set(b)):
                if a.get(fe) != b.get(fe):
                    cfg_delta.append([car, fe, a.get(fe), b.get(fe)])
        checks, constraint_changes = ocl_checks(path)
        result[folder] = dict(domain1=d1, ocl_checks=checks, constraint_changes=[{k: c.get(k) for k in ('op', 'id', 'constraint')} for c in constraint_changes], effects=[list(i) for i in items], summary=summary(items, d1), dialogs=dialogs,
                              config_delta=cfg_delta, ocl_violated=ocl_violations(path))
    out = os.path.join(HERE, 'evidence.json')
    json.dump(result, open(out, 'w'), indent=1)
    print('wrote', out, len(result), 'scenarios')


if __name__ == '__main__':
    main(sys.argv[1])
