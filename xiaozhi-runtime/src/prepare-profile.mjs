import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const bundleDir = path.join(here, '..', 'profile', 'bundle');

/**
 * 在 DSH_HOME 下生成 xiaozhi profile：只挂自定义 bundle（无 shell），bundle 内含 MCP client。
 */
export function prepareProfile() {
  const home = process.env.DSH_HOME || path.join(process.cwd(), '.dsh-home');
  const profile = path.join(home, 'profiles', 'xiaozhi');
  fs.mkdirSync(profile, { recursive: true });
  fs.writeFileSync(path.join(profile, 'cordis.yml'), '[]\n');
  fs.writeFileSync(path.join(profile, 'package.json'), JSON.stringify({
    name: 'dsh-profile-xiaozhi',
    private: true,
    dsh: { profile: { bundles: ['xiaozhi-bundle'] } }
  }, null, 2) + '\n');

  const nodeModules = path.join(profile, 'node_modules');
  fs.mkdirSync(nodeModules, { recursive: true });
  const sourceModules = process.env.DSH_NODE_MODULES || path.join(here, '..', 'node_modules');
  const dshScope = path.join(sourceModules, '@deepseek-ai');
  if (!fs.existsSync(dshScope)) {
    console.warn(`跳过 profile 链接：找不到 @deepseek-ai 依赖 ${dshScope}`);
    return profile;
  }
  link(dshScope, path.join(nodeModules, '@deepseek-ai'));
  link(bundleDir, path.join(nodeModules, 'xiaozhi-bundle'));
  return profile;
}

function link(target, linkPath) {
  if (fs.existsSync(linkPath)) return;
  fs.symlinkSync(target, linkPath, 'dir');
}
