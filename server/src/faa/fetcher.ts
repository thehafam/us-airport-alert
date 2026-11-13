import { parseFaaXml } from './parser.js';
import type { FaaSnapshot } from './types.js';

export const FAA_URL = 'https://nasstatus.faa.gov/api/airport-status-information';

export async function fetchFaaSnapshot(
  { timeoutMs = 10_000, retries = 2 } = {},
): Promise<FaaSnapshot> {
  let lastErr: unknown;
  for (let i = 0; i <= retries; i++) {
    try {
      const res = await fetch(FAA_URL, {
        signal: AbortSignal.timeout(timeoutMs),
        headers: { Accept: 'application/xml' },
      });
      if (!res.ok) throw new Error(`FAA HTTP ${res.status}`);
      return parseFaaXml(await res.text());
    } catch (e) {
      lastErr = e;
      if (i < retries) await new Promise((r) => setTimeout(r, 1000 * 2 ** i));
    }
  }
  throw new Error(`FAA fetch failed after ${retries + 1} attempts: ${String(lastErr)}`);
}
