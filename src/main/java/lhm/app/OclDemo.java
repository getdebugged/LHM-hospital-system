package lhm.app;

import lhm.data.SampleData;
import lhm.exception.OclViolationException;
import lhm.model.Appointment;
import lhm.model.AppointmentChannel;
import lhm.model.AppointmentStatus;
import lhm.model.ClinicalFlag;
import lhm.model.FlagType;
import lhm.model.HistoryStatus;
import lhm.model.MedicalRecord;
import lhm.model.OnlineAppointment;
import lhm.model.Patient;
import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;
import lhm.ocl.InvariantChecker;
import lhm.ocl.Ocl;
import lhm.ocl.OclConstraint;
import lhm.ocl.OclKind;
import lhm.ocl.OclResult;
import lhm.system.AppointmentRequest;
import lhm.system.LHMSystem;
import lhm.util.ConsoleLog;

import java.io.OutputStream;
import java.io.PrintStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Task 2 demonstration: shows every OCL constraint of UC-01 being checked by
 * the Java code.
 * <ol>
 *   <li>Part 1 runs UC-01 for two clients and evaluates all 15 invariants on
 *       every object in the system (they should all hold).</li>
 *   <li>Part 2 takes each operation contract in turn and makes one valid call
 *       (the pre- and postconditions hold) and one invalid call (the
 *       precondition is violated and the call is rejected).</li>
 *   <li>Part 3 plugs in two deliberately faulty classes to show that a
 *       postcondition and the invariant checker catch programming errors too.</li>
 * </ol>
 * Every expected outcome is counted, so the last line says whether the code
 * behaved exactly as the OCL specifies.
 */
public final class OclDemo {

    private static final LocalDateTime SLOT = SampleData.REQUESTED_SLOT;

    private static int expected;
    private static int matched;

    private OclDemo() {
    }

    /** Prints every business rule and its OCL statements, grouped by rule. */
    public static void printCatalogue() {
        System.out.println();
        System.out.println("  OCL constraints for UC-01 (" + OclConstraint.values().length + " statements)");
        System.out.println("  " + "=".repeat(76));
        for (OclConstraint c : OclConstraint.values()) {
            System.out.println();
            System.out.println("  " + c.id() + "  [" + c.rule() + "] " + c.description());
            for (String line : c.toOcl().split("\n")) {
                System.out.println("    " + line);
            }
        }
    }

    /** Runs the three parts of the demo. */
    public static void run() {
        expected = 0;
        matched = 0;
        part1Invariants();
        part2Contracts();
        part3FaultyCode();
        System.out.println();
        System.out.println("  " + "=".repeat(76));
        System.out.printf("  OCL demo finished: %d of %d checks behaved exactly as the OCL specifies%s%n",
                matched, expected, matched == expected ? " - ALL OK" : " - CHECK THE LINES MARKED UNEXPECTED");
    }

    // ======================================================================= part 1

    private static void part1Invariants() {
        heading("Part 1 - invariants after running UC-01 (INV-01 to INV-15)");
        LHMSystem system = seededSystemWithTwoCourses();
        List<OclResult> results = InvariantChecker.checkAll(system);

        // one line per invariant: how many objects it was evaluated on and whether it held for all
        Map<OclConstraint, int[]> summary = new LinkedHashMap<>();
        for (OclConstraint c : OclConstraint.values()) {
            if (c.kind() == OclKind.INVARIANT) {
                summary.put(c, new int[2]);
            }
        }
        for (OclResult r : results) {
            int[] counts = summary.get(r.constraint());
            counts[0]++;
            if (r.holds()) {
                counts[1]++;
            }
        }
        System.out.println("  Evaluated on " + system.getPatients().size() + " patients, "
                + system.getPractitioners().size() + " practitioners and " + system.getCourses().size()
                + " treatment courses:");
        summary.forEach((c, counts) -> {
            boolean allHold = counts[0] == counts[1];
            System.out.printf("     %-7s %-40s context %-18s %2d object(s)  %s%n", c.id(), c.constraintName(),
                    c.context(), counts[0], allHold ? "holds" : "VIOLATED");
            count(allHold);
        });
    }

    // ======================================================================= part 2

