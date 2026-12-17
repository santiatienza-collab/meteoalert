// Port fiel de app/.../data/: Communities, SeaPoints, SeaZones, OpenMeteoParser/Batch, MeteoAlarm(+Parser/Feed), AlertMerger.
// Alerta: { type, sev(1..3), detail, when, start, end, source:'OFFICIAL'|'FORECAST', summary, zones, roadNote, lat, lon }
import * as budget from './budget.js';
import { evaluate, hourly, TITLE, range, roadNote } from './rules.js';

export const COMM = [
  ['AND', 'Andalucía', 37.39, -5.99], ['ARA', 'Aragón', 41.65, -0.88], ['AST', 'Asturias', 43.36, -5.85],
  ['BAL', 'Illes Balears', 39.57, 2.65], ['CAN', 'Canarias', 28.12, -15.43], ['CNT', 'Cantabria', 43.46, -3.81],
  ['CLM', 'Castilla-La Mancha', 39.86, -4.03], ['CYL', 'Castilla y León', 41.65, -4.72], ['CAT', 'Cataluña', 41.39, 2.17],
  ['VAL', 'Comunitat Valenciana', 39.47, -0.38], ['EXT', 'Extremadura', 38.92, -6.34], ['GAL', 'Galicia', 42.88, -8.54],
  ['MAD', 'Comunidad de Madrid', 40.42, -3.70], ['MUR', 'Región de Murcia', 37.98, -1.13], ['NAV', 'Navarra', 42.82, -1.64],
  ['PVA', 'País Vasco', 43.26, -2.93], ['RIO', 'La Rioja', 42.47, -2.45], ['CEU', 'Ceuta', 35.89, -5.32], ['MEL', 'Melilla', 35.29, -2.94],
].map(([id, name, lat, lon]) => ({ id, name, lat, lon }));

// SeaPoints.byCommunity (orden de insercion = orden de la peticion marine, 34 puntos)
export const SEA_POINTS = {
  GAL: [[43.50, -8.50], [43.15, -9.40], [42.20, -9.00], [43.75, -7.60]], CAT: [[42.20, 3.50], [41.30, 2.30], [40.85, 1.20]],
  CNT: [[43.55, -3.80], [43.55, -4.50]], BAL: [[39.32, 2.55], [40.10, 3.45], [40.25, 4.25], [38.85, 1.20]],
  AND: [[36.50, -6.45], [36.00, -5.65], [36.55, -4.40], [36.70, -2.40]], PVA: [[43.55, -2.95], [43.50, -1.90]],
  MUR: [[37.50, -0.70], [37.50, -1.30]], CEU: [[36.00, -5.30], [35.85, -5.20]], MEL: [[35.35, -2.70], [35.40, -2.50]],
  CAN: [[28.20, -15.35], [28.55, -16.10], [28.90, -13.70], [27.70, -15.50]], AST: [[43.70, -5.85], [43.65, -4.90]],
  VAL: [[39.40, -0.15], [38.30, -0.35], [40.30, 0.45]],
};
const COAST_OF = { AND: ['atl', 'atl', 'med', 'med'] };
const coast = (id, i) => (COAST_OF[id] && COAST_OF[id][i]) || '';
export const SEA_FLAT = Object.entries(SEA_POINTS).flatMap(([id, pts]) => pts.map((p) => [id, p]));

