import assert from 'node:assert/strict';
import { test } from 'node:test';
import { BOS_FILTRE, filtreSorgusu, seciliMi, uzaklikMetni, yakinaGore } from '../src/ortak/filtre.ts';
import { ILLER } from '../src/ortak/iller.ts';

test('sorgu yalnızca seçilenleri taşır, konum ve yakınlık sırası sunucuya gitmez', () => {
  assert.equal(filtreSorgusu(BOS_FILTRE), '');
  assert.equal(filtreSorgusu({ tur: 'RUNNING', il: 34, arkadaslar: true, kisi: 'yok', sirala: 'yeni' }), '?tur=RUNNING&il=34&arkadaslar=true&kisi=yok&sirala=yeni');
  assert.equal(filtreSorgusu({ ...BOS_FILTRE, sirala: 'baslangic' }), '');
  assert.equal(seciliMi({ ...BOS_FILTRE, tur: 'RUNNING' }), false);
  assert.equal(seciliMi({ ...BOS_FILTRE, sirala: 'bitis' }), true);
});

test('başlangıcı ya da bitişi en yakın olan önce, konumu bilinmeyen ve bitmiş olan sonda', () => {
  const l = [
    { id: 1, r: '[[39.9,32.8],[41.0,29.0]]', bitti: false }, { id: 2, r: '[[41.01,29.0],[39.9,32.8]]', bitti: false },
    { id: 3, r: '[]', bitti: false }, { id: 4, r: '[[41.0,29.0],[41.0,29.0]]', bitti: true },
  ];
  const sirala = (s: 'baslangic' | 'bitis' | 'varsayilan') => yakinaGore(l, s, [41, 29], (o) => o.r, (o) => o.bitti).liste.map((o) => o.id);
  assert.deepEqual(sirala('baslangic'), [2, 1, 3, 4]);
  assert.deepEqual(sirala('bitis'), [1, 2, 3, 4]);
  assert.deepEqual(sirala('varsayilan'), [1, 2, 3, 4]);
});

test('uzaklık yazısı', () => {
  assert.equal(uzaklikMetni(undefined, 'bitis'), null);
  assert.equal(uzaklikMetni(0.4, 'baslangic'), "📍 Başlangıcı sana yaklaşık 1 km'den yakın");
  assert.equal(uzaklikMetni(3.24, 'bitis'), '📍 Bitişi sana yaklaşık 3,2 km');
  assert.equal(uzaklikMetni(120.6, 'baslangic'), '📍 Başlangıcı sana yaklaşık 121 km');
});

test('81 il', () => assert.equal(new Set(ILLER.map(([p]) => p)).size, 81));
