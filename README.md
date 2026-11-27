# Account Rebalancer – Test Automation Assessment


## Overview
The brief describes a rebalancing application to be tested. This repo contains:

1. **A minimal reference implementation** (the *system under test*): a Java rebalancing service exposed through a JSON API and a web page.
2. **Automated Tests** with coverage at three levels: unit, API and UI (Playwright).
3. **Manual Tests** (in /docs)

The deliverable is the tests. The application exists so they have something real to run against.

## How To Run the Web Application

* Requires **Java 17+**.
* Run these from the project folder.
* Windows:
```
run-web-application-windows.bat
```
* macOS / Linux:
```
sh run-web-application-linux.sh
```
* Then open http://localhost:8080 in your browser.

## How To Run The Automated Tests
* The API and UI tests run against the web application, so it needs to be running first before executing these.
* **Run All Tests On Windows:** (in PowerShell, type `.\mvnw.cmd` instead of `mvnw.cmd`)
```
mvnw.cmd test
```
* **Run All Tests On macOS / Linux:**
```
sh ./mvnw test
```
* **Additional Options** (on macOS / Linux, use `sh ./mvnw` in place of `mvnw.cmd`)
```
mvnw.cmd test -Dgroups=ui -DslowMo=500       # UI tests open a visible browser; slowMo pauses 500 ms per action
mvnw.cmd test -Dheadless=true                # hide the browser
mvnw.cmd test -Dgroups=unit                  # run one layer of tests: unit, api or ui
```
* **Running on a machine with no screen** (e.g. a Linux server or over SSH): the UI tests open a visible browser by default, so add `-Dheadless=true`, or they will fail to start. They run headless automatically when the `CI` environment variable is set.
* **UI tests on Linux:** if they fail with "Host system is missing dependencies to run browsers", install the libraries the browsers need (one-time; it will ask for your sudo password):
```
sh ./mvnw exec:java -e -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install-deps"
```
* **Expected result:** the build reports **6 test failures**. These are caused by real bugs in the application, not by problems with the tests (see [Application Bugs Found By Tests](#application-bugs-found-by-tests)).
* **Where To View Test Failure Artefacts**
```
/target/test-artefacts
```

## Answer to The Question in the Brief

**Q: What do you have to do to get to zero target variance?**

**A: Buy 66 shares of IBM and sell 45 shares of ORCL. Hold MSFT, AAPL and HD.**

How the share counts are worked out for each security:

1. **Variance** = current % − target %. Negative means the account holds too little, so **buy**. Positive means it holds too much, so **sell**. Zero means **hold**.
2. **Trade amount** = variance × total assets. (for ABC, a 10% variance is a $10,000 trade)
3. **Shares** = trade amount ÷ unit price, rounded down to a whole number.

| Security | Current % | Target % | Variance | Trade amount | Unit price | Shares | Action |
|---|---|---|---|---|---|---|---|
| IBM | 10% | 20% | −10% | $10,000 | $150 | 10,000 ÷ 150 = 66.67 → **66** | **BUY** |
| MSFT | 20% | 20% | 0% | – | $90 | **0** | HOLD |
| ORCL | 30% | 20% | +10% | $10,000 | $220 | 10,000 ÷ 220 = 45.45 → **45** | **SELL** |
| AAPL | 20% | 20% | 0% | – | $450 | **0** | HOLD |
| HD | 20% | 20% | 0% | – | $70 | **0** | HOLD |

* Because the shares are rounded down, the variance gets close to zero but doesn't reach it. 
* IBM ends at 19.90% and ORCL at 20.10%, each within one share of its 20% target. 
* The buy comes to `$9900` (66 × $150) 
* The sell also comes to `$9900`(45 × $220)
* So the net cash comes to `$0`.

## Assumptions

- Only whole shares are traded, and quantities are rounded down. A small variance of less than one share per security can remain.                                              
- The account has no spare cash, so buys should never cost more than sells raise.
- Target % and current % must each sum to exactly 100.

## Test Strategy

| Layer                           | Tests | Focus                                      | Location                     |
|---------------------------------|-------|--------------------------------------------|------------------------------|
| Manual (Markdown, Excel)        | 10    | Critical user flows, visual, exploration   | `/docs`                      |
| UI (Java, Playwright, browser)  | 28    | User flows, end to end                     | `src/test/java/.../ui/tests` |
| API (Java, Playwright, HTTP)    | 23    | Contract, status codes, validation         | `src/test/java/.../api`      |
| Unit (Java, JUnit)              | 47    | Calculation, rounding and validation rules | `src/test/java/.../service`  |

## Application Bugs Found By Tests

These application bugs were found by the tests. These bugs are causing 6 automated test failures.

* ***Rounding can cause a cash shortfall:*** Shares are rounded down. When a buy comes to a whole number of shares but a sell doesn't, the buys cost more than the sells raise. Example: buy 50 IBM at `$200` = `$10,000`, sell 45 ORCL at `$220` = `$9,900`, so the account is `$100` short. The account has no spare cash, so the rebalance should be rejected. Instead, the app shows no error.

* ***A blank account name is accepted:*** A rebalance with an empty account name should fail with "Account name must not be blank". Instead, the app shows no error.

**The 6 failing tests** (each bug is caught at every layer):

| Bug                  | Layer | Test                                                                            |
|----------------------|-------|---------------------------------------------------------------------------------|
| Cash shortfall       | Unit  | `RebalancerServiceNegativeTests` › `invalidAccountIsRejected` › "rounding causes cash shortfall" |
| Cash shortfall       | API   | `RebalancerApiNegativeTests` › `invalidAccountsAreRejected` › "rounding causes cash shortfall"   |
| Cash shortfall       | UI    | `RebalancerUiNegativeTests` › `rebalanceWithCashShortfallPrevented`              |
| Blank account name   | Unit  | `RebalancerServiceNegativeTests` › `invalidAccountIsRejected` › "account name blank"             |
| Blank account name   | API   | `RebalancerApiNegativeTests` › `invalidAccountsAreRejected` › "blank account name"               |
| Blank account name   | UI    | `RebalancerUiNegativeTests` › `failedRebalanceWithBlankAccountName`              |
