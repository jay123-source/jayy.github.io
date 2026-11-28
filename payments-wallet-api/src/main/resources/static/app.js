const senderId = 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa';
const recipientId = 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb';
const webhookSecret = 'local-webhook-secret';
let senderBalance = 100000;
let recipientBalance = 25000;

const state = document.querySelector('#api-state');
const apiLabel = state.querySelector('span');
const money = value => Number(value).toLocaleString('en-NG', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

async function checkHealth() {
  state.className = 'api-state checking';
  apiLabel.textContent = 'Checking service…';
  try {
    const response = await fetch('/actuator/health', { cache: 'no-store' });
    const health = await response.json();
    if (!response.ok || health.status !== 'UP') throw new Error('Service unavailable');
    state.className = 'api-state';
    apiLabel.textContent = 'API and database online';
  } catch {
    state.className = 'api-state down';
    apiLabel.textContent = 'API unavailable';
  }
}
document.querySelector('#refresh-health').addEventListener('click', checkHealth);
checkHealth();

function showResult(element, title, message, failed = false) {
  element.hidden = false;
  element.className = `result-box${failed ? ' error' : ''}`;
  element.replaceChildren();
  const heading = document.createElement('strong');
  heading.textContent = title;
  const detail = document.createElement('span');
  detail.textContent = message;
  element.append(heading, detail);
}

document.querySelector('#transfer-form').addEventListener('submit', async event => {
  event.preventDefault();
  const amount = Number(document.querySelector('#amount').value);
  const resultBox = document.querySelector('#transfer-result');
  if (!Number.isFinite(amount) || amount <= 0 || amount > senderBalance) {
    showResult(resultBox, 'Transfer not sent', 'Enter a positive amount no greater than the sender’s available sample balance.', true);
    return;
  }
  const button = event.currentTarget.querySelector('button');
  button.disabled = true;
  button.firstElementChild.textContent = 'Sending securely…';
  const key = `ledger-lab-${crypto.randomUUID()}`;
  try {
    const credentials = btoa('demo:change-me');
    const response = await fetch('/api/v1/transfers', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Idempotency-Key': key, Authorization: `Basic ${credentials}` },
      body: JSON.stringify({ fromWallet: senderId, toWallet: recipientId, amount: amount.toFixed(2) }),
    });
    const data = await response.json();
    if (!response.ok) throw new Error(data.error || `Request failed (${response.status})`);
    senderBalance -= amount;
    recipientBalance += amount;
    document.querySelector('#sender-balance').textContent = money(senderBalance);
    document.querySelector('#recipient-balance').textContent = money(recipientBalance);
    showResult(resultBox, 'Transfer recorded', `₦${money(amount)} moved to Tunde’s sample wallet. Reference: ${data.id}${data.replayed ? ' (safe retry)' : ''}.`);
  } catch (error) {
    showResult(resultBox, 'Transfer not completed', error.message, true);
  } finally {
    button.disabled = false;
    button.firstElementChild.textContent = 'Send sample transfer';
    checkHealth();
  }
});

