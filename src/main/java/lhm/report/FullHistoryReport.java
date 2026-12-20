package lhm.report;

import lhm.model.ClinicalFlag;
import lhm.model.HistoryStatus;
import lhm.model.MedicalHistory;
import lhm.model.MedicalRecord;
import lhm.model.Patient;
import lhm.model.Practitioner;

import java.util.List;
import java.util.Map;

/**
 * Bridge pattern - <b>RefinedAbstraction</b>.
 * <p>
 * The full printed history for the practitioner (scenario step 9): every record
 * grouped by treatment category and, inside each category, by year, with the
 * allergies and conditions highlighted at the top (alternative flow C).
 */
public class FullHistoryReport extends HistoryReport {

    private final boolean groupedByCategory;

    public FullHistoryReport(String reportId, Patient patient, Practitioner practitioner,
                             ReportOutput output, boolean groupedByCategory) {
        super(reportId, patient, practitioner, output);
        this.groupedByCategory = groupedByCategory;
    }

    @Override
    protected String getTitle() {
        return "FULL MEDICAL HISTORY";
    }

    @Override
    public void generate() {
        MedicalHistory history = getHistory();
        StringBuilder text = new StringBuilder(header());

        text.append(flagSection(history.getFlags()));
        text.append(line('-')).append('\n');

        if (history.isEmpty()) {
            text.append(emptyHistoryMessage(history.getStatus())).append('\n');
        } else if (groupedByCategory) {
            for (Map.Entry<String, List<MedicalRecord>> group : history.groupByCategory().entrySet()) {
                text.append(group.getKey().toUpperCase()).append('\n');
                Integer currentYear = null;
                for (MedicalRecord r : group.getValue()) {
                    if (currentYear == null || r.getDate().getYear() != currentYear) {
                        currentYear = r.getDate().getYear();
                        text.append("  ").append(currentYear).append('\n');
                    }
                    text.append("    - ").append(r.getSummary()).append('\n');
                }
            }
        } else {
            for (Map.Entry<Integer, List<MedicalRecord>> year : history.groupByTimeInterval().entrySet()) {
                text.append(year.getKey()).append('\n');
                year.getValue().forEach(r -> text.append("    - ").append(r.getCategory()).append(": ")
                        .append(r.getSummary()).append('\n'));
            }
        }
        if (history.getStatus() == HistoryStatus.INCOMPLETE_PENDING) {
            text.append("WARNING: incomplete - external records pending.\n");
        }
        text.append(line('=')).append('\n');
        text.append("Records: ").append(history.getRecords().size())
                .append("   Sources: ").append(history.countBySource()).append('\n');
        setContent(text.toString());
    }

    private static String flagSection(List<ClinicalFlag> flags) {
        if (flags.isEmpty()) {
            return "ALERTS: none recorded\n";
        }
        StringBuilder s = new StringBuilder("ALERTS (" + flags.size() + "):\n");
        flags.forEach(f -> s.append("  ").append(f.getSummary()).append('\n'));
        return s.toString();
    }

    private static String emptyHistoryMessage(HistoryStatus status) {
        switch (status) {
            case EXTERNAL_NOT_IMPORTED:
                return "No local history. External records NOT imported (no client consent).";
            case INCOMPLETE_PENDING:
                return "No local history. External records could not be retrieved.";
            default:
                return "No previous history.";
        }
    }

    public boolean isGroupedByCategory() {
        return groupedByCategory;
    }
}