// SeaZones: EMMA_ID -> [nombre, comunidad, lat, lon] (punto en el MAR)
export const SEA_ZONES = {
  840: ["Gipuzkoa litoral", "PVA", 43.45, -1.95],
  841: ["Bizkaia litoral", "PVA", 43.62, -2.80],
  842: ["Litoral cántabro", "CNT", 43.65, -3.90],
  843: ["Litoral oriental asturiano", "AST", 43.65, -5.10],
  844: ["Litoral occidental asturiano", "AST", 43.80, -6.20],
  845: ["A Mariña", "GAL", 43.80, -7.35],
  846: ["Noroeste de A Coruña", "GAL", 43.85, -8.10],
  847: ["Oeste de A Coruña", "GAL", 43.35, -9.55],
  848: ["Suroeste de A Coruña", "GAL", 42.75, -9.40],
  849: ["Rías Baixas", "GAL", 42.25, -9.10],
  850: ["Miño de Pontevedra", "GAL", 42.00, -9.10],
  851: ["Litoral de Huelva", "AND", 36.95, -6.95],
  852: ["Litoral gaditano", "AND", 36.45, -6.55],
  853: ["Estrecho", "AND", 35.96, -5.72],
  854: ["Sol y Guadalhorce", "AND", 36.40, -4.60],
  855: ["Axarquía", "AND", 36.50, -4.00],
  856: ["Costa granadina", "AND", 36.50, -3.50],
  857: ["Poniente y Almería capital", "AND", 36.60, -2.70],
  858: ["Levante almeriense", "AND", 37.00, -1.50],
  859: ["Lorca y Águilas", "MUR", 37.25, -1.55],
  860: ["Campo de Cartagena y Mazarrón", "MUR", 37.40, -1.00],
  861: ["Litoral sur de Alicante", "VAL", 37.90, -0.45],
  862: ["Litoral norte de Alicante", "VAL", 38.55, 0.35],
  863: ["Litoral sur de Valencia", "VAL", 39.05, 0.10],
  864: ["Litoral norte de Valencia", "VAL", 39.55, 0.05],
  865: ["Litoral sur de Castellón", "VAL", 39.95, 0.20],
  866: ["Litoral norte de Castellón", "VAL", 40.40, 0.80],
  867: ["Litoral sur de Tarragona", "CAT", 40.55, 1.10],
  868: ["Litoral norte de Tarragona", "CAT", 40.95, 1.45],
  869: ["Litoral de Barcelona", "CAT", 41.30, 2.40],
  870: ["Litoral sur de Girona", "CAT", 41.65, 3.15],
  871: ["Ceuta", "CEU", 36.00, -5.30],
  872: ["Melilla", "MEL", 35.35, -2.70],
  873: ["Ibiza y Formentera", "BAL", 38.50, 1.45],
  874: ["Sur de Mallorca", "BAL", 39.32, 2.55],
  875: ["Sierra de Tramontana", "BAL", 40.00, 2.45],
  876: ["Norte y nordeste de Mallorca", "BAL", 40.10, 3.45],
  877: ["Levante mallorquín", "BAL", 39.60, 3.70],
  878: ["Menorca", "BAL", 40.25, 4.25],
  879: ["El Hierro", "CAN", 27.45, -18.00],
  880: ["Oeste de La Palma", "CAN", 28.65, -18.20],
  881: ["Este de La Palma", "CAN", 28.65, -17.50],
  882: ["La Gomera", "CAN", 28.05, -17.55],
  883: ["Norte de Tenerife", "CAN", 28.65, -16.55],
  884: ["Área metropolitana de Tenerife", "CAN", 28.50, -16.00],
  885: ["Este, sur y oeste de Tenerife", "CAN", 27.85, -16.60],
  886: ["Este, sur y oeste de Gran Canaria", "CAN", 27.50, -15.50],
  887: ["Norte de Gran Canaria", "CAN", 28.40, -15.60],
  888: ["Fuerteventura", "CAN", 28.30, -13.60],
  889: ["Lanzarote", "CAN", 28.90, -13.15],
  890: ["Ampurdán", "CAT", 42.20, 3.55],
};
const seaZone = (emma) => {
  const n = parseInt(String(emma).replace(/^ES/, ''), 10), z = Number.isNaN(n) ? null : SEA_ZONES[n];
  return z ? { name: z[0], community: z[1], point: [z[2], z[3]] } : null;
};
const seaFallback = (id) => (SEA_POINTS[id] && SEA_POINTS[id][0]) || null;
// map/CoastalFallback.kt: puntos de mar para alertas marinas sin coordenadas
export const COASTAL_FALLBACK = {
  GAL: [[42.6, -9.6], [43.8, -7.6]], AST: [[43.8, -5.8]], CNT: [[43.7, -3.9]], PVA: [[43.6, -2.8]], CAT: [[41.2, 2.6]], VAL: [[39.4, 0.1]],
  MUR: [[37.4, -0.5]], AND: [[36.5, -6.7], [36.5, -4.5]], BAL: [[39.95, 3.7]], CAN: [[28.8, -15.8]], CEU: [[36.0, -5.35]], MEL: [[35.4, -2.9]],
};

// ---------- Open-Meteo: URLs de lote (1 peticion por API para todas las comunidades) ----------
export const PAST_HOURS = 72, HORIZON = 48;
const q = (cs) => `latitude=${cs.map((c) => c.lat).join(',')}&longitude=${cs.map((c) => c.lon).join(',')}&timezone=auto`;
export const forecastUrl = (cs = COMM) => `https://api.open-meteo.com/v1/forecast?${q(cs)}&forecast_days=5&past_days=3` +
  '&wind_speed_unit=kmh&hourly=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,snowfall,' +
  'weather_code,wind_gusts_10m,visibility,uv_index,cape,lifted_index&daily=temperature_2m_max,temperature_2m_min';
export const marineUrl = () => `https://marine-api.open-meteo.com/v1/marine?latitude=${SEA_FLAT.map((p) => p[1][0]).join(',')}` +
  `&longitude=${SEA_FLAT.map((p) => p[1][1]).join(',')}&timezone=auto&forecast_days=2&hourly=wave_height,wave_period,swell_wave_height,swell_wave_period`;
export const airUrl = (cs = COMM) => `https://air-quality-api.open-meteo.com/v1/air-quality?${q(cs)}&forecast_days=2&hourly=dust,european_aqi,pm2_5,pm10,ozone`;

