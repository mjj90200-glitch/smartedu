import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { createServer } from '../src/server.mjs';

const here = path.dirname(fileURLToPath(import.meta.url));
let server;
let base;

before(async () => {
  process.env.DSH_BIN = path.join(here, 'fake-dsh.mjs');
  process.env.MAX_SESSIONS = '2';
  server = createServer();
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  base = `http://127.0.0.1:${server.address().port}`;
});

after(() => server.close());

test('creates a session, sends a prompt and reads events', async () => {
  const created = await fetch(`${base}/v1/sessions`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ instructions: 'test', mode: 'manual', mcpToken: 'tok' })
  }).then((r) => r.json());
  assert.ok(created.sessionId);

  await fetch(`${base}/v1/sessions/${created.sessionId}/messages`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ text: '只回答 OK' })
  });
  await new Promise((resolve) => setTimeout(resolve, 300));

  const events = await fetch(`${base}/v1/sessions/${created.sessionId}/events?after=0`).then((r) => r.json());
  assert.equal(events.events[0].seq, 1);
  assert.equal(events.events[0].type, 'assistant/message');

  await fetch(`${base}/v1/sessions/${created.sessionId}/cancel`, { method: 'POST' });
  const health = await fetch(`${base}/health`).then((r) => r.json());
  assert.equal(health.sessions, 0);
});
