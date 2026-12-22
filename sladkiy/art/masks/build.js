// node build.js [masks|thumbs] — собирает маски: masks.json (список и шейдеры), masks.bin (модели) и картинки WebP.
// Одни и те же файлы идут в приложение (assets/sladkiy_masks) и в веб (public/sg-masks), смотреть — node look.js.
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');
const { PARTS } = require('./shapes');
const LIST = require('./list');
const SHADERS = require('./shaders');

const OUT = path.join(__dirname, '../../../TMessagesProj/src/main/assets/sladkiy_masks');
const OVAL = [10, 338, 297, 332, 284, 251, 389, 356, 454, 323, 361, 288, 397, 365, 379, 378, 400, 377, 152, 148, 176, 149, 150, 136, 172, 58, 132, 93, 234, 127, 162, 21, 54, 103, 67, 109];
const EYES = [[33, 246, 161, 160, 159, 158, 157, 173, 133, 155, 154, 153, 145, 144, 163, 7], [263, 466, 388, 387, 386, 385, 384, 398, 362, 382, 381, 380, 374, 373, 390, 249]];
const MOUTH = [78, 191, 80, 81, 82, 13, 312, 311, 310, 415, 308, 324, 318, 402, 317, 14, 87, 178, 88, 95];
// костяк лица: по нему считаем поворот головы, губы и веки его не сбивают
const BONES = [10, 151, 9, 8, 168, 6, 197, 195, 5, 4, 1, 234, 454, 127, 356, 93, 323, 116, 345, 117, 346, 118, 347, 50, 280, 21, 251, 54, 284, 103, 332, 67, 297, 109, 338, 162, 389];
const smooth = (a, b, v) => { const t = Math.max(0, Math.min(1, (v - a) / (b - a))); return t * t * (3 - 2 * t); };

function readFace() {
  const [pos, uvs, uv, tris] = [[], [], [], []];
  fs.readFileSync(path.join(__dirname, 'face.obj'), 'utf8').split('\n').forEach((line) => {
    const p = line.trim().split(/\s+/);
    if (p[0] === 'v') pos.push(p.slice(1, 4).map(Number));
    else if (p[0] === 'vt') uvs.push(p.slice(1, 3).map(Number));
    else if (p[0] === 'f') p.slice(1, 4).forEach((q) => { const [a, b] = q.split('/'); tris.push(a - 1); uv[a - 1] = uvs[b - 1]; });
  });
  // развёртку чуть сжимаем: по краям нужно место для двух колец, которые закрывают лоб и бока головы
  const texture = uv.map(([u, v]) => [0.5 + (u - 0.5) * 0.8, 0.5 - (v - 0.47) * 0.8]);
  const base = pos.map((_, i) => i);
  const edge = pos.map(() => 0);
  const rings = [1, 2].map((k) => OVAL.map((i) => {
    const [x, y, z] = pos[i];
    const d = Math.hypot(x, y - 0.5);
    const [dx, dy] = [x / d, (y - 0.5) / d];
    const far = (dy > 0 ? 1.15 + 0.55 * dy : 1 - 0.35 * -dy) * k;
    pos.push([x + dx * far, y + dy * far, z - (0.75 + 0.55 * k) * k]);
    const t = texture[i];
    const td = Math.hypot(t[0] - 0.5, t[1] - 0.5);
    texture.push([t[0] + ((t[0] - 0.5) / td) * 0.045 * k, t[1] + ((t[1] - 0.5) / td) * 0.045 * k]);
    base.push(i);
    edge.push(k);
    return pos.length - 1;
  }));
  const skin = [];
  for (let t = 0; t < tris.length; t += 3) {
    const tri = tris.slice(t, t + 3);
    if (![...EYES, MOUTH].some((hole) => tri.every((i) => hole.includes(i)))) skin.push(...tri);
  }
  [[OVAL, rings[0]], rings].forEach(([a, b]) => OVAL.forEach((_, i) => {
    const j = (i + 1) % OVAL.length;
    skin.push(a[i], a[j], b[i], a[j], b[j], b[i]);
  }));
  // мех: короткий у глаз, носа и губ, длинный к краям; лежит от переносицы наружу
  const comb = pos.map(([x, y, z], i) => {
    const eye = Math.hypot(Math.abs(x) - 3.2, (y - 2.6) * 1.25);
    const long = Math.min(smooth(1.4, 4.6, eye), smooth(0.9, 4.2, Math.hypot(x, y + 0.8)), smooth(2.2, 4.4, Math.hypot(x * 0.8, y + 4.5)));
    const d = Math.hypot(x, y - 0.8) || 1;
    return [x / d, (y - 0.8) / d - 0.25, edge[i] ? -0.35 : -0.1, 0.2 + 0.8 * long + 0.2 * edge[i]];
  });
  return { pos, uv: texture, base, edge, comb, tris, skin };
}

