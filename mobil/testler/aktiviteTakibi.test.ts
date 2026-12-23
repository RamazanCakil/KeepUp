import assert from 'node:assert/strict';
import { test } from 'node:test';
import { AktiviteTakibi, rotaSimulasyonu, tempoMetni } from '../src/konum/aktiviteTakibi.ts';
import { yolUzunluguKm, type Nokta } from '../src/ortak/harita.ts';

// Kuzeye doğru yaklaşık 1,1 km'lik düz rota
const ROTA: Nokta[] = Array.from({ length: 11 }, (_, i) => [41 + i * 0.001, 29]);

const gez = (takip: AktiviteTakibi, noktalar: Iterable<Nokta>, saniyeAdimi: number) => {
  let sn = 0, bitis = false;
  for (const [lat, lng] of noktalar) { takip.konumAlindi({ lat, lng, saniye: sn, dogruluk: 5 }); sn += saniyeAdimi; bitis ||= takip.bitiseUlasildiMi; }
  return bitis;
};

test('rotayı baştan sona gidince mesafe, hız ve ilerleme doğru; bitiş algılanır', () => {
  const takip = new AktiviteTakibi(ROTA);
  assert.equal(gez(takip, rotaSimulasyonu(ROTA, () => 0.028), 10), true); // 10 km/sa
  assert.ok(Math.abs(takip.mesafeKm - yolUzunluguKm(ROTA)) < 0.01);
  assert.equal(takip.ilerlemeYuzdesi, 100);
  assert.ok(takip.maksKmSa > 9.5 && takip.maksKmSa < 10.6, String(takip.maksKmSa));
});

test('yarı yolda bitmiş sayılmaz', () => {
  const takip = new AktiviteTakibi(ROTA);
  assert.equal(gez(takip, ROTA.slice(0, 6), 40), false);
  assert.equal(takip.ilerlemeYuzdesi, 50);
});

test('başladığı yerde biten turda ilk anda bitiş sayılmaz', () => {
  const tur: Nokta[] = [...ROTA, ...[...ROTA].reverse().slice(1)];
  const takip = new AktiviteTakibi(tur);
  takip.konumAlindi({ lat: 41, lng: 29, saniye: 0, dogruluk: 5 });
  assert.equal(takip.bitiseUlasildiMi, false);
});

test('kötü sinyal, titreşim ve sıçrama mesafeye eklenmez', () => {
  const takip = new AktiviteTakibi(ROTA);
  takip.konumAlindi({ lat: 41, lng: 29, saniye: 0, dogruluk: 5 });
  assert.equal(takip.konumAlindi({ lat: 41.001, lng: 29, saniye: 60, dogruluk: 200 }), false); // kötü sinyal
  assert.equal(takip.konumAlindi({ lat: 41.00001, lng: 29, saniye: 61, dogruluk: 5 }), false); // 1 m
  assert.equal(takip.konumAlindi({ lat: 41.05, lng: 29, saniye: 62, dogruluk: 5 }), false); // 5 km / 2 sn
  assert.equal(takip.mesafeKm, 0);
});

test('tempo', () => {
  assert.equal(tempoMetni(330, 1), '5:30');
  assert.equal(tempoMetni(330, 0.01), '--:--');
});
