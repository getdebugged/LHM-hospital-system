package lhm.model;

import java.time.LocalDate;

/** A practitioner who provides consultations. */
public class Consultant extends Practitioner {

    private final String consultationArea;

    public Consultant(String staffId, String name, LocalDate dateOfBirth, String contactNumber,
                      String consultationArea) {
        super(staffId, name, dateOfBirth, contactNumber, "Consultation");
        this.consultationArea = consultationArea;
    }

    public String getConsultationArea() {
        return consultationArea;
    }

    /**
     * Describes a consultation given by this consultant.
     *
     * @param patient the patient being seen
     * @return a short description for the treatment record
     */
    public String conductConsultation(Patient patient) {
        return getName() + " consults " + patient.getName() + " (" + consultationArea + ")";
    }

    @Override
    public String getRole() {
        return "Consultant";
    }
}
