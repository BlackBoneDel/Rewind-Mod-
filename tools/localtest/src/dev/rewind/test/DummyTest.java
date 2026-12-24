package dev.rewind.test;

/** Sanity check that the harness compiles and runs. */
public final class DummyTest implements Case {
    @Override
    public void run() {
        Mini.isTrue(1 + 1 == 2, "harness arithmetic");
    }
}
