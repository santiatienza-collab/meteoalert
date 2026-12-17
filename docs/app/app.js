import { glyph } from "./glyphs.js";
import { evaluate, waves, TYPES, SEV } from './rules.js';

const COMM = [
  ['AND', 'Andalucía', 37.39, -5.99], ['ARA', 'Aragón', 41.65, -0.88], ['AST', 'Asturias', 43.36, -5.85],
  ['BAL', 'Illes Balears', 39.57, 2.65], ['CAN', 'Canarias', 28.12, -15.43], ['CNT', 'Cantabria', 43.46, -3.81],
  ['CLM', 'Castilla-La Mancha', 39.86, -4.03], ['CYL', 'Castilla y León', 41.65, -4.72], ['CAT', 'Cataluña', 41.39, 2.17],
  ['VAL', 'Comunitat Valenciana', 39.47, -0.38], ['EXT', 'Extremadura', 38.92, -6.34], ['GAL', 'Galicia', 42.88, -8.54],
  ['MAD', 'Comunidad de Madrid', 40.42, -3.70], ['MUR', 'Región de Murcia', 37.98, -1.13], ['NAV', 'Navarra', 42.82, -1.64],
  ['PVA', 'País Vasco', 43.26, -2.93], ['RIO', 'La Rioja', 42.47, -2.45], ['CEU', 'Ceuta', 35.89, -5.32], ['MEL', 'Melilla', 35.29, -2.94],
].map(([id, name, lat, lon]) => ({ id, name, lat, lon }));
const SEA = {
  GAL: [[43.50, -8.50], [43.15, -9.40], [42.20, -9.00], [43.75, -7.60]], CAT: [[42.20, 3.50], [41.30, 2.30], [40.85, 1.20]],
  CNT: [[43.55, -3.80], [43.55, -4.50]], BAL: [[39.32, 2.55], [40.10, 3.45], [40.25, 4.25], [38.85, 1.20]],
  AND: [[36.50, -6.45], [36.00, -5.65], [36.55, -4.40], [36.70, -2.40]], PVA: [[43.55, -2.95], [43.50, -1.90]],
  MUR: [[37.50, -0.70], [37.50, -1.30]], CEU: [[36.00, -5.30], [35.85, -5.20]], MEL: [[35.35, -2.70], [35.40, -2.50]],
  CAN: [[28.20, -15.35], [28.55, -16.10], [28.90, -13.70], [27.70, -15.50]], AST: [[43.70, -5.85], [43.65, -4.90]],
  VAL: [[39.40, -0.15], [38.30, -0.35], [40.30, 0.45]],
};
const $ = (s) => document.querySelector(s);
const byId = (id) => COMM.find((c) => c.id === id);
let alerts = [], filterType = null, query = '', selected = '';

// ---------- Tema ----------
const THEMES = ['auto', 'dark', 'light'];
let theme = localStorage.getItem('ma-theme') || 'dark';
const mq = matchMedia('(prefers-color-scheme: light)');
const isLight = () => theme === 'light' || (theme === 'auto' && mq.matches);
function applyTheme() {
  document.documentElement.dataset.theme = isLight() ? 'light' : 'dark';
  $('#btnTheme').textContent = { auto: '◐', dark: '☾', light: '☀' }[theme];
  $('#btnTheme').title = 'Tema: ' + { auto: 'automático', dark: 'oscuro', light: 'claro' }[theme];
  document.querySelector('meta[name=theme-color]').content = isLight() ? '#f3f6fb' : '#0a1626';
  if (map) setBase();
  if (ccaaLayer) ccaaLayer.setStyle(ccaaStyle);
}
$('#btnTheme').onclick = () => { theme = THEMES[(THEMES.indexOf(theme) + 1) % 3]; localStorage.setItem('ma-theme', theme); applyTheme(); };
mq.addEventListener('change', () => theme === 'auto' && applyTheme());

