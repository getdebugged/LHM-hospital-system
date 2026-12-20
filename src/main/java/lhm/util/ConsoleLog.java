package lhm.util;

/**
 * Small helper that prints the progress of the use case in a consistent
 * format, so each console line can be traced back to a step of the
 * UC-01 scenario or to one of its alternative flows.
 */
public final class ConsoleLog {

    private static boolean enabled = true;

    private ConsoleLog() {
        // utility class, no instances
    }

    /** Turns logging on or off (unit tests switch it off). */
    public static void setEnabled(boolean on) {
        enabled = on;
    }

    /** Logs a numbered step of the main success scenario. */
    public static void step(int number, String text) {
        print(String.format("  [Step %d] %s", number, text));
    }

    /** Logs an alternative or exception flow, e.g. flow "A1". */
    public static void flow(String flow, String text) {
        print(String.format("    [Flow %s] %s", flow, text));
    }

    /** Logs a detail under the current step. */
    public static void info(String text) {
        print("      - " + text);
    }

    /** Logs a warning under the current step. */
    public static void warn(String text) {
        print("      ! " + text);
    }

    private static void print(String text) {
        if (enabled) {
            System.out.println(text);
        }
    }
}
