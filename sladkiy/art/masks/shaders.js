// Шейдеры масок, GLSL ES 1.00: одни и те же в приложении (OpenGL ES 2) и в вебе (WebGL).
// Мир — пиксели кадра: x вправо, y вверх, z к зрителю.
const HEAD = `#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
`;
const PROJECT = `
uniform vec2 uSize;
vec4 project(vec3 p) { return vec4(p.xy / uSize * 2.0 - 1.0, clamp(-p.z / uSize.x * 0.9, -0.99, 0.99), 1.0); }
`;
const LIGHT = `
uniform vec3 uTint;
float key(vec3 n) { float d = dot(n, vec3(-0.34, 0.68, 0.65)) * 0.5 + 0.5; return 0.42 + 0.72 * d * d; }
vec3 metal(vec3 c, vec3 n) {
  float y = 2.0 * n.z * n.y;
  float x = 2.0 * n.z * n.x;
  float sky = smoothstep(-0.3, 0.8, y) * 0.95 + 0.5;
  sky += 0.75 * smoothstep(0.08, 0.0, abs(y - 0.42 + x * 0.25)) + 0.3 * smoothstep(0.1, 0.0, abs(y + 0.5 - x * 0.2));
  return c * sky;
}
`;

module.exports = {
  /** Кадр с искажениями: до двенадцати пузырей x, y, радиус, сила. */
  frame: [`
attribute vec2 aPos;
varying vec2 vUv;
void main() { vUv = aPos * 0.5 + 0.5; gl_Position = vec4(aPos, 0.0, 1.0); }
`, `${HEAD}
varying vec2 vUv;
uniform sampler2D uFrame;
uniform vec2 uSize;
uniform vec4 uWarp[12];
void main() {
  vec2 p = vUv * uSize;
  for (int i = 0; i < 12; i++) {
    vec4 w = uWarp[i];
    if (w.z > 0.0) {
      vec2 d = p - w.xy;
      float f = max(0.0, 1.0 - dot(d, d) / (w.z * w.z));
      p -= d * w.w * f * f;
    }
  }
  gl_FragColor = vec4(texture2D(uFrame, p / uSize).rgb, 0.0);
}
`],

  /** Последний проход: сглаживает края маски, сам кадр не трогает. Доля маски лежит в прозрачности. */
  post: [`
attribute vec2 aPos;
varying vec2 vUv;
void main() { vUv = aPos * 0.5 + 0.5; gl_Position = vec4(aPos, 0.0, 1.0); }
`, `${HEAD}
varying vec2 vUv;
uniform sampler2D uFrame;
uniform vec2 uSize;
float lum(vec4 c) { return dot(c.rgb, vec3(0.299, 0.587, 0.114)); }
void main() {
  vec2 e = 1.0 / uSize;
  vec4 m = texture2D(uFrame, vUv);
  vec4 a = texture2D(uFrame, vUv + e * vec2(-1.0, -1.0));
  vec4 b = texture2D(uFrame, vUv + e * vec2(1.0, -1.0));
  vec4 c = texture2D(uFrame, vUv + e * vec2(-1.0, 1.0));
  vec4 d = texture2D(uFrame, vUv + e * vec2(1.0, 1.0));
  if (m.a + a.a + b.a + c.a + d.a < 0.05) { gl_FragColor = vec4(m.rgb, 1.0); return; }
  float la = lum(a), lb = lum(b), lc = lum(c), ld = lum(d), lm = lum(m);
  vec2 dir = vec2(-((la + lb) - (lc + ld)), (la + lc) - (lb + ld));
  float small = 1.0 / (min(abs(dir.x), abs(dir.y)) + max((la + lb + lc + ld) * 0.03, 0.008));
  dir = clamp(dir * small, -5.0, 5.0) * e;
  vec3 near = 0.5 * (texture2D(uFrame, vUv - dir * 0.1667).rgb + texture2D(uFrame, vUv + dir * 0.1667).rgb);
  vec3 far = near * 0.5 + 0.25 * (texture2D(uFrame, vUv - dir * 0.5).rgb + texture2D(uFrame, vUv + dir * 0.5).rgb);
  float lf = dot(far, vec3(0.299, 0.587, 0.114));
  float low = min(lm, min(min(la, lb), min(lc, ld))), high = max(lm, max(max(la, lb), max(lc, ld)));
  gl_FragColor = vec4(lf < low || lf > high ? near : far, 1.0);
}
`],

  /** Лицо: краска или мех прямо по сетке. */
  face: [`
attribute vec3 aPos;
attribute vec3 aNormal;
attribute float aShade;
attribute vec2 aUv;
attribute vec4 aComb; // куда лежит мех и какой он длины
attribute float aEdge;
uniform mat3 uTurn;
uniform float uScale, uShell, uFur;
varying vec2 vUv;
varying vec3 vNormal;
varying float vShade, vEdge, vLong;
${PROJECT}
void main() {
  float up = uShell * uFur * uScale * aComb.w;
  vec3 p = aPos + aNormal * up * 0.8 + uTurn * aComb.xyz * up * uShell;
  vUv = aUv;
  vNormal = aNormal;
  vShade = aShade;
  vEdge = aEdge;
  vLong = min(1.0, aComb.w);
  gl_Position = project(p);
}
`, `${HEAD}
varying vec2 vUv;
varying vec3 vNormal;
varying float vShade, vEdge, vLong;
uniform sampler2D uSkin, uNoise, uFrame;
uniform vec2 uSize;
uniform float uShell, uFur, uAlpha, uMetal, uFaceLum, uDense;
${LIGHT}
void main() {
  vec4 s = texture2D(uSkin, vUv);
  vec3 c = s.rgb / max(s.a, 0.004);
  vec3 n = normalize(vNormal);
  float a = s.a * uAlpha;
  if (uFur > 0.0) {
    vec4 hair = texture2D(uNoise, vUv * uDense);
    a *= 1.0 - smoothstep(1.0, 2.0, vEdge + (1.0 - hair.r) * 0.4);
    if (uShell > 0.0) a *= smoothstep(uShell - 0.16, uShell + 0.1, hair.r * (0.55 + 0.45 * s.a));
    // у короткого меха глубины почти нет: иначе у носа и губ рябит
    c *= mix(1.0, mix(0.58, 1.14, uShell) * (0.82 + 0.36 * hair.g), 0.25 + 0.75 * vLong) * key(n) * 1.06 * mix(1.0, vShade, 0.8);
  } else {
    a *= 1.0 - smoothstep(0.0, 1.0, vEdge);
    float l = dot(texture2D(uFrame, gl_FragCoord.xy / uSize).rgb, vec3(0.299, 0.587, 0.114));
    float skin = clamp(l / max(uFaceLum, 0.05), 0.3, 1.45);
    if (uMetal > 0.5) c = metal(c, n) * mix(1.0, vShade, 0.5) + vec3(0.6) * pow(max(dot(n, vec3(-0.34, 0.68, 0.65)), 0.0), 40.0);
    else c = c * mix(vShade, skin, 0.7) * mix(1.0, key(n), 0.45) + vec3(0.12) * smoothstep(1.15, 1.45, skin);
  }
  if (a < 0.02) discard;
  gl_FragColor = vec4(min(c * uTint, 1.0) * a, a);
}
`],

  /** Объёмные детали: уши, рога, короны, очки. */
  part: [`
attribute vec3 aPos;
attribute vec4 aNormal; // w — светится
attribute vec4 aColor;
attribute vec4 aMat; // блик, металл, мех, болтается
uniform mat3 uMove, uTurn;
uniform vec3 uAt, uSwing;
uniform float uScale, uShell, uFur;
varying vec4 vColor;
varying vec3 vNormal, vCloth;
varying vec4 vMat;
${PROJECT}
void main() {
  vec3 n = uTurn * (aNormal.xyz * 2.0 - 1.0);
  float up = uShell * uFur * uScale * aMat.z;
  vec3 p = uMove * aPos + uAt + uSwing * aMat.w + n * up + vec3(0.0, -0.4, 0.0) * up * uShell;
  vColor = aColor;
  vNormal = n;
  vMat = vec4(aMat.xyz, aNormal.w);
  vCloth = aPos;
  gl_Position = project(p);
}
`, `${HEAD}
varying vec4 vColor;
varying vec3 vNormal, vCloth;
varying vec4 vMat;
uniform sampler2D uNoise;
uniform float uShell, uFur, uAlpha;
${LIGHT}
void main() {
  vec3 n = normalize(vNormal);
  if (n.z < 0.0) n = -n;
  vec3 c = vColor.rgb;
  float a = vColor.a * uAlpha;
  float glow = vMat.w;
  if (uFur > 0.0) {
    vec4 hair = texture2D(uNoise, vec2(vCloth.x + vCloth.z * 0.6, vCloth.y + vCloth.z * 0.35) * 0.085);
    if (uShell > 0.0) a *= smoothstep(uShell - 0.16, uShell + 0.1, hair.r);
    float rough = 0.25 + 0.75 * smoothstep(0.2, 0.8, vMat.z);
    c *= mix(1.0, mix(0.58, 1.14, uShell) * (0.82 + 0.36 * hair.g), rough) * key(n) * 1.08;
  } else {
    vec3 lit = mix(c * key(n), metal(c, n), vMat.y);
    float s = max(dot(reflect(vec3(0.34, -0.68, -0.65), n), vec3(0.0, 0.0, 1.0)), 0.0);
    lit += vec3(1.0) * vMat.x * (pow(s, 6.0 + 60.0 * vMat.x) * 0.85 + 0.1 * pow(1.0 - n.z, 3.0));
    c = mix(lit, mix(c, vec3(1.0), 0.55 * n.z * n.z * n.z) * (0.86 + 0.3 * n.z), glow);
  }
  if (a < 0.02) discard;
  gl_FragColor = vec4(min(c * mix(uTint, vec3(1.0), glow), 1.0) * a, a);
}
`],

  /** Частицы: огонь, сердечки, конфеты. aSprite: место на листе, прозрачность, светится ли. */
  spark: [`
attribute vec2 aPos;
attribute vec4 aSprite;
uniform vec2 uSize;
varying vec4 vSprite;
void main() { vSprite = aSprite; gl_Position = vec4(aPos / uSize * 2.0 - 1.0, -0.99, 1.0); }
`, `${HEAD}
varying vec4 vSprite;
uniform sampler2D uSkin;
void main() {
  vec4 c = texture2D(uSkin, vSprite.xy) * vSprite.z;
  gl_FragColor = vec4(c.rgb, c.a * vSprite.w);
}
`],
};
