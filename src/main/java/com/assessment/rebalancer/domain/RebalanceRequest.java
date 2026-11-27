package com.assessment.rebalancer.domain;

import java.math.BigDecimal;
import java.util.List;

/**
 * Input to the rebalancer: the account's name, total asset value and its securities.
 *
 * @param accountName name of the account, e.g. "ABC" (for display only)
 * @param totalAssets total value of the account (100% vested / investable)
 * @param securities  every security in the account
 */
public record RebalanceRequest(String accountName, BigDecimal totalAssets, List<Security> securities) {
}
