import assert from 'node:assert/strict';
import { test } from 'node:test';
import { alanAdi, odemeBittiMi, tl } from '../src/ortak/odeme.ts';

test('yalnızca kendi dönüş adresimiz ödemeyi bitmiş sayar', () => {
  assert.ok(odemeBittiMi('https://keepup.test/premium?odeme=basarili'));
  assert.ok(odemeBittiMi('http://192.168.1.5:8080/premium/odeme-sonucu'));
  assert.ok(!odemeBittiMi('https://sandbox-cpp.iyzipay.com/?token=x&donus=https://keepup.test/premium?odeme=basarili'));
  assert.ok(!odemeBittiMi('https://banka.test/3ds/premium?odeme=basarili'));
});

test('alan adı ve tutar yazımı', () => {
  assert.equal(alanAdi('https://sandbox-cpp.iyzipay.com:443/?token=x'), 'sandbox-cpp.iyzipay.com');
  assert.equal(alanAdi('about:blank'), '');
  assert.equal(tl(1), '1 TL');
  assert.equal(tl(1.5), '1,50 TL');
});
