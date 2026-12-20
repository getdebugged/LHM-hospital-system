package lhm.exception;

/**
 * Base class for business-rule failures in the LHM system.
 * Unchecked, so it does not clutter every signature, but every method that
 * throws a subclass documents it with {@code @throws}.
 */
public class LHMException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public LHMException(String message) {
        super(message);
    }
}
