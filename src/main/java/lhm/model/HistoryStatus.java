package lhm.model;

/**
 * Status of a patient's {@link MedicalHistory}.
 * <p>
 * Supports alternative flows A, B and exception flow F of UC-01.
 */
public enum HistoryStatus {
    /** All known records are held locally (main flow, or a successful import). */
    COMPLETE,
    /** The client has no previous history anywhere (alternative flow B). */
    EMPTY,
    /** The client did not consent to an import (alternative flow A6). */
    EXTERNAL_NOT_IMPORTED,
    /** The external source failed after all retries (exception flow F). */
    INCOMPLETE_PENDING
}
