package lhm.service;

import lhm.model.FlagType;
import lhm.model.Patient;
import lhm.model.Practitioner;
import lhm.report.AllergySummaryReport;
import lhm.report.FullHistoryReport;
import lhm.report.HistoryReport;
import lhm.report.ReportOutput;
import lhm.report.ReportType;
import lhm.util.IdGenerator;

import java.util.List;
import java.util.Objects;

/**
 * Implementation of {@link IReportService}. It is the only place that chooses
 * a concrete report class; callers work with the abstract {@link HistoryReport}.
 */
public class ReportService implements IReportService {

    private final IdGenerator ids;

    public ReportService(IdGenerator ids) {
        this.ids = Objects.requireNonNull(ids);
    }

    @Override
    public HistoryReport printHistory(ReportType type, Patient patient, Practitioner practitioner,
                                      ReportOutput output) {
        HistoryReport report = switch (type) {
            case FULL_HISTORY -> new FullHistoryReport(ids.next("R"), patient, practitioner, output, true);
            case ALLERGY_SUMMARY -> new AllergySummaryReport(ids.next("R"), patient, practitioner, output,
                    List.of(FlagType.ALLERGY, FlagType.CONDITION));
        };
        report.generate();
        report.print();
        return report;
    }
}
