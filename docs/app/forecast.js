// Pestaña «Previsión»: 7 días por comunidad, una sola petición multi-coordenada a Open-Meteo.
import * as budget from './budget.js';
import { glyph } from './glyphs.js';
import { COMM, provincesOf } from './feeds.js';

const $ = (s) => document.querySelector(s);
const CACHE_KEY = 'ma-forecast2', TTL = 30 * 60_000;
const SPAIN = [40.2, -3.7];
const PENINSULA = [[35.2, -9.6], [43.9, 4.6]];

// ---------- Códigos WMO ----------
const WMO = {
  0: 'Despejado', 1: 'Casi despejado', 2: 'Parcialmente nuboso', 3: 'Cubierto', 45: 'Niebla', 48: 'Niebla engelante',
  51: 'Llovizna débil', 53: 'Llovizna', 55: 'Llovizna intensa', 56: 'Llovizna helada', 57: 'Llovizna helada intensa',
  61: 'Lluvia débil', 63: 'Lluvia', 65: 'Lluvia fuerte', 66: 'Aguanieve', 67: 'Aguanieve fuerte',
  71: 'Nieve débil', 73: 'Nieve', 75: 'Nieve fuerte', 77: 'Granizo fino', 80: 'Chubascos débiles', 81: 'Chubascos', 82: 'Chubascos fuertes',
  85: 'Chubascos de nieve', 86: 'Chubascos de nieve fuertes', 95: 'Tormenta', 96: 'Tormenta con granizo', 99: 'Tormenta con granizo fuerte',
};
export const wmoLabel = (c) => WMO[c] || 'Sin datos';
export function wmoIcon(c, day = true) {
  if (c === 0 || c === 1) return day ? 'W_CLEAR' : 'W_MOON';
  if (c === 2) return day ? 'W_PARTLY' : 'W_PARTLY_NIGHT';
  if (c === 3) return 'W_OVERCAST';
  if (c === 45 || c === 48) return 'W_FOG';
  if (c >= 51 && c <= 57) return 'W_RAIN';
  if (c >= 61 && c <= 65) return 'W_RAIN';
  if (c === 66 || c === 67) return 'W_SLEET';
  if (c >= 71 && c <= 77) return 'W_SNOW';
  if (c >= 80 && c <= 82) return 'W_SHOWER';
  if (c === 85 || c === 86) return 'W_SNOW';
  if (c >= 95) return 'W_STORM';
  return 'W_CLOUDY';
}

// ---------- Datos ----------
const HOURLY = 'weather_code,temperature_2m,precipitation_probability,precipitation,wind_speed_10m,wind_gusts_10m,is_day';
const DAILY = 'weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max';
// Provincias de las comunidades con varias: van en la MISMA peticion que las comunidades (1 llamada, sin peticiones extra).
let PROV = [];
let ALL = COMM, CHIPS = COMM;
async function loadProvinces() {
  try {
    const r = await fetch('zones.json');
    if (r.ok) PROV = provincesOf(await r.json()).map((p) => ({ ...p, comm: p.community }));
  } catch { /* sin provincias: solo comunidades */ }
  const multi = new Set(PROV.map((p) => p.comm));
  ALL = [...COMM, ...PROV];
  CHIPS = ALL; MULTI = multi;
}
let MULTI = new Set();
const PROV_ZOOM = 6.6;
// Provincias al acercar (o al elegir su comunidad); a zoom general solo comunidades, para no tapar el mapa.
function chipVisible(c) {
  const force = selected ? commOf(selected) : '';
  if (c.comm) return c.comm === force || map.getZoom() >= PROV_ZOOM;
  if (MULTI.has(c.id)) return c.id !== force && map.getZoom() < PROV_ZOOM;
  return true;
}
const commOf = (id) => (ALL.find((x) => x.id === id) || {}).comm || id;
export const forecastUrl = () =>
  `https://api.open-meteo.com/v1/forecast?latitude=${ALL.map((c) => c.lat).join(',')}&longitude=${ALL.map((c) => c.lon).join(',')}` +
  `&hourly=${HOURLY}&daily=${DAILY}&forecast_days=7&timezone=Europe%2FMadrid&wind_speed_unit=kmh`;

