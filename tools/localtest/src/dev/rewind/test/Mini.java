package dev.rewind.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Tiny assertion toolkit (JUnit-free). Each passing check prints a dot;
 * failures throw AssertionError with a precise label, so the runner can
 * attribute them to the right test.
 */
public final class Mini {

    private static final List<String> PASSED = new ArrayList<>();

    private Mini() {
    }

    public static void isTrue(boolean condition, String label) {
        if (!condition) {
            fail(label);
        }
        pass(label);
    }

    public static void isTrue(BooleanSupplier condition, String label) {
        isTrue(condition.getAsBoolean(), label);
    }

    public static void eq(Object expected, Object actual, String label) {
        if (expected == null ? actual == null : expected.equals(actual)) {
            pass(label);
        } else {
            fail(label + " [expected=" + expected + ", actual=" + actual + "]");
        }
    }

    public static void eqLong(long expected, long actual, String label) {
        if (expected == actual) {
            pass(label);
        } else {
            fail(label + " [expected=" + expected + ", actual=" + actual + "]");
        }
    }

    public static void near(double expected, double actual, double epsilon, String label) {
        if (Math.abs(expected - actual) <= epsilon) {
            pass(label);
        } else {
            fail(label + " [expected=" + expected + "±" + epsilon + ", actual=" + actual + "]");
        }
    }

    public static void gt(double value, double floor, String label) {
        if (value > floor) {
            pass(label);
        } else {
            fail(label + " [value=" + value + " not > " + floor + "]");
        }
    }

    public static void lt(double value, double ceiling, String label) {
        if (value < ceiling) {
            pass(label);
        } else {
            fail(label + " [value=" + value + " not < " + ceiling + "]");
        }
    }

    public static void contains(String haystack, String needle, String label) {
        if (haystack != null && haystack.contains(needle)) {
            pass(label);
        } else {
            fail(label + " [missing '" + needle + "' in: " + haystack + "]");
        }
    }

    public static void notContains(String haystack, String needle, String label) {
        if (haystack == null || !haystack.contains(needle)) {
            pass(label);
        } else {
            fail(label + " [forbidden '" + needle + "' present]");
        }
    }

    /** A task that may throw any exception (so tests can assert checked ones). */
    public interface ThrowingRunnable {
        void run() throws Exception;
    }

    public static void throwsA(ThrowingRunnable r, Class<? extends Exception> type, String label) {
        try {
            r.run();
            fail(label + " [no exception thrown]");
        } catch (AssertionError e) {
            throw e;
        } catch (Exception actual) {
            if (type.isInstance(actual)) {
                pass(label);
            } else {
                fail(label + " [wrong exception " + actual.getClass().getName() + ": "
                        + actual.getMessage() + "]");
            }
        }
    }

    public static void pass(String label) {
        PASSED.add(label);
    }

    public static void fail(String label) {
        throw new AssertionError("ASSERT: " + label);
    }

    public static int passedCount() {
        return PASSED.size();
    }

    public static void reset() {
        PASSED.clear();
    }
}
