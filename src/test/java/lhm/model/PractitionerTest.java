package lhm.model;

import lhm.exception.OclViolationException;
import lhm.ocl.OclConstraint;
import lhm.testdata.TestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for {@link Practitioner#bookSlot}: PRE-11 FreeAndOnDuty and POST-11 SlotBooked. */
@DisplayName("Practitioner booking (PRE-11 / POST-11)")
class PractitionerTest {

    @Test
    @DisplayName("pass: a free practitioner on duty is booked for exactly that slot")
    void books() {
        Practitioner p = TestData.consultant("C1");
        assertTrue(p.isAvailableAt(TestData.SLOT));
        p.bookSlot(TestData.SLOT);
        assertEquals(Set.of(TestData.SLOT), p.getBookedSlots());
        assertFalse(p.isAvailableAt(TestData.SLOT));
        assertTrue(p.isAvailableAt(TestData.LATER_SLOT));
    }

    @Test
    @DisplayName("violate: booking the same slot twice breaks PRE-11 (no double booking)")
    void doubleBooking() {
        Practitioner p = TestData.consultant("C1");
        p.bookSlot(TestData.SLOT);
        OclViolationException e = assertThrows(OclViolationException.class, () -> p.bookSlot(TestData.SLOT));
        assertEquals(OclConstraint.BOOK_SLOT_PRE, e.getConstraint());
        assertEquals(1, p.getBookedSlots().size());
    }

    @Test
    @DisplayName("violate: a practitioner off duty cannot be booked")
    void offDuty() {
        Practitioner p = TestData.surgeon("S1");
        p.setAvailable(false);
        assertFalse(p.isAvailableAt(TestData.SLOT));
        assertThrows(OclViolationException.class, () -> p.bookSlot(TestData.SLOT));
        assertTrue(p.getBookedSlots().isEmpty());
    }

    @Test
    @DisplayName("a released slot can be booked again")
    void release() {
        Practitioner p = TestData.consultant("C1");
        p.bookSlot(TestData.SLOT);
        p.releaseSlot(TestData.SLOT);
        p.bookSlot(TestData.SLOT);
        assertEquals(1, p.getBookedSlots().size());
    }

    @Test
    @DisplayName("the booked slots cannot be changed from outside")
    void readOnlySlots() {
        Practitioner p = TestData.consultant("C1");
        assertThrows(UnsupportedOperationException.class, () -> p.getBookedSlots().add(TestData.SLOT));
    }
}
