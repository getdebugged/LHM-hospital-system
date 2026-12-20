package lhm.model;

import lhm.ocl.Ocl;
import lhm.ocl.OclConstraint;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Abstract booking for a treatment course.
 * <p>
 * {@link #confirm()} is abstract because confirming a walk-in appointment is
 * different from confirming an online one. {@link #cancel()} and
 * {@link #reschedule(LocalDateTime)} are shared by both (inheritance).
 */
public abstract class Appointment {

    private final String appointmentId;
    private LocalDateTime dateTime;
    private AppointmentStatus status = AppointmentStatus.REQUESTED;

    protected Appointment(String appointmentId, LocalDateTime dateTime) {
        this.appointmentId = Objects.requireNonNull(appointmentId, "Appointment id is required");
        this.dateTime = Objects.requireNonNull(dateTime, "Date and time are required");
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public LocalDateTime getDateTime() {
        return dateTime;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    /** Lets subclasses change the status without exposing a public setter. */
    protected void setStatus(AppointmentStatus status) {
        this.status = status;
    }

    /**
     * Confirms the booking. Each channel confirms in its own way.
     *
     * @return a confirmation text suitable for the client notification
     */
    public abstract String confirm();

    /** @return the channel through which this appointment was requested */
    public abstract AppointmentChannel getChannel();

    /** Cancels the appointment. A cancelled appointment cannot be confirmed again. */
    public void cancel() {
        status = AppointmentStatus.CANCELLED;
    }

    /**
     * Moves the appointment to a new time (alternative flow D).
     * <pre>
     * context Appointment::reschedule(newDateTime : DateTime)
     *   pre  NotCancelled: self.status &lt;&gt; AppointmentStatus::CANCELLED
     *   post Moved:        self.dateTime = newDateTime and self.status = self.status@pre
     * </pre>
     *
     * @param newDateTime the slot accepted by the client
     * @throws lhm.exception.OclViolationException if PRE-09 does not hold
     */
    public void reschedule(LocalDateTime newDateTime) {
        Objects.requireNonNull(newDateTime);
        Ocl.check(OclConstraint.RESCHEDULE_PRE, status != AppointmentStatus.CANCELLED,
                "appointment " + appointmentId + " is cancelled");
        AppointmentStatus statusAtPre = status;                  // self.status@pre

        this.dateTime = newDateTime;

        Ocl.check(OclConstraint.RESCHEDULE_POST, dateTime.equals(newDateTime) && status == statusAtPre,
                "appointment " + appointmentId + " was not moved correctly");
    }

    /**
     * Precondition of {@link #confirm()}, called first by each subclass.
     * <pre>
     * context Appointment::confirm() : String
     *   pre NotCancelled: self.status &lt;&gt; AppointmentStatus::CANCELLED
     * </pre>
     */
    protected void checkNotCancelled() {
        Ocl.check(OclConstraint.CONFIRM_PRE, status != AppointmentStatus.CANCELLED,
                "appointment " + appointmentId + " has been cancelled");
    }

    /**
     * Postcondition of {@link #confirm()}, called last by each subclass.
     * <pre>
     *   post Confirmed: self.status = AppointmentStatus::CONFIRMED and result.size() &gt; 0
     * </pre>
     *
     * @param result the confirmation text the subclass is about to return
     * @return {@code result}, so a subclass can write {@code return confirmed(text);}
     */
    protected String confirmed(String result) {
        Ocl.check(OclConstraint.CONFIRM_POST, status == AppointmentStatus.CONFIRMED
                && result != null && !result.isEmpty(), "appointment " + appointmentId + " not confirmed");
        return result;
    }

    @Override
    public String toString() {
        return appointmentId + " " + getChannel() + " " + dateTime + " " + status;
    }
}
