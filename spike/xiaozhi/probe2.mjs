import { spawn } from 'node:child_process';
import { createInterface } from 'node:readline';
const DSH = '/Applications/DSH Desktop.app/Contents/Resources/app/node_modules/@deepseek-ai/dsh/lib/bin.js';
const child = spawn(process.execPath, [DSH, '--profile', 'sdk', '--patch', '/tmp/xiaozhi-spike/mcp.patch.yml'], {
  cwd: '/tmp/xiaozhi-spike/ws',
  env: { ...process.env, DSH_HOME: '/tmp/xiaozhi-dsh-home-mcp', MCP_TOKEN: 'spike-token' },
  stdio: ['pipe', 'pipe', 'pipe']
});
const rl = createInterface({ input: child.stdout });
const send = (o) => child.stdin.write(JSON.stringify(o) + '\n');
let toolsShown = false;
rl.on('line', (line) => {
  let m; try { m = JSON.parse(line); } catch { return; }
  if (m.method === 'session.event') {
    const e = m.params.event;
    if (e.type === 'request/header' && !toolsShown) {
      toolsShown = true;
      console.log('TOOLS', JSON.stringify(e.data.header.tools.map(t => t.name)));
    }
    if (e.type === 'assistant/message') console.log('ASSISTANT', JSON.stringify(e.data.message.content).slice(0, 500));
    if (e.type === 'tool/result') console.log('TOOLRESULT', JSON.stringify(e.data).slice(0, 500));
    if (e.type === 'turn/end') console.log('TURNEND', JSON.stringify(e.data.reason));
  }
  if (m.method === 'session.status' && m.params.status === 'idle') {
    send({ jsonrpc: '2.0', id: 99, method: 'shutdown' });
    setTimeout(() => { child.kill(); process.exit(0); }, 1500);
  }
  if (m.id === 1 && m.result) {
    send({ jsonrpc: '2.0', id: 2, method: 'session/prompt', params: {
      sessionId: 'spike-mcp-' + Date.now(),
      contentBlocks: [{ type: 'text', text: '调用 mcp__xiaozhi__ping_tool 工具，把它返回的内容原样告诉我。不要做别的事。' }]
    }});
  }
  if (m.id === 2 && m.error) console.log('PROMPTERR', JSON.stringify(m.error));
});
child.stderr.on('data', d => console.log('STDERR', d.toString().slice(0, 600)));
child.on('exit', c => console.log('EXIT', c));
send({ jsonrpc: '2.0', id: 1, method: 'initialize', params: {
  provider: 'deepseek-official', model: 'deepseek-chat', cwd: '/tmp/xiaozhi-spike/ws', maxTokens: 1024
}});
setTimeout(() => { console.log('TIMEOUT'); child.kill(); process.exit(1); }, 120000);
