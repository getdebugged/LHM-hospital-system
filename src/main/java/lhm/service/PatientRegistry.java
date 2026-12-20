package lhm.service;

import lhm.model.Patient;
import lhm.model.HistoryStatus;
import lhm.ocl.Ocl;
import lhm.ocl.OclConstraint;
import lhm.util.IdGenerator;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** In-memory implementation of {@link IPatientService}. */
public class PatientRegistry implements IPatientService {

    private final Map<String, Patient> patients = new LinkedHashMap<>();
    private final IdGenerator ids;

    public PatientRegistry(IdGenerator ids) {
        this.ids = Objects.requireNonNull(ids);
    }

    @Override
    public Optional<Patient> findPatient(String patientId) {
        return Optional.ofNullable(patientId).map(patients::get);
    }

    @Override
    public Optional<Patient> findPatient(String name, LocalDate dateOfBirth) {
        if (name == null || dateOfBirth == null) {
            return Optional.empty();
        }
        return patients.values().stream()
                .filter(p -> p.getName().equalsIgnoreCase(name.trim()))
                .filter(p -> p.getDateOfBirth().equals(dateOfBirth))
                .findFirst();
    }

    /**
     * {@inheritDoc}
     * <pre>
     * context PatientRegistry::register(name, dob, contact, nhsNumber, consent) : Patient
     *   pre  NotAlreadyRegistered:
     *     not self.patients-&gt;exists(p | p.name = name and p.dateOfBirth = dob)
     *   post Registered:
     *     self.patients-&gt;size() = self.patients@pre-&gt;size() + 1 and
     *     self.patients-&gt;includes(result) and result.oclIsNew() and
     *     result.medicalHistory.records-&gt;isEmpty() and
     *     result.medicalHistory.status = HistoryStatus::EMPTY
     * </pre>
     */
    @Override
    public Patient register(String name, LocalDate dateOfBirth, String contactNumber, String nhsNumber,
                            boolean importConsent) {
        Ocl.check(OclConstraint.REGISTER_PRE, findPatient(name, dateOfBirth).isEmpty(),
                name + " (" + dateOfBirth + ") is already registered");
        int sizeAtPre = patients.size();                              // self.patients@pre->size()

        Patient result = new Patient(ids.next("P"), name, dateOfBirth, contactNumber, nhsNumber,
                importConsent);
        patients.put(result.getPatientNo(), result);

        Ocl.check(OclConstraint.REGISTER_POST, patients.size() == sizeAtPre + 1
                        && patients.get(result.getPatientNo()) == result
                        && result.getMedicalHistory().isEmpty()
                        && result.getMedicalHistory().getStatus() == HistoryStatus.EMPTY,
                "patient " + result.getPatientNo() + " not registered correctly");
        return result;
    }

    @Override
    public void add(Patient patient) {
        Objects.requireNonNull(patient);
        patients.put(patient.getPatientNo(), patient);
        ids.reserve("P", Integer.parseInt(patient.getPatientNo().replaceAll("\\D", "")));
    }

    @Override
    public List<Patient> getAll() {
        return new ArrayList<>(patients.values());
    }
}