// ---------- Open-Meteo: parseo (objeto o array, null -> NaN) ----------
const locations = (body) => { const j = typeof body === 'string' ? JSON.parse(body) : body; return Array.isArray(j) ? j : [j]; };
const series = (o, block, key) => {
  const a = o && o[block] && o[block][key];
  return Array.isArray(a) ? a.map((v) => (v === null || v === undefined ? NaN : Number(v))) : [];
};
const strings = (o, block) => { const a = o && o[block] && o[block].time; return Array.isArray(a) ? a.map(String) : []; };

export function parseForecast(body, pastHours = 0, horizon = 0) {
  return locations(body).map((o) => {
    const all = strings(o, 'hourly');
    if (!all.length) throw Object.assign(new Error('sin hourly.time'), { parse: true });
    const from = Math.min(Math.max(pastHours, 0), all.length - 1);
    const to = horizon > 0 ? Math.min(all.length, from + horizon) : all.length;
    const s = (key) => { const x = series(o, 'hourly', key); return x.length ? x.slice(Math.min(from, x.length), Math.min(to, x.length)) : x; };
    const raw = series(o, 'hourly', 'precipitation');
    return hourly({
      times: all.slice(from, to), temperature: s('temperature_2m'), precipitation: s('precipitation'), snowfall: s('snowfall'),
      weatherCode: s('weather_code'), gusts: s('wind_gusts_10m'), visibility: s('visibility'), humidity: s('relative_humidity_2m'),
      apparent: s('apparent_temperature'), uv: s('uv_index'), cape: s('cape'), liftedIndex: s('lifted_index'),
      pastPrecipitation: from > 0 && raw.length >= from ? raw.slice(0, from) : [],
      dailyTimes: strings(o, 'daily'), dailyTmax: series(o, 'daily', 'temperature_2m_max'), dailyTmin: series(o, 'daily', 'temperature_2m_min'),
    });
  });
}
const parseSeries = (body, key) => locations(body).map((o) => series(o, 'hourly', key));
const coordinates = (body) => locations(body).map((o) => [Number(o.latitude), Number(o.longitude)]);

/** OpenMeteoBatch.assemble: une prevision + marine + aire (los dos ultimos opcionales). */
export function assemble(forecastBody, marineBody, airBody, communities = COMM, airIndex = null) {
  const base = parseForecast(forecastBody, PAST_HOURS, HORIZON);
  const ser = (body, key) => { if (!body) return null; try { return parseSeries(body, key); } catch { return null; } };
  const dust = ser(airBody, 'dust'), aqi = ser(airBody, 'european_aqi'), pm25 = ser(airBody, 'pm2_5'), pm10 = ser(airBody, 'pm10'), o3 = ser(airBody, 'ozone');
  const wh = ser(marineBody, 'wave_height'), sh = ser(marineBody, 'swell_wave_height'), sp = ser(marineBody, 'swell_wave_period');
  let cells = null; if (marineBody) { try { cells = coordinates(marineBody); } catch { cells = null; } }
  const seaOk = wh && sh && sp && cells && wh.length === SEA_FLAT.length;
  return base.map((h, i) => {
    const ai = airIndex ? airIndex[i] : i;
    const out = { ...h, dust: (dust && dust[ai]) || [], aqi: (aqi && aqi[ai]) || [], pm25: (pm25 && pm25[ai]) || [], pm10: (pm10 && pm10[ai]) || [], ozone: (o3 && o3[ai]) || [] };
    const c = communities[i];
    if (seaOk && c) {
      const idx = SEA_FLAT.map((p, k) => (p[0] === c.id ? k : -1)).filter((k) => k >= 0);
      const peak = (k) => { const v = wh[k].filter((x) => !Number.isNaN(x)); return v.length ? Math.max(...v) : -1; };
      const groups = new Map();
      idx.forEach((k, n) => { const key = coast(c.id, n); groups.set(key, [...(groups.get(key) || []), k]); });
      const worst = [...groups.values()].map((g) => g.reduce((a, b) => (peak(b) > peak(a) ? b : a)))
        .filter((k) => wh[k].some((x) => !Number.isNaN(x)))
        .map((k, n) => [k, n]).sort((a, b) => peak(b[0]) - peak(a[0]) || a[1] - b[1]).map((x) => x[0]);
      if (worst.length) {
        const w = worst[0];
        out.waveHeight = wh[w]; out.swellHeight = sh[w]; out.swellPeriod = sp[w]; out.seaLat = cells[w][0]; out.seaLon = cells[w][1];
        out.extraSea = worst.slice(1).map((k) => ({ lat: cells[k][0], lon: cells[k][1], waveHeight: wh[k], swellHeight: sh[k], swellPeriod: sp[k] }));
      }
    }
    return out;
  });
}

