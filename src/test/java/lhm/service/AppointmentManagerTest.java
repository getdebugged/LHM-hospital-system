package lhm.service;

import lhm.exception.OclViolationException;
import lhm.model.Appointment;
import lhm.model.AppointmentChannel;
import lhm.model.AppointmentStatus;
import lhm.model.CourseStatus;
import lhm.model.OnlineAppointment;
import lhm.model.Patient;
import lhm.model.TreatmentCourse;
import lhm.model.WalkInAppointment;
import lhm.ocl.OclConstraint;
import lhm.testdata.TestData;
import lhm.util.IdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for {@link AppointmentManager}: factory method, PRE-02 / POST-02 and cancellation. */
@DisplayName("AppointmentManager service")
class AppointmentManagerTest {

    private AppointmentManager manager;
    private Patient patient;

    @BeforeEach
    void setUp() {
        manager = new AppointmentManager(new IdGenerator());
        patient = TestData.patient("P1");
    }

    @ParameterizedTest(name = "channel {0}")
    @EnumSource(AppointmentChannel.class)
    @DisplayName("createAppointment builds the subclass that matches the channel (factory method)")
    void factory(AppointmentChannel channel) {
        Appointment a = manager.createAppointment(channel, TestData.SLOT);
        assertEquals(channel, a.getChannel());
        Class<? extends Appointment> expected =
                channel == AppointmentChannel.ONLINE ? OnlineAppointment.class : WalkInAppointment.class;
        assertEquals(expected, a.getClass());
        assertSame(a, manager.findAppointment(a.getAppointmentId()).orElseThrow());
    }

    @Test
    @DisplayName("POST-02 pass: a new course is PENDING, holds the first appointment and is linked to the patient")
    void createCourse() {
        Appointment a = manager.createAppointment(AppointmentChannel.ONLINE, TestData.SLOT);
        TreatmentCourse c = manager.createCourse(patient, a, true);
        assertEquals(CourseStatus.PENDING, c.getStatus());
        assertEquals(List.of(a), c.getAppointments());
        assertEquals(List.of(c), patient.getTreatmentCourses());
        assertTrue(c.isComplex());
        assertSame(c, manager.findCourse(c.getCourseId()).orElseThrow());
    }

    @Test
    @DisplayName("PRE-02 violate: an appointment can start only one course")
    void appointmentReused() {
        Appointment a = manager.createAppointment(AppointmentChannel.ONLINE, TestData.SLOT);
        manager.createCourse(patient, a, false);
        OclViolationException e = assertThrows(OclViolationException.class,
                () -> manager.createCourse(patient, a, false));
        assertEquals(OclConstraint.CREATE_COURSE_PRE, e.getConstraint());
        assertEquals(1, manager.getAllCourses().size());
        assertEquals(1, patient.getTreatmentCourses().size());
    }

    @Test
    @DisplayName("cancelCourse cancels once; unknown or already cancelled courses return false")
    void cancel() {
        Appointment a = manager.createAppointment(AppointmentChannel.WALK_IN, TestData.SLOT);
        TreatmentCourse c = manager.createCourse(patient, a, false);
        assertTrue(manager.cancelCourse(c.getCourseId()));
        assertEquals(AppointmentStatus.CANCELLED, a.getStatus());
        assertFalse(manager.cancelCourse(c.getCourseId()));
        assertFalse(manager.cancelCourse("TC999"));
    }
}
