// node look.js out.png [маска,маска] [поворот] [рот] — лист с масками на кукле. С ключом --thumbs пишет картинки для выбора маски.
const fs = require('fs');
const path = require('path');
const http = require('http');
const { chromium } = require('playwright');
const { OUT } = require('./build');

const ENGINE = process.env.ENGINE || path.join(__dirname, '../../../../tt/src/sladkiy/maskEngine.ts');
const { buildSync } = require(process.env.ESBUILD || 'esbuild');

(async () => {
  const [file, names, yaw = '0.3', open = '0'] = process.argv.slice(2);
  const engine = buildSync({ entryPoints: [ENGINE], bundle: true, write: false, format: 'iife', globalName: 'Masks' }).outputFiles[0].text;
  const server = http.createServer((q, r) => {
    const f = path.join(OUT, path.basename(q.url));
    if (q.url === '/') r.writeHead(200, { 'content-type': 'text/html' }).end('<html><body style="margin:0;background:#ddd"></body></html>');
    else if (fs.existsSync(f)) r.writeHead(200, { 'content-type': f.endsWith('json') ? 'application/json' : f.endsWith('webp') ? 'image/webp' : 'application/octet-stream' }).end(fs.readFileSync(f));
    else r.writeHead(404).end();
  }).listen(0);
  const browser = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] });
  const page = await browser.newPage({ viewport: { width: 1800, height: 1000 } });
  page.on('pageerror', (e) => console.log('ошибка', e.message));
  page.on('console', (m) => console.log(m.text()));
  await page.goto(`http://localhost:${server.address().port}/`);
  await page.addScriptTag({ content: engine });
  await page.addScriptTag({ path: path.join(__dirname, 'doll.js') });
  const isThumbs = file === '--thumbs';
  const result = await page.evaluate(async ({ only, turn, mouth, thumbs }) => {
    const set = await (await fetch('masks.json')).json();
    const bin = await (await fetch('masks.bin')).arrayBuffer();
    const rest = new Float32Array(bin, set.face.at, set.face.count * set.face.stride);
    window.geo = {
      pos: Array.from({ length: 540 * 3 }, (_, i) => rest[Math.floor(i / 3) * set.face.stride + (i % 3)]),
      all: Array.from(new Uint16Array(bin, set.face.allAt, set.face.allCount)),
      eyes: [[33, 246, 161, 160, 159, 158, 157, 173, 133, 155, 154, 153, 145, 144, 163, 7], [263, 466, 388, 387, 386, 385, 384, 398, 362, 382, 381, 380, 374, 373, 390, 249]],
      lips: [61, 185, 40, 39, 37, 0, 267, 269, 270, 409, 291, 375, 321, 405, 314, 17, 84, 181, 91, 146],
      mouth: [78, 191, 80, 81, 82, 13, 312, 311, 310, 415, 308, 324, 318, 402, 317, 14, 87, 178, 88, 95],
    };
    const loadImage = async (name) => createImageBitmap(await (await fetch(`${name}.webp`)).blob(), { premultiplyAlpha: 'premultiply' });
    const [W, H] = thumbs ? [384, 384] : [450, 540];
    const files = {};
    const list = set.masks.map((m, i) => ({ ...m, i })).filter((m) => m.i && (!only || only.includes(m.id)));
    for (const mask of list) {
      const twice = Boolean(mask.pair);
      const [w, h] = [twice && !thumbs ? W * 2 : W, H];
      const canvas = document.createElement('canvas');
      [canvas.width, canvas.height] = [w, h];
      const frame = document.createElement('canvas');
      [frame.width, frame.height] = [w, h];
      const ctx = frame.getContext('2d', { willReadFrequently: true });
      const gl = canvas.getContext('webgl', { alpha: false, preserveDrawingBuffer: true });
      const engine = new window.Masks.MaskEngine(gl, set, bin, loadImage);
      const texture = gl.createTexture();
      let spent = 0;
      for (let step = 0; step < 60; step++) {
        const t = step / 30;
        const paint = ctx.createLinearGradient(0, 0, w, h);
        paint.addColorStop(0, thumbs ? '#efe6f2' : '#8fa3b5'); paint.addColorStop(1, thumbs ? '#cdbfd9' : '#5d6b7a');
        ctx.fillStyle = paint; ctx.fillRect(0, 0, w, h);
        const people = twice ? [{ x: w * 0.28, yaw: 0.25 }, { x: w * 0.72, yaw: -0.25, skin: [150, 102, 78], hair: '#1b1416', shirt: '#7a4a58' }] : [{ x: w * 0.5, yaw: turn }];
        const faces = people.map((p) => {
          const s = thumbs ? (twice ? 7.2 : 11.2) : 13;
          const wave = step < 45 ? Math.sin(t * 5) * 0.05 : 0;
          const points = window.poseDoll({ x: p.x, y: h * (thumbs ? 0.66 : 0.64), scale: s, yaw: p.yaw + wave, pitch: -0.03, roll: 0.04, open: mouth });
          window.drawDoll(ctx, points, p);
          return points;
        });
        gl.bindTexture(gl.TEXTURE_2D, texture);
        gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, true);
        gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, frame);
        gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, false);
        [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T].forEach((k) => gl.texParameteri(gl.TEXTURE_2D, k, gl.CLAMP_TO_EDGE));
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
        const pixels = ctx.getImageData(0, 0, w, h);
        engine.update(faces, w, h, pixels, t);
        const from = performance.now();
        if (step > 40 || step % 6 === 0) { engine.render(mask.i, texture, w, h, t); gl.finish(); }
        spent = performance.now() - from;
        for (let k = 0; k < 40 && !engine.isReady(mask.i); k++) await new Promise((r) => setTimeout(r, 30));
      }
      if (gl.getError()) console.log(mask.id, 'ошибка OpenGL');
      if (thumbs) {
        const out = document.createElement('canvas');
        out.width = out.height = 192;
        const c = out.getContext('2d'); c.imageSmoothingQuality = 'high'; c.drawImage(canvas, 0, 0, 192, 192);
        files[mask.id] = out.toDataURL('image/webp', 0.86);
      } else {
        const copy = document.createElement('canvas');
        [copy.width, copy.height] = [w, h];
        const c = copy.getContext('2d'); c.drawImage(canvas, 0, 0); c.fillStyle = '#fff'; c.font = '20px sans-serif'; c.fillText(`${mask.name} ${Math.round(spent)} мс`, 10, 24);
        copy.style.cssText = `width:${w / 1.5}px`;
        document.body.append(copy);
      }
      gl.getExtension('WEBGL_lose_context').loseContext();
    }
    return files;
  }, { only: names && names !== 'all' ? names.split(',') : undefined, turn: Number(yaw), mouth: Number(open), thumbs: isThumbs });
  if (isThumbs) Object.entries(result).forEach(([id, url]) => fs.writeFileSync(path.join(OUT, `thumb_${id}.webp`), Buffer.from(url.split(',')[1], 'base64')));
  else await page.screenshot({ path: file, fullPage: true });
  await browser.close();
  server.close();
})();
