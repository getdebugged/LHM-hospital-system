package lhm.exception;

/** Thrown when no practitioner is free for a course (alternative flow D). */
public class NoPractitionerAvailableException extends LHMException {

    private static final long serialVersionUID = 1L;

    public NoPractitionerAvailableException(String message) {
        super(message);
    }
}
