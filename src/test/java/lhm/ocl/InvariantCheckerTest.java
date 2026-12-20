package lhm.ocl;

import lhm.model.AppointmentStatus;
import lhm.model.ClinicalFlag;
import lhm.model.FlagType;
import lhm.model.MedicalHistory;
import lhm.model.MedicalRecord;
import lhm.model.OnlineAppointment;
import lhm.model.Patient;
import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;
import lhm.system.LHMSystem;
import lhm.testdata.TestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the 15 OCL invariants (INV-01 to INV-15) through {@link InvariantChecker}.
 * <p>
 * "Pass" tests run the real use case and check that every invariant holds on
 * every object. "Violate" tests build an illegal object structure directly
 * (bypassing the guarded operations, as a bug would) and check that the
 * checker reports it. Invariants that the operations make impossible to break
 * are tested through the precondition that guards them.
 */
@DisplayName("OCL invariants INV-01 to INV-15")
class InvariantCheckerTest {

    @Nested
    @DisplayName("pass: invariants hold on a running system")
    class Holds {

        @Test
        @DisplayName("every invariant holds on every object after the seed data is loaded")
        void afterSeed() {
            LHMSystem system = TestData.quietSystem();
            assertTrue(InvariantChecker.violations(InvariantChecker.checkAll(system)).isEmpty());
        }

        @Test
        @DisplayName("every invariant holds after UC-01 runs for a simple, a complex, a new and a cancelled course")
        void afterUseCase() {
            LHMSystem system = TestData.quietSystem();
            system.processNewAppointment(TestData.sarahOnline());
            system.processNewAppointment(TestData.jamesComplexWalkIn());
            system.processNewAppointment(TestData.amiraNewWithConsent());
            system.cancelTreatmentCourse(system.getCourses().get(0).getCourseId());

            List<OclResult> results = InvariantChecker.checkAll(system);
            assertTrue(InvariantChecker.violations(results).isEmpty(), () -> results.toString());
        }

        @Test
        @DisplayName("all 15 invariants are actually evaluated (coverage of the catalogue)")
        void allEvaluated() {
            LHMSystem system = TestData.quietSystem();
            system.processNewAppointment(TestData.sarahOnline());
            Set<OclConstraint> evaluated = InvariantChecker.checkAll(system).stream()
                    .map(OclResult::constraint).collect(Collectors.toSet());
            Set<OclConstraint> invariants = Arrays.stream(OclConstraint.values())
                    .filter(c -> c.kind() == OclKind.INVARIANT).collect(Collectors.toSet());
            assertEquals(invariants, evaluated);
        }
    }

    @Nested
    @DisplayName("violate: the checker reports broken invariants")
    class Violations {

        @Test
        @DisplayName("INV-02 UniquePatientNo: two patients with the same number")
        void duplicatePatientNo() {
            Patient a = TestData.patient("P001");
            Patient b = new Patient("P001", "Someone Else", LocalDate.of(1970, 1, 1), null, null, false);
            assertFalse(InvariantChecker.uniquePatientNo(a, List.of(a, b)));
            assertTrue(InvariantChecker.uniquePatientNo(a, List.of(a)));
        }

        @Test
        @DisplayName("INV-10 InOneCourseOnly: one appointment shared by two courses")
        void sharedAppointment() {
            Patient p = TestData.patient("P1");
            OnlineAppointment shared = TestData.online("A1");
            TreatmentCourse c1 = new TreatmentCourse("TC1", p, shared, false);
            TreatmentCourse c2 = new TreatmentCourse("TC2", p, shared, false);
            assertFalse(InvariantChecker.inOneCourseOnly(shared, List.of(c1, c2)));
            assertTrue(InvariantChecker.inOneCourseOnly(shared, List.of(c1)));
        }

