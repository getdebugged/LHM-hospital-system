package lhm.model;

import lhm.testdata.TestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for {@link Notification#send()}. */
@DisplayName("Notification")
class NotificationTest {

    @Test
    @DisplayName("a notification to a patient with a contact number is sent and kept by the patient")
    void sent() {
        Patient p = TestData.patient("P1");
        Notification n = new Notification("N1", p, "Your appointment is confirmed", "SMS");
        assertTrue(n.send());
        assertTrue(n.isSent());
        assertNotNull(n.getSentDate());
        assertEquals(1, p.getNotifications().size());
    }

    @Test
    @DisplayName("a notification to a patient without a contact number is not sent")
    void noContact() {
        Patient p = new Patient("P2", "No Phone", LocalDate.of(1990, 1, 1), "  ", null, false);
        Notification n = new Notification("N1", p, "Hello", "SMS");
        assertFalse(n.send());
        assertFalse(n.isSent());
        assertTrue(p.getNotifications().isEmpty());
    }
}