async function signBody(body) {
  const encoder = new TextEncoder();
  const key = await crypto.subtle.importKey('raw', encoder.encode(webhookSecret), { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
  const signature = await crypto.subtle.sign('HMAC', key, encoder.encode(body));
  return [...new Uint8Array(signature)].map(byte => byte.toString(16).padStart(2, '0')).join('');
}

document.querySelector('#webhook-button').addEventListener('click', async event => {
  const button = event.currentTarget;
  const resultBox = document.querySelector('#webhook-result');
  button.disabled = true;
  button.firstElementChild.textContent = 'Verifying update…';
  const eventId = `ledger-lab-${crypto.randomUUID()}`;
  const body = JSON.stringify({ event: 'payment.success', data: { id: eventId, amount: 100000, currency: 'NGN', status: 'success' } });
  try {
    const signature = await signBody(body);
    const response = await fetch('/api/v1/webhooks/paystack', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Provider-Event-Id': eventId, 'X-Webhook-Signature': signature },
      body,
    });
    const message = await response.text();
    if (!response.ok) throw new Error(message || `Request failed (${response.status})`);
    showResult(resultBox, 'Payment update accepted', 'The signature checked out and the sample event was recorded once. No provider was contacted.');
  } catch (error) {
    showResult(resultBox, 'Update not accepted', error.message, true);
  } finally {
    button.disabled = false;
    button.firstElementChild.textContent = 'Send a test payment update';
  }
});

async function adminFetch(path, username, password) {
  return fetch(path, { headers: { Authorization: `Basic ${btoa(`${username}:${password}`)}` }, cache: 'no-store' });
}

document.querySelector('#roles-button').addEventListener('click', async event => {
  const button = event.currentTarget;
  const result = document.querySelector('#roles-result');
  button.disabled = true;
  button.firstElementChild.textContent = 'Checking roles…';
  try {
    const customer = await adminFetch('/api/v1/admin/ledger/health', 'demo', 'change-me');
    const admin = await adminFetch('/api/v1/admin/ledger/health', 'admin', 'change-me-too');
    if (customer.status === 403 && admin.ok && (await admin.text()) === 'ledger-ready') {
      showResult(result, 'Role checks passed', 'Customer account was denied admin access (403). Admin account was allowed (200).');
    } else {
      throw new Error(`Expected customer 403 and admin 200; received ${customer.status} and ${admin.status}.`);
    }
  } catch (error) {
    showResult(result, 'Could not complete role check', `${error.message} The local demo uses demo/change-me and admin/change-me-too.`, true);
  } finally {
    button.disabled = false;
    button.firstElementChild.textContent = 'Check customer and admin access';
  }
});

document.querySelector('#rate-button').addEventListener('click', async event => {
  const button = event.currentTarget;
  const result = document.querySelector('#rate-result');
  button.disabled = true;
  button.firstElementChild.textContent = 'Sending a short burst…';
  try {
    const auth = btoa('admin:change-me-too');
    const checks = await Promise.all(Array.from({ length: 130 }, (_, index) =>
      fetch(`/api/v1/admin/audit?limit=1&rateProbe=${Date.now()}-${index}`, { headers: { Authorization: `Basic ${auth}` }, cache: 'no-store' }).then(response => response.status).catch(() => 0)));
    const limited = checks.filter(status => status === 429).length;
    if (limited > 0) showResult(result, 'Rate limit is active', `${limited} of ${checks.length} test requests received HTTP 429 after the per-minute allowance was reached.`);
    else showResult(result, 'No rate-limit response yet', `All ${checks.length} requests completed without HTTP 429. Confirm the app is restarted with the rate limiter enabled, then try again after a minute.`, true);
  } catch (error) {
    showResult(result, 'Rate-limit check failed', error.message, true);
  } finally {
    button.disabled = false;
    button.firstElementChild.textContent = 'Run rate-limit check';
    checkHealth();
  }
});

document.querySelector('#audit-button').addEventListener('click', async event => {
  const button = event.currentTarget;
  const result = document.querySelector('#audit-result');
  button.disabled = true;
  button.firstElementChild.textContent = 'Loading audit entries…';
  try {
    const response = await adminFetch('/api/v1/admin/audit?limit=8', 'admin', 'change-me-too');
    if (!response.ok) throw new Error(`Audit endpoint returned ${response.status}.`);
    const entries = await response.json();
    result.hidden = false;
    result.className = 'result-box audit-result';
    result.replaceChildren();
    const heading = document.createElement('strong');
    heading.textContent = entries.length ? `${entries.length} recent audit entr${entries.length === 1 ? 'y' : 'ies'}` : 'No transfer activity yet';
    result.append(heading);
    if (entries.length) {
      const list = document.createElement('ul');
      for (const entry of entries) {
        const item = document.createElement('li');
        const timestamp = new Date(entry.created_at).toLocaleString();
        const details = typeof entry.details === 'string' ? JSON.parse(entry.details) : entry.details;
        item.textContent = `${timestamp} · ${entry.actor} · ${entry.action} · ${details?.amount ?? ''} ${details?.currency ?? ''}`;
        list.append(item);
      }
      result.append(list);
    } else {
      const note = document.createElement('span');
      note.textContent = 'Send a sample transfer first; successful transfers are written here.';
      result.append(note);
    }
  } catch (error) {
    showResult(result, 'Could not load audit entries', `${error.message} The local demo admin login is admin/change-me-too.`, true);
  } finally {
    button.disabled = false;
    button.firstElementChild.textContent = 'View recent audit entries';
  }
});
