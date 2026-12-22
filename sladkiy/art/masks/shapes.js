// Модели масок. Пространство лица: сантиметры, x вправо, y вверх, z к зрителю, глаза на y = 2.6, кончик носа z = 7.5.
const add = (a, b) => a.map((v, i) => v + b[i]);
const sub = (a, b) => a.map((v, i) => v - b[i]);
const mul = (a, k) => a.map((v) => v * k);
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const unit = (a) => mul(a, 1 / (Math.hypot(...a) || 1));
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const clamp = (v, a = 0, b = 1) => Math.max(a, Math.min(b, v));
const { PI, sin, cos, sqrt, abs, max, min, floor } = Math;
const smooth = (a, b, v) => { const t = clamp((v - a) / (b - a)); return t * t * (3 - 2 * t); };
const hex = (h) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16) / 255);
const tone = (a, b, t) => mix(typeof a === 'string' ? hex(a) : a, typeof b === 'string' ? hex(b) : b, clamp(t));
let seed = 7;
const random = () => { seed = (seed * 16807) % 2147483647; return seed / 2147483647; };

/** Материал: gloss — блик, metal — отражения, fur — доля длины меха, sway — болтается при движении, glow — светится, alpha — стекло. */
class Shape {
  constructor() { this.v = []; this.i = []; }

  /** Сетка f(u, v) → точка. look(u, v, p) → { c, gloss, metal, fur, sway, glow, alpha }. */
  grid(nu, nv, f, look) {
    const base = this.v.length;
    const e = 1e-3;
    for (let b = 0; b <= nv; b++) {
      for (let a = 0; a <= nu; a++) {
        const [u, v] = [a / nu, b / nv];
        const p = f(u, v);
        // у краёв сетки соседняя точка берётся внутри, иначе степени уходят в минус
        const slope = (x, y) => cross(
          sub(f(min(1, x + e), y), f(max(0, x - e), y)), sub(f(x, min(1, y + e)), f(x, max(0, y - e))),
        );
        let n = slope(u, v);
        if (Math.hypot(...n) < 1e-9 || n.some(Number.isNaN)) n = slope(u, clamp(v, 0.02, 0.98));
        n = unit(n);
        const l = typeof look === 'function' ? look(u, v, p) : look;
        this.v.push({ p, n, ...l, c: typeof l.c === 'string' ? hex(l.c) : l.c });
      }
    }
    for (let b = 0; b < nv; b++) {
      for (let a = 0; a < nu; a++) {
        const k = base + b * (nu + 1) + a;
        this.i.push(k, k + 1, k + nu + 1, k + 1, k + nu + 2, k + nu + 1);
      }
    }
    // нормали наружу: мех растёт по ним
    const own = this.v.slice(base);
    const middle = mul(own.reduce((s, v) => add(s, v.p), [0, 0, 0]), 1 / own.length);
    if (own.reduce((s, v) => s + dot(v.n, sub(v.p, middle)), 0) < 0) own.forEach((v) => { v.n = mul(v.n, -1); });
    return this;
  }

  join(other, move = (p) => p, turn) {
    const base = this.v.length;
    const o = move([0, 0, 0]);
    other.v.forEach((v) => {
      const n = unit(turn ? turn(v.n) : sub(move(add(v.p, mul(v.n, 0.01))), move(v.p)));
      this.v.push({ ...v, p: move(v.p), n: n.some(Number.isNaN) ? v.n : n });
    });
    void o;
    other.i.forEach((i) => this.i.push(base + i));
    return this;
  }

  mirror() {
    const other = new Shape();
    other.v = this.v.map((v) => ({ ...v, p: [-v.p[0], v.p[1], v.p[2]], n: [-v.n[0], v.n[1], v.n[2]] }));
    other.i = this.i;
    return this.join(other, (p) => p, (n) => n);
  }

  /** Меняет материал готовой фигуры. */
  look(f) { this.v.forEach((v) => Object.assign(v, f(v))); return this; }
}

const spin = (axis, angle) => (p) => {
  const k = unit(axis);
  const [c, s] = [cos(angle), sin(angle)];
  return add(add(mul(p, c), mul(cross(k, p), s)), mul(k, dot(k, p) * (1 - c)));
};
const place = (at, ...turns) => (p) => add(turns.reduce((q, t) => t(q), p), at);

function ball([rx, ry, rz], look, nu = 24, nv = 16) {
  return new Shape().grid(nu, nv, (u, v) => {
    const [a, b] = [u * 2 * PI, (v - 0.5) * PI];
    return [rx * cos(b) * sin(a), ry * sin(b), rz * cos(b) * cos(a)];
  }, look);
}

/** Трубка вдоль кривой path(t), радиус r(t). */
function tube(path, r, look, n = 24, around = 12) {
  const frame = (t) => {
    const d = unit(sub(path(t + 1e-3), path(t - 1e-3)));
    const side = unit(cross(d, abs(d[2]) > 0.95 ? [0, 1, 0] : [0, 0, 1]));
    return [side, cross(side, d)];
  };
  return new Shape().grid(around, n, (u, t) => {
    const [a, b] = frame(t);
    const angle = u * 2 * PI;
    return add(path(t), add(mul(a, cos(angle) * r(t, angle)), mul(b, sin(angle) * r(t, angle))));
  }, (u, t, p) => (typeof look === 'function' ? look(t, u, p) : look));
}

