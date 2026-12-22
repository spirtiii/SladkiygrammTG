// Раскраска масок. Работает в браузере: рисуем в сантиметрах лица, а точка сама ложится на развёртку сетки.
/* global geo */
const SIZE = 1024;
const { PI, sin, cos, max, min, abs, hypot } = Math;
const EYES = [
  [33, 246, 161, 160, 159, 158, 157, 173, 133, 155, 154, 153, 145, 144, 163, 7],
  [263, 466, 388, 387, 386, 385, 384, 398, 362, 382, 381, 380, 374, 373, 390, 249],
];
const LIPS = [61, 185, 40, 39, 37, 0, 267, 269, 270, 409, 291, 375, 321, 405, 314, 17, 84, 181, 91, 146];
let seed = 11;
const random = () => { seed = (seed * 16807) % 2147483647; return seed / 2147483647; };
const between = (a, b) => a + (b - a) * random();
const uvOf = (i) => [geo.uv[i * 2] * SIZE, geo.uv[i * 2 + 1] * SIZE];

/** Точка лица в сантиметрах → точка развёртки. */
function at(x, y) {
  let best;
  let far = Infinity;
  for (let t = 0; t < geo.tris.length; t += 3) {
    const [a, b, c] = [geo.tris[t], geo.tris[t + 1], geo.tris[t + 2]];
    const [ax, ay, bx, by, cx, cy] = [a, b, c].flatMap((i) => [geo.pos[i * 3], geo.pos[i * 3 + 1]]);
    const area = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy);
    if (abs(area) < 1e-6) continue;
    const u = ((by - cy) * (x - cx) + (cx - bx) * (y - cy)) / area;
    const v = ((cy - ay) * (x - cx) + (ax - cx) * (y - cy)) / area;
    const w = 1 - u - v;
    const out = max(0, -u, -v, -w);
    if (out > 1.5) continue;
    const z = u * geo.pos[a * 3 + 2] + v * geo.pos[b * 3 + 2] + w * geo.pos[c * 3 + 2];
    const score = out * 100 - z * 0.001;
    if (score < far) {
      far = score;
      const [p, q, r] = [uvOf(a), uvOf(b), uvOf(c)];
      best = [p[0] * u + q[0] * v + r[0] * w, p[1] * u + q[1] * v + r[1] * w];
    }
  }
  return best || [SIZE / 2 + x * 50, SIZE / 2 - y * 50];
}