// ---------- MeteoAlarm (AEMET) ----------
export const METEOALARM_URL = 'https://feeds.meteoalarm.org/api/v1/warnings/feeds-spain';
const ZONES = [[70, 98, 'AND'], [851, 858, 'AND'], [99, 107, 'ARA'], [108, 112, 'AST'], [843, 844, 'AST'], [113, 119, 'BAL'], [873, 878, 'BAL'],
  [120, 132, 'CAN'], [879, 889, 'CAN'], [133, 136, 'CNT'], [842, 842, 'CNT'], [137, 160, 'CYL'], [161, 177, 'CLM'], [178, 193, 'CAT'],
  [867, 870, 'CAT'], [890, 890, 'CAT'], [194, 201, 'EXT'], [202, 217, 'GAL'], [845, 850, 'GAL'], [218, 220, 'MAD'], [221, 225, 'MUR'],
  [859, 860, 'MUR'], [226, 229, 'NAV'], [230, 236, 'PVA'], [840, 841, 'PVA'], [237, 238, 'RIO'], [239, 249, 'VAL'], [861, 866, 'VAL'],
  [250, 250, 'CEU'], [871, 871, 'CEU'], [251, 251, 'MEL'], [872, 872, 'MEL']];
const EMMA_PROV = Object.fromEntries('70:AND/Almería,71:AND/Almería,72:AND/Almería,73:AND/Almería,74:AND/Cádiz,75:AND/Cádiz,76:AND/Cádiz,77:AND/Cádiz,78:AND/Córdoba,79:AND/Córdoba,80:AND/Córdoba,81:AND/Granada,82:AND/Granada,83:AND/Granada,84:AND/Granada,85:AND/Huelva,86:AND/Huelva,87:AND/Huelva,88:AND/Jaén,89:AND/Jaén,90:AND/Jaén,91:AND/Jaén,92:AND/Málaga,93:AND/Málaga,94:AND/Málaga,95:AND/Málaga,96:AND/Sevilla,97:AND/Sevilla,98:AND/Sevilla,99:ARA/Huesca,100:ARA/Huesca,101:ARA/Huesca,102:ARA/Teruel,103:ARA/Teruel,104:ARA/Teruel,105:ARA/Zaragoza,106:ARA/Zaragoza,107:ARA/Zaragoza,120:CAN/Las Palmas,121:CAN/Las Palmas,122:CAN/Las Palmas,123:CAN/Las Palmas,124:CAN/Las Palmas,125:CAN/Santa Cruz de Tenerife,126:CAN/Santa Cruz de Tenerife,127:CAN/Santa Cruz de Tenerife,128:CAN/Santa Cruz de Tenerife,129:CAN/Santa Cruz de Tenerife,130:CAN/Santa Cruz de Tenerife,131:CAN/Santa Cruz de Tenerife,132:CAN/Santa Cruz de Tenerife,137:CYL/Ávila,138:CYL/Ávila,139:CYL/Ávila,140:CYL/Burgos,141:CYL/Burgos,142:CYL/Burgos,143:CYL/Burgos,144:CYL/Burgos,145:CYL/León,146:CYL/León,147:CYL/León,148:CYL/Palencia,149:CYL/Palencia,150:CYL/Salamanca,151:CYL/Salamanca,152:CYL/Salamanca,153:CYL/Segovia,154:CYL/Segovia,155:CYL/Soria,156:CYL/Soria,157:CYL/Soria,158:CYL/Valladolid,159:CYL/Zamora,160:CYL/Zamora,161:CLM/Albacete,162:CLM/Albacete,163:CLM/Albacete,164:CLM/Ciudad Real,165:CLM/Ciudad Real,166:CLM/Ciudad Real,167:CLM/Ciudad Real,168:CLM/Cuenca,169:CLM/Cuenca,170:CLM/Cuenca,171:CLM/Guadalajara,172:CLM/Guadalajara,173:CLM/Guadalajara,174:CLM/Toledo,175:CLM/Toledo,176:CLM/Toledo,177:CLM/Toledo,178:CAT/Barcelona,179:CAT/Barcelona,180:CAT/Barcelona,181:CAT/Barcelona,182:CAT/Girona,183:CAT/Girona,184:CAT/Girona,185:CAT/Girona,186:CAT/Lleida,187:CAT/Lleida,188:CAT/Lleida,189:CAT/Tarragona,190:CAT/Tarragona,191:CAT/Tarragona,192:CAT/Tarragona,193:CAT/Tarragona,194:EXT/Badajoz,195:EXT/Badajoz,196:EXT/Badajoz,197:EXT/Badajoz,198:EXT/Cáceres,199:EXT/Cáceres,200:EXT/Cáceres,201:EXT/Cáceres,202:GAL/A Coruña,203:GAL/A Coruña,204:GAL/A Coruña,205:GAL/A Coruña,206:GAL/Lugo,207:GAL/Lugo,208:GAL/Lugo,209:GAL/Lugo,210:GAL/Ourense,211:GAL/Ourense,212:GAL/Ourense,213:GAL/Ourense,214:GAL/Ourense,215:GAL/Pontevedra,216:GAL/Pontevedra,217:GAL/Pontevedra,230:PVA/Bizkaia,231:PVA/Álava,232:PVA/Álava,233:PVA/Gipuzkoa,234:PVA/Gipuzkoa,235:PVA/Bizkaia,236:PVA/Bizkaia,239:VAL/Alicante,240:VAL/Alicante,241:VAL/Alicante,242:VAL/Castellón,243:VAL/Castellón,244:VAL/Castellón,245:VAL/Castellón,246:VAL/Valencia,247:VAL/Valencia,248:VAL/Valencia,249:VAL/Valencia,840:PVA/Gipuzkoa,841:PVA/Bizkaia,845:GAL/Lugo,846:GAL/A Coruña,847:GAL/A Coruña,848:GAL/A Coruña,849:GAL/Pontevedra,850:GAL/Pontevedra,851:AND/Huelva,852:AND/Cádiz,853:AND/Cádiz,854:AND/Málaga,855:AND/Málaga,856:AND/Granada,857:AND/Almería,858:AND/Almería,861:VAL/Alicante,862:VAL/Alicante,863:VAL/Valencia,864:VAL/Valencia,865:VAL/Castellón,866:VAL/Castellón,867:CAT/Tarragona,868:CAT/Tarragona,869:CAT/Barcelona,870:CAT/Girona,879:CAN/Santa Cruz de Tenerife,880:CAN/Santa Cruz de Tenerife,881:CAN/Santa Cruz de Tenerife,882:CAN/Santa Cruz de Tenerife,883:CAN/Santa Cruz de Tenerife,884:CAN/Santa Cruz de Tenerife,885:CAN/Santa Cruz de Tenerife,886:CAN/Las Palmas,887:CAN/Las Palmas,888:CAN/Las Palmas,889:CAN/Las Palmas,890:CAT/Girona'.split(',').map((e) => [+e.split(':')[0], e.slice(e.indexOf(':') + 1)]));
/** "ES092" -> "AND/Málaga" (id de provincia); null en comunidades de una sola provincia o zona desconocida. */
export const provinceOfCode = (emma) => EMMA_PROV[parseInt(String(emma).replace(/^ES/, ''), 10)] || null;

