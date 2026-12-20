package lhm.ocl;

/**
 * The result of evaluating one invariant on one object.
 *
 * @param constraint the invariant
 * @param target     the object it was evaluated on, e.g. "TreatmentCourse TC001"
 * @param holds      whether the invariant is true for that object
 */
public record OclResult(OclConstraint constraint, String target, boolean holds) {

    @Override
    public String toString() {
        return String.format("%-7s %-38s on %-28s %s", constraint.id(), constraint.constraintName(), target,
                holds ? "holds" : "VIOLATED");
    }
}
