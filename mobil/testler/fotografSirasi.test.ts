import assert from 'node:assert/strict';
import { test } from 'node:test';
import { gorunenSira } from '../src/ortak/fotografSirasi.ts';

test('görünen fotoğrafın sırası sınırların dışına çıkmaz', () => {
  assert.equal(gorunenSira(0, 400, 3), 0);
  assert.equal(gorunenSira(390, 400, 3), 1);
  assert.equal(gorunenSira(-60, 400, 3), 0);
  assert.equal(gorunenSira(1100, 400, 3), 2);
  assert.equal(gorunenSira(100, 0, 3), 0);
});