export function communityOf(emma) {
  if (!/^(ES)?\d+$/.test(String(emma))) return null;
  const n = parseInt(String(emma).replace(/^ES/, ''), 10);
  const z = ZONES.find((x) => n >= x[0] && n <= x[1]);
  return z ? z[2] : null;
}
export function typeOf(t) {
  switch (t) {
    case 1: return 'WIND'; case 2: case 6: return 'SNOW_COLD'; case 3: return 'STORM'; case 4: return 'FOG'; case 5: return 'HEAT';
    case 7: return 'WAVES'; case 8: return 'FIRE'; case 9: return 'AVALANCHE'; case 10: case 12: return 'RAIN'; case 11: return 'FLOOD';
    default: return t >= 13 ? 'OTHER' : null;
  }
}
export const severityOf = (l) => (l === 2 ? 1 : l === 3 ? 2 : l === 4 ? 3 : 0);
export function parseTime(s) {
  if (!/^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(Z|[+-]\d\d:\d\d)$/.test(s)) return null;
  const t = Date.parse(s.replace(/-00:00$/, 'Z'));
  return Number.isNaN(t) ? null : t;
}
const intOf = (v) => { const n = parseInt(String(v || '').split(';')[0].trim(), 10); return Number.isNaN(n) ? null : n; };

/** MeteoAlarmParser.parse: avisos vigentes en nowMs (sin verdes, caducados, Cancel, no Actual, sustituidos ni tipos desconocidos). */
export function parseMeteoAlarm(body, nowMs) {
  let warnings;
  try { const j = typeof body === 'string' ? JSON.parse(body) : body; warnings = j.warnings; if (!Array.isArray(warnings)) throw new Error('warnings'); } catch { throw Object.assign(new Error('json'), { parse: true }); }
  const superseded = new Set();
  for (const w of warnings) {
    const a = w && w.alert; if (!a) continue;
    String(a.references || '').split(' ').filter((x) => x.trim()).map((x) => x.split(',')[1]).filter((x) => x !== undefined).forEach((x) => superseded.add(x));
  }
  const out = [];
  for (const w of warnings) {
    const a = w && w.alert; if (!a) continue;
    const id = a.identifier || '';
    if (a.status !== 'Actual' || a.msgType === 'Cancel' || superseded.has(id)) continue;
    const infos = Array.isArray(a.info) ? a.info.filter(Boolean) : []; if (!infos.length) continue;
    const info = infos.find((i) => String(i.language || '').startsWith('es')) || infos[0];
    const params = {}; (info.parameter || []).forEach((p) => { if (p) params[p.valueName] = p.value; });
    const level = intOf(params.awareness_level); if (level === null) continue;
    const tn = intOf(params.awareness_type); const type = tn === null ? null : typeOf(tn); if (!type) continue;
    const sv = severityOf(level); if (!sv) continue;
    const expires = parseTime(info.expires || ''); if (expires === null || expires <= nowMs) continue;
    const onset = parseTime(info.onset || '') ?? parseTime(info.effective || ''); if (onset === null || onset === undefined) continue;
    const comms = new Set(), zones = [], areas = [];
    for (const ar of info.area || []) {
      if (!ar) continue;
      let matched = false;
      for (const g of ar.geocode || []) {
        const code = (g && g.value) || '', c = communityOf(code);
        if (c) { comms.add(c); matched = true; areas.push([code, ar.areaDesc || '']); }
      }
      if (matched) zones.push(ar.areaDesc || '');
    }
    if (!comms.size) continue;
    out.push({ identifier: id, type, sev: sv, onsetMs: onset, expiresMs: expires, communities: comms, zones, description: info.description || '', areas });
  }
  return out;
}