    private static void part2Contracts() {
        heading("Part 2 - pre- and postconditions: one valid call and one invalid call each");

        LHMSystem system = seededSystemWithTwoCourses();
        Patient sarah = system.getPatients().get(0);
        Patient james = system.getPatients().get(1);
        TreatmentCourse sarahCourse = sarah.getTreatmentCourses().get(0);   // simple, ACTIVE
        TreatmentCourse jamesCourse = james.getTreatmentCourses().get(0);   // complex, ACTIVE
        Practitioner c001 = practitioner(system, "C001");
        Practitioner s002 = practitioner(system, "S002");
        LocalDateTime later = SLOT.plusDays(1);

        contract(OclConstraint.REGISTER_PRE, OclConstraint.REGISTER_POST);
        pass("register new client Leo Grant",
                () -> system.registerNewPatient("Leo Grant", LocalDate.of(1990, 5, 1), "07700 900106"));
        fail("register Sarah Ahmed (1988-03-14) a second time", OclConstraint.REGISTER_PRE,
                () -> system.registerNewPatient("Sarah Ahmed", LocalDate.of(1988, 3, 14), "07700 900101"));

        contract(OclConstraint.CREATE_COURSE_PRE, OclConstraint.CREATE_COURSE_POST);
        Appointment fresh = system.requestAppointment(sarah.getPatientNo(), AppointmentChannel.ONLINE, later);
        TreatmentCourse[] newCourse = new TreatmentCourse[1];
        pass("start a course for Sarah with new appointment " + fresh.getAppointmentId(),
                () -> newCourse[0] = system.createTreatmentCourse(sarah.getPatientNo(), fresh.getAppointmentId()));
        fail("start a second course with the same appointment " + fresh.getAppointmentId(),
                OclConstraint.CREATE_COURSE_PRE,
                () -> system.createTreatmentCourse(sarah.getPatientNo(), fresh.getAppointmentId()));

        contract(OclConstraint.ADD_COURSE_PRE, OclConstraint.ADD_COURSE_POST);
        fail("link James's course " + jamesCourse.getCourseId() + " to Sarah", OclConstraint.ADD_COURSE_PRE,
                () -> sarah.addTreatmentCourse(jamesCourse));
        fail("link Sarah's course " + sarahCourse.getCourseId() + " to Sarah again", OclConstraint.ADD_COURSE_PRE,
                () -> sarah.addTreatmentCourse(sarahCourse));

        contract(OclConstraint.START_PRE, OclConstraint.START_POST);
        fail("start " + newCourse[0].getCourseId() + " before a practitioner is allocated",
                OclConstraint.START_PRE, () -> newCourse[0].start());

        contract(OclConstraint.ALLOCATE_PRE, OclConstraint.ALLOCATE_POST);
        pass("allocate a primary practitioner to " + newCourse[0].getCourseId(),
                () -> system.allocatePractitioner(newCourse[0].getCourseId()));
        fail("allocate a second primary practitioner to " + newCourse[0].getCourseId(),
                OclConstraint.ALLOCATE_PRE, () -> system.allocatePractitioner(newCourse[0].getCourseId()));

        contract(OclConstraint.SET_PRIMARY_PRE, OclConstraint.SET_PRIMARY_POST);
        pass("set the same primary practitioner again (no change)",
                () -> newCourse[0].setPrimaryPractitioner(newCourse[0].getPrimaryPractitioner()));
        fail("replace the primary practitioner of " + sarahCourse.getCourseId() + " with " + s002.getName(),
                OclConstraint.SET_PRIMARY_PRE, () -> sarahCourse.setPrimaryPractitioner(s002));

        contract(OclConstraint.START_PRE, OclConstraint.START_POST);
        pass("start " + newCourse[0].getCourseId() + " now that it has a primary practitioner",
                () -> newCourse[0].start());
        fail("start " + newCourse[0].getCourseId() + " a second time", OclConstraint.START_PRE,
                () -> newCourse[0].start());

        contract(OclConstraint.ADD_EXTRA_PRE, OclConstraint.ADD_EXTRA_POST);
        pass("add " + s002.getName() + " to complex course " + jamesCourse.getCourseId(),
                () -> jamesCourse.addAdditionalPractitioner(s002));
        fail("add " + s002.getName() + " to non-complex course " + sarahCourse.getCourseId(),
                OclConstraint.ADD_EXTRA_PRE, () -> sarahCourse.addAdditionalPractitioner(s002));
        fail("add " + s002.getName() + " to " + jamesCourse.getCourseId() + " twice",
                OclConstraint.ADD_EXTRA_PRE, () -> jamesCourse.addAdditionalPractitioner(s002));

        contract(OclConstraint.RESCHEDULE_PRE, OclConstraint.RESCHEDULE_POST);
        pass("move appointment " + fresh.getAppointmentId() + " one hour later",
                () -> fresh.reschedule(later.plusHours(1)));

        contract(OclConstraint.CONFIRM_PRE, OclConstraint.CONFIRM_POST);
        pass("confirm appointment " + fresh.getAppointmentId(), fresh::confirm);

        contract(OclConstraint.CANCEL_COURSE_POST);
        pass("cancel course " + newCourse[0].getCourseId() + " (alternative flow D3)",
                () -> system.cancelTreatmentCourse(newCourse[0].getCourseId()));
        check("INV-09 holds for the cancelled course",
                InvariantChecker.cancelledCourseCancelled(newCourse[0])
                        && fresh.getStatus() == AppointmentStatus.CANCELLED);

        contract(OclConstraint.RESCHEDULE_PRE);
        fail("move cancelled appointment " + fresh.getAppointmentId(), OclConstraint.RESCHEDULE_PRE,
                () -> fresh.reschedule(later.plusHours(2)));
        contract(OclConstraint.CONFIRM_PRE);
        fail("confirm cancelled appointment " + fresh.getAppointmentId(), OclConstraint.CONFIRM_PRE, fresh::confirm);

        contract(OclConstraint.BOOK_SLOT_PRE, OclConstraint.BOOK_SLOT_POST);
        pass("book " + c001.getName() + " at " + later.plusDays(1), () -> c001.bookSlot(later.plusDays(1)));
        fail("book " + c001.getName() + " at the same time again", OclConstraint.BOOK_SLOT_PRE,
                () -> c001.bookSlot(later.plusDays(1)));
        c001.setAvailable(false);
        fail("book " + c001.getName() + " while off duty", OclConstraint.BOOK_SLOT_PRE,
                () -> c001.bookSlot(later.plusDays(2)));
        c001.setAvailable(true);

        contract(OclConstraint.ADD_RECORD_POST);
        MedicalRecord newRecord = new MedicalRecord("R-105", LocalDate.of(2025, 2, 3), "Consultation",
                "Routine check-up", "LHM");
        pass("add new record R-105 to Sarah's history (result = true)",
                () -> check("addRecord returned true", sarah.getMedicalHistory().addRecord(newRecord)));
        pass("add record R-105 again (result = false, history unchanged)",
                () -> check("addRecord returned false", !sarah.getMedicalHistory().addRecord(newRecord)));

        contract(OclConstraint.ADD_FLAG_PRE, OclConstraint.ADD_FLAG_POST);
        pass("flag James's penicillin allergy from record R-202", () -> james.getMedicalHistory().addFlag(
                new ClinicalFlag("F-1", FlagType.ALLERGY, "Penicillin - anaphylaxis", "HIGH", "R-202")));
        fail("flag an allergy from record R-999, which is not in James's history", OclConstraint.ADD_FLAG_PRE,
                () -> james.getMedicalHistory().addFlag(
                        new ClinicalFlag("F-2", FlagType.ALLERGY, "Unknown", "HIGH", "R-999")));

        contract(OclConstraint.SET_STATUS_PRE, OclConstraint.SET_STATUS_POST);
        pass("mark Sarah's history COMPLETE", () -> sarah.getMedicalHistory().setStatus(HistoryStatus.COMPLETE));
        fail("mark Sarah's history EMPTY although it holds records", OclConstraint.SET_STATUS_PRE,
                () -> sarah.getMedicalHistory().setStatus(HistoryStatus.EMPTY));

        contract(OclConstraint.IMPORT_PRE, OclConstraint.IMPORT_POST);
        Patient amira = system.registerNewPatient("Amira Hassan", LocalDate.of(1995, 7, 21), "07700 900103",
                SampleData.AMIRA_NHS, true);
        Patient grace = system.registerNewPatient("Grace Owusu", LocalDate.of(1972, 12, 30), "07700 900105",
                SampleData.GRACE_NHS, false);
        pass("import records for Amira, who consented",
                () -> system.importExternalRecords(amira.getPatientNo()));
        fail("import records for Grace, who did not consent", OclConstraint.IMPORT_PRE,
                () -> system.importExternalRecords(grace.getPatientNo()));

        contract(OclConstraint.PERSON_VALID);
        fail("create a patient born in the future", OclConstraint.PERSON_VALID,
                () -> new Patient("P099", "Future Baby", LocalDate.now().plusYears(1), "07700 900199", null, false));
        fail("create a patient with a blank name", OclConstraint.PERSON_VALID,
                () -> new Patient("P098", "  ", LocalDate.of(2000, 1, 1), "07700 900198", null, false));

        System.out.println();
        List<OclResult> violations = InvariantChecker.violations(InvariantChecker.checkAll(system));
        check("after all the calls above, every invariant still holds on every object", violations.isEmpty());
        violations.forEach(v -> System.out.println("         " + v));
    }