/** Тело вращения вокруг y: profile(t) → [радиус, высота]. */
function lathe(profile, look, n = 20, around = 28, squash = 1) {
  return new Shape().grid(around, n, (u, t) => {
    const [r, y] = profile(t);
    return [r * sin(u * 2 * PI), y, r * cos(u * 2 * PI) * squash];
  }, look);
}

/** Пухлая плоская фигура по контуру outline(a) → [x, y] с центром в нуле. */
function puff(outline, depth, look, nu = 40, nv = 10) {
  return new Shape().grid(nu, nv, (u, v) => {
    const b = (v - 0.5) * PI;
    const [x, y] = outline(u * 2 * PI);
    const k = cos(b) ** 0.6 || 0;
    return [x * k, y * k, sin(b) * depth];
  }, look);
}
const heart = (size) => (a) => [size * sin(a) ** 3, (size * (13 * cos(a) - 5 * cos(2 * a) - 2 * cos(3 * a) - cos(4 * a))) / 16];
const star = (size, inner = 0.5) => (a) => {
  const k = (a / (2 * PI)) * 5;
  const t = abs((k % 1) - 0.5) * 2;
  const r = size * (inner + (1 - inner) * t ** 1.2);
  return [r * sin(a), r * cos(a)];
};

/** Ухо: вогнутое спереди, внутри розовое. */
function ear({ w, h, d = 0.5, tip = 0.7, color, inside = '#f3a9b8', fur = 1, inner = 0.62, sway = 0, bend = 0, dark }) {
  return new Shape().grid(28, 16, (u, t) => {
    const a = u * 2 * PI;
    const wide = w * (1 - t ** (1 / tip)) ** tip * (0.86 + 0.5 * sin(PI * min(1, t * 1.15)) * 0.35);
    const back = sin(a);
    return [wide * cos(a), h * t, (back > 0 ? -0.34 : 1) * -abs(back) * wide * d - bend * t * t * h];
  }, (u, t) => {
    const a = u * 2 * PI;
    const isIn = sin(a) > 0 ? smooth(inner + 0.12, inner - 0.12, abs(cos(a))) * smooth(0.9, 0.7, t) : 0;
    const outside = dark ? tone(color, dark, smooth(0.6, 0.78, t)) : hex(color);
    return { c: tone(outside, inside, isIn), fur: fur * (1 - 0.72 * isIn), sway: sway * t * t, gloss: 0 };
  });
}

/** Носик зверя: округлый треугольник. */
function muzzleNose(size, color) {
  return new Shape().grid(24, 14, (u, v) => {
    const [a, b] = [u * 2 * PI, (v - 0.5) * PI];
    const y = sin(b);
    const wide = 1.15 + 0.35 * y;
    return [size * wide * cos(b) * sin(a), size * 0.78 * y, size * 0.8 * cos(b) * cos(a)];
  }, { c: color, gloss: 0.9 });
}

function whiskers(color, long = 5.2) {
  const all = new Shape();
  [-0.28, 0, 0.3].forEach((slope, n) => all.join(tube(
    (t) => [1.7 + long * t, -2.9 - 0.45 * (n - 1) - slope * 2 * t - 0.5 * t * t, 6.6 - 2.6 * t * t],
    (t) => 0.055 * (1 - t) + 0.008, { c: color, gloss: 0.3, sway: 0 }, 10, 5,
  )));
  return all.mirror();
}

/** Подушечки под усами. */
const pads = (color, k = 1, dots) => ball([1.75 * k, 1.3 * k, 1.25 * k], (u, v, p) => ({
  c: dots && [[0.4, 0], [0.8, 0.3], [0.7, -0.35]].some(([x, y]) => Math.hypot(p[0] - x * k, p[1] - y * k) < 0.13 * k && p[2] > 0) ? '#6b5650' : color,
  fur: 0.35,
})).join(new Shape()).look((v) => ({ p: add(v.p, [1.32 * k, -2.75, 6.35]) })).mirror();

/** Линия вокруг головы: a = 0 спереди, по кругу назад; y — высота спереди, tilt — насколько сзади ниже. */
const around = (a, y, r = 1, tilt = 0) => {
  const k = sqrt(max(0.05, 1 - ((y - 2.5) / 11.3) ** 2));
  return [sin(a) * 8.3 * k * r, y - tilt * (1 - cos(a)) * 0.5, -4.4 + cos(a) * 9.1 * k * r];
};

