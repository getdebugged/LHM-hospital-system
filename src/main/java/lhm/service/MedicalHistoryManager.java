package lhm.service;

import lhm.exception.ExternalSourceUnavailableException;
import lhm.external.ExternalRecordSource;
import lhm.model.ClinicalFlag;
import lhm.model.FlagType;
import lhm.model.HistoryStatus;
import lhm.model.MedicalHistory;
import lhm.model.MedicalRecord;
import lhm.model.Patient;
import lhm.ocl.Ocl;
import lhm.ocl.OclConstraint;
import lhm.util.ConsoleLog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Implementation of {@link IMedicalHistoryService}. */
public class MedicalHistoryManager implements IMedicalHistoryService {

    /** Words in a record that make a flag HIGH severity. */
    private static final List<String> HIGH_SEVERITY_WORDS =
            List.of("anaphyla", "severe", "epipen", "cardiac", "heart");

    private final List<ExternalRecordSource> sources = new ArrayList<>();

    @Override
    public void addExternalSource(ExternalRecordSource source) {
        sources.add(Objects.requireNonNull(source));
    }

    @Override
    public MedicalHistory retrieve(Patient patient) {
        MedicalHistory history = patient.getMedicalHistory();
        if (patient.hasHistory()) {
            // [patient has local history]
            history.setStatus(HistoryStatus.COMPLETE);
            ConsoleLog.info("Local history found: " + history.getRecords().size() + " records");
        } else if (patient.hasImportConsent()) {
            // [no local history and importConsent = true] -> alternative flow A3
            ConsoleLog.flow("A3", "No local history; client consents - importing external records");
            importExternalRecords(patient);
        } else {
            // [no local history and importConsent = false] -> alternative flow A6
            history.setStatus(HistoryStatus.EXTERNAL_NOT_IMPORTED);
            ConsoleLog.flow("A6", "No local history and no consent - external records not imported");
        }
        return history;
    }

    /**
     * {@inheritDoc}
     * <pre>
     * context MedicalHistoryManager::importExternalRecords(patient : Patient) : Boolean
     *   pre  ConsentGiven: patient.importConsent = true
     *   post NothingLost:
     *     patient.medicalHistory.records-&gt;includesAll(patient.medicalHistory.records@pre) and
     *     (not result implies patient.medicalHistory.status = HistoryStatus::INCOMPLETE_PENDING)
     * </pre>
     */
    @Override
    public boolean importExternalRecords(Patient patient) {
        Objects.requireNonNull(patient);
        Ocl.check(OclConstraint.IMPORT_PRE, patient.hasImportConsent(),
                patient + " has not consented to importing external records");
        MedicalHistory history = patient.getMedicalHistory();
        List<MedicalRecord> recordsAtPre = List.copyOf(history.getRecords());      // records@pre
        boolean result = doImport(patient, history);
        Ocl.check(OclConstraint.IMPORT_POST, history.getRecords().containsAll(recordsAtPre)
                        && Ocl.implies(!result, history.getStatus() == HistoryStatus.INCOMPLETE_PENDING),
                "import for " + patient + " lost records or left the wrong status");
        return result;
    }

    /** The import itself (unchanged from Task 1); the contract is checked by the caller above. */
    private boolean doImport(Patient patient, MedicalHistory history) {
        boolean allReached = true;
        int imported = 0;
        for (ExternalRecordSource source : sources) {
            List<MedicalRecord> records = fetchWithRetry(source, patient.getNhsNumber());
            if (records == null) {
                allReached = false;
                continue;
            }
            // loop [for each record r] addRecord(r)
            for (MedicalRecord r : records) {
                if (history.addRecord(r)) {
                    imported++;
                }
            }
            if (!records.isEmpty()) {
                ConsoleLog.flow("A4", records.size() + " record(s) returned by " + source.getSourceName());
            }
        }
        if (!allReached) {
            history.setStatus(HistoryStatus.INCOMPLETE_PENDING);
            ConsoleLog.flow("F3", "History marked INCOMPLETE - external records pending");
        } else if (history.isEmpty()) {
            history.setStatus(HistoryStatus.EMPTY);
            ConsoleLog.flow("B4", "No records anywhere - 'no previous history' recorded");
        } else {
            history.setStatus(HistoryStatus.COMPLETE);
            ConsoleLog.flow("A5", imported + " record(s) validated and stored");
        }
        return allReached;
    }

    /**
     * loop [attempts &lt; maxRetries and source unavailable]: tries a source up to
     * its maximum number of attempts (exception flow F1).
     *
     * @return the records, or {@code null} if the source could not be reached
     */
    private List<MedicalRecord> fetchWithRetry(ExternalRecordSource source, String patientId) {
        int maxAttempts = source.getMaxRetries();
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            if (source.isAvailable()) {
                try {
                    return source.fetchRecords(patientId);
                } catch (ExternalSourceUnavailableException e) {
                    ConsoleLog.warn(e.getMessage());
                }
            }
            ConsoleLog.flow("F1", "Attempt " + attempt + "/" + maxAttempts + ": "
                    + source.getSourceName() + " not responding");
        }
        ConsoleLog.flow("F2", source.getSourceName() + " unavailable after " + maxAttempts
                + " attempts - continuing with the records held");
        return null;
    }

    @Override
    public List<ClinicalFlag> analyse(MedicalHistory history) {
        List<ClinicalFlag> found = new ArrayList<>();
        int n = 1;
        for (MedicalRecord r : history.getRecords()) {
            FlagType type = classify(r);
            if (type != null) {
                found.add(new ClinicalFlag(history.getHistoryId() + "-F" + n++, type, r.getDescription(),
                        severityOf(r), r.getRecordId()));
            }
        }
        return found;
    }

    @Override
    public int flagAllergiesAndConditions(MedicalHistory history) {
        // loop [for each flag f in flags]
        analyse(history).forEach(history::addFlag);
        return history.getFlags().size();
    }

    /** @return ALLERGY, CONDITION or {@code null} if the record needs no flag */
    private static FlagType classify(MedicalRecord r) {
        if (MedicalRecord.CATEGORY_ALLERGY.equalsIgnoreCase(r.getCategory())
                || r.getDescription().toLowerCase(Locale.ROOT).contains("allerg")) {
            return FlagType.ALLERGY;
        }
        if (MedicalRecord.CATEGORY_CONDITION.equalsIgnoreCase(r.getCategory())) {
            return FlagType.CONDITION;
        }
        return null;
    }

    private static String severityOf(MedicalRecord r) {
        String text = r.getDescription().toLowerCase(Locale.ROOT);
        return HIGH_SEVERITY_WORDS.stream().anyMatch(text::contains) ? "HIGH" : "MODERATE";
    }
}
