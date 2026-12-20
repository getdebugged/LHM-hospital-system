package lhm.model;

import lhm.exception.OclViolationException;
import lhm.ocl.OclConstraint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link MedicalHistory}: POST-12 (addRecord), PRE/POST-13
 * (addFlag), PRE/POST-14 (setStatus), sorting and grouping for the printout.
 */
@DisplayName("MedicalHistory")
class MedicalHistoryTest {

    private MedicalHistory history;

    private static MedicalRecord record(String id, int year, String category, String text) {
        return new MedicalRecord(id, LocalDate.of(year, 1, 1), category, text, "LHM");
    }

    @BeforeEach
    void setUp() {
        history = new MedicalHistory("H-P1");
    }

    @Nested
    @DisplayName("addRecord (POST-12)")
    class AddRecord {

        @Test
        @DisplayName("pass: a new record is added and an EMPTY history becomes COMPLETE")
        void addsNew() {
            assertTrue(history.isEmpty());
            assertTrue(history.addRecord(record("R1", 2020, "Consultation", "Check-up")));
            assertEquals(1, history.getRecords().size());
            assertEquals(HistoryStatus.COMPLETE, history.getStatus());
        }

        @Test
        @DisplayName("pass: a duplicate record id is refused and the history is unchanged")
        void refusesDuplicate() {
            history.addRecord(record("R1", 2020, "Consultation", "Check-up"));
            assertFalse(history.addRecord(record("R1", 2021, "Medicine", "Different text, same id")));
            assertEquals(1, history.getRecords().size());
            assertEquals("Check-up", history.getRecords().get(0).getDescription());
        }
    }

    @Nested
    @DisplayName("addFlag (PRE-13 / POST-13)")
    class AddFlag {

        @Test
        @DisplayName("pass: a flag raised from a record in the history is stored once")
        void flagsOnce() {
            history.addRecord(record("R1", 2018, MedicalRecord.CATEGORY_ALLERGY, "Penicillin"));
            ClinicalFlag f = new ClinicalFlag("F1", FlagType.ALLERGY, "Penicillin", "HIGH", "R1");
            history.addFlag(f);
            history.addFlag(new ClinicalFlag("F2", FlagType.ALLERGY, "Penicillin", "HIGH", "R1"));
            assertEquals(1, history.getFlags().size(), "never flagged twice");
            assertEquals(1, history.getFlags(FlagType.ALLERGY).size());
            assertTrue(history.getFlags(FlagType.CONDITION).isEmpty());
        }

        @Test
        @DisplayName("violate: a flag for a record that is not in the history breaks PRE-13")
        void flagWithoutRecord() {
            ClinicalFlag f = new ClinicalFlag("F1", FlagType.ALLERGY, "Peanuts", "HIGH", "R-UNKNOWN");
            OclViolationException e = assertThrows(OclViolationException.class, () -> history.addFlag(f));
            assertEquals(OclConstraint.ADD_FLAG_PRE, e.getConstraint());
            assertTrue(history.getFlags().isEmpty());
        }
    }

    @Nested
    @DisplayName("setStatus (PRE-14 / POST-14)")
    class SetStatus {

        @ParameterizedTest(name = "pass: an empty history can be set to {0}")
        @EnumSource(HistoryStatus.class)
        void emptyHistoryAnyStatus(HistoryStatus status) {
            history.setStatus(status);
            assertEquals(status, history.getStatus());
        }

        @Test
        @DisplayName("violate: a history holding records cannot be marked EMPTY (PRE-14)")
        void notEmptyWithRecords() {
            history.addRecord(record("R1", 2020, "Consultation", "Check-up"));
            OclViolationException e = assertThrows(OclViolationException.class,
                    () -> history.setStatus(HistoryStatus.EMPTY));
            assertEquals("PRE-14", e.getConstraint().id());
            assertEquals(HistoryStatus.COMPLETE, history.getStatus());
        }
    }

    @Nested
    @DisplayName("analysis support for the printout")
    class Grouping {

        @Test
        @DisplayName("records are returned in date order whatever order they were added in")
        void sortedByDate() {
            history.addRecord(record("R3", 2023, "Medicine", "c"));
            history.addRecord(record("R1", 2015, "Condition", "a"));
            history.addRecord(record("R2", 2019, "Vaccination", "b"));
            assertEquals(List.of("R1", "R2", "R3"),
                    history.getRecords().stream().map(MedicalRecord::getRecordId).toList());
        }

        @Test
        @DisplayName("records are grouped by category and by year")
        void grouped() {
            history.addRecord(record("R1", 2022, "Condition", "Hypertension"));
            history.addRecord(record("R2", 2022, "Consultation", "Review"));
            history.addRecord(record("R3", 2015, "Condition", "Diabetes"));
            assertEquals(List.of("Condition", "Consultation"), List.copyOf(history.groupByCategory().keySet()));
            assertEquals(2, history.groupByCategory().get("Condition").size());
            assertEquals(List.of(2015, 2022), List.copyOf(history.groupByTimeInterval().keySet()));
            assertEquals(3L, history.countBySource().get("LHM"));
        }

        @Test
        @DisplayName("the record list cannot be changed from outside")
        void readOnly() {
            assertThrows(UnsupportedOperationException.class,
                    () -> history.getRecords().add(record("R9", 2020, "x", "y")));
        }
    }
}
