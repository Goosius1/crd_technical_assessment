package com.assessment.rebalancer.service;

import com.assessment.rebalancer.domain.RebalanceResult;
import com.assessment.rebalancer.domain.Security;
import com.assessment.rebalancer.domain.TradeAction;
import com.assessment.rebalancer.domain.TradeOrder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static com.assessment.rebalancer.service.TestAccounts.brief;
import static com.assessment.rebalancer.service.TestAccounts.security;
import static com.assessment.rebalancer.service.TestAccounts.request;
import static com.assessment.rebalancer.service.TestAccounts.withRow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Unit tests for valid accounts: the rebalance succeeds and the trades are correct. */
class RebalancerServicePositiveTests extends UnitTestsBase {

    // ================================================================== brief scenario

    @ParameterizedTest(name = "{0}: {1} {2} shares")
    @CsvSource({
            // ticker, action, shares
            "IBM,  BUY,  66",   // $10,000 / $150 = 66.67 -> rounded down to 66
            "MSFT, HOLD, 0",
            "ORCL, SELL, 45",   // $10,000 / $220 = 45.45 -> rounded down to 45
            "AAPL, HOLD, 0",
            "HD,   HOLD, 0"
    })
    void briefScenarioSharesToBuyOrSell(String ticker, TradeAction expectedAction, long expectedShares) {
        TradeOrder order = rebalance("100000", brief()).orderFor(ticker);

        assertEquals(expectedAction, order.action(), "action for " + ticker);
        assertEquals(expectedShares, order.quantity(), "shares for " + ticker);
    }

    @ParameterizedTest(name = "{0}: {1}% after trade, variance {2}")
    @CsvSource({
            // ticker, current % after trade, target variance after trade
            "IBM,  19.90, -0.10",
            "MSFT, 20.00,  0.00",
            "ORCL, 20.10,  0.10",
            "AAPL, 20.00,  0.00",
            "HD,   20.00,  0.00"
    })
    void briefScenarioPercentAndVarianceAfterTrade(String ticker, String expectedPercent, String expectedVariance) {
        TradeOrder order = rebalance("100000", brief()).orderFor(ticker);

        assertNumber(expectedPercent, order.percentAfterTrade(), "current % after trade for " + ticker);
        assertNumber(expectedVariance, order.targetVarianceAfterTrade(), "target variance after trade for " + ticker);
    }

    @Test
    void briefScenarioTotals() {
        RebalanceResult result = rebalance("100000", brief());

        assertEquals(66, result.totalSharesToBuy(), "number of shares to buy");
        assertEquals(45, result.totalSharesToSell(), "number of shares to sell");
        assertNumber("0", result.netCashFlow(), "net cash");
    }

    // ================================================================== rounding

    @Test
    void roundingLeavesCashOver() {
        // IBM buy:  $10,000 / $150 = 66.67 -> 66 = $9,900
        // ORCL sell: $10,000 / $200 = 50 exactly  = $10,000  -> $100 left over
        RebalanceResult result = rebalance("100000", withRow(2, security("ORCL", "20", "30", "200")));

        assertOrder(result, "IBM", TradeAction.BUY, 66, "9900", "19.90", "-0.10");
        assertOrder(result, "ORCL", TradeAction.SELL, 50, "10000", "20.00", "0.00");
        assertEquals(66, result.totalSharesToBuy());
        assertEquals(50, result.totalSharesToSell());
        assertNumber("100", result.netCashFlow(), "net cash");
    }

    @Test
    void alreadyBalancedAccountHasNoTrades() {
        List<Security> securities = brief();
        securities.set(0, security("IBM", "20", "20", "150"));
        securities.set(2, security("ORCL", "20", "20", "220"));

        RebalanceResult result = rebalance("100000", securities);

        for (String ticker : List.of("IBM", "MSFT", "ORCL", "AAPL", "HD")) {
            assertOrder(result, ticker, TradeAction.HOLD, 0, "0", "20.00", "0.00");
        }
        assertEquals(0, result.totalSharesToBuy());
        assertEquals(0, result.totalSharesToSell());
        assertNumber("0", result.netCashFlow(), "net cash");
    }

    @Test
    void varianceSmallerThanOneShareIsHeld() {
        // IBM 0.1% under = $100 < one share at $150; ORCL 0.1% over = $100 < one share at $220
        List<Security> securities = brief();
        securities.set(0, security("IBM", "20", "19.9", "150"));
        securities.set(2, security("ORCL", "20", "20.1", "220"));

        RebalanceResult result = rebalance("100000", securities);

        assertOrder(result, "IBM", TradeAction.HOLD, 0, "0", "19.90", "-0.10");
        assertOrder(result, "ORCL", TradeAction.HOLD, 0, "0", "20.10", "0.10");
    }

