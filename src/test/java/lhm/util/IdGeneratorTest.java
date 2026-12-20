package lhm.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Unit tests for {@link IdGenerator}. */
@DisplayName("IdGenerator")
class IdGeneratorTest {

    @Test
    @DisplayName("each prefix has its own counter, padded to 3 digits")
    void separateCounters() {
        IdGenerator ids = new IdGenerator();
        assertEquals("P001", ids.next("P"));
        assertEquals("P002", ids.next("P"));
        assertEquals("TC001", ids.next("TC"));
    }

    @Test
    @DisplayName("reserve() skips numbers already used, but never goes backwards")
    void reserve() {
        IdGenerator ids = new IdGenerator();
        ids.reserve("P", 2);
        assertEquals("P003", ids.next("P"));
        ids.reserve("P", 1);
        assertEquals("P004", ids.next("P"));
    }
}
