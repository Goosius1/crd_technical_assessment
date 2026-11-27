package com.assessment.rebalancer.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Output of the rebalancer: one order per security, in the same order as the request.
 */
public record RebalanceResult(List<TradeOrder> orders) {

    public RebalanceResult {
        orders = List.copyOf(orders);
    }

    /** The order for the given ticker (case-insensitive). */
    public TradeOrder orderFor(String ticker) {
        return orders.stream()
                .filter(o -> o.ticker().equalsIgnoreCase(ticker))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("No order for ticker: " + ticker));
    }

    /** Total value of all BUY orders. */
    public BigDecimal totalBuyValue() {
        return totalFor(TradeAction.BUY);
    }

    /** Total value of all SELL orders. */
    public BigDecimal totalSellValue() {
        return totalFor(TradeAction.SELL);
    }

    /** Total number of shares across all BUY orders. */
    public long totalSharesToBuy() {
        return sharesFor(TradeAction.BUY);
    }

    /** Total number of shares across all SELL orders. */
    public long totalSharesToSell() {
        return sharesFor(TradeAction.SELL);
    }

    private long sharesFor(TradeAction action) {
        return orders.stream()
                .filter(o -> o.action() == action)
                .mapToLong(TradeOrder::quantity)
                .sum();
    }

    /** Sell proceeds minus buy cost. Positive = cash left over, negative = cash needed. */
    public BigDecimal netCashFlow() {
        return totalSellValue().subtract(totalBuyValue());
    }

    private BigDecimal totalFor(TradeAction action) {
        return orders.stream()
                .filter(o -> o.action() == action)
                .map(TradeOrder::tradeValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
