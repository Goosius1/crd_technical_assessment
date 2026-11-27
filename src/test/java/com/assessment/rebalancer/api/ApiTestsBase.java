package com.assessment.rebalancer.api;

import com.assessment.rebalancer.support.FailureArtefacts;
import com.assessment.rebalancer.support.TestLog;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.microsoft.playwright.APIRequest;
import com.microsoft.playwright.APIRequestContext;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.options.RequestOptions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sends real HTTP requests, with Playwright's request client (no browser), to the web app already running at
 * {@code -DbaseUrl} (default http://localhost:8080). Start it first with run-web-application-windows.bat or
 * run-web-application-linux.sh.
 *
 * <p>Every request and response is logged. When a test fails, {@code test-log.txt} (the failure and every
 * request/response) and {@code failure-stacktrace.txt} are saved to
 * {@code target/test-artefacts/api/<TestClass>/<testMethod>/}.
 */
@Tag("api")
public abstract class ApiTestsBase {

    private static final String BASE_URL = System.getProperty("baseUrl", "http://localhost:8080");
    private static final Gson GSON = new Gson();

    private static Playwright playwright;
    private static APIRequestContext api;
    private static TestLog log;

    /** Saves the request/response log and the stack trace when a test fails. */
    @RegisterExtension
    final AfterTestExecutionCallback saveArtifactsOnFailure = extensionContext -> {
        if (extensionContext.getExecutionException().isPresent()) {
            Path folder = FailureArtefacts.folderFor("api", extensionContext);
            Throwable failure = extensionContext.getExecutionException().get();
            FailureArtefacts.writeTestLog(folder, extensionContext, List.of("Base URL: " + BASE_URL),
                    failure.getMessage(), "REQUESTS AND RESPONSES (time since test start)", log.lines());
            FailureArtefacts.writeStackTrace(folder, failure);
        }
    };

    @BeforeEach
    void startLog() {
        log = new TestLog();
    }

    @BeforeAll
    static void connectToApp() {
        playwright = Playwright.create();
        api = playwright.request().newContext(new APIRequest.NewContextOptions().setBaseURL(BASE_URL));
        checkAppIsRunning();
    }

    /** Fails the test class straight away, with instructions, if the app has not been started. */
    private static void checkAppIsRunning() {
        try {
            if (api.get("/api/health").status() == 200) {
                return;
            }
        } catch (PlaywrightException e) {
            // not running: reported below
        }
        throw new IllegalStateException("The web application is not running at " + BASE_URL
                + ". Start it first with run-web-application-windows.bat (Windows) or "
                + "run-web-application-linux.sh (macOS/Linux), then run the API tests again.");
    }

    @AfterAll
    static void disconnect() {
        if (api != null) {
            api.dispose();
        }
        if (playwright != null) {
            playwright.close();
        }
    }

    // ------------------------------------------------------------------ building requests

    /** The brief's account ABC as a JSON-like map. Each call returns a new copy that the test can change. */
    protected static Map<String, Object> briefAccount() {
        Map<String, Object> account = new LinkedHashMap<>();
        account.put("accountName", "ABC");
        account.put("totalAssets", 100000);

        List<Map<String, Object>> securities = new ArrayList<>();
        securities.add(row("IBM", 20, 10, 150));
        securities.add(row("MSFT", 20, 20, 90));
        securities.add(row("ORCL", 20, 30, 220));
        securities.add(row("AAPL", 20, 20, 450));
        securities.add(row("HD", 20, 20, 70));
        account.put("securities", securities);
        return account;
    }

    /**
     * Replaces the security row at {@code rowIndex} (0 = first) in the account.
     * A {@code null} value leaves that field out of the request.
     */
    @SuppressWarnings("unchecked")
    protected static void setSecurityRowInAccount(Map<String, Object> account, int rowIndex, String ticker,
                                                  Number target, Number current, Number price) {
        ((List<Map<String, Object>>) account.get("securities")).set(rowIndex, row(ticker, target, current, price));
    }

    private static Map<String, Object> row(String ticker, Number target, Number current, Number price) {
        Map<String, Object> row = new LinkedHashMap<>();
        putIfPresent(row, "ticker", ticker);
        putIfPresent(row, "targetPercent", target);
        putIfPresent(row, "currentPercent", current);
        putIfPresent(row, "unitPrice", price);
        return row;
    }

    private static void putIfPresent(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    protected static APIResponse sendRebalanceRequest(Map<String, Object> account) {
        return sendPostRequest("/api/rebalance", "application/json", GSON.toJson(account));
    }

    /** Sends a POST with the given body as-is, so tests can send malformed or non-JSON requests. */
    protected static APIResponse sendPostRequest(String path, String contentType, String body) {
        log.add("POST " + path + "  (" + contentType + ")  request: " + body);
        APIResponse response = api.post(path, RequestOptions.create().setHeader("Content-Type", contentType).setData(body));
        logResponse(response);
        return response;
    }

    protected static APIResponse sendGetRequest(String path) {
        log.add("GET " + path);
        APIResponse response = api.get(path);
        logResponse(response);
        return response;
    }

    private static void logResponse(APIResponse response) {
        log.add("  -> " + response.status() + "  response: " + response.text());
    }

    // ------------------------------------------------------------------ reading responses

    protected static JsonObject json(APIResponse response) {
        return JsonParser.parseString(response.text()).getAsJsonObject();
    }

    protected static String error(APIResponse response) {
        return json(response).get("error").getAsString();
    }

}