function sheet() {
  const canvas = document.createElement('canvas');
  canvas.width = canvas.height = SIZE;
  const ctx = canvas.getContext('2d');
  const trace = (points, isMapped) => {
    ctx.beginPath();
    points.forEach((p) => ctx.lineTo(...(isMapped ? p : at(...p))));
    ctx.closePath();
  };
  const api = {
    canvas, ctx,
    all: (color, alpha = 1) => { ctx.globalAlpha = alpha; ctx.fillStyle = color; ctx.fillRect(0, 0, SIZE, SIZE); ctx.globalAlpha = 1; },
    poly: (points, color, { blur = 0, alpha = 1, mapped } = {}) => {
      ctx.save();
      if (blur) ctx.filter = `blur(${blur}px)`;
      ctx.globalAlpha = alpha;
      ctx.fillStyle = color;
      trace(points, mapped);
      ctx.fill();
      ctx.restore();
    },
    /** Овал в сантиметрах, wave — неровный край. */
    blob: (x, y, rx, ry, color, o = {}) => {
      const points = [];
      for (let i = 0; i < 40; i++) {
        const a = (i / 40) * 2 * PI;
        const k = 1 + (o.wave ? o.wave * sin(a * (o.waves || 7) + x * 3) : 0);
        const [px, py] = [cos(a) * rx * k, sin(a) * ry * k];
        const [c, s] = [cos(o.turn || 0), sin(o.turn || 0)];
        points.push([x + px * c - py * s, y + px * s + py * c]);
      }
      api.poly(points, color, o);
    },
    /** Полоса с острыми концами вдоль точек. */
    stripe: (points, width, color, o = {}) => {
      const path = [];
      const n = 24;
      const on = (t) => {
        const k = t * (points.length - 1);
        const i = min(points.length - 2, Math.floor(k));
        const [p0, p1, p2, p3] = [points[max(0, i - 1)], points[i], points[i + 1], points[min(points.length - 1, i + 2)]];
        const f = k - i;
        return [0, 1].map((d) => 0.5 * (2 * p1[d] + (p2[d] - p0[d]) * f + (2 * p0[d] - 5 * p1[d] + 4 * p2[d] - p3[d]) * f * f + (3 * p1[d] - p0[d] - 3 * p2[d] + p3[d]) * f ** 3));
      };
      [1, -1].forEach((side) => {
        for (let i = 0; i <= n; i++) {
          const t = side > 0 ? i / n : 1 - i / n;
          const [a, b] = [on(max(0, t - 0.01)), on(min(1, t + 0.01))];
          const d = hypot(b[0] - a[0], b[1] - a[1]) || 1;
          const w = (width / 2) * sin(PI * (o.blunt ? 0.12 + 0.76 * t : t)) ** 0.7 * side * (o.rough ? between(0.8, 1.2) : 1);
          const p = on(t);
          path.push([p[0] - ((b[1] - a[1]) / d) * w, p[1] + ((b[0] - a[0]) / d) * w]);
        }
      });
      api.poly(path, color, o);
    },
    both: (draw) => [1, -1].forEach((k) => draw(k)),
    /** Вырезать глаза и губы, чтобы человек моргал и говорил сам. */
    holes: ({ eyes = 1.18, lips = 0, soft = 6 } = {}) => {
      ctx.save();
      ctx.globalCompositeOperation = 'destination-out';
      const cut = (list, k) => {
        const points = list.map(uvOf);
        const [mx, my] = [0, 1].map((d) => points.reduce((s, p) => s + p[d], 0) / points.length);
        api.poly(points.map(([x, y]) => [mx + (x - mx) * k, my + (y - my) * k]), '#000', { blur: soft, mapped: true });
        api.poly(points.map(([x, y]) => [mx + (x - mx) * (k - 0.12), my + (y - my) * (k - 0.12)]), '#000', { mapped: true });
      };
      if (eyes) EYES.forEach((eye) => cut(eye, eyes));
      if (lips) cut(LIPS, lips);
      ctx.restore();
    },
    lips: (color, k = 1, o = {}) => {
      const points = LIPS.map(uvOf);
      const [mx, my] = [0, 1].map((d) => points.reduce((s, p) => s + p[d], 0) / points.length);
      api.poly(points.map(([x, y]) => [mx + (x - mx) * k, my + (y - my) * k]), color, { mapped: true, ...o });
    },
    /** Пятнышки шерсти: мелкие штрихи чуть темнее и светлее. */
    grain: (count, colors, long = 16, alpha = 0.18) => {
      ctx.save();
      ctx.lineCap = 'round';
      for (let i = 0; i < count; i++) {
        const [x, y] = [between(0, SIZE), between(0, SIZE)];
        const a = Math.atan2(y - SIZE * 0.5, x - SIZE * 0.5) + between(-0.3, 0.3);
        ctx.globalAlpha = alpha * random();
        ctx.strokeStyle = colors[i % colors.length];
        ctx.lineWidth = between(1.5, 4);
        ctx.beginPath();
        ctx.moveTo(x, y);
        ctx.lineTo(x + cos(a) * long, y + sin(a) * long);
        ctx.stroke();
      }
      ctx.restore();
    },
    /** Маленькая картинка в точке лица: draw(ctx) рисует в сантиметрах вокруг нуля, y вниз. */
    mark: (x, y, size, turn, draw, alpha = 1) => {
      const p = at(x, y);
      const q = at(x + 0.5, y);
      const k = hypot(q[0] - p[0], q[1] - p[1]) / 0.5;
      ctx.save();
      ctx.globalAlpha = alpha;
      ctx.translate(...p);
      ctx.rotate(turn);
      ctx.scale(k * size, k * size);
      draw(ctx);
      ctx.restore();
    },
  };
  return api;
}

const HEART = new Path2D('M0 .9C-1.1 .1-1-.8-.45-.8-.15-.8 0-.55 0-.4 0-.55 .15-.8 .45-.8 1-.8 1.1 .1 0 .9Z');
const STAR = new Path2D('M0-1L.27-.36 .95-.31 .43 .13 .59 .81 0 .44-.59 .81-.43 .13-.95-.31-.27-.36Z');
const GLINT = new Path2D('M0-1Q.1-.1 1 0 .1 .1 0 1-.1 .1-1 0-.1-.1 0-1Z');
const fill = (path, color) => (ctx) => { ctx.fillStyle = color; ctx.fill(path); };

/** Блёстки вокруг глаз. */
function glitter(s, count, colors, area, big = 0.16) {
  for (let i = 0; i < count; i++) {
    const [x, y] = area();
    s.mark(x, y, between(0.03, big) ** 1.15, between(0, PI), fill(i % 3 ? GLINT : STAR, colors[i % colors.length]), between(0.55, 1));
  }
}
const underEye = () => { const k = random() < 0.5 ? -1 : 1; const a = between(-0.4, 1.25); const r = between(2.0, 3.4); return [k * (3.2 + cos(a) * r * 0.95), 2.4 - sin(a) * r * 0.95]; };
const lids = () => { const k = random() < 0.5 ? -1 : 1; return [k * between(1.6, 5.6), between(3.5, 4.7)]; };

