package lhm.system;

import lhm.data.SampleData;
import lhm.exception.LHMException;
import lhm.exception.PatientNotFoundException;
import lhm.model.AppointmentStatus;
import lhm.model.CourseStatus;
import lhm.model.FlagType;
import lhm.model.HistoryStatus;
import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;
import lhm.ocl.InvariantChecker;
import lhm.report.FullHistoryReport;
import lhm.report.PdfFileOutput;
import lhm.report.ReportType;
import lhm.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration / system tests: the whole UC-01 "Process Appointment and Review
 * Medical Record" is run through the {@link ILHMSystem} facade on the seed
 * data, one test per flow of the use case description (the same 8 scenarios
 * as the console menu). Each test also checks that no OCL invariant is broken
 * at the end.
 */
@DisplayName("UC-01 end-to-end through LHMSystem")
class LHMSystemIntegrationTest {

    private LHMSystem system;

    @BeforeEach
    void setUp() {
        system = TestData.quietSystem();
    }

    private void assertNoInvariantBroken(ILHMSystem s) {
        var violations = InvariantChecker.violations(InvariantChecker.checkAll(s));
        assertTrue(violations.isEmpty(), () -> "invariants broken: " + violations);
    }

    @Nested
    @DisplayName("use case flows")
    class Flows {

        @Test
        @DisplayName("Scenario 1 - main success: existing client, online booking, history printed")
        void mainSuccess() {
            AppointmentOutcome out = system.processNewAppointment(TestData.sarahOnline());
            TreatmentCourse course = out.course();
            assertAll(
                    () -> assertTrue(out.successful()),
                    () -> assertEquals(SampleData.SARAH_ID, out.patient().getPatientNo()),
                    () -> assertEquals(CourseStatus.ACTIVE, course.getStatus()),
                    () -> assertEquals("C001", course.getPrimaryPractitioner().getStaffId()),
                    () -> assertEquals(AppointmentStatus.CONFIRMED, course.getFirstAppointment().getStatus()),
                    () -> assertTrue(out.notification().isSent()),
                    () -> assertTrue(out.notification().getMessage().contains("WEB-")),
                    () -> assertInstanceOf(FullHistoryReport.class, out.report()),
                    () -> assertTrue(out.report().getContent().contains("Records: 4")),
                    () -> assertEquals(HistoryStatus.COMPLETE, out.patient().getMedicalHistory().getStatus()));
            assertNoInvariantBroken(system);
        }

        @Test
        @DisplayName("Scenario 2 - flows A + C: new client, records imported from the partner hospital, allergy flagged")
        void newClientImport() {
            AppointmentOutcome out = system.processNewAppointment(TestData.amiraNewWithConsent());
            var history = out.patient().getMedicalHistory();
            assertTrue(out.successful());
            assertEquals("P003", out.patient().getPatientNo(), "registered after the 2 seeded patients");
            assertEquals(4, history.getRecords().size());
            assertEquals(HistoryStatus.COMPLETE, history.getStatus());
            assertEquals("HIGH", history.getFlags(FlagType.ALLERGY).get(0).getSeverity());
            assertTrue(out.report().getContent().contains("Peanuts"));
            assertNoInvariantBroken(system);
        }

        @Test
        @DisplayName("Scenario 3 - flow B: first-time client with no records anywhere")
        void firstTimeClient() {
            AppointmentOutcome out = system.processNewAppointment(TestData.tomFirstTime());
            assertTrue(out.successful());
            assertTrue(out.patient().getMedicalHistory().isEmpty());
            assertEquals(HistoryStatus.EMPTY, out.patient().getMedicalHistory().getStatus());
            assertTrue(out.report().getContent().contains("No previous history."));
            assertNoInvariantBroken(system);
        }

