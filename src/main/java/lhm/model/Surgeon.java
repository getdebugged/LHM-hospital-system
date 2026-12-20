package lhm.model;

import java.time.LocalDate;

/** A practitioner who performs operations. */
public class Surgeon extends Practitioner {

    private final String surgicalSpecialty;

    public Surgeon(String staffId, String name, LocalDate dateOfBirth, String contactNumber,
                   String surgicalSpecialty) {
        super(staffId, name, dateOfBirth, contactNumber, "Surgery");
        this.surgicalSpecialty = surgicalSpecialty;
    }

    public String getSurgicalSpecialty() {
        return surgicalSpecialty;
    }

    /**
     * Describes an operation carried out by this surgeon.
     *
     * @param procedure the name of the procedure
     * @return a short description for the treatment record
     */
    public String performOperation(String procedure) {
        return getName() + " performs " + procedure + " (" + surgicalSpecialty + ")";
    }

    @Override
    public String getRole() {
        return "Surgeon";
    }
}
