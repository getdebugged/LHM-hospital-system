package lhm.system;

import lhm.model.AppointmentChannel;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Everything the client tells LHM when asking for an appointment (the trigger
 * of UC-01). Built with {@link #builder()} so a request reads clearly in code:
 * <pre>
 * AppointmentRequest.builder()
 *         .patient("Sarah Ahmed", LocalDate.of(1988, 3, 14))
 *         .channel(AppointmentChannel.ONLINE)
 *         .at(LocalDateTime.of(2027, 1, 11, 10, 0))
 *         .build();
 * </pre>
 * Immutable once built.
 */
public final class AppointmentRequest {

    private final String patientId;
    private final String name;
    private final LocalDate dateOfBirth;
    private final String contactNumber;
    private final String nhsNumber;
    private final boolean importConsent;
    private final AppointmentChannel channel;
    private final LocalDateTime requestedDateTime;
    private final boolean complex;
    private final boolean acceptsAlternativeSlot;

    private AppointmentRequest(Builder b) {
        this.patientId = b.patientId;
        this.name = b.name;
        this.dateOfBirth = b.dateOfBirth;
        this.contactNumber = b.contactNumber;
        this.nhsNumber = b.nhsNumber;
        this.importConsent = b.importConsent;
        this.channel = b.channel;
        this.requestedDateTime = b.requestedDateTime;
        this.complex = b.complex;
        this.acceptsAlternativeSlot = b.acceptsAlternativeSlot;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** @return the LHM patient number if the client knows it, otherwise {@code null} */
    public String getPatientId() {
        return patientId;
    }

    public String getName() {
        return name;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public String getNhsNumber() {
        return nhsNumber;
    }

    public boolean hasImportConsent() {
        return importConsent;
    }

    public AppointmentChannel getChannel() {
        return channel;
    }

    public LocalDateTime getRequestedDateTime() {
        return requestedDateTime;
    }

    public boolean isComplex() {
        return complex;
    }

    /** @return the client's answer if offered another slot (alternative flow D2/D3) */
    public boolean acceptsAlternativeSlot() {
        return acceptsAlternativeSlot;
    }

    /** Step-by-step builder for {@link AppointmentRequest}. */
    public static final class Builder {
        private String patientId;
        private String name;
        private LocalDate dateOfBirth;
        private String contactNumber;
        private String nhsNumber;
        private boolean importConsent;
        private AppointmentChannel channel;
        private LocalDateTime requestedDateTime;
        private boolean complex;
        private boolean acceptsAlternativeSlot = true;

        private Builder() {
        }

        public Builder patient(String name, LocalDate dateOfBirth) {
            this.name = name;
            this.dateOfBirth = dateOfBirth;
            return this;
        }

        public Builder patientId(String patientId) {
            this.patientId = patientId;
            return this;
        }

        public Builder contact(String contactNumber) {
            this.contactNumber = contactNumber;
            return this;
        }

        public Builder nhsNumber(String nhsNumber) {
            this.nhsNumber = nhsNumber;
            return this;
        }

        public Builder importConsent(boolean importConsent) {
            this.importConsent = importConsent;
            return this;
        }

        public Builder channel(AppointmentChannel channel) {
            this.channel = channel;
            return this;
        }

        public Builder at(LocalDateTime requestedDateTime) {
            this.requestedDateTime = requestedDateTime;
            return this;
        }

        public Builder complex(boolean complex) {
            this.complex = complex;
            return this;
        }

        public Builder acceptsAlternativeSlot(boolean accepts) {
            this.acceptsAlternativeSlot = accepts;
            return this;
        }

        /**
         * @throws NullPointerException if name, date of birth, channel or time is missing
         */
        public AppointmentRequest build() {
            Objects.requireNonNull(name, "Patient name is required");
            Objects.requireNonNull(dateOfBirth, "Date of birth is required");
            Objects.requireNonNull(channel, "Channel is required");
            Objects.requireNonNull(requestedDateTime, "Requested date and time are required");
            return new AppointmentRequest(this);
        }
    }
}
