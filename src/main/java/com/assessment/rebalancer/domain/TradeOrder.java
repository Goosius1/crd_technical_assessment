package com.assessment.rebalancer.domain;

import java.math.BigDecimal;

/**
 * The rebalancer's output for one security.
 *
 * @param ticker                   security identifier
 * @param targetVariance           current% - target% (negative = under-weight, positive = over-weight)
 * @param action                   BUY, SELL or HOLD
 * @param quantity                 whole number of shares to trade (always >= 0)
 * @param tradeValue               quantity x unit price (always >= 0)
 * @param percentAfterTrade        % of total assets held in this security after the trade
 * @param targetVarianceAfterTrade percentAfterTrade - target% (how close the trade gets to zero variance)
 */
public record TradeOrder(
        String ticker,
        BigDecimal targetVariance,
        TradeAction action,
        long quantity,
        BigDecimal tradeValue,
        BigDecimal percentAfterTrade,
        BigDecimal targetVarianceAfterTrade) {
}
