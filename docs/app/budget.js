// Presupuesto de peticiones a Open-Meteo (port de data/RequestBudget.kt). Limite gratuito ~600 localizaciones/min y ~10 000/dia por IP.
// Cada peticion cuesta tantas unidades como localizaciones lleva. Compartido por Alertas y Tiempo; persistido en localStorage.
const KEY = 'ma-budget', PER_MIN = 450, DAILY = 6000;
const today = () => Math.floor(Date.now() / 86400000);
let st = null;
function load() {
  if (st) return st;
  try { st = JSON.parse(localStorage.getItem(KEY)); } catch { st = null; }
  if (!st || st.day !== today()) st = { day: today(), used: 0, recent: [], pausedUntil: 0 };
  return st;
}
function save() { try { localStorage.setItem(KEY, JSON.stringify(st)); } catch { /* sin almacenamiento */ } }
function roll() {
  const s = load();
  if (s.day !== today()) { s.day = today(); s.used = 0; }
  s.recent = s.recent.filter((r) => Date.now() - r[0] < 60000);
  return s;
}
export const usedToday = () => roll().used;
export function ttlFactor() { const f = roll().used / DAILY; return f < 0.5 ? 1 : f < 0.8 ? 2 : 4; }
export const exhausted = () => { const s = roll(); return s.used >= DAILY || Date.now() < s.pausedUntil; };
/** Lanza un error tipo 429 si la peticion superaria el minuto/dia o hay pausa por 429 reciente. */
export function acquire(cost) {
  const s = roll();
  if (Date.now() < s.pausedUntil || s.used + cost > DAILY || s.recent.reduce((a, r) => a + r[1], 0) + cost > PER_MIN) {
    throw Object.assign(new Error('presupuesto'), { http: 429, budget: true });
  }
}
export function record(cost) { const s = roll(); s.used += cost; s.recent.push([Date.now(), cost]); save(); }
export function rateLimited() { const s = roll(); s.pausedUntil = Date.now() + 60000; save(); }
