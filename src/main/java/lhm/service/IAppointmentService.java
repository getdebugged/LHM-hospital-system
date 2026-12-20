package lhm.service;

import lhm.model.Appointment;
import lhm.model.AppointmentChannel;
import lhm.model.Patient;
import lhm.model.TreatmentCourse;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Provided interface of the AppointmentManager component.
 * Covers scenario steps 1 and 4 and the cancellation in alternative flow D3.
 */
public interface IAppointmentService {

    /** Creates a walk-in or online appointment depending on the channel. */
    Appointment createAppointment(AppointmentChannel channel, LocalDateTime dateTime);

    /** Creates a treatment course that starts with the given appointment. */
    TreatmentCourse createCourse(Patient patient, Appointment firstAppointment, boolean complex);

    Optional<Appointment> findAppointment(String appointmentId);

    Optional<TreatmentCourse> findCourse(String courseId);

    /** @return {@code true} if the course existed and is now cancelled */
    boolean cancelCourse(String courseId);

    List<TreatmentCourse> getAllCourses();
}