async function fetchForecast() {
  budget.acquire(ALL.length);
  const r = await fetch(forecastUrl());
  if (r.status === 429) budget.rateLimited();
  if (!r.ok) { const e = new Error('HTTP ' + r.status); e.http = r.status; throw e; }
  budget.record(ALL.length);
  const j = await r.json();
  const arr = Array.isArray(j) ? j : [j];
  if (arr.length !== ALL.length) throw new Error('Respuesta incompleta');
  return Object.fromEntries(arr.map((o, i) => [ALL[i].id, { h: o.hourly, d: o.daily }]));
}

// ---------- Estado ----------
let map, base, ccaa, markers = {}, leaders, data = null, started = false, retryTimer = null;
let isLightFn = () => false;
let day = 0, hour = new Date().getHours(), daily = false, selected = '';

const val = (id, k, i) => { const v = data?.[id]?.h?.[k]?.[i]; return v == null ? null : v; };
const dval = (id, k, d) => { const v = data?.[id]?.d?.[k]?.[d]; return v == null ? null : v; };
const idx = () => day * 24 + hour;
const rnd = (v) => (v == null ? '–' : Math.round(v));
const dayNames = ['dom', 'lun', 'mar', 'mié', 'jue', 'vie', 'sáb'];
function dayLabel(d, short) {
  if (d === 0) return 'Hoy';
  if (d === 1) return 'Mañ.';
  const t = data && Object.values(data)[0].d.time[d];
  if (!t) return '';
  const dt = new Date(t + 'T12:00');
  const n = dayNames[dt.getDay()];
  return (n[0].toUpperCase() + n.slice(1)) + (short ? ' ' + dt.getDate() : ' ' + dt.getDate());
}

// Color según temperatura (frío azul -> cálido naranja/rojo)
const STOPS = [[-5, [58, 95, 205]], [5, [52, 130, 214]], [13, [48, 150, 160]], [19, [188, 146, 30]], [26, [224, 124, 36]], [33, [220, 72, 40]], [40, [170, 28, 42]]];
function tempColor(t) {
  if (t == null) return '#34435c';
  if (t <= STOPS[0][0]) return `rgb(${STOPS[0][1]})`;
  for (let i = 1; i < STOPS.length; i++) {
    if (t <= STOPS[i][0]) {
      const [t0, c0] = STOPS[i - 1], [t1, c1] = STOPS[i], k = (t - t0) / (t1 - t0);
      return `rgb(${c0.map((v, j) => Math.round(v + (c1[j] - v) * k))})`;
    }
  }
  return `rgb(${STOPS[STOPS.length - 1][1]})`;
}

// Estado de la hora/dia elegido para una comunidad
function snapshot(id) {
  if (!data) return null;
  if (daily) {
    const i = day * 24 + 12;
    return { code: val(id, 'weather_code', i), isDay: true, t: dval(id, 'temperature_2m_max', day), tmin: dval(id, 'temperature_2m_min', day) };
  }
  const i = idx();
  return { code: val(id, 'weather_code', i), isDay: val(id, 'is_day', i) !== 0, t: val(id, 'temperature_2m', i) };
}

// ---------- Mapa ----------
const CHIP_W = () => (daily ? 66 : 54), CHIP_H = 26;
function chipHtml(c) {
  const s = snapshot(c.id);
  if (!s || s.t == null) return `<div class="fc-chip" style="background:#34435c"><span>–</span></div>`;
  const txt = daily ? `${rnd(s.t)}<small>/${rnd(s.tmin)}</small>` : `${rnd(s.t)}°`;
  return `<div class="fc-chip${selected === c.id ? ' sel' : ''}" style="background:${tempColor(s.t)}" title="${c.name}: ${wmoLabel(s.code)}">${glyph(wmoIcon(s.code, s.isDay), 17)}<span>${txt}</span></div>`;
}

