import * as fs from 'fs';
import * as os from 'os';
import * as path from 'path';

/** Portfolio row counts assume USD/EUR rates exist; a fresh data dir has no fx-rates.json. */
export function ensureFxRates(): void {
  const dir = path.join(os.homedir(), '.finance-app', 'data');
  const file = path.join(dir, 'fx-rates.json');
  if (fs.existsSync(file)) return;
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(file, JSON.stringify({ USD: 0.90, EUR: 1.05 }), 'utf-8');
}
