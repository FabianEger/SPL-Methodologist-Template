"""Additions to the stakeholder-role feature models of KA-RaceIng (SPL_FeatureModels_v2_Stakeholders) that the case
study needs. initstate.py and oclgen.py apply them right after loading the models, so both scripts keep the same
features and the same constraint names (C001 ... C113 from the models, then the additions).

2026-12-14 (decision of Fabian): an artefact realises only features of its own domain. In the models, the ELEC device
BOTSSwitch realised the DES feature BrakeOverTravelSwitch. It gets a twin feature in its own domain, elec.BOTSSwitch,
in the group of the DES feature's kind below elec.ShutdownCircuit, and a cross-domain constraint (C114) relates the
twin to the DES feature. Each car selects the twin exactly when it selects the DES feature. Requirements that trace to
the DES feature also trace to the twin, so the requirement traces of the BOTS device stay as they were.
"""

# (twin, parent of the twin, feature of the other domain)
TWINS = [('elec.BOTSSwitch', 'elec.ShutdownCircuit', 'des.BrakeOverTravelSwitch')]


def extend(feats, cons):
    """Adds the twin features (after the features of their parent's group) and one constraint per twin."""
    for twin, parent, other in TWINS:
        if twin in feats:
            continue
        kind = feats[other]['group']
        gkey = next((d['gkey'] for d in feats.values() if d['parent'] == parent and d['group'] == kind), (parent, 'twin'))
        feats[twin] = {'parent': parent, 'group': kind, 'gkey': gkey, 'abstract': False, 'type': None, 'attrs': {},
                       'ref': False}
        cons.append((('iff', ('var', twin), ('var', other)), f'{twin} <=> {other}', __file__))


def complete(selection):
    """A configuration (feature -> value) selects a twin as it selects the feature of the other domain."""
    for twin, _, other in TWINS:
        if twin not in selection and other in selection:
            selection[twin] = selection[other]


def twin_features():
    return {twin for twin, _, _ in TWINS}


def is_twin_pair(a, b):
    """true for a twin and its feature of the other domain (their artefacts overlap already; no extra overlap link)."""
    return any({a, b} == {twin, other} for twin, _, other in TWINS)


def with_twins(features):
    """The features of a requirement plus the twins of those of them that have one."""
    out = list(features)
    for twin, _, other in TWINS:
        if other in out and twin not in out:
            out.append(twin)
    return out
