package lhm.external;

import lhm.exception.ExternalSourceUnavailableException;
import lhm.model.MedicalRecord;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Adapter that lets the system read the {@link LegacyPatientArchive} through
 * the {@link ExternalRecordSource} interface. It converts the archive's
 * text rows into {@link MedicalRecord} objects.
 */
public class LegacySystemAdapter implements ExternalRecordSource {

    private static final String SOURCE_NAME = "LHM Legacy Archive";

    private final LegacyPatientArchive archive;
    private final String connection;
    private final int maxRetries;
    private boolean connected;

    /**
     * @param archive    the legacy system being adapted
     * @param connection connection string for the archive
     */
    public LegacySystemAdapter(LegacyPatientArchive archive, String connection) {
        this.archive = Objects.requireNonNull(archive);
        this.connection = connection;
        this.maxRetries = 3;
    }

    @Override
    public String getSourceName() {
        return SOURCE_NAME;
    }

    /** Each call is one connection attempt to the legacy archive. */
    @Override
    public boolean isAvailable() {
        if (!connected) {
            connected = archive.connect(connection);
        }
        return connected;
    }

    @Override
    public List<MedicalRecord> fetchRecords(String patientId) {
        if (!connected) {
            throw new ExternalSourceUnavailableException(SOURCE_NAME);
        }
        List<MedicalRecord> result = new ArrayList<>();
        String[] rows = archive.lookup(patientId);
        for (int i = 0; i < rows.length; i++) {
            result.add(toRecord(patientId, i + 1, rows[i]));
        }
        return result;
    }

    /** Converts one legacy row ("date|category|description") into a record. */
    private MedicalRecord toRecord(String patientId, int index, String row) {
        String[] parts = row.split("\\|", 3);
        if (parts.length != 3) {
            throw new IllegalArgumentException("Malformed legacy row: " + row);
        }
        return new MedicalRecord("LEG-" + patientId + "-" + index, LocalDate.parse(parts[0].trim()),
                parts[1].trim(), parts[2].trim(), SOURCE_NAME);
    }

    @Override
    public int getMaxRetries() {
        return maxRetries;
    }
}
