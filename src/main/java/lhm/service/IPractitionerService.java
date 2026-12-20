package lhm.service;

import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Provided interface of the PractitionerAllocator component.
 * Covers scenario step 5 and alternative flows D and E.
 */
public interface IPractitionerService {

    void addPractitioner(Practitioner practitioner);

    Optional<Practitioner> findPractitioner(String staffId);

    /**
     * Allocates the first practitioner who is free at the course's appointment time
     * and makes them the primary practitioner.
     *
     * @throws lhm.exception.NoPractitionerAvailableException if nobody is free
     */
    Practitioner allocate(TreatmentCourse course);

    /** @return the next slot at which any practitioner is free, within the search window */
    Optional<LocalDateTime> findAlternativeSlot(LocalDateTime after);

    /**
     * Adds a further practitioner to a complex course, preferring a different role
     * from the primary practitioner (e.g. a surgeon to support a consultant).
     *
     * @throws lhm.exception.NoPractitionerAvailableException if nobody else is free
     */
    Practitioner assignAdditional(TreatmentCourse course);

    /** Frees every slot booked for a course, e.g. when it is cancelled. */
    void releaseAll(TreatmentCourse course);

    List<Practitioner> getAll();
}
