package lhm.system;

import lhm.exception.NoPractitionerAvailableException;
import lhm.exception.PatientNotFoundException;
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
import lhm.report.PrinterOutput;
import lhm.report.ReportOutput;
import lhm.report.ReportType;
import lhm.service.AppointmentManager;
import lhm.service.IAppointmentService;
import lhm.service.IMedicalHistoryService;
import lhm.service.INotificationService;
import lhm.service.IPatientService;
import lhm.service.IPractitionerService;
import lhm.service.IReportService;
import lhm.service.MedicalHistoryManager;
import lhm.service.NotificationService;
import lhm.service.PatientRegistry;
import lhm.service.PractitionerAllocator;
import lhm.service.ReportService;
import lhm.util.ConsoleLog;
import lhm.util.IdGenerator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The system class (and SystemFacade component) of the LHM practice management
 * system.
 * <p>
 * It is the single entry point for UC-01. It does not do the detailed work
 * itself: each public method checks its input, then delegates to one of the
 * service components through its interface (low coupling, high cohesion).
 * The services are passed in through the constructor (dependency injection),
 * so tests can replace any of them.
 */
public class LHMSystem implements ILHMSystem {

    private static final String DEFAULT_NOTIFICATION_CHANNEL = "SMS";

    private final IPatientService patientService;
    private final IAppointmentService appointmentService;
    private final IPractitionerService practitionerService;
    private final INotificationService notificationService;
    private final IMedicalHistoryService historyService;
    private final IReportService reportService;
    private ReportOutput defaultOutput = new PrinterOutput("Consulting Room Printer");

    /**
     * Creates the system with the given service components.
     */
    public LHMSystem(IPatientService patientService, IAppointmentService appointmentService,
                     IPractitionerService practitionerService, INotificationService notificationService,
                     IMedicalHistoryService historyService, IReportService reportService) {
        this.patientService = Objects.requireNonNull(patientService);
        this.appointmentService = Objects.requireNonNull(appointmentService);
        this.practitionerService = Objects.requireNonNull(practitionerService);
        this.notificationService = Objects.requireNonNull(notificationService);
        this.historyService = Objects.requireNonNull(historyService);
        this.reportService = Objects.requireNonNull(reportService);
    }

    /**
     * Creates the system with the standard in-memory services.
     *
     * @return a new, empty system
     */
    public static LHMSystem withDefaultServices() {
        IdGenerator ids = new IdGenerator();
        return new LHMSystem(new PatientRegistry(ids), new AppointmentManager(ids),
                new PractitionerAllocator(), new NotificationService(ids), new MedicalHistoryManager(),
                new ReportService(ids));
    }

    /** Changes where {@link #printMedicalHistory(String, String)} sends reports. */
    public void setDefaultOutput(ReportOutput output) {
        this.defaultOutput = Objects.requireNonNull(output);
    }

    // =================================================================== whole use case

