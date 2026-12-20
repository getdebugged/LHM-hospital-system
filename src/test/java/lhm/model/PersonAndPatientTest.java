package lhm.model;

import lhm.exception.OclViolationException;
import lhm.ocl.OclConstraint;
import lhm.testdata.TestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link Person}, {@link Patient} and the practitioner subclasses:
 * INV-01 (ValidPerson), INV-03 (one medical history), PRE/POST-03 and
 * inheritance / polymorphism of {@link Person#getRole()}.
 */
@DisplayName("Person, Patient, Consultant and Surgeon")
class PersonAndPatientTest {

    @Nested
    @DisplayName("INV-01 ValidPerson (checked in the Person constructor)")
    class ValidPerson {

        @Test
        @DisplayName("pass: a person with a name and a past date of birth is created")
        void validPerson() {
            Patient p = new Patient("P1", "  Sarah Ahmed ", TestData.SARAH_DOB, "07700", "NHS1", true);
            assertEquals("Sarah Ahmed", p.getName(), "the name is trimmed");
            assertEquals(TestData.SARAH_DOB, p.getDateOfBirth());
        }

        @Test
        @DisplayName("boundary pass: a person born today is valid")
        void bornToday() {
            assertNotNull(new Patient("P1", "Baby", LocalDate.now(), null, null, false));
        }

        @ParameterizedTest(name = "violate: name = \"{0}\"")
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        @DisplayName("violate: a missing or blank name breaks INV-01")
        void blankName(String name) {
            OclViolationException e = assertThrows(OclViolationException.class,
                    () -> new Patient("P1", name, TestData.SARAH_DOB, null, null, false));
            assertEquals(OclConstraint.PERSON_VALID, e.getConstraint());
        }

        @Test
        @DisplayName("boundary violate: a date of birth tomorrow breaks INV-01")
        void bornTomorrow() {
            assertThrows(OclViolationException.class,
                    () -> new Consultant("C9", "Dr Future", LocalDate.now().plusDays(1), null, "GP"));
            assertThrows(OclViolationException.class,
                    () -> new Surgeon("S9", "Mr Future", LocalDate.now().plusDays(1), null, "General"));
        }

        @Test
        @DisplayName("violate: a missing date of birth breaks INV-01")
        void noDateOfBirth() {
            assertThrows(OclViolationException.class, () -> new Patient("P1", "No Dob", null, null, null, false));
        }
    }

    @Nested
    @DisplayName("Patient")
    class PatientBehaviour {

        @Test
        @DisplayName("INV-03: every new patient owns exactly one, empty, medical history")
        void oneEmptyHistory() {
            Patient p = TestData.patient("P7");
            assertAll(
                    () -> assertNotNull(p.getMedicalHistory()),
                    () -> assertEquals("H-P7", p.getMedicalHistory().getHistoryId()),
                    () -> assertEquals(HistoryStatus.EMPTY, p.getMedicalHistory().getStatus()),
                    () -> assertFalse(p.hasHistory()),
                    () -> assertSame(p.getMedicalHistory(), p.getMedicalHistory()));
        }

        @Test
        @DisplayName("a patient number is required")
        void patientNoRequired() {
            assertThrows(NullPointerException.class,
                    () -> new Patient(null, "Name", TestData.SARAH_DOB, null, null, false));
        }

        @Test
        @DisplayName("PRE/POST-03 pass: the patient's own course is appended once")
        void addOwnCourse() {
            Patient p = TestData.patient("P1");
            TreatmentCourse c1 = TestData.course("TC1", p, false);
            TreatmentCourse c2 = TestData.course("TC2", p, false);
            assertEquals(java.util.List.of(c1, c2), p.getTreatmentCourses());
        }

        @Test
        @DisplayName("PRE-03 violate: another patient's course cannot be linked")
        void otherPatientsCourse() {
            Patient owner = TestData.patient("P1");
            Patient other = TestData.patient("P2");
            TreatmentCourse c = new TreatmentCourse("TC1", owner, TestData.online("A1"), false);
            OclViolationException e = assertThrows(OclViolationException.class, () -> other.addTreatmentCourse(c));
            assertEquals(OclConstraint.ADD_COURSE_PRE, e.getConstraint());
            assertTrue(other.getTreatmentCourses().isEmpty());
        }

        @Test
        @DisplayName("PRE-03 violate: the same course cannot be linked twice")
        void sameCourseTwice() {
            Patient p = TestData.patient("P1");
            TreatmentCourse c = TestData.course("TC1", p, false);
            assertThrows(OclViolationException.class, () -> p.addTreatmentCourse(c));
            assertEquals(1, p.getTreatmentCourses().size());
        }

        @Test
        @DisplayName("import consent can be given later")
        void consentCanChange() {
            Patient p = TestData.patientWithoutConsent("P1");
            assertFalse(p.hasImportConsent());
            p.setImportConsent(true);
            assertTrue(p.hasImportConsent());
        }
    }

    @Nested
    @DisplayName("inheritance and polymorphism")
    class Polymorphism {

        @Test
        @DisplayName("getRole() is answered by each subclass")
        void roles() {
            Person[] people = {TestData.patient("P1"), TestData.consultant("C1"), TestData.surgeon("S1")};
            assertEquals("Patient", people[0].getRole());
            assertEquals("Consultant", people[1].getRole());
            assertEquals("Surgeon", people[2].getRole());
        }

        @Test
        @DisplayName("Consultant and Surgeon are Practitioners with their own speciality")
        void practitionerSubclasses() {
            Practitioner c = TestData.consultant("C1");
            Practitioner s = TestData.surgeon("S1");
            assertInstanceOf(Person.class, c);
            assertEquals("Consultation", c.getSpeciality());
            assertEquals("Surgery", s.getSpeciality());
            assertTrue(((Surgeon) s).performOperation("Knee arthroscopy").contains("Orthopaedic Surgery"));
            assertTrue(((Consultant) c).conductConsultation(TestData.patient("P1")).contains("consults"));
        }
    }
}
