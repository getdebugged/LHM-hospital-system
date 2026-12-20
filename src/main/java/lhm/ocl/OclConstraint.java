package lhm.ocl;

/**
 * Catalogue of every OCL constraint written for UC-01 in Task 2.
 * <p>
 * Each constant holds the business rule it comes from, the OCL text exactly as
 * it appears in the report, and an id (INV-nn, PRE-nn or POST-nn). The Java
 * code that enforces a constraint passes the constant to {@link Ocl#check},
 * so a broken rule is always reported with the same id and OCL text as in the
 * report. Operations are numbered once, so PRE-06 and POST-06 belong to the
 * same operation.
 */
public enum OclConstraint {

    // =========================================================== invariants

    PERSON_VALID("INV-01", "BR-01", OclKind.INVARIANT, "Person", "ValidPerson",
            "Every person has a name and a date of birth that is not in the future.",
            "self.name.size() > 0 and self.dateOfBirth <= Date::today()"),

    PATIENT_UNIQUE_NO("INV-02", "BR-02", OclKind.INVARIANT, "Patient", "UniquePatientNo",
            "Every patient has a unique patient number.",
            "Patient.allInstances()->isUnique(p | p.patientNo)"),

    PATIENT_ONE_HISTORY("INV-03", "BR-03", OclKind.INVARIANT, "Patient", "OneMedicalHistory",
            "A patient owns exactly one medical history (multiplicity 1).",
            "self.medicalHistory->size() = 1"),

    PATIENT_OWNS_COURSES("INV-04", "BR-05", OclKind.INVARIANT, "Patient", "OwnsItsCourses",
            "Every treatment course of a patient refers back to that patient (patient 1 -- 0..* course).",
            "self.courses->forAll(c | c.patient = self)"),

    COURSE_HAS_APPOINTMENT("INV-05", "BR-05", OclKind.INVARIANT, "TreatmentCourse", "AtLeastOneAppointment",
            "A treatment course belongs to one patient and includes at least one appointment (multiplicity 1..*).",
            "self.patient->size() = 1 and self.appointments->size() >= 1"),

    COURSE_ONE_PRIMARY("INV-06", "BR-07", OclKind.INVARIANT, "TreatmentCourse", "ActiveHasOnePrimary",
            "A course has at most one primary practitioner (0..1), and exactly one once it is active.",
            "self.primaryPractitioner->size() <= 1 and\n"
                    + "    (self.status = CourseStatus::ACTIVE implies self.primaryPractitioner->size() = 1)"),

    COURSE_EXTRA_ONLY_IF_COMPLEX("INV-07", "BR-09", OclKind.INVARIANT, "TreatmentCourse", "ExtraOnlyIfComplex",
            "Additional surgeons or consultants are only assigned to complex treatment courses.",
            "not self.isComplex implies self.additionalPractitioners->isEmpty()"),

    COURSE_DISTINCT_PRACTITIONERS("INV-08", "BR-09", OclKind.INVARIANT, "TreatmentCourse",
            "DistinctPractitioners",
            "The primary practitioner is not also an additional one, and nobody is added twice.",
            "self.additionalPractitioners->excludes(self.primaryPractitioner) and\n"
                    + "    self.additionalPractitioners->isUnique(p | p.staffId)"),

    COURSE_CANCELLED_APPOINTMENTS("INV-09", "BR-11", OclKind.INVARIANT, "TreatmentCourse",
            "CancelledCourseHasCancelledAppointments",
            "When a course is cancelled, every appointment in it is cancelled.",
            "self.status = CourseStatus::CANCELLED implies\n"
                    + "    self.appointments->forAll(a | a.status = AppointmentStatus::CANCELLED)"),

    APPOINTMENT_ONE_COURSE("INV-10", "BR-06", OclKind.INVARIANT, "Appointment", "InOneCourseOnly",
            "An appointment belongs to at most one treatment course.",
            "TreatmentCourse.allInstances()->select(c | c.appointments->includes(self))->size() <= 1"),

    ONLINE_CONFIRMED_HAS_REF("INV-11", "BR-12", OclKind.INVARIANT, "OnlineAppointment", "ConfirmedHasReference",
            "A confirmed online appointment always has a booking reference.",
            "self.status = AppointmentStatus::CONFIRMED implies\n"
                    + "    (not self.bookingRef.oclIsUndefined() and self.bookingRef.size() > 0)"),

