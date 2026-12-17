package tools.vitruv.methodologisttemplate.vsum.karaceing;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.emf.ecore.EObject;

import tools.vitruv.change.atomic.EChange;
import tools.vitruv.change.composite.MetamodelDescriptor;
import tools.vitruv.change.correspondence.Correspondence;
import tools.vitruv.change.correspondence.view.EditableCorrespondenceModelView;
import tools.vitruv.change.interaction.UserInteractor;
import tools.vitruv.change.propagation.ChangePropagationObserver;
import tools.vitruv.change.propagation.ChangePropagationSpecification;
import tools.vitruv.change.utils.ResourceAccess;

/**
 * DRAFT (AI-written, Claude, 2026-12-17): makes the order in which Vitruvius runs the change propagation specifications
 * the same in every run. {@code VirtualModelBuilder} (Vitruvius 4.0.0) keeps the specifications in a {@code HashSet};
 * the generated specifications do not override {@code hashCode}, so the set's iteration order, and with it the order in
 * which the rules react to a change and ask their dialogs, followed the identity hash codes of one JVM run. This
 * wrapper gives each specification its position in the given list as hash code. As the set's table is larger than the
 * number of specifications, the set iterates in list order, i.e. in the order of
 * {@code KARaceIngChangePropagationSpecifications.all()}. Everything else is passed to the wrapped specification.
 */
final class StableOrderSpecification implements ChangePropagationSpecification {

    private final ChangePropagationSpecification delegate;
    private final int position;

    private StableOrderSpecification(ChangePropagationSpecification delegate, int position) {
        this.delegate = delegate;
        this.position = position;
    }

    /** The specifications, each wrapped with its position in the given order. */
    static List<ChangePropagationSpecification> inOrder(Iterable<ChangePropagationSpecification> specifications) {
        List<ChangePropagationSpecification> result = new ArrayList<>();
        for (ChangePropagationSpecification specification : specifications) {
            result.add(new StableOrderSpecification(specification, result.size()));
        }
        return result;
    }

    @Override
    public int hashCode() {
        return position;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof StableOrderSpecification s && s.delegate == delegate;
    }

    @Override
    public String toString() {
        return delegate.toString();
    }

    @Override
    public void setUserInteractor(UserInteractor userInteractor) {
        delegate.setUserInteractor(userInteractor);
    }

    @Override
    public MetamodelDescriptor getSourceMetamodelDescriptor() {
        return delegate.getSourceMetamodelDescriptor();
    }

    @Override
    public MetamodelDescriptor getTargetMetamodelDescriptor() {
        return delegate.getTargetMetamodelDescriptor();
    }

    @Override
    public boolean doesHandleChange(EChange<EObject> change, EditableCorrespondenceModelView<Correspondence> correspondenceModel) {
        return delegate.doesHandleChange(change, correspondenceModel);
    }

    @Override
    public void propagateChange(EChange<EObject> change, EditableCorrespondenceModelView<Correspondence> correspondenceModel,
            ResourceAccess resourceAccess) {
        delegate.propagateChange(change, correspondenceModel, resourceAccess);
    }

    @Override
    public void registerObserver(ChangePropagationObserver observer) {
        delegate.registerObserver(observer);
    }

    @Override
    public void deregisterObserver(ChangePropagationObserver observer) {
        delegate.deregisterObserver(observer);
    }

    @Override
    public void notifyObjectCreated(EObject createdObject) {
        delegate.notifyObjectCreated(createdObject);
    }

    @Override
    public void notifyChangePropagationStarted(ChangePropagationSpecification specification, EChange<EObject> change) {
        delegate.notifyChangePropagationStarted(specification, change);
    }

    @Override
    public void notifyChangePropagationStopped(ChangePropagationSpecification specification, EChange<EObject> change) {
        delegate.notifyChangePropagationStopped(specification, change);
    }
}
