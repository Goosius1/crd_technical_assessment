package com.assessment.rebalancer.api;

import com.microsoft.playwright.APIResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** API tests for invalid requests: the server rejects them with the right status and a clear error. */
class RebalancerApiNegativeTests extends ApiTestsBase {

    // ------------------------------------------------------------------ invalid accounts (400)

    static Stream<Arguments> invalidAccounts() {
        return Stream.of(
                invalid("current % sums to 110", account -> setSecurityRowInAccount(account, 0, "IBM", 20, 20, 150),
                        "Current % must sum to 100 but was 110"),
                invalid("target % sums to 120", account -> setSecurityRowInAccount(account, 0, "IBM", 40, 10, 150),
                        "Target % must sum to 100 but was 120"),
                invalid("target % sums to 80", account -> setSecurityRowInAccount(account, 0, "IBM", 0, 10, 150),
                        "Target % must sum to 100 but was 80"),
                invalid("zero price", account -> setSecurityRowInAccount(account, 0, "IBM", 20, 10, 0),
                        "Unit price must be greater than zero for IBM"),
                invalid("missing price", account -> setSecurityRowInAccount(account, 0, "IBM", 20, 10, null),
                        "Unit price must be greater than zero for IBM"),
                invalid("target above 100", account -> setSecurityRowInAccount(account, 0, "IBM", 101, 10, 150),
                        "Target % must be between 0 and 100 for IBM"),
                invalid("negative current %", account -> {
                            setSecurityRowInAccount(account, 0, "IBM", 20, -10, 150);
                            setSecurityRowInAccount(account, 2, "ORCL", 20, 50, 220);
                        },
                        "Current % must be between 0 and 100 for IBM"),
                invalid("duplicate ticker", account -> setSecurityRowInAccount(account, 1, "ibm", 20, 20, 90),
                        "Duplicate ticker: IBM"),
                invalid("blank ticker", account -> setSecurityRowInAccount(account, 1, " ", 20, 20, 90),
                        "Ticker must not be blank"),
                invalid("no securities", account -> account.put("securities", List.of()),
                        "At least one security is required"),
                invalid("blank account name", account -> account.put("accountName", ""),
                        "Account name must not be blank"),
                invalid("zero total assets", account -> account.put("totalAssets", 0),
                        "Total assets must be greater than zero"),
                invalid("missing total assets", account -> account.remove("totalAssets"),
                        "Total assets must be greater than zero"),

                // rounding causes a cash shortfall: shares are rounded down, so when the buy divides exactly
                // but the sell rounds down, the purchase costs more than the sale raises
                // IBM buy $10,000 / $200 = 50 exactly = $10,000; ORCL sell $10,000 / $220 = 45.45 -> 45 = $9,900
                invalid("rounding causes cash shortfall", account -> setSecurityRowInAccount(account, 0, "IBM", 20, 10, 200),
                        "Cash shortfall not allowed: buys cost 10,000.00 but sells raise only 9,900.00"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidAccounts")
    void invalidAccountsAreRejected(String description, Map<String, Object> account, String expectedError) {
        APIResponse response = sendRebalanceRequest(account);

        assertEquals(400, response.status());
        assertEquals(expectedError, error(response));
    }

    // ------------------------------------------------------------------ bad requests

    @Test
    void malformedJson() {
        APIResponse response = sendPostRequest("/api/rebalance", "application/json", "{\"accountName\": \"ABC\", ");

        assertEquals(400, response.status());
        assertTrue(error(response).startsWith("Invalid JSON"), "Error should say the JSON is invalid, but was: " + error(response));
    }

    @Test
    void nonNumericValue() {
        Map<String, Object> account = briefAccount();
        account.put("totalAssets", "100k");
        APIResponse response = sendRebalanceRequest(account);

        assertEquals(400, response.status());
        assertTrue(error(response).startsWith("Invalid JSON"), "Error should say the JSON is invalid, but was: " + error(response));
    }

    @Test
    void wrongContentType() {
        APIResponse response = sendPostRequest("/api/rebalance", "text/plain", "accountName,ABC");

        assertEquals(415, response.status());
    }

    @Test
    void getNotAllowed() {
        APIResponse response = sendGetRequest("/api/rebalance");

        assertEquals(405, response.status());
        assertEquals("POST", response.headers().get("allow"));
    }

    @Test
    void unknownPath() {
        assertEquals(404, sendGetRequest("/api/does-not-exist").status());
    }

    // ------------------------------------------------------------------ helpers

    /** The brief's account with one change applied, plus the error it should be rejected with. */
    private static Arguments invalid(String description, Consumer<Map<String, Object>> change, String expectedError) {
        Map<String, Object> account = briefAccount();
        change.accept(account);
        return Arguments.of(description, account, expectedError);
    }
}
