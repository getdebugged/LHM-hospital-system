package lhm.model;

import lhm.exception.OclViolationException;
import lhm.ocl.OclConstraint;
import lhm.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link TreatmentCourse}: its life cycle (PENDING, ACTIVE,
 * CANCELLED) and the OCL contracts PRE/POST-05, PRE/POST-06, PRE/POST-07 and
 * POST-08 written in Task 2.
 */
@DisplayName("TreatmentCourse")
class TreatmentCourseTest {

    private Patient patient;
    private Practitioner primary;
    private Practitioner extra;

    @BeforeEach
    void setUp() {
        patient = TestData.patient("P100");
        primary = TestData.consultant("C100");
        extra = TestData.surgeon("S100");
    }

    @Test
    @DisplayName("a new course is PENDING, belongs to its patient and holds its first appointment")
    void newCourseIsPending() {
        Appointment first = TestData.online("A1");
        TreatmentCourse course = new TreatmentCourse("TC1", patient, first, false);

        assertAll(
                () -> assertEquals(CourseStatus.PENDING, course.getStatus()),
                () -> assertSame(patient, course.getPatient()),
                () -> assertEquals(1, course.getAppointments().size()),
                () -> assertSame(first, course.getFirstAppointment()),
                () -> assertEquals(TestData.SLOT.toLocalDate(), course.getStartDate()));
    }

    @Test
    @DisplayName("a course cannot be created without a patient or a first appointment (multiplicity 1 and 1..*)")
    void courseNeedsPatientAndAppointment() {
        assertThrows(NullPointerException.class, () -> new TreatmentCourse("TC1", null, TestData.online("A1"), false));
        assertThrows(NullPointerException.class, () -> new TreatmentCourse("TC1", patient, null, false));
    }

    @Test
    @DisplayName("TDD: the start date follows the first appointment when it is rescheduled (flow D2)")
    void startDateFollowsRescheduledAppointment() {
        TreatmentCourse course = new TreatmentCourse("TC1", patient, TestData.online("A1"), false);

        course.getFirstAppointment().reschedule(TestData.SLOT.plusDays(3));

        assertEquals(TestData.SLOT.plusDays(3).toLocalDate(), course.getStartDate());
    }

    @Nested
    @DisplayName("setPrimaryPractitioner (PRE-05 / POST-05)")
    class SetPrimary {

        @Test
        @DisplayName("pass: the first primary practitioner is set")
        void setsPrimary() {
            TreatmentCourse course = TestData.course("TC1", patient, false);
            course.setPrimaryPractitioner(primary);
            assertSame(primary, course.getPrimaryPractitioner());
        }

        @Test
        @DisplayName("pass: setting the same practitioner again is allowed")
        void sameAgainAllowed() {
            TreatmentCourse course = TestData.course("TC1", patient, false);
            course.setPrimaryPractitioner(primary);
            course.setPrimaryPractitioner(primary);
            assertSame(primary, course.getPrimaryPractitioner());
        }

        @Test
        @DisplayName("violate: replacing the primary practitioner breaks PRE-05 and changes nothing")
        void replacingIsRejected() {
            TreatmentCourse course = TestData.course("TC1", patient, false);
            course.setPrimaryPractitioner(primary);

            OclViolationException e = assertThrows(OclViolationException.class,
                    () -> course.setPrimaryPractitioner(extra));

            assertEquals(OclConstraint.SET_PRIMARY_PRE, e.getConstraint());
            assertSame(primary, course.getPrimaryPractitioner());
        }
    }

    @Nested
    @DisplayName("start (PRE-06 / POST-06)")
    class Start {

        @Test
        @DisplayName("pass: a PENDING course with a primary practitioner becomes ACTIVE")
        void startsWhenReady() {
            TreatmentCourse course = TestData.course("TC1", patient, false);
            course.setPrimaryPractitioner(primary);
            course.start();
            assertEquals(CourseStatus.ACTIVE, course.getStatus());
        }

        @Test
        @DisplayName("violate: starting without a primary practitioner breaks PRE-06")
        void noPrimary() {
            TreatmentCourse course = TestData.course("TC1", patient, false);
            OclViolationException e = assertThrows(OclViolationException.class, course::start);
            assertEquals("PRE-06", e.getConstraint().id());
            assertEquals(CourseStatus.PENDING, course.getStatus());
        }

