import assert from 'node:assert/strict';
import { test } from 'node:test';
import { bildirimBaglantisi } from '../src/bildirim/baglanti.ts';

test('telefon bildirimi yalnızca uygulamanın kendi ekranlarını açar', () => {
  for (const iyi of ['/chat/12', '/live/3', '/events/45', '/events/45/emergencies', '/bildirimler']) assert.equal(bildirimBaglantisi(iyi), iyi);
  for (const kotu of [undefined, 5, '', 'https://kotu.com', '//kotu.com/chat/1', '/hesap-sil', '/chat/1/../../hesap-sil', '/chat/', '/events/45/edit']) assert.equal(bildirimBaglantisi(kotu), null);
});