function flower(size, color, middle, petals = 6, cup = 0.35) {
  const all = new Shape();
  for (let i = 0; i < petals; i++) {
    all.join(new Shape().grid(8, 8, (u, v) => {
      const w = sin(PI * v ** 0.75) * 0.42 * size * (u - 0.5) * 2;
      return [w, v * size, size * (cup * v * v + 0.25 * (u - 0.5) ** 2)];
    }, (u, v) => ({ c: tone(tone(color, '#5a1030', 0.35), color, smooth(0, 0.55, v)), gloss: 0.12 })),
    spin([0, 0, 1], (i / petals) * 2 * PI));
  }
  return all.join(ball([size * 0.27, size * 0.27, size * 0.2], { c: middle, gloss: 0.1 }, 12, 8), place([0, 0, size * 0.1]));
}

function rose(size, color) {
  const all = new Shape();
  for (let ring = 0; ring < 4; ring++) {
    const n = 3 + ring;
    for (let i = 0; i < n; i++) {
      const r = size * (0.16 + 0.24 * ring);
      all.join(new Shape().grid(8, 6, (u, v) => {
        const a = (u - 0.5) * 2.5;
        const open = r * (0.75 + 0.5 * v * v * (0.4 + ring * 0.2));
        return [open * sin(a), open * cos(a), size * (0.85 - 0.17 * ring) * v * (1 - 0.25 * (2 * u - 1) ** 2) - size * 0.1 * ring];
      }, (u, v) => ({ c: tone(tone(color, '#2a0010', 0.55), tone(color, '#ffffff', 0.14), v ** 0.8), gloss: 0.12 })),
      spin([0, 0, 1], (i / n) * 2 * PI + ring * 0.7));
    }
  }
  return all;
}

const leaf = (size, color = '#4f8a3c') => new Shape().grid(6, 10, (u, v) => [
  sin(PI * v ** 0.8) * 0.32 * size * (u - 0.5) * 2, v * size, 0.25 * size * abs(u - 0.5) + 0.18 * size * sin(PI * v),
], (u, v) => ({ c: tone(color, '#9cc46a', abs(u - 0.5) < 0.09 ? 0.6 : v * 0.35), gloss: 0.18 }));

/** Повернуть фигуру лицом наружу от головы в точке a. */
const outward = (a, y, r, roll = 0, tilt = 0) => place(around(a, y, r, tilt), spin([0, 0, 1], roll), spin([1, 0, 0], -0.32), spin([0, 1, 0], a));

const GOLD = { gloss: 0.9, metal: 1 };
const PARTS = {};

// ---------- корона, очки, сердечки ----------

PARTS.crown = () => {
  const body = new Shape().grid(160, 10, (u, v) => {
    const a = u * 2 * PI;
    const tooth = abs(((u * 9 + 0.5) % 1) - 0.5) * 2;
    const p = around(a, 8.6, 1.05, 1.6);
    const high = 1.5 + 3.4 * tooth ** 1.4;
    const out = 1 + 0.1 * v;
    return [p[0] * out, p[1] + high * v, -4.4 + (p[2] + 4.4) * out];
  }, (u, v) => ({ c: tone('#e8a92a', '#ffd766', v), ...GOLD }));
  [0, 1].forEach((k) => body.join(tube((t) => add(around(t * 2 * PI, 8.6, 1.075, 1.6), [0, k * 1.25, 0]), () => 0.22, { c: '#ffcf5a', ...GOLD }, 80, 8)));
  for (let i = 0; i < 9; i++) {
    const a = ((i + 0) / 9) * 2 * PI;
    const p = around(a, 8.6, 1.16, 1.6);
    body.join(ball([0.36, 0.36, 0.36], { c: '#ffd766', ...GOLD }, 12, 8), place([p[0] * 1.0, p[1] + 5.05, p[2] * 1 + 0.1]));
    const b = around(a, 8.6, 1.1, 1.6);
    const gem = ['#e0274f', '#2f7be0', '#22a86a'][i % 3];
    body.join(ball([0.55, 0.62, 0.3], { c: gem, gloss: 1, metal: 0.35 }, 14, 10), place([b[0], b[1] + 0.63, b[2]], spin([0, 1, 0], a)));
  }
  return [{ joint: 'head', shape: body }];
};

function glasses(outline, frameColor, lens, metal = 0) {
  const solid = new Shape();
  const clear = new Shape();
  const bow = (x) => -0.05 * x * x; // оправа слегка огибает лицо
  const at = (p) => [p[0] + 3.6, p[1] + 2.35, 6.35 + bow(p[0] + 3.35)];
  solid.join(tube((t) => { const p = outline(t * 2 * PI); return at(p); }, () => 0.27, { c: frameColor, gloss: 0.95, metal }, 64, 10));
  clear.grid(24, 8, (u, v) => { const p = outline(u * 2 * PI); return add(at([p[0] * v, p[1] * v]), [0, 0, 0.25 * (1 - v * v)]); }, (u, v, p) => ({ ...lens(p), gloss: 1 }));
  solid.join(tube((t) => [6.6 + 1.6 * sin(t * PI * 0.5), 3.4 - 0.6 * t * t, 4.9 - 10.3 * t], () => 0.24, { c: frameColor, gloss: 0.9, metal }, 14, 8));
  solid.mirror();
  clear.mirror();
  solid.join(tube((t) => [(t - 0.5) * 1.9, 2.75 + 0.35 * sin(PI * t), 6.45 + 0.2 * sin(PI * t)], () => 0.24, { c: frameColor, gloss: 0.9, metal }, 10, 8));
  return [{ joint: 'head', anchor: 168, shape: solid }, { joint: 'head', anchor: 168, shape: clear, isClear: true }];
}
const squareLens = (a) => {
  const n = 3.2;
  const [c, s] = [cos(a), sin(a)];
  const r = (abs(c) ** n + abs(s) ** n) ** (-1 / n);
  return [2.75 * r * s * (1 + 0.08 * c), 2.15 * r * c + 0.15 * r * s - 0.15];
};
PARTS.glasses = () => glasses(squareLens, '#17131c', (p) => ({ c: tone('#ff86bd', '#2a1450', (4.6 - p[1]) / 4.4), alpha: 0.95, metal: 0.55 }));
PARTS.hearts = () => [
  ...glasses((a) => { const [x, y] = heart(2.45)(a); return [x, y + 0.25]; }, '#e8184f', () => ({ c: '#ff4f86', alpha: 0.62, metal: 0.2 })),
];

