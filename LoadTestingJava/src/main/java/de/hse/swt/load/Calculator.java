package de.hse.swt.load;

import java.util.List;

/**
 * The same four operations as in CalculatorJava, applied left to right on a list of numbers.
 * Kept free of HTTP so that it can be unit tested on its own.
 */
public final class Calculator {

    public enum Operation { ADD, SUBTRACT, MULTIPLY, DIVIDE }

    private Calculator() {
    }

    public static double calculate(Operation operation, List<Double> numbers) {
        if (numbers == null || numbers.isEmpty()) {
            throw new IllegalArgumentException("numbers must not be empty");
        }
        double result = numbers.get(0);
        for (int i = 1; i < numbers.size(); i++) {
            double n = numbers.get(i);
            switch (operation) {
                case ADD -> result += n;
                case SUBTRACT -> result -= n;
                case MULTIPLY -> result *= n;
                case DIVIDE -> {
                    if (n == 0.0) {
                        throw new IllegalArgumentException("division by zero");
                    }
                    result /= n;
                }
                default -> throw new IllegalStateException("unknown operation " + operation);
            }
        }
        return result;
    }
}
