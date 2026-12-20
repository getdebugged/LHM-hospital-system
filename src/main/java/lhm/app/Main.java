package lhm.app;

import lhm.data.SampleData;
import lhm.model.AppointmentChannel;
import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;
import lhm.report.PdfFileOutput;
import lhm.report.ReportType;
import lhm.system.AppointmentOutcome;
import lhm.system.AppointmentRequest;
import lhm.system.ILHMSystem;
import lhm.system.LHMSystem;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Scanner;
import java.util.stream.Collectors;

/**
 * Console front end for the LHM Practice Management System.
 * <p>
 * Each menu option runs UC-01 "Process Appointment and Review Medical Record"
 * for one scenario from the Assignment 1 use case description, on a freshly
 * seeded system so the scenarios do not affect each other.
 * <p>
 * Run with {@code --all} to run every scenario without the menu, or with
 * {@code --ocl} to run the Task 2 OCL demonstration ({@link OclDemo}).
 */
public final class Main {

    /** A named demo scenario. */
    private record Scenario(String title, Runnable action) {
    }

    private static final List<Scenario> SCENARIOS = List.of(
            new Scenario("Main success scenario - existing client, online booking", Main::mainScenario),
            new Scenario("Flows A + C - new client, records imported from partner hospital",
                    Main::newClientWithExternalRecords),
            new Scenario("Flow B - genuinely first-time client, no history anywhere", Main::firstTimeClient),
            new Scenario("Flows C + E - complex treatment, allergies flagged, Bridge to PDF",
                    Main::complexTreatmentWithBridge),
            new Scenario("Flow D (D1, D2) - no practitioner free, client accepts another slot",
                    () -> noPractitionerAvailable(true)),
            new Scenario("Flow D (D3) - no practitioner free, client declines (failure)",
                    () -> noPractitionerAvailable(false)),
            new Scenario("Flow A6 - new client does not consent to import", Main::noConsent),
            new Scenario("Exception flow F - legacy archive unavailable, retried 3 times",
                    Main::externalSourceDown));

    private Main() {
    }

    /**
     * Program entry point.
     *
     * @param args {@code --all} runs every scenario, {@code --ocl} runs the OCL demo;
     *             no arguments shows the menu
     */
    public static void main(String[] args) {
        banner();
        if (args.length > 0 && args[0].equals("--all")) {
            for (int i = 0; i < SCENARIOS.size(); i++) {
                run(i);
            }
            return;
        }
        if (args.length > 0 && args[0].equals("--ocl")) {
            OclDemo.printCatalogue();
            OclDemo.run();
            return;
        }
        menu();
    }

    private static void menu() {
        Scanner in = new Scanner(System.in);
        while (true) {
            System.out.println();
            System.out.println("Choose a scenario for UC-01:");
            for (int i = 0; i < SCENARIOS.size(); i++) {
                System.out.printf("  %d. %s%n", i + 1, SCENARIOS.get(i).title());
            }
            System.out.println("  9. Run all scenarios");
            System.out.println(" 10. Task 2 - OCL demo: check every constraint (valid and invalid calls)");
            System.out.println(" 11. Task 2 - print the business rules and OCL statements");
            System.out.println("  0. Exit");
            System.out.print("> ");
            if (!in.hasNextLine()) {
                return;
            }
            String choice = in.nextLine().trim();
            try {
                int n = Integer.parseInt(choice);
                if (n == 0) {
                    System.out.println("Goodbye.");
                    return;
                } else if (n == 9) {
                    for (int i = 0; i < SCENARIOS.size(); i++) {
                        run(i);
                    }
                } else if (n == 10) {
                    OclDemo.run();
                } else if (n == 11) {
                    OclDemo.printCatalogue();
                } else if (n >= 1 && n <= SCENARIOS.size()) {
                    run(n - 1);
                } else {
                    System.out.println("Please enter a number from the menu.");
                }
            } catch (NumberFormatException e) {
                System.out.println("Please enter a number from the menu.");
            }
        }
    }

    private static void run(int index) {
        Scenario s = SCENARIOS.get(index);
        System.out.println();
        System.out.println("#".repeat(80));
        System.out.printf("# Scenario %d: %s%n", index + 1, s.title());
        System.out.println("#".repeat(80));
        try {
            s.action().run();
        } catch (RuntimeException e) {
            System.out.println("  ERROR: " + e.getMessage());
        }
    }

    // ----------------------------------------------------------------- scenarios

    /** Main success scenario: existing client, local history, nothing to flag. */
    private static void mainScenario() {
        ILHMSystem system = SampleData.createSystem();
        AppointmentRequest request = AppointmentRequest.builder()
                .patient("Sarah Ahmed", LocalDate.of(1988, 3, 14))
                .patientId(SampleData.SARAH_ID)
                .channel(AppointmentChannel.ONLINE)
                .at(SampleData.REQUESTED_SLOT)
                .build();
        summary(system.processNewAppointment(request));
    }

    /** Alternative flows A and C: new to LHM, records held at the partner hospital. */
    private static void newClientWithExternalRecords() {
        ILHMSystem system = SampleData.createSystem();
        AppointmentRequest request = AppointmentRequest.builder()
                .patient("Amira Hassan", LocalDate.of(1995, 7, 21))
                .contact("07700 900103")
                .nhsNumber(SampleData.AMIRA_NHS)
                .importConsent(true)
                .channel(AppointmentChannel.WALK_IN)
                .at(SampleData.REQUESTED_SLOT)
                .build();
        summary(system.processNewAppointment(request));
    }