// ---------- клоун ----------

PARTS.clown = () => {
  const wig = new Shape();
  const colors = ['#ff4d6d', '#ff9f1c', '#ffe14d', '#3ddc84', '#38b6ff', '#a66bff'];
  for (let i = 0; i < 34; i++) {
    const t = i / 33;
    const a = 0.95 + t * 1.25;
    const row = i % 3;
    const p = around(a, 1.2 + ((i * 7) % 11) * 0.85, 1.12 + 0.12 * row);
    wig.join(ball([1.75, 1.75, 1.75], { c: colors[(i * 5) % 6], fur: 1, sway: 0.25 }, 12, 8), place(p));
  }
  wig.mirror();
  const hat = new Shape();
  hat.join(lathe((t) => [2.6 * (1 - t) + 0.05, 5.6 * t], (u, t) => ({ c: (floor(t * 5 + u * 1) % 2) ? '#ffe14d' : '#38b6ff', gloss: 0.35 }), 24, 32));
  hat.join(ball([0.95, 0.95, 0.95], { c: '#ff4d6d', fur: 0.8, sway: 0.4 }, 16, 10), place([0, 5.8, 0]));
  const top = new Shape().join(hat, place([2.6, 10.6, -0.5], spin([0, 0, 1], -0.3)));
  const nose = ball([1.45, 1.4, 1.35], { c: '#f0122d', gloss: 1 });
  return [{ joint: 'head', shape: wig.join(top) }, { joint: 'head', anchor: 1, shape: new Shape().join(nose, place([0, -1.15, 7.7])) }];
};

// ---------- венок, конфетки, звёзды, череп ----------

function wreath(list, y = 8.7, from = -1.95, to = 1.95) {
  const all = new Shape();
  all.join(tube((t) => around(from + (to - from) * t, y, 1.03, 2), () => 0.2, { c: '#5b7a3a' }, 40, 6));
  const count = list.length;
  for (let i = 0; i < count * 2 + 6; i++) {
    const a = from + ((to - from) * i) / (count * 2 + 5);
    all.join(leaf(2.0 + 0.8 * random(), i % 3 ? '#4f8a3c' : '#6da352'), outward(a, y + 0.5 * sin(i * 9), 1.0, i * 2.1, 2));
  }
  list.forEach((make, i) => {
    const a = from * 0.96 + ((to - from) * 0.96 * i) / (count - 1);
    all.join(make(i), outward(a, y + 0.35 * cos(i * 2.6), 1.17, i, 2));
  });
  return all;
}
PARTS.flowers = () => [{ joint: 'head', shape: wreath([
  () => flower(1.5, '#fff3f8', '#ffc83d', 9, 0.1), () => rose(1.45, '#f26a94'), () => flower(1.7, '#c69bff', '#ffe9a3', 6),
  () => rose(1.75, '#ff8a73'), () => flower(1.75, '#fff3f8', '#ffc83d', 10, 0.1), () => rose(2.05, '#ec3f76'),
  () => flower(1.75, '#ffb3d1', '#fff0b8', 6), () => rose(1.75, '#ffb27d'), () => flower(1.7, '#fff3f8', '#ffc83d', 10, 0.1),
  () => rose(1.45, '#d680e8'), () => flower(1.5, '#ffa6bf', '#fff0b8', 6),
]) }];
PARTS.skull = () => [{ joint: 'head', shape: wreath([
  () => rose(1.5, '#7d1fb0'), () => rose(1.75, '#e01b3c'), () => flower(1.6, '#ff8a1f', '#5a1a00', 11, 0.3), () => rose(2.05, '#c4122f'),
  () => rose(2.35, '#ef2145'), () => rose(2.05, '#c4122f'), () => flower(1.6, '#ff8a1f', '#5a1a00', 11, 0.3), () => rose(1.75, '#e01b3c'), () => rose(1.5, '#7d1fb0'),
]) }];

