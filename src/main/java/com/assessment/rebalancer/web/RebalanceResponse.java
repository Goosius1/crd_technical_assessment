package com.assessment.rebalancer.web;

import com.assessment.rebalancer.domain.RebalanceRequest;
import com.assessment.rebalancer.domain.RebalanceResult;
import com.assessment.rebalancer.domain.TradeAction;

import java.math.BigDecimal;
import java.util.List;

/**
 * JSON body returned by {@code POST /api/rebalance}.
 *
 * @param accountName       echoed from the request
 * @param orders            one order per security, in request order
 * @param totalSharesToBuy  sum of shares across all BUY orders
 * @param totalSharesToSell sum of shares across all SELL orders
 * @param totalBuyValue     cost of all BUY orders
 * @param totalSellValue    proceeds of all SELL orders
 * @param netCashFlow       sells - buys (positive = cash left over, negative = cash needed)
 */
public record RebalanceResponse(
        String accountName,
        List<Order> orders,
        long totalSharesToBuy,
        long totalSharesToSell,
        BigDecimal totalBuyValue,
        BigDecimal totalSellValue,
        BigDecimal netCashFlow) {

    /** One security's trade. */
    public record Order(
            String ticker,
            BigDecimal targetVariance,
            TradeAction action,
            long quantity,
            BigDecimal tradeValue,
            BigDecimal percentAfterTrade,
            BigDecimal targetVarianceAfterTrade) {
    }

    static RebalanceResponse from(RebalanceRequest request, RebalanceResult result) {
        List<Order> orders = result.orders().stream()
                .map(o -> new Order(o.ticker(), o.targetVariance(), o.action(), o.quantity(), o.tradeValue(),
                        o.percentAfterTrade(), o.targetVarianceAfterTrade()))
                .toList();
        return new RebalanceResponse(request.accountName(), orders,
                result.totalSharesToBuy(), result.totalSharesToSell(),
                result.totalBuyValue(), result.totalSellValue(), result.netCashFlow());
    }
}
