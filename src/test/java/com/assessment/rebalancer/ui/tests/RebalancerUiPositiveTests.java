package com.assessment.rebalancer.ui.tests;

import org.junit.jupiter.api.Test;

/** UI tests for valid accounts: the rebalance succeeds and the expected trades are shown. */
class RebalancerUiPositiveTests extends UiTestsBase {

    @Test
    void pageOpensInBriefScenario() {
        rebalancerMainPage.assertAccountName("ABC");
        rebalancerMainPage.assertTotalAssets("100000");
        rebalancerMainPage.assertSecurityRowCount(5);
        rebalancerMainPage.assertSecurityRowDetails(0, "IBM", 20, 10, 150);
        rebalancerMainPage.assertSecurityRowDetails(1, "MSFT", 20, 20, 90);
        rebalancerMainPage.assertSecurityRowDetails(2, "ORCL", 20, 30, 220);
        rebalancerMainPage.assertSecurityRowDetails(3, "AAPL", 20, 20, 450);
        rebalancerMainPage.assertSecurityRowDetails(4, "HD", 20, 20, 70);
        rebalancerMainPage.assertTargetSum("100.00");
        rebalancerMainPage.assertCurrentSum("100.00");
        rebalancerMainPage.assertNoResults();
        rebalancerMainPage.assertNoError();
    }

    @Test
    void successfulRebalanceInBriefScenario() {
        rebalancerMainPage.clickRebalance();

        //Securities section
        rebalancerMainPage.assertAccountName("ABC");
        rebalancerMainPage.assertTotalAssets("100000");
        rebalancerMainPage.assertSecurityRowCount(5);
        rebalancerMainPage.assertSecurityRowDetails(0, "IBM", 20, 10, 150);
        rebalancerMainPage.assertSecurityRowDetails(1, "MSFT", 20, 20, 90);
        rebalancerMainPage.assertSecurityRowDetails(2, "ORCL", 20, 30, 220);
        rebalancerMainPage.assertSecurityRowDetails(3, "AAPL", 20, 20, 450);
        rebalancerMainPage.assertSecurityRowDetails(4, "HD", 20, 20, 70);
        rebalancerMainPage.assertTargetSum("100.00");
        rebalancerMainPage.assertCurrentSum("100.00");

        //Trades Section
        rebalancerMainPage.assertTradeRowCount(5);
        rebalancerMainPage.assertTradeRowDetails(0, "IBM", "-10.00", "BUY", 66, "9,900.00", "19.90", "-0.10");
        rebalancerMainPage.assertTradeRowDetails(1, "MSFT", "0.00", "HOLD", 0, "0.00", "20.00", "0.00");
        rebalancerMainPage.assertTradeRowDetails(2, "ORCL", "10.00", "SELL", 45, "9,900.00", "20.10", "0.10");
        rebalancerMainPage.assertTradeRowDetails(3, "AAPL", "0.00", "HOLD", 0, "0.00", "20.00", "0.00");
        rebalancerMainPage.assertTradeRowDetails(4, "HD", "0.00", "HOLD", 0, "0.00", "20.00", "0.00");
        rebalancerMainPage.assertTotalSharesToBuy(66);
        rebalancerMainPage.assertTotalSharesToSell(45);
        rebalancerMainPage.assertNetCash("0.00");
    }

    @Test
    void clickRebalanceButtonWithoutVariances() {
        //Every security on target (current = target), so there is nothing to buy or sell
        rebalancerMainPage.setAccountName("ABC");
        rebalancerMainPage.setTotalAssets("100000");
        rebalancerMainPage.setRowValues(0, "IBM", 20, 20, 150);
        rebalancerMainPage.setRowValues(1, "MSFT", 20, 20, 90);
        rebalancerMainPage.setRowValues(2, "ORCL", 20, 20, 220);
        rebalancerMainPage.setRowValues(3, "AAPL", 20, 20, 450);
        rebalancerMainPage.setRowValues(4, "HD", 20, 20, 70);
        rebalancerMainPage.clickRebalance();

        //Nothing to buy or sell: every security is a HOLD of 0 shares
        rebalancerMainPage.assertTradeRowCount(5);
        rebalancerMainPage.assertTradeRowDetails(0, "IBM", "0.00", "HOLD", 0, "0.00", "20.00", "0.00");
        rebalancerMainPage.assertTradeRowDetails(1, "MSFT", "0.00", "HOLD", 0, "0.00", "20.00", "0.00");
        rebalancerMainPage.assertTradeRowDetails(2, "ORCL", "0.00", "HOLD", 0, "0.00", "20.00", "0.00");
        rebalancerMainPage.assertTradeRowDetails(3, "AAPL", "0.00", "HOLD", 0, "0.00", "20.00", "0.00");
        rebalancerMainPage.assertTradeRowDetails(4, "HD", "0.00", "HOLD", 0, "0.00", "20.00", "0.00");
        rebalancerMainPage.assertTotalSharesToBuy(0);
        rebalancerMainPage.assertTotalSharesToSell(0);
        rebalancerMainPage.assertNetCash("0.00");
        rebalancerMainPage.assertNoError();
    }