function lollipop(size, a, b) {
  const all = new Shape();
  all.join(tube((t) => [0, -size * 2.6 * (1 - t) - size * 0.6, 0], () => 0.17, { c: '#ffffff', gloss: 0.4 }, 6, 8));
  all.grid(56, 14, (u, v) => {
    const [x, y] = [cos(u * 2 * PI), sin(u * 2 * PI)];
    const t = (v - 0.5) * PI;
    return [size * cos(t) * x, size * cos(t) * y, size * 0.32 * sin(t)];
  }, (u, v) => {
    const r = cos((v - 0.5) * PI);
    const s = ((u * 2 + r * 1.6) % 1 + 1) % 1;
    return { c: s < 0.5 ? a : b, gloss: 1 };
  });
  return all;
}
function wrapped(size, color) {
  const all = ball([size, size * 0.75, size * 0.75], (u, v) => ({ c: floor(u * 10) % 2 ? color : '#fff4fb', gloss: 1 }), 30, 12);
  const wing = new Shape().grid(20, 5, (u, v) => {
    const a = u * 2 * PI;
    const r = size * (0.15 + 0.62 * v) * (1 + 0.16 * cos(a * 6));
    return [size * (0.9 + 0.75 * v), r * cos(a), r * sin(a) * 0.6];
  }, (u, v) => ({ c: tone(color, '#ffffff', 0.25 + 0.35 * cos(u * 12 * PI)), gloss: 0.8 }));
  return all.join(new Shape().join(wing).mirror());
}
PARTS.candy = () => {
  const all = tube((t) => around(-1.75 + 3.5 * t, 9.2, 1.02, 0), () => 0.42, (t) => ({ c: floor(t * 26) % 2 ? '#ff4f8f' : '#fff6fb', gloss: 0.9 }), 80, 10);
  const put = (shape, a, y, roll, r = 1.06) => all.join(shape, outward(a, y, r, roll));
  put(lollipop(2.1, '#ff3f86', '#fff3f9'), 0.62, 13.2, -0.32, 1.35);
  put(lollipop(1.75, '#4cc9f0', '#fff9d6'), -0.62, 12.7, 0.34, 1.35);
  put(wrapped(1.25, '#ff5c8a'), 0, 9.9, 0.2, 1.1);
  put(wrapped(1.0, '#8f6bff'), 0.98, 9.6, 0.5, 1.09);
  put(wrapped(1.0, '#ffb02e'), -0.98, 9.6, -0.5, 1.09);
  return [{ joint: 'head', shape: all }];
};
PARTS.stars = () => {
  const all = tube((t) => around(-1.6 + 3.2 * t, 9.0, 1.02, 0), () => 0.2, { c: '#f2b134', ...GOLD }, 50, 8);
  [[0, 2.2, 10.9], [0.5, 1.45, 10.4], [-0.5, 1.45, 10.4], [0.98, 1.05, 9.8], [-0.98, 1.05, 9.8]].forEach(([a, size, y], i) => {
    all.join(puff(star(size, 0.48), size * 0.26, { c: i ? '#ffd45e' : '#ffc02e', ...GOLD }, 60, 10), outward(a, y, 1.1, -a * 0.35));
  });
  return [{ joint: 'head', shape: all }];
};

// ---------- звери ----------

