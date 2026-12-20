package lhm.external;

import lhm.model.MedicalRecord;

import java.util.List;

/**
 * Anything outside LHM that can supply previous medical records: a partner
 * hospital or a legacy system. The system depends only on this interface,
 * so a new source can be added without changing any other class
 * (open-closed principle).
 */
public interface ExternalRecordSource {

    /** @return a readable name of the source, used in records and logs */
    String getSourceName();

    /**
     * Tries to reach the source.
     *
     * @return {@code true} if the source is reachable now
     */
    boolean isAvailable();

    /**
     * Fetches all records the source holds for a client.
     *
     * @param patientId the national identifier of the client (NHS number)
     * @return the records found, possibly empty, never {@code null}
     * @throws lhm.exception.ExternalSourceUnavailableException if the source cannot be reached
     */
    List<MedicalRecord> fetchRecords(String patientId);

    /**
     * How many times the system should try this source before giving up.
     * Task 1 exception flow F says three times.
     *
     * @return the maximum number of attempts
     */
    default int getMaxRetries() {
        return 3;
    }
}
