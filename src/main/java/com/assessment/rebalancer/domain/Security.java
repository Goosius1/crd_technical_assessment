package com.assessment.rebalancer.domain;

import java.math.BigDecimal;

/**
 * One security held (or to be held) in the account.
 *
 * @param ticker         security identifier, e.g. "IBM"
 * @param targetPercent  % of total assets the account should hold in this security (0-100)
 * @param currentPercent % of total assets the account currently holds in this security (0-100)
 * @param unitPrice      price of one share; must be greater than zero
 */
public record Security(
        String ticker,
        BigDecimal targetPercent,
        BigDecimal currentPercent,
        BigDecimal unitPrice) {
}
