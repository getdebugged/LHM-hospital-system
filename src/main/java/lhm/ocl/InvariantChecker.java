package lhm.ocl;

import lhm.model.Appointment;
import lhm.model.AppointmentStatus;
import lhm.model.ClinicalFlag;
import lhm.model.CourseStatus;
import lhm.model.HistoryStatus;
import lhm.model.MedicalHistory;
import lhm.model.MedicalRecord;
import lhm.model.OnlineAppointment;
import lhm.model.Patient;
import lhm.model.Person;
import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;
import lhm.system.ILHMSystem;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Evaluates the OCL invariants (INV-01 to INV-15) on the objects of a running
 * system and reports, for every object, whether each invariant holds.
 * <p>
 * Each method is a direct translation of one OCL expression. The comment
 * above it repeats the OCL so the two can be compared line by line:
 * {@code forAll} becomes {@code allMatch}, {@code exists} becomes
 * {@code anyMatch}, {@code select} becomes {@code filter},
 * {@code isUnique} compares the size of a set with the size of the list,
 * and navigation such as {@code self.medicalHistory.records} becomes a chain
 * of getters.
 */
public final class InvariantChecker {

    private InvariantChecker() {
        // utility class
    }

    /**
     * Evaluates every invariant on every object of the system.
     *
     * @param system the system to inspect
     * @return one result per invariant per object
     */
    public static List<OclResult> checkAll(ILHMSystem system) {
        return checkAll(system.getPatients(), system.getPractitioners(), system.getCourses());
    }

    /**
     * Evaluates every invariant. The three collections play the role of
     * {@code Patient.allInstances()}, {@code Practitioner.allInstances()} and
     * {@code TreatmentCourse.allInstances()}.
     */
    public static List<OclResult> checkAll(Collection<Patient> patients, Collection<Practitioner> practitioners,
                                           Collection<TreatmentCourse> courses) {
        List<OclResult> results = new ArrayList<>();
        for (Patient p : patients) {
            String target = "Patient " + p.getPatientNo();
            results.add(new OclResult(OclConstraint.PERSON_VALID, target, validPerson(p)));
            results.add(new OclResult(OclConstraint.PATIENT_UNIQUE_NO, target, uniquePatientNo(p, patients)));
            results.add(new OclResult(OclConstraint.PATIENT_ONE_HISTORY, target, oneMedicalHistory(p)));
            results.add(new OclResult(OclConstraint.PATIENT_OWNS_COURSES, target, ownsItsCourses(p)));
            results.addAll(checkHistory(p.getMedicalHistory()));
        }
        for (Practitioner pr : practitioners) {
            String target = "Practitioner " + pr.getStaffId();
            results.add(new OclResult(OclConstraint.PERSON_VALID, target, validPerson(pr)));
            results.add(new OclResult(OclConstraint.PRACTITIONER_NO_DOUBLE_BOOKING, target,
                    noDoubleBooking(pr, courses)));
        }
        for (TreatmentCourse c : courses) {
            results.addAll(checkCourse(c));
            for (Appointment a : c.getAppointments()) {
                String target = "Appointment " + a.getAppointmentId();
                results.add(new OclResult(OclConstraint.APPOINTMENT_ONE_COURSE, target, inOneCourseOnly(a, courses)));
                if (a instanceof OnlineAppointment online) {
                    results.add(new OclResult(OclConstraint.ONLINE_CONFIRMED_HAS_REF, target,
                            confirmedHasReference(online)));
                }
            }
        }
        return results;
    }