function localIso(ms, tz) {
  const p = Object.fromEntries(new Intl.DateTimeFormat('en-CA', { timeZone: tz, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
    .formatToParts(new Date(ms)).map((x) => [x.type, x.value]));
  return `${p.year}-${p.month}-${p.day}T${p.hour}:${p.minute}`;
}
const COLOR = ['', 'amarillo', 'naranja', 'rojo'];
function makeOfficial(tz, type, sel, zones, pt) {
  const sv = sel[0].sev;
  const start = localIso(Math.min(...sel.map((x) => x.onsetMs)), tz), end = localIso(Math.max(...sel.map((x) => x.expiresMs)), tz);
  const color = COLOR[sv];
  const where = zones.length === 0 ? '' : zones.length === 1 ? ` en ${zones[0]}` : zones.length === 2 ? ` en ${zones[0]} y ${zones[1]}`
    : ` en ${zones[0]}, ${zones[1]} y ${zones.length - 2} ${zones.length === 3 ? 'zona más' : 'zonas más'}`;
  const sm = `${TITLE[type]}: aviso ${color} de AEMET${where}, ${range(start, end)}`.replace(/[ ,]+$/, '');
  const detail = sel.map((x) => x.description).find((x) => x.trim()) || `Aviso ${color} de AEMET`;
  const road = type === 'SNOW_COLD'
    ? roadNote(start, end, true, true).replace('Es una estimación de la zona con modelo meteorológico, no el estado real de cada vía. ', 'Aviso oficial de zona, no el estado de cada vía. ') : null;
  return { type, sev: sv, detail, when: start, start, end, source: 'OFFICIAL', summary: sm, zones, roadNote: road, lat: pt ? pt[0] : null, lon: pt ? pt[1] : null };
}
const groupBy = (arr, key) => { const m = new Map(); arr.forEach((x) => { const k = key(x); m.set(k, [...(m.get(k) || []), x]); }); return m; };
const bySevDesc = (list) => list.map((a, i) => [a, i]).sort((x, y) => y[0].sev - x[0].sev || x[1] - y[1]).map((x) => x[0]);

/** MeteoAlarmFeed.fetchAlerts (parte pura): { idComunidad: [alertas] } a partir del cuerpo del feed. */
export function officialAlerts(body, nowMs, communities = COMM) {
  const warnings = parseMeteoAlarm(body, nowMs);
  const res = {};
  for (const c of communities) {
    const ws = warnings.filter((w) => w.communities.has(c.id));
    const tz = c.id === 'CAN' ? 'Atlantic/Canary' : 'Europe/Madrid';
    const waves = ws.filter((w) => w.type === 'WAVES');
    const pairs = waves.flatMap((w) => w.areas.filter((a) => communityOf(a[0]) === c.id).map((a) => [a, w]));
    const perZone = [...groupBy(pairs, (p) => p[0][0]).entries()].map(([code, entries]) => {
      const list = entries.map((e) => e[1]);
      const top = Math.max(...list.map((x) => x.sev));
      const sz = seaZone(code);
      const name = sz ? sz.name : entries[0][0][1].replace(/^Costa - /, '');
      return makeOfficial(tz, 'WAVES', list.filter((x) => x.sev === top), [name], sz ? sz.point : seaFallback(c.id));
    });
    const noArea = waves.filter((w) => !w.areas.some((a) => communityOf(a[0]) === c.id));
    const rest = ws.filter((w) => w.type !== 'WAVES').concat(noArea);
    const others = [...groupBy(rest, (w) => w.type).entries()].map(([type, list]) => {
      const top = Math.max(...list.map((x) => x.sev));
      const sel = list.filter((x) => x.sev === top);
      return makeOfficial(tz, type, sel, [...new Set(sel.flatMap((x) => x.zones))].sort(), type === 'WAVES' ? seaFallback(c.id) : null);
    });
    res[c.id] = bySevDesc(others.concat(perZone));
  }
  return res;
}

/** Avisos oficiales por PROVINCIA (sin oleaje): cada aviso cuenta en las provincias cuyas zonas AEMET afecta. */
export function officialProvinceAlerts(body, nowMs) {
  const byProv = new Map();
  for (const w of parseMeteoAlarm(body, nowMs)) {
    if (w.type === 'WAVES') continue;
    const per = new Map();
    for (const [code, desc] of w.areas) { const p = provinceOfCode(code); if (p) per.set(p, [...(per.get(p) || []), desc]); }
    for (const [p, zs] of per) byProv.set(p, [...(byProv.get(p) || []), [w, zs]]);
  }
  const res = {};
  for (const [id, ents] of byProv) {
    const cid = id.split('/')[0], tz = cid === 'CAN' ? 'Atlantic/Canary' : 'Europe/Madrid';
    const list = [...groupBy(ents, (e) => e[0].type).entries()].map(([type, es]) => {
      const top = Math.max(...es.map((e) => e[0].sev)), sel = es.filter((e) => e[0].sev === top);
      return makeOfficial(tz, type, sel.map((e) => e[0]), [...new Set(sel.flatMap((e) => e[1]))].sort(), null);
    });
    if (list.length) res[id] = bySevDesc(list);
  }
  return res;
}

/** Por provincia: manda el oficial de cada tipo; los calculados de otros tipos se conservan. official null = degradado. */
export function mergeProvinces(forecast, official) {
  if (!official) return forecast;
  const res = {};
  for (const id of new Set([...Object.keys(forecast), ...Object.keys(official)])) {
    const o = official[id] || [], types = new Set(o.map((a) => a.type));
    const extra = (forecast[id] || []).filter((a) => !types.has(a.type)).map((a) => ({ ...a, summary: a.summary + ' (previsión, sin aviso oficial)' }));
    const l = o.concat(extra).sort((x, y) => y.sev - x.sev);
    if (l.length) res[id] = l;
  }
  return res;
}

// ---------- AlertMerger ----------
export const SAME_SEA_KM = 150;
const km = (la1, lo1, la2, lo2) => Math.hypot((lo1 - lo2) * 111 * Math.cos(((la1 + la2) / 2) * Math.PI / 180), (la1 - la2) * 111);
/** forecast/official: { id: [alertas] }; official null = fuente caida (modo degradado). */
export function merge(forecast, official) {
  const ids = [...new Set([...Object.keys(forecast), ...(official ? Object.keys(official) : [])])];
  const out = {};
  for (const id of ids) {
    const f = forecast[id] || [];
    if (!official) { out[id] = f; continue; }
    const o = official[id] || [];
    const types = new Set(o.map((x) => x.type));
    const ow = o.filter((x) => x.type === 'WAVES');
    const covered = (a) => ow.some((w) => a.lat == null || w.lat == null || km(a.lat, a.lon, w.lat, w.lon) <= SAME_SEA_KM);
    const extra = f.filter((a) => (a.type === 'WAVES' ? !covered(a) : !types.has(a.type))).map((a) => ({
      ...a, sev: a.sev === 3 && a.type !== 'UV' ? 2 : a.sev, summary: a.summary + ' (previsión, sin aviso oficial)',
    }));
    const rank = (a) => (a.source === 'OFFICIAL' ? 0 : 1);
    out[id] = o.concat(extra).map((a, i) => [a, i]).sort((x, y) => y[0].sev - x[0].sev || rank(x[0]) - rank(y[0]) || x[1] - y[1]).map((x) => x[0]);
  }
  return out;
}

/** Evalua las reglas de prevision para todas las comunidades. */
export function forecastAlerts(forecastBody, marineBody, airBody, communities = COMM) {
  const data = assemble(forecastBody, marineBody, airBody, communities);
  if (data.length !== communities.length) throw Object.assign(new Error(`${data.length} puntos, esperados ${communities.length}`), { parse: true });
  const res = {}; communities.forEach((c, i) => { res[c.id] = evaluate(data[i]); });
  return res;
}

// ---------- Red ----------
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
async function getText(url, attempts = 3, cost = 0) {
  let last;
  if (cost) budget.acquire(cost);
  for (let n = 0; n < attempts; n++) {
    try {
      const r = await fetch(url);
      if (r.status === 429 && cost) budget.rateLimited();
      if (!r.ok) throw Object.assign(new Error(String(r.status)), { http: r.status });
      if (cost) budget.record(cost);
      return await r.text();
    } catch (e) {
      last = e;
      if (e.http && e.http < 500) throw e; // 4xx (incl. 429) no se reintenta, como isRetryable en Android
      if (n < attempts - 1) await sleep(500 << n);
    }
  }
  throw last;
}
// El feed de MeteoAlarm NO envia Access-Control-Allow-Origin (verificado con curl): el navegador lo bloquea. Se intenta directo y, si no,
// la copia same-origin official.json (la refresca .github/workflows/official-feed.yml). El parser descarta lo caducado.
async function officialBody() {
  try { return await getText(METEOALARM_URL, 1); } catch { /* sin CORS */ }
  return getText('official.json?t=' + Math.floor(Date.now() / 600000), 1);
}

/** MergedAlertsFeed (prevision Open-Meteo + oficial MeteoAlarm). Lanza el error de la prevision si fallan ambas. */
let zonesCache = null;
async function loadZones() {
  if (zonesCache) return zonesCache;
  try { const r = await fetch('zones.json'); if (r.ok) zonesCache = await r.json(); } catch { /* sin zonas: centroides */ }
  return zonesCache || [];
}

/** Evalua cada punto (zona) y deja, por comunidad, un aviso por tipo: el mas grave (empate: el que dura mas), con la zona. */
/** Provincias (solo en comunidades con varias): punto = primera zona listada (la capital). */
export function provincesOf(zones) {
  const by = new Map();
  for (const z of zones) { const k = z.community; if (!by.has(k)) by.set(k, new Map()); const m = by.get(k); if (!m.has(z.province)) m.set(z.province, z); }
  return [...by].filter(([, m]) => m.size > 1).flatMap(([c, m]) => [...m].map(([name, z]) => ({ id: c + '/' + name, name, community: c, lat: z.lat, lon: z.lon })));
}

/** Peor aviso de cada tipo por provincia, sin oleaje; el rojo calculado se limita a naranja (como AlertsRepository.provinceAlerts). */
function provinceAlerts(zones, data) {
  const out = {};
  for (const p of provincesOf(zones)) {
    const groups = new Map();
    zones.forEach((z, i) => {
      if (z.community !== p.community || z.province !== p.name) return;
      for (const a of evaluate(data[i])) {
        if (a.type === 'WAVES') continue;
        const g = groups.get(a.type);
        if (!g || a.sev > g.sev || (a.sev === g.sev && String(a.end) > String(g.end))) groups.set(a.type, a);
      }
    });
    const l = [...groups.values()].map((a) => (a.sev === 3 && a.type !== 'UV' ? { ...a, sev: 2 } : a)).sort((x, y) => y.sev - x.sev);
    if (l.length) out[p.id] = l;
  }
  return out;
}

export function zoneAlerts(forecastBody, marineBody, airBody, zones, airIndex = null) {
  return zoneAll(forecastBody, marineBody, airBody, zones, airIndex).byCommunity;
}

export function zoneAll(forecastBody, marineBody, airBody, zones, airIndex = null) {
  const points = zones.map((z) => ({ id: z.community, name: z.name, lat: z.lat, lon: z.lon }));
  const data = assemble(forecastBody, marineBody, airBody, points, airIndex);
  if (data.length !== points.length) throw Object.assign(new Error(`${data.length} puntos, esperados ${points.length}`), { parse: true });
  const res = {};
  for (const id of new Set(points.map((p) => p.id))) {
    const idx = points.map((p, i) => (p.id === id ? i : -1)).filter((i) => i >= 0);
    const multi = idx.length > 1, groups = new Map();
    for (const i of idx) {
      for (let a of evaluate(data[i])) {
        if (multi && a.type !== 'WAVES') a = { ...a, place: points[i].name, summary: `${a.summary} · ${points[i].name}` };
        const k = a.type + '|' + a.lat + '|' + a.lon, g = groups.get(k);
        if (!g || a.sev > g.sev || (a.sev === g.sev && String(a.end) > String(g.end))) groups.set(k, a);
      }
    }
    res[id] = [...groups.values()].sort((x, y) => y.sev - x.sev);
  }
  return { byCommunity: res, byProvince: provinceAlerts(zones, data) };
}

/** MergedAlertsFeed (prevision Open-Meteo + oficial MeteoAlarm). Lanza el error de la prevision si fallan ambas. */
export async function fetchAll(nowMs = Date.now()) {
  const zones = await loadZones();
  const pts = zones.length ? zones : COMM;
  const airComm = COMM.filter((c) => pts.some((p) => (p.community || p.id) === c.id));
  const airIndex = pts.map((p) => airComm.findIndex((c) => c.id === (p.community || p.id)));
  const fc = (async () => {
    const base = await getText(forecastUrl(pts), 3, pts.length);
    const [marine, air] = await Promise.all([getText(marineUrl(), 3, SEA_FLAT.length).catch(() => null), getText(airUrl(airComm), 3, airComm.length).catch(() => null)]);
    return zones.length ? zoneAll(base, marine, air, zones, airIndex) : { byCommunity: forecastAlerts(base, marine, air), byProvince: {} };
  })();
  const of = officialBody().then((b) => ({ comm: officialAlerts(b, nowMs), prov: officialProvinceAlerts(b, nowMs) }));
  const [f, o] = await Promise.allSettled([fc, of]);
  if (f.status === 'rejected' && o.status === 'rejected') throw f.reason;
  const official = o.status === 'fulfilled' ? o.value.comm : null;
  return { byCommunity: merge(f.status === 'fulfilled' ? f.value.byCommunity : {}, official), official: official !== null,
    byProvince: mergeProvinces(f.status === 'fulfilled' ? f.value.byProvince : {}, o.status === 'fulfilled' ? o.value.prov : null), provinces: provincesOf(zones) };
}
