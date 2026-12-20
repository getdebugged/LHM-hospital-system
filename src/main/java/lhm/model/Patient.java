package lhm.model;

import lhm.ocl.Ocl;
import lhm.ocl.OclConstraint;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A client of LHM (the primary actor of UC-01).
 * <p>
 * A patient owns exactly one {@link MedicalHistory} (composition 1 to 1): the history
 * is created in the constructor and cannot be replaced from outside. A patient
 * undergoes 0..* {@link TreatmentCourse}s and receives 0..* {@link Notification}s.
 */
public class Patient extends Person {

    private final String patientNo;
    private final String nhsNumber;
    private final LocalDate registrationDate;
    private boolean importConsent;
    private final MedicalHistory medicalHistory;
    private final List<TreatmentCourse> courses = new ArrayList<>();
    private final List<Notification> notifications = new ArrayList<>();

    /**
     * Creates a patient with an empty medical history.
     *
     * @param patientNo     LHM patient number (e.g. "P001")
     * @param name          full name
     * @param dateOfBirth   date of birth
     * @param contactNumber contact telephone number
     * @param nhsNumber     national identifier, used to request records from other hospitals
     * @param importConsent whether the client agrees to import records from another hospital
     */
    public Patient(String patientNo, String name, LocalDate dateOfBirth, String contactNumber,
                   String nhsNumber, boolean importConsent) {
        super(name, dateOfBirth, contactNumber);
        this.patientNo = Objects.requireNonNull(patientNo, "Patient number is required");
        this.nhsNumber = nhsNumber;
        this.importConsent = importConsent;
        this.registrationDate = LocalDate.now();
        this.medicalHistory = new MedicalHistory("H-" + patientNo);
    }

    public String getPatientNo() {
        return patientNo;
    }

    public String getNhsNumber() {
        return nhsNumber;
    }

    public LocalDate getRegistrationDate() {
        return registrationDate;
    }

    public boolean hasImportConsent() {
        return importConsent;
    }

    public void setImportConsent(boolean importConsent) {
        this.importConsent = importConsent;
    }

    /** @return the patient's one and only medical history (never {@code null}) */
    public MedicalHistory getMedicalHistory() {
        return medicalHistory;
    }

    /** @return {@code true} if at least one medical record is held locally */
    public boolean hasHistory() {
        return !medicalHistory.isEmpty();
    }

    /**
     * Links a treatment course to this patient ("undergoes" association).
     * <pre>
     * context Patient::addTreatmentCourse(c : TreatmentCourse)
     *   pre  OwnCourseOnce: c.patient = self and self.courses-&gt;excludes(c)
     *   post CourseLinked:  self.courses = self.courses@pre-&gt;append(c)
     * </pre>
     * Together these keep INV-04 OwnsItsCourses true.
     */
    public void addTreatmentCourse(TreatmentCourse course) {
        Objects.requireNonNull(course);
        Ocl.check(OclConstraint.ADD_COURSE_PRE, course.getPatient() == this && !courses.contains(course),
                course.getPatient() != this
                        ? "course " + course.getCourseId() + " belongs to " + course.getPatient() + ", not " + this
                        : "course " + course.getCourseId() + " is already linked to " + this);
        int sizeAtPre = courses.size();                       // self.courses@pre->size()

        courses.add(course);

        Ocl.check(OclConstraint.ADD_COURSE_POST,
                courses.size() == sizeAtPre + 1 && courses.get(courses.size() - 1) == course,
                "course " + course.getCourseId() + " was not appended");
    }

    /** @return a read-only view of the patient's treatment courses */
    public List<TreatmentCourse> getTreatmentCourses() {
        return Collections.unmodifiableList(courses);
    }

    /** Stores a notification the patient has received ("receives" association). */
    public void receiveNotification(Notification notification) {
        notifications.add(Objects.requireNonNull(notification));
    }

    /** @return a read-only view of the notifications sent to this patient */
    public List<Notification> getNotifications() {
        return Collections.unmodifiableList(notifications);
    }

    @Override
    public String getRole() {
        return "Patient";
    }

    @Override
    public String toString() {
        return getName() + " (" + patientNo + ")";
    }
}