        @Test
        @DisplayName("violate: starting twice breaks PRE-06")
        void startTwice() {
            TreatmentCourse course = TestData.course("TC1", patient, false);
            course.setPrimaryPractitioner(primary);
            course.start();
            assertThrows(OclViolationException.class, course::start);
        }

        @Test
        @DisplayName("violate: a cancelled course cannot be started")
        void cancelledCannotStart() {
            TreatmentCourse course = TestData.course("TC1", patient, false);
            course.setPrimaryPractitioner(primary);
            course.cancel();
            assertThrows(OclViolationException.class, course::start);
            assertEquals(CourseStatus.CANCELLED, course.getStatus());
        }
    }

    @Nested
    @DisplayName("addAdditionalPractitioner (PRE-07 / POST-07)")
    class AddAdditional {

        @Test
        @DisplayName("pass: a complex course with a primary takes an extra practitioner")
        void complexTakesExtra() {
            TreatmentCourse course = TestData.course("TC1", patient, true);
            course.setPrimaryPractitioner(primary);
            course.addAdditionalPractitioner(extra);
            assertEquals(java.util.List.of(extra), course.getAdditionalPractitioners());
        }

        @Test
        @DisplayName("violate: a simple (not complex) course rejects extra practitioners")
        void simpleRejects() {
            TreatmentCourse course = TestData.course("TC1", patient, false);
            course.setPrimaryPractitioner(primary);
            OclViolationException e = assertThrows(OclViolationException.class,
                    () -> course.addAdditionalPractitioner(extra));
            assertEquals(OclConstraint.ADD_EXTRA_PRE, e.getConstraint());
            assertTrue(course.getAdditionalPractitioners().isEmpty());
        }

        @Test
        @DisplayName("violate: no extra practitioner before the primary one")
        void needsPrimaryFirst() {
            TreatmentCourse course = TestData.course("TC1", patient, true);
            assertThrows(OclViolationException.class, () -> course.addAdditionalPractitioner(extra));
        }

        @Test
        @DisplayName("violate: the primary practitioner cannot also be an extra one")
        void primaryNotExtra() {
            TreatmentCourse course = TestData.course("TC1", patient, true);
            course.setPrimaryPractitioner(primary);
            assertThrows(OclViolationException.class, () -> course.addAdditionalPractitioner(primary));
        }

        @Test
        @DisplayName("violate: the same extra practitioner cannot be added twice")
        void notTwice() {
            TreatmentCourse course = TestData.course("TC1", patient, true);
            course.setPrimaryPractitioner(primary);
            course.addAdditionalPractitioner(extra);
            assertThrows(OclViolationException.class, () -> course.addAdditionalPractitioner(extra));
            assertEquals(1, course.getAdditionalPractitioners().size());
        }
    }

    @Nested
    @DisplayName("cancel (POST-08) and addAppointment")
    class Cancel {

        @Test
        @DisplayName("pass: cancelling a course cancels every appointment in it")
        void cancelCascades() {
            TreatmentCourse course = TestData.course("TC1", patient, false);
            course.addAppointment(TestData.walkIn("A2"));
            course.cancel();
            assertEquals(CourseStatus.CANCELLED, course.getStatus());
            assertTrue(course.getAppointments().stream()
                    .allMatch(a -> a.getStatus() == AppointmentStatus.CANCELLED));
        }

        @Test
        @DisplayName("an appointment cannot be added to a cancelled course")
        void noAppointmentAfterCancel() {
            TreatmentCourse course = TestData.course("TC1", patient, false);
            course.cancel();
            assertThrows(IllegalStateException.class, () -> course.addAppointment(TestData.walkIn("A2")));
        }

        @Test
        @DisplayName("the appointment list cannot be changed from outside (encapsulation)")
        void listsAreReadOnly() {
            TreatmentCourse course = TestData.course("TC1", patient, false);
            assertThrows(UnsupportedOperationException.class,
                    () -> course.getAppointments().add(TestData.walkIn("A2")));
            assertThrows(UnsupportedOperationException.class,
                    () -> course.getAdditionalPractitioners().add(extra));
        }
    }
}
