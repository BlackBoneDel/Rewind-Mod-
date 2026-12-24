package dev.rewind.test;

/**
 * Minimal test interface for the dependency-free harness. Every test class
 * implements {@link Case#run()}; failures are reported via
 * {@link Mini#fail(String)} which throws AssertionError.
 */
public interface Case {
    void run() throws Exception;
}
