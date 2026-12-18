import * as budget from './budget.js';
import { glyph } from "./glyphs.js";
import { TYPES, SEV, ADVICE, TITLE, range, normType, iconOrder, iconLabel } from './rules.js';
import { COMM, COASTAL_FALLBACK, fetchAll } from './feeds.js';
import * as fc from './forecast.js';
import * as local from './local.js';
local.init();
const $ = (s) => document.querySelector(s);
const byId = (id) => COMM.find((c) => c.id === id);
let alerts = [], hiddenTypes = new Set(), area = '', selected = '';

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
  fc.onTheme();
}
$('#btnTheme').onclick = () => { theme = THEMES[(THEMES.indexOf(theme) + 1) % 3]; localStorage.setItem('ma-theme', theme); applyTheme(); };
mq.addEventListener('change', () => theme === 'auto' && applyTheme());

// ---------- Pestañas ----------
function showTab(t) {
  document.querySelectorAll('.tab').forEach((e) => e.classList.toggle('active', e.id === 'tab-' + t));
  document.querySelectorAll('.tabs button').forEach((b) => b.classList.toggle('on', b.dataset.tab === t));
  if (t === 'prevision') fc.onShow(isLight);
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

// Alertas en el mapa (misma logica que map/MapAlert.kt: AlertGrouping + MarineAlerts.resolve)
const pins = L.layerGroup().addTo(map);
const sevCls = ['', '', 'o', 'r'];
const SPLIT_ZOOM = 7; // igual que Android: por debajo, una píldora por comunidad
const isMarine = (a) => ['WAVES', 'COASTAL'].includes(normType(a.type));
const typeLabel = (a) => (TYPES[a.type] ? TYPES[a.type][0] : a.type);
const visible = () => alerts.filter((a) => !hiddenTypes.has(normType(a.type)));
// Alertas marinas siempre en el mar: sin punto -> puntos de CoastalFallback de su comunidad; interior -> se descartan.
const marinePoints = (a) => (a.lat != null && a.lon != null ? [[a.lat, a.lon]] : COASTAL_FALLBACK[a.comm.id] || []);
const posOf = (a) => (isMarine(a) ? marinePoints(a)[0] || [a.comm.lat, a.comm.lon] : [a.comm.lat, a.comm.lon]);
function popupHtml(a) {
  return `<b>${glyph(normType(a.type), 14)} ${typeLabel(a)}</b> <span class="sev ${sevCls[a.sev]}">${SEV[a.sev]}</span><br>${a.comm.name}: ${a.summary}<br><span class="muted">${a.source === 'OFFICIAL' ? 'Aviso oficial AEMET' : 'Previsión'}</span><div class="actions"><button class="btn ghost" data-avisos="${a.comm.id}">Ver avisos</button></div>`;
}
function drawPins() {
  pins.clearLayers();
  const vis = visible();
  const loose = map.getZoom() >= SPLIT_ZOOM || selected;
  const add = (lat, lon, html, w, h, a, z) => L.marker([lat, lon], { icon: L.divIcon({ className: '', iconSize: [w, h], iconAnchor: [w / 2, h / 2], html }), zIndexOffset: z })
    .addTo(pins).bindPopup(popupHtml(a));
  vis.filter(isMarine).sort((x, y) => x.sev - y.sev).forEach((a) => marinePoints(a).forEach(([la, lo]) =>
    add(la, lo, `<div class="ma-pin ma-sea ${sevCls[a.sev]}" title="${typeLabel(a)}">${glyph(normType(a.type), 20)}</div>`, 30, 30, a, a.sev * 100)));
  // Tierra: por comunidad, sin duplicados (tipo normalizado + punto), severidad desc y orden de leyenda
  const groups = new Map();
  // Con una comunidad elegida se ven sus provincias en lugar de su pin unico (el mapa general no se satura).
  const provVis = selected ? provAlerts.filter((a) => a.comm.id === selected && !hiddenTypes.has(normType(a.type))) : [];
  vis.filter((a) => !isMarine(a) && !(provVis.length && a.comm.id === selected)).forEach((a) => groups.set(a.comm.id, [...(groups.get(a.comm.id) || []), a]));
  provVis.forEach((a) => groups.set('P:' + a.prov.id, [...(groups.get('P:' + a.prov.id) || []), a]));
  const ordered = [...groups.values()].map((items) => {
    const seen = new Set();
    return items.filter((a) => { const k = normType(a.type) + '|' + a.lat + '|' + a.lon; if (seen.has(k)) return false; seen.add(k); return true; })
      .sort((x, y) => y.sev - x.sev || iconOrder(x.type) - iconOrder(y.type));
  }).sort((x, y) => x[0].sev - y[0].sev || x.length - y.length); // lo grave se dibuja encima
  ordered.forEach((items) => {
    const c = items[0].prov || items[0].comm;
    if (loose) {
      items.forEach((a, i) => {
        const off = (i - (items.length - 1) / 2) * 34; // fila horizontal como en Android
        const m = add(c.lat, c.lon, `<div class="ma-pin ${sevCls[a.sev]}" title="${typeLabel(a)}">${glyph(normType(a.type), 20)}</div>`, 30, 30, a, a.sev * 100);
        m.getElement()?.style.setProperty('margin-left', off + 'px');
      });
    } else {
      const top = items[0], shown = items.slice(0, 3), extra = items.length - shown.length;
      const w = 8 + shown.length * 22 + (extra > 0 ? 22 : 0);
      const html = `<div class="ma-pill ${sevCls[top.sev]}" style="width:${w}px">${shown.map((x) => glyph(normType(x.type), 20)).join('')}${extra > 0 ? `<b>+${extra}</b>` : ''}</div>`;
      add(c.lat, c.lon, html, w, 28, top, top.sev * 100);
    }
  });
}
map.on('zoomend', () => alerts.length && drawPins());
map.on('popupopen', (e) => {
  const b = e.popup.getElement().querySelector('[data-avisos]');
  if (b) b.onclick = () => { map.closePopup(); setArea(b.dataset.avisos); showTab('alertas'); };
});
$('#chkAlerts').onchange = (e) => (e.target.checked ? pins.addTo(map) : map.removeLayer(pins));

// Radar RainViewer
let frames = [], radarLayers = [], radarIdx = 0, timer = null;
const radarGroup = L.layerGroup().addTo(map);
let radarHost = '';
// Las capas se crean bajo demanda (la actual y la siguiente): pedir las 13 a la vez provoca 429 de RainViewer y huecos en el radar.
function radarLayer(i) {
  if (!frames[i]) return null;
  if (!radarLayers[i]) {
    const l = L.tileLayer(`${radarHost}${frames[i].path}/256/{z}/{x}/{y}/2/1_1.png`, { opacity: 0, maxNativeZoom: 7, maxZoom: 12, zIndex: 300, keepBuffer: 2 });
    l.on('tileerror', (ev) => { // reintenta el tile (429 / red) hasta 3 veces con espera creciente
      const t = ev.tile; t._try = (t._try || 0) + 1;
      if (t._try <= 3) setTimeout(() => { const u = t.src.split('?')[0]; t.src = u + '?r=' + t._try; }, 800 * t._try);
    });
    l.on('load', () => { l._loaded = true; });
    l.addTo(radarGroup); radarLayers[i] = l;
  }
  return radarLayers[i];
}
let radarRetry = null;
// El índice de RainViewer se refresca cada 5 min (los fotogramas antiguos caducan en su servidor) y se reintenta si falla.
async function loadRadar() {
  clearTimeout(radarRetry);
  try {
    const r0 = await fetch('https://api.rainviewer.com/public/weather-maps.json', { cache: 'no-store' });
    if (!r0.ok) throw new Error(r0.status);
    const j = await r0.json();
    const past = j.radar && j.radar.past;
    if (!past || !past.length) throw new Error('sin fotogramas');
    const sameIndex = frames.length && frames[frames.length - 1].path === past[past.length - 1].path;
    if (!sameIndex) {
      const wasLast = !frames.length || radarIdx >= frames.length - 1;
      radarGroup.clearLayers(); radarLayers = [];
      frames = past; radarHost = j.host;
      const r = $('#radarRange'); r.max = frames.length - 1;
      showFrame(wasLast ? frames.length - 1 : Math.min(radarIdx, frames.length - 1));
    }
    if (document.getElementById('mapStatus').textContent === 'Radar no disponible, reintentando…') status('');
    radarRetry = setTimeout(loadRadar, 5 * 60_000);
  } catch {
    if (!frames.length) status('Radar no disponible, reintentando…');
    radarRetry = setTimeout(loadRadar, 30_000);
  }
}
document.addEventListener('visibilitychange', () => { if (!document.hidden) loadRadar(); });
function showFrame(i) {
  radarIdx = i;
  radarLayer(i);
  radarLayers.forEach((l, k) => l && l.setOpacity(k === i ? 0.7 : 0));
  setTimeout(() => radarLayer((i + 1) % frames.length), 600); // precarga escalonada de la siguiente
  $('#radarRange').value = i;
  $('#radarTime').textContent = new Date(frames[i].time * 1000).toLocaleTimeString('es-ES', { hour: '2-digit', minute: '2-digit' });
}
$('#radarRange').oninput = (e) => { stop(); showFrame(+e.target.value); };
function stop() { clearInterval(timer); timer = null; $('#playBtn').textContent = '▶'; }
$('#playBtn').onclick = () => {
  if (timer) return stop();
  $('#playBtn').textContent = '⏸';
  let waited = 0;
  timer = setInterval(() => {
    const nx = (radarIdx + 1) % frames.length, l = radarLayer(nx);
    if (l && !l._loaded && waited < 2) { waited++; return; } // espera a que carguen sus teselas (evita destellos en blanco)
    waited = 0; showFrame(nx);
  }, 1120);
};
$('#chkRadar').onchange = (e) => {
  $('#radarBar').style.display = e.target.checked ? '' : 'none';
  if (e.target.checked) radarGroup.addTo(map); else { stop(); map.removeLayer(radarGroup); }
};
function status(t) { const s = $('#mapStatus'); s.textContent = t; s.classList.toggle('show', !!t); }

// ---------- Datos (Open-Meteo + MeteoAlarm; ver feeds.js / rules.js: port de la capa data/ de Android) ----------
let provAlerts = [], provList = [];
const flatten = (by) => COMM.flatMap((c) => (by[c.id] || []).map((a) => ({ ...a, comm: c })));
const CACHE_KEY = 'ma-alerts2', TTL = 20 * 60_000;
let officialOk = false, loaded = false, retryTimer = null;
async function loadAlerts() {
  clearTimeout(retryTimer);
  localStorage.removeItem('ma-alerts'); // formato antiguo (reglas simplificadas)
  let cache = null;
  try { cache = JSON.parse(localStorage.getItem(CACHE_KEY)); } catch {}
  if (cache && cache.v !== 3) cache = null;
  // Caché fresca (20 min): no se vuelve a pedir, para no agotar el límite gratuito de Open-Meteo.
  if (cache && (Date.now() - cache.t < TTL * budget.ttlFactor() || budget.exhausted())) { show(cache); status(''); return; }
  status('Cargando alertas…');
  try {
    const r = await fetchAll();
    const snap = { v: 3, t: Date.now(), by: r.byCommunity, official: r.official, prov: r.byProvince, provList: r.provinces };
    try { localStorage.setItem(CACHE_KEY, JSON.stringify(snap)); } catch {}
    show(snap); status('');
  } catch (e) {
    const limit = e && e.http === 429;
    if (cache) { show(cache); status(limit ? 'Servidor de datos saturado: se muestran los últimos avisos guardados' : navigator.onLine ? 'No se pudo actualizar: se muestran los últimos avisos guardados' : 'Sin conexión: avisos guardados'); }
    else { status(limit ? 'Servidor de datos saturado (límite de peticiones). Reintentando en 1 min…' : navigator.onLine ? 'No se pudieron cargar las alertas. Reintentando…' : 'Sin conexión'); renderList(); }
    retryTimer = setTimeout(loadAlerts, limit ? 60_000 : 30_000);
  }
}
function show(snap) {
  provList = snap.provList || [];
  provAlerts = Object.entries(snap.prov || {}).flatMap(([id, l]) => { const p = provList.find((x) => x.id === id); return p ? l.map((a) => ({ ...a, comm: byId(p.community), prov: p })) : []; });
  alerts = flatten(snap.by); officialOk = !!snap.official; loaded = true; drawPins(); renderChips(); renderList(); }

// ---------- Lista ----------
const fmtT = (t) => new Date(t).toLocaleString('es-ES', { weekday: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
let typesOpen = false;
function renderChips() {
  const types = [...new Set(alerts.map((a) => normType(a.type)))].sort((x, y) => iconOrder(x) - iconOrder(y));
  const cnt = (t) => alerts.filter((a) => normType(a.type) === t).length;
  const nh = types.filter((t) => hiddenTypes.has(t)).length;
  $('#chips').innerHTML = `<button class="types-btn ${nh ? 'on' : ''}" id="typesBtn" aria-expanded="${typesOpen}">☰ Tipos${nh ? ` <span class="tb">${nh}</span>` : ''}</button>` +
    (typesOpen ? `<div class="types-panel">${types.map((t) => `<button class="chip ${hiddenTypes.has(t) ? '' : 'on'}" data-t="${t}">${glyph(t, 15)} ${iconLabel(t)} <small>${cnt(t)}</small></button>`).join('')}${nh ? '<button class="chip" data-all="1">Mostrar todos</button>' : ''}</div>` : '');
  $('#typesBtn').onclick = () => { typesOpen = !typesOpen; renderChips(); };
  $('#chips').querySelectorAll('.chip').forEach((b) => (b.onclick = () => {
    if (b.dataset.all) hiddenTypes.clear(); else { const t = b.dataset.t; hiddenTypes.has(t) ? hiddenTypes.delete(t) : hiddenTypes.add(t); }
    renderChips(); renderList(); drawPins();
  }));
}
const norm = (s) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
// Desglose por provincia de la comunidad consultada. Devuelve el HTML y los tipos que cubre (la lista general no los repite).
function provInfo(rows) {
  const ids = new Set(rows.map((a) => a.comm.id));
  const cid = area ? area.split('/')[0] : ids.size === 1 ? [...ids][0] : '';
  const ps = cid ? provList.filter((p) => p.community === cid && (!area.includes('/') || p.id === area)) : [];
  if (!ps.length) return { html: '', covered: new Set() };
  const items = ps.map((p) => ({ p, l: provAlerts.filter((a) => a.prov.id === p.id && !hiddenTypes.has(normType(a.type))).sort((x, y) => y.sev - x.sev) }))
    .sort((a, b) => (b.l[0] ? b.l[0].sev : 0) - (a.l[0] ? a.l[0].sev : 0) || a.p.name.localeCompare(b.p.name, 'es'));
  const withA = items.filter((i) => i.l.length), without = items.filter((i) => !i.l.length);
  const covered = new Set(withA.flatMap((i) => i.l.map((a) => a.type)));
  const advice = [...new Set([...covered].flatMap((t) => ADVICE[t] || []))];
  const html = `<details class="card prov" open><summary>Por provincia · ${withA.length ? `${withA.length} de ${items.length} con avisos` : 'sin avisos en ninguna'}</summary>${withA.map(({ p, l }) =>
    `<div class="prov-row"><b>${p.name}</b>${l.map((a) => `<div class="prov-al">${glyph(normType(a.type), 18)} <span>${typeLabel(a)} <span class="sev ${sevCls[a.sev]}">${SEV[a.sev]}</span><span class="src">${a.source === 'OFFICIAL' ? 'Oficial AEMET' : 'Previsión'}</span><div class="muted">${fmtT(a.start)} – ${fmtT(a.end)}${a.zones && a.zones.length ? ' · ' + a.zones.join(', ') : ''}</div></span></div>`).join('')}</div>`).join('')}${without.length ? `<div class="muted prov-row">Sin avisos: ${without.map((i) => i.p.name).join(', ')}</div>` : ''}${advice.length ? `<div class="prov-row"><b>Qué hacer</b><ul>${advice.map((x) => `<li>${x}</li>`).join('')}</ul></div>` : ''}</details>`;
  return { html, covered };
}
// Varios avisos de oleaje de una comunidad (una por zona costera y tramo) se listan como UNO (como AlertText.collapseWaves); el mapa conserva cada punto.
function collapseWaves(list) {
  const by = new Map();
  for (const a of list) if (a.type === 'WAVES') by.set(a.comm.id, [...(by.get(a.comm.id) || []), a]);
  const done = new Set();
  return list.flatMap((a) => {
    if (a.type !== 'WAVES') return [a];
    const w = by.get(a.comm.id);
    if (w.length <= 1) return [a];
    if (done.has(a.comm.id)) return [];
    done.add(a.comm.id);
    const top = Math.max(...w.map((x) => x.sev)), first = w.find((x) => x.sev === top);
    const start = w.map((x) => x.start).sort()[0], end = w.map((x) => x.end).sort().slice(-1)[0];
    const zones = [...new Set(w.flatMap((x) => x.zones || []))].sort();
    const official = w.some((x) => x.source === 'OFFICIAL');
    const color = ['', 'amarillo', 'naranja', 'rojo'][first.sev];
    const where = zones.length === 0 ? '' : zones.length === 1 ? ` en ${zones[0]}` : zones.length === 2 ? ` en ${zones[0]} y ${zones[1]}`
      : ` en ${zones[0]}, ${zones[1]} y ${zones.length - 2} ${zones.length === 3 ? 'zona más' : 'zonas más'}`;
    const summary = official ? `${TITLE.WAVES}: aviso ${color} de AEMET${where}, ${range(start, end)}`.replace(/[ ,]+$/, '') : first.summary;
    return [{ ...first, _src: first, start, end, zones, summary, source: official ? 'OFFICIAL' : first.source, lat: null, lon: null }];
  });
}
function renderList() {
  // Filtro de zona (como el selector de Android): comunidad o provincia. Con una provincia solo se ve su desglose.
  const list = area.includes('/') ? [] : collapseWaves(visible()).filter((a) => !area || a.comm.id === area);
  // Orden de AlertsLogic.rows: comunidades por gravedad, nº de avisos y nombre; dentro, severidad y hora de inicio
  const by = new Map(); list.forEach((a) => by.set(a.comm.id, [...(by.get(a.comm.id) || []), a]));
  const rows = [...by.values()].map((l) => l.sort((x, y) => y.sev - x.sev || (x.start < y.start ? -1 : x.start > y.start ? 1 : 0)))
    .sort((x, y) => y[0].sev - x[0].sev || y.length - x.length || x[0].comm.name.localeCompare(y[0].comm.name, 'es')).flat();
  const n = alerts.length;
  const bd = $('#badge'); bd.hidden = !n; bd.textContent = n;
  $('#sum').textContent = n ? `${list.length} de ${n} avisos (previsión 48 h${officialOk ? ' + avisos oficiales AEMET' : '; avisos oficiales no disponibles ahora'})` : loaded ? 'Sin avisos activos 🌤️' : 'Cargando…';
  const pv = provInfo(rows), shownRows = rows.filter((a) => !pv.covered.has(a.type));
  $('#list').innerHTML = pv.html + (shownRows.length ? shownRows.map((a) => `<div class="card alert ${sevCls[a.sev]}"><div class="ico ${sevCls[a.sev]}">${glyph(normType(a.type), 22)}</div><div class="body">
    <h3>${typeLabel(a)}<span class="sev ${sevCls[a.sev]}">${SEV[a.sev]}</span><span class="src">${a.source === 'OFFICIAL' ? 'Oficial AEMET' : 'Previsión'}</span></h3><div>${a.comm.name} · ${a.summary}</div>
    ${a.roadNote ? `<div class="muted">${a.roadNote}</div>` : ''}<div class="muted">${fmtT(a.start)} – ${fmtT(a.end)}</div>
    <details><summary>Qué hacer</summary><ul>${(ADVICE[a.type] || []).map((x) => `<li>${x}</li>`).join('')}</ul></details>
    <div class="actions"><button class="btn" data-map="${alerts.indexOf(a._src || a)}">Ver en mapa</button><button class="btn ghost" data-com="${a.comm.id}">Ver avisos</button></div></div></div>`).join('')
    : (pv.html ? '' : '<p class="muted">No hay alertas con estos filtros. 🌤️</p>'));
  $('#list').querySelectorAll('[data-map]').forEach((b) => (b.onclick = () => {
    const a = alerts[+b.dataset.map], [la, lo] = posOf(a); showTab('mapa'); selected = a.comm.id; sel.value = a.comm.id; ccaaLayer && ccaaLayer.setStyle(ccaaStyle); drawPins();
    setTimeout(() => map.flyTo([la, lo], 8), 100);
    pins.eachLayer((m) => { const p = m.getLatLng(); if (Math.abs(p.lat - la) < 1e-6 && Math.abs(p.lng - lo) < 1e-6) setTimeout(() => m.openPopup(), 900); });
  }));
  $('#list').querySelectorAll('[data-com]').forEach((b) => (b.onclick = () => setArea(b.dataset.com)));
}
// ---------- Selector de zona (comunidad / provincia), igual que el de Android: pastilla + hoja con buscador y nivel por zona ----------
const areaName = () => (!area ? 'Toda España' : area.includes('/') ? area.split('/')[1] + ' · ' + byId(area.split('/')[0]).name : byId(area).name);
function areaSev(id) {
  const l = id.includes('/') ? provAlerts.filter((a) => a.prov.id === id) : visible().filter((a) => a.comm.id === id);
  return Math.max(0, ...l.map((a) => a.sev));
}
function setArea(id) { area = id || ''; renderArea(); renderList(); }
function renderArea() {
  $('#areaBtn').innerHTML = `<span class="pl">📍</span><span class="al">${areaName()}</span><span class="ar">▾</span>`;
}
function openArea() {
  const sh = $('#areaSheet');
  sh.hidden = false;
  const dot = (sv) => `<i class="dot ${sv ? sevCls[sv] : 'none'}"></i>`;
  const draw = (q) => {
    const nq = norm(q || '');
    const rows = [];
    if (!nq) rows.push(`<button class="ar-row ${!area ? 'sel' : ''}" data-a="">${'<i class="dot none"></i>'}<b>Toda España</b></button>`);
    for (const c of [...COMM].sort((x, y) => x.name.localeCompare(y.name, 'es'))) {
      const ps = provList.filter((p) => p.community === c.id).sort((x, y) => x.name.localeCompare(y.name, 'es'));
      const cm = norm(c.name).includes(nq), pm = ps.filter((p) => norm(p.name).includes(nq));
      if (nq && !cm && !pm.length) continue;
      rows.push(`<button class="ar-row ${area === c.id ? 'sel' : ''}" data-a="${c.id}">${dot(areaSev(c.id))}<b>${c.name}</b></button>`);
      (nq && !cm ? pm : ps).forEach((p) => rows.push(`<button class="ar-row sub ${area === p.id ? 'sel' : ''}" data-a="${p.id}">${dot(areaSev(p.id))}<span>${p.name}</span></button>`));
    }
    $('#arList').innerHTML = rows.join('') || '<p class="muted">Sin resultados</p>';
    $('#arList').querySelectorAll('[data-a]').forEach((b) => (b.onclick = () => { setArea(b.dataset.a); close(); }));
  };
  const close = () => { sh.hidden = true; sh.innerHTML = ''; };
  sh.innerHTML = '<div class="ar-back"></div><div class="ar-card" role="dialog" aria-label="Zona"><input id="arQ" type="search" placeholder="Buscar comunidad o provincia…" aria-label="Buscar"><div id="arList"></div></div>';
  sh.querySelector('.ar-back').onclick = close;
  $('#arQ').oninput = (e) => draw(e.target.value.trim());
  draw('');
}
$('#areaBtn').onclick = openArea;
renderArea();

// ---------- Instalación y SW ----------
let deferred = null;
addEventListener('beforeinstallprompt', (e) => { e.preventDefault(); deferred = e; $('#installBtn').hidden = false; });
$('#installBtn').onclick = async () => { if (deferred) { deferred.prompt(); deferred = null; $('#installBtn').hidden = true; } };
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});

applyTheme();
loadRadar();
loadAlerts();
setInterval(loadAlerts, 30 * 60 * 1000);