    // ======================================================================= part 3

    /**
     * Shows that the checks also catch mistakes in the code itself, using two
     * deliberately faulty appointment classes written only for this demo.
     */
    private static void part3FaultyCode() {
        heading("Part 3 - the checks also catch programming errors");

        // A subclass whose confirm() forgets to change the status: POST-10 catches it.
        Appointment forgetsStatus = new Appointment("A-BUG1", SLOT) {
            @Override
            public String confirm() {
                checkNotCancelled();
                return confirmed("Confirmed (but the status was never changed)");
            }

            @Override
            public AppointmentChannel getChannel() {
                return AppointmentChannel.ONLINE;
            }
        };
        contract(OclConstraint.CONFIRM_POST);
        fail("faulty confirm() that does not set the status to CONFIRMED", OclConstraint.CONFIRM_POST,
                forgetsStatus::confirm);

        // An online appointment confirmed without a booking reference: INV-11 catches it.
        OnlineAppointment noReference = new OnlineAppointment("A-BUG2", SLOT) {
            @Override
            public String confirm() {
                checkNotCancelled();
                setStatus(AppointmentStatus.CONFIRMED);
                return confirmed("Confirmed (but no booking reference was issued)");
            }
        };
        noReference.confirm();
        System.out.println();
        System.out.println("  " + OclConstraint.ONLINE_CONFIRMED_HAS_REF.id() + " "
                + OclConstraint.ONLINE_CONFIRMED_HAS_REF.constraintName() + " evaluated by InvariantChecker:");
        boolean holds = InvariantChecker.confirmedHasReference(noReference);
        System.out.println("     faulty online confirm() without a booking reference -> "
                + (holds ? "holds  (UNEXPECTED)" : "VIOLATED, as expected"));
        count(!holds);
    }

