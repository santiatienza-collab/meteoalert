// Iconos de alerta: port de app/.../map/GlyphPainter.kt (mismo dibujo y grosor 0,22 del radio, coordenadas -1..1).
const f = (n) => +n.toFixed(3);
const cloud = (ox, oy, s) => {
  const X = (u) => f(ox + u * s), Y = (v) => f(oy + v * s);
  return `M${X(-0.5)},${Y(0.35)}L${X(0.55)},${Y(0.35)}C${X(1)},${Y(0.35)} ${X(1)},${Y(-0.2)} ${X(0.58)},${Y(-0.2)}` +
    `C${X(0.55)},${Y(-0.75)} ${X(-0.1)},${Y(-0.85)} ${X(-0.2)},${Y(-0.35)}C${X(-0.75)},${Y(-0.45)} ${X(-0.95)},${Y(0.35)} ${X(-0.5)},${Y(0.35)}Z`;
};
const wave = (yy, x0 = -0.9, x1 = 0.9) => {
  const w = (x1 - x0) / 4, q = (a, b, c, d) => `Q${f(a)},${f(b)} ${f(c)},${f(d)}`;
  return `M${x0},${yy}` + q(x0 + w * 0.5, yy - 0.38, x0 + w, yy) + q(x0 + w * 1.5, yy + 0.38, x0 + 2 * w, yy) +
    q(x0 + w * 2.5, yy - 0.38, x0 + 3 * w, yy) + q(x0 + w * 3.5, yy + 0.38, x0 + 4 * w, yy);
};
const seg = (a, b, c, d) => `M${a},${b}L${c},${d}`;
const L = (d) => `<path d="${d}" fill="none" stroke="currentColor" stroke-width=".22" stroke-linecap="round" stroke-linejoin="round"/>`;
const F = (d) => `<path d="${d}" fill="currentColor"/>`;
const dot = (x, y, r) => `<circle cx="${x}" cy="${y}" r="${r}" fill="currentColor"/>`;

const snow = () => {
  let d = '';
  for (let i = 0; i < 3; i++) { const a = ((i * 60 + 90) * Math.PI) / 180, dx = Math.cos(a) * 0.95, dy = Math.sin(a) * 0.95; d += seg(f(-dx), f(-dy), f(dx), f(dy)); }
  for (let i = 0; i < 6; i++) {
    const a = ((i * 60 + 90) * Math.PI) / 180, bx = Math.cos(a) * 0.62, by = Math.sin(a) * 0.62;
    for (const s of [-1, 1]) { const b = a + (s * 55 * Math.PI) / 180; d += seg(f(bx), f(by), f(bx + Math.cos(b) * 0.25), f(by + Math.sin(b) * 0.25)); }
  }
  return L(d);
};
const sun = () => {
  let d = '';
  for (let i = 0; i < 8; i++) { const a = (i * 45 * Math.PI) / 180; d += seg(f(Math.cos(a) * 0.68), f(Math.sin(a) * 0.68), f(Math.cos(a) * 0.98), f(Math.sin(a) * 0.98)); }
  return `<circle cx="0" cy="0" r=".38" fill="none" stroke="currentColor" stroke-width=".22"/>` + L(d);
};

const G = {
  RAIN: () => L(cloud(0, -0.4, 0.95)) + L([-1, 0, 1].map((i) => seg(f(i * 0.5 + 0.1), 0.55, f(i * 0.5 - 0.1), 0.95)).join('')),
  STORM: () => L(cloud(0, -0.45, 0.95)) + F('M0.12,0.2L-0.3,0.7L0,0.7L-0.14,1.05L0.34,0.5L0.04,0.5Z'),
  WIND: () => L('M-0.95,-0.5L0.2,-0.5C0.95,-0.5 0.95,-1 0.4,-0.9') + L('M-0.95,0L0.6,0C1.1,0 1,0.65 0.5,0.5') + L(seg(-0.95, 0.55, -0.1, 0.55)),
  FOG: () => L(cloud(0, -0.5, 0.8)) + L(seg(-0.85, 0.35, 0.85, 0.35) + seg(-0.55, 0.8, 0.85, 0.8)),
  WAVES: () => L(wave(-0.35)) + L(wave(0.4)),
  COASTAL: () => L(wave(-0.4)) + L('M-0.9,0.95L-0.9,0.55Q0,0.15 0.9,0.55L0.9,0.95Z'),
  FLOOD: () => L('M-0.75,-0.1L0,-0.85L0.75,-0.1') + L(seg(-0.5, -0.1, -0.5, 0.25) + seg(0.5, -0.1, 0.5, 0.25)) + L(wave(0.7)),
  SNOW_COLD: snow,
  FROST: () => `<rect x="-.2" y="-.95" width=".4" height="1.3" rx=".2" fill="none" stroke="currentColor" stroke-width=".22"/>` + dot(0, 0.6, 0.4) +
    L(seg(0, -0.1, 0, 0.5) + seg(0.5, -0.7, 0.85, -0.7) + seg(0.5, -0.3, 0.85, -0.3) + seg(0.5, 0.1, 0.85, 0.1)),
  HEAT: sun,
  DUST: () => L('M-0.45,0A0.45,0.45 0 0 1 0.45,0') + L(seg(-0.95, 0, 0.95, 0) + seg(0, -0.65, 0, -0.95) + seg(-0.46, -0.46, -0.68, -0.68) + seg(0.46, -0.46, 0.68, -0.68)) +
    dot(-0.6, 0.4, 0.14) + dot(0, 0.5, 0.16) + dot(0.58, 0.36, 0.13) + dot(-0.28, 0.88, 0.11) + dot(0.4, 0.85, 0.12),
  UV: () => `<text x="0" y=".48" text-anchor="middle" font-size="1.35" font-weight="700" fill="currentColor" font-family="Jost,sans-serif">UV</text>`,
  AIR: () => `<rect x="-.6" y="-.1" width="1.2" height=".85" rx=".3" fill="none" stroke="currentColor" stroke-width=".22"/>` +
    L(seg(-0.6, 0.15, -0.95, -0.05) + seg(0.6, 0.15, 0.95, -0.05) + seg(-0.3, 0.22, 0.3, 0.22) + seg(-0.3, 0.45, 0.3, 0.45)) + dot(-0.55, -0.55, 0.15) + dot(0, -0.82, 0.13) + dot(0.55, -0.5, 0.16),
  FIRE: () => F('M0.05,-1C0.15,-0.55 0.85,-0.25 0.7,0.35C0.6,0.85 -0.6,0.9 -0.7,0.3C-0.75,-0.1 -0.45,-0.3 -0.3,-0.55C-0.2,-0.25 -0.1,-0.2 0,-0.25C-0.2,-0.6 -0.05,-0.85 0.05,-1Z'),
  AVALANCHE: () => L('M-0.98,0.8L-0.2,-0.75L0.25,0.1L0.5,-0.3L0.98,0.8Z') + L(seg(-0.5, -0.15, -0.2, 0.05) + seg(-0.2, 0.05, 0.1, -0.15)),
};

