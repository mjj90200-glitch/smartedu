import http from 'node:http';
import { randomUUID } from 'node:crypto';
import { DshProcess } from './dsh-process.mjs';
import { prepareProfile } from './prepare-profile.mjs';

const sessions = new Map();
const MAX_SESSIONS = Number(process.env.MAX_SESSIONS || 2);
prepareProfile();

function json(res, status, body) {
  const data = JSON.stringify(body);
  res.writeHead(status, { 'Content-Type': 'application/json' });
  res.end(data);
}

async function readBody(req) {
  const chunks = [];
  for await (const chunk of req) chunks.push(chunk);
  if (!chunks.length) return {};
  return JSON.parse(Buffer.concat(chunks).toString('utf8'));
}

export function createServer() {
  return http.createServer(async (req, res) => {
    const url = new URL(req.url, 'http://localhost');
    const parts = url.pathname.split('/').filter(Boolean);

    if (req.method === 'GET' && url.pathname === '/health') {
      return json(res, 200, { status: 'ok', sessions: sessions.size });
    }

    if (req.method === 'POST' && url.pathname === '/v1/sessions') {
      for (const [id, proc] of sessions) {
        if (proc.exited) sessions.delete(id);
      }
      if (sessions.size >= MAX_SESSIONS) {
        return json(res, 429, { message: 'too many sessions' });
      }
      try {
        const body = await readBody(req);
        const id = randomUUID();
        const proc = new DshProcess({
          id,
          instructions: body.instructions,
          mcpToken: body.mcpToken
        });
        await proc.start();
        sessions.set(id, proc);
        return json(res, 200, { sessionId: id });
      } catch (error) {
        return json(res, 500, { message: error.message });
      }
    }

    if (parts[0] === 'v1' && parts[1] === 'sessions' && parts[2]) {
      const proc = sessions.get(parts[2]);
      if (!proc) return json(res, 404, { message: 'session not found' });

      if (req.method === 'POST' && parts[3] === 'messages') {
        const body = await readBody(req);
        try {
          const result = await proc.send(body.text);
          return json(res, 200, { messageId: result?.messageId ?? null });
        } catch (error) {
          return json(res, 500, { message: error.message });
        }
      }
      if (req.method === 'GET' && parts[3] === 'events') {
        const after = Number(url.searchParams.get('after') || 0);
        return json(res, 200, { events: proc.eventsAfter(after) });
      }
      if (req.method === 'POST' && parts[3] === 'cancel') {
        await proc.close();
        sessions.delete(parts[2]);
        return json(res, 200, { ok: true });
      }
    }

    return json(res, 404, { message: 'not found' });
  });
}

if (process.argv[1] && import.meta.url === new URL(`file://${process.argv[1]}`).href) {
  const port = Number(process.env.PORT || 8090);
  createServer().listen(port, process.env.HOST || '127.0.0.1', () => {
    process.stdout.write(`xiaozhi-runtime listening on ${port}\n`);
  });
}