    /** Alternative flow B: first-time client with no records anywhere. */
    private static void firstTimeClient() {
        ILHMSystem system = SampleData.createSystem();
        AppointmentRequest request = AppointmentRequest.builder()
                .patient("Tom Clarke", LocalDate.of(2001, 2, 9))
                .contact("07700 900104")
                .nhsNumber(SampleData.TOM_NHS)
                .importConsent(true)
                .channel(AppointmentChannel.ONLINE)
                .at(SampleData.REQUESTED_SLOT)
                .build();
        summary(system.processNewAppointment(request));
    }

    /**
     * Alternative flows C and E, plus the Bridge pattern: after the full history is
     * printed, the same system produces an allergy summary as a PDF file.
     */
    private static void complexTreatmentWithBridge() {
        ILHMSystem system = SampleData.createSystem();
        AppointmentRequest request = AppointmentRequest.builder()
                .patient("James Wilson", LocalDate.of(1957, 11, 2))
                .patientId(SampleData.JAMES_ID)
                .channel(AppointmentChannel.WALK_IN)
                .at(SampleData.REQUESTED_SLOT)
                .complex(true)
                .build();
        AppointmentOutcome outcome = system.processNewAppointment(request);
        summary(outcome);

        System.out.println();
        System.out.println("  Bridge pattern: same history, different report (AllergySummaryReport)"
                + " and different output (PdfFileOutput)");
        Path pdf = Path.of("output", "allergy-summary-" + SampleData.JAMES_ID + ".pdf");
        system.printMedicalHistory(SampleData.JAMES_ID,
                outcome.course().getPrimaryPractitioner().getStaffId(),
                ReportType.ALLERGY_SUMMARY, new PdfFileOutput(pdf));
    }

    /** Alternative flow D: every practitioner is already booked at the requested time. */
    private static void noPractitionerAvailable(boolean clientAccepts) {
        ILHMSystem system = SampleData.createSystem();
        for (Practitioner p : system.getPractitioners()) {
            p.bookSlot(SampleData.REQUESTED_SLOT);
        }
        System.out.println("  (setup: all " + system.getPractitioners().size()
                + " practitioners are already booked at " + SampleData.REQUESTED_SLOT + ")");
        AppointmentRequest request = AppointmentRequest.builder()
                .patient("Sarah Ahmed", LocalDate.of(1988, 3, 14))
                .patientId(SampleData.SARAH_ID)
                .channel(AppointmentChannel.ONLINE)
                .at(SampleData.REQUESTED_SLOT)
                .acceptsAlternativeSlot(clientAccepts)
                .build();
        summary(system.processNewAppointment(request));
    }

    /** Alternative flow A6: no local history and the client does not consent. */
    private static void noConsent() {
        ILHMSystem system = SampleData.createSystem();
        AppointmentRequest request = AppointmentRequest.builder()
                .patient("Grace Owusu", LocalDate.of(1972, 12, 30))
                .contact("07700 900105")
                .nhsNumber(SampleData.GRACE_NHS)
                .importConsent(false)
                .channel(AppointmentChannel.WALK_IN)
                .at(SampleData.REQUESTED_SLOT)
                .build();
        summary(system.processNewAppointment(request));
    }

    /** Exception flow F: the legacy archive does not respond. */
    private static void externalSourceDown() {
        ILHMSystem system = SampleData.createSystem(false);
        AppointmentRequest request = AppointmentRequest.builder()
                .patient("Grace Owusu", LocalDate.of(1972, 12, 30))
                .contact("07700 900105")
                .nhsNumber(SampleData.GRACE_NHS)
                .importConsent(true)
                .channel(AppointmentChannel.ONLINE)
                .at(SampleData.REQUESTED_SLOT)
                .build();
        summary(system.processNewAppointment(request));
    }

    // ----------------------------------------------------------------- output helpers

    private static void banner() {
        System.out.println("=".repeat(80));
        System.out.println("  LH Medical (LHM) Practice Management System");
        System.out.println("  UC-01 Process Appointment and Review Medical Record - console demo");
        System.out.println("=".repeat(80));
    }

    private static void summary(AppointmentOutcome outcome) {
        TreatmentCourse course = outcome.course();
        System.out.println("  " + "-".repeat(76));
        System.out.println("  RESULT     : " + (outcome.successful() ? "SUCCESS" : "FAILURE") + " - "
                + outcome.message());
        System.out.println("  Patient    : " + outcome.patient());
        System.out.println("  Course     : " + course);
        System.out.println("  Appointment: " + course.getFirstAppointment());
        if (course.getPrimaryPractitioner() != null) {
            System.out.println("  Primary    : " + course.getPrimaryPractitioner());
        }
        if (!course.getAdditionalPractitioners().isEmpty()) {
            System.out.println("  Additional : " + course.getAdditionalPractitioners().stream()
                    .map(Practitioner::toString).collect(Collectors.joining(", ")));
        }
        System.out.println("  History    : " + outcome.patient().getMedicalHistory());
    }
}
