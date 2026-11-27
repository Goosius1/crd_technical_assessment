package com.assessment.rebalancer.service;

import com.assessment.rebalancer.domain.RebalanceRequest;
import com.assessment.rebalancer.domain.RebalanceResult;
import com.assessment.rebalancer.domain.Security;
import com.assessment.rebalancer.domain.TradeAction;
import com.assessment.rebalancer.domain.TradeOrder;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Calculates the number of whole shares to buy or sell for each security so the
 * account moves as close as possible to its target allocation.
 *
 * <p>Plain Java with no framework dependencies, so it can be unit tested directly and
 * later wrapped by an API or UI layer without changes.
 *
 * <h2>Calculation (per security)</h2>
 * <pre>
 *   targetVariance = current% - target%
 *   tradeAmount    = |targetVariance| / 100 x totalAssets
 *   quantity       = floor(tradeAmount / unitPrice)
 *   action         = BUY if variance &lt; 0, SELL if variance &gt; 0, HOLD if variance = 0 or quantity = 0
 *   %AfterTrade    = current% +/- (quantity x unitPrice) / totalAssets x 100
 *   varianceAfter  = %AfterTrade - target%
 * </pre>
 *
 * <h2>Assumptions</h2>
 * <ul>
 *   <li>Whole shares only; quantities are always rounded DOWN (never overspend, never oversell),
 *       so a small residual variance of less than one share per security can remain.</li>
 *   <li>Total assets are 100% vested/investable; there is no separate cash position.</li>
 *   <li>Target % and current % must each sum to exactly 100.</li>
 *   <li>Prices are fixed at the time of calculation; no fees, taxes or lot sizes.</li>
 *   <li>Tickers are case-insensitive and are returned trimmed and upper-cased.</li>
 * </ul>
 */
public class RebalancerService {

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    /** Decimal places kept for calculated percentages (e.g. % after trade). */
    private static final int PERCENT_SCALE = 4;

    public RebalanceResult rebalance(RebalanceRequest request) {
        validate(request);

        BigDecimal totalAssets = request.totalAssets();
        List<TradeOrder> orders = new ArrayList<>();
        for (Security security : request.securities()) {
            orders.add(calculateOrder(security, totalAssets));
        }
        return new RebalanceResult(orders);
    }

    private TradeOrder calculateOrder(Security security, BigDecimal totalAssets) {
        String ticker = normalise(security.ticker());
        BigDecimal variance = security.currentPercent().subtract(security.targetPercent());

        // Multiply before dividing so no precision is lost on the percentage.
        BigDecimal tradeAmount = variance.abs().multiply(totalAssets);
        long quantity = tradeAmount
                .divide(ONE_HUNDRED.multiply(security.unitPrice()), 0, RoundingMode.DOWN)
                .longValueExact();

        TradeAction action;
        if (quantity == 0) {
            action = TradeAction.HOLD;
        } else if (variance.signum() < 0) {
            action = TradeAction.BUY;
        } else {
            action = TradeAction.SELL;
        }

        BigDecimal tradeValue = security.unitPrice().multiply(BigDecimal.valueOf(quantity));

        // % after trade is measured against the original total assets: any cash left over
        // (or needed) by rounding stays part of the account.
        BigDecimal tradePercent = tradeValue.multiply(ONE_HUNDRED)
                .divide(totalAssets, PERCENT_SCALE, RoundingMode.HALF_UP);
        BigDecimal percentAfterTrade = action == TradeAction.BUY
                ? security.currentPercent().add(tradePercent)
                : security.currentPercent().subtract(tradePercent);
        BigDecimal varianceAfterTrade = percentAfterTrade.subtract(security.targetPercent());

        return new TradeOrder(ticker, variance, action, quantity, tradeValue,
                percentAfterTrade, varianceAfterTrade);
    }

    // ---------------------------------------------------------------- validation

    private void validate(RebalanceRequest request) {
        if (request == null) {
            throw new InvalidAccountException("Request must not be null");
        }
        if (request.totalAssets() == null || request.totalAssets().signum() <= 0) {
            throw new InvalidAccountException("Total assets must be greater than zero");
        }
        if (request.securities() == null || request.securities().isEmpty()) {
            throw new InvalidAccountException("At least one security is required");
        }

        Set<String> seenTickers = new HashSet<>();
        BigDecimal targetSum = BigDecimal.ZERO;
        BigDecimal currentSum = BigDecimal.ZERO;

        for (Security security : request.securities()) {
            if (security == null) {
                throw new InvalidAccountException("Security entries must not be null");
            }
            String ticker = normalise(security.ticker());
            if (ticker.isEmpty()) {
                throw new InvalidAccountException("Ticker must not be blank");
            }
            if (!seenTickers.add(ticker)) {
                throw new InvalidAccountException("Duplicate ticker: " + ticker);
            }
            requirePercent(security.targetPercent(), "Target %", ticker);
            requirePercent(security.currentPercent(), "Current %", ticker);
            if (security.unitPrice() == null || security.unitPrice().signum() <= 0) {
                throw new InvalidAccountException("Unit price must be greater than zero for " + ticker);
            }

            targetSum = targetSum.add(security.targetPercent());
            currentSum = currentSum.add(security.currentPercent());
        }

        if (targetSum.compareTo(ONE_HUNDRED) != 0) {
            throw new InvalidAccountException("Target % must sum to 100 but was " + targetSum.toPlainString());
        }
        if (currentSum.compareTo(ONE_HUNDRED) != 0) {
            throw new InvalidAccountException("Current % must sum to 100 but was " + currentSum.toPlainString());
        }
    }

    private static void requirePercent(BigDecimal value, String field, String ticker) {
        if (value == null) {
            throw new InvalidAccountException(field + " is required for " + ticker);
        }
        if (value.signum() < 0 || value.compareTo(ONE_HUNDRED) > 0) {
            throw new InvalidAccountException(field + " must be between 0 and 100 for " + ticker);
        }
    }

    private static String normalise(String ticker) {
        return ticker == null ? "" : ticker.trim().toUpperCase(Locale.ROOT);
    }
}
