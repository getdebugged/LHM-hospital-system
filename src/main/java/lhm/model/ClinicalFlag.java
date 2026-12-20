package lhm.model;

import java.util.Objects;

/**
 * An allergy or previous condition found when a history is analysed.
 * Flags are highlighted on the printed report (alternative flow C).
 */
public final class ClinicalFlag {

    private final String flagId;
    private final FlagType type;
    private final String description;
    private final String severity;
    private final String sourceRecordId;

    /**
     * @param flagId         unique id of the flag
     * @param type           ALLERGY or CONDITION
     * @param description    what was found
     * @param severity       "HIGH" or "MODERATE"
     * @param sourceRecordId the record the flag was raised from
     */
    public ClinicalFlag(String flagId, FlagType type, String description, String severity,
                        String sourceRecordId) {
        this.flagId = Objects.requireNonNull(flagId);
        this.type = Objects.requireNonNull(type);
        this.description = Objects.requireNonNull(description);
        this.severity = Objects.requireNonNull(severity);
        this.sourceRecordId = sourceRecordId;
    }

    public String getFlagId() {
        return flagId;
    }

    public FlagType getType() {
        return type;
    }

    public String getDescription() {
        return description;
    }

    public String getSeverity() {
        return severity;
    }

    public String getSourceRecordId() {
        return sourceRecordId;
    }

    /** @return a one-line summary used in reports, e.g. "!! ALLERGY (HIGH): Penicillin" */
    public String getSummary() {
        return "!! " + type + " (" + severity + "): " + description;
    }

    @Override
    public String toString() {
        return getSummary();
    }
}
