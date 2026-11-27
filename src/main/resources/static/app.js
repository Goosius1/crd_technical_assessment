'use strict';

// The page holds no business logic: it collects the account, posts it to the API,
// and shows what the API returns (trades or an error message).

const BRIEF_EXAMPLE = {
    accountName: 'ABC',
    totalAssets: '100000',
    securities: [
        { ticker: 'IBM', target: '20', current: '10', price: '150' },
        { ticker: 'MSFT', target: '20', current: '20', price: '90' },
        { ticker: 'ORCL', target: '20', current: '30', price: '220' },
        { ticker: 'AAPL', target: '20', current: '20', price: '450' },
        { ticker: 'HD', target: '20', current: '20', price: '70' },
    ],
};

const form = document.getElementById('account-form');
const accountName = document.getElementById('account-name');
const totalAssets = document.getElementById('total-assets');
const securitiesBody = document.getElementById('securities-body');
const rowTemplate = document.getElementById('security-row-template');
const rebalanceButton = document.getElementById('rebalance');
const errorBox = document.getElementById('error');
const results = document.getElementById('results');
const resultsBody = document.getElementById('results-body');

const money = new Intl.NumberFormat('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const percent = new Intl.NumberFormat('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

function addRow(security = { ticker: '', target: '', current: '', price: '' }) {
    const row = rowTemplate.content.firstElementChild.cloneNode(true);
    row.querySelector('[data-testid="ticker-input"]').value = security.ticker;
    row.querySelector('[data-testid="target-input"]').value = security.target;
    row.querySelector('[data-testid="current-input"]').value = security.current;
    row.querySelector('[data-testid="price-input"]').value = security.price;
    row.querySelector('[data-testid="remove-security"]').addEventListener('click', () => {
        row.remove();
        updateSums();
    });
    securitiesBody.appendChild(row);
    updateSums();
    return row;
}

function loadAccount(account) {
    accountName.value = account.accountName;
    totalAssets.value = account.totalAssets;
    securitiesBody.replaceChildren();
    account.securities.forEach(addRow);
    hideError();
    results.hidden = true;
}

function updateSums() {
    const sum = (testId) => [...securitiesBody.querySelectorAll(`[data-testid="${testId}"]`)]
        .map((input) => Number(input.value))
        .filter((n) => Number.isFinite(n))
        .reduce((a, b) => a + b, 0);
    document.querySelector('[data-testid="target-sum"]').textContent = percent.format(sum('target-input'));
    document.querySelector('[data-testid="current-sum"]').textContent = percent.format(sum('current-input'));
}

/** Blank -> null (the API reports it as missing); otherwise must be a number. */
function toNumber(value, label) {
    const trimmed = value.trim();
    if (trimmed === '') {
        return null;
    }
    const number = Number(trimmed);
    if (!Number.isFinite(number)) {
        throw new Error(`${label} must be a number but was '${trimmed}'`);
    }
    return number;
}

function buildRequest() {
    const securities = [...securitiesBody.querySelectorAll('[data-testid="security-row"]')].map((row, i) => {
        const ticker = row.querySelector('[data-testid="ticker-input"]').value.trim();
        const name = ticker || `row ${i + 1}`;
        return {
            ticker,
            targetPercent: toNumber(row.querySelector('[data-testid="target-input"]').value, `Target % for ${name}`),
            currentPercent: toNumber(row.querySelector('[data-testid="current-input"]').value, `Current % for ${name}`),
            unitPrice: toNumber(row.querySelector('[data-testid="price-input"]').value, `Unit price for ${name}`),
        };
    });
    return {
        accountName: accountName.value.trim(),
        totalAssets: toNumber(totalAssets.value, 'Total assets'),
        securities,
    };
}

async function rebalance(event) {
    event.preventDefault();
    hideError();
    results.hidden = true;

    let request;
    try {
        request = buildRequest();
    } catch (e) {
        showError(e.message);
        return;
    }

    rebalanceButton.disabled = true;
    try {
        const response = await fetch('/api/rebalance', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(request),
        });
        const body = await response.json();
        if (!response.ok) {
            showError(body.error || `Request failed with status ${response.status}`);
            return;
        }
        showResults(body);
    } catch (e) {
        showError(`Could not reach the server: ${e.message}`);
    } finally {
        rebalanceButton.disabled = false;
    }
}

function showResults(body) {
    resultsBody.replaceChildren(...body.orders.map((order) => {
        const row = document.createElement('tr');
        row.dataset.testid = 'result-row';
        row.dataset.ticker = order.ticker;
        row.append(
            cell(order.ticker, 'result-ticker'),
            cell(percent.format(order.targetVariance), 'result-target-variance', 'num'),
            cell(order.action, 'result-action', `action action-${order.action}`),
            cell(String(order.quantity), 'result-shares', 'num'),
            cell(money.format(order.tradeValue), 'result-trade-value', 'num'),
            cell(percent.format(order.percentAfterTrade), 'result-percent-after', 'num'),
            cell(percent.format(order.targetVarianceAfterTrade), 'result-variance-after', 'num'),
        );
        return row;
    }));
    document.querySelector('[data-testid="total-shares-to-buy"]').textContent = String(body.totalSharesToBuy);
    document.querySelector('[data-testid="total-shares-to-sell"]').textContent = String(body.totalSharesToSell);
    document.querySelector('[data-testid="net-cash"]').textContent = money.format(body.netCashFlow);
    results.hidden = false;
}

function cell(text, testId, className) {
    const td = document.createElement('td');
    td.textContent = text;
    td.dataset.testid = testId;
    if (className) {
        td.className = className;
    }
    return td;
}

function showError(message) {
    errorBox.textContent = message;
    errorBox.hidden = false;
}

function hideError() {
    errorBox.textContent = '';
    errorBox.hidden = true;
}

form.addEventListener('submit', rebalance);
securitiesBody.addEventListener('input', updateSums);
document.getElementById('add-security').addEventListener('click', () => {
    addRow().querySelector('input').focus();
});
document.getElementById('load-example').addEventListener('click', () => loadAccount(BRIEF_EXAMPLE));

loadAccount(BRIEF_EXAMPLE);
