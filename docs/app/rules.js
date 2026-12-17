// Port fiel a JavaScript de app/.../data/AlertRules.kt + AlertText.kt + SafetyAdvice.kt + Models.kt (tipos).
// Severidad numerica: 1 amarillo (YELLOW), 2 naranja (ORANGE), 3 rojo (RED). Series: NaN = sin dato.
// HourlyData = { times, temperature, precipitation, snowfall, weatherCode, gusts, visibility, waveHeight, dust, humidity,
//   apparent, uv, cape, liftedIndex, aqi, pm25, pm10, ozone, swellHeight, swellPeriod, pastPrecipitation, dailyTimes,
//   dailyTmax, dailyTmin, seaLat, seaLon, extraSea:[{lat,lon,waveHeight,swellHeight,swellPeriod}] } (series ausentes = []).

export const SEV = ['', 'Amarillo', 'Naranja', 'Rojo'];
// [etiqueta (AlertType.label), emoji]; mismo orden y claves que AlertType en Models.kt
export const TYPES = {
  RAIN: ['Lluvias', '🌧️'], STORM: ['Tormentas', '⛈️'], HEAT: ['Calor', '🌡️'], FOG: ['Niebla', '🌫️'], WIND: ['Viento', '💨'],
  WAVES: ['Oleaje', '🌊'], SNOW_COLD: ['Nieve y frío', '❄️'], DUST: ['Calima', '🏜️'], FROST: ['Heladas', '🧣'],
  HEATWAVE: ['Ola de calor', '♨️'], FEELS_LIKE: ['Sensación extrema', '🥵'], HAIL: ['Granizo', '🌨️'], UV: ['UV alto', '🕶️'],
  AIR: ['Calidad del aire', '😷'], FIRE: ['Incendios', '🔥'], FLOOD: ['Inundaciones', '🏞️'], SWELL: ['Mar de fondo', '🌐'],
  AVALANCHE: ['Aludes', '🏔️'], OTHER: ['Otros avisos', '⚠️'],
};

// AlertIcons (map/MapAlert.kt): orden de leyenda y alias -> clave de icono/filtro
export const ICON_ORDER = [
  ['FLOOD', 'Inundaciones'], ['RAIN', 'Lluvias'], ['STORM', 'Tormentas'], ['WIND', 'Viento'], ['FROST', 'Heladas'], ['WAVES', 'Oleaje'],
  ['SNOW_COLD', 'Nieve y frío'], ['HEAT', 'Calor'], ['FOG', 'Niebla'], ['DUST', 'Calima'], ['UV', 'UV'], ['AIR', 'Calidad del aire'],
  ['FIRE', 'Incendios'], ['AVALANCHE', 'Aludes'], ['COASTAL', 'Costero'],
];
const ALIASES = { SNOW: 'SNOW_COLD', COLD: 'SNOW_COLD', ICE: 'SNOW_COLD', FLOODS: 'FLOOD', WILDFIRE: 'FIRE', TEMPORAL: 'WIND', OLEAJE: 'WAVES',
  HEATWAVE: 'HEAT', FEELS_LIKE: 'HEAT', HAIL: 'STORM', SWELL: 'WAVES' };
export const normType = (k) => { const u = String(k).trim().toUpperCase(); return ALIASES[u] || u; };
export const iconOrder = (k) => { const i = ICON_ORDER.findIndex((x) => x[0] === normType(k)); return i < 0 ? ICON_ORDER.length : i; };
export const iconLabel = (k) => (ICON_ORDER.find((x) => x[0] === normType(k)) || [0, TYPES[k] ? TYPES[k][0] : String(k)])[1];

// AlertText.title
export const TITLE = {
  RAIN: 'Lluvia fuerte', STORM: 'Tormenta', HEAT: 'Calor intenso', FOG: 'Niebla', WIND: 'Viento fuerte', WAVES: 'Oleaje fuerte',
  SNOW_COLD: 'Nieve y frío', DUST: 'Calima', FROST: 'Heladas', HEATWAVE: 'Ola de calor', FEELS_LIKE: 'Sensación térmica extrema',
  HAIL: 'Granizo', UV: 'Índice UV alto', AIR: 'Calidad del aire mala', FIRE: 'Incendios forestales', FLOOD: 'Inundación',
  SWELL: 'Mar de fondo', AVALANCHE: 'Aludes', OTHER: 'Otros avisos',
};