        @Test
        @DisplayName("Scenario 4 - flows C + E + Bridge: complex course, extra practitioner, allergy summary to PDF")
        void complexWithBridge(@TempDir Path dir) throws Exception {
            AppointmentOutcome out = system.processNewAppointment(TestData.jamesComplexWalkIn());
            TreatmentCourse course = out.course();
            assertTrue(out.successful());
            assertTrue(course.isComplex());
            assertEquals(1, course.getAdditionalPractitioners().size());
            Practitioner extra = course.getAdditionalPractitioners().get(0);
            assertFalse(extra.getRole().equals(course.getPrimaryPractitioner().getRole()));
            assertEquals(4, out.patient().getMedicalHistory().getFlags().size(), "2 allergies + 2 conditions");

            Path pdf = dir.resolve("allergy-summary-P002.pdf");
            system.printMedicalHistory(SampleData.JAMES_ID, course.getPrimaryPractitioner().getStaffId(),
                    ReportType.ALLERGY_SUMMARY, new PdfFileOutput(pdf));
            assertTrue(Files.size(pdf) > 0);
            assertNoInvariantBroken(system);
        }

        @Test
        @DisplayName("Scenario 5 - flows D1, D2: nobody free, client accepts the next slot")
        void alternativeAccepted() {
            system.getPractitioners().forEach(p -> p.bookSlot(TestData.SLOT));
            AppointmentOutcome out = system.processNewAppointment(TestData.sarahWhenFullyBooked(true));
            TreatmentCourse course = out.course();
            assertTrue(out.successful());
            assertEquals(TestData.SLOT.plusHours(1), course.getFirstAppointment().getDateTime());
            assertEquals(course.getFirstAppointment().getDateTime().toLocalDate(), course.getStartDate());
            assertEquals(CourseStatus.ACTIVE, course.getStatus());
            assertNoInvariantBroken(system);
        }

        @Test
        @DisplayName("Scenario 6 - flow D3: nobody free, client declines, course cancelled (failure end)")
        void alternativeDeclined() {
            system.getPractitioners().forEach(p -> p.bookSlot(TestData.SLOT));
            AppointmentOutcome out = system.processNewAppointment(TestData.sarahWhenFullyBooked(false));
            assertFalse(out.successful());
            assertEquals(CourseStatus.CANCELLED, out.course().getStatus());
            assertEquals(AppointmentStatus.CANCELLED, out.course().getFirstAppointment().getStatus());
            assertNull(out.report(), "no history is printed");
            assertTrue(out.notification().getMessage().startsWith("Sorry"));
            assertNoInvariantBroken(system);
        }

        @Test
        @DisplayName("Scenario 7 - flow A6: new client does not consent, nothing imported")
        void noConsent() {
            AppointmentOutcome out = system.processNewAppointment(TestData.grace(false));
            assertTrue(out.successful());
            assertEquals(HistoryStatus.EXTERNAL_NOT_IMPORTED, out.patient().getMedicalHistory().getStatus());
            assertTrue(out.patient().getMedicalHistory().isEmpty());
            assertTrue(out.report().getContent().contains("NOT imported"));
            assertNoInvariantBroken(system);
        }

        @Test
        @DisplayName("Scenario 8 - flow F: legacy archive down, history INCOMPLETE_PENDING, use case still ends")
        void legacyDown() {
            LHMSystem down = TestData.quietSystem(false);
            AppointmentOutcome out = down.processNewAppointment(TestData.grace(true));
            assertTrue(out.successful());
            assertEquals(HistoryStatus.INCOMPLETE_PENDING, out.patient().getMedicalHistory().getStatus());
            assertTrue(out.report().getContent().contains("WARNING: incomplete"));
            assertNoInvariantBroken(down);
        }

        @Test
        @DisplayName("Scenario 8 control: legacy archive up, Grace's two legacy records are imported")
        void legacyUp() {
            AppointmentOutcome out = system.processNewAppointment(TestData.grace(true));
            assertEquals(2, out.patient().getMedicalHistory().getRecords().size());
            assertEquals(1, out.patient().getMedicalHistory().getFlags(FlagType.ALLERGY).size());
        }