        @Test
        @DisplayName("INV-12 NoDoubleBooking: one practitioner on two active courses at the same time")
        void doubleBooked() {
            Practitioner dr = TestData.consultant("C1");
            TreatmentCourse c1 = new TreatmentCourse("TC1", TestData.patient("P1"), TestData.online("A1"), false);
            TreatmentCourse c2 = new TreatmentCourse("TC2", TestData.patient("P2"), TestData.online("A2"), false);
            c1.setPrimaryPractitioner(dr);   // bookSlot() is skipped on purpose, as a bug would
            c2.setPrimaryPractitioner(dr);
            c1.start();
            c2.start();
            assertFalse(InvariantChecker.noDoubleBooking(dr, List.of(c1, c2)));
        }

        @Test
        @DisplayName("INV-12 holds again when one of the two courses is cancelled")
        void cancelledCourseDoesNotCount() {
            Practitioner dr = TestData.consultant("C1");
            TreatmentCourse c1 = new TreatmentCourse("TC1", TestData.patient("P1"), TestData.online("A1"), false);
            TreatmentCourse c2 = new TreatmentCourse("TC2", TestData.patient("P2"), TestData.online("A2"), false);
            c1.setPrimaryPractitioner(dr);
            c2.setPrimaryPractitioner(dr);
            c1.start();
            c2.start();
            c2.cancel();
            assertTrue(InvariantChecker.noDoubleBooking(dr, List.of(c1, c2)));
        }

        @Test
        @DisplayName("INV-04 OwnsItsCourses holds for linked courses (the wrong link is refused by PRE-03)")
        void ownsCourses() {
            Patient p = TestData.patient("P1");
            TestData.course("TC1", p, false);
            assertTrue(InvariantChecker.ownsItsCourses(p));
        }

        @Test
        @DisplayName("INV-11 ConfirmedHasReference: a faulty online confirm without a booking reference")
        void confirmedWithoutReference() {
            OnlineAppointment faulty = new OnlineAppointment("A-BUG", TestData.SLOT) {
                @Override
                public String confirm() {
                    checkNotCancelled();
                    setStatus(AppointmentStatus.CONFIRMED);
                    return confirmed("Confirmed without a reference");
                }
            };
            faulty.confirm();
            assertFalse(InvariantChecker.confirmedHasReference(faulty));

            OnlineAppointment correct = TestData.online("A2");
            correct.confirm();
            assertTrue(InvariantChecker.confirmedHasReference(correct));
        }

        @Test
        @DisplayName("INV-06, INV-07, INV-08, INV-09 hold on every reachable course state")
        void courseInvariants() {
            TreatmentCourse c = TestData.course("TC1", TestData.patient("P1"), true);
            assertAllHold(InvariantChecker.checkCourse(c));                 // PENDING, no primary
            c.setPrimaryPractitioner(TestData.consultant("C1"));
            c.addAdditionalPractitioner(TestData.surgeon("S1"));
            c.start();
            assertAllHold(InvariantChecker.checkCourse(c));                 // ACTIVE, primary + extra
            c.cancel();
            assertAllHold(InvariantChecker.checkCourse(c));                 // CANCELLED
        }

        @Test
        @DisplayName("INV-13, INV-14, INV-15 hold on a history with records and flags")
        void historyInvariants() {
            MedicalHistory h = new MedicalHistory("H-P1");
            h.addRecord(new MedicalRecord("R1", LocalDate.of(2018, 7, 19), "Allergy", "Penicillin", "LHM"));
            h.addRecord(new MedicalRecord("R1", LocalDate.of(2019, 1, 1), "Allergy", "Duplicate id", "LHM"));
            h.addFlag(new ClinicalFlag("F1", FlagType.ALLERGY, "Penicillin", "HIGH", "R1"));
            assertAllHold(InvariantChecker.checkHistory(h));
        }

        @Test
        @DisplayName("INV-01 ValidPerson evaluates to true for seeded people")
        void validPerson() {
            assertTrue(InvariantChecker.validPerson(TestData.patient("P1")));
            assertTrue(InvariantChecker.validPerson(TestData.surgeon("S1")));
        }

        private void assertAllHold(List<OclResult> results) {
            assertTrue(InvariantChecker.violations(results).isEmpty(), () -> results.toString());
        }
    }
}
