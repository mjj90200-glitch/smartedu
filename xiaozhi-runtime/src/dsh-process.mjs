import { spawn } from 'node:child_process';
import { createInterface } from 'node:readline';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const PATCH = path.join(here, '..', 'profile', 'mcp.patch.yml');

/**
 * 一个 dsh 子进程对应一个会话。负责 JSON-RPC 握手、事件缓存、超时回收。
 */
export class DshProcess {
  constructor({ id, instructions, mcpToken, timeoutMs = 300000 }) {
    this.id = id;
    this.instructions = instructions || '';
    this.mcpToken = mcpToken || '';
    this.timeoutMs = timeoutMs;
    this.events = [];
    this.pending = new Map();
    this.nextId = 1;
    this.exited = false;
  }

  async start() {
    const bin = process.env.DSH_BIN || path.join(here, '..', 'node_modules', '.bin', 'dsh');
    const profileName = process.env.DSH_PROFILE_NAME || 'xiaozhi';
    const args = ['--profile', profileName];
    const isScript = bin.endsWith('.mjs') || bin.endsWith('.js');
    const command = isScript ? process.execPath : bin;
    const spawnArgs = isScript ? [bin, ...args] : args;
    this.child = spawn(command, spawnArgs, {
      cwd: process.env.DSH_WORKSPACE || process.cwd(),
      env: (() => {
        const env = {
          ...process.env,
          DSH_HOME: process.env.DSH_HOME || path.join(process.cwd(), '.dsh-home'),
          DSH_PROFILE: profileName,
          DSH_SYSTEM_PROMPT: this.instructions,
          MCP_URL: process.env.MCP_URL || 'http://127.0.0.1:8080/api/mcp',
          MCP_TOKEN: this.mcpToken
        };
        delete env.DSH_PROFILE_DIR;
        delete env.DSH_SESSION_ID;
        delete env.DSH_SHELL;
        delete env.DSH_WEB_URL;
        return env;
      })(),
      stdio: ['pipe', 'pipe', 'pipe']
    });

    this.child.on('error', (error) => {
      this.exited = true;
      for (const { reject } of this.pending.values()) reject(error);
      this.pending.clear();
    });
    this.child.on('exit', (code) => {
      this.exited = true;
      for (const { reject } of this.pending.values()) {
        reject(new Error(`dsh exited with code ${code}`));
      }
      this.pending.clear();
    });
    this.child.stderr.on('data', (chunk) => {
      process.stderr.write(`[dsh ${this.id}] ${chunk}`);
    });
    createInterface({ input: this.child.stdout }).on('line', (line) => this.onLine(line));

    this.timer = setTimeout(() => this.close(), this.timeoutMs);
    await this.request('initialize', {
      provider: 'deepseek-official',
      model: process.env.DSH_MODEL || 'deepseek-chat',
      cwd: process.env.DSH_WORKSPACE || process.cwd(),
      maxTokens: Number(process.env.DSH_MAX_TOKENS || 4096)
    });
  }

  onLine(line) {
    let message;
    try { message = JSON.parse(line); } catch { return; }
    if (message.id !== undefined && this.pending.has(message.id)) {
      const { resolve, reject } = this.pending.get(message.id);
      this.pending.delete(message.id);
      if (message.error) reject(new Error(message.error.message));
      else resolve(message.result);
      return;
    }
    if (message.method === 'session.event') {
      const event = message.params?.event;
      if (event) {
        this.events.push({ seq: event.seq, type: event.type, payload: event.data });
      }
    }
  }

  request(method, params) {
    if (this.exited) return Promise.reject(new Error('dsh process exited'));
    const id = this.nextId++;
    return new Promise((resolve, reject) => {
      this.pending.set(id, { resolve, reject });
      this.child.stdin.write(JSON.stringify({ jsonrpc: '2.0', id, method, params }) + '\n');
    });
  }

  send(text) {
    return this.request('session/prompt', {
      sessionId: this.id,
      contentBlocks: [{ type: 'text', text }]
    });
  }

  eventsAfter(after) {
    return this.events.filter((event) => event.seq > after);
  }

  async close() {
    clearTimeout(this.timer);
    if (!this.child || this.exited) return;
    try {
      this.child.stdin.write(JSON.stringify({ jsonrpc: '2.0', id: this.nextId++, method: 'shutdown' }) + '\n');
    } catch {}
    setTimeout(() => {
      if (!this.exited) this.child.kill('SIGKILL');
    }, 1000).unref();
  }
}