        @Test
        @DisplayName("two clients at the same time get different practitioners (no double booking, INV-12)")
        void twoClientsSameSlot() {
            TreatmentCourse first = system.processNewAppointment(TestData.sarahOnline()).course();
            TreatmentCourse second = system.processNewAppointment(TestData.tomFirstTime()).course();
            assertFalse(first.getPrimaryPractitioner() == second.getPrimaryPractitioner());
            assertNoInvariantBroken(system);
        }
    }

    @Nested
    @DisplayName("exception flows and invalid input")
    class Exceptions {

        @Test
        @DisplayName("an unknown patient id gives PatientNotFoundException")
        void unknownPatient() {
            LHMException e = assertThrows(PatientNotFoundException.class,
                    () -> system.retrieveMedicalHistory("P999"));
            assertTrue(e.getMessage().contains("P999"));
            assertThrows(PatientNotFoundException.class,
                    () -> system.sendNotification("P999", "hello"));
        }

        @Test
        @DisplayName("unknown course, appointment, practitioner or history ids are rejected")
        void unknownIds() {
            assertThrows(IllegalArgumentException.class, () -> system.allocatePractitioner("TC999"));
            assertThrows(IllegalArgumentException.class, () -> system.createTreatmentCourse(SampleData.SARAH_ID, "A999"));
            assertThrows(IllegalArgumentException.class, () -> system.printMedicalHistory(SampleData.SARAH_ID, "X999"));
            assertThrows(IllegalArgumentException.class, () -> system.flagAllergiesAndConditions("H-NONE"));
        }

        @Test
        @DisplayName("the use case cannot start when no practitioner is registered (use case precondition)")
        void noPractitioners() {
            LHMSystem empty = LHMSystem.withDefaultServices();
            assertThrows(IllegalStateException.class, () -> empty.processNewAppointment(TestData.sarahOnline()));
        }

        @Test
        @DisplayName("registering an existing client again through the facade is rejected by PRE-01")
        void duplicateRegistration() {
            assertThrows(LHMException.class,
                    () -> system.registerNewPatient("Sarah Ahmed", TestData.SARAH_DOB, "07700 900101"));
        }

        @Test
        @DisplayName("a patient can be found by id or, failing that, by name and date of birth")
        void findPatient() {
            assertEquals(SampleData.JAMES_ID,
                    system.findPatientRecord("x", TestData.JAMES_DOB, SampleData.JAMES_ID).orElseThrow().getPatientNo());
            assertEquals(SampleData.JAMES_ID,
                    system.findPatientRecord("James Wilson", TestData.JAMES_DOB, null).orElseThrow().getPatientNo());
            assertTrue(system.findPatientRecord("Nobody", TestData.JAMES_DOB, "P999").isEmpty());
        }

        @Test
        @DisplayName("cancelling a course releases its practitioners' slots")
        void cancelReleases() {
            TreatmentCourse c = system.processNewAppointment(TestData.sarahOnline()).course();
            Practitioner primary = c.getPrimaryPractitioner();
            assertTrue(system.cancelTreatmentCourse(c.getCourseId()));
            assertTrue(primary.isAvailableAt(TestData.SLOT));
            assertFalse(system.cancelTreatmentCourse(c.getCourseId()), "already cancelled");
        }
    }

    @Nested
    @DisplayName("AppointmentRequest builder")
    class Builder {

        @Test
        @DisplayName("name, date of birth, channel and date-time are required")
        void required() {
            assertThrows(NullPointerException.class, () -> AppointmentRequest.builder().build());
            assertThrows(NullPointerException.class, () -> AppointmentRequest.builder()
                    .patient("A", TestData.TOM_DOB).at(TestData.SLOT).build());
        }

        @Test
        @DisplayName("a client accepts an alternative slot unless told otherwise")
        void defaults() {
            AppointmentRequest r = TestData.tomFirstTime();
            assertTrue(r.acceptsAlternativeSlot());
            assertFalse(r.isComplex());
            assertNotNull(r.getRequestedDateTime());
        }
    }
}
