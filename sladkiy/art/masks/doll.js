// Кукла для примерки масок: та же сетка лица, но нарисованная, а не чей-то снимок. Работает в браузере.
/* global geo */
const { sin: S, cos: K, hypot: H } = Math;

/** Точки лица куклы в пикселях кадра: x, y вниз, z от зрителя. */
window.poseDoll = ({ x, y, scale, yaw = 0, pitch = 0, roll = 0, open = 0 }) => {
  const out = new Float32Array(468 * 3);
  const step = (a, b, v) => { const t = Math.max(0, Math.min(1, (v - a) / (b - a))); return t * t * (3 - 2 * t); };
  window.turnDoll = (p) => {
    let [a, b, c] = p;
    [a, c] = [a * K(yaw) + c * S(yaw), c * K(yaw) - a * S(yaw)];
    [b, c] = [b * K(pitch) - c * S(pitch), c * K(pitch) + b * S(pitch)];
    [a, b] = [a * K(roll) - b * S(roll), b * K(roll) + a * S(roll)];
    return [x + a * scale, y - b * scale, -c * scale];
  };
  for (let i = 0; i < 468; i++) {
    const p = [0, 1, 2].map((k) => geo.pos[i * 3 + k]);
    p[1] -= open * 3.4 * step(-4.2, -4.6, p[1]) * step(7.5, 2, Math.abs(p[0]));
    out.set(window.turnDoll(p), i * 3);
  }
  return out;
};

window.drawDoll = (ctx, points, { skin = [224, 172, 142], hair = '#3b2a2a', shirt = '#4a5a78' } = {}) => {
  const at = (i) => [points[i * 3], points[i * 3 + 1]];
  const scale = H(points[454 * 3] - points[234 * 3], points[454 * 3 + 1] - points[234 * 3 + 1], points[454 * 3 + 2] - points[234 * 3 + 2]) / 15.3;
  const chin = at(152);
  const top = at(10);
  const [ux, uy] = [(top[0] - chin[0]) / (17.7 * scale), (top[1] - chin[1]) / (17.7 * scale)];
  const oval = (cx, cy, rx, ry, color) => { ctx.fillStyle = color; ctx.beginPath(); ctx.ellipse(cx, cy, rx * scale, ry * scale, Math.atan2(uy, ux) + Math.PI / 2, 0, 7); ctx.fill(); };
  const mid = window.turnDoll([0, 2.6, -5]);
  // плечи, шея, волосы, уши
  ctx.fillStyle = shirt; ctx.beginPath(); ctx.ellipse(chin[0], chin[1] + 17 * scale, 19 * scale, 13 * scale, 0, 0, 7); ctx.fill();
  ctx.fillStyle = `rgb(${skin.map((v) => v * 0.72)})`; ctx.fillRect(chin[0] - 4.4 * scale, chin[1] - 5 * scale, 8.8 * scale, 13 * scale);
  oval(mid[0], mid[1], 8.6, 11.6, hair);
  [-1, 1].forEach((k) => { const e = window.turnDoll([8.1 * k, 0.8, -3.6]); oval(e[0], e[1], 1.3, 2.4, `rgb(${skin.map((v) => v * 0.8)})`); });
  const tris = [];
  for (let t = 0; t < geo.all.length; t += 3) {
    const p = [0, 1, 2].map((k) => [0, 1, 2].map((d) => points[geo.all[t + k] * 3 + d]));
    const [u, v] = [1, 2].map((k) => p[k].map((n, d) => n - p[0][d]));
    const n = [u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]];
    const l = H(...n) || 1;
    tris.push({ p, z: p[0][2] + p[1][2] + p[2][2], n: n.map((k) => k / l) });
  }
  const sign = Math.sign(tris.reduce((s, t) => s + t.n[2], 0));
  tris.filter((t) => t.n[2] * sign > 0).sort((a, b) => b.z - a.z).forEach(({ p, n }) => {
    const light = 0.62 + 0.42 * Math.max(0, (n[0] * -0.35 + n[1] * -0.55 + n[2] * -0.75) * -sign);
    ctx.fillStyle = ctx.strokeStyle = `rgb(${skin.map((v) => Math.min(255, v * light))})`;
    ctx.beginPath(); p.forEach((q) => ctx.lineTo(q[0], q[1])); ctx.closePath(); ctx.fill(); ctx.lineWidth = 0.8; ctx.lineJoin = 'round'; ctx.stroke();
  });
  const poly = (list, color) => { ctx.fillStyle = color; ctx.beginPath(); list.forEach((i) => ctx.lineTo(...at(i))); ctx.closePath(); ctx.fill(); };
  geo.eyes.forEach((eye) => {
    poly(eye, '#fdfbf8');
    ctx.save(); ctx.beginPath(); eye.forEach((i) => ctx.lineTo(...at(i))); ctx.clip();
    const [ex, ey] = [0, 1].map((k) => eye.reduce((s, i) => s + points[i * 3 + k], 0) / eye.length);
    [['#5b7f5a', 0.72], ['#15120f', 0.36]].forEach(([c, r]) => { ctx.fillStyle = c; ctx.beginPath(); ctx.arc(ex, ey, r * scale, 0, 7); ctx.fill(); });
    ctx.fillStyle = '#fff'; ctx.beginPath(); ctx.arc(ex - 0.2 * scale, ey - 0.25 * scale, 0.16 * scale, 0, 7); ctx.fill();
    ctx.restore();
    ctx.strokeStyle = '#4a302a'; ctx.lineWidth = 0.18 * scale; ctx.beginPath(); eye.slice(0, 9).forEach((i) => ctx.lineTo(...at(i))); ctx.stroke();
  });
  [[70, 63, 105, 66, 107], [300, 293, 334, 296, 336]].forEach((brow) => { ctx.strokeStyle = hair; ctx.lineWidth = 0.62 * scale; ctx.lineCap = 'round'; ctx.beginPath(); brow.forEach((i) => ctx.lineTo(...at(i))); ctx.stroke(); });
  poly(geo.lips, '#b9615c');
  poly(geo.mouth, '#4a1216');
};
