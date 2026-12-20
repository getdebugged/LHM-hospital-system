package lhm.model;

import lhm.ocl.Ocl;
import lhm.ocl.OclConstraint;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A treatment course that begins when a client requests an appointment.
 * <p>
 * Multiplicities from the class diagram are enforced here:
 * <ul>
 *   <li>a course includes <b>1..*</b> appointments (the first one is required by the constructor);</li>
 *   <li>a course has exactly <b>one</b> primary practitioner once it is started;</li>
 *   <li>a course may have <b>0..*</b> additional practitioners, but only when it is complex.</li>
 * </ul>
 * Task 2: the invariants INV-05 to INV-09 are kept true because every method
 * that changes a course checks its OCL precondition before the change and its
 * postcondition after it (see {@link lhm.ocl.OclConstraint}).
 */
public class TreatmentCourse {

    private final String courseId;
    private final Patient patient;
    private final boolean isComplex;
    private CourseStatus status = CourseStatus.PENDING;
    private Practitioner primaryPractitioner;
    private final List<Practitioner> additionalPractitioners = new ArrayList<>();
    private final List<Appointment> appointments = new ArrayList<>();

    /**
     * Creates a course together with its first appointment (scenario step 4).
     *
     * @param courseId         unique course id
     * @param patient          the client who undergoes the course
     * @param firstAppointment the appointment that started the course
     * @param isComplex        whether the treatment needs more than one practitioner
     */
    public TreatmentCourse(String courseId, Patient patient, Appointment firstAppointment,
                           boolean isComplex) {
        this.courseId = Objects.requireNonNull(courseId);
        this.patient = Objects.requireNonNull(patient, "A course must belong to a patient");
        this.appointments.add(Objects.requireNonNull(firstAppointment,
                "A course must include at least one appointment"));
        this.isComplex = isComplex;
    }

    /**
     * Starts the course.
     * <pre>
     * context TreatmentCourse::start()
     *   pre  ReadyToStart: self.primaryPractitioner-&gt;notEmpty() and self.status = CourseStatus::PENDING
     *   post Started:      self.status = CourseStatus::ACTIVE
     * </pre>
     *
     * @throws lhm.exception.OclViolationException if PRE-06 does not hold
     */
    public void start() {
        Ocl.check(OclConstraint.START_PRE, primaryPractitioner != null && status == CourseStatus.PENDING,
                "course " + courseId + " has status " + status + " and primary practitioner "
                        + (primaryPractitioner == null ? "none" : primaryPractitioner.getName()));

        status = CourseStatus.ACTIVE;

        Ocl.check(OclConstraint.START_POST, status == CourseStatus.ACTIVE, "course " + courseId + " not active");
    }

    /**
     * Sets the contact (primary) practitioner. The first practitioner allocated
     * stays the primary one (multiplicity 0..1, Task 1 assumption 6).
     * <pre>
     * context TreatmentCourse::setPrimaryPractitioner(p : Practitioner)
     *   pre  PrimaryNotReplaced: self.primaryPractitioner-&gt;isEmpty() or self.primaryPractitioner = p
     *   post PrimarySet:         self.primaryPractitioner = p
     * </pre>
     */
    public void setPrimaryPractitioner(Practitioner practitioner) {
        Objects.requireNonNull(practitioner);
        Ocl.check(OclConstraint.SET_PRIMARY_PRE, primaryPractitioner == null || primaryPractitioner == practitioner,
                "course " + courseId + " already has " + (primaryPractitioner == null ? "" : primaryPractitioner.getName())
                        + " as primary practitioner");

        this.primaryPractitioner = practitioner;

        Ocl.check(OclConstraint.SET_PRIMARY_POST, primaryPractitioner == practitioner, "primary not set");
    }

    /**
     * Adds a surgeon or consultant to a complex course (alternative flow E).
     * <pre>
     * context TreatmentCourse::addAdditionalPractitioner(p : Practitioner)
     *   pre  ComplexAndNew: self.isComplex and self.primaryPractitioner-&gt;notEmpty() and
     *                       p &lt;&gt; self.primaryPractitioner and self.additionalPractitioners-&gt;excludes(p)
     *   post ExtraAdded:    self.additionalPractitioners = self.additionalPractitioners@pre-&gt;append(p)
     * </pre>
     *
     * @throws lhm.exception.OclViolationException if PRE-07 does not hold
     */
    public void addAdditionalPractitioner(Practitioner practitioner) {
        Objects.requireNonNull(practitioner);
        Ocl.check(OclConstraint.ADD_EXTRA_PRE,
                isComplex && primaryPractitioner != null && practitioner != primaryPractitioner
                        && !additionalPractitioners.contains(practitioner),
                !isComplex ? "course " + courseId + " is not complex"
                        : primaryPractitioner == null ? "course " + courseId + " has no primary practitioner yet"
                        : practitioner.getName() + " is already on course " + courseId);
        List<Practitioner> extraAtPre = List.copyOf(additionalPractitioners);   // @pre copy

        additionalPractitioners.add(practitioner);

        List<Practitioner> expected = new ArrayList<>(extraAtPre);              // @pre->append(p)
        expected.add(practitioner);
        Ocl.check(OclConstraint.ADD_EXTRA_POST, additionalPractitioners.equals(expected),
                "additional practitioners of " + courseId + " not as expected");
    }

    /** Adds a further appointment to an open course. */
    public void addAppointment(Appointment appointment) {
        Objects.requireNonNull(appointment);
        if (status == CourseStatus.CANCELLED) {
            throw new IllegalStateException("Course " + courseId + " has been cancelled");
        }
        appointments.add(appointment);
    }

    /**
     * Cancels the course and every appointment in it (alternative flow D3).
     * <pre>
     * context TreatmentCourse::cancel()
     *   post AllCancelled: self.status = CourseStatus::CANCELLED and
     *                      self.appointments-&gt;forAll(a | a.status = AppointmentStatus::CANCELLED)
     * </pre>
     * The postcondition is what keeps INV-09 true.
     */
    public void cancel() {
        status = CourseStatus.CANCELLED;
        appointments.forEach(Appointment::cancel);

        Ocl.check(OclConstraint.CANCEL_COURSE_POST, status == CourseStatus.CANCELLED
                        && appointments.stream().allMatch(a -> a.getStatus() == AppointmentStatus.CANCELLED),
                "course " + courseId + " has an appointment that is not cancelled");
    }

    public String getCourseId() {
        return courseId;
    }

    public Patient getPatient() {
        return patient;
    }

    /**
     * The start date is derived from the first appointment, so it stays correct
     * when that appointment is rescheduled (alternative flow D2). Found and fixed
     * test-first in Task 3: TreatmentCourseTest#startDateFollowsRescheduledAppointment.
     *
     * @return the date of the first appointment
     */
    public LocalDate getStartDate() {
        return getFirstAppointment().getDateTime().toLocalDate();
    }

    public boolean isComplex() {
        return isComplex;
    }

    public CourseStatus getStatus() {
        return status;
    }

    public Practitioner getPrimaryPractitioner() {
        return primaryPractitioner;
    }

    public List<Practitioner> getAdditionalPractitioners() {
        return Collections.unmodifiableList(additionalPractitioners);
    }

    public List<Appointment> getAppointments() {
        return Collections.unmodifiableList(appointments);
    }

    /** @return the appointment that started the course */
    public Appointment getFirstAppointment() {
        return appointments.get(0);
    }

    @Override
    public String toString() {
        return courseId + " for " + patient.getName() + " (" + status + (isComplex ? ", complex" : "") + ")";
    }
}
