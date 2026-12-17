// Reglas simplificadas de app/.../data/AlertRules.kt. Severidad: 1 amarillo, 2 naranja, 3 rojo.
export const TYPES = {
  RAIN: ['Lluvias', '🌧️'], STORM: ['Tormentas', '⛈️'], HEAT: ['Calor', '🌡️'], FOG: ['Niebla', '🌫️'],
  WIND: ['Viento', '💨'], WAVES: ['Oleaje', '🌊'], SNOW_COLD: ['Nieve y frío', '❄️'], DUST: ['Calima', '🏜️'],
};
export const SEV = ['', 'Amarillo', 'Naranja', 'Rojo'];
const R = {
  RAIN1: { y: 15, o: 30, r: 60, asc: 1, k: 1, cap: 3 }, RAIN12: { y: 40, o: 80, r: 120, asc: 1, k: 1, cap: 3 },
  HEAT: { y: 36, o: 39, r: 42, asc: 1, k: 2, cap: 3 }, COLD: { y: -5, o: -10, r: -15, asc: 0, k: 2, cap: 3 },
  SNOW24: { y: 5, o: 20, r: 30, asc: 1, k: 1, cap: 3 }, WIND: { y: 70, o: 90, r: 120, asc: 1, k: 2, cap: 3 },
  WAVES: { y: 4, o: 6, r: 8, asc: 1, k: 3, cap: 3 }, DUST: { y: 100, o: 250, r: 500, asc: 1, k: 3, cap: 2 },
  FOG: { y: 1000, o: 500, r: 200, asc: 0, k: 3, cap: 1 },
};
const ok = (v) => v != null && !Number.isNaN(v);
function sev(v, r) {
  if (!ok(v)) return 0;
  const s = r.asc ? (v >= r.r ? 3 : v >= r.o ? 2 : v >= r.y ? 1 : 0) : (v <= r.r ? 3 : v <= r.o ? 2 : v <= r.y ? 1 : 0);
  return Math.min(s, r.cap);
}
// Mejor valor sostenido k horas seguidas y su inicio.
function sustained(v, k, asc) {
  let best = null, bi = -1;
  for (let s = 0; s + k <= v.length; s++) {
    let w = asc ? Infinity : -Infinity, good = true;
    for (let j = s; j < s + k; j++) { if (!ok(v[j])) { good = false; break; } w = asc ? Math.min(w, v[j]) : Math.max(w, v[j]); }
    if (good && (bi < 0 || (asc ? w > best : w < best))) { best = w; bi = s; }
  }
  return bi < 0 ? null : [best, bi];
}
function episode(v, from, y, asc) {
  const g = (i) => ok(v[i]) && (asc ? v[i] >= y : v[i] <= y);
  let s = from, e = from;
  while (s > 0 && g(s - 1)) s--;
  while (e < v.length - 1 && g(e + 1)) e++;
  return [s, e];
}
const rolling = (v, w) => v.map((_, i) => { let t = 0; for (let j = Math.max(0, i - w + 1); j <= i; j++) t += ok(v[j]) ? v[j] : 0; return t; });
function sust(d, rule, vals, title, fmt, type) {
  const r = sustained(vals, rule.k, rule.asc); if (!r) return null;
  const s = sev(r[0], rule); if (!s) return null;
  const [a, b] = episode(vals, r[1], rule.y, rule.asc);
  let pi = a; for (let i = a; i <= b; i++) if (ok(vals[i]) && (rule.asc ? vals[i] > vals[pi] : vals[i] < vals[pi])) pi = i;
  return { type, sev: s, title, detail: fmt(vals[pi]), start: d.times[a], end: d.times[b] };
}
function accum(d, rule, hourly, win, title, fmt, type) {
  if (!hourly.length) return null;
  const sums = rolling(hourly, win);
  let pk = 0; sums.forEach((x, i) => { if (x > sums[pk]) pk = i; });
  const s = sev(sums[pk], rule); if (!s) return null;
  const [, e0] = episode(sums, pk, rule.y, true);
  const wet = (i) => ok(hourly[i]) && hourly[i] > 0;
  let st = pk; for (let i = Math.max(0, pk - win + 1); i <= pk; i++) if (wet(i)) { st = i; break; }
  let en = pk; for (let i = e0; i >= pk; i--) if (wet(i)) { en = i; break; }
  return { type, sev: s, title, detail: fmt(sums[pk]), start: d.times[st], end: d.times[en] };
}
const top = (...a) => a.filter(Boolean).sort((x, y) => y.sev - x.sev)[0] || null;
const lc = (s) => s.charAt(0).toLowerCase() + s.slice(1);

// d: {times, temp, precip, snow, code, gusts, vis, dust}
export function evaluate(d) {
  const out = [];
  const rain = top(
    sust(d, R.RAIN1, d.precip, 'Lluvia fuerte', (v) => `hasta ${v.toFixed(0)} mm/h`, 'RAIN'),
    accum(d, R.RAIN12, d.precip, 12, 'Lluvia persistente', (v) => `${v.toFixed(0)} mm en 12 h`, 'RAIN'));
  if (rain) out.push(rain);
  const heat = sust(d, R.HEAT, d.temp, 'Calor intenso', (v) => `máxima ${v.toFixed(0)} °C`, 'HEAT');
  if (heat) out.push(heat);
  const cold = sust(d, R.COLD, d.temp, 'Frío intenso', (v) => `mínima ${v.toFixed(0)} °C`, 'SNOW_COLD');
  const snow = accum(d, R.SNOW24, d.snow, 24, 'Nevada', (v) => `${v.toFixed(0)} cm en 24 h`, 'SNOW_COLD');
  const parts = [snow && `nieve: ${lc(snow.detail)}`, cold && `frío intenso: ${lc(cold.detail)}`].filter(Boolean);
  if (parts.length) {
    const c = [snow, cold].filter(Boolean);
    const detail = parts.join('; ');
    out.push({ type: 'SNOW_COLD', sev: Math.max(...c.map((x) => x.sev)), title: 'Nieve y frío', detail: detail[0].toUpperCase() + detail.slice(1),
      start: c.map((x) => x.start).sort()[0], end: c.map((x) => x.end).sort().pop() });
  }
  [
    sust(d, R.WIND, d.gusts, 'Viento fuerte', (v) => `rachas de ${v.toFixed(0)} km/h`, 'WIND'),
    sust(d, R.DUST, d.dust, 'Calima', (v) => `polvo ${v.toFixed(0)} µg/m³`, 'DUST'),
    sust(d, R.FOG, d.vis, 'Niebla', (v) => `visibilidad mínima ${v.toFixed(0)} m`, 'FOG'),
    storm(d),
  ].forEach((a) => a && out.push(a));
  return out;
}
function storm(d) {
  const c = d.code, hits = c.map((v, i) => (ok(v) && v >= 95 ? i : -1)).filter((i) => i >= 0);
  if (!hits.length) return null;
  const worst = hits.reduce((a, b) => (c[b] > c[a] ? b : a));
  const [s, e] = episode(c, worst, 95, true);
  const hail = c[worst] >= 96;
  return { type: 'STORM', sev: hail || e - s + 1 >= 3 ? 2 : 1, title: hail ? 'Tormenta con granizo' : 'Tormenta eléctrica',
    detail: hail ? 'granizo previsto' : 'tormenta prevista', start: d.times[s], end: d.times[e] };
}
export function waves(d, vals) {
  return sust(d, R.WAVES, vals, 'Oleaje fuerte', (v) => `olas de ${v.toFixed(1)} m`, 'WAVES');
}
