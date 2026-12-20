package lhm.service;

import lhm.exception.ExternalSourceUnavailableException;
import lhm.exception.OclViolationException;
import lhm.external.ExternalRecordSource;
import lhm.external.PartnerHospitalSource;
import lhm.model.ClinicalFlag;
import lhm.model.FlagType;
import lhm.model.HistoryStatus;
import lhm.model.MedicalRecord;
import lhm.model.Patient;
import lhm.ocl.OclConstraint;
import lhm.testdata.TestData;
import lhm.util.ConsoleLog;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link MedicalHistoryManager}: retrieve (flows A3, A6), import
 * (PRE-15 / POST-15, flows A4, B4, F) and the allergy analysis (flow C).
 * External sources are replaced by test doubles (a stub and a counting fake).
 */
@DisplayName("MedicalHistoryManager service")
class MedicalHistoryManagerTest {

    private MedicalHistoryManager manager;
    private PartnerHospitalSource partner;
    private Patient patient;

    /** Test double: a source that is never available and counts how often it was asked. */
    static final class DeadSource implements ExternalRecordSource {
        int availabilityChecks;

        @Override
        public String getSourceName() {
            return "Dead source";
        }

        @Override
        public boolean isAvailable() {
            availabilityChecks++;
            return false;
        }

        @Override
        public List<MedicalRecord> fetchRecords(String patientId) {
            throw new ExternalSourceUnavailableException(getSourceName());
        }
    }

    @BeforeAll
    static void quiet() {
        ConsoleLog.setEnabled(false);
    }

    @BeforeEach
    void setUp() {
        manager = new MedicalHistoryManager();
        partner = new PartnerHospitalSource("St Mary's");
        manager.addExternalSource(partner);
        patient = TestData.patient("P1");
    }

    private MedicalRecord rec(String id, String category, String text) {
        return new MedicalRecord(id, LocalDate.of(2020, 1, 1), category, text, "St Mary's");
    }

    @Nested
    @DisplayName("importExternalRecords (PRE-15 / POST-15)")
    class Import {

        @Test
        @DisplayName("pass (flow A4/A5): records are imported and the history is COMPLETE")
        void imports() {
            partner.addRecord(patient.getNhsNumber(), rec("SM-1", "Condition", "Mild asthma"));
            partner.addRecord(patient.getNhsNumber(), rec("SM-2", "Vaccination", "Hepatitis B"));
            assertTrue(manager.importExternalRecords(patient));
            assertEquals(2, patient.getMedicalHistory().getRecords().size());
            assertEquals(HistoryStatus.COMPLETE, patient.getMedicalHistory().getStatus());
        }

        @Test
        @DisplayName("pass (flow B4): nothing anywhere leaves the history EMPTY")
        void nothingFound() {
            assertTrue(manager.importExternalRecords(patient));
            assertEquals(HistoryStatus.EMPTY, patient.getMedicalHistory().getStatus());
        }

        @Test
        @DisplayName("pass: importing twice does not duplicate records (INV-13)")
        void importTwice() {
            partner.addRecord(patient.getNhsNumber(), rec("SM-1", "Condition", "Mild asthma"));
            manager.importExternalRecords(patient);
            manager.importExternalRecords(patient);
            assertEquals(1, patient.getMedicalHistory().getRecords().size());
        }

        @Test
        @DisplayName("violate: no consent breaks PRE-15 and nothing is imported")
        void noConsent() {
            Patient refuses = TestData.patientWithoutConsent("P2");
            partner.addRecord(refuses.getNhsNumber(), rec("SM-1", "Condition", "Mild asthma"));
            OclViolationException e = assertThrows(OclViolationException.class,
                    () -> manager.importExternalRecords(refuses));
            assertEquals(OclConstraint.IMPORT_PRE, e.getConstraint());
            assertTrue(refuses.getMedicalHistory().isEmpty());
        }

        @Test
        @DisplayName("flow F: a dead source is retried 3 times, result false, history INCOMPLETE_PENDING (POST-15)")
        void sourceDown() {
            DeadSource dead = new DeadSource();
            manager.addExternalSource(dead);
            partner.addRecord(patient.getNhsNumber(), rec("SM-1", "Condition", "Mild asthma"));

            assertFalse(manager.importExternalRecords(patient));
            assertEquals(3, dead.availabilityChecks);
            assertEquals(HistoryStatus.INCOMPLETE_PENDING, patient.getMedicalHistory().getStatus());
            assertEquals(1, patient.getMedicalHistory().getRecords().size(), "records from the live source are kept");
        }

