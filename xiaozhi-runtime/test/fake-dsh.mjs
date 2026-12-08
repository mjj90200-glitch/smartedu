import { createInterface } from 'node:readline';

const send = (obj) => process.stdout.write(JSON.stringify(obj) + '\n');
const rl = createInterface({ input: process.stdin });

rl.on('line', (line) => {
  let message;
  try { message = JSON.parse(line); } catch { return; }
  if (message.method === 'initialize') {
    send({ jsonrpc: '2.0', id: message.id, result: { serverInfo: { name: 'fake', version: '1' } } });
  }
  if (message.method === 'session/prompt') {
    send({ jsonrpc: '2.0', id: message.id, result: { messageId: 'm1' } });
    send({ jsonrpc: '2.0', method: 'session.event', params: { sessionId: message.params.sessionId, event: {
      seq: 1, type: 'assistant/message', data: { text: 'ok' } } } });
    send({ jsonrpc: '2.0', method: 'session.status', params: { sessionId: message.params.sessionId, status: 'idle' } });
  }
  if (message.method === 'shutdown') {
    send({ jsonrpc: '2.0', id: message.id, result: {} });
    process.exit(0);
  }
});
