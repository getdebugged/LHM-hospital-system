package lhm.report;

import lhm.model.ClinicalFlag;
import lhm.model.FlagType;
import lhm.model.Patient;
import lhm.model.Practitioner;

import java.util.List;
import java.util.Objects;

/**
 * Bridge pattern - <b>RefinedAbstraction</b>.
 * <p>
 * A short report listing only the flagged allergies and/or conditions.
 * It shows that a new kind of report can be added without touching any
 * {@link ReportOutput} class.
 */
public class AllergySummaryReport extends HistoryReport {

    private final List<FlagType> flagTypes;

    /**
     * @param flagTypes which kinds of flag to include, e.g. only ALLERGY
     */
    public AllergySummaryReport(String reportId, Patient patient, Practitioner practitioner,
                                ReportOutput output, List<FlagType> flagTypes) {
        super(reportId, patient, practitioner, output);
        this.flagTypes = List.copyOf(Objects.requireNonNull(flagTypes));
    }

    @Override
    protected String getTitle() {
        return "ALLERGY AND CONDITION SUMMARY";
    }

    @Override
    public void generate() {
        StringBuilder text = new StringBuilder(header());
        for (FlagType type : flagTypes) {
            List<ClinicalFlag> flags = getHistory().getFlags(type);
            text.append(type).append(" (").append(flags.size()).append(")\n");
            if (flags.isEmpty()) {
                text.append("    none recorded\n");
            }
            flags.forEach(f -> text.append("    ").append(f.getSeverity()).append("  ")
                    .append(f.getDescription()).append("  (record ").append(f.getSourceRecordId()).append(")\n"));
        }
        text.append(line('=')).append('\n');
        setContent(text.toString());
    }

    public List<FlagType> getFlagTypes() {
        return flagTypes;
    }
}
