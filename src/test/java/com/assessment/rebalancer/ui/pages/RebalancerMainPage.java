package com.assessment.rebalancer.ui.pages;

import com.assessment.rebalancer.support.TestLog;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Page object for the rebalancer main web page. Elements are found by their data-testid attribute. */
public class RebalancerMainPage {

    private final Page page;
    private final TestLog log;

    public RebalancerMainPage(Page page, TestLog log) {
        this.page = page;
        this.log = log;
    }

    // ================================================================== locators

    private Locator securityRows() {
        return byTestId("security-row");
    }

    private Locator resultRows() {
        return byTestId("result-row");
    }

    private Locator errorMessage() {
        return byTestId("error-message");
    }

    private Locator resultRow(String ticker) {
        return page.locator("[data-testid='result-row'][data-ticker='" + ticker + "']");
    }

    private Locator securityRow(String ticker) {
        Locator rows = securityRows();
        for (int i = 0; i < rows.count(); i++) {
            Locator row = rows.nth(i);
            if (ticker.equals(row.getByTestId("ticker-input").inputValue())) {
                return row;
            }
        }
        throw new IllegalArgumentException("No security row with ticker '" + ticker + "'");
    }

    private Locator byTestId(String testId) {
        return page.getByTestId(testId);
    }

    // ================================================================== navigation

    public void open() {
        log.add("Open the main page");
        page.navigate("/");
    }

    public Page page() {
        return page;
    }

    // ================================================================== actions

    public void setAccountName(String name) {
        log.add("Set account name to '" + name + "'");
        byTestId("account-name").fill(name);
    }

    public void setTotalAssets(String amount) {
        log.add("Set total assets to '" + amount + "'");
        byTestId("total-assets").fill(amount);
    }

    public void addSecurity(String ticker, String target, String current, String price) {
        log.add("Add security " + ticker + ": target " + target + "%, current " + current + "%, price " + price);
        byTestId("add-security").click();
        Locator row = securityRows().last();
        row.getByTestId("ticker-input").fill(ticker);
        row.getByTestId("target-input").fill(target);
        row.getByTestId("current-input").fill(current);
        row.getByTestId("price-input").fill(price);
    }

    public void removeSecurity(String ticker) {
        log.add("Remove security " + ticker);
        securityRow(ticker).getByTestId("remove-security").click();
    }

    public void removeAllSecurities() {
        log.add("Remove all securities");
        while (securityRows().count() > 0) {
            securityRows().first().getByTestId("remove-security").click();
        }
    }

    public void setTicker(String ticker, String newTicker) {
        log.add("Change ticker " + ticker + " to '" + newTicker + "'");
        securityRow(ticker).getByTestId("ticker-input").fill(newTicker);
    }

    public void setTarget(String ticker, String value) {
        log.add("Set target % of " + ticker + " to '" + value + "'");
        securityRow(ticker).getByTestId("target-input").fill(value);
    }

    public void setCurrent(String ticker, String value) {
        log.add("Set current % of " + ticker + " to '" + value + "'");
        securityRow(ticker).getByTestId("current-input").fill(value);
    }

    public void setPrice(String ticker, String value) {
        log.add("Set unit price of " + ticker + " to '" + value + "'");
        securityRow(ticker).getByTestId("price-input").fill(value);
    }

    public void setRowValues(int index, String ticker, Number target, Number current, Number price) {
        log.add("Set security row " + index + ": " + ticker + ", target " + target + ", current " + current + ", price " + price);
        Locator row = securityRows().nth(index);
        row.getByTestId("ticker-input").fill(ticker);
        row.getByTestId("target-input").fill(String.valueOf(target));
        row.getByTestId("current-input").fill(String.valueOf(current));
        row.getByTestId("price-input").fill(String.valueOf(price));
    }

    public void clickLoadExampleAccount() {
        log.add("Click Load Example Account");
        byTestId("load-example").click();
    }

    public void clickRebalance() {
        log.add("Click Rebalance");
        byTestId("rebalance-button").click();
    }