// ---------- Pestañas ----------
function showTab(t) {
  document.querySelectorAll('.tab').forEach((e) => e.classList.toggle('active', e.id === 'tab-' + t));
  document.querySelectorAll('.tabs button').forEach((b) => b.classList.toggle('on', b.dataset.tab === t));
  if (t === 'mapa') setTimeout(() => map.invalidateSize(), 50);
}
document.querySelectorAll('.tabs button').forEach((b) => (b.onclick = () => showTab(b.dataset.tab)));

// ---------- Mapa ----------
const map = L.map('map', { zoomControl: false, minZoom: 4, maxZoom: 12 }).setView([40.2, -3.7], 5);
L.control.zoom({ position: 'bottomright' }).addTo(map);
map.attributionControl.setPrefix(false);
let base = null;
function setBase() {
  if (base) map.removeLayer(base);
  const style = isLight() ? 'World_Light_Gray_Base' : 'World_Dark_Gray_Base';
  base = L.tileLayer(`https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/${style}/MapServer/tile/{z}/{y}/{x}`, {
    maxZoom: 12, maxNativeZoom: 16, attribution: 'Tiles © Esri — Esri, HERE, Garmin, © OpenStreetMap contributors',
  }).addTo(map);
  base.bringToBack();
}
const ccaaStyle = (f) => ({
  color: isLight() ? '#1b64c4' : '#8ec5ff', weight: f && f.properties.id === selected ? 3 : 1.2, fillOpacity: f && f.properties.id === selected ? 0.1 : 0.02,
  fillColor: '#8ec5ff',
});
let ccaaLayer = null;
fetch('ccaa.geojson').then((r) => r.json()).then((g) => {
  ccaaLayer = L.geoJSON(g, { style: ccaaStyle, onEachFeature: (f, l) => {
    l.on('click', () => selectComm(f.properties.id));
  } }).addTo(map);
}).catch(() => {});

const sel = $('#ccaaSel');
sel.innerHTML = '<option value="">Toda España</option>' + COMM.map((c) => `<option value="${c.id}">${c.name}</option>`).join('');
sel.onchange = () => selectComm(sel.value);
function selectComm(id) {
  selected = id; sel.value = id; if (alerts.length) drawPins();
  if (ccaaLayer) {
    ccaaLayer.setStyle(ccaaStyle);
    if (!id) map.flyTo([40.2, -3.7], 5);
    else ccaaLayer.eachLayer((l) => l.feature.properties.id === id && map.flyToBounds(l.getBounds(), { padding: [30, 30], maxZoom: 8 }));
  }
}

