package com.studio.controllerbridge;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public class TestRunner {
    public static void main(String[] args) throws Exception {
        Class<?>[] classes = new Class<?>[] {
            RuleEvaluatorTest.class,
            CodeGeneratorTest.class
        };
        int passed = 0;
        int failed = 0;
        List<String> failures = new ArrayList<String>();
        for (Class<?> cls : classes) {
            Object instance = cls.newInstance();
            Method[] methods = cls.getDeclaredMethods();
            for (Method m : methods) {
                if (!m.getName().startsWith("test")) continue;
                try {
                    m.invoke(instance);
                    passed++;
                    System.out.println("PASS " + cls.getSimpleName() + "." + m.getName());
                } catch (Throwable t) {
                    failed++;
                    Throwable cause = t.getCause() != null ? t.getCause() : t;
                    String msg = "FAIL " + cls.getSimpleName() + "." + m.getName() + ": " + cause;
                    failures.add(msg);
                    System.out.println(msg);
                }
            }
        }
        System.out.println("TOTAL " + passed + " passed, " + failed + " failed");
        for (String f : failures) System.err.println(f);
        if (failed > 0) System.exit(1);
    }

    static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new RuntimeException(msg);
    }

    static void assertEquals(float expected, float actual, float eps, String msg) {
        if (Math.abs(expected - actual) > eps) throw new RuntimeException(msg + " expected=" + expected + " actual=" + actual);
    }

    static void assertEquals(String expected, String actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new RuntimeException(msg + " expected=" + expected + " actual=" + actual);
        }
    }

    static void assertContains(String haystack, String needle, String msg) {
        if (haystack == null || haystack.indexOf(needle) < 0) throw new RuntimeException(msg + " missing: " + needle);
    }
}