    // ================================================================== checks: account and securities

    public void assertAccountName(String expected) {
        log.add("Check account name is '" + expected + "'");
        assertThat(byTestId("account-name")).hasValue(expected);
    }

    public void assertTotalAssets(String expected) {
        log.add("Check total assets is '" + expected + "'");
        assertThat(byTestId("total-assets")).hasValue(expected);
    }

    public void assertSecurityRowCount(int expected) {
        log.add("Check there are " + expected + " security rows");
        assertThat(securityRows()).hasCount(expected);
    }

    public void assertSecurityRowDetails(int rowIndex, String ticker, Number target, Number current, Number price) {
        log.add("Check security row " + rowIndex + ": " + ticker + ", target " + target + ", current " + current + ", price " + price);
        Locator row = securityRows().nth(rowIndex);
        assertThat(row.getByTestId("ticker-input")).hasValue(ticker);
        assertThat(row.getByTestId("target-input")).hasValue(String.valueOf(target));
        assertThat(row.getByTestId("current-input")).hasValue(String.valueOf(current));
        assertThat(row.getByTestId("price-input")).hasValue(String.valueOf(price));
    }

    public void assertTargetSum(String expected) {
        log.add("Check target % total is " + expected);
        assertThat(byTestId("target-sum")).hasText(expected);
    }

    public void assertCurrentSum(String expected) {
        log.add("Check current % total is " + expected);
        assertThat(byTestId("current-sum")).hasText(expected);
    }

    // ================================================================== checks: results

    public void assertNoResults() {
        log.add("Check no trades are shown");
        assertThat(byTestId("results")).isHidden();
    }

    public void assertTradeRowCount(int expected) {
        log.add("Check there are " + expected + " trade rows");
        assertThat(resultRows()).hasCount(expected);
    }

    public void assertTradeRowDetails(int index, String ticker, String targetVariance, String action, int shares,
                                      String tradeValue, String percentAfterTrade, String varianceAfterTrade) {
        log.add("Check trade row " + index + ": " + ticker + ", variance " + targetVariance + ", " + action + " " + shares + ", value " + tradeValue + ", % after " + percentAfterTrade + ", variance after " + varianceAfterTrade);
        Locator row = resultRows().nth(index);
        assertThat(row.getByTestId("result-ticker")).hasText(ticker);
        assertThat(row.getByTestId("result-target-variance")).hasText(targetVariance);
        assertThat(row.getByTestId("result-action")).hasText(action);
        assertThat(row.getByTestId("result-shares")).hasText(String.valueOf(shares));
        assertThat(row.getByTestId("result-trade-value")).hasText(tradeValue);
        assertThat(row.getByTestId("result-percent-after")).hasText(percentAfterTrade);
        assertThat(row.getByTestId("result-variance-after")).hasText(varianceAfterTrade);
    }

    public void assertTrade(String ticker, String action, int shares) {
        log.add("Check trade for " + ticker + " is " + action + " " + shares);
        Locator row = resultRow(ticker);
        assertThat(row.getByTestId("result-action")).hasText(action);
        assertThat(row.getByTestId("result-shares")).hasText(String.valueOf(shares));
    }

    public void assertTotalSharesToBuy(int expected) {
        log.add("Check total shares to buy is " + expected);
        assertThat(byTestId("total-shares-to-buy")).hasText(String.valueOf(expected));
    }

    public void assertTotalSharesToSell(int expected) {
        log.add("Check total shares to sell is " + expected);
        assertThat(byTestId("total-shares-to-sell")).hasText(String.valueOf(expected));
    }

    public void assertNetCash(String expected) {
        log.add("Check net cash is " + expected);
        assertThat(byTestId("net-cash")).hasText(expected);
    }

    // ================================================================== checks: errors

    public void assertError(String expected) {
        log.add("Check error message is '" + expected + "'");
        assertThat(errorMessage()).hasText(expected);
    }

    public void assertNoError() {
        log.add("Check no error is shown");
        assertThat(errorMessage()).isHidden();
    }
}
