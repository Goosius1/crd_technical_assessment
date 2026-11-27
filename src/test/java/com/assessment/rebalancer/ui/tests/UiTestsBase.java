package com.assessment.rebalancer.ui.tests;

import com.assessment.rebalancer.ui.pages.RebalancerMainPage;
import com.assessment.rebalancer.support.FailureArtefacts;
import com.assessment.rebalancer.support.TestLog;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Tracing;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.nio.file.Path;
import java.util.List;

/**
 * Tests the web app already running at {@code -DbaseUrl} (default http://localhost:8080): start it first with
 * run-web-application-windows.bat or run-web-application-linux.sh. Opens a browser for each test class and a fresh
 * page for each test. Options: {@code -Dbrowser=chromium|firefox|webkit}, {@code -Dheadless=true}, {@code -DslowMo=500}.
 * On failure, artifacts are saved to {@code target/test-artefacts/ui/<TestClass>/<testMethod>/}.
 */
@Tag("ui")
public abstract class UiTestsBase {

    private static final String BASE_URL = System.getProperty("baseUrl", "http://localhost:8080");

    private static Playwright playwright;
    private static Browser browser;

    private BrowserContext context;
    private boolean tracing;
    private TestLog log;
    protected RebalancerMainPage rebalancerMainPage;

    /**
     * Saves the log, a screenshot and the trace while the page is still open, before {@link #closeContext()} runs, to
     * {@code target/test-artefacts/ui/<TestClass>/<testMethod>/}. Each run of a parameterized test
     * gets its own folder, e.g. {@code invalidPrice[2]}.
     */
    @RegisterExtension
    final AfterTestExecutionCallback saveArtifactsOnFailure = extensionContext -> {
        if (extensionContext.getExecutionException().isPresent()) {
            Path folder = FailureArtefacts.folderFor("ui", extensionContext);
            Throwable failure = extensionContext.getExecutionException().get();
            FailureArtefacts.writeTestLog(folder, extensionContext,
                    List.of("Browser: " + System.getProperty("browser", "chromium"),
                            "Page:    " + rebalancerMainPage.page().url()),
                    withoutCallLog(failure.getMessage()), "STEPS (time since test start)", log.lines());
            FailureArtefacts.writeStackTrace(folder, failure);
            rebalancerMainPage.page().screenshot(new Page.ScreenshotOptions()
                    .setPath(folder.resolve("failure-screengrab.png")).setFullPage(true));
            context.tracing().stop(new Tracing.StopOptions().setPath(folder.resolve("trace.zip")));
            tracing = false;
        }
    };

    /** ObviouslPlaywright appends a "Call log" with the page's HTML internals; keep only the Expected/Received part. */
    private static String withoutCallLog(String message) {
        String text = String.valueOf(message);
        int callLog = text.indexOf("Call log:");
        return (callLog >= 0 ? text.substring(0, callLog) : text).strip();
    }

    @BeforeAll
    static void startBrowser() {
        verifyAppIsRunning();
        playwright = Playwright.create();
        BrowserType.LaunchOptions options = new BrowserType.LaunchOptions()
                .setHeadless(isBrowserHeadless())
                .setSlowMo(Double.parseDouble(System.getProperty("slowMo", "0")));
        browser = switch (System.getProperty("browser", "chromium")) {
            case "firefox" -> playwright.firefox().launch(options);
            case "webkit" -> playwright.webkit().launch(options);
            default -> playwright.chromium().launch(options);
        };
    }

    /** Fails the test class straight away, with instructions, if the app has not been started. */
    private static void verifyAppIsRunning() {
        try {
            HttpResponse<Void> response = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build()
                    .send(HttpRequest.newBuilder(URI.create(BASE_URL + "/api/health")).build(),
                            HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() == 200) {
                return;
            }
        } catch (IOException e) {
            // not running: reported below
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new IllegalStateException("The web application is not running at " + BASE_URL
                + ". Start it first with run-web-application-windows.bat (Windows) or "
                + "run-web-application-linux.sh (macOS/Linux), then run the UI tests again.");
    }

    /**
     * Tests open a visible browser window by default. They run headless when {@code -Dheadless=true}
     * is set, or on a CI server (which sets the {@code CI} environment variable and has no screen).
     */
    private static boolean isBrowserHeadless() {
        String setting = System.getProperty("headless");
        if (setting != null && !setting.isBlank()) {
            return Boolean.parseBoolean(setting);
        }
        return System.getenv("CI") != null;
    }

    @AfterAll
    static void stopBrowser() {
        if (playwright != null) {
            playwright.close();
        }
    }

    @BeforeEach
    void openPage() {
        context = browser.newContext(new Browser.NewContextOptions().setBaseURL(BASE_URL));
        context.tracing().start(new Tracing.StartOptions().setScreenshots(true).setSnapshots(true).setSources(true));
        tracing = true;
        log = new TestLog();
        Page page = context.newPage();
        rebalancerMainPage = new RebalancerMainPage(page, log);
        rebalancerMainPage.open();
    }

    @AfterEach
    void closeContext() {
        if (tracing) {
            context.tracing().stop();
        }
        context.close();
    }
}
