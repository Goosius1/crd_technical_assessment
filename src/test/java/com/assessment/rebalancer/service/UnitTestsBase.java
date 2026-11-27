package com.assessment.rebalancer.service;

import com.assessment.rebalancer.domain.RebalanceRequest;
import com.assessment.rebalancer.domain.RebalanceResult;
import com.assessment.rebalancer.domain.Security;
import com.assessment.rebalancer.domain.TradeOrder;
import com.assessment.rebalancer.support.FailureArtefacts;
import com.assessment.rebalancer.support.TestLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.nio.file.Path;
import java.util.List;

/**
 * Calls the rebalancer directly (no server) and logs what goes in and what comes out. When a test fails,
 * {@code test-log.txt} (the failure, the account passed in and the trades or error returned) and
 * {@code failure-stacktrace.txt} are saved to {@code target/test-artefacts/unit/<TestClass>/<testMethod>/}.
 */
@Tag("unit")
abstract class UnitTestsBase {

    private final RebalancerService service = new RebalancerService();
    private TestLog log;

    /** Saves the log and the stack trace when a test fails. */
    @RegisterExtension
    final AfterTestExecutionCallback saveArtifactsOnFailure = extensionContext -> {
        if (extensionContext.getExecutionException().isPresent()) {
            Path folder = FailureArtefacts.folderFor("unit", extensionContext);
            Throwable failure = extensionContext.getExecutionException().get();
            FailureArtefacts.writeTestLog(folder, extensionContext, List.of(), failure.getMessage(),
                    "INPUT AND OUTPUT (time since test start)", log.lines());
            FailureArtefacts.writeStackTrace(folder, failure);
        }
    };

    @BeforeEach
    void startLog() {
        log = new TestLog();
    }

    /** Runs the rebalancer, logging the account passed in and the trades, or the error, that come back. */
    protected RebalanceResult rebalance(RebalanceRequest request) {
        logRequest(request);
        try {
            RebalanceResult result = service.rebalance(request);
            logResult(result);
            return result;
        } catch (RuntimeException e) {
            log.add("OUTPUT: rejected - " + e.getClass().getSimpleName() + ": " + e.getMessage());
            throw e;
        }
    }

    private void logRequest(RebalanceRequest request) {
        if (request == null) {
            log.add("INPUT: no request (null)");
            return;
        }
        log.add("INPUT: account " + request.accountName() + ", total assets " + request.totalAssets());
        List<Security> securities = request.securities();
        if (securities == null) {
            log.add("  securities: none (null)");
            return;
        }
        for (Security s : securities) {
            log.add(s == null ? "  security: null"
                    : "  " + s.ticker() + ": target " + s.targetPercent() + "%, current " + s.currentPercent()
                    + "%, price " + s.unitPrice());
        }
    }

    private void logResult(RebalanceResult result) {
        log.add("OUTPUT: accepted");
        for (TradeOrder o : result.orders()) {
            log.add("  " + o.ticker() + ": " + o.action() + " " + o.quantity() + ", trade value " + o.tradeValue()
                    + ", % after " + o.percentAfterTrade() + ", variance after " + o.targetVarianceAfterTrade());
        }
        log.add("  totals: buy " + result.totalSharesToBuy() + " shares, sell " + result.totalSharesToSell()
                + " shares, net cash " + result.netCashFlow());
    }
}
