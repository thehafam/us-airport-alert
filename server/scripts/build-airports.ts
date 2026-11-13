// OurAirports → 미국(+영토) 정기편 공항 목록. 실행: npm run build:airports
import { writeFileSync } from 'node:fs';

const SRC = 'https://davidmegginson.github.io/ourairports-data/airports.csv';
const COUNTRIES = new Set(['US', 'PR', 'GU', 'VI', 'AS', 'MP']);
const TYPES: Record<string, string> = { large_airport: 'L', medium_airport: 'M', small_airport: 'S' };

function parseLine(line: string): string[] {
  const out: string[] = []; let cur = ''; let q = false;
  for (let i = 0; i < line.length; i++) {
    const ch = line[i];
    if (q) { if (ch === '"') { if (line[i + 1] === '"') { cur += '"'; i++; } else q = false; } else cur += ch; }
    else if (ch === '"') q = true;
    else if (ch === ',') { out.push(cur); cur = ''; }
    else cur += ch;
  }
  out.push(cur); return out;
}

const res = await fetch(SRC, { signal: AbortSignal.timeout(30_000) });
if (!res.ok) throw new Error(`HTTP ${res.status}`);
const [header, ...rows] = (await res.text()).split(/\r?\n/).filter(Boolean);
const h = Object.fromEntries(parseLine(header).map((k, i) => [k, i]));
const list = rows.map(parseLine)
  .filter((r) => COUNTRIES.has(r[h.iso_country]) && r[h.scheduled_service] === 'yes'
    && /^[A-Z]{3}$/.test(r[h.iata_code]) && TYPES[r[h.type]])
  .map((r) => ({
    c: r[h.iata_code], n: r[h.name], city: r[h.municipality],
    st: r[h.iso_region].split('-')[1] ?? r[h.iso_country],
    lat: +(+r[h.latitude_deg]).toFixed(4), lon: +(+r[h.longitude_deg]).toFixed(4), t: TYPES[r[h.type]],
  }))
  .sort((a, b) => a.c.localeCompare(b.c));
writeFileSync(new URL('../data/us-airports.json', import.meta.url), JSON.stringify(list));
console.log(`airports: ${list.length}`);