        @Test
        @DisplayName("flow F: a source that says it is up but then fails is handled the same way")
        void sourceFailsOnFetch() {
            partner.setOnline(true);
            ExternalRecordSource flaky = new ExternalRecordSource() {
                public String getSourceName() { return "Flaky"; }
                public boolean isAvailable() { return true; }
                public List<MedicalRecord> fetchRecords(String id) {
                    throw new ExternalSourceUnavailableException("Flaky");
                }
            };
            manager.addExternalSource(flaky);
            assertFalse(manager.importExternalRecords(patient));
            assertEquals(HistoryStatus.INCOMPLETE_PENDING, patient.getMedicalHistory().getStatus());
        }
    }

    @Nested
    @DisplayName("retrieve (step 7, flows A3 and A6)")
    class Retrieve {

        @Test
        @DisplayName("a local history is returned as COMPLETE without contacting other hospitals")
        void local() {
            patient.getMedicalHistory().addRecord(rec("R1", "Consultation", "Check-up"));
            DeadSource dead = new DeadSource();
            manager.addExternalSource(dead);
            assertEquals(HistoryStatus.COMPLETE, manager.retrieve(patient).getStatus());
            assertEquals(0, dead.availabilityChecks);
        }

        @Test
        @DisplayName("A3: no local history and consent imports external records")
        void importsWithConsent() {
            partner.addRecord(patient.getNhsNumber(), rec("SM-1", "Condition", "Mild asthma"));
            assertEquals(1, manager.retrieve(patient).getRecords().size());
        }

        @Test
        @DisplayName("A6: no local history and no consent gives EXTERNAL_NOT_IMPORTED")
        void noConsent() {
            Patient refuses = TestData.patientWithoutConsent("P2");
            partner.addRecord(refuses.getNhsNumber(), rec("SM-1", "Condition", "Mild asthma"));
            assertEquals(HistoryStatus.EXTERNAL_NOT_IMPORTED, manager.retrieve(refuses).getStatus());
            assertTrue(refuses.getMedicalHistory().isEmpty());
        }
    }

    @Nested
    @DisplayName("analyse and flag (step 8, flow C)")
    class Analyse {

        @Test
        @DisplayName("allergies and conditions are found; severe words give HIGH severity")
        void classify() {
            var h = patient.getMedicalHistory();
            h.addRecord(rec("R1", MedicalRecord.CATEGORY_ALLERGY, "Penicillin - anaphylaxis"));
            h.addRecord(rec("R2", MedicalRecord.CATEGORY_CONDITION, "Hypertension"));
            h.addRecord(rec("R3", "Consultation", "Allergic reaction to latex noted"));
            h.addRecord(rec("R4", "Vaccination", "Influenza"));

            List<ClinicalFlag> flags = manager.analyse(h);

            assertEquals(3, flags.size());
            assertEquals(2, flags.stream().filter(f -> f.getType() == FlagType.ALLERGY).count());
            assertEquals("HIGH", flags.stream().filter(f -> f.getSourceRecordId().equals("R1"))
                    .findFirst().orElseThrow().getSeverity());
            assertEquals("MODERATE", flags.stream().filter(f -> f.getSourceRecordId().equals("R2"))
                    .findFirst().orElseThrow().getSeverity());
            assertTrue(h.getFlags().isEmpty(), "analyse() does not change the history");
        }

        @Test
        @DisplayName("flagAllergiesAndConditions stores the flags once, even if called twice")
        void flagTwice() {
            var h = patient.getMedicalHistory();
            h.addRecord(rec("R1", MedicalRecord.CATEGORY_ALLERGY, "Peanuts - severe"));
            assertEquals(1, manager.flagAllergiesAndConditions(h));
            assertEquals(1, manager.flagAllergiesAndConditions(h));
        }

        @Test
        @DisplayName("a history with no allergies or conditions gives no flags")
        void nothingToFlag() {
            patient.getMedicalHistory().addRecord(rec("R1", "Vaccination", "Influenza"));
            assertTrue(manager.analyse(patient.getMedicalHistory()).isEmpty());
        }
    }
}
