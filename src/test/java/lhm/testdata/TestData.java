package lhm.testdata;

import lhm.data.SampleData;
import lhm.model.Consultant;
import lhm.model.OnlineAppointment;
import lhm.model.Patient;
import lhm.model.Surgeon;
import lhm.model.TreatmentCourse;
import lhm.model.WalkInAppointment;
import lhm.report.PrinterOutput;
import lhm.system.AppointmentRequest;
import lhm.system.LHMSystem;
import lhm.model.AppointmentChannel;
import lhm.util.ConsoleLog;

import java.io.OutputStream;
import java.io.PrintStream;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Test data (seed data) for the unit and integration tests of Task 3.
 * <p>
 * Every test builds its own fresh objects from these factory methods, so the
 * tests are independent of each other and can run in any order (the "I" in
 * the F.I.R.S.T. principles). The values are the same as the Task 1 seed data
 * in {@link SampleData}, so the expected results can be checked by hand.
 */
public final class TestData {

    /** The slot requested in every scenario: Monday 11 January 2027, 10:00. */
    public static final LocalDateTime SLOT = SampleData.REQUESTED_SLOT;
    /** A second, different slot on the same day. */
    public static final LocalDateTime LATER_SLOT = SLOT.plusHours(2);

    public static final LocalDate SARAH_DOB = LocalDate.of(1988, 3, 14);
    public static final LocalDate JAMES_DOB = LocalDate.of(1957, 11, 2);
    public static final LocalDate AMIRA_DOB = LocalDate.of(1995, 7, 21);
    public static final LocalDate TOM_DOB = LocalDate.of(2001, 2, 9);
    public static final LocalDate GRACE_DOB = LocalDate.of(1972, 12, 30);

    /** A print stream that throws everything away, used to keep test output clean. */
    public static final PrintStream NO_OUTPUT = new PrintStream(OutputStream.nullOutputStream());

    private TestData() {
    }

    // ------------------------------------------------------------------ people

    public static Patient patient(String patientNo) {
        return new Patient(patientNo, "Test Patient " + patientNo, LocalDate.of(1990, 1, 1), "07700 900000",
                "999 111 " + patientNo, true);
    }

    public static Patient patientWithoutConsent(String patientNo) {
        return new Patient(patientNo, "No Consent " + patientNo, LocalDate.of(1990, 1, 1), "07700 900000",
                "999 222 " + patientNo, false);
    }

    public static Consultant consultant(String staffId) {
        return new Consultant(staffId, "Dr Consultant " + staffId, LocalDate.of(1975, 6, 2), "020 7946 0001",
                "General Medicine");
    }

    public static Surgeon surgeon(String staffId) {
        return new Surgeon(staffId, "Surgeon " + staffId, LocalDate.of(1978, 1, 27), "020 7946 0003",
                "Orthopaedic Surgery");
    }

    // ------------------------------------------------------------------ appointments and courses

    public static OnlineAppointment online(String id) {
        return new OnlineAppointment(id, SLOT);
    }

    public static WalkInAppointment walkIn(String id) {
        return new WalkInAppointment(id, SLOT);
    }

    /** A PENDING course for the patient, linked to the patient as the system would do. */
    public static TreatmentCourse course(String id, Patient patient, boolean complex) {
        TreatmentCourse course = new TreatmentCourse(id, patient, online("A-" + id), complex);
        patient.addTreatmentCourse(course);
        return course;
    }

    // ------------------------------------------------------------------ whole system

    /**
     * The Task 1 seed system (4 practitioners, 2 patients, partner hospital and
     * legacy archive) with console logging and printer output switched off.
     */
    public static LHMSystem quietSystem() {
        return quietSystem(true);
    }

    public static LHMSystem quietSystem(boolean legacyArchiveOnline) {
        ConsoleLog.setEnabled(false);
        LHMSystem system = SampleData.createSystem(legacyArchiveOnline);
        system.setDefaultOutput(new PrinterOutput("Test printer", NO_OUTPUT));
        return system;
    }

    // ------------------------------------------------------------------ requests for the UC-01 scenarios

    public static AppointmentRequest sarahOnline() {
        return AppointmentRequest.builder().patient("Sarah Ahmed", SARAH_DOB).patientId(SampleData.SARAH_ID)
                .channel(AppointmentChannel.ONLINE).at(SLOT).build();
    }

    public static AppointmentRequest jamesComplexWalkIn() {
        return AppointmentRequest.builder().patient("James Wilson", JAMES_DOB).patientId(SampleData.JAMES_ID)
                .channel(AppointmentChannel.WALK_IN).at(SLOT).complex(true).build();
    }

    public static AppointmentRequest amiraNewWithConsent() {
        return AppointmentRequest.builder().patient("Amira Hassan", AMIRA_DOB).contact("07700 900103")
                .nhsNumber(SampleData.AMIRA_NHS).importConsent(true)
                .channel(AppointmentChannel.WALK_IN).at(SLOT).build();
    }

    public static AppointmentRequest tomFirstTime() {
        return AppointmentRequest.builder().patient("Tom Clarke", TOM_DOB).contact("07700 900104")
                .nhsNumber(SampleData.TOM_NHS).importConsent(true)
                .channel(AppointmentChannel.ONLINE).at(SLOT).build();
    }

    public static AppointmentRequest grace(boolean consent) {
        return AppointmentRequest.builder().patient("Grace Owusu", GRACE_DOB).contact("07700 900105")
                .nhsNumber(SampleData.GRACE_NHS).importConsent(consent)
                .channel(AppointmentChannel.ONLINE).at(SLOT).build();
    }

    public static AppointmentRequest sarahWhenFullyBooked(boolean acceptsAlternative) {
        return AppointmentRequest.builder().patient("Sarah Ahmed", SARAH_DOB).patientId(SampleData.SARAH_ID)
                .channel(AppointmentChannel.ONLINE).at(SLOT).acceptsAlternativeSlot(acceptsAlternative).build();
    }
}