    // ======================================================================= helpers

    /**
     * Seeds the sample data and runs UC-01 for Sarah (simple) and James (complex).
     * The console output of the use case itself (SMS and printouts) is hidden here,
     * because menu options 1 to 8 already show it.
     */
    private static LHMSystem seededSystemWithTwoCourses() {
        PrintStream console = System.out;
        ConsoleLog.setEnabled(false);
        System.setOut(new PrintStream(OutputStream.nullOutputStream()));
        LHMSystem system;
        try {
            system = SampleData.createSystem();   // the report printer is created here, so output is hidden first
            system.processNewAppointment(AppointmentRequest.builder()
                    .patient("Sarah Ahmed", LocalDate.of(1988, 3, 14)).patientId(SampleData.SARAH_ID)
                    .channel(AppointmentChannel.ONLINE).at(SLOT).build());
            system.processNewAppointment(AppointmentRequest.builder()
                    .patient("James Wilson", LocalDate.of(1957, 11, 2)).patientId(SampleData.JAMES_ID)
                    .channel(AppointmentChannel.WALK_IN).at(SLOT).complex(true).build());
        } finally {
            System.setOut(console);
            ConsoleLog.setEnabled(true);
        }
        System.out.println("  (setup: UC-01 run for Sarah Ahmed, simple course, and James Wilson, complex course)");
        return system;
    }

    private static Practitioner practitioner(LHMSystem system, String staffId) {
        return system.getPractitioners().stream().filter(p -> p.getStaffId().equals(staffId)).findFirst()
                .orElseThrow();
    }

    private static void heading(String title) {
        System.out.println();
        System.out.println("  " + "-".repeat(76));
        System.out.println("  " + title);
        System.out.println("  " + "-".repeat(76));
    }

    /** Prints the OCL of the contract about to be exercised. */
    private static void contract(OclConstraint... constraints) {
        System.out.println();
        System.out.println("  context " + constraints[0].context().replace("\n", "\n          "));
        for (OclConstraint c : constraints) {
            System.out.println("    " + c.kind().keyword() + " " + c.constraintName() + " (" + c.id() + "): "
                    + c.expression().replace("\n", "\n      "));
        }
    }

    /** A valid call: every OCL check made inside it is printed and must hold. */
    private static void pass(String what, Runnable action) {
        System.out.println("   > valid:   " + what);
        Ocl.setTrace(true);
        try {
            action.run();
            count(true);
        } catch (OclViolationException e) {
            System.out.println("     UNEXPECTED: " + e.getMessage());
            count(false);
        } finally {
            Ocl.setTrace(false);
        }
    }

    /** An invalid call: it must be rejected by exactly the expected constraint. */
    private static void fail(String what, OclConstraint expectedConstraint, Runnable action) {
        System.out.println("   > invalid: " + what);
        try {
            action.run();
            System.out.println("     UNEXPECTED: the call was accepted");
            count(false);
        } catch (OclViolationException e) {
            boolean right = e.getConstraint() == expectedConstraint;
            System.out.println("     rejected: " + e.getMessage() + (right ? "" : "  (UNEXPECTED constraint)"));
            count(right);
        }
    }

    private static void check(String what, boolean ok) {
        System.out.println("     " + (ok ? "ok" : "UNEXPECTED") + ": " + what);
        count(ok);
    }

    private static void count(boolean ok) {
        expected++;
        if (ok) {
            matched++;
        }
    }
}
