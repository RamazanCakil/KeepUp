import assert from 'node:assert/strict';
import { test } from 'node:test';
import { gunAy, kalanSure, km, saat, sunucuSaati, sunucuTarihi, sureyiBicimlendir, tarihAyristir, uzunTarih } from '../src/ortak/bicim.ts';

test('sunucu tarihleri', () => {
  assert.equal(uzunTarih('2026-12-24'), '24 Aralık 2026');
  assert.equal(gunAy('2026-08-03T09:05:00.123456'), '03 Ağu');
  assert.equal(saat('2026-12-24T09:05:00'), '09:05');
  assert.equal(saat('09:05:00'), '09:05');
  const d = tarihAyristir('2026-12-24T09:05:00');
  assert.equal(`${sunucuTarihi(d)} ${sunucuSaati(d)}`, '2026-12-24 09:05');
});

test('süre ve mesafe', () => {
  assert.equal(sureyiBicimlendir(309), '05:09');
  assert.equal(sureyiBicimlendir(3909), '1:05:09');
  assert.equal(kalanSure(183900), '2 gün 3 sa');
  assert.equal(kalanSure(250), '4 dk 10 sn');
  assert.equal(km(4.25, 2), '4,25 km');
});
