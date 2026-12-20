package lhm.service;

import lhm.model.Patient;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Provided interface of the PatientRegistry component (Assignment 1, Task 5).
 * Covers scenario step 2 (Find Patient Record) and alternative flow A1/B1
 * (Register New Patient).
 */
public interface IPatientService {

    /** @return the patient with this LHM patient number, if any */
    Optional<Patient> findPatient(String patientId);

    /** @return the patient with this name and date of birth, if any */
    Optional<Patient> findPatient(String name, LocalDate dateOfBirth);

    /**
     * Creates and stores a new patient with an empty medical history.
     *
     * @throws IllegalStateException if a patient with the same name and date of birth exists
     */
    Patient register(String name, LocalDate dateOfBirth, String contactNumber, String nhsNumber,
                     boolean importConsent);

    /** Adds an existing patient, e.g. from seed data. */
    void add(Patient patient);

    /** @return all registered patients */
    List<Patient> getAll();
}
