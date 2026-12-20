package lhm.model;

import lhm.ocl.Ocl;
import lhm.ocl.OclConstraint;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * A client's full medical history.
 * <p>
 * The history owns its {@link MedicalRecord}s and {@link ClinicalFlag}s
 * (composition 1 to 0..*): the lists are private and are only changed through
 * {@link #addRecord(MedicalRecord)} and {@link #addFlag(ClinicalFlag)}; callers
 * only ever receive read-only views (encapsulation).
 */
public class MedicalHistory {

    private final String historyId;
    private LocalDate lastUpdated;
    private HistoryStatus status = HistoryStatus.EMPTY;
    private final List<MedicalRecord> records = new ArrayList<>();
    private final List<ClinicalFlag> flags = new ArrayList<>();

    public MedicalHistory(String historyId) {
        this.historyId = Objects.requireNonNull(historyId);
        this.lastUpdated = LocalDate.now();
    }

    /**
     * Adds a record. Duplicate record ids are ignored so that an import can be
     * repeated safely. The first record added to an EMPTY history makes it COMPLETE.
     * <pre>
     * context MedicalHistory::addRecord(r : MedicalRecord) : Boolean
     *   post RecordAddedOnce:
     *     result = self.records@pre-&gt;forAll(x | x.recordId &lt;&gt; r.recordId) and
     *     (if result
     *      then self.records-&gt;size() = self.records@pre-&gt;size() + 1 and
     *           self.records-&gt;includes(r) and self.status &lt;&gt; HistoryStatus::EMPTY
     *      else self.records = self.records@pre
     *      endif)
     * </pre>
     * This postcondition is what keeps INV-13 and INV-14 true.
     *
     * @param record the record to add
     * @return {@code true} if the record was added
     */
    public boolean addRecord(MedicalRecord record) {
        Objects.requireNonNull(record);
        List<MedicalRecord> recordsAtPre = List.copyOf(records);           // self.records@pre
        boolean idIsNew = recordsAtPre.stream()
                .allMatch(x -> !x.getRecordId().equals(record.getRecordId()));

        boolean result;
        if (!idIsNew) {
            result = false;
        } else {
            records.add(record);
            if (status == HistoryStatus.EMPTY) {
                status = HistoryStatus.COMPLETE;
            }
            lastUpdated = LocalDate.now();
            result = true;
        }

        boolean post = result == idIsNew && (result
                ? records.size() == recordsAtPre.size() + 1 && records.contains(record)
                        && status != HistoryStatus.EMPTY
                : records.equals(recordsAtPre));
        Ocl.check(OclConstraint.ADD_RECORD_POST, post, "record " + record.getRecordId() + " in " + historyId);
        return result;
    }

    /** @return a read-only list of records, oldest first */
    public List<MedicalRecord> getRecords() {
        List<MedicalRecord> sorted = new ArrayList<>(records);
        sorted.sort(Comparator.comparing(MedicalRecord::getDate));
        return Collections.unmodifiableList(sorted);
    }

    /**
     * Groups the records by treatment category, each group sorted by date
     * (scenario step 8, "grouped by category").
     *
     * @return category name mapped to its records, categories in alphabetical order
     */
    public Map<String, List<MedicalRecord>> groupByCategory() {
        return getRecords().stream()
                .collect(Collectors.groupingBy(MedicalRecord::getCategory, TreeMap::new,
                        Collectors.toList()));
    }

    /**
     * Groups the records into time intervals of whole years
     * (scenario step 8, "grouped by time interval").
     *
     * @return year mapped to the records of that year, oldest year first
     */
    public Map<Integer, List<MedicalRecord>> groupByTimeInterval() {
        return getRecords().stream()
                .collect(Collectors.groupingBy(r -> r.getDate().getYear(), TreeMap::new,
                        Collectors.toList()));
    }

    /**
     * Adds a clinical flag, ignoring a flag raised from the same record twice.
     * <pre>
     * context MedicalHistory::addFlag(f : ClinicalFlag)
     *   pre  FlagHasSource: self.records-&gt;exists(r | r.recordId = f.sourceRecordId)
     *   post FlagRecorded:  self.flags-&gt;select(x | x.type = f.type and
     *                                              x.sourceRecordId = f.sourceRecordId)-&gt;size() = 1
     * </pre>
     *
     * @param flag the flag to add
     * @throws lhm.exception.OclViolationException if PRE-13 does not hold
     */
    public void addFlag(ClinicalFlag flag) {
        Objects.requireNonNull(flag);
        Ocl.check(OclConstraint.ADD_FLAG_PRE,
                records.stream().anyMatch(r -> r.getRecordId().equals(flag.getSourceRecordId())),
                "no record " + flag.getSourceRecordId() + " in " + historyId);

        boolean alreadyFlagged = flags.stream().anyMatch(f -> sameFlag(f, flag));
        if (!alreadyFlagged) {
            flags.add(flag);
        }

        Ocl.check(OclConstraint.ADD_FLAG_POST, flags.stream().filter(x -> sameFlag(x, flag)).count() == 1,
                "flag for " + flag.getSourceRecordId() + " not recorded exactly once");
    }

    private static boolean sameFlag(ClinicalFlag a, ClinicalFlag b) {
        return a.getType() == b.getType() && Objects.equals(a.getSourceRecordId(), b.getSourceRecordId());
    }

    /** @return a read-only list of the flags raised for this history */
    public List<ClinicalFlag> getFlags() {
        return Collections.unmodifiableList(flags);
    }

    /** @return flags of one type only */
    public List<ClinicalFlag> getFlags(FlagType type) {
        return flags.stream().filter(f -> f.getType() == type).collect(Collectors.toUnmodifiableList());
    }

    /** @return number of records per source (e.g. LHM: 3, St Mary's: 2) */
    public Map<String, Long> countBySource() {
        return getRecords().stream().collect(Collectors.groupingBy(MedicalRecord::getSource,
                LinkedHashMap::new, Collectors.counting()));
    }

    public boolean isEmpty() {
        return records.isEmpty();
    }

    public String getHistoryId() {
        return historyId;
    }

    public LocalDate getLastUpdated() {
        return lastUpdated;
    }

    public HistoryStatus getStatus() {
        return status;
    }

    /**
     * Changes the status of the history.
     * <pre>
     * context MedicalHistory::setStatus(s : HistoryStatus)
     *   pre  EmptyOnlyIfNoRecords: s = HistoryStatus::EMPTY implies self.records-&gt;isEmpty()
     *   post StatusSet:            self.status = s
     * </pre>
     *
     * @throws lhm.exception.OclViolationException if PRE-14 does not hold
     */
    public void setStatus(HistoryStatus status) {
        Objects.requireNonNull(status);
        Ocl.check(OclConstraint.SET_STATUS_PRE, Ocl.implies(status == HistoryStatus.EMPTY, records.isEmpty()),
                historyId + " holds " + records.size() + " record(s) and cannot be marked EMPTY");

        this.status = status;
        this.lastUpdated = LocalDate.now();

        Ocl.check(OclConstraint.SET_STATUS_POST, this.status == status, "status not set");
    }

    @Override
    public String toString() {
        return historyId + " (" + status + ", " + records.size() + " records, " + flags.size() + " flags)";
    }
}
