package lhm.ocl;

import lhm.exception.OclViolationException;

/**
 * Runtime checker for the OCL constraints of Task 2 (design by contract).
 * <p>
 * Every method that has an OCL pre- or postcondition calls
 * {@link #check(OclConstraint, boolean, String)} with the Java translation of
 * the OCL expression:
 * <ul>
 *   <li>preconditions are checked first, before the object is changed, so a
 *       rejected call leaves the object exactly as it was;</li>
 *   <li>values needed for {@code @pre} are copied into local variables before
 *       the change;</li>
 *   <li>postconditions are checked last, just before returning.</li>
 * </ul>
 * Unlike Java {@code assert}, these checks are always on, because they are
 * business rules, not debugging aids.
 */
public final class Ocl {

    private static boolean trace = false;

    private Ocl() {
        // utility class
    }

    /**
     * Checks one OCL constraint.
     *
     * @param constraint the constraint from the catalogue
     * @param holds      the value of the OCL expression, evaluated in Java
     * @param detail     what was being checked, used in the error message
     * @throws OclViolationException if {@code holds} is false
     */
    public static void check(OclConstraint constraint, boolean holds, String detail) {
        if (!holds) {
            if (trace) {
                System.out.println("        [OCL] " + constraint.id() + " " + constraint.constraintName()
                        + " ... VIOLATED (" + detail + ")");
            }
            throw new OclViolationException(constraint, detail);
        }
        if (trace) {
            System.out.println("        [OCL] " + constraint.id() + " " + constraint.constraintName()
                    + " ... holds");
        }
    }

    /**
     * OCL {@code a implies b}: false only when a is true and b is false.
     */
    public static boolean implies(boolean a, boolean b) {
        return !a || b;
    }

    /** Turns printing of every check on or off (used by the OCL demo). */
    public static void setTrace(boolean on) {
        trace = on;
    }
}
