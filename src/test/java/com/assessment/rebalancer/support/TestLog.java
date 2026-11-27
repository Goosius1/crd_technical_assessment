package com.assessment.rebalancer.support;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What happened during one test, with each line timed from the start of the test. Written to test-log.txt on failure. */
public class TestLog {

    private final long startNanos = System.nanoTime();
    private final List<String> lines = new ArrayList<>();

    public synchronized void add(String message) {
        double seconds = (System.nanoTime() - startNanos) / 1_000_000_000.0;
        lines.add(String.format(Locale.ROOT, "[%7.3fs] %s", seconds, message));
    }

    public synchronized List<String> lines() {
        return List.copyOf(lines);
    }
}
