package lhm.model;

import lhm.ocl.Ocl;
import lhm.ocl.OclConstraint;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Abstract base class for medical practitioners.
 * <p>
 * A practitioner is always a {@link Surgeon} or a {@link Consultant}, so this
 * class is abstract and leaves {@link #getRole()} to its subclasses.
 * Availability has two parts: whether the practitioner is on duty at all
 * ({@link #isAvailable()}) and whether a given time slot is still free
 * ({@link #isAvailableAt(LocalDateTime)}).
 */
public abstract class Practitioner extends Person {

    private final String staffId;
    private final String speciality;
    private boolean available = true;
    private final Set<LocalDateTime> bookedSlots = new HashSet<>();

    protected Practitioner(String staffId, String name, LocalDate dateOfBirth,
                           String contactNumber, String speciality) {
        super(name, dateOfBirth, contactNumber);
        this.staffId = Objects.requireNonNull(staffId, "Staff id is required");
        this.speciality = speciality;
    }

    public String getStaffId() {
        return staffId;
    }

    public String getSpeciality() {
        return speciality;
    }

    /** @return {@code true} if the practitioner is on duty and can take patients */
    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    /**
     * Checks whether the practitioner can see a patient at a given time.
     *
     * @param slot the appointment date and time
     * @return {@code true} if on duty and the slot is not already booked
     */
    public boolean isAvailableAt(LocalDateTime slot) {
        return available && !bookedSlots.contains(slot);
    }

    /**
     * Books a slot for this practitioner.
     * <pre>
     * context Practitioner::bookSlot(slot : DateTime)
     *   pre  FreeAndOnDuty: self.available and self.bookedSlots-&gt;excludes(slot)
     *   post SlotBooked:    self.bookedSlots = self.bookedSlots@pre-&gt;including(slot)
     * </pre>
     *
     * @param slot the appointment date and time
     * @throws lhm.exception.OclViolationException if PRE-11 does not hold (slot taken or off duty)
     */
    public void bookSlot(LocalDateTime slot) {
        Objects.requireNonNull(slot);
        Ocl.check(OclConstraint.BOOK_SLOT_PRE, available && !bookedSlots.contains(slot),
                getName() + (available ? " is already booked at " + slot : " is off duty"));
        Set<LocalDateTime> slotsAtPre = Set.copyOf(bookedSlots);        // self.bookedSlots@pre

        bookedSlots.add(slot);

        Set<LocalDateTime> expected = new HashSet<>(slotsAtPre);         // @pre->including(slot)
        expected.add(slot);
        Ocl.check(OclConstraint.BOOK_SLOT_POST, bookedSlots.equals(expected),
                "booked slots of " + getName() + " not as expected");
    }

    /** @return a read-only view of the booked slots (the OCL attribute {@code bookedSlots}) */
    public Set<LocalDateTime> getBookedSlots() {
        return Collections.unmodifiableSet(bookedSlots);
    }

    /** Frees a previously booked slot, for example when a course is cancelled. */
    public void releaseSlot(LocalDateTime slot) {
        bookedSlots.remove(slot);
    }

    @Override
    public String toString() {
        return getRole() + " " + getName() + " [" + staffId + ", " + speciality + "]";
    }
}
