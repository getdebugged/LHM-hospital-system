package lhm.report;

import lhm.model.ClinicalFlag;
import lhm.model.FlagType;
import lhm.model.HistoryStatus;
import lhm.model.MedicalRecord;
import lhm.model.Patient;
import lhm.model.Practitioner;
import lhm.service.ReportService;
import lhm.testdata.TestData;
import lhm.util.IdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the Bridge pattern: the abstraction ({@link HistoryReport} and its
 * two refined abstractions) is independent of the implementor
 * ({@link ReportOutput}: printer, PDF file, or a test double).
 */
@DisplayName("Reports and outputs (Bridge pattern)")
class BridgeReportTest {

    /** Test double for the implementor side: records what it was asked to write. */
    static final class RecordingOutput implements ReportOutput {
        final List<String> written = new ArrayList<>();
        boolean ready = true;

        @Override
        public void write(String content) {
            written.add(content);
        }

        @Override
        public boolean isReady() {
            return ready;
        }

        @Override
        public String describe() {
            return "recording output";
        }
    }

    private Patient james;
    private Practitioner drKhan;

    @BeforeEach
    void setUp() {
        james = new Patient("P002", "James Wilson", TestData.JAMES_DOB, "07700 900102", "999 000 0002", true);
        var h = james.getMedicalHistory();
        h.addRecord(new MedicalRecord("R-201", LocalDate.of(2015, 3, 4), "Condition", "Type 2 diabetes", "LHM"));
        h.addRecord(new MedicalRecord("R-202", LocalDate.of(2018, 7, 19), "Allergy", "Penicillin - anaphylaxis", "LHM"));
        h.addRecord(new MedicalRecord("R-203", LocalDate.of(2020, 2, 12), "Operation", "Knee arthroscopy", "LHM"));
        h.addFlag(new ClinicalFlag("F1", FlagType.ALLERGY, "Penicillin - anaphylaxis", "HIGH", "R-202"));
        drKhan = TestData.consultant("C001");
    }

    @ParameterizedTest(name = "{0} works with every ReportOutput")
    @EnumSource(ReportType.class)
    @DisplayName("each report type can be sent to any output without changing the report class")
    void anyReportAnyOutput(ReportType type) {
        RecordingOutput recording = new RecordingOutput();
        HistoryReport report = new ReportService(new IdGenerator()).printHistory(type, james, drKhan, recording);

        assertEquals(1, recording.written.size());
        assertEquals(report.getContent(), recording.written.get(0));
        assertTrue(report.getContent().contains("James Wilson"));

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        report.setOutput(new PrinterOutput("Room 1", new PrintStream(bytes, true, StandardCharsets.UTF_8)));
        report.print();
        assertTrue(bytes.toString(StandardCharsets.UTF_8).contains("printer: Room 1"));
    }

    @Nested
    @DisplayName("refined abstractions")
    class Abstractions {

        @Test
        @DisplayName("FullHistoryReport groups by category and by year and shows the alerts")
        void fullHistory() {
            FullHistoryReport r = new FullHistoryReport("R001", james, drKhan, new RecordingOutput(), true);
            r.generate();
            String text = r.getContent();
            assertTrue(text.contains("FULL MEDICAL HISTORY"));
            assertTrue(text.contains("ALERTS (1)"));
            assertTrue(text.indexOf("ALLERGY") < text.indexOf("CONDITION"), "categories in order");
            assertTrue(text.contains("2015"));
            assertTrue(text.contains("Records: 3"));
        }

        @Test
        @DisplayName("FullHistoryReport by time interval lists the years")
        void byYear() {
            FullHistoryReport r = new FullHistoryReport("R001", james, drKhan, new RecordingOutput(), false);
            r.generate();
            assertTrue(r.getContent().indexOf("2015") < r.getContent().indexOf("2020"));
            assertFalse(r.isGroupedByCategory());
        }