// SafetyAdvice
export const ADVICE = {
  RAIN: ['Evita cauces, barrancos y zonas inundables.', 'No cruces tramos anegados a pie ni en coche.', 'Reduce la velocidad y aumenta la distancia.'],
  STORM: ['Resguárdate en un edificio, lejos de ventanas.', 'Evita árboles aislados, cumbres y el agua.', 'Desenchufa aparatos sensibles.'],
  HEAT: ['Bebe agua con frecuencia aunque no tengas sed.', 'Evita el sol y el ejercicio entre las 12 y las 18 h.', 'Nunca dejes a personas o mascotas en un coche.'],
  FOG: ['Conduce despacio con luces antiniebla.', 'Aumenta la distancia de seguridad.', 'Pospón el viaje si no es imprescindible.'],
  WIND: ['Asegura objetos en balcones y terrazas.', 'Aléjate de árboles, andamios y cornisas.', 'Extrema la precaución al conducir vehículos altos.'],
  WAVES: ['No te acerques a espigones ni acantilados.', 'Evita la navegación y el baño en el mar.', 'Sigue las indicaciones de los socorristas.'],
  SNOW_COLD: ['Abrígate por capas; protege manos, cabeza y cara.', 'Lleva cadenas, conduce despacio y consulta las carreteras en la DGT (011, infocar.dgt.es).', 'Cuidado con el hielo; atiende a mayores y personas vulnerables.'],
  DUST: ['Reduce el ejercicio al aire libre.', 'Cierra ventanas; usa mascarilla si tienes problemas respiratorios.', 'Conduce con precaución por la baja visibilidad.'],
  FROST: ['Protege plantas, tuberías y grifos exteriores.', 'Abrígate y cuida a mayores y mascotas.', 'Aceras y parabrisas pueden estar helados.'],
  HEATWAVE: ['Hidrátate y refréscate varias veces al día.', 'Evita el esfuerzo en las horas centrales.', 'Atiende a mayores, niños y personas con enfermedades crónicas.'],
  FEELS_LIKE: ['La sensación real es más extrema que el termómetro: adapta tu ropa y actividad.', 'Limita el tiempo al aire libre.', 'Atiende a mayores y niños.'],
  HAIL: ['Resguarda el coche bajo cubierto.', 'Aléjate de ventanas y claraboyas.', 'No te quedes al aire libre.'],
  UV: ['Usa protector solar, gafas y gorra.', 'Evita el sol de 12 a 16 h.', 'Protege especialmente a niños.'],
  AIR: ['Calidad del aire baja por partículas en suspensión (PM10, PM2,5) u ozono: reduce el ejercicio intenso al aire libre.', 'Personas con asma o problemas cardiacos: extrema la precaución.', 'Ventila a horas de menos tráfico.'],
  FIRE: ['No hagas fuego ni uses maquinaria en el monte.', 'No tires colillas ni cristales.', 'Ante un incendio, llama al 112 y sigue las indicaciones.'],
  FLOOD: ['Evita ríos, ramblas y zonas inundables.', 'Nunca cruces una vía inundada.', 'Ante una crecida, sube a zonas altas y llama al 112.'],
  SWELL: ['Olas grandes pueden llegar sin viento local: evita rocas y espigones.', 'No pesques ni practiques deportes náuticos.', 'Vigila a los niños en la orilla.'],
  AVALANCHE: ['Evita la montaña fuera de pista.', 'Consulta el boletín de aludes oficial.', 'Si vas, lleva ARVA, pala y sonda.'],
  OTHER: ['Consulta el aviso oficial de AEMET.', 'Sigue las indicaciones de Protección Civil (112).', 'Mantente informado.'],
};

// ---------- AlertText ----------
const hm = (iso) => (iso.length >= 16 ? iso.substring(11, 16) : '');
const dm = (iso) => (iso.length >= 10 ? `${iso.substring(8, 10)}/${iso.substring(5, 7)}` : '');
export function range(s, e) {
  const a = hm(s), b = hm(e);
  if (!a || !b) return '';
  if (s.slice(0, 10) === e.slice(0, 10)) return a === b ? `a las ${a}` : `de ${a} a ${b}`;
  return `de ${a} (${dm(s)}) a ${b} (${dm(e)})`;
}
export const summary = (title, detail, s, e) => [title, detail, range(s, e)].filter((x) => x && x.trim()).join(', ');
export function roadNote(s, e, snow, ice) {
  const r = range(s, e), rr = r.trim() ? ' ' + r : '';
  const what = snow && ice ? 'Riesgo de nieve y hielo en carreteras, sobre todo en puertos y zonas altas,'
    : snow ? 'Posible nieve en la calzada, sobre todo en puertos y zonas altas,'
      : 'Riesgo de hielo en carreteras, sobre todo en puertos y zonas altas,';
  return `${what}${rr}. Es una estimación de la zona con modelo meteorológico, no el estado real de cada vía. Consulta las carreteras en la DGT: 011 · infocar.dgt.es`;
}