const PAINT = {
  crown(s) {
    s.both((k) => {
      s.blob(3.4 * k, 3.75, 2.3, 0.95, '#d99a1e', { blur: 18, alpha: 0.62 });
      s.stripe([[1.7 * k, 2.95], [3.4 * k, 3.65], [6.0 * k, 3.9]], 0.42, '#b8780f', { blur: 5, alpha: 0.7 });
      s.blob(4.9 * k, -0.6, 1.9, 1.2, '#ffcf6b', { blur: 26, alpha: 0.34, turn: 0.5 * k });
    });
    glitter(s, 240, ['#fff2b8', '#ffd45e', '#ffffff'], lids, 0.17);
    glitter(s, 110, ['#fff2b8', '#ffd45e'], underEye, 0.13);
    s.lips('#c4372e', 1.02, { alpha: 0.6, blur: 3 });
  },
  glasses(s) { s.both((k) => s.blob(3.3 * k, 1.35, 2.6, 2.0, '#1a0d18', { blur: 26, alpha: 0.3 })); s.blob(0, 2.2, 1.0, 0.5, '#1a0d18', { blur: 10, alpha: 0.3 }); },
  hearts(s) {
    s.both((k) => {
      s.blob(4.7 * k, -0.9, 2.1, 1.5, '#ff5c8a', { blur: 34, alpha: 0.5 });
      [[4.6, -0.6, 0.62, -0.2], [5.7, 0.2, 0.36, 0.2], [3.5, -1.25, 0.34, 0.25], [5.3, -1.7, 0.3, -0.3]].forEach(([x, y, size, turn]) => s.mark(x * k, y, size, turn * k, fill(HEART, '#f0245f'), 0.92));
    });
    s.lips('#e0184f', 1.03, { alpha: 0.72, blur: 2 });
  },
  clown(s) {
    s.all('#fbf7f4');
    s.both((k) => {
      s.blob(3.25 * k, 3.5, 2.15, 3.1, k > 0 ? '#2f9bff' : '#22b573', { blur: 3 });
      s.stripe([[3.2 * k, 7.6], [3.25 * k, 5.2], [3.2 * k, 2.8]], 0.7, '#1b1226', { blur: 1 });
      s.stripe([[3.2 * k, 2.2], [3.2 * k, 0.2], [3.25 * k, -1.6]], 0.7, '#1b1226', { blur: 1 });
      s.blob(5.2 * k, -2.2, 1.35, 1.35, '#ff5b78', { blur: 9, alpha: 0.85 });
      s.stripe([[1.6 * k, 7.1], [3.3 * k, 8.0], [5.1 * k, 6.9]], 0.5, '#1b1226', { blunt: true });
    });
    s.poly([[-5.2, -2.7], [-3.4, -3.9], [-1.4, -2.95], [0, -3.25], [1.4, -2.95], [3.4, -3.9], [5.2, -2.7], [4.2, -5.6], [2.2, -6.9], [0, -7.2], [-2.2, -6.9], [-4.2, -5.6]], '#1b1226');
    s.poly([[-4.8, -3.0], [-3.3, -4.05], [-1.4, -3.2], [0, -3.45], [1.4, -3.2], [3.3, -4.05], [4.8, -3.0], [3.9, -5.4], [2.0, -6.6], [0, -6.9], [-2.0, -6.6], [-3.9, -5.4]], '#e8112d');
    s.lips('#ff4a5e', 0.9, { blur: 5, alpha: 0.7 });
    s.holes({ eyes: 1.1, soft: 3 });
  },
  flowers(s) {
    s.both((k) => {
      s.blob(4.6 * k, -0.6, 2.2, 1.4, '#ff7d93', { blur: 34, alpha: 0.46 });
      s.blob(3.5 * k, 3.7, 2.2, 0.8, '#e88aa8', { blur: 18, alpha: 0.42 });
    });
    for (let i = 0; i < 80; i++) s.blob(between(-4.8, 4.8), between(-1.1, 1.1) + 0.2, between(0.05, 0.13), between(0.05, 0.12), '#96522f', { alpha: between(0.3, 0.62), blur: 1 });
    s.lips('#e2566f', 1.01, { alpha: 0.55, blur: 3 });
  },
  candy(s) {
    s.both((k) => { s.blob(4.6 * k, -0.7, 2.2, 1.5, '#ff6ea8', { blur: 32, alpha: 0.5 }); s.blob(3.5 * k, 3.7, 2.3, 0.85, '#b57bff', { blur: 18, alpha: 0.5 }); });
    const colors = ['#ff3f86', '#4cc9f0', '#ffd23f', '#7ae582', '#b57bff', '#ffffff'];
    for (let i = 0; i < 120; i++) {
      const [x, y] = i % 3 ? underEye() : [between(-1.2, 1.2), between(-0.8, 1.6)];
      const c = colors[i % 6];
      s.mark(x, y, 0.13, between(0, PI), (ctx) => {
        ctx.lineCap = 'round';
        ctx.strokeStyle = 'rgba(80,0,40,.35)'; ctx.lineWidth = 1.1; ctx.beginPath(); ctx.moveTo(-1.1, 0.25); ctx.lineTo(1.1, 0.25); ctx.stroke();
        ctx.strokeStyle = c; ctx.lineWidth = 0.95; ctx.beginPath(); ctx.moveTo(-1.1, 0); ctx.lineTo(1.1, 0); ctx.stroke();
        ctx.strokeStyle = 'rgba(255,255,255,.65)'; ctx.lineWidth = 0.25; ctx.beginPath(); ctx.moveTo(-0.9, -0.22); ctx.lineTo(0.6, -0.22); ctx.stroke();
      });
    }
    s.lips('#ff3f86', 1.02, { alpha: 0.7, blur: 2 });
  },
  stars(s) {
    s.both((k) => {
      s.poly([[1.4 * k, 3.1], [2.4 * k, 5.4], [5.4 * k, 6.0], [7.4 * k, 4.6], [7.0 * k, 1.6], [5.4 * k, 0.6], [5.6 * k, 2.6], [3.2 * k, 3.6]], '#3a1d7a', { blur: 22, alpha: 0.85 });
      s.blob(5.9 * k, 3.6, 1.3, 1.5, '#d0409a', { blur: 24, alpha: 0.6 });
      s.blob(3.3 * k, 4.7, 1.5, 0.7, '#2f6be0', { blur: 18, alpha: 0.6 });
    });
    glitter(s, 420, ['#ffffff', '#ffe08a', '#bfe3ff', '#ffc4ee'], () => { const k = random() < 0.5 ? -1 : 1; const a = between(-0.9, 2.3); const r = between(2.2, 3.9); return [k * (3.1 + cos(a) * r), 2.7 + sin(a) * r * 0.85]; }, 0.2);
    s.both((k) => [[5.6, 0.3, 0.5], [6.3, 5.4, 0.42], [2.6, 5.7, 0.36]].forEach(([x, y, r], i) => s.mark(x * k, y, r, i * 0.4, fill(STAR, '#ffd45e'))));
  },
  angel(s) {
    s.both((k) => {
      s.blob(3.5 * k, 3.75, 2.4, 0.95, '#ffe9b0', { blur: 18, alpha: 0.7 });
      s.blob(4.9 * k, -0.4, 1.9, 1.1, '#fff3cf', { blur: 24, alpha: 0.5, turn: 0.5 * k });
      s.blob(4.4 * k, -1.5, 1.9, 1.2, '#ff9fb2', { blur: 34, alpha: 0.4 });
      s.mark(4.4 * k, 0.7, 0.34, 0, fill(GLINT, '#ffffff'));
    });
    s.blob(0, 1.4, 0.35, 2.4, '#fff6dc', { blur: 12, alpha: 0.5 });
    glitter(s, 260, ['#ffffff', '#ffe9a8', '#fff7de'], () => (random() < 0.5 ? lids() : underEye()), 0.17);
    s.lips('#f29aa6', 1, { alpha: 0.5, blur: 3 });
  },
  santa(s) {
    s.both((k) => s.blob(4.5 * k, -0.5, 1.9, 1.4, '#f0454f', { blur: 32, alpha: 0.6 }));
    s.blob(0, -1.0, 1.2, 1.0, '#ef4b50', { blur: 18, alpha: 0.6 });
    s.both((k) => { s.stripe([[1.3 * k, 4.3], [3.2 * k, 5.4], [5.6 * k, 4.5]], 0.95, '#ffffff', { blur: 3, alpha: 0.95, rough: true }); });
  },
  skull(s) {
    s.all('#f6f0e8');
    s.both((k) => {
      s.blob(3.25 * k, 2.6, 2.55, 2.4, '#15101a', { blur: 5, wave: 0.13, waves: 11 });
      for (let i = 0; i < 11; i++) { // лепестки вокруг глаз
        const a = (i / 11) * 2 * PI;
        s.blob(3.25 * k + cos(a) * 2.55, 2.6 + sin(a) * 2.35, 0.62, 0.62, i % 2 ? '#e01b4c' : '#7b2fd0', { alpha: 0.96 });
        s.blob(3.25 * k + cos(a) * 2.55, 2.6 + sin(a) * 2.35, 0.22, 0.22, '#ffd23f');
      }
      s.blob(3.25 * k, 2.6, 2.1, 1.95, '#15101a', { blur: 3 });
      s.blob(0.5 * k, -1.5, 0.52, 0.95, '#15101a', { turn: -0.35 * k });
      s.poly([[6.9 * k, -0.6], [4.6 * k, -1.6], [3.9 * k, -3.6], [5.0 * k, -5.8], [6.2 * k, -4.6]], '#4a3d46', { blur: 26, alpha: 0.8 });
      s.stripe([[2.4 * k, -4.35], [4.2 * k, -4.0], [6.0 * k, -2.9]], 0.24, '#15101a');
      [[4.9, -1.2], [5.6, -0.3], [4.4, 6.6]].forEach(([x, y], i) => s.mark(x * k, y, i ? 0.24 : 0.4, 0.3 * k, fill(HEART, i ? '#1aa6a0' : '#e01b4c')));
      s.stripe([[1.0 * k, 7.4], [2.4 * k, 6.6], [2.2 * k, 5.6], [1.2 * k, 5.9]], 0.24, '#1aa6a0');
    });
    s.mark(0, 6.2, 0.95, 0, fill(HEART, '#e01b4c'));
    s.mark(0, -7.7, 0.62, 0, fill(STAR, '#7b2fd0'));
    s.both((k) => s.mark(1.5 * k, -7.3, 0.3, 0, fill(HEART, '#1aa6a0')));
    s.lips('#e9ded2', 1.35, { blur: 5 });
    for (let i = -5; i <= 5; i++) s.stripe([[i * 0.62, -3.15 + abs(i) * 0.03], [i * 0.62, -5.75 - 0 + abs(i) * 0.09]], 0.2, '#15101a', { blunt: true }); // зубы
    s.stripe([[-4.0, -4.1], [-1.8, -4.4], [0, -4.35], [1.8, -4.4], [4.0, -4.1]], 0.2, '#15101a');
    s.holes({ eyes: 1.0, soft: 4 });
  },
  demon(s) {
    s.all('#a3141b');
    s.grain(5000, ['#d62a28', '#5e0a12', '#c21d20'], 14, 0.4);
    for (let row = 0; row < 30; row++) { // чешуя
      for (let i = 0; i < 26; i++) {
        const [x, y] = [(i + (row % 2) / 2) * 40, row * 35];
        s.ctx.globalAlpha = 0.4;
        s.ctx.strokeStyle = '#4c060d';
        s.ctx.lineWidth = 3;
        s.ctx.beginPath(); s.ctx.arc(x, y, 21, 0.1, PI - 0.1); s.ctx.stroke();
        s.ctx.strokeStyle = '#ff6a4a'; s.ctx.globalAlpha = 0.16;
        s.ctx.beginPath(); s.ctx.arc(x, y - 4, 19, 0.4, PI - 0.4); s.ctx.stroke();
      }
    }
    s.ctx.globalAlpha = 1;
    s.both((k) => {
      s.blob(3.25 * k, 2.6, 2.6, 1.7, '#120207', { blur: 14 });
      s.stripe([[1.0 * k, 3.3], [3.2 * k, 5.4], [7.2 * k, 6.6]], 1.25, '#120207', { blur: 3 });
      s.stripe([[4.0 * k, 1.4], [5.4 * k, -0.9], [5.0 * k, -3.6]], 1.0, '#120207', { blur: 4 });
      s.stripe([[1.1 * k, 7.6], [0.55 * k, 5.4], [0.9 * k, 3.4]], 0.5, '#120207', { blur: 2 });
      s.stripe([[2.6 * k, -5.0], [3.4 * k, -7.0], [2.4 * k, -8.8]], 0.7, '#120207', { blur: 3 });
      s.stripe([[0.5 * k, -0.4], [1.3 * k, -1.7], [0.6 * k, -2.2]], 0.5, '#2c040a', { blur: 5, alpha: 0.8 });
    });
    s.stripe([[0, -5.7], [0, -7.4], [0, -9.0]], 0.8, '#120207', { blur: 3 });
    s.lips('#120207', 1.05, { blur: 3 });
    s.holes({ eyes: 1.02, soft: 4 });
  },
  alien(s) {
    s.all('#62c04c');
    s.grain(2600, ['#8fe26b', '#3d9238', '#4fae45'], 10, 0.3);
    s.both((k) => {
      s.blob(3.3 * k, 2.6, 3.0, 2.3, '#1f5b2f', { blur: 24, turn: 0.25 * k });
      s.blob(4.9 * k, -2.4, 1.6, 2.6, '#2f8038', { blur: 34, alpha: 0.8 });
    });
    for (let i = 0; i < 46; i++) {
      const [x, y] = [between(-7, 7), random() < 0.6 ? between(5.2, 9.5) : between(-9, -5.5)];
      const r = between(0.14, 0.5);
      s.blob(x, y, r, r, '#2f8a3c', { blur: 3, alpha: 0.75 });
      s.blob(x - r * 0.2, y + r * 0.25, r * 0.5, r * 0.45, '#c8ff8e', { blur: 3, alpha: 0.6 });
    }
    s.lips('#2c6d35', 1.02, { blur: 5 });
    s.holes({ eyes: 1.0, soft: 4 });
  },
  robot(s) {
    s.all('#b9c3d0');
    s.grain(3000, ['#d6dee8', '#8f9bab'], 40, 0.16);
    s.both((k) => {
      s.blob(3.25 * k, 2.6, 2.75, 2.05, '#2b3340', { wave: 0 });
      s.blob(3.25 * k, 2.6, 2.4, 1.75, '#11161e');
      s.blob(3.25 * k, 2.6, 2.2, 1.55, '#12b7d6', { blur: 16, alpha: 0.7 });
      s.ctx.save();
      [[[2.0, 9.4], [2.0, 5.5], [0.9, 4.2], [0.9, 0.5], [2.0, -1.4], [2.4, -3.0]], [[7.6, 0.4], [5.6, -0.9], [4.6, -3.4], [4.4, -8]], [[7.6, 5.2], [6.0, 5.0], [2.0, 5.5]]].forEach((line) => {
        s.ctx.lineWidth = 9; s.ctx.lineJoin = 'round';
        [['#3c4655', 0], ['#eef4fb', 6]].forEach(([c, d]) => {
          s.ctx.strokeStyle = c; s.ctx.lineWidth = d ? 3 : 9; s.ctx.beginPath();
          line.forEach(([x, y]) => { const p = at(x * k, y); s.ctx.lineTo(p[0] + d, p[1] + d); });
          s.ctx.stroke();
        });
      });
      s.ctx.restore();
      [[1.4, 7.6], [6.4, 6.4], [6.6, -0.6], [3.4, -7.0], [5.4, -4.6], [3.0, -1.6]].forEach(([x, y]) => {
        s.blob(x * k, y, 0.3, 0.3, '#5a6575'); s.blob(x * k - 0.05, y + 0.06, 0.2, 0.2, '#eef4fb');
      });
    });
    s.poly([[-3.1, -2.95], [3.1, -2.95], [3.3, -6.2], [-3.3, -6.2]], '#2b3340', { blur: 1 });
    for (let i = -5; i <= 5; i++) s.stripe([[i * 0.55, -3.1], [i * 0.55, -6.05]], 0.26, i % 2 ? '#39f0ff' : '#8b98a9', { blunt: true });
    s.holes({ eyes: 1.0, lips: 0.86, soft: 3 });
  },

  // звери: цвет шерсти, длину добавляет мех
  cat(s) {
    s.all('#908d99');
    s.grain(5200, ['#6b6873', '#c5c2cc', '#7d7a86'], 22, 0.35);
    s.blob(0, -4.4, 4.0, 2.6, '#fdfbfa', { blur: 26 });
    s.blob(0, -1.4, 1.2, 2.6, '#e2dfe4', { blur: 22 });
    s.both((k) => {
      s.blob(3.25 * k, 2.45, 2.5, 1.5, '#f4f1f3', { blur: 20, alpha: 0.9 });
      [[[0.95, 9.8], [1.05, 7.4], [1.5, 5.4]], [[2.6, 9.6], [2.75, 7.6], [3.3, 5.9]], [[7.9, 2.6], [6.4, 1.9], [5.4, 1.8]], [[7.9, 0.0], [6.2, -0.2], [5.0, 0.3]], [[7.5, -2.8], [6.0, -2.4], [4.9, -1.5]]].forEach((p) => s.stripe(p.map(([x, y]) => [x * k, y]), 0.9, '#3f3b47', { blur: 5, rough: true }));
      s.stripe([[5.0 * k, 3.0], [6.2 * k, 3.7], [7.6 * k, 4.2]], 0.6, '#3f3b47', { blur: 4 });
    });
    s.stripe([[0, 9.8], [0, 7.6], [0, 5.6]], 0.8, '#3f3b47', { blur: 5, rough: true });
    s.holes({ eyes: 1.25, lips: 1.02 });
  },
  dog(s) {
    s.all('#a96f42');
    s.grain(5200, ['#7e4c29', '#cf9560', '#935c34'], 24, 0.35);
    s.poly([[-0.9, 11], [0.9, 11], [0.8, 5], [1.5, 1.5], [3.2, -1.2], [5.0, -4.4], [3.5, -9], [-3.5, -9], [-5.0, -4.4], [-3.2, -1.2], [-1.5, 1.5], [-0.8, 5]], '#fffaf2', { blur: 16 });
    s.blob(3.4, 2.9, 2.7, 2.4, '#6b3d1f', { blur: 20 });
    s.both((k) => s.blob(3.1 * k, 5.6, 0.95, 0.5, '#e8bf90', { blur: 9, turn: 0.2 * k }));
    s.holes({ eyes: 1.25, lips: 1.02 });
  },
  bunny(s) {
    s.all('#fbf6f7');
    s.grain(4200, ['#e3d6da', '#ffffff', '#eee3e6'], 22, 0.4);
    s.both((k) => { s.blob(4.7 * k, -1.2, 1.7, 1.2, '#ffb0c2', { blur: 30, alpha: 0.8 }); s.blob(3.25 * k, 2.7, 2.3, 1.4, '#ffe3ea', { blur: 20, alpha: 0.8 }); });
    s.holes({ eyes: 1.22, lips: 1.02 });
  },
  fox(s) {
    s.all('#ea7a2c');
    s.grain(5200, ['#c3561a', '#ffa35c', '#d9661f'], 24, 0.4);
    s.both((k) => {
      s.poly([[-0.6 * k, -1.2], [1.6 * k, -0.6], [3.6 * k, 0.6], [5.4 * k, 2.0], [8.4 * k, 1.6], [8.6 * k, -4], [4.2 * k, -9.8], [-0.6 * k, -10.5]], '#fffaf3', { blur: 15 });
      s.stripe([[1.2 * k, 1.0], [2.0 * k, 0.2], [2.6 * k, -1.6]], 0.75, '#5a2410', { blur: 11, alpha: 0.7 });
      s.stripe([[4.6 * k, 2.6], [6.0 * k, 3.6], [7.2 * k, 5.2]], 0.7, '#3a1810', { blur: 6 });
    });
    s.blob(0, 6.8, 0.9, 2.4, '#ffb26a', { blur: 24, alpha: 0.7 });
    s.holes({ eyes: 1.22, lips: 1.02 });
  },
  tiger(s) {
    s.all('#f3932e');
    s.grain(5200, ['#d2701a', '#ffb964', '#e6821f'], 24, 0.35);
    s.blob(0, -4.8, 4.4, 3.0, '#ffffff', { blur: 24 });
    s.both((k) => {
      s.blob(3.25 * k, 4.0, 2.2, 1.5, '#ffffff', { blur: 16 });
      s.poly([[4.6 * k, -0.4], [8.6 * k, 0.8], [8.4 * k, -4.5], [4.5 * k, -5.5]], '#fff6ea', { blur: 24 });
      [[[0.4, 9.9], [1.7, 9.0], [3.3, 9.4]], [[0.35, 8.2], [1.8, 7.3], [3.6, 7.8]], [[0.3, 6.6], [1.3, 5.9], [2.3, 6.3]], [[8.4, 4.6], [6.8, 4.6], [5.6, 5.5]], [[8.6, 2.4], [7.0, 2.0], [5.7, 2.3]], [[8.5, 0.0], [6.9, -0.4], [5.4, 0.2]], [[8.2, -2.4], [6.7, -2.6], [5.2, -1.8]], [[7.4, -5.0], [6.2, -4.8], [5.0, -3.8]], [[5.8, 8.8], [5.2, 7.4], [4.4, 6.6]]].forEach((p, i) => s.stripe(p.map(([x, y]) => [x * k, y]), i < 3 ? 0.85 : 1.0, '#1b1110', { blur: 4, rough: true }));
      s.stripe([[1.5 * k, 2.3], [3.3 * k, 1.35], [5.2 * k, 2.6]], 0.4, '#1b1110', { blur: 4, alpha: 0.8 });
    });
    s.holes({ eyes: 1.24, lips: 1.02 });
  },
  panda(s) {
    s.all('#fdfbf9');
    s.grain(4200, ['#dcd6d6', '#ffffff', '#e9e4e2'], 22, 0.4);
    s.both((k) => s.blob(3.5 * k, 2.2, 2.75, 2.15, '#19161c', { blur: 12, turn: 0.62 * k }));
    s.holes({ eyes: 1.12, lips: 1.02 });
  },
  deer(s) {
    s.all('#a8703f');
    s.grain(5200, ['#7e4e29', '#cb955f', '#925d33'], 24, 0.35);
    s.blob(0, -4.8, 3.9, 2.8, '#fff3e2', { blur: 24 });
    s.both((k) => {
      s.blob(3.25 * k, 2.6, 2.4, 1.6, '#f7dcbb', { blur: 20 });
      [[1.3, 6.4, 0.34], [2.7, 7.4, 0.42], [4.3, 6.6, 0.36], [0.9, 8.6, 0.32], [5.9, 5.4, 0.3], [4.9, 0.1, 0.34], [5.9, -0.8, 0.3], [4.6, -1.3, 0.26]].forEach(([x, y, r]) => s.blob(x * k, y, r, r * 0.9, '#fff9ef', { blur: 4 }));
    });
    s.blob(0, 5.6, 0.85, 3.4, '#7b4a26', { blur: 22, alpha: 0.75 });
    s.holes({ eyes: 1.22, lips: 1.02 });
  },
  unicorn(s) {
    s.all('#fff5fa');
    s.grain(4200, ['#f1dbe8', '#ffffff', '#f3e6f6'], 22, 0.4);
    s.both((k) => {
      s.blob(5.0 * k, 3.6, 2.8, 2.2, '#d7b8ff', { blur: 40, alpha: 0.8 });
      s.blob(5.0 * k, -1.2, 2.2, 1.6, '#ffa9cf', { blur: 34, alpha: 0.85 });
      s.blob(2.4 * k, 5.6, 2.2, 1.2, '#a9dcff', { blur: 34, alpha: 0.7 });
      [[4.6, -0.6, 0.34], [5.6, 0.2, 0.24], [5.5, -1.5, 0.2]].forEach(([x, y, r]) => s.mark(x * k, y, r, 0.2 * k, fill(STAR, '#ffc94d')));
    });
    s.holes({ eyes: 1.22, lips: 1.02 });
  },
};

