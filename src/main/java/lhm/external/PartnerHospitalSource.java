package lhm.external;

import lhm.exception.ExternalSourceUnavailableException;
import lhm.model.MedicalRecord;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Retrieves records from a partner hospital through its web service.
 * <p>
 * The web service is simulated by an in-memory map so the program can run
 * without a network. {@link #setOnline(boolean)} lets the demo and later the
 * unit tests switch the hospital off to exercise exception flow F.
 */
public class PartnerHospitalSource implements ExternalRecordSource {

    private final String hospitalName;
    private final Map<String, List<MedicalRecord>> recordsByPatient = new HashMap<>();
    private boolean online = true;

    public PartnerHospitalSource(String hospitalName) {
        this.hospitalName = Objects.requireNonNull(hospitalName);
    }

    /** Seeds the simulated hospital with a record for a client. */
    public void addRecord(String patientId, MedicalRecord record) {
        recordsByPatient.computeIfAbsent(patientId, k -> new ArrayList<>()).add(record);
    }

    public void setOnline(boolean online) {
        this.online = online;
    }

    @Override
    public String getSourceName() {
        return hospitalName;
    }

    @Override
    public boolean isAvailable() {
        return online;
    }

    @Override
    public List<MedicalRecord> fetchRecords(String patientId) {
        if (!online) {
            throw new ExternalSourceUnavailableException(hospitalName);
        }
        return List.copyOf(recordsByPatient.getOrDefault(patientId, List.of()));
    }
}