// ---------- formato (String.format de Kotlin: HALF_UP sobre la representacion corta; decimales con coma en es-ES) ----------
function jfmt(v, d) {
  const a = Math.abs(v);
  if (!(a >= 1e-6) || a >= 1e15) return (v < 0 ? '-' : '') + (d ? a.toFixed(d) : a.toFixed(0));
  const r = Math.round(Number(`${a}e${d}`)) / 10 ** d;
  return (v < 0 ? '-' : '') + r.toFixed(d);
}
const f0 = (v) => jfmt(v, 0);
const f1 = (v) => jfmt(v, 1).replace('.', ',');
const up = (s) => s.charAt(0).toUpperCase() + s.slice(1);
const lo = (s) => s.charAt(0).toLowerCase() + s.slice(1);

// ---------- reglas ----------
// asc = umbrales ascendentes; k = minHours; cap = severidad maxima de la prevision (3 = rojo)
const R = {
  HEAT: { type: 'HEAT', y: 36, o: 39, r: 42, asc: true, k: 2, cap: 3 },
  COLD: { type: 'SNOW_COLD', y: -5, o: -10, r: -15, asc: false, k: 2, cap: 3 },
  WIND: { type: 'WIND', y: 70, o: 90, r: 120, asc: true, k: 2, cap: 3 },
  RAIN_1H: { type: 'RAIN', y: 15, o: 30, r: 60, asc: true, k: 1, cap: 3 },
  RAIN_12H: { type: 'RAIN', y: 40, o: 80, r: 120, asc: true, k: 1, cap: 3 },
  SNOW_24H: { type: 'SNOW_COLD', y: 5, o: 20, r: 30, asc: true, k: 1, cap: 3 },
  WAVES: { type: 'WAVES', y: 4, o: 6, r: 8, asc: true, k: 3, cap: 3 },
  DUST: { type: 'DUST', y: 100, o: 250, r: 500, asc: true, k: 3, cap: 2 },
  FOG: { type: 'FOG', y: 1000, o: 500, r: 200, asc: false, k: 3, cap: 1 },
  FROST: { type: 'FROST', y: 0, o: -3, r: -8, asc: false, k: 3, cap: 2 },
  FEELS_HOT: { type: 'FEELS_LIKE', y: 40, o: 44, r: 48, asc: true, k: 3, cap: 2 },
  FEELS_COLD: { type: 'FEELS_LIKE', y: -10, o: -15, r: -20, asc: false, k: 3, cap: 2 },
  UV: { type: 'UV', y: 6, o: 8, r: 11, asc: true, k: 2, cap: 3 },
  AIR: { type: 'AIR', y: 60, o: 80, r: 100, asc: true, k: 3, cap: 2 },
  SWELL: { type: 'SWELL', y: 2, o: 3.5, r: 5, asc: true, k: 3, cap: 2 },
  FIRE: { type: 'FIRE', y: 1, o: 2, r: 3, asc: true, k: 3, cap: 2 },
  FLOOD_24H: { type: 'FLOOD', y: 70, o: 120, r: 200, asc: true, k: 1, cap: 2 },
  FLOOD_48H: { type: 'FLOOD', y: 100, o: 180, r: 300, asc: true, k: 1, cap: 2 },
};
const SWELL_MIN_PERIOD = 12;
const nan = Number.isNaN;
const at = (a, i) => (a && i >= 0 && i < a.length && a[i] !== undefined && a[i] !== null ? a[i] : NaN);