        @Test
        @DisplayName("an empty history explains why it is empty (flows A6, B4, F)")
        void emptyHistoryMessages() {
            Patient tom = TestData.patientWithoutConsent("P003");
            tom.getMedicalHistory().setStatus(HistoryStatus.EXTERNAL_NOT_IMPORTED);
            FullHistoryReport r = new FullHistoryReport("R002", tom, drKhan, new RecordingOutput(), true);
            r.generate();
            assertTrue(r.getContent().contains("NOT imported"));

            tom.getMedicalHistory().setStatus(HistoryStatus.INCOMPLETE_PENDING);
            r.generate();
            assertTrue(r.getContent().contains("WARNING: incomplete"));

            tom.getMedicalHistory().setStatus(HistoryStatus.EMPTY);
            r.generate();
            assertTrue(r.getContent().contains("No previous history."));
        }

        @Test
        @DisplayName("AllergySummaryReport lists allergies and conditions with severity")
        void allergySummary() {
            AllergySummaryReport r = new AllergySummaryReport("R003", james, drKhan, new RecordingOutput(),
                    List.of(FlagType.ALLERGY, FlagType.CONDITION));
            r.generate();
            assertTrue(r.getContent().contains("ALLERGY (1)"));
            assertTrue(r.getContent().contains("HIGH  Penicillin - anaphylaxis"));
            assertTrue(r.getContent().contains("CONDITION (0)"));
            assertTrue(r.getContent().contains("none recorded"));
        }

        @Test
        @DisplayName("print() generates the content first if needed")
        void printGenerates() {
            RecordingOutput out = new RecordingOutput();
            AllergySummaryReport r = new AllergySummaryReport("R003", james, drKhan, out, List.of(FlagType.ALLERGY));
            r.print();
            assertNotNull(r.getContent());
            assertEquals(1, out.written.size());
        }

        @Test
        @DisplayName("an output that is not ready is refused")
        void outputNotReady() {
            RecordingOutput out = new RecordingOutput();
            out.ready = false;
            FullHistoryReport r = new FullHistoryReport("R001", james, drKhan, out, true);
            assertThrows(IllegalStateException.class, r::print);
            assertTrue(out.written.isEmpty());
        }
    }

    @Nested
    @DisplayName("concrete implementors")
    class Implementors {

        @Test
        @DisplayName("PdfFileOutput writes a valid single-page PDF file")
        void pdf(@TempDir Path dir) throws IOException {
            Path file = dir.resolve("reports").resolve("allergy-P002.pdf");
            PdfFileOutput pdf = new PdfFileOutput(file);
            assertTrue(pdf.isReady());
            pdf.write("LH MEDICAL\nPenicillin (anaphylaxis)\n");

            String text = Files.readString(file, StandardCharsets.ISO_8859_1);
            assertTrue(text.startsWith("%PDF-1.4"));
            assertTrue(text.trim().endsWith("%%EOF"));
            assertTrue(text.contains("/Count 1"));
            assertTrue(text.contains("(Penicillin \\(anaphylaxis\\)) Tj"), "brackets are escaped");
            assertSame(file, pdf.getFilePath());
        }

        @Test
        @DisplayName("PdfFileOutput starts a new page every 60 lines")
        void pdfPages(@TempDir Path dir) throws IOException {
            Path file = dir.resolve("long.pdf");
            new PdfFileOutput(file).write("line\n".repeat(130));
            assertTrue(Files.readString(file, StandardCharsets.ISO_8859_1).contains("/Count 3"));
        }

        @Test
        @DisplayName("PrinterOutput frames every line for the printer")
        void printer() {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            PrinterOutput printer = new PrinterOutput("Room 1", new PrintStream(bytes, true, StandardCharsets.UTF_8));
            printer.write("a\nb");
            String printed = bytes.toString(StandardCharsets.UTF_8);
            assertTrue(printed.contains("| a"));
            assertTrue(printed.contains("| b"));
            assertTrue(printer.isReady());
            assertEquals("printer 'Room 1'", printer.describe());
        }
    }
}
