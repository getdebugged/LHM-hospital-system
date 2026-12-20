package lhm.service;

import lhm.exception.NoPractitionerAvailableException;
import lhm.model.CourseStatus;
import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;
import lhm.ocl.Ocl;
import lhm.ocl.OclConstraint;


import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** In-memory implementation of {@link IPractitionerService}. */
public class PractitionerAllocator implements IPractitionerService {

    /** Clinic opening hours used when searching for an alternative slot. */
    static final LocalTime FIRST_SLOT = LocalTime.of(9, 0);
    static final LocalTime LAST_SLOT = LocalTime.of(16, 0);
    /** How far ahead the system looks for an alternative slot. */
    static final int SEARCH_DAYS = 14;

    private final Map<String, Practitioner> practitioners = new LinkedHashMap<>();

    @Override
    public void addPractitioner(Practitioner practitioner) {
        Objects.requireNonNull(practitioner);
        practitioners.put(practitioner.getStaffId(), practitioner);
    }

    @Override
    public Optional<Practitioner> findPractitioner(String staffId) {
        return Optional.ofNullable(practitioners.get(staffId));
    }

    /**
     * {@inheritDoc}
     * <pre>
     * context PractitionerAllocator::allocate(course : TreatmentCourse) : Practitioner
     *   pre  NeedsPrimary: course.primaryPractitioner-&gt;isEmpty() and
     *                      course.status &lt;&gt; CourseStatus::CANCELLED
     *   post PrimaryAllocatedAndBooked:
     *        course.primaryPractitioner = result and
     *        result.bookedSlots = result.bookedSlots@pre-&gt;including(course.appointments-&gt;first().dateTime)
     * </pre>
     */
    @Override
    public Practitioner allocate(TreatmentCourse course) {
        Objects.requireNonNull(course);
        Ocl.check(OclConstraint.ALLOCATE_PRE, course.getPrimaryPractitioner() == null
                        && course.getStatus() != CourseStatus.CANCELLED,
                "course " + course.getCourseId() + " is " + course.getStatus() + " with primary "
                        + (course.getPrimaryPractitioner() == null ? "none" : course.getPrimaryPractitioner().getName()));
        LocalDateTime slot = course.getFirstAppointment().getDateTime();
        // loop [for each practitioner in pool, until one is available]
        for (Practitioner result : practitioners.values()) {
            if (result.isAvailableAt(slot)) {
                Set<LocalDateTime> slotsAtPre = Set.copyOf(result.getBookedSlots());   // result.bookedSlots@pre

                result.bookSlot(slot);
                course.setPrimaryPractitioner(result);

                Set<LocalDateTime> expected = new HashSet<>(slotsAtPre);              // @pre->including(slot)
                expected.add(slot);
                Ocl.check(OclConstraint.ALLOCATE_POST, course.getPrimaryPractitioner() == result
                                && result.getBookedSlots().equals(expected),
                        result.getName() + " not allocated correctly to " + course.getCourseId());
                return result;
            }
        }
        throw new NoPractitionerAvailableException("No practitioner is free at " + slot);
    }

    @Override
    public Optional<LocalDateTime> findAlternativeSlot(LocalDateTime after) {
        LocalDateTime candidate = after.plusHours(1);
        LocalDateTime limit = after.plusDays(SEARCH_DAYS);
        while (candidate.isBefore(limit)) {
            if (candidate.toLocalTime().isBefore(FIRST_SLOT)) {
                candidate = candidate.with(FIRST_SLOT);
            } else if (candidate.toLocalTime().isAfter(LAST_SLOT)) {
                candidate = candidate.plusDays(1).with(FIRST_SLOT);
            }
            final LocalDateTime slot = candidate;
            if (practitioners.values().stream().anyMatch(p -> p.isAvailableAt(slot))) {
                return Optional.of(slot);
            }
            candidate = candidate.plusHours(1);
        }
        return Optional.empty();
    }

    @Override
    public Practitioner assignAdditional(TreatmentCourse course) {
        Practitioner primary = course.getPrimaryPractitioner();
        if (primary == null) {
            throw new IllegalStateException("Allocate a primary practitioner first");
        }
        LocalDateTime slot = course.getFirstAppointment().getDateTime();
        Practitioner chosen = practitioners.values().stream()
                .filter(p -> p != primary && !course.getAdditionalPractitioners().contains(p))
                .filter(p -> p.isAvailableAt(slot))
                // prefer a different role: false sorts before true
                .min(Comparator.comparing((Practitioner p) -> p.getRole().equals(primary.getRole())))
                .orElseThrow(() -> new NoPractitionerAvailableException(
                        "No additional practitioner is free at " + slot));
        chosen.bookSlot(slot);
        course.addAdditionalPractitioner(chosen);
        return chosen;
    }

    @Override
    public void releaseAll(TreatmentCourse course) {
        LocalDateTime slot = course.getFirstAppointment().getDateTime();
        if (course.getPrimaryPractitioner() != null) {
            course.getPrimaryPractitioner().releaseSlot(slot);
        }
        course.getAdditionalPractitioners().forEach(p -> p.releaseSlot(slot));
    }

    @Override
    public List<Practitioner> getAll() {
        return new ArrayList<>(practitioners.values());
    }
}
