package lhm.util;

import java.util.HashMap;
import java.util.Map;

/**
 * Generates readable, sequential ids such as "P001" or "TC003".
 * One instance is shared by the services of a system, so ids are unique
 * within that system and tests can start from a fresh generator.
 */
public class IdGenerator {

    private final Map<String, Integer> counters = new HashMap<>();

    /**
     * @param prefix id prefix, e.g. "P" for patients
     * @return the next id for that prefix
     */
    public synchronized String next(String prefix) {
        int value = counters.merge(prefix, 1, Integer::sum);
        return String.format("%s%03d", prefix, value);
    }

    /**
     * Makes sure future ids for a prefix are higher than an id loaded from
     * seed data, so a seeded "P002" is never generated again.
     */
    public synchronized void reserve(String prefix, int used) {
        counters.merge(prefix, used, Math::max);
    }
}