    /** Evaluates the five TreatmentCourse invariants (INV-05 to INV-09) on one course. */
    public static List<OclResult> checkCourse(TreatmentCourse c) {
        String target = "TreatmentCourse " + c.getCourseId();
        return List.of(
                new OclResult(OclConstraint.COURSE_HAS_APPOINTMENT, target, atLeastOneAppointment(c)),
                new OclResult(OclConstraint.COURSE_ONE_PRIMARY, target, activeHasOnePrimary(c)),
                new OclResult(OclConstraint.COURSE_EXTRA_ONLY_IF_COMPLEX, target, extraOnlyIfComplex(c)),
                new OclResult(OclConstraint.COURSE_DISTINCT_PRACTITIONERS, target, distinctPractitioners(c)),
                new OclResult(OclConstraint.COURSE_CANCELLED_APPOINTMENTS, target, cancelledCourseCancelled(c)));
    }

    /** Evaluates the three MedicalHistory invariants (INV-13 to INV-15) on one history. */
    public static List<OclResult> checkHistory(MedicalHistory h) {
        String target = "MedicalHistory " + h.getHistoryId();
        return List.of(
                new OclResult(OclConstraint.HISTORY_UNIQUE_RECORDS, target, uniqueRecordIds(h)),
                new OclResult(OclConstraint.HISTORY_STATUS_MATCHES, target, notEmptyWhenRecordsHeld(h)),
                new OclResult(OclConstraint.HISTORY_FLAGS_TRACEABLE, target, flagsTraceable(h)));
    }

    /** @return the results that are violated (an empty list means every invariant holds) */
    public static List<OclResult> violations(List<OclResult> results) {
        return results.stream().filter(r -> !r.holds()).collect(Collectors.toList());
    }

    // ================================================================= one method per invariant

    /** INV-01 context Person inv ValidPerson: self.name.size() > 0 and self.dateOfBirth <= Date::today() */
    public static boolean validPerson(Person p) {
        return p.getName() != null && !p.getName().isBlank()
                && p.getDateOfBirth() != null && !p.getDateOfBirth().isAfter(LocalDate.now());
    }

    /** INV-02 context Patient inv UniquePatientNo: Patient.allInstances()->isUnique(p | p.patientNo) */
    public static boolean uniquePatientNo(Patient self, Collection<Patient> allInstances) {
        long sameNo = allInstances.stream().filter(p -> p.getPatientNo().equals(self.getPatientNo())).count();
        return sameNo == 1;
    }

    /** INV-03 context Patient inv OneMedicalHistory: self.medicalHistory->size() = 1 */
    public static boolean oneMedicalHistory(Patient self) {
        return self.getMedicalHistory() != null;
    }

    /** INV-04 context Patient inv OwnsItsCourses: self.courses->forAll(c | c.patient = self) */
    public static boolean ownsItsCourses(Patient self) {
        return self.getTreatmentCourses().stream().allMatch(c -> c.getPatient() == self);
    }

    /** INV-05 context TreatmentCourse inv: self.patient->size() = 1 and self.appointments->size() >= 1 */
    public static boolean atLeastOneAppointment(TreatmentCourse self) {
        return self.getPatient() != null && self.getAppointments().size() >= 1;
    }

    /**
     * INV-06 context TreatmentCourse inv ActiveHasOnePrimary:
     * self.primaryPractitioner->size() <= 1 and
     * (self.status = CourseStatus::ACTIVE implies self.primaryPractitioner->size() = 1)
     * <p>
     * A Java reference holds at most one object, so the {@code <= 1} part is
     * guaranteed by the type; only the {@code implies} part needs checking.
     */
    public static boolean activeHasOnePrimary(TreatmentCourse self) {
        return Ocl.implies(self.getStatus() == CourseStatus.ACTIVE, self.getPrimaryPractitioner() != null);
    }

    /** INV-07 context TreatmentCourse inv: not self.isComplex implies self.additionalPractitioners->isEmpty() */
    public static boolean extraOnlyIfComplex(TreatmentCourse self) {
        return Ocl.implies(!self.isComplex(), self.getAdditionalPractitioners().isEmpty());
    }

