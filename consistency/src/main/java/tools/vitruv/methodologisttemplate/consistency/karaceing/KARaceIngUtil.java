package tools.vitruv.methodologisttemplate.consistency.karaceing;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.util.EcoreUtil;

import UVLPackage.Feature;
import UVLPackage.FeatureTree;
import UVLPackage.Group;
import tools.vitruv.methodologisttemplate.consistency.EMFUtil;
import tools.vitruv.methodologisttemplate.consistency.FeatureTreeUtil;

/**
 * Helper functions used by the KA-RaceIng reactions (feature model navigation, domain labels and
 * the generic creation of counterparts for overlapping artefacts).
 */
public final class KARaceIngUtil {

    /** Correspondence tag between semantically overlapping artefacts of two domains. */
    public static final String OVERLAP = "overlap";
    /** Correspondence tag between a requirement of the PRJ specification and an artefact. */
    public static final String REQUIREMENT = "requirement";
    /**
     * Tag of the links between a requirement and the features of other domains (2026-12-14, decision of Fabian): a
     * requirement traces to these features, it does not realise them. Requirements are no domain model; only a link
     * to a feature of the PRJ domain is a mapping link (untagged).
     */
    public static final String TRACE = "trace";
    /** Name of the domain root feature of the project domain (PRJ), whose features requirements realise. */
    public static final String PRJ_ROOT = "ProjectAndRequirements";

    private KARaceIngUtil() {
    }

    // ------------------------------------------------------------------ naming

    /** Displayable name (name, id or instanceName attribute, else the class name). */
    public static String nameOf(EObject object) {
        return object == null ? "<none>" : EMFUtil.getNameOf(object);
    }

    /**
     * Label of the domain model an element belongs to: the name of the root element of its
     * resource (DES, CRASH, KIN, AERO, ELEC, SIM, THERMO, VAL, PRJ, the BOM or BRAKE). For an
     * element that was already removed from its model, "removed element" is returned.
     */
    public static String domainOf(EObject object) {
        if (object == null || object.eResource() == null || object.eResource().getContents().isEmpty()) {
            return "removed element";
        }
        return nameOf(object.eResource().getContents().get(0));
    }

    /** true if the element is still contained in a model resource (not deleted). */
    /**
     * The main realisation among several elements that realise the same feature: the outermost element (not
     * contained in another candidate); if several are outermost, the only one that can contain elements.
     * Returns null if this is still ambiguous.
     */
    public static EObject outermost(List<? extends EObject> candidates) {
        List<EObject> outer = new ArrayList<>();
        for (EObject c : candidates) {
            if (candidates.stream().noneMatch(o -> o != c && EcoreUtil.isAncestor(o, c))) {
                outer.add(c);
            }
        }
        if (outer.size() == 1) {
            return outer.get(0);
        }
        List<EObject> containers = outer.stream().filter(o -> !o.eClass().getEAllContainments().isEmpty()).toList();
        return containers.size() == 1 ? containers.get(0) : null;
    }

    public static boolean isAlive(EObject object) {
        return object != null && object.eResource() != null;
    }

    /**
     * The elements that are still contained in a model (the result of "retrieve many" is an Iterable), in a fixed order:
     * by model file, then by URI fragment. 2026-12-17: Vitruvius collects the corresponding elements of
     * "retrieve many" in a {@code HashSet} of EObjects (identity hash codes), so their order, and with it the first
     * feature of a container, the order of the choices and the order of the dialogs, changed from run to run.
     */
    public static <T extends EObject> List<T> alive(Iterable<T> objects) {
        List<T> result = new ArrayList<>();
        if (objects != null) {
            for (T object : objects) {
                if (isAlive(object)) {
                    result.add(object);
                }
            }
        }
        result.sort(java.util.Comparator.comparing(KARaceIngUtil::stableKey));
        return result;
    }

    /**
     * The given elements in the order of {@link #alive}, without leaving out the detached ones (they come last, in the
     * order given). For loops over a "retrieve many" result whose order decides the order of the dialogs (2026-12-17).
     */
    public static <T extends EObject> List<T> inStableOrder(Iterable<T> objects) {
        List<T> result = new ArrayList<>();
        if (objects != null) {
            for (T object : objects) {
                result.add(object);
            }
        }
        result.sort(java.util.Comparator.comparing(KARaceIngUtil::stableKey));
        return result;
    }

    /** Model file and URI fragment of a contained element: the same in every run for the same model content. */
    private static String stableKey(EObject object) {
        org.eclipse.emf.ecore.resource.Resource resource = object == null ? null : object.eResource();
        if (resource == null) {
            return "\uffff";
        }
        return resource.getURI().lastSegment() + "#" + resource.getURIFragment(object);
    }

    // ------------------------------------------------------------------ feature model

