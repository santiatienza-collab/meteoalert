// "Tu ubicacion" (port de data/LocalAlerts.kt): avisos del punto del usuario, lluvia inminente (15 min) y confianza entre modelos.
// Coste: 2 localizaciones de prevision (+ 3 modelos solo si hay aviso de lluvia/viento). Cache 15 min por celda de 0,05 grados.
import * as budget from './budget.js';
import { forecastUrl, parseForecast, PAST_HOURS, HORIZON } from './feeds.js';
import { evaluate, hourly, TYPES, SEV } from './rules.js';

const MODELS = ['ecmwf_ifs025', 'icon_eu', 'gfs_seamless'];
const TTL = 15 * 60_000;
const CONF = ['Posible', 'Probable', 'Muy probable'];

export function nowcast(j) {
  const v = ((j.minutely_15 || {}).precipitation || []).map((x) => (x == null || Number.isNaN(x) ? 0 : x));
  const first = v.findIndex((x) => x >= 0.1);
  if (first < 0) return null;
  const mm = Math.max(...v.slice(first, first + 4)) * 4;
  const intensity = mm < 2.5 ? 'débil' : mm < 7.6 ? 'moderada' : mm < 15 ? 'fuerte' : 'muy fuerte';
  const minutes = first * 15;
  return { minutes, mm, text: minutes === 0 ? `Está lloviendo (${intensity})` : `Lluvia ${intensity} en ~${minutes} min` };
}

export function confidence(agree, total) {
  if (total < 2) return null;
  return agree >= total ? 2 : agree * 2 >= total ? 1 : 0;
}

/** Nº de modelos cuya propia evaluacion contiene el mismo tipo de aviso (solo lluvia y viento). */
export function agreement(j) {
  const h = j.hourly || {};
  const times = h.time || [];
  const per = MODELS.map((m) => {
    const p = h['precipitation_' + m], g = h['wind_gusts_10m_' + m];
    return p || g ? new Set(evaluate(hourly({ times, precipitation: p || [], gusts: g || [] })).map((a) => a.type)) : null;
  }).filter(Boolean);
  const out = {};
  for (const t of ['RAIN', 'WIND']) out[t] = [per.filter((s) => s.has(t)).length, per.length];
  return out;
}

async function get(url, cost) {
  budget.acquire(cost);
  const r = await fetch(url);
  if (r.status === 429) budget.rateLimited();
  if (!r.ok) throw Object.assign(new Error(String(r.status)), { http: r.status });
  budget.record(cost);
  return r.json();
}

let cached = null;
export async function fetchLocal(lat, lon) {
  const la = Math.round(lat * 20) / 20, lo = Math.round(lon * 20) / 20, key = la + ',' + lo;
  if (cached && cached.key === key && Date.now() - cached.t < TTL * budget.ttlFactor()) return cached.res;
  const text = await (async () => {
    budget.acquire(2);
    const r = await fetch(forecastUrl([{ lat: la, lon: lo }]) + '&minutely_15=precipitation&forecast_minutely_15=8');
    if (r.status === 429) budget.rateLimited();
    if (!r.ok) throw Object.assign(new Error(String(r.status)), { http: r.status });
    budget.record(2);
    return r.text();
  })();
  const alerts = evaluate(parseForecast(text, PAST_HOURS, HORIZON)[0]);
  let now = null; try { const j = JSON.parse(text); now = nowcast(Array.isArray(j) ? j[0] : j); } catch { /* sin nowcast */ }
  let agree = null;
  if (alerts.some((a) => a.type === 'RAIN' || a.type === 'WIND')) {
    try {
      agree = agreement(await get(`https://api.open-meteo.com/v1/forecast?latitude=${la}&longitude=${lo}&timezone=auto&forecast_days=2&wind_speed_unit=kmh` +
        `&hourly=precipitation,wind_gusts_10m&models=${MODELS.join(',')}`, 3));
    } catch { /* sin confianza */ }
  }
  const res = { alerts: alerts.map((a) => ({ a, conf: agree && agree[a.type] ? confidence(...agree[a.type]) : null })), now };
  cached = { key, t: Date.now(), res };
  return res;
}

const $ = (s) => document.querySelector(s);
const esc = (s) => String(s).replace(/[&<>]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;' }[c]));
const ON = 'ma-local-on';
let timer = null;

function render(html, off) {
  $('#localCard').innerHTML = `<div class="lc-head"><strong>📍 Tu ubicación</strong>${off ? '<button id="localOff" class="lc-btn">Desactivar</button>' : ''}</div>${html}`;
  const b = $('#localOff'); if (b) b.onclick = () => { localStorage.removeItem(ON); clearTimeout(timer); init(); };
}

function position() {
  return new Promise((res, rej) => navigator.geolocation.getCurrentPosition((p) => res(p.coords), rej, { maximumAge: 600000, timeout: 15000 }));
}

async function run() {
  clearTimeout(timer);
  render('<p class="muted">Buscando avisos…</p>', true);
  try {
    const c = await position();
    const r = await fetchLocal(c.latitude, c.longitude);
    const rows = r.alerts.map(({ a, conf }) => `<div class="lc-row"><b>${(TYPES[a.type] || ['', '⚠️'])[1]} ${esc((TYPES[a.type] || [a.type])[0])} (${SEV[a.sev]})${conf != null ? ' · ' + CONF[conf] : ''}</b><div class="muted">${esc(a.summary)}</div></div>`).join('');
    render((r.now ? `<p><b>☔ ${esc(r.now.text)}</b></p>` : '') + rows + (!rows && !r.now ? '<p class="muted">Sin avisos en tu zona en las próximas 48 h.</p>' : ''), true);
  } catch (e) {
    render(`<p class="muted">${e && e.code === 1 ? 'Permiso de ubicación denegado.' : 'No se pudieron cargar los avisos de tu zona.'}</p>`, true);
  }
  timer = setTimeout(run, 10 * 60_000);
}

export function init() {
  if (!$('#localCard')) return;
  if (localStorage.getItem(ON) && navigator.geolocation) { run(); return; }
  render('<p>Avisos precisos de tu zona y lluvia en los próximos minutos.</p><button id="localOn" class="lc-btn lc-main">Activar ubicación</button>', false);
  $('#localOn').onclick = () => { localStorage.setItem(ON, '1'); run(); };
}