function initMap() {
  map = L.map('fcMap', { zoomControl: false, minZoom: 4, maxZoom: 10, zoomSnap: 0.25 });
  L.control.zoom({ position: 'bottomright' }).addTo(map);
  map.attributionControl.setPrefix(false);
  setBase();
  leaders = L.layerGroup().addTo(map);
  CHIPS.forEach((c) => {
    const m = L.marker([c.lat, c.lon], { icon: L.divIcon({ className: 'fc-mk', iconSize: [54, CHIP_H], html: '' }), keyboard: true, title: c.name }).addTo(map);
    m.on('click', () => selectComm(c.id, true));
    markers[c.id] = m;
  });
  fetch('ccaa.geojson').then((r) => r.json()).then((g) => {
    ccaa = L.geoJSON(g, { style: ccaaStyle, onEachFeature: (f, l) => l.on('click', () => selectComm(f.properties.id, true)) }).addTo(map);
    ccaa.bringToBack(); base.bringToBack();
  }).catch(() => {});
  map.on('zoomend resize', layout);
  fitSpain();
}
function setBase() {
  if (base) map.removeLayer(base);
  const style = isLightFn() ? 'World_Light_Gray_Base' : 'World_Dark_Gray_Base';
  base = L.tileLayer(`https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/${style}/MapServer/tile/{z}/{y}/{x}`, {
    maxZoom: 10, maxNativeZoom: 16, attribution: 'Tiles © Esri — © OpenStreetMap contributors',
  }).addTo(map);
  base.bringToBack();
}
const ccaaStyle = (f) => ({
  color: isLightFn() ? '#1b64c4' : '#8ec5ff', weight: f && f.properties.id === commOf(selected) ? 3 : 1, fillOpacity: f && f.properties.id === commOf(selected) ? 0.12 : 0.02, fillColor: '#8ec5ff',
});
function fitSpain() { map.fitBounds(PENINSULA, { padding: [6, 6] }); }

// Evita superposición de chips: relajación en píxeles + línea guía hasta su punto real.
function layout() {
  if (!map) return;
  const W = CHIP_W() + 4, H = CHIP_H + 4;
  const VIS = CHIPS.filter(chipVisible);
  CHIPS.forEach((c) => { const el = markers[c.id].getElement && markers[c.id].getElement(); if (el) el.classList.toggle('hid', !VIS.includes(c)); });
  const home = VIS.map((c) => map.latLngToContainerPoint([c.lat, c.lon]));
  const p = home.map((q) => q.clone());
  for (let it = 0; it < 60; it++) {
    let moved = false;
    for (let i = 0; i < p.length; i++) for (let j = i + 1; j < p.length; j++) {
      const dx = p[j].x - p[i].x, dy = p[j].y - p[i].y, ox = W - Math.abs(dx), oy = H - Math.abs(dy);
      if (ox > 0 && oy > 0) {
        moved = true;
        if (oy <= ox) { const s = (dy >= 0 ? 1 : -1) * (oy / 2 + 0.5); p[i].y -= s; p[j].y += s; }
        else { const s = (dx >= 0 ? 1 : -1) * (ox / 2 + 0.5); p[i].x -= s; p[j].x += s; }
      }
    }
    if (!moved) break;
  }
  leaders.clearLayers();
  VIS.forEach((c, i) => {
    const ll = map.containerPointToLatLng(p[i]);
    markers[c.id].setLatLng(ll);
    if (home[i].distanceTo(p[i]) > 16) {
      L.polyline([[c.lat, c.lon], ll], { color: isLightFn() ? '#1b64c4' : '#8ec5ff', weight: 1, opacity: 0.7, interactive: false }).addTo(leaders);
      L.circleMarker([c.lat, c.lon], { radius: 2.5, color: isLightFn() ? '#1b64c4' : '#8ec5ff', weight: 1, fillOpacity: 1, interactive: false }).addTo(leaders);
    }
  });
}

function drawChips() {
  const w = CHIP_W();
  CHIPS.forEach((c) => {
    markers[c.id].setIcon(L.divIcon({ className: 'fc-mk', iconSize: [w, CHIP_H], iconAnchor: [w / 2, CHIP_H / 2], html: chipHtml(c) }));
    markers[c.id].setZIndexOffset(selected === c.id ? 1000 : 0);
  });
  layout();
}

