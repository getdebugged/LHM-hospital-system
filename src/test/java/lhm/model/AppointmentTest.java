package lhm.model;

import lhm.exception.OclViolationException;
import lhm.ocl.OclConstraint;
import lhm.testdata.TestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the {@link Appointment} hierarchy: confirm() is polymorphic
 * (online gives a booking reference, walk-in records the arrival time), plus the
 * contracts PRE/POST-09 (reschedule) and PRE/POST-10 (confirm).
 */
@DisplayName("Appointment, OnlineAppointment and WalkInAppointment")
class AppointmentTest {

    @Test
    @DisplayName("a new appointment is REQUESTED and keeps its channel")
    void newAppointment() {
        assertEquals(AppointmentStatus.REQUESTED, TestData.online("A1").getStatus());
        assertEquals(AppointmentChannel.ONLINE, TestData.online("A1").getChannel());
        assertEquals(AppointmentChannel.WALK_IN, TestData.walkIn("A2").getChannel());
    }

    @Test
    @DisplayName("an id and a date-time are required")
    void requiredFields() {
        assertThrows(NullPointerException.class, () -> new OnlineAppointment(null, TestData.SLOT));
        assertThrows(NullPointerException.class, () -> new WalkInAppointment("A1", null));
    }

    @Nested
    @DisplayName("confirm (PRE-10 / POST-10, INV-11)")
    class Confirm {

        @Test
        @DisplayName("pass: online confirm issues booking reference WEB-<id> (INV-11)")
        void onlineConfirm() {
            OnlineAppointment a = TestData.online("A1");
            assertNull(a.getBookingRef());
            String text = a.confirm();
            assertEquals(AppointmentStatus.CONFIRMED, a.getStatus());
            assertEquals("WEB-A1", a.getBookingRef());
            assertTrue(text.contains("WEB-A1"));
        }

        @Test
        @DisplayName("pass: walk-in confirm records the arrival time")
        void walkInConfirm() {
            WalkInAppointment a = TestData.walkIn("A2");
            String text = a.confirm();
            assertEquals(AppointmentStatus.CONFIRMED, a.getStatus());
            assertEquals(LocalTime.of(10, 0), a.getArrivalTime());
            assertFalse(text.isEmpty());
        }

        @Test
        @DisplayName("violate: a cancelled appointment cannot be confirmed (PRE-10)")
        void cancelledCannotConfirm() {
            OnlineAppointment a = TestData.online("A1");
            a.cancel();
            OclViolationException e = assertThrows(OclViolationException.class, a::confirm);
            assertEquals(OclConstraint.CONFIRM_PRE, e.getConstraint());
            assertEquals(AppointmentStatus.CANCELLED, a.getStatus());
            assertNull(a.getBookingRef(), "nothing changed");
        }

        @Test
        @DisplayName("violate: a faulty subclass that forgets to set CONFIRMED is caught by POST-10")
        void faultySubclassCaught() {
            Appointment faulty = new Appointment("A-BUG", TestData.SLOT) {
                @Override
                public String confirm() {
                    checkNotCancelled();
                    return confirmed("Confirmed, but the status was never changed");
                }

                @Override
                public AppointmentChannel getChannel() {
                    return AppointmentChannel.ONLINE;
                }
            };
            OclViolationException e = assertThrows(OclViolationException.class, faulty::confirm);
            assertEquals(OclConstraint.CONFIRM_POST, e.getConstraint());
        }

        @Test
        @DisplayName("violate: a faulty subclass that returns an empty text is caught by POST-10")
        void emptyResultCaught() {
            Appointment faulty = new Appointment("A-BUG2", TestData.SLOT) {
                @Override
                public String confirm() {
                    checkNotCancelled();
                    setStatus(AppointmentStatus.CONFIRMED);
                    return confirmed("");
                }

                @Override
                public AppointmentChannel getChannel() {
                    return AppointmentChannel.WALK_IN;
                }
            };
            assertThrows(OclViolationException.class, faulty::confirm);
        }
    }

    @Nested
    @DisplayName("reschedule (PRE-09 / POST-09)")
    class Reschedule {

        @Test
        @DisplayName("pass: the time changes and the status is kept")
        void moves() {
            OnlineAppointment a = TestData.online("A1");
            a.confirm();
            LocalDateTime newTime = TestData.SLOT.plusDays(1);
            a.reschedule(newTime);
            assertEquals(newTime, a.getDateTime());
            assertEquals(AppointmentStatus.CONFIRMED, a.getStatus());
        }

        @Test
        @DisplayName("violate: a cancelled appointment cannot be moved (PRE-09)")
        void cancelledCannotMove() {
            OnlineAppointment a = TestData.online("A1");
            a.cancel();
            OclViolationException e = assertThrows(OclViolationException.class,
                    () -> a.reschedule(TestData.LATER_SLOT));
            assertEquals("PRE-09", e.getConstraint().id());
            assertEquals(TestData.SLOT, a.getDateTime(), "time unchanged");
        }
    }
}