// Alertas en el mapa
const pins = L.layerGroup().addTo(map);
const sevCls = ['', '', 'o', 'r'];
const sevOrder = ['', 'y', 'o', 'r'];
const SPLIT_ZOOM = 7; // igual que Android: por debajo, una píldora por comunidad
function popupHtml(a) {
  return `<b>${glyph(a.type, 14)} ${a.title}</b> <span class="sev ${sevCls[a.sev]}">${SEV[a.sev]}</span><br>${a.comm.name}: ${a.detail}<br><span class="muted">${fmtRange(a)}</span><div class="actions"><button class="btn ghost" data-avisos="${a.comm.id}">Ver avisos</button></div>`;
}
function drawPins() {
  pins.clearLayers();
  const sorted = [...alerts].sort((x, y) => x.sev - y.sev); // lo grave queda encima
  const sea = sorted.filter((a) => a.type === 'WAVES');
  const land = sorted.filter((a) => a.type !== 'WAVES');
  const loose = map.getZoom() >= SPLIT_ZOOM || selected;
  const add = (lat, lon, html, w, h, a, z) => L.marker([lat, lon], { icon: L.divIcon({ className: '', iconSize: [w, h], iconAnchor: [w / 2, h / 2], html }), zIndexOffset: z })
    .addTo(pins).bindPopup(popupHtml(a));
  sea.forEach((a) => add(a.lat, a.lon, `<div class="ma-pin ma-sea ${sevCls[a.sev]}" title="${TYPES[a.type][0]}">${glyph(a.type, 20)}</div>`, 30, 30, a, a.sev * 100));
  if (loose) {
    const per = {};
    land.forEach((a) => {
      const k = a.comm.id, i = (per[k] = (per[k] || 0) + 1) - 1, cnt = land.filter((x) => x.comm.id === k).length;
      const off = (i - (cnt - 1) / 2) * 34; // fila horizontal como en Android
      const m = add(a.lat, a.lon, `<div class="ma-pin ${sevCls[a.sev]}" title="${TYPES[a.type][0]}">${glyph(a.type, 20)}</div>`, 30, 30, a, a.sev * 100);
      m.getElement()?.style.setProperty('margin-left', off + 'px');
    });
  } else {
    const groups = new Map();
    land.forEach((a) => groups.set(a.comm.id, [...(groups.get(a.comm.id) || []), a]));
    groups.forEach((items) => {
      const top = items.reduce((p, q) => (q.sev > p.sev ? q : p));
      const shown = items.slice(-3).reverse(), extra = items.length - shown.length;
      const w = 8 + shown.length * 22 + (extra > 0 ? 22 : 0);
      const html = `<div class="ma-pill ${sevCls[top.sev]}" style="width:${w}px">${shown.map((x) => glyph(x.type, 20)).join('')}${extra > 0 ? `<b>+${extra}</b>` : ''}</div>`;
      add(top.lat, top.lon, html, w, 28, top, top.sev * 100);
    });
  }
}
map.on('zoomend', () => alerts.length && drawPins());
map.on('popupopen', (e) => {
  const b = e.popup.getElement().querySelector('[data-avisos]');
  if (b) b.onclick = () => { map.closePopup(); query = byId(b.dataset.avisos).name; $('#search').value = query; renderList(); showTab('alertas'); };
});
$('#chkAlerts').onchange = (e) => (e.target.checked ? pins.addTo(map) : map.removeLayer(pins));

// Radar RainViewer
let frames = [], radarLayers = [], radarIdx = 0, timer = null;
const radarGroup = L.layerGroup().addTo(map);
async function loadRadar() {
  try {
    const j = await (await fetch('https://api.rainviewer.com/public/weather-maps.json')).json();
    frames = j.radar.past;
    radarLayers = frames.map((f) => L.tileLayer(`${j.host}${f.path}/256/{z}/{x}/{y}/2/1_1.png`, { opacity: 0, maxNativeZoom: 7, maxZoom: 12, zIndex: 300 }).addTo(radarGroup));
    const r = $('#radarRange'); r.max = frames.length - 1; r.value = r.max;
    showFrame(frames.length - 1);
  } catch { status('Radar no disponible'); }
}
function showFrame(i) {
  radarIdx = i;
  radarLayers.forEach((l, k) => l.setOpacity(k === i ? 0.7 : 0));
  $('#radarRange').value = i;
  $('#radarTime').textContent = new Date(frames[i].time * 1000).toLocaleTimeString('es-ES', { hour: '2-digit', minute: '2-digit' });
}
$('#radarRange').oninput = (e) => { stop(); showFrame(+e.target.value); };
function stop() { clearInterval(timer); timer = null; $('#playBtn').textContent = '▶'; }
$('#playBtn').onclick = () => {
  if (timer) return stop();
  $('#playBtn').textContent = '⏸';
  timer = setInterval(() => showFrame((radarIdx + 1) % frames.length), 1120);
};
$('#chkRadar').onchange = (e) => {
  $('#radarBar').style.display = e.target.checked ? '' : 'none';
  if (e.target.checked) radarGroup.addTo(map); else { stop(); map.removeLayer(radarGroup); }
};
function status(t) { const s = $('#mapStatus'); s.textContent = t; s.classList.toggle('show', !!t); }

