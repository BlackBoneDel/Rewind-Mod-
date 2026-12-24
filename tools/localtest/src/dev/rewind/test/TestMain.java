package dev.rewind.test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Dependency-free test runner: discovers every class named *Test on the
 * provided classpath (directories or jars), instantiates it, and runs
 * {@link Case#run()}. Exit code 1 on any failure — CI-friendly.
 *
 * Usage: java -cp <classes> dev.rewind.test.TestMain [--only pkg.Class] [--list]
 */
public final class TestMain {

    public static void main(String[] args) throws Exception {
        String only = null;
        boolean list = false;
        for (String a : args) {
            if (a.startsWith("--only=")) {
                only = a.substring("--only=".length());
            } else if (a.equals("--only") && args.length > 1) {
                // next arg form not used; keep simple
            } else if (a.equals("--list")) {
                list = true;
            }
        }
        List<Class<?>> tests = discover();
        tests.sort(Comparator.comparing(Class::getName));
        if (list) {
            tests.forEach(t -> System.out.println(t.getName()));
            System.out.println(tests.size() + " test classes");
            return;
        }
        Mini.reset();
        int passed = 0;
        int failed = 0;
        List<String> failures = new ArrayList<>();
        long start = System.currentTimeMillis();
        for (Class<?> c : tests) {
            if (only != null && !c.getName().contains(only.replace('/', '.'))) {
                continue;
            }
            try {
                Object instance = c.getDeclaredConstructor().newInstance();
                if (instance instanceof Case kase) {
                    kase.run();
                    passed++;
                    System.out.println("PASS " + c.getName());
                } else {
                    // support classes with a public void run() too
                    Method m = c.getMethod("run");
                    m.invoke(instance);
                    passed++;
                    System.out.println("PASS " + c.getName());
                }
            } catch (Throwable t) {
                failed++;
                failures.add(c.getName() + " -> " + t);
                System.out.println("FAIL " + c.getName());
                System.out.println("     " + t);
            }
        }
        long ms = System.currentTimeMillis() - start;
        System.out.println();
        System.out.println("=== local harness: " + passed + " classes passed, "
                + failed + " failed, " + Mini.passedCount() + " assertions, " + ms + " ms ===");
        if (!failures.isEmpty()) {
            System.out.println();
            failures.forEach(f -> System.out.println("  * " + f));
        }
        System.exit(failed == 0 ? 0 : 1);
    }

    /** Discover *Test classes from the classpath entries. */
    private static List<Class<?>> discover() throws IOException {
        List<Class<?>> out = new ArrayList<>();
        String cp = System.getProperty("java.class.path");
        for (String entry : cp.split(java.io.File.pathSeparator)) {
            if (entry == null || entry.isBlank()) {
                continue;
            }
            Path p = Path.of(entry);
            if (Files.isDirectory(p)) {
                try (var walk = Files.walk(p)) {
                    walk.filter(f -> f.getFileName().toString().endsWith("Test.class"))
                            .filter(f -> !f.getFileName().toString().contains("$"))
                            .forEach(f -> {
                                String rel = p.relativize(f).toString()
                                        .replace(".class", "").replace(java.io.File.separatorChar, '.');
                                try {
                                    Class<?> c = Class.forName(rel);
                                    if (!java.lang.reflect.Modifier.isAbstract(c.getModifiers())) {
                                        out.add(c);
                                    }
                                } catch (Throwable ignored) {
                                    // class that can't load (missing dep): skip
                                }
                            });
                }
            } else if (entry.endsWith(".jar") && Files.exists(p)) {
                try (var jar = new java.util.jar.JarFile(p.toFile())) {
                    var e = jar.entries();
                    while (e.hasMoreElements()) {
                        String n = e.nextElement().getName();
                        if (n.endsWith("Test.class") && !n.contains("$")) {
                            String cls = n.replace(".class", "").replace('/', '.');
                            try {
                                Class<?> c = Class.forName(cls);
                                if (!java.lang.reflect.Modifier.isAbstract(c.getModifiers())) {
                                    out.add(c);
                                }
                            } catch (Throwable ignored) {
                                // skip unloadable
                            }
                        }
                    }
                }
            }
        }
        return out;
    }
}