    @Test
    void successfulRebalanceAfterAddingNewSecurity() {
        rebalancerMainPage.setTarget("IBM", "10"); //Target reduced by 10
        rebalancerMainPage.addSecurity("NVDA", "10", "0", "125"); //New Security w target 10
        rebalancerMainPage.clickRebalance();
        rebalancerMainPage.assertTradeRowCount(6);
        rebalancerMainPage.assertTrade("IBM", "HOLD", 0);
        rebalancerMainPage.assertTrade("NVDA", "BUY", 80);
        rebalancerMainPage.assertTotalSharesToBuy(80);
    }

    @Test
    void successfulRebalanceAfterRemovingSecurity() {
        rebalancerMainPage.removeSecurity("HD"); //HD removed: its 20% target and 20% current move to MSFT
        rebalancerMainPage.setTarget("MSFT", "40"); //Target increased by 20
        rebalancerMainPage.setCurrent("MSFT", "40"); //Current increased by 20, so MSFT stays on target
        rebalancerMainPage.clickRebalance();
        rebalancerMainPage.assertTradeRowCount(4);
        rebalancerMainPage.assertTrade("IBM", "BUY", 66);
        rebalancerMainPage.assertTrade("MSFT", "HOLD", 0);
        rebalancerMainPage.assertTrade("ORCL", "SELL", 45);
        rebalancerMainPage.assertTrade("AAPL", "HOLD", 0);
        rebalancerMainPage.assertTotalSharesToBuy(66);
        rebalancerMainPage.assertTotalSharesToSell(45);
    }

    /**
     * Rounding leaves cash over: shares are rounded down, so when the buy rounds down
     * but the sell divides exactly, the sale raises more than the purchase costs.
     */
    @Test
    void successfulRebalanceWithLeftoverCash() {
        rebalancerMainPage.setPrice("ORCL", "200"); //Changed from $220 so ORCL divides exactly: $10,000 / $200 = 50 shares
        rebalancerMainPage.clickRebalance();
        rebalancerMainPage.assertTradeRowCount(5);

        //IBM: 66 shares x $150 = $9,900 bought = 9.90% of assets, so 10% + 9.90% = 19.90% (0.10% short of target)
        rebalancerMainPage.assertTradeRowDetails(0, "IBM", "-10.00", "BUY", 66, "9,900.00", "19.90", "-0.10");
        rebalancerMainPage.assertTradeRowDetails(1, "MSFT", "0.00", "HOLD", 0, "0.00", "20.00", "0.00");
        //ORCL: 50 shares x $200 = $10,000 sold = 10% of assets, so 30% - 10% = 20.00% (exactly on target)
        rebalancerMainPage.assertTradeRowDetails(2, "ORCL", "10.00", "SELL", 50, "10,000.00", "20.00", "0.00");
        rebalancerMainPage.assertTradeRowDetails(3, "AAPL", "0.00", "HOLD", 0, "0.00", "20.00", "0.00");
        rebalancerMainPage.assertTradeRowDetails(4, "HD", "0.00", "HOLD", 0, "0.00", "20.00", "0.00");

        rebalancerMainPage.assertTotalSharesToBuy(66);
        rebalancerMainPage.assertTotalSharesToSell(50);
        rebalancerMainPage.assertNetCash("100.00"); //$10,000 raised from ORCL - $9,900 spent on IBM = $100 left over
    }

    @Test
    void loadExampleAccountResetsForm() {
        rebalancerMainPage.clickRebalance();
        rebalancerMainPage.removeAllSecurities();
        rebalancerMainPage.setAccountName("XYZ");
        rebalancerMainPage.setTotalAssets("50000");

        rebalancerMainPage.clickLoadExampleAccount();

        rebalancerMainPage.assertAccountName("ABC");
        rebalancerMainPage.assertTotalAssets("100000");
        rebalancerMainPage.assertSecurityRowCount(5);
        rebalancerMainPage.assertSecurityRowDetails(0, "IBM", 20, 10, 150);
        rebalancerMainPage.assertSecurityRowDetails(1, "MSFT", 20, 20, 90);
        rebalancerMainPage.assertSecurityRowDetails(2, "ORCL", 20, 30, 220);
        rebalancerMainPage.assertSecurityRowDetails(3, "AAPL", 20, 20, 450);
        rebalancerMainPage.assertSecurityRowDetails(4, "HD", 20, 20, 70);
        rebalancerMainPage.assertTargetSum("100.00");
        rebalancerMainPage.assertCurrentSum("100.00");
        rebalancerMainPage.assertNoResults();
        rebalancerMainPage.assertNoError();
    }

    @Test
    void errorClearsAfterFix() {
        rebalancerMainPage.setPrice("IBM", "0");
        rebalancerMainPage.clickRebalance();
        rebalancerMainPage.assertError("Unit price must be greater than zero for IBM");

        rebalancerMainPage.setPrice("IBM", "150");
        rebalancerMainPage.clickRebalance();
        rebalancerMainPage.assertNoError();
        rebalancerMainPage.assertTrade("IBM", "BUY", 66);
    }
}
