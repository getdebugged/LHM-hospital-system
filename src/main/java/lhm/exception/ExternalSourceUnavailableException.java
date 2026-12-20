package lhm.exception;

/** Thrown by an external record source that cannot be reached (exception flow F). */
public class ExternalSourceUnavailableException extends LHMException {

    private static final long serialVersionUID = 1L;

    public ExternalSourceUnavailableException(String sourceName) {
        super("External record source unavailable: " + sourceName);
    }
}
