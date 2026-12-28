import assert from 'node:assert/strict';
import { test } from 'node:test';
import type { Acil } from '../src/api/tipler.ts';
import { mesafeMetni, uyarilar, yardimMesaji, yasMetni } from '../src/guvenlik/metinler.ts';

const acil = (id: number, benMi: boolean): Acil => ({ id, kullaniciId: id, adSoyad: 'Ali Kaya', benMi, lat: 41, lng: 29, konumYasiSn: 5, yasSn: 5, gordumMu: false, gorenler: [] });

test('telefon başkasının uyarısında haber verir, kişinin kendi uyarısında vermez', () => {
  const u = uyarilar({ acilDurumlar: [acil(1, true), acil(2, false)], uzaklasanlar: [{ kullaniciId: 7, adSoyad: 'Ece Can', benMi: true, mesafeM: 853 }], uyariGorebilecekler: 2, paylasimYolu: null });
  assert.deepEqual(u.map((x) => x.anahtar), ['a2', 'u7']);
  assert.match(u[0].metin, /112/);
  assert.equal(u[1].baslik, '⚠️ Gruptan 850 m uzaklaştın');
});

test('yakına yazılan mesaj konumu ve harita bağlantısını taşır, konum yoksa da gider', () => {
  assert.match(yardimMesaji([41.123456, 29]), /Konumum: 41\.12346, 29\.00000 https:\/\/www\.openstreetmap\.org\/\?mlat=41\.12346&mlon=29\.00000/);
  assert.equal(yardimMesaji(null), 'Acil durumdayım, bana ulaşmaya çalış.');
});

test('mesafe ve süre metinleri', () => {
  assert.deepEqual([mesafeMetni(404), mesafeMetni(1250), yasMetni(10), yasMetni(125), yasMetni(7300)], ['400 m', '1,3 km', 'az önce', '2 dk önce', '2 sa önce']);
});
