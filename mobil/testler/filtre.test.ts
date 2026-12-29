import assert from 'node:assert/strict';
import { test } from 'node:test';
import { akisAdresi, BOS_FILTRE, filtreSorgusu, parcaEkle, seciliMi, uzaklikMetni, yakinaGore } from '../src/ortak/filtre.ts';
import { ILLER } from '../src/ortak/iller.ts';

test('sorgu yalnızca seçilenleri taşır, konum ve yakınlık sırası sunucuya gitmez', () => {
  assert.equal(filtreSorgusu(BOS_FILTRE), '');
  assert.equal(filtreSorgusu({ tur: 'RUNNING', il: 34, arkadaslar: true, kisi: 'yok', sirala: 'yeni' }), '?tur=RUNNING&il=34&arkadaslar=true&kisi=yok&sirala=yeni');
  assert.equal(filtreSorgusu({ ...BOS_FILTRE, sirala: 'baslangic' }), '');
  assert.equal(seciliMi({ ...BOS_FILTRE, tur: 'RUNNING' }), false);
  assert.equal(seciliMi({ ...BOS_FILTRE, sirala: 'bitis' }), true);
});

test('başlangıcı ya da bitişi en yakın olan önce, konumu bilinmeyen sonda', () => {
  const l = [
    { id: 1, r: '[[39.9,32.8],[41.0,29.0]]' }, { id: 2, r: '[[41.01,29.0],[39.9,32.8]]' },
    { id: 3, r: '[]' },
  ];
  const sirala = (s: 'baslangic' | 'bitis' | 'varsayilan') => yakinaGore(l, s, [41, 29], (o) => o.r).liste.map((o) => o.id);
  assert.deepEqual(sirala('baslangic'), [2, 1, 3]);
  assert.deepEqual(sirala('bitis'), [1, 2, 3]);
  assert.deepEqual(sirala('varsayilan'), [1, 2, 3]);
});

test('uzaklık yazısı', () => {
  assert.equal(uzaklikMetni(undefined, 'bitis'), null);
  assert.equal(uzaklikMetni(0.4, 'baslangic'), "📍 Başlangıcı sana yaklaşık 1 km'den yakın");
  assert.equal(uzaklikMetni(3.24, 'bitis'), '📍 Bitişi sana yaklaşık 3,2 km');
  assert.equal(uzaklikMetni(120.6, 'baslangic'), '📍 Başlangıcı sana yaklaşık 121 km');
});

test('81 il', () => assert.equal(new Set(ILLER.map(([p]) => p)).size, 81));

test('akış parça parça istenir, en yakına göre sıralamada tamamı istenir', () => {
  assert.equal(akisAdresi(BOS_FILTRE, 10), '/api/posts?adet=10');
  assert.equal(akisAdresi({ ...BOS_FILTRE, il: 34 }, 10, 57), '/api/posts?il=34&adet=10&once=57');
  assert.equal(akisAdresi({ ...BOS_FILTRE, sirala: 'bitis' }, 10, 57), '/api/posts');
  assert.deepEqual(parcaEkle([{ id: 3 }, { id: 2 }], [{ id: 2 }, { id: 1 }]).map((o) => o.id), [3, 2, 1]);
});
