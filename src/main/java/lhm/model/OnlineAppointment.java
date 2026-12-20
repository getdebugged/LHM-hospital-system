package lhm.model;

import java.time.LocalDateTime;

/** An appointment requested through the LHM web portal. */
public class OnlineAppointment extends Appointment {

    private String bookingRef;

    public OnlineAppointment(String appointmentId, LocalDateTime dateTime) {
        super(appointmentId, dateTime);
    }

    public String getBookingRef() {
        return bookingRef;
    }

    /**
     * An online booking is confirmed by issuing a booking reference that the
     * client quotes when they arrive.
     */
    @Override
    public String confirm() {
        checkNotCancelled();
        bookingRef = "WEB-" + getAppointmentId();
        setStatus(AppointmentStatus.CONFIRMED);
        return confirmed("Online appointment confirmed. Booking reference " + bookingRef + ".");
    }

    @Override
    public AppointmentChannel getChannel() {
        return AppointmentChannel.ONLINE;
    }
}
