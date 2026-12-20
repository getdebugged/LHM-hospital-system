package lhm.exception;

/** Thrown when a patient id does not match any registered patient. */
public class PatientNotFoundException extends LHMException {

    private static final long serialVersionUID = 1L;

    public PatientNotFoundException(String patientId) {
        super("No patient registered with id " + patientId);
    }
}