const pair = (shape, ...move) => new Shape().join(shape, place(...move)).mirror();
PARTS.cat = () => [
  { joint: 'head', fur: 0.75, shape: pair(ear({ w: 3.3, h: 7.0, tip: 0.8, color: '#8d8a96', dark: '#4b4753' }), [4.9, 9.0, 1.2], spin([0, 0, 1], -0.3), spin([0, 1, 0], 0.2)) },
  { joint: 'head', anchor: 1, shape: new Shape().join(muzzleNose(0.74, '#ef8ea2'), place([0, -1.35, 7.35])) },
  { joint: 'head', anchor: 164, fur: 0.45, shape: pads('#fbf8f6', 1, true).join(whiskers('#ffffff')) },
];
PARTS.dog = () => {
  const flop = new Shape().grid(24, 18, (u, t) => {
    const a = u * 2 * PI;
    const wide = 3.0 * sin(PI * (0.16 + 0.8 * t) ** 0.9) ** 0.7 + 0.25;
    const drop = 10.5 * t;
    return [1.5 * sin(PI * 0.5 * min(1, t * 2.6)) + 0.55 * cos(a) * 0.9 - 0.4 * t, 0.9 * sin(PI * min(1, t * 2.2)) - drop, wide * sin(a)];
  }, (u, t) => ({ c: tone('#8a5632', '#5d3519', t), fur: 1, sway: t * t }));
  const tongue = new Shape().grid(14, 14, (u, v) => {
    const a = (u - 0.5) * 2;
    const wide = 1.35 * sqrt(max(0, 1 - max(0, (v - 0.72) / 0.28) ** 2));
    return [a * wide, -5.4 * v, 0.7 + 1.5 * sin(v * 1.7) - 1.5 * v * v + 0.28 * a * a];
  }, (u, v) => ({ c: tone('#ff8fa6', '#e0506f', smooth(0.13, 0, abs(u - 0.5)) * 0.8 + 0.25 * v), gloss: 0.75, sway: 0.25 * v }));
  return [
    { joint: 'head', fur: 0.85, shape: pair(flop, [7.0, 9.8, 0.4], spin([0, 1, 0], -0.35), spin([0, 0, 1], 0.12)) },
    { joint: 'head', anchor: 1, shape: new Shape().join(muzzleNose(1.12, '#1c1719'), place([0, -1.15, 7.6])) },
    { joint: 'head', anchor: 164, fur: 0.5, shape: pads('#fff7ec', 1.2, true) },
    { joint: 'mouth', shape: new Shape().join(tongue, place([0, 0, 0.1])) },
  ];
};
PARTS.bunny = () => {
  const long = ear({ w: 2.3, h: 12.5, tip: 0.5, color: '#fbf6f7', inside: '#ffb2c6', inner: 0.6, sway: 1, bend: 0.05 });
  const teeth = new Shape();
  [-0.44, 0.44].forEach((x) => teeth.join(puff((a) => {
    const r = (abs(cos(a)) ** 5 + abs(sin(a)) ** 5) ** -0.2;
    return [0.42 * r * sin(a), 0.68 * r * cos(a)];
  }, 0.2, { c: '#ffffff', gloss: 0.8 }, 28, 8), place([x, -4.65, 6.35])));
  return [
    { joint: 'head', fur: 0.6, shape: pair(long, [3.4, 9.6, 1.0], spin([0, 0, 1], -0.17), spin([0, 1, 0], 0.12)) },
    { joint: 'head', anchor: 1, shape: new Shape().join(muzzleNose(0.66, '#ff8fab'), place([0, -1.45, 7.35])) },
    { joint: 'head', anchor: 164, fur: 0.45, shape: pads('#ffffff', 1.05).join(whiskers('#ffffff', 4.2)) },
    { joint: 'head', anchor: 164, shape: teeth },
  ];
};
PARTS.fox = () => [
  { joint: 'head', fur: 0.8, shape: pair(ear({ w: 3.5, h: 9.0, tip: 0.85, color: '#e8742a', dark: '#2c1a18', inside: '#fff0e2' }), [4.8, 9.0, 1.0], spin([0, 0, 1], -0.26), spin([0, 1, 0], 0.22)) },
  { joint: 'head', anchor: 1, shape: new Shape().join(muzzleNose(0.86, '#1d1516'), place([0, -1.25, 7.5])) },
  { joint: 'head', anchor: 164, fur: 0.45, shape: pads('#fffaf4', 1).join(whiskers('#2c1a18', 4)) },
];
PARTS.tiger = () => [
  { joint: 'head', fur: 0.65, shape: pair(ear({ w: 3.2, h: 5.0, tip: 0.5, color: '#ef8f2b', dark: '#1d1210', inside: '#fff3e2' }), [5.4, 9.2, 0.8], spin([0, 0, 1], -0.5), spin([0, 1, 0], 0.2)) },
  { joint: 'head', anchor: 1, shape: new Shape().join(muzzleNose(1.0, '#e98a8f'), place([0, -1.25, 7.45])) },
  { joint: 'head', anchor: 164, fur: 0.5, shape: pads('#ffffff', 1.18, true).join(whiskers('#ffffff', 5.5)) },
];
PARTS.panda = () => [
  { joint: 'head', fur: 0.7, shape: pair(ball([2.9, 2.9, 1.3], (u, v, p) => ({ c: p[2] > 0.5 && Math.hypot(p[0], p[1]) < 1.25 ? '#3d363c' : '#17141a', fur: p[2] > 0.5 && Math.hypot(p[0], p[1]) < 1.3 ? 0.3 : 1 })), [6.0, 11.0, 0], spin([0, 0, 1], -0.5), spin([0, 1, 0], 0.25)) },
  { joint: 'head', anchor: 1, shape: new Shape().join(muzzleNose(0.95, '#17141a'), place([0, -1.25, 7.45])) },
  { joint: 'head', anchor: 164, fur: 0.4, shape: pads('#ffffff', 1.05) },
];
PARTS.deer = () => {
  const antler = new Shape();
  const bark = (t) => ({ c: tone('#7a4d2b', '#d9b184', t ** 1.5), gloss: 0.15 });
  const main = (t) => [2.6 * t + 1.7 * sin(PI * t), 10 * t, -1.2 * t];
  antler.join(tube(main, (t) => 0.62 * (1 - t) ** 0.6 + 0.1, bark, 24, 10));
  [[0.3, [1.5, 3.1, 1.6]], [0.52, [3.2, 2.6, 0.5]], [0.72, [-1.7, 2.9, 0.4]]].forEach(([from, way]) => {
    antler.join(tube((t) => add(main(from), add(mul(way, t), [0, 0.9 * t * t, 0])), (t) => 0.42 * (1 - t) ** 0.7 + 0.07, (t) => bark(0.3 + 0.7 * t), 14, 8));
  });
  return [
    { joint: 'head', fur: 0.6, shape: pair(ear({ w: 2.1, h: 6.4, tip: 0.6, color: '#a86f42', inside: '#ffd9c2', fur: 1, sway: 0.15 }), [7.4, 7.4, 0], spin([0, 0, 1], -1.25), spin([0, 1, 0], 0.25)) },
    { joint: 'head', shape: pair(antler, [2.9, 10.2, 0], spin([0, 0, 1], -0.12)) },
    { joint: 'head', anchor: 1, shape: new Shape().join(ball([1.35, 1.25, 1.25], { c: '#ee1c25', gloss: 1, glow: 0.25 }), place([0, -1.15, 7.6])) },
  ];
};
PARTS.unicorn = () => {
  const horn = new Shape().grid(40, 60, (u, t) => {
    const a = u * 2 * PI;
    const r = 1.15 * (1 - t) ** 0.9 * (1 + 0.13 * sin(a + t * 34)) + 0.02;
    return [r * sin(a), 10 * t, r * cos(a)];
  }, (u, t) => ({ c: tone('#ffc94d', '#ffeaa8', t), gloss: 0.9, metal: 0.85 }));
  const all = new Shape().join(horn, place([0, 8.4, 3.2], spin([1, 0, 0], 0.32)));
  const mane = new Shape();
  ['#ff8fc7', '#c39bff', '#8fd0ff', '#9ff0cf', '#ffe08f', '#ff8fc7', '#c39bff', '#8fd0ff'].forEach((c, i) => {
    const a = 0.5 + i * 0.13;
    const from = around(a, 12.2 - i * 0.55, 1.12);
    mane.join(tube((t) => [from[0] + 2.6 * sin(PI * t * 0.7) + 0.5 * sin(t * 6 + i), from[1] + 1.1 * sin(PI * min(1, t * 2)) - (15 - i * 0.6) * t * t, from[2] + 1.2 * sin(PI * t) - 1.6 * t], (t) => 1.25 * sin(PI * (0.14 + 0.84 * t)) ** 0.7,
      (t) => ({ c, fur: 0.9, sway: 0.7 * t * t }), 20, 9));
  });
  const rainbow = new Shape().grid(28, 28, (u, v) => {
    const wide = 1.4 + 4.6 * v ** 0.8;
    return [(u - 0.5) * 2 * wide, -17 * v * v - 1.5 * v, 0.5 + 3.4 * sin(v * 2.2) + 0.5 * cos((u - 0.5) * PI)];
  }, (u, v) => {
    const colors = ['#ff4d6d', '#ff9f1c', '#ffe14d', '#3ddc84', '#38b6ff', '#a66bff'];
    return { c: colors[min(5, floor(u * 6))], gloss: 0.45, glow: 0.35, sway: 0.4 * v };
  });
  return [
    { joint: 'head', shape: all },
    { joint: 'head', fur: 0.6, shape: pair(ear({ w: 2.0, h: 6.0, tip: 0.65, color: '#fff2f8', inside: '#ffb4d2' }), [4.9, 9.4, 1.2], spin([0, 0, 1], -0.28)) },
    { joint: 'head', fur: 0.9, shape: mane.mirror() },
    { joint: 'mouth', shape: rainbow },
  ];
};

