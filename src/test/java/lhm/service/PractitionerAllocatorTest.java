package lhm.service;

import lhm.exception.NoPractitionerAvailableException;
import lhm.exception.OclViolationException;
import lhm.model.Consultant;
import lhm.model.Practitioner;
import lhm.model.Surgeon;
import lhm.model.TreatmentCourse;
import lhm.ocl.OclConstraint;
import lhm.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for {@link PractitionerAllocator}: PRE-04 / POST-04, flow D (no one free) and flow E (extra staff). */
@DisplayName("PractitionerAllocator service")
class PractitionerAllocatorTest {

    private PractitionerAllocator allocator;
    private Consultant drKhan;
    private Surgeon msBennett;

    @BeforeEach
    void setUp() {
        allocator = new PractitionerAllocator();
        drKhan = TestData.consultant("C001");
        msBennett = TestData.surgeon("S001");
        allocator.addPractitioner(drKhan);
        allocator.addPractitioner(msBennett);
    }

    @Nested
    @DisplayName("allocate (PRE-04 / POST-04)")
    class Allocate {

        @Test
        @DisplayName("pass: the first free practitioner becomes primary and is booked for the slot")
        void allocates() {
            TreatmentCourse c = TestData.course("TC1", TestData.patient("P1"), false);
            Practitioner result = allocator.allocate(c);
            assertSame(drKhan, result);
            assertSame(drKhan, c.getPrimaryPractitioner());
            assertTrue(drKhan.getBookedSlots().contains(TestData.SLOT));
        }

        @Test
        @DisplayName("pass: a booked practitioner is skipped and the next free one is chosen")
        void skipsBooked() {
            drKhan.bookSlot(TestData.SLOT);
            TreatmentCourse c = TestData.course("TC1", TestData.patient("P1"), false);
            assertSame(msBennett, allocator.allocate(c));
        }

        @Test
        @DisplayName("violate: a course that already has a primary breaks PRE-04")
        void alreadyAllocated() {
            TreatmentCourse c = TestData.course("TC1", TestData.patient("P1"), false);
            allocator.allocate(c);
            OclViolationException e = assertThrows(OclViolationException.class, () -> allocator.allocate(c));
            assertEquals(OclConstraint.ALLOCATE_PRE, e.getConstraint());
            assertEquals(1, drKhan.getBookedSlots().size());
            assertTrue(msBennett.getBookedSlots().isEmpty(), "nobody else was booked");
        }

        @Test
        @DisplayName("violate: a cancelled course breaks PRE-04")
        void cancelledCourse() {
            TreatmentCourse c = TestData.course("TC1", TestData.patient("P1"), false);
            c.cancel();
            assertThrows(OclViolationException.class, () -> allocator.allocate(c));
            assertNull(c.getPrimaryPractitioner());
        }

        @Test
        @DisplayName("flow D1: nobody free throws NoPractitionerAvailableException")
        void nobodyFree() {
            drKhan.bookSlot(TestData.SLOT);
            msBennett.setAvailable(false);
            TreatmentCourse c = TestData.course("TC1", TestData.patient("P1"), false);
            assertThrows(NoPractitionerAvailableException.class, () -> allocator.allocate(c));
            assertNull(c.getPrimaryPractitioner());
        }
    }

    @Nested
    @DisplayName("findAlternativeSlot (flow D)")
    class AlternativeSlot {

        @Test
        @DisplayName("offers the next hour when someone is free then")
        void nextHour() {
            drKhan.bookSlot(TestData.SLOT);
            msBennett.bookSlot(TestData.SLOT);
            assertEquals(Optional.of(TestData.SLOT.plusHours(1)), allocator.findAlternativeSlot(TestData.SLOT));
        }

        @Test
        @DisplayName("boundary: after the last slot (16:00) moves to 09:00 the next day")
        void nextMorning() {
            LocalDateTime lastSlot = TestData.SLOT.withHour(16);
            Optional<LocalDateTime> slot = allocator.findAlternativeSlot(lastSlot);
            assertEquals(Optional.of(lastSlot.plusDays(1).withHour(9)), slot);
        }

        @Test
        @DisplayName("nobody on duty for 14 days gives no slot")
        void none() {
            drKhan.setAvailable(false);
            msBennett.setAvailable(false);
            assertTrue(allocator.findAlternativeSlot(TestData.SLOT).isEmpty());
        }
    }

    @Nested
    @DisplayName("assignAdditional (flow E)")
    class Additional {

        @Test
        @DisplayName("a complex course gets a second practitioner of a different role, booked for the slot")
        void assignsExtra() {
            TreatmentCourse c = TestData.course("TC1", TestData.patient("P1"), true);
            allocator.allocate(c);
            Practitioner extra = allocator.assignAdditional(c);
            assertSame(msBennett, extra);
            assertInstanceOf(Surgeon.class, extra, "a different role is preferred");
            assertEquals(java.util.List.of(msBennett), c.getAdditionalPractitioners());
            assertTrue(msBennett.getBookedSlots().contains(TestData.SLOT));
        }

        @Test
        @DisplayName("without a primary practitioner an IllegalStateException is thrown")
        void needsPrimary() {
            TreatmentCourse c = TestData.course("TC1", TestData.patient("P1"), true);
            assertThrows(IllegalStateException.class, () -> allocator.assignAdditional(c));
        }

        @Test
        @DisplayName("nobody else free throws NoPractitionerAvailableException")
        void nobodyElse() {
            msBennett.setAvailable(false);
            TreatmentCourse c = TestData.course("TC1", TestData.patient("P1"), true);
            allocator.allocate(c);
            assertThrows(NoPractitionerAvailableException.class, () -> allocator.assignAdditional(c));
        }

        @Test
        @DisplayName("releaseAll frees the slot of the primary and the additional practitioners")
        void release() {
            TreatmentCourse c = TestData.course("TC1", TestData.patient("P1"), true);
            allocator.allocate(c);
            allocator.assignAdditional(c);
            allocator.releaseAll(c);
            assertFalse(drKhan.getBookedSlots().contains(TestData.SLOT));
            assertFalse(msBennett.getBookedSlots().contains(TestData.SLOT));
        }
    }
}
