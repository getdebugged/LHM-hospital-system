package lhm.exception;

import lhm.ocl.OclConstraint;

/**
 * Thrown when an OCL constraint from Task 2 does not hold, for example when a
 * caller breaks a precondition. The exception carries the constraint, so the
 * message names the same id (e.g. PRE-06) and OCL text as the report.
 */
public class OclViolationException extends LHMException {

    private static final long serialVersionUID = 1L;

    private final transient OclConstraint constraint;

    public OclViolationException(OclConstraint constraint, String detail) {
        super("OCL " + constraint.kind().keyword() + " " + constraint.id() + " " + constraint.constraintName()
                + " violated: " + detail);
        this.constraint = constraint;
    }

    /** @return the constraint that was broken */
    public OclConstraint getConstraint() {
        return constraint;
    }
}