// ---------- Datos Open-Meteo ----------
const col = (arr, k) => arr.map((x) => x.hourly[k]);
async function getJson(u) { const r = await fetch(u); if (!r.ok) throw Object.assign(new Error(u), { http: r.status }); const j = await r.json(); return Array.isArray(j) ? j : [j]; }
const sliceFrom = (arr, i) => (arr || []).slice(i);
function nowIndex(loc) {
  const now = new Date(Date.now() + (loc.utc_offset_seconds || 0) * 1000).toISOString().slice(0, 13);
  const i = loc.hourly.time.findIndex((t) => t.slice(0, 13) >= now);
  return i < 0 ? 0 : i;
}
async function computeAlerts() {
  const lat = COMM.map((c) => c.lat).join(), lon = COMM.map((c) => c.lon).join();
  const q = `latitude=${lat}&longitude=${lon}&forecast_days=2&timezone=auto`;
  const sea = Object.entries(SEA).flatMap(([id, p]) => p.map(([a, b]) => ({ id, lat: a, lon: b })));
  const [fc, air, mar] = await Promise.all([
    getJson(`https://api.open-meteo.com/v1/forecast?${q}&wind_speed_unit=kmh&hourly=temperature_2m,precipitation,snowfall,weather_code,wind_gusts_10m,visibility`),
    getJson(`https://air-quality-api.open-meteo.com/v1/air-quality?${q}&hourly=dust`).catch(() => null),
    getJson(`https://marine-api.open-meteo.com/v1/marine?latitude=${sea.map((s) => s.lat).join()}&longitude=${sea.map((s) => s.lon).join()}&forecast_days=2&timezone=auto&hourly=wave_height`).catch(() => null),
  ]);
  const out = [];
  COMM.forEach((c, i) => {
    const f = fc[i], n = nowIndex(f), h = f.hourly;
    const d = { times: h.time.slice(n), temp: sliceFrom(h.temperature_2m, n), precip: sliceFrom(h.precipitation, n), snow: sliceFrom(h.snowfall, n),
      code: sliceFrom(h.weather_code, n), gusts: sliceFrom(h.wind_gusts_10m, n), vis: sliceFrom(h.visibility, n), dust: air && air[i] ? sliceFrom(air[i].hourly.dust, n) : [] };
    evaluate(d).forEach((a) => out.push({ ...a, comm: c, lat: c.lat, lon: c.lon }));
  });
  if (mar) sea.forEach((s, i) => {
    const m = mar[i]; if (!m || !m.hourly) return;
    const n = nowIndex(m), d = { times: m.hourly.time.slice(n) };
    const a = waves(d, sliceFrom(m.hourly.wave_height, n));
    if (a) out.push({ ...a, comm: byId(s.id), lat: m.latitude, lon: m.longitude });
  });
  // Una alerta de oleaje por comunidad y costa cercana: se queda la mayor por comunidad
  const seen = new Map();
  return out.sort((a, b) => b.sev - a.sev).filter((a) => {
    if (a.type !== 'WAVES') return true;
    const k = a.comm.id; if (seen.has(k)) return false; seen.set(k, 1); return true;
  });
}
let retryTimer = null;
async function loadAlerts() {
  clearTimeout(retryTimer);
  let cache = null;
  try { cache = JSON.parse(localStorage.getItem('ma-alerts')); } catch {}
  // Caché fresca (20 min): no se vuelve a pedir, para no agotar el límite gratuito de Open-Meteo.
  if (cache && Date.now() - cache.t < 20 * 60_000) { alerts = cache.data; status(''); drawPins(); renderChips(); renderList(); return; }
  status('Cargando alertas…');
  let data = null;
  try {
    data = await computeAlerts();
    localStorage.setItem('ma-alerts', JSON.stringify({ t: Date.now(), data }));
    status('');
  } catch (e) {
    const limit = e && e.http === 429;
    if (cache) { data = cache.data; status(limit ? 'Servidor de datos saturado: se muestran los últimos avisos guardados' : navigator.onLine ? 'No se pudo actualizar: se muestran los últimos avisos guardados' : 'Sin conexión: avisos guardados'); }
    else status(limit ? 'Servidor de datos saturado (límite de peticiones). Reintentando en 1 min…' : navigator.onLine ? 'No se pudieron cargar las alertas. Reintentando…' : 'Sin conexión');
    retryTimer = setTimeout(loadAlerts, limit ? 60_000 : 30_000);
  }
  if (data) { alerts = data; drawPins(); renderChips(); renderList(); }
  else { renderList(); }
}

