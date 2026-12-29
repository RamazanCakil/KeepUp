import assert from 'node:assert/strict';
import { test } from 'node:test';
import { aktiviteleriAyir, etkinlikleriGrupla } from '../src/ortak/gecmis.ts';

test('bitişe ulaşılmayan ve bilgisi olmayan eski kayıtlar tamamlanmayan sayılır', () => {
  const l = [{ id: 1, rotaTamamlandi: true }, { id: 2, rotaTamamlandi: false }, { id: 3, rotaTamamlandi: null }];
  const { tamamlanan, tamamlanmayan } = aktiviteleriAyir(l);
  assert.deepEqual([tamamlanan.map((a) => a.id), tamamlanmayan.map((a) => a.id)], [[1], [2, 3]]);
});

test('etkinlikler durumuna göre gruplanır, boş grup çıkmaz', () => {
  const g = etkinlikleriGrupla([{ durum: 'COMPLETED' as const }, { durum: 'PLANNED' as const }, { durum: 'ACTIVE' as const }]);
  assert.deepEqual(g.map((x) => [x.baslik, x.liste.length]), [['Yaklaşan ve sürenler', 2], ['Tamamlananlar', 1]]);
});