function pack() {
  const face = readFace();
  const chunks = [];
  let size = 0;
  const put = (array) => { const b = Buffer.from(array.buffer); const at = size; chunks.push(b); size += b.length; if (size % 4) { chunks.push(Buffer.alloc(4 - (size % 4))); size += 4 - (size % 4); } return at; };
  const flat = [];
  face.pos.forEach((p, i) => flat.push(...p, ...face.uv[i], ...face.comb[i], face.edge[i]));
  const json = {
    shaders: SHADERS,
    face: {
      count: face.pos.length, stride: 10, at: put(new Float32Array(flat)), base: face.base.slice(468), bones: BONES,
      skinAt: put(new Uint16Array(face.skin)), skinCount: face.skin.length, allAt: put(new Uint16Array(face.tris)), allCount: face.tris.length,
    },
    masks: LIST.map((mask) => {
      const { id, name, ...rest } = mask;
      const out = { id, name, ...rest };
      if (!PARTS[id]) return out;
      const vertices = [];
      const index = [];
      const byte = (v) => Math.max(0, Math.min(255, Math.round(v * 255)));
      out.parts = PARTS[id]().map(({ joint, anchor = -1, fur = mask.partFur || 0, shape, isClear }) => {
        const first = vertices.length / 6;
        const f = new Float32Array(1);
        const u = new Uint32Array(f.buffer);
        shape.v.forEach((v) => {
          v.p.forEach((k) => { f[0] = k; vertices.push(u[0]); });
          const word = (a) => (byte(a[0]) | (byte(a[1]) << 8) | (byte(a[2]) << 16) | (byte(a[3]) << 24)) >>> 0;
          vertices.push(word([...v.n.map((k) => k * 0.5 + 0.5), v.glow || 0]), word([...v.c, v.alpha ?? 1]), word([v.gloss || 0, v.metal || 0, v.fur || 0, v.sway || 0]));
        });
        const [plain, furry] = [[], []];
        for (let t = 0; t < shape.i.length; t += 3) {
          const tri = shape.i.slice(t, t + 3);
          (tri.some((i) => (shape.v[i].fur || 0) > 0.02) ? furry : plain).push(...tri.map((i) => i + first));
        }
        const part = { joint, anchor, fur, isClear: Boolean(isClear), plainAt: index.length, plainCount: plain.length, furAt: index.length + plain.length, furCount: furry.length };
        plain.concat(furry).forEach((i) => index.push(i));
        return part;
      });
      if (vertices.length / 6 > 65535) throw new Error(`${id}: слишком много точек`);
      out.verticesAt = put(new Uint32Array(vertices));
      out.verticesCount = vertices.length / 6;
      out.indexAt = put(new Uint16Array(index));
      out.indexCount = index.length;
      return out;
    }),
  };
  fs.mkdirSync(OUT, { recursive: true });
  fs.writeFileSync(path.join(OUT, 'masks.bin'), Buffer.concat(chunks));
  fs.writeFileSync(path.join(OUT, 'masks.json'), JSON.stringify(json));
  return { face, json };
}

async function paint(face, only) {
  const browser = await chromium.launch();
  const page = await browser.newPage();
  page.on('pageerror', (e) => console.log('ошибка', e.message));
  await page.setContent('<html></html>');
  await page.evaluate((geo) => { window.geo = geo; }, { pos: face.pos.flat(), uv: face.uv.flat(), tris: face.skin.concat(face.tris) });
  await page.addScriptTag({ path: path.join(__dirname, 'paint.js') });
  const save = async (name, script, size, quality) => {
    const url = await page.evaluate(async ([code, side, q]) => {
      // eslint-disable-next-line no-eval
      const from = eval(code);
      const canvas = document.createElement('canvas');
      canvas.width = side;
      canvas.height = (side * from.height) / from.width;
      const ctx = canvas.getContext('2d');
      ctx.imageSmoothingQuality = 'high';
      ctx.drawImage(from, 0, 0, canvas.width, canvas.height);
      return canvas.toDataURL('image/webp', q);
    }, [script, size, quality]);
    fs.writeFileSync(path.join(OUT, `${name}.webp`), Buffer.from(url.split(',')[1], 'base64'));
  };
  if (!only) {
    await save('noise', 'paintNoise()', 512, 0.9);
    await save('sprites', 'paintSprites()', 512, 0.9);
  }
  const names = [...new Set(LIST.map((m) => m.skin).filter(Boolean))].filter((n) => !only || only.includes(n));
  for (const name of names) await save(`skin_${name}`, `paintMask('${name}')`, LIST.find((m) => m.skin === name).fur ? 512 : 1024, 0.82);
  await browser.close();
}

/** Названия стоят ещё и в коде: настройки показывают их, не читая файлов масок. */
function checkNames() {
  const names = LIST.map((m) => m.name).join('|');
  const places = [path.join(__dirname, '../../../TMessagesProj/src/main/java/org/telegram/messenger/SladkiyCamera.java'), process.env.WEB && `${process.env.WEB}/masks.ts`];
  places.filter(Boolean).forEach((file) => {
    const list = fs.readFileSync(file, 'utf8').match(/MASKS(?:: string\[\])? = [[{]([^\]}]+)[\]}]/)[1];
    if ([...list.matchAll(/["']([^"']+)["']/g)].map((m) => m[1]).join('|') !== names) console.log('Названия масок не совпадают с list.js:', file);
  });
}

module.exports = { OUT };
if (require.main === module) {
  checkNames();
  const { face, json } = pack();
  console.log('точек лица', json.face.count, 'масок', json.masks.length - 1);
  if (process.argv[2] !== 'models') paint(face, process.argv[2] && process.argv.slice(2)).then(() => console.log('готово'));
}
