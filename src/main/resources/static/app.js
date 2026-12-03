// Front end for the banking API. Plain JavaScript (no framework) using fetch().
const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' });
const state = { accounts: [], selected: null };

async function api(path, options = {}) {
  const response = await fetch(path, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  });
  const body = response.status === 204 ? null : await response.json().catch(() => null);
  if (!response.ok) {
    const fieldErrors = body && body.fieldErrors
      ? ' (' + Object.entries(body.fieldErrors).map(([f, m]) => `${f}: ${m}`).join(', ') + ')'
      : '';
    throw new Error((body && body.message ? body.message : `Request failed (${response.status})`) + fieldErrors);
  }
  return body;
}

function showAlert(message, type = 'success') {
  const el = document.getElementById('alert');
  el.className = `alert alert-${type}`;
  el.textContent = message; // textContent, never innerHTML, so server text can't inject HTML
  clearTimeout(showAlert.timer);
  showAlert.timer = setTimeout(() => el.classList.add('d-none'), 6000);
}

function cell(text, className) {
  const td = document.createElement('td');
  td.textContent = text;
  if (className) td.className = className;
  return td;
}

function renderAccounts() {
  const body = document.getElementById('accounts-body');
  body.replaceChildren();
  let total = 0;
  for (const a of state.accounts) {
    total += Number(a.balance);
    const tr = document.createElement('tr');
    if (a.accountNumber === state.selected) tr.classList.add('table-active');
    tr.append(cell(a.accountNumber), cell(a.ownerName), cell(a.type),
      cell(usd.format(a.balance), 'text-end'));
    tr.addEventListener('click', () => selectAccount(a.accountNumber));
    body.append(tr);
  }
  if (!state.accounts.length) {
    const tr = document.createElement('tr');
    const td = cell('No accounts yet. Open one on the right.', 'text-muted text-center py-3');
    td.colSpan = 4;
    tr.append(td);
    body.append(tr);
  }
  document.getElementById('total-balance').textContent = usd.format(total);

  for (const select of document.querySelectorAll('.account-select')) {
    const previous = select.value;
    select.replaceChildren(...state.accounts.map(a => {
      const option = document.createElement('option');
      option.value = a.accountNumber;
      option.textContent = `${a.accountNumber} · ${a.ownerName} (${a.type.toLowerCase()})`;
      return option;
    }));
    if (previous) select.value = previous;
  }
  if (state.accounts.length > 1 && !document.getElementById('transfer-to').dataset.touched) {
    document.getElementById('transfer-to').selectedIndex = 1;
  }
}

async function loadAccounts() {
  state.accounts = await api('/api/accounts');
  renderAccounts();
  if (state.selected) await loadHistory(state.selected);
}

async function selectAccount(accountNumber) {
  state.selected = accountNumber;
  document.getElementById('cash-account').value = accountNumber;
  document.getElementById('transfer-from').value = accountNumber;
  renderAccounts();
  await loadHistory(accountNumber);
}

async function loadHistory(accountNumber) {
  const rows = await api(`/api/accounts/${encodeURIComponent(accountNumber)}/transactions`);
  document.getElementById('history-account').textContent = `· ${accountNumber}`;
  const body = document.getElementById('history-body');
  body.replaceChildren();
  for (const t of rows) {
    const incoming = t.type === 'DEPOSIT' || t.type === 'TRANSFER_IN';
    const tr = document.createElement('tr');
    tr.append(
      cell(new Date(t.timestamp).toLocaleString()),
      cell(t.type.replace('_', ' ').toLowerCase()),
      cell(t.description || ''),
      cell((incoming ? '+' : '−') + usd.format(t.amount), 'text-end ' + (incoming ? 'amount-in' : 'amount-out')),
      cell(usd.format(t.balanceAfter), 'text-end'));
    body.append(tr);
  }
  if (!rows.length) {
    const tr = document.createElement('tr');
    const td = cell('No transactions yet.', 'text-muted text-center py-3');
    td.colSpan = 5;
    tr.append(td);
    body.append(tr);
  }
}

document.getElementById('cash-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const action = event.submitter.dataset.action; // "deposit" or "withdraw"
  const account = document.getElementById('cash-account').value;
  try {
    await api(`/api/accounts/${encodeURIComponent(account)}/${action}`, {
      method: 'POST',
      body: JSON.stringify({
        amount: document.getElementById('cash-amount').value,
        description: document.getElementById('cash-description').value,
      }),
    });
    showAlert(`${action === 'deposit' ? 'Deposit' : 'Withdrawal'} completed.`);
    event.target.reset();
    state.selected = account;
    await loadAccounts();
  } catch (err) {
    showAlert(err.message, 'danger');
  }
});

document.getElementById('transfer-to').addEventListener('change', (e) => { e.target.dataset.touched = 'true'; });

document.getElementById('transfer-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const from = document.getElementById('transfer-from').value;
  try {
    const result = await api('/api/transfers', {
      method: 'POST',
      body: JSON.stringify({
        fromAccount: from,
        toAccount: document.getElementById('transfer-to').value,
        amount: document.getElementById('transfer-amount').value,
        description: document.getElementById('transfer-description').value,
      }),
    });
    showAlert(`Transferred ${usd.format(result.amount)} to ${result.toAccount}.`);
    document.getElementById('transfer-amount').value = '';
    document.getElementById('transfer-description').value = '';
    state.selected = from;
    await loadAccounts();
  } catch (err) {
    showAlert(err.message, 'danger');
  }
});

document.getElementById('open-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  try {
    const account = await api('/api/accounts', {
      method: 'POST',
      body: JSON.stringify({
        ownerName: document.getElementById('open-name').value,
        email: document.getElementById('open-email').value,
        type: document.getElementById('open-type').value,
        initialDeposit: document.getElementById('open-deposit').value || '0',
      }),
    });
    showAlert(`Opened ${account.type.toLowerCase()} account ${account.accountNumber}.`);
    event.target.reset();
    state.selected = account.accountNumber;
    await loadAccounts();
  } catch (err) {
    showAlert(err.message, 'danger');
  }
});

loadAccounts()
  .then(() => { if (state.accounts.length) return selectAccount(state.accounts[0].accountNumber); })
  .catch(err => showAlert(err.message, 'danger'));
