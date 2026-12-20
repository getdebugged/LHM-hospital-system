package lhm.service;

import lhm.model.Appointment;
import lhm.model.AppointmentChannel;
import lhm.model.CourseStatus;
import lhm.model.OnlineAppointment;
import lhm.model.Patient;
import lhm.model.TreatmentCourse;
import lhm.model.WalkInAppointment;
import lhm.ocl.Ocl;
import lhm.ocl.OclConstraint;
import lhm.util.IdGenerator;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** In-memory implementation of {@link IAppointmentService}. */
public class AppointmentManager implements IAppointmentService {

    private final Map<String, Appointment> appointments = new LinkedHashMap<>();
    private final Map<String, TreatmentCourse> courses = new LinkedHashMap<>();
    private final IdGenerator ids;

    public AppointmentManager(IdGenerator ids) {
        this.ids = Objects.requireNonNull(ids);
    }

    /**
     * Factory method: the caller asks for an appointment by channel and gets
     * the right subclass back, typed as the abstract {@link Appointment}.
     */
    @Override
    public Appointment createAppointment(AppointmentChannel channel, LocalDateTime dateTime) {
        Objects.requireNonNull(channel, "Channel is required");
        String id = ids.next("A");
        Appointment appointment = switch (channel) {
            case WALK_IN -> new WalkInAppointment(id, dateTime);
            case ONLINE -> new OnlineAppointment(id, dateTime);
        };
        appointments.put(id, appointment);
        return appointment;
    }

    /**
     * {@inheritDoc}
     * <pre>
     * context AppointmentManager::createCourse(patient : Patient, first : Appointment,
     *                                          complex : Boolean) : TreatmentCourse
     *   pre  AppointmentUnused: self.courses-&gt;forAll(c | c.appointments-&gt;excludes(first))
     *   post CourseCreated:     result.oclIsNew() and result.patient = patient and
     *                           result.appointments = Sequence{first} and
     *                           result.status = CourseStatus::PENDING and
     *                           patient.courses = patient.courses@pre-&gt;append(result)
     * </pre>
     * The precondition is what keeps INV-10 InOneCourseOnly true.
     */
    @Override
    public TreatmentCourse createCourse(Patient patient, Appointment firstAppointment, boolean complex) {
        Objects.requireNonNull(patient);
        Objects.requireNonNull(firstAppointment);
        Ocl.check(OclConstraint.CREATE_COURSE_PRE,
                courses.values().stream().allMatch(c -> !c.getAppointments().contains(firstAppointment)),
                "appointment " + firstAppointment.getAppointmentId() + " already belongs to a course");
        List<TreatmentCourse> patientCoursesAtPre = List.copyOf(patient.getTreatmentCourses());   // @pre

        TreatmentCourse result = new TreatmentCourse(ids.next("TC"), patient, firstAppointment, complex);
        courses.put(result.getCourseId(), result);
        patient.addTreatmentCourse(result);

        List<TreatmentCourse> expected = new ArrayList<>(patientCoursesAtPre);              // ->append(result)
        expected.add(result);
        Ocl.check(OclConstraint.CREATE_COURSE_POST, result.getPatient() == patient
                        && result.getAppointments().equals(List.of(firstAppointment))
                        && result.getStatus() == CourseStatus.PENDING
                        && patient.getTreatmentCourses().equals(expected),
                "course " + result.getCourseId() + " not created correctly");
        return result;
    }

    @Override
    public Optional<Appointment> findAppointment(String appointmentId) {
        return Optional.ofNullable(appointments.get(appointmentId));
    }

    @Override
    public Optional<TreatmentCourse> findCourse(String courseId) {
        return Optional.ofNullable(courses.get(courseId));
    }

    @Override
    public boolean cancelCourse(String courseId) {
        TreatmentCourse course = courses.get(courseId);
        if (course == null || course.getStatus() == CourseStatus.CANCELLED) {
            return false;
        }
        course.cancel();
        return true;
    }

    @Override
    public List<TreatmentCourse> getAllCourses() {
        return new ArrayList<>(courses.values());
    }
}
