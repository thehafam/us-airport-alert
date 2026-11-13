import { readFileSync } from 'node:fs';

export interface Airport { c: string; n: string; city: string; st: string; lat: number; lon: number; t: 'L' | 'M' | 'S' }

export const AIRPORTS: Airport[] = JSON.parse(
  readFileSync(new URL('../../data/us-airports.json', import.meta.url), 'utf8'),
);
const BY_CODE = new Map(AIRPORTS.map((a) => [a.c, a]));

export const isUsAirport = (code: string) => BY_CODE.has(code);
export const airportName = (code: string) => BY_CODE.get(code)?.n ?? code;
