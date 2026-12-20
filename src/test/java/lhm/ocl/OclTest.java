package lhm.ocl;

import lhm.exception.LHMException;
import lhm.exception.OclViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for the OCL runtime checker {@link Ocl} and the catalogue {@link OclConstraint}. */
@DisplayName("OCL checker and catalogue")
class OclTest {

    @Test
    @DisplayName("check() does nothing when the constraint holds")
    void holds() {
        assertDoesNotThrow(() -> Ocl.check(OclConstraint.START_PRE, true, "ok"));
    }

    @Test
    @DisplayName("check() throws OclViolationException naming the constraint when it does not hold")
    void violated() {
        OclViolationException e = assertThrows(OclViolationException.class,
                () -> Ocl.check(OclConstraint.START_PRE, false, "course TC9 is CANCELLED"));
        assertSame(OclConstraint.START_PRE, e.getConstraint());
        assertTrue(e.getMessage().contains("pre PRE-06 ReadyToStart violated: course TC9 is CANCELLED"));
        assertInstanceOf(LHMException.class, e, "an OCL violation is a business-rule failure");
    }

    @ParameterizedTest(name = "{0} implies {1} = {2}")
    @CsvSource({"true,true,true", "true,false,false", "false,true,true", "false,false,true"})
    @DisplayName("implies() follows the OCL truth table")
    void impliesTruthTable(boolean a, boolean b, boolean expected) {
        assertEquals(expected, Ocl.implies(a, b));
    }

    @Test
    @DisplayName("the catalogue holds 15 invariants, 13 preconditions and 15 postconditions")
    void catalogueSize() {
        long inv = Arrays.stream(OclConstraint.values()).filter(c -> c.kind() == OclKind.INVARIANT).count();
        long pre = Arrays.stream(OclConstraint.values()).filter(c -> c.kind() == OclKind.PRECONDITION).count();
        long post = Arrays.stream(OclConstraint.values()).filter(c -> c.kind() == OclKind.POSTCONDITION).count();
        assertEquals(15, inv);
        assertEquals(13, pre);
        assertEquals(15, post);
    }

    @Test
    @DisplayName("every constraint id is unique")
    void uniqueIds() {
        Set<String> ids = Arrays.stream(OclConstraint.values()).map(OclConstraint::id).collect(Collectors.toSet());
        assertEquals(OclConstraint.values().length, ids.size());
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(OclConstraint.class)
    @DisplayName("every constraint is well formed: id prefix matches its kind, it has a rule and OCL text")
    void wellFormed(OclConstraint c) {
        String prefix = switch (c.kind()) {
            case INVARIANT -> "INV-";
            case PRECONDITION -> "PRE-";
            case POSTCONDITION -> "POST-";
        };
        assertTrue(c.id().startsWith(prefix), c.id());
        assertTrue(c.rule().startsWith("BR-"), c.rule());
        assertFalse(c.expression().isBlank());
        assertTrue(c.toOcl().contains("context " ), c.toOcl());
        assertTrue(c.toOcl().contains(c.kind().keyword() + " " ), c.toOcl());
    }
}