// ---------- Lista ----------
const fmtT = (t) => { const d = new Date(t); return d.toLocaleString('es-ES', { weekday: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' }); };
const fmtRange = (a) => `${fmtT(a.start)} – ${fmtT(a.end)}`;
function renderChips() {
  const types = [...new Set(alerts.map((a) => a.type))];
  $('#chips').innerHTML = `<button class="chip ${filterType ? '' : 'on'}" data-t="">Todas</button>` +
    types.map((t) => `<button class="chip ${filterType === t ? 'on' : ''}" data-t="${t}">${glyph(t, 15)} ${TYPES[t][0]}</button>`).join('');
  $('#chips').querySelectorAll('.chip').forEach((b) => (b.onclick = () => { filterType = b.dataset.t || null; renderChips(); renderList(); }));
}
function renderList() {
  const norm = (s) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
  const list = alerts.filter((a) => (!filterType || a.type === filterType) && (!query || norm(a.comm.name).includes(norm(query))));
  const n = alerts.length;
  const bd = $('#badge'); bd.hidden = !n; bd.textContent = n;
  $('#sum').textContent = n ? `${list.length} de ${n} alertas calculadas (previsión 48 h)` : 'Cargando…';
  $('#list').innerHTML = list.length ? list.map((a, i) => `<div class="card alert ${sevCls[a.sev]}"><div class="ico ${sevCls[a.sev]}">${glyph(a.type, 22)}</div><div class="body">
    <h3>${a.title}<span class="sev ${sevCls[a.sev]}">${SEV[a.sev]}</span></h3><div>${a.comm.name} · ${a.detail}</div><div class="muted">${fmtRange(a)}</div>
    <div class="actions"><button class="btn" data-map="${alerts.indexOf(a)}">Ver en mapa</button><button class="btn ghost" data-com="${a.comm.id}">Ver avisos</button></div></div></div>`).join('')
    : '<p class="muted">No hay alertas con estos filtros. 🌤️</p>';
  $('#list').querySelectorAll('[data-map]').forEach((b) => (b.onclick = () => {
    const a = alerts[+b.dataset.map]; showTab('mapa'); selected = a.comm.id; sel.value = a.comm.id; ccaaLayer && ccaaLayer.setStyle(ccaaStyle);
    setTimeout(() => map.flyTo([a.lat, a.lon], 8), 100);
    pins.eachLayer((m) => { const p = m.getLatLng(); if (p.lat === a.lat && p.lng === a.lon) setTimeout(() => m.openPopup(), 900); });
  }));
  $('#list').querySelectorAll('[data-com]').forEach((b) => (b.onclick = () => { query = byId(b.dataset.com).name; $('#search').value = query; renderList(); }));
}
$('#search').oninput = (e) => { query = e.target.value.trim(); renderList(); };

// ---------- Instalación y SW ----------
let deferred = null;
addEventListener('beforeinstallprompt', (e) => { e.preventDefault(); deferred = e; $('#installBtn').hidden = false; });
$('#installBtn').onclick = async () => { if (deferred) { deferred.prompt(); deferred = null; $('#installBtn').hidden = true; } };
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});

applyTheme();
loadRadar();
loadAlerts();
setInterval(loadAlerts, 30 * 60 * 1000);
