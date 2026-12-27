import fs from 'node:fs';

function readStdin() {
  try {
    return fs.readFileSync(0, 'utf8');
  } catch {
    return '';
  }
}

function respond(payload) {
  process.stdout.write(JSON.stringify(payload));
}

const raw = readStdin().trim();
if (!raw) {
  respond({ decision: 'allow' });
  process.exit(0);
}

let input;
try {
  input = JSON.parse(raw);
} catch {
  respond({ decision: 'allow' });
  process.exit(0);
}

const toolName = input?.toolCall?.name || '';
const args = input?.toolCall?.args || {};

const isSecretEnvPath = (value) => {
  if (typeof value !== 'string') return false;
  const normalized = value.replace(/\\/g, '/').toLowerCase();
  if (normalized.endsWith('.env.example')) return false;
  return /(^|\/)\.env(\.[^/]+)?$/.test(normalized) || normalized.includes('/nit-ai/.env');
};

if (toolName === 'read_file' && isSecretEnvPath(args.Path)) {
  respond({
    decision: 'deny',
    reason: 'Blocked by nit-ai env-secret-guard: never read actual .env files. Inspect .env.example instead.'
  });
  process.exit(0);
}

if (toolName === 'run_command' && typeof args.CommandLine === 'string') {
  const cmd = args.CommandLine;
  const readsEnv = /\b(get-content|cat|type|more|less|head|tail)\b[^\n]*\.env\b(?!\.example)/i.test(cmd);
  if (readsEnv) {
    respond({
      decision: 'deny',
      reason: 'Blocked by nit-ai env-secret-guard: never print or read actual .env contents in shell commands.'
    });
    process.exit(0);
  }
}

respond({ decision: 'allow' });
