package com.assessment.rebalancer.support;

import org.junit.jupiter.api.extension.ExtensionContext;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Writes the files a failing test leaves behind, in {@code target/test-artefacts/<layer>/<TestClass>/<testMethod>/}.
 * Used by the unit, API and UI test bases so every layer reports failures the same way.
 */
public final class FailureArtefacts {

    public static final Path ROOT = Path.of("target", "test-artefacts");

    private FailureArtefacts() {
    }

    /** The folder for this test, e.g. {@code target/test-artefacts/api/RebalancerApiNegativeTests/invalidAccountsAreRejected[13]}. */
    public static Path folderFor(String layer, ExtensionContext test) {
        return ROOT.resolve(layer).resolve(test.getRequiredTestClass().getSimpleName()).resolve(testName(test));
    }

    /** The test method's name, plus the run number for a parameterized test, e.g. {@code invalidPrice[2]}. */
    public static String testName(ExtensionContext test) {
        String name = test.getRequiredTestMethod().getName();
        Matcher invocation = Pattern.compile("test-template-invocation:#(\\d+)").matcher(test.getUniqueId());
        return invocation.find() ? name + "[" + invocation.group(1) + "]" : name;
    }

    /**
     * Writes {@code test-log.txt}: the test's name, any extra header lines, the failure message,
     * then the test's log under the given title.
     */
    public static void writeTestLog(Path folder, ExtensionContext test, List<String> extraHeader, String failureMessage,
                                    String logTitle, List<String> logLines) throws IOException {
        List<String> report = new ArrayList<>();
        report.add("Test: " + test.getRequiredTestClass().getSimpleName() + "." + testName(test));
        report.add("Run:  " + test.getDisplayName());
        report.addAll(extraHeader);
        report.add("");
        report.add("FAILURE");
        report.add(String.valueOf(failureMessage).strip());
        report.add("");
        report.add(logTitle);
        report.addAll(logLines);
        Files.createDirectories(folder);
        Files.write(folder.resolve("test-log.txt"), report, StandardCharsets.UTF_8);
    }

    /** Writes {@code failure-stacktrace.txt}: the full Java stack trace of the failure. */
    public static void writeStackTrace(Path folder, Throwable failure) throws IOException {
        StringWriter trace = new StringWriter();
        failure.printStackTrace(new PrintWriter(trace));
        Files.createDirectories(folder);
        Files.writeString(folder.resolve("failure-stacktrace.txt"), trace.toString(), StandardCharsets.UTF_8);
    }
}