    PRACTITIONER_NO_DOUBLE_BOOKING("INV-12", "BR-10", OclKind.INVARIANT, "Practitioner", "NoDoubleBooking",
            "A practitioner is never on two active courses at the same date and time.",
            "TreatmentCourse.allInstances()\n"
                    + "    ->select(c | c.status = CourseStatus::ACTIVE and\n"
                    + "             (c.primaryPractitioner = self or c.additionalPractitioners->includes(self)))\n"
                    + "    ->isUnique(c | c.appointments->first().dateTime)"),

    HISTORY_UNIQUE_RECORDS("INV-13", "BR-13", OclKind.INVARIANT, "MedicalHistory", "UniqueRecordIds",
            "Records in a medical history have unique ids (no duplicates after an import).",
            "self.records->isUnique(r | r.recordId)"),

    HISTORY_STATUS_MATCHES("INV-14", "BR-14", OclKind.INVARIANT, "MedicalHistory", "NotEmptyWhenRecordsHeld",
            "A history that holds records can never have the status EMPTY.",
            "self.records->notEmpty() implies self.status <> HistoryStatus::EMPTY"),

    HISTORY_FLAGS_TRACEABLE("INV-15", "BR-16", OclKind.INVARIANT, "MedicalHistory", "FlagsTraceable",
            "Every allergy or condition flag refers to a record in the same history.",
            "self.flags->forAll(f | self.records->exists(r | r.recordId = f.sourceRecordId))"),

    // =========================================================== operations: pre and post

    REGISTER_PRE("PRE-01", "BR-04", OclKind.PRECONDITION,
            "PatientRegistry::register(name : String, dob : Date, contact : String,\n"
                    + "                         nhsNumber : String, consent : Boolean) : Patient",
            "NotAlreadyRegistered",
            "A patient cannot be registered twice (same name and date of birth).",
            "not self.patients->exists(p | p.name = name and p.dateOfBirth = dob)"),

    REGISTER_POST("POST-01", "BR-03", OclKind.POSTCONDITION,
            "PatientRegistry::register(name : String, dob : Date, contact : String,\n"
                    + "                         nhsNumber : String, consent : Boolean) : Patient",
            "Registered",
            "A new patient is added once and starts with one empty medical history.",
            "self.patients->size() = self.patients@pre->size() + 1 and\n"
                    + "    self.patients->includes(result) and result.oclIsNew() and\n"
                    + "    result.medicalHistory.records->isEmpty() and\n"
                    + "    result.medicalHistory.status = HistoryStatus::EMPTY"),

    CREATE_COURSE_PRE("PRE-02", "BR-06", OclKind.PRECONDITION,
            "AppointmentManager::createCourse(patient : Patient, first : Appointment,\n"
                    + "                                complex : Boolean) : TreatmentCourse",
            "AppointmentUnused",
            "An appointment can start only one treatment course.",
            "self.courses->forAll(c | c.appointments->excludes(first))"),

    CREATE_COURSE_POST("POST-02", "BR-05", OclKind.POSTCONDITION,
            "AppointmentManager::createCourse(patient : Patient, first : Appointment,\n"
                    + "                                complex : Boolean) : TreatmentCourse",
            "CourseCreated",
            "A new course belongs to the patient, holds the first appointment and is PENDING.",
            "result.oclIsNew() and result.patient = patient and\n"
                    + "    result.appointments = Sequence{first} and\n"
                    + "    result.status = CourseStatus::PENDING and\n"
                    + "    patient.courses = patient.courses@pre->append(result)"),

    ADD_COURSE_PRE("PRE-03", "BR-05", OclKind.PRECONDITION, "Patient::addTreatmentCourse(c : TreatmentCourse)",
            "OwnCourseOnce",
            "Only the patient's own course can be linked to them, and only once.",
            "c.patient = self and self.courses->excludes(c)"),

    ADD_COURSE_POST("POST-03", "BR-05", OclKind.POSTCONDITION, "Patient::addTreatmentCourse(c : TreatmentCourse)",
            "CourseLinked",
            "The course is added to the end of the patient's courses.",
            "self.courses = self.courses@pre->append(c)"),

    ALLOCATE_PRE("PRE-04", "BR-08", OclKind.PRECONDITION,
            "PractitionerAllocator::allocate(course : TreatmentCourse) : Practitioner",
            "NeedsPrimary",
            "A primary practitioner is only allocated to a course that has none and is not cancelled.",
            "course.primaryPractitioner->isEmpty() and course.status <> CourseStatus::CANCELLED"),

