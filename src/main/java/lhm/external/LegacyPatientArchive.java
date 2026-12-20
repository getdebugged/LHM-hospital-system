package lhm.external;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Simulates LHM's old patient archive. Its interface is incompatible with
 * {@link ExternalRecordSource}: it needs an explicit connection and returns
 * records as pipe-separated text lines ("date|category|description").
 * {@link LegacySystemAdapter} converts between the two.
 */
public class LegacyPatientArchive {

    private final Map<String, List<String>> rows = new HashMap<>();
    private int failuresBeforeConnect;

    /**
     * @param failuresBeforeConnect how many connection attempts fail before one succeeds;
     *                              use a large number to simulate an archive that is down
     */
    public LegacyPatientArchive(int failuresBeforeConnect) {
        this.failuresBeforeConnect = failuresBeforeConnect;
    }

    /** Seeds a legacy row in the form "yyyy-mm-dd|category|description". */
    public void addRow(String reference, String row) {
        rows.computeIfAbsent(reference, k -> new ArrayList<>()).add(row);
    }

    /** @return {@code true} if a connection could be opened */
    public boolean connect(String connectionString) {
        if (failuresBeforeConnect > 0) {
            failuresBeforeConnect--;
            return false;
        }
        return true;
    }

    /** @return the raw rows for a reference number */
    public String[] lookup(String reference) {
        return rows.getOrDefault(reference, List.of()).toArray(new String[0]);
    }
}
