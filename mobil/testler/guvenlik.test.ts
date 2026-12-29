import assert from 'node:assert/strict';
import { test } from 'node:test';
import type { Acil } from '../src/api/tipler.ts';
import { ilkNokta, kapananlariBul, kaydinYeri, mesafeMetni, uyarilar, yardimMesaji, yasMetni } from '../src/guvenlik/metinler.ts';

const acil = (id: number, benMi: boolean): Acil => ({ id, kullaniciId: id, adSoyad: 'Ali Kaya', benMi, lat: 41, lng: 29, konumYasiSn: 5, yasSn: 5, gordumMu: false, gorenler: [], ilkLat: 41, ilkLng: 29, gizledimMi: false });

test('telefon başkasının uyarısında haber verir, kişinin kendi uyarısında vermez', () => {
  const u = uyarilar({ acilDurumlar: [acil(1, true), acil(2, false)], uzaklasanlar: [{ kullaniciId: 7, adSoyad: 'Ece Can', benMi: true, mesafeM: 853 }], uyariGorebilecekler: 2, paylasimYolu: null });
  assert.deepEqual(u.map((x) => x.anahtar), ['a2', 'u7']);
  assert.match(u[0].metin, /112/);
  assert.equal(u[1].baslik, '⚠️ Gruptan 850 m uzaklaştın');
});

test('yakına yazılan mesaj canlı konum bağlantısını ve şu anki yeri taşır, ikisi de yoksa yine gider', () => {
  assert.equal(yardimMesaji([41.123456, 29], 'https://ornek/konum#abc'),
    'Acil durumdayım, bana ulaşmaya çalış. Canlı konumum: https://ornek/konum#abc Şu anki yerim: 41.12346, 29.00000 https://www.openstreetmap.org/?mlat=41.12346&mlon=29.00000');
  assert.equal(yardimMesaji(null, null), 'Acil durumdayım, bana ulaşmaya çalış.');
});

test('kayıtta uyarı açıkken canlı konum, kapanınca düğmeye basılan yer gösterilir', () => {
  const kayit = { id: 1, adSoyad: 'Ali Kaya', benMi: false, lat: 40, lng: 28, zaman: '2026-12-29T10:00:00', guncel: acil(2, false) };
  assert.deepEqual(kaydinYeri(kayit), [41, 29]);
  assert.deepEqual(kaydinYeri({ ...kayit, guncel: { ...acil(2, false), lat: null, lng: null } }), [40, 28]);
  assert.deepEqual(kaydinYeri({ ...kayit, guncel: null }), [40, 28]);
  assert.equal(kaydinYeri({ ...kayit, guncel: null, lat: null, lng: null }), null);
});

test('üyenin kendi ekranından kaldırdığı uyarı kapandı sayılmaz', () => {
  assert.deepEqual(kapananlariBul([acil(2, false)], [{ ...acil(2, false), gizledimMi: true }], []), []);
});

test('mesafe ve süre metinleri', () => {
  assert.deepEqual([mesafeMetni(404), mesafeMetni(1250), yasMetni(10), yasMetni(125), yasMetni(7300)], ['400 m', '1,3 km', 'az önce', '2 dk önce', '2 sa önce']);
});

test('biten uyarı kaldırılana kadar durur, aynı kişi yeniden uyarı verirse kalkar, kendi uyarısı hiç durmaz', () => {
  const biten = kapananlariBul([acil(1, true), acil(2, false)], [], []);
  assert.deepEqual(biten.map((a) => a.id), [2]);
  assert.deepEqual(ilkNokta(biten[0]), [41, 29]);
  assert.deepEqual(kapananlariBul([], [], biten), biten);
  assert.deepEqual(kapananlariBul([], [{ ...acil(3, false), kullaniciId: 2 }], biten), []);
});
