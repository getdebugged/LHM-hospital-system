package lhm.service;

import lhm.exception.OclViolationException;
import lhm.model.HistoryStatus;
import lhm.model.Patient;
import lhm.ocl.OclConstraint;
import lhm.testdata.TestData;
import lhm.util.IdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for {@link PatientRegistry}: lookups and PRE-01 / POST-01 of register(). */
@DisplayName("PatientRegistry service")
class PatientRegistryTest {

    private PatientRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new PatientRegistry(new IdGenerator());
    }

    @Test
    @DisplayName("POST-01 pass: register adds one patient with a new id and an EMPTY history")
    void register() {
        Patient p = registry.register("Tom Clarke", TestData.TOM_DOB, "07700 900104", "999 000 0004", true);
        assertEquals("P001", p.getPatientNo());
        assertEquals(1, registry.getAll().size());
        assertTrue(p.getMedicalHistory().isEmpty());
        assertEquals(HistoryStatus.EMPTY, p.getMedicalHistory().getStatus());
        assertSame(p, registry.findPatient("P001").orElseThrow());
    }

    @Test
    @DisplayName("PRE-01 violate: the same name and date of birth cannot be registered twice")
    void registerTwice() {
        registry.register("Tom Clarke", TestData.TOM_DOB, null, null, false);
        OclViolationException e = assertThrows(OclViolationException.class,
                () -> registry.register("tom clarke ", TestData.TOM_DOB, null, null, false));
        assertEquals(OclConstraint.REGISTER_PRE, e.getConstraint());
        assertEquals(1, registry.getAll().size(), "the registry is unchanged");
    }

    @Test
    @DisplayName("same name with a different date of birth is a different patient")
    void sameNameDifferentDob() {
        registry.register("Tom Clarke", TestData.TOM_DOB, null, null, false);
        registry.register("Tom Clarke", TestData.TOM_DOB.plusYears(1), null, null, false);
        assertEquals(2, registry.getAll().size());
    }

    @Test
    @DisplayName("find by name and date of birth ignores case and spaces; unknown or null finds nothing")
    void find() {
        Patient p = registry.register("Amira Hassan", TestData.AMIRA_DOB, null, null, true);
        assertSame(p, registry.findPatient("  AMIRA hassan", TestData.AMIRA_DOB).orElseThrow());
        assertTrue(registry.findPatient("Amira Hassan", TestData.TOM_DOB).isEmpty());
        assertTrue(registry.findPatient(null, TestData.AMIRA_DOB).isEmpty());
        assertTrue(registry.findPatient((String) null).isEmpty());
        assertTrue(registry.findPatient("P999").isEmpty());
    }

    @Test
    @DisplayName("seeded patients reserve their ids, so a newly registered patient never reuses one (INV-02)")
    void addReservesId() {
        registry.add(TestData.patient("P002"));
        Patient next = registry.register("New Person", TestData.TOM_DOB, null, null, false);
        assertEquals("P003", next.getPatientNo());
    }
}
