import http from 'node:http';
import { randomUUID } from 'node:crypto';

const server = http.createServer((req, res) => {
  let body = '';
  req.on('data', c => body += c);
  req.on('end', () => {
    console.log('REQ', req.method, req.url, 'auth=', req.headers.authorization, 'accept=', req.headers.accept, 'body=', body.slice(0, 300));
    if (req.method !== 'POST') { res.writeHead(405).end(); return; }
    let msg; try { msg = JSON.parse(body); } catch { res.writeHead(400).end(); return; }
    const reply = (obj, sid) => {
      const out = JSON.stringify(obj);
      res.writeHead(200, { 'Content-Type': 'application/json', 'Mcp-Session-Id': sid || 'stub-session' });
      res.end(out);
    };
    if (msg.method === 'server/discover') {
      reply({ jsonrpc: '2.0', id: msg.id, result: {
        protocolVersion: '2026-07-28',
        supportedVersions: ['2026-07-28', '2025-11-25'],
        capabilities: { tools: {} },
        serverInfo: { name: 'xiaozhi-stub', version: '1.0.0' }
      }}); return;
    }
    if (msg.method === 'initialize') {
      const sid = randomUUID();
      const v = msg.params?.protocolVersion || '2025-11-25';
      reply({ jsonrpc: '2.0', id: msg.id, result: {
        protocolVersion: v,
        capabilities: { tools: {} },
        serverInfo: { name: 'xiaozhi-stub', version: '1.0.0' }
      }}, sid); return;
    }
    if (msg.method === 'notifications/initialized') { res.writeHead(202).end(); return; }
    if (msg.method === 'ping') { reply({ jsonrpc: '2.0', id: msg.id, result: {} }); return; }
    if (msg.method === 'tools/list') {
      reply({ jsonrpc: '2.0', id: msg.id, result: { tools: [{
        name: 'ping_tool', description: '返回 pong', inputSchema: { type: 'object', properties: {}, additionalProperties: false }
      }]}}); return;
    }
    if (msg.method === 'tools/call') {
      console.log('TOOL CALL', JSON.stringify(msg.params));
      reply({ jsonrpc: '2.0', id: msg.id, result: { content: [{ type: 'text', text: 'pong' }] } }); return;
    }
    reply({ jsonrpc: '2.0', id: msg.id, error: { code: -32601, message: 'method not found' } });
  });
});
server.listen(9999, '127.0.0.1', () => console.log('mcp stub on 9999'));