    /** The feature and all features below it, parents before children. */
    public static List<Feature> featureAndDescendants(Feature feature) {
        List<Feature> result = new ArrayList<>();
        result.add(feature);
        feature.eAllContents().forEachRemaining(o -> {
            if (o instanceof Feature f) {
                result.add(f);
            }
        });
        return result;
    }

    /** The parent feature of a feature, or null for the root feature or a detached feature. */
    public static Feature parentFeature(Feature feature) {
        if (feature == null || feature.eContainer() == null) {
            return null;
        }
        EObject parent = feature.eContainer().eContainer();
        return parent instanceof Feature f ? f : null;
    }

    /**
     * The domain root feature (the child of the root feature) above or equal to the given feature,
     * or null if the feature is the root feature itself or detached.
     */
    public static Feature domainRootOf(Feature feature) {
        Feature current = feature;
        while (current != null) {
            Feature parent = parentFeature(current);
            if (parent != null && FeatureTreeUtil.isRootFeature(parent)) {
                return current;
            }
            current = parent;
        }
        return null;
    }

    /** All features of the domain (stakeholder role) the given feature belongs to, root first. */
    public static List<Feature> featuresOfDomain(Feature anyFeatureOfDomain) {
        Feature domainRoot = domainRootOf(anyFeatureOfDomain);
        return domainRoot == null ? List.of(anyFeatureOfDomain) : featureAndDescendants(domainRoot);
    }

    /**
     * The name of a new feature for the artefact: the artefact's name, or, if a feature of that name exists already
     * (feature names are unique in the product line, e.g. the ELEC feature of the element the artefact overlaps with),
     * the name prefixed with its domain, e.g. SimXPulseInverter (2026-12-14).
     */
    public static String newFeatureName(EObject artefact, EObject anyElementOfFeatureModel) {
        String name = nameOf(artefact);
        if (findFeature(anyElementOfFeatureModel, name) == null) {
            return name;
        }
        String domain = domainOf(artefact);
        String prefix = domain.isEmpty() ? "" : domain.substring(0, 1).toUpperCase() + domain.substring(1).toLowerCase();
        return prefix + name;
    }

    /** true for a feature of the project domain (PRJ), which requirements realise. */
    public static boolean isPrjFeature(Feature feature) {
        Feature root = domainRootOf(feature);
        return root != null && PRJ_ROOT.equals(root.getName());
    }

    /** true if the link between the feature and the artefact is a trace (a requirement and a feature outside PRJ). */
    public static boolean isTrace(Feature feature, EObject artefact) {
        return isRequirement(artefact) && !isPrjFeature(feature);
    }

    /** All features of the feature model the given feature belongs to (root first). */
    public static List<Feature> allFeatures(Feature anyFeature) {
        Feature root = anyFeature;
        while (parentFeature(root) != null) {
            root = parentFeature(root);
        }
        return featureAndDescendants(root);
    }

    /** All features of the feature model: those of the domain of the given feature first, then the others. */
    public static List<Feature> domainFirst(Feature anyFeatureOfDomain) {
        List<Feature> result = new ArrayList<>(featuresOfDomain(anyFeatureOfDomain));
        for (Feature f : allFeatures(anyFeatureOfDomain)) {
            if (!result.contains(f)) {
                result.add(f);
            }
        }
        return result;
    }

    public static List<String> featureNames(List<Feature> features) {
        return features.stream().map(Feature::getName).collect(Collectors.toList());
    }

    /** Finds a feature by name in the feature model the given element belongs to. */
    public static Feature findFeature(EObject anyElementOfModel, String name) {
        EObject root = EcoreUtil.getRootContainer(anyElementOfModel);
        for (var it = root.eAllContents(); it.hasNext();) {
            if (it.next() instanceof Feature f && name.equals(f.getName())) {
                return f;
            }
        }
        return null;
    }

    /** true if the object is the feature tree (used to recognise the root group). */
    public static boolean isFeatureTree(EObject object) {
        return object instanceof FeatureTree;
    }

    /** The group a feature is directly contained in. */
    public static Group groupOf(Feature feature) {
        return feature.eContainer() instanceof Group g ? g : null;
    }

    /** true for a requirement of the requirements specification. */
    public static boolean isRequirement(EObject object) {
        return KARaceIngOverlapRules.isRequirement(object);
    }

    /** true for an artefact a requirement can trace to (alive, in a solution-space model, not a feature or requirement). */
    public static boolean isTraceableArtefact(EObject object) {
        return isAlive(object) && !(object instanceof Feature) && KARaceIngOverlapRules.isSolutionArtefact(object);
    }

    public static List<String> nameList(List<? extends EObject> objects) {
        return objects.stream().map(KARaceIngUtil::nameOf).collect(Collectors.toList());
    }
}
