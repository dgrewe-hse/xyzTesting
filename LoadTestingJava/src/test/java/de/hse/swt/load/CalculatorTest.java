package de.hse.swt.load;

import de.hse.swt.load.Calculator.Operation;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for the calculation rules behind the API: no HTTP, no server.
 * Equivalence classes per operation (positive, negative, mixed, single value) plus the two
 * invalid inputs the API maps to 422 (empty list, division by zero).
 */
class CalculatorTest {

    @ParameterizedTest(name = "{0} {1} = {2}")
    @CsvSource(delimiter = ';', value = {
            "ADD;      1 2 3;    6",
            "ADD;      -1 -2;    -3",
            "ADD;      5;        5",
            "SUBTRACT; 10 3 2;   5",
            "SUBTRACT; -1 -1;    0",
            "MULTIPLY; 2 3 4;    24",
            "MULTIPLY; -2 3;     -6",
            "DIVIDE;   100 4 5;  5",
            "DIVIDE;   -9 3;     -3",
            "DIVIDE;   1 4;      0.25"
    })
    void calculatesLeftToRight(Operation operation, String numbers, double expected) {
        assertEquals(expected, Calculator.calculate(operation, parse(numbers)), 1e-9);
    }

    @Test
    void divisionByZeroIsRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> Calculator.calculate(Operation.DIVIDE, List.of(1.0, 0.0)));
        assertEquals("division by zero", e.getMessage());
    }

    @Test
    void emptyNumbersAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> Calculator.calculate(Operation.ADD, List.of()));
    }

    @Test
    void nullNumbersAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> Calculator.calculate(Operation.ADD, null));
    }

    private static List<Double> parse(String numbers) {
        return Arrays.stream(numbers.trim().split("\\s+")).map(Double::valueOf).toList();
    }
}
