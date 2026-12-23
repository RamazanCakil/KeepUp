import assert from 'node:assert/strict';
import { test } from 'node:test';
import { haversineKm, koordinatlariAyristir, sabitHarita, seyrelt, type Nokta } from '../src/ortak/harita.ts';

test('bozuk koordinat uygulamayı düşürmez', () => {
  assert.deepEqual(koordinatlariAyristir('bozuk'), []);
  assert.deepEqual(koordinatlariAyristir(null), []);
  assert.deepEqual(koordinatlariAyristir('[[41,29],["a",2],[42,30]]'), [[41, 29], [42, 30]]);
});

test('İstanbul-Ankara yaklaşık 350 km', () => {
  const d = haversineKm([41.0082, 28.9784], [39.9334, 32.8597]);
  assert.ok(d > 345 && d < 355, String(d));
});

test('seyreltme sınırı aşmaz, uçları korur', () => {
  const uzun: Nokta[] = Array.from({ length: 5000 }, (_, i) => [40 + i / 10000, 29]);
  const kisa = seyrelt(uzun);
  assert.ok(kisa.length <= 801);
  assert.deepEqual(kisa[0], uzun[0]);
  assert.deepEqual(kisa.at(-1), uzun.at(-1));
});

test('küçük harita: çizgi kutunun içinde, karolar kutuyu kaplar', () => {
  const h = sabitHarita([[41.0, 28.9], [41.1, 29.1], [41.05, 29.0]], 360, 180)!;
  for (const [x, y] of h.cizgi) assert.ok(x >= 0 && x <= 360 && y >= 0 && y <= 180);
  assert.ok(Math.min(...h.karolar.map((k) => k.sol)) <= 0 && Math.max(...h.karolar.map((k) => k.sol + 256)) >= 360);
  assert.equal(sabitHarita([], 360, 180), null);
});