// ---------- демон, ангел, робот, пришелец, Дед Мороз ----------

PARTS.demon = () => {
  const horn = new Shape().grid(24, 44, (u, t) => {
    const a = u * 2 * PI;
    const r = 1.7 * (1 - t) ** 0.8 * (1 + 0.07 * sin(t * 60)) + 0.02;
    const bend = 1.55 * t;
    const mid = [5.6 * sin(bend) * 0.9, 9.6 * sin(bend * 0.95) * 0.95, 3.2 * t * t];
    return [mid[0] + r * cos(a) * cos(bend), mid[1] - r * cos(a) * sin(bend) * 0.4, mid[2] + r * sin(a)];
  }, (u, t) => ({ c: tone(tone('#7c0f12', '#2a0709', smooth(0, 0.45, t)), '#120406', t), gloss: 0.7 }));
  return [{ joint: 'head', shape: pair(horn, [3.7, 8.2, 1.2], spin([0, 1, 0], -0.15)) }];
};
PARTS.angel = () => {
  const halo = tube((t) => [5.6 * sin(t * 2 * PI), 15.2 + 0.9 * -cos(t * 2 * PI), -2.4 + 5.2 * cos(t * 2 * PI)], () => 0.42, { c: '#ffd873', glow: 1, gloss: 0.6 }, 72, 12);
  const wing = new Shape();
  for (let row = 0; row < 3; row++) {
    for (let i = 0; i < 7 - row; i++) {
      const long = 7.5 - row * 1.9 - i * 0.55;
      const a = -0.35 - i * 0.24 - row * 0.05;
      wing.join(new Shape().grid(6, 12, (u, v) => [
        sin(PI * v ** 0.65) * 0.95 * (u - 0.5) * 2, v * long, 0.3 * sin(PI * v) + 0.5 * row - 0.35 * (u - 0.5) ** 2,
      ], (u, v) => ({ c: tone('#ffffff', '#dfe6ff', 0.6 * abs(u - 0.5) + 0.25 * (1 - v)), gloss: 0.15, sway: 0.22 })), place([0.5 * i, -0.7 * i, 0], spin([0, 0, 1], a)));
    }
  }
  return [{ joint: 'head', shape: halo }, { joint: 'head', shape: pair(wing, [7.0, 6.4, -4], spin([0, 1, 0], 0.25)) }];
};
PARTS.robot = () => {
  const steel = { c: '#aeb8c6', ...GOLD };
  const all = new Shape();
  all.join(lathe((t) => [[2.1, 0], [2.1, 1], [1.7, 1.25], [1.2, 1.3], [1.2, 1.8], [0.02, 1.9]][clamp(floor(t * 5.001), 0, 5)], steel, 5, 28), place([7.9, 1.2, -1.8], spin([0, 0, 1], -PI / 2)));
  all.join(tube((t) => [8.9, 1.6 + 9.5 * t, -1.8], () => 0.2, steel, 6, 8));
  all.join(ball([0.75, 0.75, 0.75], { c: '#ff3b5c', glow: 0.9, gloss: 1 }, 14, 10), place([8.9, 11.6, -1.8]));
  all.mirror();
  const rings = new Shape();
  [[2.35, 1.75, 0.3, steel], [2.0, 1.42, 0.13, { c: '#39f0ff', glow: 1 }]].forEach(([w, h, r, look]) => rings.join(tube((t) => {
    const [x, y] = [3.35 + w * sin(t * 2 * PI), 2.55 + h * cos(t * 2 * PI)];
    return [x, y, 5.55 - 0.075 * x * x];
  }, () => r, look, 48, 10)));
  return [{ joint: 'head', shape: all }, { joint: 'head', anchor: 168, shape: rings.mirror() }];
};
PARTS.alien = () => {
  const stalk = tube((t) => [2.4 * t * t + 0.6 * t, 7.4 * t, 0.6 * sin(PI * t)], (t) => 0.42 - 0.2 * t, (t) => ({ c: tone('#5ec24a', '#a6f07a', t), gloss: 0.6, sway: t * t }), 20, 10);
  stalk.join(ball([1.05, 1.05, 1.05], { c: '#e9ff8a', gloss: 1, glow: 0.7, sway: 1 }, 18, 12), place([3.0, 8.0, 0]));
  return [{ joint: 'head', shape: pair(stalk, [2.4, 8.6, 1.4]) }];
};
PARTS.santa = () => {
  const red = '#d3142c';
  const hat = new Shape().grid(40, 26, (u, t) => {
    const p = around(u * 2 * PI, 9.0, 1.06, 1.2);
    const k = (1 - t) ** 0.8;
    const lean = [6.5 * t ** 2.1, 11 * sin(t * 1.9) * 0.82, -1.5 * t];
    return [p[0] * k + lean[0], p[1] * (1 - t) + 9 * t + lean[1] * 1, (p[2] + 4.4) * k - 4.4 + 3 * t + lean[2]];
  }, (u, t) => ({ c: tone(red, '#a80d22', 0.5 + 0.5 * sin(u * 25 + t * 9)), fur: 0.12, sway: 0.75 * t * t }));
  const trim = tube((t) => around(t * 2 * PI, 8.9, 1.1, 1.2), () => 1.15, { c: '#ffffff', fur: 1 }, 64, 12);
  const top = ball([1.6, 1.6, 1.6], { c: '#ffffff', fur: 1, sway: 0.75 }, 18, 12);
  const beard = new Shape().grid(32, 18, (u, v) => {
    const a = (u - 0.5) * 2;
    const wide = 7.9 * (1 - 0.42 * v ** 1.6);
    // верхний край идёт от висков под губу, нижний — широким клином
    const from = 0.6 - 6.6 * (1 - a ** 4) ** 0.9;
    const to = -8.2 - 8.6 * sqrt(max(0, 1 - a * a));
    return [a * wide, from + (to - from) * v, 6.6 * sqrt(max(0, 1 - a * a * 0.97)) - 2.0 + 2.4 * sin(PI * v * 0.8) * (1 - a * a)];
  }, (u, v) => ({ c: tone('#ffffff', '#eef1f6', v), fur: 0.8 + 0.2 * v, sway: 0.3 * v * v }));
  const lip = new Shape().grid(18, 10, (u, v) => {
    const a = v * 2 * PI;
    const r = 0.95 * sin(PI * (0.1 + 0.86 * u)) ** 0.7;
    return [0.15 + 4.6 * u, -2.75 - 1.7 * u * u + r * cos(a) * 0.8, 6.5 - 2.4 * u * u + r * sin(a)];
  }, { c: '#ffffff', fur: 0.9 }).mirror();
  return [
    { joint: 'head', fur: 0.75, shape: hat.join(trim).join(top, place([6.6, 18.2, -2.9])) },
    { joint: 'jaw', anchor: 152, fur: 1.1, shape: beard },
    { joint: 'head', anchor: 164, fur: 0.8, shape: lip },
  ];
};

module.exports = { PARTS, Shape, ball, clamp, smooth, unit, add, sub, mul, cross, mix };