function sev(v, r) {
  if (nan(v)) return 0;
  const s = r.asc ? (v >= r.r ? 3 : v >= r.o ? 2 : v >= r.y ? 1 : 0) : (v <= r.r ? 3 : v <= r.o ? 2 : v <= r.y ? 1 : 0);
  return s && s > r.cap ? r.cap : s;
}
function sustained(v, k, asc) {
  let best = NaN, bi = -1;
  for (let s = 0; s <= v.length - k; s++) {
    let w = asc ? Infinity : -Infinity, ok = true;
    for (let j = s; j < s + k; j++) { if (nan(v[j])) { ok = false; break; } w = asc ? Math.min(w, v[j]) : Math.max(w, v[j]); }
    if (ok && (bi < 0 || (asc ? w > best : w < best))) { best = w; bi = s; }
  }
  return bi < 0 ? null : [best, bi];
}
function episode(v, from, y, asc) {
  const ok = (i) => !nan(v[i]) && (asc ? v[i] >= y : v[i] <= y);
  let s = from, e = from;
  while (s > 0 && ok(s - 1)) s--;
  while (e < v.length - 1 && ok(e + 1)) e++;
  return [s, e];
}
const rolling = (v, w) => v.map((_, i) => { let t = 0; for (let j = Math.max(0, i - w + 1); j <= i; j++) t += nan(v[j]) ? 0 : v[j]; return t; });

function make(d, type, sv, title, detail, peak, s, e) {
  const t = (i) => (i >= 0 && i < d.times.length ? d.times[i] : '');
  const shown = up(detail);
  const inline = !title || !title.trim() ? shown : lo(detail);
  return { type, sev: sv, detail: shown, when: t(peak), start: t(s), end: t(e), source: 'FORECAST',
    summary: summary(title, inline, t(s), t(e)), zones: [], roadNote: null, lat: null, lon: null };
}
function sustainedAlert(d, rule, values, title, fmt) {
  const r = sustained(values, rule.k, rule.asc); if (!r) return null;
  const sv = sev(r[0], rule); if (!sv) return null;
  const [s, e] = episode(values, r[1], rule.y, rule.asc);
  let pi = -1;
  for (let i = s; i <= e; i++) if (!nan(values[i]) && (pi < 0 || (rule.asc ? values[i] > values[pi] : values[i] < values[pi]))) pi = i;
  return make(d, rule.type, sv, title(values[pi]), fmt(values[pi]), pi, s, e);
}
function accumulatedAlert(d, rule, hourly, win, title, fmt) {
  if (!hourly.length) return null;
  const sums = rolling(hourly, win);
  let pk = 0; sums.forEach((x, i) => { if (x > sums[pk]) pk = i; });
  const sv = sev(sums[pk], rule); if (!sv) return null;
  const [, e0] = episode(sums, pk, rule.y, true);
  const wet = (i) => !nan(hourly[i]) && hourly[i] > 0;
  let st = pk; for (let i = Math.max(0, pk - win + 1); i <= pk; i++) if (wet(i)) { st = i; break; }
  let en = pk; for (let i = e0; i >= pk; i--) if (wet(i)) { en = i; break; }
  return make(d, rule.type, sv, title, fmt(sums[pk]), pk, st, en);
}
const maxSev = (list) => list.reduce((p, q) => (q.sev > p.sev ? q : p)); // en empate manda el primero

function snowCold(snow, cold, ice) {
  const parts = [snow && `nieve: ${lo(snow.detail)}`, cold && `frío intenso: ${lo(cold.detail)}`, ice && `hielo en carreteras: ${lo(ice.detail)}`].filter(Boolean);
  if (!parts.length) return null;
  const comps = [snow, cold, ice].filter(Boolean);
  const top = maxSev(comps);
  const start = comps.map((x) => x.start).reduce((a, b) => (b < a ? b : a));
  const end = comps.map((x) => x.end).reduce((a, b) => (b > a ? b : a));
  const detail = up(parts.join('; '));
  const rs = ice ? ice.start : start, re = ice ? ice.end : end;
  return { type: 'SNOW_COLD', sev: top.sev, detail, when: top.when, start, end, source: 'FORECAST',
    summary: summary('Nieve y frío', parts.join('; '), start, end), zones: [], roadNote: roadNote(rs, re, !!snow, true), lat: null, lon: null };
}
const swellSeries = (d) => d.swellHeight.map((h, i) => { const p = at(d.swellPeriod, i); return nan(p) || p < SWELL_MIN_PERIOD ? NaN : h; });

