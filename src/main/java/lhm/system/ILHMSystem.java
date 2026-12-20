package lhm.system;

import lhm.external.ExternalRecordSource;
import lhm.model.Appointment;
import lhm.model.AppointmentChannel;
import lhm.model.ClinicalFlag;
import lhm.model.MedicalHistory;
import lhm.model.Notification;
import lhm.model.Patient;
import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;
import lhm.report.HistoryReport;
import lhm.report.ReportOutput;
import lhm.report.ReportType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * The provided interface of the LHM system component ({@code ILHMSystem} in the
 * Assignment 1 component diagram). It is the only type a user interface, such
 * as the console {@code Main} class, needs to know.
 * <p>
 * Each method matches an operation of the {@code LHMSystem} system class in the
 * Assignment 1 class diagram, and so an included or extending use case of UC-01.
 */
public interface ILHMSystem {

    // ---------------------------------------------------------------- whole use case

    /**
     * Runs UC-01 "Process Appointment and Review Medical Record" end to end,
     * following the sequence diagram, including alternative flows A to F.
     *
     * @param request what the client asked for
     * @return the outcome (success, or failure if the client declined another slot)
     */
    AppointmentOutcome processNewAppointment(AppointmentRequest request);

    // ---------------------------------------------------------------- included use cases

    /** Request Appointment: creates a walk-in or online appointment for a patient. */
    Appointment requestAppointment(String patientId, AppointmentChannel channel, LocalDateTime dateTime);

    /** Find Patient Record: searches by patient id first, then by name and date of birth. */
    Optional<Patient> findPatientRecord(String name, LocalDate dateOfBirth, String patientId);

    /** Creates a (non-complex) treatment course for a patient and appointment. */
    TreatmentCourse createTreatmentCourse(String patientId, String appointmentId);

    /** Creates a treatment course, stating whether it is complex. */
    TreatmentCourse createTreatmentCourse(String patientId, String appointmentId, boolean complex);

    /** Allocate Practitioner: allocates and books the primary practitioner. */
    Practitioner allocatePractitioner(String courseId);

    /** Send Notification: sends a message to the client by SMS. */
    Notification sendNotification(String patientId, String message);

    /** Retrieve Medical History: loads the history and sets its status. */
    MedicalHistory retrieveMedicalHistory(String patientId);

    /** Analyse Medical History: returns the allergies and conditions found. */
    List<ClinicalFlag> analyseMedicalHistory(String patientId);

    /** Print Medical History: prints the full history on the default printer. */
    HistoryReport printMedicalHistory(String patientId, String practitionerId);

    /** Print Medical History with a chosen report type and output (Bridge pattern). */
    HistoryReport printMedicalHistory(String patientId, String practitionerId, ReportType type,
                                      ReportOutput output);

    // ---------------------------------------------------------------- extending use cases

    /** Register New Patient (alternative flows A1 and B1). */
    Patient registerNewPatient(String name, LocalDate dateOfBirth, String contactNumber);

    /** Register New Patient with the national identifier and the import consent. */
    Patient registerNewPatient(String name, LocalDate dateOfBirth, String contactNumber, String nhsNumber,
                               boolean importConsent);

    /** Import External Records (alternative flow A3 to A5, exception flow F). */
    boolean importExternalRecords(String patientId);

    /** Flag Allergies and Conditions (alternative flow C). */
    void flagAllergiesAndConditions(String historyId);

    /** Assign Additional Practitioner (alternative flow E). */
    Practitioner assignAdditionalPractitioner(String courseId);

    /** Offers the next free slot when no practitioner is available (alternative flow D1). */
    Optional<LocalDateTime> offerAlternativeSlot(String courseId);

    /** Moves the course's appointment to the slot the client accepted (alternative flow D2). */
    void acceptAlternativeSlot(String courseId, LocalDateTime slot);

    /** Cancels a course and frees its practitioners (alternative flow D3). */
    boolean cancelTreatmentCourse(String courseId);

    // ---------------------------------------------------------------- administration

    void addPatient(Patient patient);

    void addPractitioner(Practitioner practitioner);

    void addExternalSource(ExternalRecordSource source);

    List<Patient> getPatients();

    List<Practitioner> getPractitioners();

    List<TreatmentCourse> getCourses();
}
