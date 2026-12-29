import assert from 'node:assert/strict';
import { test } from 'node:test';
import { ayrilmaMetni } from '../src/ortak/ayrilmaMetni.ts';

test('ayrılma sorusu ne olacağını duruma göre söyler', () => {
  assert.doesNotMatch(ayrilmaMetni('PLANNED', false, 3), /organizatörlük|silinir|takibin/);
  assert.match(ayrilmaMetni('PLANNED', true, 3), /organizatörlük sıradaki katılımcıya geçer/);
  assert.match(ayrilmaMetni('ACTIVE', false, 3), /takibin sürüyorsa durur/);
  assert.match(ayrilmaMetni('COMPLETED', true, 3), /tekrar katılamazsın[^]*geçmişindeki kaydın silinmez/);
  assert.doesNotMatch(ayrilmaMetni('COMPLETED', true, 3), /organizatörlük/);
  assert.match(ayrilmaMetni('CANCELLED', true, 3), /iptal edildiği için gruba tekrar katılamazsın/);
  assert.match(ayrilmaMetni('PLANNED', true, 2, true), /tamamlanmadığı için etkinlik iptal olur/);
  assert.doesNotMatch(ayrilmaMetni('PLANNED', false, 2, true), /iptal|organizatörlük/);
  assert.match(ayrilmaMetni('PLANNED', true, 1), /kalıcı olarak silinir/);
});