    @Override
    public AppointmentOutcome processNewAppointment(AppointmentRequest request) {
        Objects.requireNonNull(request);
        if (practitionerService.getAll().isEmpty()) {
            throw new IllegalStateException("Precondition failed: no practitioner is registered");
        }

        // Step 1 - Request Appointment
        ConsoleLog.step(1, "Client requests an appointment (" + request.getChannel() + ") for "
                + request.getRequestedDateTime());

        // Steps 2-3 - Find Patient Record, alt [patient not found] -> Register New Patient
        ConsoleLog.step(2, "Find patient record: " + request.getName() + ", born " + request.getDateOfBirth());
        Optional<Patient> found = findPatientRecord(request.getName(), request.getDateOfBirth(),
                request.getPatientId());
        Patient patient;
        if (found.isPresent()) {
            patient = found.get();
            ConsoleLog.step(3, "Existing patient found: " + patient);
        } else {
            ConsoleLog.flow("A1", "No patient record found - registering a new patient");
            patient = registerNewPatient(request.getName(), request.getDateOfBirth(),
                    request.getContactNumber(), request.getNhsNumber(), request.hasImportConsent());
            ConsoleLog.info("Registered " + patient + " (import consent: " + patient.hasImportConsent() + ")");
            ConsoleLog.flow("A2", "Continue at step 4");
        }
        String patientId = patient.getPatientNo();

        // Step 4 - create the appointment and the treatment course
        Appointment appointment = requestAppointment(patientId, request.getChannel(),
                request.getRequestedDateTime());
        TreatmentCourse course = createTreatmentCourse(patientId, appointment.getAppointmentId(),
                request.isComplex());
        ConsoleLog.step(4, "Created " + appointment.getClass().getSimpleName() + " "
                + appointment.getAppointmentId() + " and treatment course " + course.getCourseId()
                + (course.isComplex() ? " (complex)" : ""));

        // Step 5 - Allocate Practitioner, alt [no practitioner available] -> flow D
        Practitioner primary;
        try {
            primary = allocatePractitioner(course.getCourseId());
        } catch (NoPractitionerAvailableException e) {
            ConsoleLog.flow("D1", e.getMessage());
            Optional<LocalDateTime> slot = offerAlternativeSlot(course.getCourseId());
            if (slot.isPresent() && request.acceptsAlternativeSlot()) {
                ConsoleLog.flow("D2", "Client accepts " + slot.get() + " - allocating again");
                acceptAlternativeSlot(course.getCourseId(), slot.get());
                primary = allocatePractitioner(course.getCourseId());
            } else {
                ConsoleLog.flow("D3", "Client declines - cancelling treatment course " + course.getCourseId());
                cancelTreatmentCourse(course.getCourseId());
                Notification sorry = sendNotification(patientId,
                        "Sorry, your appointment could not be made. Please contact LHM to rebook.");
                ConsoleLog.warn("Use case ends (failure)");
                return AppointmentOutcome.failure("Client declined the alternative slot", patient, course, sorry);
            }
        }
        ConsoleLog.step(5, "Allocated primary practitioner: " + primary);

        // opt [treatment is complex] -> flow E
        if (course.isComplex()) {
            Practitioner extra = assignAdditionalPractitioner(course.getCourseId());
            ConsoleLog.flow("E1", "Complex treatment - additional practitioner assigned: " + extra);
            ConsoleLog.flow("E2", primary.getName() + " remains the primary practitioner");
        }
        course.start();

        // Step 6 - Send Notification
        ConsoleLog.step(6, "Send appointment confirmation to the client");
        String confirmation = "Appointment on " + appointment.getDateTime().toLocalDate() + " at "
                + appointment.getDateTime().toLocalTime() + " with " + primary.getName() + ". "
                + appointment.confirm();
        Notification notification = sendNotification(patientId, confirmation);

        // Step 7 - Retrieve Medical History (flows A, B, F inside)
        ConsoleLog.step(7, "Retrieve medical history");
        MedicalHistory history = retrieveMedicalHistory(patientId);
        ConsoleLog.info("History status: " + history.getStatus());

        // Step 8 - Analyse Medical History, opt [allergy or condition found] -> flow C
        ConsoleLog.step(8, "Analyse medical history");
        ConsoleLog.info("Categories: " + history.groupByCategory().keySet()
                + "  Years: " + history.groupByTimeInterval().keySet());
        List<ClinicalFlag> flags = analyseMedicalHistory(patientId);
        if (flags.isEmpty()) {
            ConsoleLog.info("No allergies or previous conditions found");
        } else {
            ConsoleLog.flow("C1", flags.size() + " allergy/condition flag(s) found");
            flagAllergiesAndConditions(history.getHistoryId());
            history.getFlags().forEach(f -> ConsoleLog.info(f.getSummary()));
            ConsoleLog.flow("C2", "Flags highlighted on the printout");
        }

        // Step 9 - Print Medical History
        ConsoleLog.step(9, "Print medical history for " + primary.getName());
        HistoryReport report = printMedicalHistory(patientId, primary.getStaffId());

        // Step 10
        ConsoleLog.step(10, primary.getName() + " reviews the printout. Use case ends (success)");
        return AppointmentOutcome.success(patient, course, notification, report);
    }

    // =================================================================== included use cases

    @Override
    public Appointment requestAppointment(String patientId, AppointmentChannel channel, LocalDateTime dateTime) {
        requirePatient(patientId);
        return appointmentService.createAppointment(channel, dateTime);
    }

    @Override
    public Optional<Patient> findPatientRecord(String name, LocalDate dateOfBirth, String patientId) {
        Optional<Patient> byId = patientService.findPatient(patientId);
        return byId.isPresent() ? byId : patientService.findPatient(name, dateOfBirth);
    }

    @Override
    public TreatmentCourse createTreatmentCourse(String patientId, String appointmentId) {
        return createTreatmentCourse(patientId, appointmentId, false);
    }

