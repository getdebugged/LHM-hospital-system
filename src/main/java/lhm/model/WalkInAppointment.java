package lhm.model;

import java.time.LocalDateTime;
import java.time.LocalTime;

/** An appointment requested in person at the reception desk. */
public class WalkInAppointment extends Appointment {

    private LocalTime arrivalTime;

    public WalkInAppointment(String appointmentId, LocalDateTime dateTime) {
        super(appointmentId, dateTime);
    }

    public LocalTime getArrivalTime() {
        return arrivalTime;
    }

    /**
     * A walk-in is confirmed at the desk, so the arrival time is recorded
     * and the client is told to wait to be called.
     */
    @Override
    public String confirm() {
        checkNotCancelled();
        arrivalTime = getDateTime().toLocalTime();
        setStatus(AppointmentStatus.CONFIRMED);
        return confirmed("Walk-in appointment " + getAppointmentId() + " confirmed. Arrival recorded at "
                + arrivalTime + "; please wait to be called.");
    }

    @Override
    public AppointmentChannel getChannel() {
        return AppointmentChannel.WALK_IN;
    }
}
