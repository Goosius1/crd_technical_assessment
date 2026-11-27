package com.assessment.rebalancer.ui.tests;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** UI tests for invalid accounts: the rebalance is rejected, an error is shown and no trades are shown. */
class RebalancerUiNegativeTests extends UiTestsBase {

    @Test
    void failedRebalanceAfterAddingSecurity() {
        rebalancerMainPage.addSecurity("NVDA", "10", "10", "125"); // no other security reduced to make room

        rebalancerMainPage.assertSecurityRowCount(6);
        rebalancerMainPage.assertTargetSum("110.00");
        rebalancerMainPage.assertCurrentSum("110.00");

        // Both sums are now wrong; target % is checked first.
        rebalancerMainPage.clickRebalance();

        rebalancerMainPage.assertError("Target % must sum to 100 but was 110");
        rebalancerMainPage.assertNoResults();
    }

    @Test
    void failedRebalanceAfterRemovingSecurity() {
        rebalancerMainPage.removeSecurity("HD");

        rebalancerMainPage.assertSecurityRowCount(4);
        rebalancerMainPage.assertTargetSum("80.00");
        rebalancerMainPage.assertCurrentSum("80.00");

        // Both sums are now wrong; target % is checked first.
        rebalancerMainPage.clickRebalance();

        rebalancerMainPage.assertError("Target % must sum to 100 but was 80");
        rebalancerMainPage.assertNoResults();
    }

    @ParameterizedTest(name = "{0} ticker ''{1}'' -> {2}")
    @CsvSource(delimiter = '|', value = {
            // row  | new ticker | expected error
            "MSFT   | IBM        | Duplicate ticker: IBM",
            "MSFT   | ''         | Ticker must not be blank",
    })
    void invalidTicker(String ticker, String value, String expectedError) {
        rebalancerMainPage.setTicker(ticker, value);
        rebalancerMainPage.clickRebalance();

        rebalancerMainPage.assertError(expectedError);
        rebalancerMainPage.assertNoResults();
    }

    @ParameterizedTest(name = "{0} target % ''{1}'' -> {2}")
    @CsvSource(delimiter = '|', value = {
            // row  | target % | expected error
            "IBM    | 30       | Target % must sum to 100 but was 110",
            "IBM    | 101      | Target % must be between 0 and 100 for IBM",
            "IBM    | abc      | Target % for IBM must be a number but was 'abc'",
    })
    void invalidTarget(String ticker, String value, String expectedError) {
        rebalancerMainPage.setTarget(ticker, value);
        rebalancerMainPage.clickRebalance();

        rebalancerMainPage.assertError(expectedError);
        rebalancerMainPage.assertNoResults();
    }

    @ParameterizedTest(name = "{0} current % ''{1}'' -> {2}")
    @CsvSource(delimiter = '|', value = {
            // row  | current % | expected error
            "IBM    | 20        | Current % must sum to 100 but was 110",
            "IBM    | -10       | Current % must be between 0 and 100 for IBM",
            "IBM    | 101       | Current % must be between 0 and 100 for IBM",
            "IBM    | abc       | Current % for IBM must be a number but was 'abc'",
    })
    void invalidCurrent(String ticker, String value, String expectedError) {
        rebalancerMainPage.setCurrent(ticker, value);
        rebalancerMainPage.clickRebalance();

        rebalancerMainPage.assertError(expectedError);
        rebalancerMainPage.assertNoResults();
    }

    @ParameterizedTest(name = "{0} unit price ''{1}'' -> {2}")
    @CsvSource(delimiter = '|', value = {
            // row  | unit price | expected error
            "IBM    | 0          | Unit price must be greater than zero for IBM",
            "IBM    | -150       | Unit price must be greater than zero for IBM",
            "IBM    | ''         | Unit price must be greater than zero for IBM",
    })
    void invalidPrice(String ticker, String value, String expectedError) {
        rebalancerMainPage.setPrice(ticker, value);
        rebalancerMainPage.clickRebalance();

        rebalancerMainPage.assertError(expectedError);
        rebalancerMainPage.assertNoResults();
    }

    @ParameterizedTest(name = "total assets ''{0}'' -> {1}")
    @CsvSource(delimiter = '|', value = {
            "0     | Total assets must be greater than zero",
            "-1    | Total assets must be greater than zero",
            "''    | Total assets must be greater than zero",
            "100k  | Total assets must be a number but was '100k'",
    })
    void invalidTotalAssets(String totalAssets, String expectedError) {
        rebalancerMainPage.setTotalAssets(totalAssets);
        rebalancerMainPage.clickRebalance();

        rebalancerMainPage.assertError(expectedError);
        rebalancerMainPage.assertNoResults();
    }

    /**
     * Rounding causes a cash shortfall: shares are rounded down, so when the buy divides exactly
     * but the sell rounds down, the purchase costs more than the sale raises. The account has no
     * spare cash, so the rebalance is rejected.
     */
    @Test
    void rebalanceWithCashShortfallPrevented() {
        rebalancerMainPage.setPrice("IBM", "200"); //IBM $10,000 / $200 = exactly 50 shares, ORCL rounds down to 45
        rebalancerMainPage.clickRebalance();

        //Buys cost $10,000 (50 IBM x $200), sells raise $9,900 (45 ORCL x $220): $100 short
        rebalancerMainPage.assertError("Cash shortfall not allowed: buys cost 10,000.00 but sells raise only 9,900.00");
        rebalancerMainPage.assertNoResults();
    }

    @Test
    void failedRebalanceWithBlankAccountName() {
        rebalancerMainPage.setAccountName("");
        rebalancerMainPage.clickRebalance();

        rebalancerMainPage.assertError("Account name must not be blank");
        rebalancerMainPage.assertNoResults();
    }
}
