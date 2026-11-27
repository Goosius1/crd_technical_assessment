package com.assessment.rebalancer.service;

import com.assessment.rebalancer.domain.RebalanceRequest;
import com.assessment.rebalancer.domain.Security;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Builds accounts for the service unit tests. Values are strings so that {@code null} can stand for "missing". */
final class TestAccounts {

    private TestAccounts() {
    }

    /** The brief's account ABC as a list that tests can change. */
    static List<Security> brief() {
        List<Security> securities = new ArrayList<>();
        securities.add(security("IBM", "20", "10", "150"));
        securities.add(security("MSFT", "20", "20", "90"));
        securities.add(security("ORCL", "20", "30", "220"));
        securities.add(security("AAPL", "20", "20", "450"));
        securities.add(security("HD", "20", "20", "70"));
        return securities;
    }

    /** The brief's account with one row replaced. */
    static List<Security> withRow(int index, Security replacement) {
        List<Security> securities = brief();
        securities.set(index, replacement);
        return securities;
    }

    static Security security(String ticker, String target, String current, String price) {
        return new Security(ticker, number(target), number(current), number(price));
    }

    static RebalanceRequest request(String totalAssets, List<Security> securities) {
        return new RebalanceRequest("ABC", number(totalAssets), securities);
    }

    private static BigDecimal number(String value) {
        return value == null ? null : new BigDecimal(value);
    }
}