// ---------- Controles ----------
function renderDays() {
  if (!data) { $('#fcDays').innerHTML = ''; return; }
  const first = Object.values(data)[0];
  $('#fcDays').innerHTML = first.d.time.map((_, d) => {
    const id = selected || 'MAD';
    const code = val(id, 'weather_code', d * 24 + 12);
    return `<button class="fc-day${d === day ? ' on' : ''}" data-d="${d}" aria-pressed="${d === day}"><b>${dayLabel(d, true)}</b>${glyph(wmoIcon(code, true), 22)}<span>${rnd(dval(id, 'temperature_2m_max', d))}°<small>${rnd(dval(id, 'temperature_2m_min', d))}°</small></span></button>`;
  }).join('');
  $('#fcDays').querySelectorAll('button').forEach((b) => (b.onclick = () => { day = +b.dataset.d; refresh(); }));
}
function renderBar() {
  const r = $('#fcHour');
  r.value = hour; r.disabled = daily;
  $('#fcHourTxt').textContent = daily ? 'Resumen' : String(hour).padStart(2, '0') + ':00';
  $('#fcDaily').classList.toggle('on', daily);
  $('#fcDaily').setAttribute('aria-pressed', daily);
}

function renderDetail() {
  const box = $('#fcDetail');
  if (!selected || !data) { box.hidden = true; return; }
  const c = ALL.find((x) => x.id === selected), i = idx();
  box.hidden = false;
  const code = daily ? val(c.id, 'weather_code', day * 24 + 12) : val(c.id, 'weather_code', i);
  const isDay = daily ? true : val(c.id, 'is_day', i) !== 0;
  const t = daily ? dval(c.id, 'temperature_2m_max', day) : val(c.id, 'temperature_2m', i);
  const prob = daily ? dval(c.id, 'precipitation_probability_max', day) : val(c.id, 'precipitation_probability', i);
  const rain = daily ? dval(c.id, 'precipitation_sum', day) : val(c.id, 'precipitation', i);
  const wind = daily ? dval(c.id, 'wind_speed_10m_max', day) : val(c.id, 'wind_speed_10m', i);
  const gust = daily ? null : val(c.id, 'wind_gusts_10m', i);
  const when = daily ? `${dayLabel(day)} · resumen del día` : `${dayLabel(day)} · ${String(hour).padStart(2, '0')}:00`;
  const hours = Array.from({ length: 24 }, (_, h) => {
    const k = day * 24 + h;
    return `<button class="fc-h${!daily && h === hour ? ' on' : ''}" data-h="${h}"><small>${String(h).padStart(2, '0')}</small>${glyph(wmoIcon(val(c.id, 'weather_code', k), val(c.id, 'is_day', k) !== 0), 22)}<b>${rnd(val(c.id, 'temperature_2m', k))}°</b></button>`;
  }).join('');
  const days = Array.from({ length: 7 }, (_, d) => {
    const cd = dval(c.id, 'weather_code', d);
    return `<button class="fc-d${d === day ? ' on' : ''}" data-d="${d}"><span class="n">${dayLabel(d)}</span>${glyph(wmoIcon(cd, true), 22)}<span class="t"><b>${rnd(dval(c.id, 'temperature_2m_max', d))}°</b> ${rnd(dval(c.id, 'temperature_2m_min', d))}°</span><span class="r">${glyph('RAIN', 14)} ${rnd(dval(c.id, 'precipitation_sum', d))} mm</span></button>`;
  }).join('');
  box.innerHTML = `<div class="fc-head"><div><h3>${c.name}${c.comm ? ' · ' + COMM.find((x) => x.id === c.comm).name : ''}</h3><div class="muted">${when}</div></div><button class="icon-btn" id="fcClose" aria-label="Cerrar">✕</button></div>
    <div class="fc-now"><div class="fc-big" style="color:${tempColor(t)}">${glyph(wmoIcon(code, isDay), 56)}</div><div><div class="fc-temp">${rnd(t)}°C</div><div>${wmoLabel(code)}</div></div>
    <ul class="fc-facts"><li>Prob. lluvia <b>${rnd(prob)}%</b></li><li>Lluvia <b>${rain == null ? '–' : (Math.round(rain * 10) / 10)} mm</b></li><li>Viento <b>${rnd(wind)} km/h</b></li>${gust == null ? '' : `<li>Rachas <b>${rnd(gust)} km/h</b></li>`}</ul></div>
    <div class="fc-sub">Horas · ${dayLabel(day)}</div><div class="fc-hours" id="fcHours">${hours}</div>
    <div class="fc-sub">7 días</div><div class="fc-days7">${days}</div>`;
  $('#fcClose').onclick = () => selectComm('');
  box.querySelectorAll('.fc-h').forEach((b) => (b.onclick = () => { daily = false; hour = +b.dataset.h; refresh(); }));
  box.querySelectorAll('.fc-d').forEach((b) => (b.onclick = () => { day = +b.dataset.d; refresh(); }));
  const on = box.querySelector('.fc-h.on');
  if (on) $('#fcHours').scrollLeft = on.offsetLeft - $('#fcHours').clientWidth / 2 + on.clientWidth / 2;
}

