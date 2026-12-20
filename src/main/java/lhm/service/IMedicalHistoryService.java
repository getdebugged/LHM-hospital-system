package lhm.service;

import lhm.external.ExternalRecordSource;
import lhm.model.ClinicalFlag;
import lhm.model.MedicalHistory;
import lhm.model.Patient;

import java.util.List;

/**
 * Provided interface of the MedicalHistoryManager component.
 * Covers scenario steps 7 and 8 and alternative flows A, B, C and F.
 */
public interface IMedicalHistoryService {

    /** Registers a partner hospital or legacy system to import records from. */
    void addExternalSource(ExternalRecordSource source);

    /**
     * Loads the patient's history and sets its status. If there is no local history
     * and the client consents, records are imported from the external sources.
     */
    MedicalHistory retrieve(Patient patient);

    /**
     * Imports records from every external source, retrying each one up to its
     * maximum number of attempts.
     *
     * @return {@code true} if every source was reached
     */
    boolean importExternalRecords(Patient patient);

    /**
     * Analyses a history and returns the allergies and conditions found,
     * without changing the history.
     */
    List<ClinicalFlag> analyse(MedicalHistory history);

    /**
     * Analyses a history and attaches the flags found to it.
     *
     * @return the number of flags now attached to the history
     */
    int flagAllergiesAndConditions(MedicalHistory history);
}
