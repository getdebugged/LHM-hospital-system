package lhm.report;

import java.io.PrintStream;
import java.util.Objects;

/**
 * Bridge pattern - <b>ConcreteImplementor</b>.
 * <p>
 * Sends the report to the practitioner's printer. The printer is simulated by
 * a {@link PrintStream} (the console by default), so the printout appears in
 * the program output.
 */
public class PrinterOutput implements ReportOutput {

    private final String printerName;
    private final PrintStream device;

    /** Creates a printer that prints to the console. */
    public PrinterOutput(String printerName) {
        this(printerName, System.out);
    }

    /** Creates a printer that prints to the given stream (useful in tests). */
    public PrinterOutput(String printerName, PrintStream device) {
        this.printerName = Objects.requireNonNull(printerName);
        this.device = Objects.requireNonNull(device);
    }

    @Override
    public void write(String content) {
        device.println("      ---------------- printer: " + printerName + " ----------------");
        content.lines().forEach(line -> device.println("      | " + line));
        device.println("      ------------------------------------------------------------");
    }

    @Override
    public boolean isReady() {
        return true;
    }

    @Override
    public String describe() {
        return "printer '" + printerName + "'";
    }
}
