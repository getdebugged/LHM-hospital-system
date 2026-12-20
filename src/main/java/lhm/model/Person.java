package lhm.model;

import lhm.ocl.Ocl;
import lhm.ocl.OclConstraint;

import java.time.LocalDate;

/**
 * Abstract base class for every person known to the LHM system.
 * <p>
 * Nobody in LHM is "only" a person: they are always a {@link Patient} or a
 * {@link Practitioner}, so the class is abstract (abstraction) and declares
 * {@link #getRole()} for subclasses to implement (polymorphism).
 */
public abstract class Person {

    private final String name;
    private final LocalDate dateOfBirth;
    private String contactNumber;

    /**
     * Creates a person.
     *
     * @param name          full name, must not be blank
     * @param dateOfBirth   date of birth, must not be in the future
     * @throws lhm.exception.OclViolationException if INV-01 ValidPerson would be broken
     * @param contactNumber telephone number used for notifications
     */
    protected Person(String name, LocalDate dateOfBirth, String contactNumber) {
        // OCL INV-01 ValidPerson is established by the constructor; the fields are final
        // (name, dateOfBirth), so it stays true for the life of the object.
        Ocl.check(OclConstraint.PERSON_VALID,
                name != null && !name.isBlank() && dateOfBirth != null && !dateOfBirth.isAfter(LocalDate.now()),
                "name='" + name + "', dateOfBirth=" + dateOfBirth);
        this.name = name.trim();
        this.dateOfBirth = dateOfBirth;
        this.contactNumber = contactNumber;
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

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    /**
     * Returns the role this person plays in the hospital.
     * Each subclass gives its own answer (polymorphism).
     *
     * @return a human-readable role name
     */
    public abstract String getRole();

    @Override
    public String toString() {
        return getRole() + " " + name;
    }
}
