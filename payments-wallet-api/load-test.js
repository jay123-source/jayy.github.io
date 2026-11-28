import http from 'k6/http';
import { check } from 'k6';
import encoding from 'k6/encoding';

export const options = {
  scenarios: { transfers: { executor: 'constant-arrival-rate', rate: 2, timeUnit: '1s', duration: '30s', preAllocatedVUs: 4, maxVUs: 10 } },
  thresholds: { http_req_failed: ['rate<0.01'] },
};
const base = __ENV.BASE_URL || 'http://localhost:8080';
const from = __ENV.FROM_WALLET || 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa';
const to = __ENV.TO_WALLET || 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb';
export default function () {
  const auth = encoding.b64encode(`${__ENV.API_USER || 'demo'}:${__ENV.API_PASSWORD || 'change-me'}`);
  const res = http.post(`${base}/api/v1/transfers`, JSON.stringify({ fromWallet: from, toWallet: to, amount: '0.01' }), {
    headers: { 'Content-Type': 'application/json', 'Idempotency-Key': `k6-${__VU}-${__ITER}-${Date.now()}`, Authorization: `Basic ${auth}` },
  });
  check(res, { 'transfer created': r => r.status === 201 });
}