function storm(d) {
  const c = d.weatherCode, hits = [];
  c.forEach((v, i) => { if (!nan(v) && v >= 95) hits.push(i); });
  if (!hits.length) return null;
  const worst = hits.reduce((a, b) => (c[b] > c[a] ? b : a));
  const [st, en] = episode(c, worst, 95, true);
  const hail = c[worst] >= 96;
  const unstable = hits.some((i) => at(d.cape, i) >= 2000) && hits.some((i) => at(d.liftedIndex, i) <= -4);
  const s = hail || unstable || en - st + 1 >= 3 ? 2 : 1;
  const label = hail ? 'Tormenta con granizo' : unstable ? 'Tormenta severa' : 'Tormenta eléctrica';
  return make(d, 'STORM', s, '', label, worst, st, en);
}
function hailAlert(d) {
  const c = d.weatherCode, hits = [];
  c.forEach((v, i) => { if (!nan(v) && v >= 96) hits.push(i); });
  if (!hits.length) return null;
  const worst = hits.reduce((a, b) => (c[b] > c[a] ? b : a));
  const [st, en] = episode(c, worst, 96, true);
  const strong = c[worst] >= 99 || hits.some((i) => at(d.cape, i) >= 2000);
  return make(d, 'HAIL', strong ? 2 : 1, 'Granizo', strong ? 'granizo fuerte previsto' : 'posible granizo', worst, st, en);
}
function iceLevels(d) {
  const off = d.pastPrecipitation.length, wet = d.pastPrecipitation.concat(d.precipitation);
  const snow24 = d.snowfall.length ? rolling(d.snowfall, 24) : [];
  return d.times.map((_, i) => {
    const t = at(d.temperature, i);
    if (nan(t)) return 0;
    const code = at(d.weatherCode, i);
    const s24 = at(snow24, i), snow = nan(s24) ? 0 : s24;
    const freezingRain = code === 56 || code === 57 || code === 66 || code === 67;
    let recentWet = false;
    for (let j = i - 5; j <= i; j++) {
      const w = at(wet, off + j), sf = at(d.snowfall, j);
      if ((!nan(w) && w > 0.1) || (!nan(sf) && sf > 0)) { recentWet = true; break; }
    }
    const snowCode = (code >= 71 && code <= 77) || code === 85 || code === 86 || code === 48;
    if (freezingRain && t <= 2) return 2;
    if (snow >= 5 && t <= 0) return 2;
    if (t >= -4 && t <= 2 && (recentWet || snowCode)) return 1;
    if (t <= 0 && at(d.humidity, i) >= 90) return 1;
    if (snow >= 1 && t <= 2) return 1;
    return 0;
  });
}
function ice(d) {
  const lv = iceLevels(d);
  let best = null, i = 0;
  while (i < lv.length) {
    if (lv[i] === 0) { i++; continue; }
    let e = i; while (e + 1 < lv.length && lv[e + 1] > 0) e++;
    let level = 0; for (let k = i; k <= e; k++) level = Math.max(level, lv[k]);
    if (e - i + 1 >= 2 || level === 2) {
      if (!best || level > best[2] || (level === best[2] && e - i > best[1] - best[0])) best = [i, e, level];
    }
    i = e + 1;
  }
  if (!best) return null;
  const [s, e, level] = best;
  let peak = -1; for (let k = s; k <= e; k++) if (!nan(at(d.temperature, k)) && (peak < 0 || d.temperature[k] < d.temperature[peak])) peak = k;
  const t = d.temperature[peak];
  let freezing = false; for (let k = s; k <= e; k++) if ([56, 57, 66, 67].includes(at(d.weatherCode, k))) freezing = true;
  const detail = freezing ? `lluvia engelante prevista, mínima ${f0(t)} °C`
    : level === 2 ? `nieve acumulada con helada, mínima ${f0(t)} °C`
      : `mínima ${f0(t)} °C con humedad o precipitación reciente (placas de hielo posibles)`;
  const w = make(d, 'SNOW_COLD', level === 2 ? 2 : 1, 'Hielo en carreteras', detail, peak, s, e);
  w.roadNote = roadNote(w.start, w.end, false, true);
  return w;
}
function heatwave(d) {
  const tx = d.dailyTmax;
  if (tx.length < 3) return null;
  const today = Math.max(0, d.dailyTimes.indexOf((d.times[0] || '').slice(0, 10)));
  let best = null, i = 0;
  while (i < tx.length) {
    if (nan(tx[i]) || tx[i] < 36) { i++; continue; }
    let e = i; while (e + 1 < tx.length && !nan(tx[e + 1]) && tx[e + 1] >= 36) e++;
    if (e >= today && e - i + 1 >= 3) {
      let w = -Infinity; for (let s = i; s <= e - 2; s++) w = Math.max(w, Math.min(tx[s], tx[s + 1], tx[s + 2]));
      const sv = w >= 39 ? 2 : 1;
      if (!best || sv > best[2] || (sv === best[2] && e - i > best[1] - best[0])) best = [i, e, sv];
    }
    i = e + 1;
  }
  if (!best) return null;
  const [s, e, sv] = best;
  let peakT = -Infinity, peakDay = s; for (let k = s; k <= e; k++) { peakT = Math.max(peakT, tx[k]); if (tx[k] > tx[peakDay]) peakDay = k; }
  const a = d.dailyTimes[s] || '', b = d.dailyTimes[e] || '';
  const detail = `máximas de hasta ${f0(peakT)} °C durante ${e - s + 1} días seguidos`;
  return { type: 'HEATWAVE', sev: sv, detail: up(detail), when: (d.dailyTimes[peakDay] || a) + 'T15:00', start: a + 'T00:00', end: b + 'T23:00',
    source: 'FORECAST', summary: `Ola de calor, ${detail} (del ${dm(a)} al ${dm(b)})`, zones: [], roadNote: null, lat: null, lon: null };
}
const uv = (d) => sustainedAlert(d, R.UV, d.uv, (v) => (v >= 11 ? 'Índice UV extremo' : v >= 8 ? 'Índice UV muy alto' : 'Índice UV alto'), (v) => `UV ${f0(v)}`);
function air(d) {
  const a = sustainedAlert(d, R.AIR, d.aqi, () => 'Calidad del aire mala', (v) => `índice europeo ${f0(v)} (partículas PM10/PM2,5 y ozono)`);
  if (!a) return null;
  const p = d.times.indexOf(a.when); if (p < 0) return a;
  const parts = [];
  const pm25 = at(d.pm25, p), pm10 = at(d.pm10, p), o3 = at(d.ozone, p);
  if (!nan(pm25) && pm25 >= 25) parts.push(`PM2,5 ${f0(pm25)} µg/m³`);
  if (!nan(pm10) && pm10 >= 50) parts.push(`PM10 ${f0(pm10)} µg/m³`);
  if (!nan(o3) && o3 >= 130) parts.push(`ozono ${f0(o3)} µg/m³`);
  if (!parts.length) return a;
  const x = ` (${parts.join(', ')})`;
  return { ...a, detail: a.detail + x, summary: a.summary + x };
}
function fire(d) {
  if (!d.humidity.length || !d.temperature.length || !d.gusts.length) return null;
  const off = d.pastPrecipitation.length;
  if (off < 72) return null;
  const all = d.pastPrecipitation.concat(d.precipitation);
  const levels = d.times.map((_, i) => {
    let rain72 = 0; for (let j = off + i - 71; j <= off + i; j++) { const x = at(all, j); rain72 += nan(x) ? 0 : x; }
    const t = at(d.temperature, i), h = at(d.humidity, i), g = at(d.gusts, i);
    if (nan(t) || nan(h) || nan(g) || rain72 > 5) return 0;
    if (t >= 34 && h <= 25 && g >= 50) return 2;
    if (t >= 30 && h <= 35 && g >= 30) return 1;
    return 0;
  });
  return sustainedAlert(d, R.FIRE, levels, () => 'Riesgo de incendio forestal (estimado)',
    () => 'condiciones secas, cálidas y ventosas sin lluvia reciente; estimación del modelo, el aviso oficial manda');
}
function flood(d) {
  if (!d.precipitation.length) return null;
  const off = d.pastPrecipitation.length, all = d.pastPrecipitation.concat(d.precipitation);
  const r24 = rolling(all, 24), r48 = rolling(all, 48);
  let bestSv = 0, bestVal = 0, bestIdx = 0, bestText = '';
  for (let i = off; i < all.length; i++) {
    for (const [rule, sums, w] of [[R.FLOOD_24H, r24, 24], [R.FLOOD_48H, r48, 48]]) {
      const sv = sev(sums[i], rule); if (!sv) continue;
      if (!bestSv || sv > bestSv || (sv === bestSv && sums[i] > bestVal)) { bestSv = sv; bestVal = sums[i]; bestIdx = i - off; bestText = `${f0(sums[i])} mm en ${w} h`; }
    }
  }
  if (!bestSv) return null;
  return make(d, 'FLOOD', bestSv, 'Riesgo de inundación (estimado)', bestText, bestIdx, Math.max(0, bestIdx - 11), bestIdx);
}

