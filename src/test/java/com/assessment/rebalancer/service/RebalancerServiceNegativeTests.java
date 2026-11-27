package com.assessment.rebalancer.service;

import com.assessment.rebalancer.domain.RebalanceRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;

import static com.assessment.rebalancer.service.TestAccounts.brief;
import static com.assessment.rebalancer.service.TestAccounts.security;
import static com.assessment.rebalancer.service.TestAccounts.request;
import static com.assessment.rebalancer.service.TestAccounts.withRow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Unit tests for invalid accounts: the rebalance is rejected with a clear error message. */
class RebalancerServiceNegativeTests extends UnitTestsBase {

    static Stream<Arguments> invalidAccounts() {
        return Stream.of(
                // ---- account
                Arguments.of("account name blank", new RebalanceRequest("", new BigDecimal("100000"), brief()),
                        "Account name must not be blank"),
                Arguments.of("total assets missing", request(null, brief()), "Total assets must be greater than zero"),
                Arguments.of("total assets zero", request("0", brief()), "Total assets must be greater than zero"),
                Arguments.of("total assets negative", request("-1", brief()), "Total assets must be greater than zero"),
                Arguments.of("securities missing", request("100000", null), "At least one security is required"),
                Arguments.of("securities empty", request("100000", List.of()), "At least one security is required"),
                Arguments.of("security missing", request("100000", withRow(0, null)), "Security entries must not be null"),

                // ---- ticker
                Arguments.of("ticker missing", request("100000", withRow(0, security(null, "20", "10", "150"))),
                        "Ticker must not be blank"),
                Arguments.of("ticker blank", request("100000", withRow(0, security("  ", "20", "10", "150"))),
                        "Ticker must not be blank"),
                Arguments.of("duplicate ticker (any case)", request("100000", withRow(1, security("ibm", "20", "20", "90"))),
                        "Duplicate ticker: IBM"),

                // ---- target %
                Arguments.of("target missing", request("100000", withRow(0, security("IBM", null, "10", "150"))),
                        "Target % is required for IBM"),
                Arguments.of("target negative", request("100000", withRow(0, security("IBM", "-1", "10", "150"))),
                        "Target % must be between 0 and 100 for IBM"),
                Arguments.of("target above 100", request("100000", withRow(0, security("IBM", "101", "10", "150"))),
                        "Target % must be between 0 and 100 for IBM"),
                Arguments.of("targets sum to 120", request("100000", withRow(0, security("IBM", "40", "10", "150"))),
                        "Target % must sum to 100 but was 120"),
                Arguments.of("targets sum to 80", request("100000", withRow(0, security("IBM", "0", "10", "150"))),
                        "Target % must sum to 100 but was 80"),

                // ---- current %
                Arguments.of("current missing", request("100000", withRow(0, security("IBM", "20", null, "150"))),
                        "Current % is required for IBM"),
                Arguments.of("current negative", request("100000", withRow(0, security("IBM", "20", "-1", "150"))),
                        "Current % must be between 0 and 100 for IBM"),
                Arguments.of("current above 100", request("100000", withRow(0, security("IBM", "20", "101", "150"))),
                        "Current % must be between 0 and 100 for IBM"),
                Arguments.of("currents sum to 110", request("100000", withRow(0, security("IBM", "20", "20", "150"))),
                        "Current % must sum to 100 but was 110"),

                // ---- unit price
                Arguments.of("price missing", request("100000", withRow(0, security("IBM", "20", "10", null))),
                        "Unit price must be greater than zero for IBM"),
                Arguments.of("price zero", request("100000", withRow(0, security("IBM", "20", "10", "0"))),
                        "Unit price must be greater than zero for IBM"),
                Arguments.of("price negative", request("100000", withRow(0, security("IBM", "20", "10", "-150"))),
                        "Unit price must be greater than zero for IBM"),

                // ---- order of checks: when both sums are wrong, target % is reported first
                Arguments.of("both sums wrong", request("100000", brief().subList(0, 4)),
                        "Target % must sum to 100 but was 80"),

                // ---- rounding causes a cash shortfall: shares are rounded down, so when the buy divides exactly
                //      but the sell rounds down, the purchase costs more than the sale raises
                //      IBM buy $10,000 / $200 = 50 exactly = $10,000; ORCL sell $10,000 / $220 = 45.45 -> 45 = $9,900
                Arguments.of("rounding causes cash shortfall", request("100000", withRow(0, security("IBM", "20", "10", "200"))),
                        "Cash shortfall not allowed: buys cost 10,000.00 but sells raise only 9,900.00"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidAccounts")
    void invalidAccountIsRejected(String description, RebalanceRequest request, String expectedError) {
        InvalidAccountException error = assertThrows(InvalidAccountException.class, () -> rebalance(request));

        assertEquals(expectedError, error.getMessage());
    }

    @Test
    void missingRequestIsRejected() {
        InvalidAccountException error = assertThrows(InvalidAccountException.class, () -> rebalance(null));

        assertEquals("Request must not be null", error.getMessage());
    }
}
