package lhm.model;

/**
 * The channel through which a client requests an appointment.
 * Used as the guard of the alt fragment [channel = WALK_IN] / [channel = ONLINE]
 * in the sequence diagram.
 */
public enum AppointmentChannel {
    WALK_IN,
    ONLINE
}
