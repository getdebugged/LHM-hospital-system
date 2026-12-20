package lhm.report;

/**
 * Bridge pattern - <b>Implementor</b>.
 * <p>
 * Low-level operations for delivering a finished report. Implementations know
 * how to write text to a device or file but know nothing about medical records.
 */
public interface ReportOutput {

    /**
     * Writes the finished report.
     *
     * @param content the complete report text
     */
    void write(String content);

    /** @return {@code true} if the output device or file is ready to receive a report */
    boolean isReady();

    /** @return a short description of where the report goes, for logs */
    String describe();
}
