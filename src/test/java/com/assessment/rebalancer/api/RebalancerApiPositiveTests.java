package com.assessment.rebalancer.api;

import com.google.gson.JsonObject;
import com.microsoft.playwright.APIResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** API tests for valid requests: the server answers 200 with the correct trades. */
class RebalancerApiPositiveTests extends ApiTestsBase {

    @Test
    void successfulRebalanceInBriefScenario() {
        APIResponse response = sendRebalanceRequest(briefAccount());

        assertEquals(200, response.status());

        JsonObject body = json(response);
        assertEquals("ABC", body.get("accountName").getAsString());
        assertEquals(5, body.getAsJsonArray("orders").size());
        assertSecurityRowInResponseBody(response, 0, "IBM", "-10", "BUY", 66, "9900", "19.90", "-0.10");
        assertSecurityRowInResponseBody(response, 1, "MSFT", "0", "HOLD", 0, "0", "20.00", "0.00");
        assertSecurityRowInResponseBody(response, 2, "ORCL", "10", "SELL", 45, "9900", "20.10", "0.10");
        assertSecurityRowInResponseBody(response, 3, "AAPL", "0", "HOLD", 0, "0", "20.00", "0.00");
        assertSecurityRowInResponseBody(response, 4, "HD", "0", "HOLD", 0, "0", "20.00", "0.00");
        assertEquals(66, body.get("totalSharesToBuy").getAsLong());
        assertEquals(45, body.get("totalSharesToSell").getAsLong());
        assertNumber("9900", body, "totalBuyValue");
        assertNumber("9900", body, "totalSellValue");
        assertNumber("0", body, "netCashFlow");
    }

    @Test
    void tickersAreNormalised() {
        Map<String, Object> account = briefAccount();
        setSecurityRowInAccount(account, 0, "  ibm ", 20, 10, 150);
        APIResponse response = sendRebalanceRequest(account);

        assertEquals(200, response.status());

        assertSecurityRowInResponseBody(response, 0, "IBM", "-10", "BUY", 66, "9900", "19.90", "-0.10");
    }

    @Test
    void successfulRebalanceWithDecimalValues() {
        Map<String, Object> account = briefAccount();
        setSecurityRowInAccount(account, 0, "IBM", 20.25, 9.5, 150.50);
        setSecurityRowInAccount(account, 2, "ORCL", 19.75, 30.5, 220);
        APIResponse response = sendRebalanceRequest(account);

        assertEquals(200, response.status());

        assertSecurityRowInResponseBody(response, 0, "IBM", "-10.75", "BUY", 71, "10685.50", "20.1855", "-0.0645");
        assertSecurityRowInResponseBody(response, 2, "ORCL", "10.75", "SELL", 48, "10560", "19.94", "0.19");
    }

    @Test
    void apiHealthIsOk() {
        APIResponse response = sendGetRequest("/api/health");

        assertEquals(200, response.status());
        assertEquals("UP", json(response).get("status").getAsString());
    }

    // ------------------------------------------------------------------ helpers

    /** Checks every field of the security row at {@code rowIndex} (0 = first) in the response's orders. */
    private static void assertSecurityRowInResponseBody(APIResponse response, int rowIndex, String ticker,
                                                        String targetVariance, String action, long shares,
                                                        String tradeValue, String percentAfterTrade,
                                                        String varianceAfterTrade) {
        JsonObject order = json(response).getAsJsonArray("orders").get(rowIndex).getAsJsonObject();
        assertEquals(ticker, order.get("ticker").getAsString());
        assertNumber(targetVariance, order, "targetVariance");
        assertEquals(action, order.get("action").getAsString());
        assertEquals(shares, order.get("quantity").getAsLong());
        assertNumber(tradeValue, order, "tradeValue");
        assertNumber(percentAfterTrade, order, "percentAfterTrade");
        assertNumber(varianceAfterTrade, order, "targetVarianceAfterTrade");
    }

    /** Compares a JSON number numerically, so 19.9000 equals 19.90. */
    private static void assertNumber(String expected, JsonObject json, String field) {
        BigDecimal actual = json.get(field).getAsBigDecimal();
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> field + " should be " + expected + " but was " + actual + ". JSON: " + json);
    }
}