// ---- Iconos del tiempo (pestaña Previsión) ----
const moonAt = (cx, cy, r) => { const P = (u, v) => `${f(cx + u * r)},${f(cy + v * r)}`; return `M${P(0.3, -0.85)}A${f(0.9 * r)},${f(0.9 * r)} 0 1 0 ${P(0.85, 0.35)}A${f(0.7 * r)},${f(0.7 * r)} 0 0 1 ${P(0.3, -0.85)}Z`; };
const sunAt = (cx, cy, r, angles) => {
  let d = '';
  for (const a0 of angles) { const a = (a0 * Math.PI) / 180; d += seg(f(cx + Math.cos(a) * r * 1.6), f(cy + Math.sin(a) * r * 1.6), f(cx + Math.cos(a) * r * 2.4), f(cy + Math.sin(a) * r * 2.4)); }
  return `<circle cx="${cx}" cy="${cy}" r="${r}" fill="none" stroke="currentColor" stroke-width=".22"/>` + L(d);
};
const drops = (xs, y0 = 0.55, y1 = 0.95) => L(xs.map((x) => seg(f(x + 0.1), y0, f(x - 0.1), y1)).join(''));
Object.assign(G, {
  W_CLEAR: sun,
  W_MOON: () => L(moonAt(0, 0, 1)),
  W_PARTLY: () => sunAt(-0.45, -0.5, 0.26, [180, 225, 270, 315, 135]) + L(cloud(0.2, 0.3, 0.8)),
  W_PARTLY_NIGHT: () => L(moonAt(-0.4, -0.45, 0.6)) + L(cloud(0.2, 0.3, 0.8)),
  W_CLOUDY: () => L(cloud(0, 0.05, 1.05)),
  W_OVERCAST: () => L(cloud(0.3, -0.3, 0.7)) + L(cloud(-0.1, 0.2, 0.9)),
  W_DRIZZLE: () => L(cloud(0, -0.4, 0.95)) + drops([-0.35, 0.35], 0.6, 0.85),
  W_RAIN: () => G.RAIN(),
  W_SHOWER: () => sunAt(-0.55, -0.6, 0.22, [180, 225, 270, 315]) + L(cloud(0.15, -0.2, 0.8)) + drops([-0.3, 0.2, 0.7], 0.6, 0.98),
  W_STORM: () => G.STORM(),
  W_SNOW: () => L(cloud(0, -0.4, 0.95)) + dot(-0.5, 0.7, 0.12) + dot(0, 0.9, 0.12) + dot(0.5, 0.7, 0.12) + dot(-0.25, 0.45, 0.1) + dot(0.25, 0.45, 0.1),
  W_SLEET: () => L(cloud(0, -0.4, 0.95)) + drops([-0.5, 0.1], 0.55, 0.95) + dot(0.6, 0.75, 0.13),
  W_FOG: () => G.FOG(),
});

/** SVG inline del icono [key] a [px] píxeles, color = currentColor. */
export function glyph(key, px = 22) {
  const g = (G[key] || (() => `<text x="0" y=".6" text-anchor="middle" font-size="1.7" font-weight="700" fill="currentColor">!</text>`))();
  return `<svg class="gl" width="${px}" height="${px}" viewBox="-1 -1 2 2" overflow="visible" aria-hidden="true">${g}</svg>`;
}