/** Ver AlertRules.evaluate. Devuelve alertas ordenadas por severidad (estable). */
export function evaluate(d) {
  const out = [];
  const rain = [sustainedAlert(d, R.RAIN_1H, d.precipitation, () => 'Lluvia fuerte', (v) => `hasta ${f0(v)} mm/h`),
    accumulatedAlert(d, R.RAIN_12H, d.precipitation, 12, 'Lluvia persistente', (v) => `${f0(v)} mm en 12 h`)].filter(Boolean);
  if (rain.length) out.push(maxSev(rain));
  const heat = sustainedAlert(d, R.HEAT, d.temperature, () => 'Calor intenso', (v) => `máxima ${f0(v)} °C`);
  const cold = sustainedAlert(d, R.COLD, d.temperature, () => 'Frío intenso', (v) => `mínima ${f0(v)} °C`);
  const iceA = ice(d);
  const snow = accumulatedAlert(d, R.SNOW_24H, d.snowfall, 24, 'Nevada', (v) => `${f0(v)} cm en 24 h`);
  const sc = snowCold(snow, cold, iceA);
  [heat, sc,
    sustainedAlert(d, R.WIND, d.gusts, () => 'Viento fuerte', (v) => `rachas de ${f0(v)} km/h`),
    sustainedAlert(d, R.DUST, d.dust, () => 'Calima', (v) => `polvo ${f0(v)} µg/m³`),
    sustainedAlert(d, R.FOG, d.visibility, (v) => (v < 200 ? 'Niebla densa' : 'Niebla'), (v) => `visibilidad mínima ${f0(v)} m`),
    storm(d), hailAlert(d)].forEach((a) => a && out.push(a));
  if (!sc) { const f = sustainedAlert(d, R.FROST, d.temperature, () => 'Helada', (v) => `mínima ${f0(v)} °C`); if (f) out.push(f); }
  if (!heat && !sc) {
    const fl = (v) => `sensación de ${f0(v)} °C`, ft = () => 'Sensación térmica extrema';
    const a = sustainedAlert(d, R.FEELS_HOT, d.apparent, ft, fl) || sustainedAlert(d, R.FEELS_COLD, d.apparent, ft, fl);
    if (a) out.push(a);
  }
  [heatwave(d), uv(d), air(d), fire(d), flood(d)].forEach((a) => a && out.push(a));
  const sea = (x, lat, lon) => [
    sustainedAlert(x, R.WAVES, x.waveHeight, () => 'Oleaje fuerte', (v) => `olas de ${f1(v)} m`),
    sustainedAlert(x, R.SWELL, swellSeries(x), () => 'Mar de fondo', (v) => `olas de fondo de ${f1(v)} m y periodo largo (>= ${f0(SWELL_MIN_PERIOD)} s)`),
  ].filter(Boolean).map((a) => (lat != null ? { ...a, lat, lon } : a));
  const located = out.concat(sea(d, d.seaLat ?? null, d.seaLon ?? null),
    (d.extraSea || []).flatMap((c) => sea({ ...d, waveHeight: c.waveHeight, swellHeight: c.swellHeight, swellPeriod: c.swellPeriod }, c.lat, c.lon)));
  return located.map((a, i) => [a, i]).sort((x, y) => y[0].sev - x[0].sev || x[1] - y[1]).map((x) => x[0]);
}

/** HourlyData con series vacias por defecto (equivalente a los valores por defecto de Kotlin). */
export function hourly(o) {
  const e = () => [];
  return { times: [], temperature: e(), precipitation: e(), snowfall: e(), weatherCode: e(), gusts: e(), visibility: e(), waveHeight: e(),
    dust: e(), humidity: e(), apparent: e(), uv: e(), cape: e(), liftedIndex: e(), aqi: e(), pm25: e(), pm10: e(), ozone: e(), swellHeight: e(),
    swellPeriod: e(), pastPrecipitation: e(), dailyTimes: e(), dailyTmax: e(), dailyTmin: e(), seaLat: null, seaLon: null, extraSea: [], ...o };
}