    ALLOCATE_POST("POST-04", "BR-10", OclKind.POSTCONDITION,
            "PractitionerAllocator::allocate(course : TreatmentCourse) : Practitioner",
            "PrimaryAllocatedAndBooked",
            "The returned practitioner becomes the primary one and the slot is booked for them.",
            "course.primaryPractitioner = result and\n"
                    + "    result.bookedSlots =\n"
                    + "        result.bookedSlots@pre->including(course.appointments->first().dateTime)"),

    SET_PRIMARY_PRE("PRE-05", "BR-08", OclKind.PRECONDITION,
            "TreatmentCourse::setPrimaryPractitioner(p : Practitioner)", "PrimaryNotReplaced",
            "Once a primary practitioner is set it cannot be replaced by someone else.",
            "self.primaryPractitioner->isEmpty() or self.primaryPractitioner = p"),

    SET_PRIMARY_POST("POST-05", "BR-07", OclKind.POSTCONDITION,
            "TreatmentCourse::setPrimaryPractitioner(p : Practitioner)", "PrimarySet",
            "The course's primary practitioner is p.",
            "self.primaryPractitioner = p"),

    START_PRE("PRE-06", "BR-07", OclKind.PRECONDITION, "TreatmentCourse::start()", "ReadyToStart",
            "A course can only start once, from PENDING, and only with a primary practitioner.",
            "self.primaryPractitioner->notEmpty() and self.status = CourseStatus::PENDING"),

    START_POST("POST-06", "BR-07", OclKind.POSTCONDITION, "TreatmentCourse::start()", "Started",
            "After start the course is ACTIVE.",
            "self.status = CourseStatus::ACTIVE"),

    ADD_EXTRA_PRE("PRE-07", "BR-09", OclKind.PRECONDITION,
            "TreatmentCourse::addAdditionalPractitioner(p : Practitioner)", "ComplexAndNew",
            "Extra practitioners are only for complex courses, after the primary one, and only once each.",
            "self.isComplex and self.primaryPractitioner->notEmpty() and\n"
                    + "    p <> self.primaryPractitioner and self.additionalPractitioners->excludes(p)"),

    ADD_EXTRA_POST("POST-07", "BR-09", OclKind.POSTCONDITION,
            "TreatmentCourse::addAdditionalPractitioner(p : Practitioner)", "ExtraAdded",
            "The practitioner is appended to the additional practitioners.",
            "self.additionalPractitioners = self.additionalPractitioners@pre->append(p)"),

    CANCEL_COURSE_POST("POST-08", "BR-11", OclKind.POSTCONDITION, "TreatmentCourse::cancel()",
            "AllCancelled",
            "Cancelling a course cancels the course and all its appointments.",
            "self.status = CourseStatus::CANCELLED and\n"
                    + "    self.appointments->forAll(a | a.status = AppointmentStatus::CANCELLED)"),

    RESCHEDULE_PRE("PRE-09", "BR-11", OclKind.PRECONDITION, "Appointment::reschedule(newDateTime : DateTime)",
            "NotCancelled",
            "A cancelled appointment cannot be moved to a new slot.",
            "self.status <> AppointmentStatus::CANCELLED"),

    RESCHEDULE_POST("POST-09", "BR-11", OclKind.POSTCONDITION, "Appointment::reschedule(newDateTime : DateTime)",
            "Moved",
            "The appointment has the new time and keeps its status.",
            "self.dateTime = newDateTime and self.status = self.status@pre"),

    CONFIRM_PRE("PRE-10", "BR-11", OclKind.PRECONDITION, "Appointment::confirm() : String", "NotCancelled",
            "A cancelled appointment cannot be confirmed.",
            "self.status <> AppointmentStatus::CANCELLED"),

    CONFIRM_POST("POST-10", "BR-12", OclKind.POSTCONDITION, "Appointment::confirm() : String", "Confirmed",
            "After confirmation the status is CONFIRMED and a confirmation text is returned.",
            "self.status = AppointmentStatus::CONFIRMED and result.size() > 0"),

    BOOK_SLOT_PRE("PRE-11", "BR-10", OclKind.PRECONDITION, "Practitioner::bookSlot(slot : DateTime)",
            "FreeAndOnDuty",
            "A practitioner can only be booked when on duty and the slot is still free.",
            "self.available and self.bookedSlots->excludes(slot)"),

