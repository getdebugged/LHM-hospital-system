package lhm.service;

import lhm.model.Patient;
import lhm.model.Practitioner;
import lhm.report.HistoryReport;
import lhm.report.ReportOutput;
import lhm.report.ReportType;

/**
 * Provided interface of the ReportService component.
 * Covers scenario step 9 (Print Medical History).
 */
public interface IReportService {

    /**
     * Creates a report of the requested type, generates it and prints it
     * through the given output.
     *
     * @return the printed report
     */
    HistoryReport printHistory(ReportType type, Patient patient, Practitioner practitioner,
                               ReportOutput output);
}