/** Волоски: красный — насколько длинный, зелёный — оттенок. Плитка бесшовная. */
function noise() {
  const n = 512;
  const canvas = document.createElement('canvas');
  canvas.width = canvas.height = n;
  const ctx = canvas.getContext('2d');
  const image = ctx.createImageData(n, n);
  const cells = 72;
  const dots = Array.from({ length: cells * cells }, () => [random(), random(), 0.45 + 0.55 * random(), random()]);
  for (let y = 0; y < n; y++) {
    for (let x = 0; x < n; x++) {
      const [cx, cy] = [(x / n) * cells, (y / n) * cells];
      let best = 9;
      let hair;
      for (let j = -1; j <= 1; j++) {
        for (let i = -1; i <= 1; i++) {
          const [gx, gy] = [Math.floor(cx) + i, Math.floor(cy) + j];
          const dot = dots[((gy + cells) % cells) * cells + ((gx + cells) % cells)];
          const d = hypot(cx - gx - dot[0], cy - gy - dot[1]) / dot[2];
          if (d < best) { best = d; hair = dot; }
        }
      }
      image.data.set([255 * max(0, 1 - best * 1.05) ** 0.75, 255 * hair[3], 0, 255], (y * n + x) * 4);
    }
  }
  ctx.putImageData(image, 0, 0);
  return canvas;
}