    /**
     * INV-08 context TreatmentCourse inv DistinctPractitioners:
     * self.additionalPractitioners->excludes(self.primaryPractitioner) and
     * self.additionalPractitioners->isUnique(p | p.staffId)
     */
    public static boolean distinctPractitioners(TreatmentCourse self) {
        List<Practitioner> extra = self.getAdditionalPractitioners();
        boolean excludesPrimary = !extra.contains(self.getPrimaryPractitioner());
        Set<String> ids = extra.stream().map(Practitioner::getStaffId).collect(Collectors.toSet());
        return excludesPrimary && ids.size() == extra.size();
    }

    /**
     * INV-09 context TreatmentCourse inv: self.status = CourseStatus::CANCELLED implies
     * self.appointments->forAll(a | a.status = AppointmentStatus::CANCELLED)
     */
    public static boolean cancelledCourseCancelled(TreatmentCourse self) {
        return Ocl.implies(self.getStatus() == CourseStatus.CANCELLED,
                self.getAppointments().stream().allMatch(a -> a.getStatus() == AppointmentStatus.CANCELLED));
    }

    /**
     * INV-10 context Appointment inv InOneCourseOnly:
     * TreatmentCourse.allInstances()->select(c | c.appointments->includes(self))->size() <= 1
     */
    public static boolean inOneCourseOnly(Appointment self, Collection<TreatmentCourse> allCourses) {
        return allCourses.stream().filter(c -> c.getAppointments().contains(self)).count() <= 1;
    }

    /**
     * INV-11 context OnlineAppointment inv ConfirmedHasReference:
     * self.status = AppointmentStatus::CONFIRMED implies
     * (not self.bookingRef.oclIsUndefined() and self.bookingRef.size() > 0)
     */
    public static boolean confirmedHasReference(OnlineAppointment self) {
        return Ocl.implies(self.getStatus() == AppointmentStatus.CONFIRMED,
                self.getBookingRef() != null && !self.getBookingRef().isEmpty());
    }

    /**
     * INV-12 context Practitioner inv NoDoubleBooking:
     * TreatmentCourse.allInstances()
     *   ->select(c | c.status = CourseStatus::ACTIVE and
     *            (c.primaryPractitioner = self or c.additionalPractitioners->includes(self)))
     *   ->isUnique(c | c.appointments->first().dateTime)
     */
    public static boolean noDoubleBooking(Practitioner self, Collection<TreatmentCourse> allCourses) {
        List<LocalDateTime> times = allCourses.stream()
                .filter(c -> c.getStatus() == CourseStatus.ACTIVE)
                .filter(c -> c.getPrimaryPractitioner() == self || c.getAdditionalPractitioners().contains(self))
                .map(c -> c.getFirstAppointment().getDateTime())
                .collect(Collectors.toList());
        return new HashSet<>(times).size() == times.size();
    }

    /** INV-13 context MedicalHistory inv UniqueRecordIds: self.records->isUnique(r | r.recordId) */
    public static boolean uniqueRecordIds(MedicalHistory self) {
        List<MedicalRecord> records = self.getRecords();
        return records.stream().map(MedicalRecord::getRecordId).distinct().count() == records.size();
    }

    /** INV-14 context MedicalHistory inv: self.records->notEmpty() implies self.status <> HistoryStatus::EMPTY */
    public static boolean notEmptyWhenRecordsHeld(MedicalHistory self) {
        return Ocl.implies(!self.isEmpty(), self.getStatus() != HistoryStatus.EMPTY);
    }

    /**
     * INV-15 context MedicalHistory inv FlagsTraceable:
     * self.flags->forAll(f | self.records->exists(r | r.recordId = f.sourceRecordId))
     */
    public static boolean flagsTraceable(MedicalHistory self) {
        return self.getFlags().stream().allMatch(f -> hasRecord(self, f));
    }

    /** Navigation helper: {@code self.records->exists(r | r.recordId = f.sourceRecordId)}. */
    static boolean hasRecord(MedicalHistory history, ClinicalFlag f) {
        return history.getRecords().stream().anyMatch(r -> Objects.equals(r.getRecordId(), f.getSourceRecordId()));
    }
}
