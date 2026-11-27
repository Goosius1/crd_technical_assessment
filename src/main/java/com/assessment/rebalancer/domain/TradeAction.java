package com.assessment.rebalancer.domain;

/** What to do with a security to move it towards its target. */
public enum TradeAction {
    BUY,
    SELL,
    /** No trade: already on target, or the variance is smaller than one share. */
    HOLD
}
