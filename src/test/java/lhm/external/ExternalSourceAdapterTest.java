package lhm.external;

import lhm.exception.ExternalSourceUnavailableException;
import lhm.exception.LHMException;
import lhm.model.MedicalRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the external record sources: the Adapter pattern
 * ({@link LegacySystemAdapter} turning the legacy archive's text rows into
 * {@link MedicalRecord}s) and {@link PartnerHospitalSource}.
 */
@DisplayName("External record sources (Adapter pattern)")
class ExternalSourceAdapterTest {

    private static final String NHS = "999 000 0005";

    @Nested
    @DisplayName("LegacySystemAdapter")
    class Legacy {

        @Test
        @DisplayName("is an ExternalRecordSource, so the rest of the system can use it like any other source")
        void isASource() {
            assertInstanceOf(ExternalRecordSource.class,
                    new LegacySystemAdapter(new LegacyPatientArchive(0), "jdbc:test"));
        }

        @Test
        @DisplayName("converts each 'date|category|text' row to a MedicalRecord with a stable id")
        void adaptsRows() {
            LegacyPatientArchive archive = new LegacyPatientArchive(0);
            archive.addRow(NHS, "2009-04-03|Operation|Appendectomy");
            archive.addRow(NHS, "2013-08-21 | Allergy | Ibuprofen - wheezing");
            LegacySystemAdapter adapter = new LegacySystemAdapter(archive, "jdbc:test");

            assertTrue(adapter.isAvailable());
            List<MedicalRecord> records = adapter.fetchRecords(NHS);

            assertEquals(2, records.size());
            MedicalRecord second = records.get(1);
            assertEquals("LEG-" + NHS + "-2", second.getRecordId());
            assertEquals(LocalDate.of(2013, 8, 21), second.getDate());
            assertEquals("Allergy", second.getCategory());
            assertEquals("Ibuprofen - wheezing", second.getDescription());
            assertEquals("LHM Legacy Archive", second.getSource());
        }

        @Test
        @DisplayName("an unknown patient gives an empty list, not an error")
        void unknownPatient() {
            LegacySystemAdapter adapter = new LegacySystemAdapter(new LegacyPatientArchive(0), "jdbc:test");
            adapter.isAvailable();
            assertTrue(adapter.fetchRecords("nobody").isEmpty());
        }

        @Test
        @DisplayName("connects after the archive's failures are used up (retry succeeds on the 3rd attempt)")
        void retryThenConnect() {
            LegacySystemAdapter adapter = new LegacySystemAdapter(new LegacyPatientArchive(2), "jdbc:test");
            assertFalse(adapter.isAvailable());
            assertFalse(adapter.isAvailable());
            assertTrue(adapter.isAvailable());
            assertEquals(3, adapter.getMaxRetries());
        }

        @Test
        @DisplayName("fetching while not connected throws ExternalSourceUnavailableException (flow F)")
        void notConnected() {
            LegacySystemAdapter adapter = new LegacySystemAdapter(
                    new LegacyPatientArchive(Integer.MAX_VALUE), "jdbc:test");
            assertFalse(adapter.isAvailable());
            LHMException e = assertThrows(ExternalSourceUnavailableException.class, () -> adapter.fetchRecords(NHS));
            assertTrue(e.getMessage().contains("LHM Legacy Archive"));
        }

        @Test
        @DisplayName("a malformed legacy row is rejected")
        void malformedRow() {
            LegacyPatientArchive archive = new LegacyPatientArchive(0);
            archive.addRow(NHS, "2009-04-03 Appendectomy");
            LegacySystemAdapter adapter = new LegacySystemAdapter(archive, "jdbc:test");
            adapter.isAvailable();
            assertThrows(IllegalArgumentException.class, () -> adapter.fetchRecords(NHS));
        }
    }

    @Nested
    @DisplayName("PartnerHospitalSource")
    class Partner {

        @Test
        @DisplayName("returns the records held for a patient, as a copy")
        void returnsRecords() {
            PartnerHospitalSource source = new PartnerHospitalSource("St Mary's");
            source.addRecord(NHS, new MedicalRecord("SM-1", LocalDate.of(2016, 8, 30), "Condition", "Asthma", "St Mary's"));
            List<MedicalRecord> records = source.fetchRecords(NHS);
            assertEquals(1, records.size());
            assertThrows(UnsupportedOperationException.class, () -> records.add(records.get(0)));
            assertEquals(3, source.getMaxRetries(), "default retry count from the interface");
        }

        @Test
        @DisplayName("offline: not available and fetch throws ExternalSourceUnavailableException")
        void offline() {
            PartnerHospitalSource source = new PartnerHospitalSource("St Mary's");
            source.setOnline(false);
            assertFalse(source.isAvailable());
            assertThrows(ExternalSourceUnavailableException.class, () -> source.fetchRecords(NHS));
        }
    }
}