    BOOK_SLOT_POST("POST-11", "BR-10", OclKind.POSTCONDITION, "Practitioner::bookSlot(slot : DateTime)",
            "SlotBooked",
            "Exactly the new slot is added to the practitioner's booked slots.",
            "self.bookedSlots = self.bookedSlots@pre->including(slot)"),

    ADD_RECORD_POST("POST-12", "BR-13", OclKind.POSTCONDITION,
            "MedicalHistory::addRecord(r : MedicalRecord) : Boolean", "RecordAddedOnce",
            "A record is added only if its id is new; a duplicate leaves the history unchanged.",
            "result = self.records@pre->forAll(x | x.recordId <> r.recordId) and\n"
                    + "    (if result\n"
                    + "     then self.records->size() = self.records@pre->size() + 1 and\n"
                    + "          self.records->includes(r) and self.status <> HistoryStatus::EMPTY\n"
                    + "     else self.records = self.records@pre\n"
                    + "     endif)"),

    ADD_FLAG_PRE("PRE-13", "BR-16", OclKind.PRECONDITION, "MedicalHistory::addFlag(f : ClinicalFlag)",
            "FlagHasSource",
            "A flag can only be raised from a record that is in this history.",
            "self.records->exists(r | r.recordId = f.sourceRecordId)"),

    ADD_FLAG_POST("POST-13", "BR-16", OclKind.POSTCONDITION, "MedicalHistory::addFlag(f : ClinicalFlag)",
            "FlagRecorded",
            "After the call the history holds a flag of that type for that record (never twice).",
            "self.flags->select(x | x.type = f.type and\n"
                    + "                       x.sourceRecordId = f.sourceRecordId)->size() = 1"),

    SET_STATUS_PRE("PRE-14", "BR-14", OclKind.PRECONDITION, "MedicalHistory::setStatus(s : HistoryStatus)",
            "EmptyOnlyIfNoRecords",
            "A history can only be marked EMPTY when it holds no records.",
            "s = HistoryStatus::EMPTY implies self.records->isEmpty()"),

    SET_STATUS_POST("POST-14", "BR-14", OclKind.POSTCONDITION, "MedicalHistory::setStatus(s : HistoryStatus)",
            "StatusSet",
            "The history has the new status.",
            "self.status = s"),

    IMPORT_PRE("PRE-15", "BR-15", OclKind.PRECONDITION,
            "MedicalHistoryManager::importExternalRecords(patient : Patient) : Boolean", "ConsentGiven",
            "Records from other hospitals are only imported when the client has consented.",
            "patient.importConsent = true"),

    IMPORT_POST("POST-15", "BR-15", OclKind.POSTCONDITION,
            "MedicalHistoryManager::importExternalRecords(patient : Patient) : Boolean", "NothingLost",
            "An import never removes records, and a failed source leaves the history INCOMPLETE_PENDING.",
            "patient.medicalHistory.records->includesAll(patient.medicalHistory.records@pre) and\n"
                    + "    (not result implies\n"
                    + "        patient.medicalHistory.status = HistoryStatus::INCOMPLETE_PENDING)");

    private final String id;
    private final String rule;
    private final OclKind kind;
    private final String context;
    private final String name;
    private final String description;
    private final String expression;

    OclConstraint(String id, String rule, OclKind kind, String context, String name, String description,
                  String expression) {
        this.id = id;
        this.rule = rule;
        this.kind = kind;
        this.context = context;
        this.name = name;
        this.description = description;
        this.expression = expression;
    }

    /** @return the constraint id, e.g. "INV-06" or "PRE-04" */
    public String id() {
        return id;
    }

    /** @return the business rule this constraint formalises, e.g. "BR-07" */
    public String rule() {
        return rule;
    }

    public OclKind kind() {
        return kind;
    }

    /** @return the OCL context: a class name, or Class::operation(...) for pre/post */
    public String context() {
        return context;
    }

    /** @return the constraint's OCL name */
    public String constraintName() {
        return name;
    }

    /** @return the rule in plain English */
    public String description() {
        return description;
    }

    /** @return the OCL boolean expression (without the context line) */
    public String expression() {
        return expression;
    }

    /**
     * @return the full OCL statement, for example
     * <pre>
     * context TreatmentCourse::start()
     *   pre ReadyToStart: self.primaryPractitioner-&gt;notEmpty() and ...
     * </pre>
     */
    public String toOcl() {
        return "context " + context + "\n  " + kind.keyword() + " " + name + ":\n    " + expression;
    }

    @Override
    public String toString() {
        return id + " " + name;
    }
}