    @Override
    public TreatmentCourse createTreatmentCourse(String patientId, String appointmentId, boolean complex) {
        Patient patient = requirePatient(patientId);
        Appointment appointment = appointmentService.findAppointment(appointmentId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown appointment " + appointmentId));
        return appointmentService.createCourse(patient, appointment, complex);
    }

    @Override
    public Practitioner allocatePractitioner(String courseId) {
        return practitionerService.allocate(requireCourse(courseId));
    }

    @Override
    public Notification sendNotification(String patientId, String message) {
        return notificationService.send(requirePatient(patientId), message, DEFAULT_NOTIFICATION_CHANNEL);
    }

    @Override
    public MedicalHistory retrieveMedicalHistory(String patientId) {
        return historyService.retrieve(requirePatient(patientId));
    }

    @Override
    public List<ClinicalFlag> analyseMedicalHistory(String patientId) {
        return historyService.analyse(requirePatient(patientId).getMedicalHistory());
    }

    @Override
    public HistoryReport printMedicalHistory(String patientId, String practitionerId) {
        return printMedicalHistory(patientId, practitionerId, ReportType.FULL_HISTORY, defaultOutput);
    }

    @Override
    public HistoryReport printMedicalHistory(String patientId, String practitionerId, ReportType type,
                                             ReportOutput output) {
        Patient patient = requirePatient(patientId);
        Practitioner practitioner = practitionerService.findPractitioner(practitionerId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown practitioner " + practitionerId));
        return reportService.printHistory(type, patient, practitioner, output);
    }

    // =================================================================== extending use cases

    @Override
    public Patient registerNewPatient(String name, LocalDate dateOfBirth, String contactNumber) {
        return registerNewPatient(name, dateOfBirth, contactNumber, null, false);
    }

    @Override
    public Patient registerNewPatient(String name, LocalDate dateOfBirth, String contactNumber,
                                      String nhsNumber, boolean importConsent) {
        return patientService.register(name, dateOfBirth, contactNumber, nhsNumber, importConsent);
    }

    @Override
    public boolean importExternalRecords(String patientId) {
        return historyService.importExternalRecords(requirePatient(patientId));
    }

    @Override
    public void flagAllergiesAndConditions(String historyId) {
        MedicalHistory history = patientService.getAll().stream()
                .map(Patient::getMedicalHistory)
                .filter(h -> h.getHistoryId().equals(historyId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown history " + historyId));
        historyService.flagAllergiesAndConditions(history);
    }

    @Override
    public Practitioner assignAdditionalPractitioner(String courseId) {
        return practitionerService.assignAdditional(requireCourse(courseId));
    }

    @Override
    public Optional<LocalDateTime> offerAlternativeSlot(String courseId) {
        TreatmentCourse course = requireCourse(courseId);
        Optional<LocalDateTime> slot = practitionerService.findAlternativeSlot(
                course.getFirstAppointment().getDateTime());
        slot.ifPresent(s -> ConsoleLog.info("Next available slot offered: " + s));
        return slot;
    }

    @Override
    public void acceptAlternativeSlot(String courseId, LocalDateTime slot) {
        requireCourse(courseId).getFirstAppointment().reschedule(slot);
    }

    @Override
    public boolean cancelTreatmentCourse(String courseId) {
        TreatmentCourse course = requireCourse(courseId);
        practitionerService.releaseAll(course);
        return appointmentService.cancelCourse(courseId);
    }

    // =================================================================== administration

    @Override
    public void addPatient(Patient patient) {
        patientService.add(patient);
    }

    @Override
    public void addPractitioner(Practitioner practitioner) {
        practitionerService.addPractitioner(practitioner);
    }

    @Override
    public void addExternalSource(ExternalRecordSource source) {
        historyService.addExternalSource(source);
    }

    @Override
    public List<Patient> getPatients() {
        return patientService.getAll();
    }

    @Override
    public List<Practitioner> getPractitioners() {
        return practitionerService.getAll();
    }

    @Override
    public List<TreatmentCourse> getCourses() {
        return appointmentService.getAllCourses();
    }

    // =================================================================== helpers

    private Patient requirePatient(String patientId) {
        return patientService.findPatient(patientId)
                .orElseThrow(() -> new PatientNotFoundException(patientId));
    }

    private TreatmentCourse requireCourse(String courseId) {
        return appointmentService.findCourse(courseId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown treatment course " + courseId));
    }
}
