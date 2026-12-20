package lhm.data;

import lhm.external.LegacyPatientArchive;
import lhm.external.LegacySystemAdapter;
import lhm.external.PartnerHospitalSource;
import lhm.model.Consultant;
import lhm.model.MedicalRecord;
import lhm.model.Patient;
import lhm.model.Surgeon;
import lhm.system.LHMSystem;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Seed data used by the demo (and later by the tests). All names, phone
 * numbers and NHS numbers are invented; NHS numbers use the 999 range
 * reserved for testing.
 */
public final class SampleData {

    /** The date and time every demo client asks for: Monday 11 January 2027, 10:00. */
    public static final LocalDateTime REQUESTED_SLOT = LocalDateTime.of(2027, 1, 11, 10, 0);

    // ---- existing LHM patients
    public static final String SARAH_ID = "P001";
    public static final String JAMES_ID = "P002";

    // ---- clients not yet registered at LHM (used for the alternative flows)
    public static final String AMIRA_NHS = "999 000 0003";
    public static final String TOM_NHS = "999 000 0004";
    public static final String GRACE_NHS = "999 000 0005";

    public static final String PARTNER_HOSPITAL = "St Mary's Partner Hospital";

    private SampleData() {
    }

    /** @return a system with sample data where every external source works */
    public static LHMSystem createSystem() {
        return createSystem(true);
    }

    /**
     * Builds a fully seeded system.
     *
     * @param legacyArchiveOnline {@code false} simulates the legacy archive being down,
     *                            which triggers exception flow F
     * @return the seeded system
     */
    public static LHMSystem createSystem(boolean legacyArchiveOnline) {
        LHMSystem system = LHMSystem.withDefaultServices();
        addPractitioners(system);
        addPatients(system);
        system.addExternalSource(partnerHospital());
        system.addExternalSource(legacyArchive(legacyArchiveOnline));
        return system;
    }

    private static void addPractitioners(LHMSystem system) {
        system.addPractitioner(new Consultant("C001", "Dr Imran Khan", LocalDate.of(1975, 6, 2),
                "020 7946 0001", "General Medicine"));
        system.addPractitioner(new Consultant("C002", "Dr Priya Nair", LocalDate.of(1980, 9, 15),
                "020 7946 0002", "Cardiology"));
        system.addPractitioner(new Surgeon("S001", "Ms Laura Bennett", LocalDate.of(1978, 1, 27),
                "020 7946 0003", "Orthopaedic Surgery"));
        system.addPractitioner(new Surgeon("S002", "Mr Daniel Okafor", LocalDate.of(1983, 4, 8),
                "020 7946 0004", "General Surgery"));
    }

    private static void addPatients(LHMSystem system) {
        // Existing client with a clean history - main success scenario.
        Patient sarah = new Patient(SARAH_ID, "Sarah Ahmed", LocalDate.of(1988, 3, 14), "07700 900101",
                "999 000 0001", true);
        sarah.getMedicalHistory().addRecord(lhm("R-101", 2019, 5, 10, "Vaccination", "Influenza vaccine"));
        sarah.getMedicalHistory().addRecord(lhm("R-102", 2021, 9, 2, "Consultation", "Annual check-up - normal"));
        sarah.getMedicalHistory().addRecord(lhm("R-103", 2023, 1, 18, "Medicine",
                "Amoxicillin 500mg for chest infection"));
        sarah.getMedicalHistory().addRecord(lhm("R-104", 2024, 6, 11, "Consultation", "Follow-up - chest clear"));
        system.addPatient(sarah);

        // Existing client with allergies and long-term conditions - flows C and E.
        Patient james = new Patient(JAMES_ID, "James Wilson", LocalDate.of(1957, 11, 2), "07700 900102",
                "999 000 0002", true);
        james.getMedicalHistory().addRecord(lhm("R-201", 2015, 3, 4, MedicalRecord.CATEGORY_CONDITION,
                "Type 2 diabetes (diet controlled)"));
        james.getMedicalHistory().addRecord(lhm("R-202", 2018, 7, 19, MedicalRecord.CATEGORY_ALLERGY,
                "Penicillin - anaphylaxis"));
        james.getMedicalHistory().addRecord(lhm("R-203", 2020, 2, 12, "Operation", "Right knee arthroscopy"));
        james.getMedicalHistory().addRecord(lhm("R-204", 2022, 10, 5, MedicalRecord.CATEGORY_CONDITION,
                "Hypertension"));
        james.getMedicalHistory().addRecord(lhm("R-205", 2022, 10, 5, "Consultation",
                "Cardiology review - blood pressure monitored"));
        james.getMedicalHistory().addRecord(lhm("R-206", 2024, 4, 22, MedicalRecord.CATEGORY_ALLERGY,
                "Latex - skin rash"));
        system.addPatient(james);
    }

    /** Partner hospital that holds Amira Hassan's previous records (flow A). */
    private static PartnerHospitalSource partnerHospital() {
        PartnerHospitalSource stMarys = new PartnerHospitalSource(PARTNER_HOSPITAL);
        stMarys.addRecord(AMIRA_NHS, ext("SM-1", 2016, 8, 30, MedicalRecord.CATEGORY_CONDITION, "Mild asthma"));
        stMarys.addRecord(AMIRA_NHS, ext("SM-2", 2017, 2, 14, "Vaccination", "Hepatitis B course"));
        stMarys.addRecord(AMIRA_NHS, ext("SM-3", 2020, 11, 3, MedicalRecord.CATEGORY_ALLERGY,
                "Peanuts - severe, carries EpiPen"));
        stMarys.addRecord(AMIRA_NHS, ext("SM-4", 2022, 5, 17, "Consultation", "Asthma review - inhaler updated"));
        return stMarys;
    }

    /** Legacy archive that holds Grace Owusu's old records (flows A and F). */
    private static LegacySystemAdapter legacyArchive(boolean online) {
        LegacyPatientArchive archive = new LegacyPatientArchive(online ? 0 : Integer.MAX_VALUE);
        archive.addRow(GRACE_NHS, "2009-04-03|Operation|Appendectomy");
        archive.addRow(GRACE_NHS, "2013-08-21|Allergy|Ibuprofen - wheezing");
        return new LegacySystemAdapter(archive, "jdbc:legacy://lhm-archive/patients");
    }

    private static MedicalRecord lhm(String id, int y, int m, int d, String category, String text) {
        return new MedicalRecord(id, LocalDate.of(y, m, d), category, text, "LHM");
    }

    private static MedicalRecord ext(String id, int y, int m, int d, String category, String text) {
        return new MedicalRecord(id, LocalDate.of(y, m, d), category, text, PARTNER_HOSPITAL);
    }
}
