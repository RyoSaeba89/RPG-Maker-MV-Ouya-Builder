// Checks that OuyaWebGL's pass sorting never changes which tile piece covers which. Run: node tools/test-ouya-webgl.mjs
import fs from "fs"; import assert from "assert";
const src = fs.readFileSync(new URL("../app/src/main/assets/ouya/OuyaWebGL.js", import.meta.url), "utf8");
const buildPasses = new Function(src.match(/var CELL = \d+;/)[0] + src.match(/function buildPasses[\s\S]*?\n    }\n/)[0] + "return buildPasses")();
const tex = Array(9).fill({ baseTexture: { width: 768, height: 768 } });
for (let round = 0; round < 200; round++) {
  const pts = [], n = 150;
  for (let i = 0; i < n; i++) pts.push(0, 0, 12 * (Math.random() * 12 | 0), 12 * (Math.random() * 12 | 0), ...[[48, 48], [24, 24], [24, 12]][Math.random() * 3 | 0], 0, 0, (Math.random() * 5 | 0) - 1);
  const order = buildPasses(pts, tex).flatMap(p => p.rects);
  assert.equal(new Set(order).size, n);
  const stack = seq => { const m = {}; for (const i of seq) for (let y = pts[i + 3]; y < pts[i + 3] + pts[i + 5]; y += 12) for (let x = pts[i + 2]; x < pts[i + 2] + pts[i + 4]; x += 12) (m[x + "," + y] ??= []).push(i); return m; };
  assert.deepEqual(stack(order), stack([...Array(n).keys()].map(i => i * 9)));
}
console.log("OK");
