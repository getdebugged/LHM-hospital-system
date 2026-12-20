package lhm.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * One entry in a client's medical history, such as a previous treatment,
 * an allergy or a long-term condition. Records are immutable once created.
 */
public final class MedicalRecord {

    /** Category used for allergy records. */
    public static final String CATEGORY_ALLERGY = "Allergy";
    /** Category used for previous or long-term conditions. */
    public static final String CATEGORY_CONDITION = "Condition";

    private final String recordId;
    private final LocalDate date;
    private final String category;
    private final String description;
    private final String source;

    /**
     * @param recordId    unique id of the record
     * @param date        date of the event
     * @param category    treatment category (e.g. "Consultation", "Allergy")
     * @param description free-text description
     * @param source      "LHM" or the name of the external hospital
     */
    public MedicalRecord(String recordId, LocalDate date, String category, String description,
                         String source) {
        this.recordId = Objects.requireNonNull(recordId);
        this.date = Objects.requireNonNull(date);
        this.category = Objects.requireNonNull(category);
        this.description = Objects.requireNonNull(description);
        this.source = Objects.requireNonNull(source);
    }

    public String getRecordId() {
        return recordId;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getCategory() {
        return category;
    }

    public String getDescription() {
        return description;
    }

    public String getSource() {
        return source;
    }

    /** @return a one-line summary used in reports */
    public String getSummary() {
        return date + "  " + description + "  [" + source + "]";
    }

    @Override
    public String toString() {
        return recordId + " " + category + ": " + getSummary();
    }
}