/** Лист частиц 4×2: сердечко, звезда, пламя, конфета, снежинка, искра, конфетти, пузырь. */
function sprites() {
  const canvas = document.createElement('canvas');
  [canvas.width, canvas.height] = [512, 256];
  const ctx = canvas.getContext('2d');
  const cell = (i, draw) => { ctx.save(); ctx.translate((i % 4) * 128 + 64, Math.floor(i / 4) * 128 + 64); draw(); ctx.restore(); };
  const round = (stops, r) => { const g = ctx.createRadialGradient(0, 0, 0, 0, 0, r); stops.forEach(([p, c]) => g.addColorStop(p, c)); return g; };
  cell(0, () => { ctx.scale(48, 48); const g = ctx.createLinearGradient(0, -1, 0, 1); g.addColorStop(0, '#ff7aa5'); g.addColorStop(1, '#e8114a'); ctx.fillStyle = g; ctx.fill(HEART); ctx.globalAlpha = 0.6; ctx.fillStyle = '#fff'; ctx.beginPath(); ctx.ellipse(-0.45, -0.4, 0.2, 0.13, -0.6, 0, 2 * PI); ctx.fill(); });
  cell(1, () => { ctx.scale(54, 54); const g = ctx.createLinearGradient(0, -1, 0, 1); g.addColorStop(0, '#fff3b0'); g.addColorStop(1, '#ffb01f'); ctx.fillStyle = g; ctx.fill(STAR); });
  cell(2, () => { ctx.fillStyle = round([[0, 'rgba(255,250,200,1)'], [0.25, 'rgba(255,190,60,.9)'], [0.6, 'rgba(255,80,10,.45)'], [1, 'rgba(180,10,0,0)']], 62); ctx.fillRect(-64, -64, 128, 128); });
  cell(3, () => { ctx.rotate(-0.4); ctx.fillStyle = '#ff5c9a'; [-1, 1].forEach((k) => { ctx.beginPath(); ctx.moveTo(k * 24, 0); ctx.lineTo(k * 56, -20); ctx.lineTo(k * 50, 0); ctx.lineTo(k * 56, 20); ctx.fill(); }); ctx.beginPath(); ctx.arc(0, 0, 28, 0, 2 * PI); ctx.fill(); ctx.strokeStyle = '#fff'; ctx.lineWidth = 7; ctx.beginPath(); ctx.arc(-20, 0, 26, -0.8, 0.8); ctx.moveTo(20, -19); ctx.arc(2, 0, 26, -0.8, 0.8); ctx.stroke(); });
  cell(4, () => { ctx.strokeStyle = '#fff'; ctx.lineCap = 'round'; ctx.lineWidth = 7; for (let i = 0; i < 6; i++) { ctx.rotate(PI / 3); ctx.beginPath(); ctx.moveTo(0, 0); ctx.lineTo(0, -52); ctx.moveTo(-14, -44); ctx.lineTo(0, -30); ctx.lineTo(14, -44); ctx.stroke(); } });
  cell(5, () => { ctx.fillStyle = round([[0, 'rgba(255,255,255,1)'], [0.2, 'rgba(255,240,180,.8)'], [1, 'rgba(255,220,120,0)']], 60); ctx.save(); ctx.scale(60, 60); ctx.fill(GLINT); ctx.restore(); });
  cell(6, () => { ['#ff4d6d', '#ffe14d', '#38b6ff', '#3ddc84'].forEach((c, i) => { ctx.save(); ctx.rotate(i * 1.7 + 0.4); ctx.fillStyle = c; ctx.fillRect(12, 8, 26, 13); ctx.restore(); }); });
  cell(7, () => { ctx.fillStyle = round([[0, 'rgba(255,255,255,.05)'], [0.75, 'rgba(200,240,255,.2)'], [0.93, 'rgba(255,200,250,.85)'], [1, 'rgba(255,255,255,0)']], 56); ctx.beginPath(); ctx.arc(0, 0, 56, 0, 2 * PI); ctx.fill(); ctx.fillStyle = 'rgba(255,255,255,.9)'; ctx.beginPath(); ctx.ellipse(-20, -24, 11, 7, -0.7, 0, 2 * PI); ctx.fill(); });
  return canvas;
}

window.paintMask = (name) => { const s = sheet(); PAINT[name](s); return s.canvas; };
window.paintNoise = noise;
window.paintSprites = sprites;
window.PAINTED = Object.keys(PAINT);