    @Test
    void sharesAreRoundedDownNotToNearest() {
        // $10,000 / $149.26 = 66.997 -> 66 (rounding to nearest would give 67 and overspend)
        RebalanceResult result = rebalance("100000", withRow(0, security("IBM", "20", "10", "149.26")));

        assertOrder(result, "IBM", TradeAction.BUY, 66, "9851.16", "19.8512", "-0.1488");
    }

    @Test
    void exactDivisionReachesTarget() {
        // $10,000 / $100 = 100 shares exactly: IBM lands on 20%
        RebalanceResult result = rebalance("100000", withRow(0, security("IBM", "20", "10", "100")));

        assertOrder(result, "IBM", TradeAction.BUY, 100, "10000", "20.00", "0.00");
    }

    @Test
    void decimalPercentagesAndPrices() {
        // IBM:  10.5% of $100,000 = $10,500 / $150.50 = 69.77 -> 69 = $10,384.50
        // ORCL: 10.5% of $100,000 = $10,500 / $220    = 47.73 -> 47 = $10,340
        List<Security> securities = brief();
        securities.set(0, security("IBM", "20", "9.5", "150.50"));
        securities.set(2, security("ORCL", "20", "30.5", "220"));

        RebalanceResult result = rebalance("100000", securities);

        assertOrder(result, "IBM", TradeAction.BUY, 69, "10384.50", "19.8845", "-0.1155");
        assertOrder(result, "ORCL", TradeAction.SELL, 47, "10340", "20.16", "0.16");
    }

    @Test
    void largeAccountKeepsPrecision() {
        // $1bn account: IBM 10% = $100,000,000 / $150 = 666,666.67 -> 666,666
        //               ORCL 10% = $100,000,000 / $220 = 454,545.45 -> 454,545
        RebalanceResult result = rebalance("1000000000", brief());

        assertEquals(666_666, result.orderFor("IBM").quantity());
        assertEquals(454_545, result.orderFor("ORCL").quantity());
    }

    @Test
    void ordersKeepRequestOrderAndTickersAreNormalised() {
        RebalanceResult result = rebalance("100000", withRow(0, security("  ibm ", "20", "10", "150")));

        List<String> tickers = result.orders().stream().map(TradeOrder::ticker).toList();
        assertEquals(List.of("IBM", "MSFT", "ORCL", "AAPL", "HD"), tickers);
    }

    // ================================================================== edge cases that must be accepted

    @Test
    void singleSecurityAt100PercentIsAccepted() {
        RebalanceResult result = rebalance("100000", List.of(security("IBM", "100", "100", "150")));

        assertEquals(TradeAction.HOLD, result.orderFor("IBM").action());
    }

    @Test
    void targetOfZeroIsAccepted() {
        // IBM's 20% target moved to MSFT: IBM should be sold off, MSFT bought
        List<Security> securities = brief();
        securities.set(0, security("IBM", "0", "10", "150"));
        securities.set(1, security("MSFT", "40", "20", "90"));

        RebalanceResult result = rebalance("100000", securities);

        assertEquals(TradeAction.SELL, result.orderFor("IBM").action());
        assertEquals(TradeAction.BUY, result.orderFor("MSFT").action());
    }

    @Test
    void decimalPercentagesThatSumTo100AreAccepted() {
        // 33.33 + 33.33 + 33.34 = 100 exactly
        RebalanceResult result = rebalance("100000", List.of(
                security("IBM", "33.33", "33.33", "150"),
                security("MSFT", "33.33", "33.33", "90"),
                security("ORCL", "33.34", "33.34", "220")));

        assertEquals(3, result.orders().size());
    }

    // ================================================================== helpers

    private RebalanceResult rebalance(String totalAssets, List<Security> securities) {
        return rebalance(request(totalAssets, securities));
    }

    private static void assertOrder(RebalanceResult result, String ticker, TradeAction action, long shares,
                                    String tradeValue, String percentAfterTrade, String varianceAfterTrade) {
        TradeOrder order = result.orderFor(ticker);
        assertEquals(action, order.action(), "action for " + ticker);
        assertEquals(shares, order.quantity(), "shares for " + ticker);
        assertNumber(tradeValue, order.tradeValue(), "trade value for " + ticker);
        assertNumber(percentAfterTrade, order.percentAfterTrade(), "% after trade for " + ticker);
        assertNumber(varianceAfterTrade, order.targetVarianceAfterTrade(), "variance after trade for " + ticker);
    }

    /** Compares numerically, so 19.9000 equals 19.90. */
    private static void assertNumber(String expected, BigDecimal actual, String what) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> what + " - expected <" + expected + "> but was <" + actual + ">");
    }
}
