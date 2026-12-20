package lhm.report;

import lhm.model.MedicalHistory;
import lhm.model.Patient;
import lhm.model.Practitioner;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Bridge pattern - <b>Abstraction</b>.
 * <p>
 * Decides <i>what</i> a report about a medical history contains. <i>How</i> it is
 * delivered is delegated to a {@link ReportOutput}; the {@code output}
 * field is the bridge between the two hierarchies. Subclasses implement
 * {@link #generate()} (template: {@link #print()} always generates first if needed,
 * then hands the text to the output).
 */
public abstract class HistoryReport {

    /** Width of the text report, chosen to fit an A4 page in Courier 9pt. */
    protected static final int WIDTH = 78;

    private final String reportId;
    private final LocalDate generatedDate;
    private final Patient patient;
    private final Practitioner practitioner;
    private String content;
    private ReportOutput output;

    /**
     * @param reportId     unique id of the report
     * @param patient      the client whose history is summarised
     * @param practitioner the practitioner who receives the report
     * @param output       where the report will be delivered (the bridge)
     */
    protected HistoryReport(String reportId, Patient patient, Practitioner practitioner,
                            ReportOutput output) {
        this.reportId = Objects.requireNonNull(reportId);
        this.patient = Objects.requireNonNull(patient);
        this.practitioner = Objects.requireNonNull(practitioner);
        this.output = Objects.requireNonNull(output);
        this.generatedDate = LocalDate.now();
    }

    /** Builds the report text. Each refined abstraction decides what to include. */
    public abstract void generate();

    /** @return the report title shown in the header */
    protected abstract String getTitle();

    /**
     * Prints the report through the current output. The report does no
     * formatting for the device itself: it only calls {@code output.write()}.
     *
     * @throws IllegalStateException if the output is not ready
     */
    public void print() {
        if (content == null) {
            generate();
        }
        if (!output.isReady()) {
            throw new IllegalStateException("Report output not ready: " + output.describe());
        }
        output.write(content);
    }

    /** Changes the output at run time, e.g. from printer to PDF. */
    public void setOutput(ReportOutput output) {
        this.output = Objects.requireNonNull(output);
    }

    /** Stores the generated text; used by subclasses in {@link #generate()}. */
    protected void setContent(String content) {
        this.content = content;
    }

    /** Common header used by every report type, so all reports look consistent. */
    protected String header() {
        MedicalHistory history = getHistory();
        return line('=') + "\n"
                + center("LH MEDICAL - " + getTitle()) + "\n"
                + line('=') + "\n"
                + String.format("Report   : %-20s Generated: %s%n", reportId, generatedDate)
                + String.format("Patient  : %-20s Patient no: %s%n", patient.getName(), patient.getPatientNo())
                + String.format("Born     : %-20s History status: %s%n", patient.getDateOfBirth(), history.getStatus())
                + String.format("For      : %s (%s)%n", practitioner.getName(), practitioner.getRole())
                + line('-') + "\n";
    }

    protected static String line(char c) {
        return String.valueOf(c).repeat(WIDTH);
    }

    private static String center(String text) {
        int pad = Math.max(0, (WIDTH - text.length()) / 2);
        return " ".repeat(pad) + text;
    }

    public String getReportId() {
        return reportId;
    }

    public LocalDate getGeneratedDate() {
        return generatedDate;
    }

    public Patient getPatient() {
        return patient;
    }

    public Practitioner getPractitioner() {
        return practitioner;
    }

    /** @return the history this report summarises ("summarises" association) */
    public MedicalHistory getHistory() {
        return patient.getMedicalHistory();
    }

    public String getContent() {
        return content;
    }

    public ReportOutput getOutput() {
        return output;
    }
}