function refresh() {
  renderDays(); renderBar(); drawChips(); renderDetail();
  const on = $('#fcDays .on'); if (on && on.scrollIntoView) $('#fcDays').scrollLeft = on.offsetLeft - 20;
  setTimeout(() => map && map.invalidateSize() && 0, 0);
}

function selectComm(id, fly) {
  selected = id; $('#fcSel').value = commOf(id);
  if (ccaa) ccaa.setStyle(ccaaStyle);
  refresh();
  if (!map) return;
  map.invalidateSize();
  if (!id) fitSpain();
  else if (fly || true) {
    const c = ALL.find((x) => x.id === id);
    if (c.comm) map.flyTo([c.lat, c.lon], 8.5);
    else if (c.id === 'CAN') map.flyTo([28.3, -15.9], 7);
    else if (ccaa) ccaa.eachLayer((l) => l.feature.properties.id === id && map.flyToBounds(l.getBounds(), { padding: [30, 30], maxZoom: 7, paddingBottomRight: [30, 260] }));
  }
}

function status(t) { const s = $('#fcStatus'); s.textContent = t; s.classList.toggle('show', !!t); }

async function load() {
  clearTimeout(retryTimer);
  let cache = null;
  try { cache = JSON.parse(localStorage.getItem(CACHE_KEY)); } catch {}
  if (cache && cache.v !== 1) cache = null;
  if (cache && (Date.now() - cache.t < TTL * budget.ttlFactor() || budget.exhausted())) { data = cache.data; status(''); refresh(); return; }
  status('Cargando previsión…');
  try {
    data = await fetchForecast();
    try { localStorage.setItem(CACHE_KEY, JSON.stringify({ v: 1, t: Date.now(), data })); } catch {}
    status('');
  } catch (e) {
    const limit = e && e.http === 429;
    if (cache) { data = cache.data; status(limit ? 'Servidor de datos saturado: se muestra la última previsión guardada' : navigator.onLine ? 'No se pudo actualizar: se muestra la última previsión guardada' : 'Sin conexión: previsión guardada'); }
    else status(limit ? 'Servidor de datos saturado (límite de peticiones). Reintentando en 1 min…' : navigator.onLine ? 'No se pudo cargar la previsión. Reintentando…' : 'Sin conexión');
    retryTimer = setTimeout(load, limit ? 60_000 : 30_000);
  }
  refresh();
}

/** Se llama cuando cambia el tema (para recolorear mapa y contornos). */
export function onTheme() { if (map) { setBase(); ccaa && ccaa.setStyle(ccaaStyle); layout(); } }

/** Se llama al mostrar la pestaña. */
export function onShow(isLight) {
  isLightFn = isLight;
  if (!started) {
    started = true;
    $('#fcSel').innerHTML = '<option value="">Toda España</option>' + COMM.map((c) => `<option value="${c.id}">${c.name}</option>`).join('');
    $('#fcSel').onchange = (e) => selectComm(e.target.value, true);
    $('#fcHour').oninput = (e) => { hour = +e.target.value; daily = false; refresh(); };
    $('#fcDaily').onclick = () => { daily = !daily; refresh(); };
    loadProvinces().then(() => { initMap(); load(); setTimeout(() => { map.invalidateSize(); if (!selected) fitSpain(); layout(); }, 50); });
  }
  if (map) setTimeout(() => { map.invalidateSize(); if (!selected) fitSpain(); layout(); }, 50);
}
